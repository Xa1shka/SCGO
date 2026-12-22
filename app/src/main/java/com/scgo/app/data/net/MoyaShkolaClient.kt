package com.scgo.app.data.net

import com.scgo.app.data.db.LessonEntity
import com.scgo.app.domain.FinalMark
import com.scgo.app.domain.HomeworkItem
import com.scgo.app.domain.MarkItem
import com.scgo.app.domain.parseHm
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * ЭКСПЕРИМЕНТАЛЬНО. Публичного официального API «Моей школы» (МЭШ) для учеников нет.
 * Вход выполняется самим пользователем на сайте school.mos.ru (с SMS/2FA, если требуется),
 * SCGO пароль не видит. После входа берётся токен сессии и запрашивается расписание
 * теми же запросами, что делает веб-версия дневника. Формат ответов не документирован,
 * поэтому разбор написан максимально терпимо; при несовпадении формата пользователь получит ошибку.
 */
class MoyaShkolaClient(private val token: String) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun get(url: String): String {
        val r = Request.Builder().url(url)
            .header("Authorization", "Bearer $token")
            .header("X-Mes-Subsystem", "familyweb")
            .header("Accept", "application/json")
            .header("User-Agent", "SCGO/0.2")
            .build()
        return http.newCall(r).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) throw AuthExpiredException()
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            body
        }
    }

    fun studentId(): String {
        val j = JSONObject(get("$BASE/api/family/web/v1/profile"))
        val children = j.optJSONArray("children")
        if (children != null && children.length() > 0) {
            val id = children.getJSONObject(0).opt("id")?.toString()
            if (!id.isNullOrBlank()) return id
        }
        val own = j.optJSONObject("profile")?.opt("id")?.toString()
        return own?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Не удалось определить ученика в профиле «Моей школы»")
    }

    fun schedule(studentId: String, date: LocalDate): List<LessonEntity> {
        val j = JSONObject(get("$BASE/api/family/web/v1/schedule?student_id=$studentId&date=$date"))
        val acts = j.optJSONArray("activities") ?: return emptyList()
        val rows = mutableListOf<Triple<Int, Int, JSONObject>>()
        for (i in 0 until acts.length()) {
            val a = acts.getJSONObject(i)
            if (a.optString("type", "LESSON") != "LESSON") continue
            val s = parseHm(a.optString("begin_time")) ?: continue
            val e = parseHm(a.optString("end_time")) ?: continue
            rows.add(Triple(s, e, a))
        }
        return rows.sortedBy { it.first }.mapIndexedNotNull { idx, (s, e, a) ->
            val subject = listOf("title", "lesson_name", "subject_name", "name")
                .map { a.optString(it, "").trim() }.firstOrNull { it.isNotEmpty() }
                ?: a.optJSONObject("lesson")?.optString("subject_name")?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapIndexedNotNull null
            val teacher = a.optJSONObject("teacher")?.let {
                listOf(it.optString("last_name"), it.optString("first_name")).filter { p -> p.isNotBlank() }.joinToString(" ")
            }.orEmpty()
            LessonEntity(
                origin = "mosh",
                dayOfWeek = date.dayOfWeek.value,
                epochDay = date.toEpochDay(),
                number = idx + 1,
                subject = subject,
                room = a.optString("room_number", "").takeIf { it != "null" }.orEmpty(),
                teacher = teacher,
                startMin = s,
                endMin = e,
            )
        }
    }

    // ---------- домашка, оценки, итоговые (экспериментально, формат не документирован) ----------

    private fun payloadArray(body: String): JSONArray {
        val t = body.trim()
        if (t.startsWith("[")) return JSONArray(t)
        val o = JSONObject(t)
        return o.optJSONArray("payload") ?: o.optJSONArray("items") ?: o.optJSONArray("data") ?: JSONArray()
    }

    private fun JSONObject.firstText(vararg keys: String): String =
        keys.map { optString(it, "").trim() }.firstOrNull { it.isNotEmpty() && it != "null" }.orEmpty()

    private fun subjectOf(o: JSONObject): String =
        o.firstText("subject_name", "subjectName", "subject").ifEmpty {
            o.optJSONObject("subject")?.firstText("name", "subject_name").orEmpty()
        }

    private fun dateOf(o: JSONObject, vararg keys: String): LocalDate? =
        keys.firstNotNullOfOrNull { k -> runCatching { LocalDate.parse(o.optString(k).take(10)) }.getOrNull() }

    fun homework(studentId: String, from: LocalDate, to: LocalDate): List<HomeworkItem> {
        val arr = payloadArray(get("$BASE/api/family/web/v1/homeworks?student_id=$studentId&from=$from&to=$to"))
        val out = mutableListOf<HomeworkItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val date = dateOf(o, "date_prepared_for", "date", "date_assigned_on") ?: continue
            val subject = subjectOf(o)
            val entries = o.optJSONArray("homework_entries") ?: o.optJSONArray("homeworks")
            val texts = mutableListOf<String>()
            if (entries != null) {
                for (k in 0 until entries.length()) {
                    val e = entries.optJSONObject(k) ?: continue
                    val t = e.firstText("description", "homework", "text")
                        .ifEmpty { e.optJSONObject("homework_entry")?.firstText("description", "text").orEmpty() }
                    if (t.isNotEmpty()) texts += t
                }
            }
            if (texts.isEmpty()) {
                val t = o.firstText("description", "homework", "text")
                    .ifEmpty { o.optJSONObject("homework_entry")?.firstText("description", "text").orEmpty() }
                if (t.isNotEmpty()) texts += t
            }
            if (subject.isNotEmpty()) texts.forEach { out.add(HomeworkItem(date.toEpochDay(), subject, it)) }
        }
        return out
    }

    /** Текущие оценки за период (запрос делится на отрезки по месяцу). */
    fun marks(studentId: String, from: LocalDate, to: LocalDate): List<MarkItem> {
        val out = mutableListOf<MarkItem>()
        var a = from
        while (!a.isAfter(to)) {
            val b = minOf(a.plusDays(30), to)
            val arr = payloadArray(get("$BASE/api/family/web/v1/marks?student_id=$studentId&from=$a&to=$b"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val date = dateOf(o, "date", "point_date", "created_at") ?: continue
                val value = o.firstText("value").ifEmpty {
                    o.optJSONArray("values")?.optJSONObject(0)?.optInt("five", 0)?.takeIf { it > 0 }?.toString().orEmpty()
                }
                val subject = subjectOf(o)
                if (value.isEmpty() || subject.isEmpty()) continue
                out.add(MarkItem(
                    epochDay = date.toEpochDay(), subject = subject, value = value,
                    weight = o.optInt("weight", 1),
                    type = o.firstText("control_form_name", "control_form", "work_type"),
                    comment = o.firstText("comment"),
                ))
            }
            a = b.plusDays(1)
        }
        return out
    }

    /** Итоговые оценки по периодам. Пробует два известных адреса; пусто, если ни один не ответил. */
    fun finals(studentId: String): List<FinalMark> {
        val out = mutableListOf<FinalMark>()
        runCatching {
            val arr = payloadArray(get("$BASE/api/family/web/v1/subject_marks?student_id=$studentId"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val subject = subjectOf(o)
                val periods = o.optJSONArray("periods") ?: continue
                for (k in 0 until periods.length()) {
                    val p = periods.optJSONObject(k) ?: continue
                    val v = p.optJSONObject("final_mark")?.firstText("value", "five").orEmpty()
                        .ifEmpty { p.firstText("fixed_value", "final_value") }
                    if (subject.isNotEmpty() && v.isNotEmpty()) {
                        val fy = dateOf(p, "end_date", "date_end", "finish_date", "start_date", "begin_date")?.let { com.scgo.app.domain.academicYearOf(it) } ?: 0
                        out.add(FinalMark(subject, p.firstText("title", "name", "period").ifEmpty { "Период ${k + 1}" }, v, fy))
                    }
                }
            }
        }
        if (out.isEmpty()) runCatching {
            val arr = payloadArray(get("$BASE/api/family/web/v1/final_marks?student_id=$studentId"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val subject = subjectOf(o)
                val v = o.firstText("value", "mark")
                if (subject.isNotEmpty() && v.isNotEmpty()) {
                    val fy = dateOf(o, "end_date", "date", "date_end")?.let { com.scgo.app.domain.academicYearOf(it) } ?: 0
                    out.add(FinalMark(subject, o.firstText("period_name", "period", "title", "name").ifEmpty { "Итог" }, v, fy))
                }
            }
        }
        return out
    }

    companion object {
        const val BASE = "https://school.mos.ru"

        /** Достаёт токен сессии из строки cookie, полученной из WebView после входа. */
        fun tokenFromCookies(cookies: String?): String? =
            cookies?.split(";")?.map { it.trim() }
                ?.firstOrNull { it.startsWith("aupd_token=") }
                ?.removePrefix("aupd_token=")
                ?.takeIf { it.isNotBlank() }
    }
}
