package com.scgo.app.data.net

import com.scgo.app.data.db.LessonEntity
import com.scgo.app.domain.parseHm
import okhttp3.OkHttpClient
import okhttp3.Request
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
