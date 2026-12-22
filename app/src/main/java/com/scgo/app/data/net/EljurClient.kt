package com.scgo.app.data.net

import com.scgo.app.data.db.LessonEntity
import com.scgo.app.domain.FinalMark
import com.scgo.app.domain.HomeworkItem
import com.scgo.app.domain.MarkItem
import com.scgo.app.domain.isFinalType
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * ЭлЖур (eljur.ru) — API v3: https://{школа}.eljur.ru/apiv3/{метод}.
 * Вход по логину и паролю: метод `auth` возвращает токен, дальше — `getrules`, `getschedule`,
 * `getdiary`, `getmarks`. Протокол взят из открытой документации ЭлЖур и сторонних клиентов;
 * формат ответов у разных школ слегка отличается, поэтому разбор терпимый.
 * ЭКСПЕРИМЕНТАЛЬНО: на реальном сервере не проверялось. Если ЭлЖур отклонит встроенный ключ
 * разработчика, нужен свой — его выдаёт поддержка ЭлЖур (см. [DEVKEY]).
 */
class EljurClient(rawDomain: String) {
    val vendor: String = normalizeVendor(rawDomain)
    private var token: String? = null
    private var studentId: String? = null
    var accountTitle: String = ""
        private set

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun call(method: String, params: Map<String, String> = emptyMap(), post: Boolean = false): JSONObject {
        val all = linkedMapOf("devkey" to DEVKEY, "vendor" to vendor, "out_format" to "json")
        token?.let { all["auth_token"] = it }
        all.putAll(params)
        val base = "https://$vendor.eljur.ru/apiv3/$method"
        val builder = if (post) {
            val f = FormBody.Builder()
            all.forEach { (k, v) -> f.add(k, v) }
            Request.Builder().url(base).post(f.build())
        } else {
            val u = base.toHttpUrl().newBuilder()
            all.forEach { (k, v) -> u.addQueryParameter(k, v) }
            Request.Builder().url(u.build())
        }
        val req = builder.header("User-Agent", "SCGO").build()
        val body = http.newCall(req).execute().use { r ->
            val b = r.body?.string().orEmpty()
            if (r.code == 404) throw NetSchoolAuthException("Школа «$vendor» не найдена в ЭлЖур. Проверьте адрес.")
            if (!r.isSuccessful && b.isBlank()) throw HttpStatusException(r.code)
            b
        }
        val resp = JSONObject(body).optJSONObject("response") ?: throw org.json.JSONException("нет response")
        val state = resp.optInt("state", 200)
        if (state != 200) {
            val msg = listOf(resp.optString("error"), resp.optString("msg")).firstOrNull { it.isNotBlank() && it != "null" }
            if (state == 401 || state == 403 || msg.orEmpty().contains("token", true)) {
                throw if (method == "auth") NetSchoolAuthException(msg ?: "Неверный логин или пароль") else AuthExpiredException()
            }
            throw NetSchoolAuthException(msg ?: "ЭлЖур вернул ошибку ($state)")
        }
        return resp.optJSONObject("result") ?: JSONObject()
    }

    fun login(user: String, password: String) {
        token = null
        val r = call("auth", mapOf("username" to user, "password" to password), post = true)
        token = r.optString("token").takeIf { it.isNotBlank() && it != "null" }
            ?: throw NetSchoolAuthException("ЭлЖур не выдал токен. Проверьте логин и пароль.")
        val rules = call("getrules")
        accountTitle = J.text(rules, "title", "name")
        val students = rules.optJSONObject("relations")?.optJSONObject("students")
        studentId = students?.keys()?.asSequence()?.firstOrNull()
            ?: rules.optString("name").takeIf { it.isNotBlank() && it != "null" }
            ?: throw NetSchoolAuthException("В аккаунте ЭлЖур не найден ученик")
    }

    private fun studentNode(result: JSONObject): JSONObject? {
        val st = result.optJSONObject("students") ?: return null
        return st.optJSONObject(studentId.orEmpty()) ?: st.keys().asSequence().firstOrNull()?.let { st.optJSONObject(it) }
    }

    private class Parsed(val lessons: MutableList<LessonEntity> = mutableListOf(), val hw: MutableList<HomeworkItem> = mutableListOf(), val marks: MutableList<MarkItem> = mutableListOf())

    /** Разбирает `days.{yyyymmdd}.items[]` — одинаково для getschedule и getdiary. */
    private fun parseDays(result: JSONObject, withLessons: Boolean, into: Parsed, teachers: MutableMap<String, String>) {
        val node = studentNode(result) ?: return
        val days = node.optJSONObject("days") ?: return
        for (key in days.keys()) {
            val date = J.date(key) ?: continue
            val items = days.optJSONObject(key)?.optJSONArray("items") ?: continue
            for (i in 0 until items.length()) {
                val it = items.optJSONObject(i) ?: continue
                val subject = J.text(it, "name", "subject").trim()
                if (subject.isEmpty()) continue
                val teacher = J.text(it, "teacher")
                if (teacher.isNotEmpty()) teachers.putIfAbsent(subject, teacher)

                for (h in J.items(it.opt("homework"))) {
                    val t = when (h) {
                        is JSONObject -> J.text(h, "value", "text", "description")
                        else -> h.toString().trim()
                    }
                    if (t.isNotEmpty() && t != "null") into.hw.add(HomeworkItem(date.toEpochDay(), subject, t))
                }
                for (a in J.items(it.opt("assessments"))) {
                    val o = a as? JSONObject ?: continue
                    val v = J.text(o, "value", "mark")
                    if (v.isEmpty()) continue
                    val type = J.text(o, "lesson_type", "type", "control_form").ifBlank { J.text(it, "type") }
                    into.marks.add(MarkItem(date.toEpochDay(), subject, v, o.optInt("weight", 1).coerceAtLeast(1), type, J.text(o, "comment")))
                }
                if (!withLessons) continue
                val s = J.hm(J.text(it, "starttime", "start_time", "begin")) ?: continue
                val e = J.hm(J.text(it, "endtime", "end_time", "end")) ?: continue
                into.lessons.add(LessonEntity(
                    origin = "eljur", dayOfWeek = date.dayOfWeek.value, epochDay = date.toEpochDay(),
                    number = J.text(it, "num", "number").toIntOrNull() ?: (into.lessons.count { l -> l.epochDay == date.toEpochDay() } + 1),
                    subject = subject, room = J.text(it, "room", "cabinet"), teacher = teacher, startMin = s, endMin = e,
                ))
            }
        }
    }

    /** Расписание, домашка и оценки за [from]..[to] (по неделям) + текущие оценки с [marksFrom]. */
    fun bundle(from: LocalDate, to: LocalDate, marksFrom: LocalDate): DiaryBundle {
        val p = Parsed()
        val teachers = linkedMapOf<String, String>()
        var failedDiary = 0
        var ws = from
        while (!ws.isAfter(to)) {
            val we = minOf(ws.plusDays(6), to)
            val days = "${ws.format(F)}-${we.format(F)}"
            // расписание обязательно: ошибка здесь — ошибка синхронизации
            parseDays(call("getschedule", mapOf("days" to days, "rings" to "yes")), true, p, teachers)
            // домашка/оценки по урокам: если метода нет у школы — не ломаем расписание
            runCatching { parseDays(call("getdiary", mapOf("days" to days)), false, p, teachers) }
                .onFailure { if (it is AuthExpiredException) throw it; failedDiary++ }
            ws = ws.plusDays(7)
        }

        val finals = mutableListOf<FinalMark>()
        var marksOk = true
        runCatching {
            var a = marksFrom
            val end = LocalDate.now()
            while (!a.isAfter(end)) {
                val b = minOf(a.plusDays(30), end)
                val node = studentNode(call("getmarks", mapOf("days" to "${a.format(F)}-${b.format(F)}")))
                val lessons = node?.optJSONArray("lessons")
                if (lessons != null) for (i in 0 until lessons.length()) {
                    val l = lessons.optJSONObject(i) ?: continue
                    val subject = J.text(l, "name", "subject")
                    for (m in J.items(l.opt("marks"))) {
                        val o = m as? JSONObject ?: continue
                        val v = J.text(o, "value", "mark")
                        val d = J.date(J.text(o, "date")) ?: continue
                        if (subject.isEmpty() || v.isEmpty()) continue
                        val type = J.text(o, "lesson_type", "type", "control_form")
                        if (isFinalType(type)) finals.add(FinalMark(subject, com.scgo.app.domain.finalLabelFor(type.ifBlank { "Итог" }, d.toEpochDay()), v, com.scgo.app.domain.academicYearOf(d)))
                        else p.marks.add(MarkItem(d.toEpochDay(), subject, v, o.optInt("weight", 1).coerceAtLeast(1), type, J.text(o, "comment")))
                    }
                }
                a = b.plusDays(1)
            }
        }.onFailure { if (it is AuthExpiredException) throw it; marksOk = false }

        val note = when {
            failedDiary > 0 && !marksOk -> "Домашку и оценки загрузить не удалось — расписание обновлено"
            !marksOk -> "Оценки загрузить не удалось"
            else -> null
        }
        return DiaryBundle(
            lessons = p.lessons.filter { (it.epochDay ?: 0L) >= from.toEpochDay() },
            homework = p.hw.distinct(), marks = p.marks.distinct(), finals = finals.distinct(),
            teachers = teachers, note = note,
        )
    }

    companion object {
        private val F: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

        /**
         * Ключ разработчика ЭлЖур. Это ключ, который используют открытые клиенты ЭлЖур; он может
         * быть отозван. Свой ключ запрашивается у поддержки ЭлЖур и подставляется сюда.
         */
        const val DEVKEY = "9235e26e80ac2c509c48fe62db23642c"

        /** «school123», «school123.eljur.ru», «https://school123.eljur.ru/...» → «school123». */
        fun normalizeVendor(raw: String): String {
            var v = raw.trim().lowercase().removePrefix("https://").removePrefix("http://")
            v = v.substringBefore('/').substringBefore(':')
            if (v.endsWith(".eljur.ru")) v = v.removeSuffix(".eljur.ru")
            if (v.isEmpty() || !Regex("^[a-z0-9][a-z0-9-]*$").matches(v)) {
                throw IllegalArgumentException("Неверный адрес школы в ЭлЖур")
            }
            return v
        }
    }
}
