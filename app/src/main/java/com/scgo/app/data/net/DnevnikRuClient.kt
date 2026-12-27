package com.scgo.app.data.net

import com.scgo.app.data.db.LessonEntity
import com.scgo.app.domain.FinalMark
import com.scgo.app.domain.HomeworkItem
import com.scgo.app.domain.MarkItem
import com.scgo.app.domain.isFinalType
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Дневник.ру — открытое API v2 (https://api.dnevnik.ru/v2), доступ по токену OAuth.
 * Вход выполняется пользователем на официальной странице login.dnevnik.ru в WebView (в том числе
 * через Госуслуги/2FA): SCGO пароль не видит, из адреса возврата берётся только токен.
 * ЭКСПЕРИМЕНТАЛЬНО: на реальном сервере не проверялось; для приложения нужен зарегистрированный
 * client_id (см. [CLIENT_ID]). Адреса методов написаны по документации API, разбор — терпимый.
 */
/**
 * Порталы на платформе Дневник.ру: адрес API, страница входа и адрес возврата.
 * ЭКСПЕРИМЕНТАЛЬНО: адреса Подмосковья выведены по аналогии с Дневник.ру и на реальном сервере не проверялись.
 */
enum class DnevnikPortal(
    val id: String, val title: String, val site: String, val apiBase: String, val loginBase: String, val redirect: String,
) {
    DNEVNIK("dnevnik", "Дневник.ру", "dnevnik.ru", "https://api.dnevnik.ru/v2", "https://login.dnevnik.ru/oauth2", "https://login.dnevnik.ru/oauth2/done"),
    MOSREG("mosreg", "Школьный портал Московской области", "school.mosreg.ru", "https://api.school.mosreg.ru/v2", "https://login.school.mosreg.ru/oauth2", "https://login.school.mosreg.ru/oauth2/done"),
    KUNDELIK("kundelik", "Kundelik.kz", "kundelik.kz", "https://api.kundelik.kz/v2", "https://login.kundelik.kz/oauth2", "https://login.kundelik.kz/oauth2/done"),
}

class DnevnikRuClient(private val token: String, private val portal: DnevnikPortal = DnevnikPortal.DNEVNIK) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun get(path: String): String {
        val r = Request.Builder().url("${portal.apiBase}/$path")
            .header("Access-Token", token)
            .header("Accept", "application/json")
            .header("User-Agent", "SCGO")
            .build()
        return http.newCall(r).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) throw AuthExpiredException()
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            body
        }
    }

    private fun arr(body: String, vararg keys: String): JSONArray {
        val t = body.trim()
        if (t.startsWith("[")) return JSONArray(t)
        val o = JSONObject(t)
        for (k in keys) o.optJSONArray(k)?.let { return it }
        return JSONArray()
    }

    class Ctx(val personId: String, val schoolId: String, val groupIds: List<String>, val title: String)

    /** Определяет ученика, школу и классы. Бросает исключение, если токен не годится. */
    fun context(): Ctx {
        val c = JSONObject(get("users/me/context"))
        val person = c.opt("personId")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
            ?: throw NetSchoolAuthException("Дневник.ру не вернул профиль ученика")
        val schools = c.optJSONArray("schools")
        var school = ""
        if (schools != null && schools.length() > 0) {
            school = when (val f = schools.get(0)) { is JSONObject -> f.opt("id")?.toString().orEmpty(); else -> f.toString() }
        }
        if (school.isBlank()) school = c.optJSONArray("schoolIds")?.opt(0)?.toString().orEmpty()
        val groups = mutableListOf<String>()
        runCatching {
            for (g in J.items(arr(get("persons/$person/edu-groups"), "eduGroups", "items"))) {
                val id = (g as? JSONObject)?.opt("id")?.toString() ?: g.toString()
                if (id.isNotBlank() && id != "null") groups += id
            }
        }
        if (groups.isEmpty()) runCatching {
            for (g in J.items(c.opt("eduGroups") ?: c.opt("groupIds"))) {
                val id = (g as? JSONObject)?.opt("id")?.toString() ?: g.toString()
                if (id.isNotBlank() && id != "null") groups += id
            }
        }
        val title = listOf(c.optString("shortName"), c.optString("firstName")).firstOrNull { it.isNotBlank() && it != "null" }.orEmpty()
        return Ctx(person, school, groups.distinct(), title)
    }

    fun bundle(ctx: Ctx, from: LocalDate, to: LocalDate, marksFrom: LocalDate): DiaryBundle {
        val lessons = mutableListOf<LessonEntity>()
        val teachers = linkedMapOf<String, String>()
        val subjectByLesson = mutableMapOf<String, String>()
        var failed = 0

        // --- расписание: по каждому классу ---
        var scheduleError: Exception? = null
        for (g in ctx.groupIds) {
            try {
                for (x in J.items(arr(get("edu-groups/$g/lessons/$from/$to"), "lessons", "items"))) {
                    val o = x as? JSONObject ?: continue
                    val subject = J.text(o, "subject", "title")
                    val date = J.date(J.text(o, "date")) ?: continue
                    if (subject.isEmpty()) continue
                    o.opt("id")?.toString()?.let { subjectByLesson[it] = subject }
                    if (J.text(o, "status").equals("Canceled", true)) continue
                    // время: «2024-09-02T08:30:00» → минуты; если времени нет — возьмётся из таблицы звонков
                    val start = if (J.text(o, "date").length > 11) J.hm(J.text(o, "date").substring(11)) else null
                    val end = J.hm(J.text(o, "endDate", "endTime"))
                    val teacher = J.text(o, "teacher", "teachers")
                    if (teacher.isNotEmpty()) teachers.putIfAbsent(subject, teacher)
                    val s = if (start != null && start > 0) start else -1
                    val e = if (s >= 0 && end != null && end > s) end else if (s >= 0) s + 45 else -1
                    lessons.add(LessonEntity(
                        origin = portal.id, dayOfWeek = date.dayOfWeek.value, epochDay = date.toEpochDay(),
                        number = (o.optInt("number", 0)).takeIf { it > 0 } ?: (lessons.count { l -> l.epochDay == date.toEpochDay() } + 1),
                        subject = subject, room = J.text(o, "place", "room"), teacher = teacher, startMin = s, endMin = e,
                    ))
                }
            } catch (e: AuthExpiredException) { throw e } catch (e: Exception) { scheduleError = e }
        }
        if (lessons.isEmpty() && scheduleError != null) throw scheduleError

        // --- домашка ---
        val hw = mutableListOf<HomeworkItem>()
        runCatching {
            val path = if (ctx.schoolId.isNotBlank()) "users/me/school/${ctx.schoolId}/homeworks" else "users/me/school/homeworks"
            val o = JSONObject(get("$path?startDate=$from&endDate=$to"))
            val lessonInfo = mutableMapOf<String, Pair<String, LocalDate?>>()
            for (x in J.items(o.opt("lessons"))) {
                val l = x as? JSONObject ?: continue
                lessonInfo[l.opt("id").toString()] = J.text(l, "subject", "title") to J.date(J.text(l, "date"))
            }
            val works = mutableMapOf<String, JSONObject>()
            for (x in J.items(o.opt("works"))) { val w = x as? JSONObject ?: continue; works[w.opt("id").toString()] = w }
            for (x in J.items(o.opt("homeworks"))) {
                val h = x as? JSONObject ?: continue
                val text = J.text(h, "text", "description", "title")
                if (text.isEmpty()) continue
                val lessonId = h.opt("lesson")?.toString() ?: h.opt("lessonId")?.toString().orEmpty()
                val info = lessonInfo[lessonId]
                val subject = J.text(h, "subject").ifEmpty { info?.first.orEmpty() }
                val date = info?.second ?: J.date(J.text(h, "dueDate", "date", "assignedDate")) ?: continue
                if (subject.isNotEmpty()) hw.add(HomeworkItem(date.toEpochDay(), subject, text))
            }
        }.onFailure { if (it is AuthExpiredException) throw it; failed++ }

        // --- оценки и итоговые ---
        val marks = mutableListOf<MarkItem>()
        val finals = mutableListOf<FinalMark>()
        runCatching {
            for (g in ctx.groupIds) {
                for (x in J.items(arr(get("persons/${ctx.personId}/edu-groups/$g/marks/$marksFrom/${LocalDate.now()}"), "marks", "items"))) {
                    val o = x as? JSONObject ?: continue
                    val v = J.text(o, "value", "textValue", "mood")
                    val d = J.date(J.text(o, "date")) ?: continue
                    val subject = J.text(o, "subject").ifEmpty { subjectByLesson[o.opt("lesson")?.toString().orEmpty()].orEmpty() }
                    if (v.isEmpty() || subject.isEmpty()) continue
                    val type = J.text(o, "workType", "type", "controlForm")
                    marks.add(MarkItem(d.toEpochDay(), subject, v, o.optInt("weight", 1).coerceAtLeast(1), type, J.text(o, "comment")))
                }
            }
        }.onFailure { if (it is AuthExpiredException) throw it; failed++ }
        runCatching {
            for (g in ctx.groupIds) {
                for (x in J.items(arr(get("persons/${ctx.personId}/edu-groups/$g/final-marks"), "finalMarks", "marks", "items"))) {
                    val o = x as? JSONObject ?: continue
                    val v = J.text(o, "value", "mark")
                    val subject = J.text(o, "subject")
                    if (v.isEmpty() || subject.isEmpty()) continue
                    val period = J.text(o, "period", "periodName", "title", "type").ifEmpty { "Итог" }
                    val fy = J.date(J.text(o, "date", "endDate", "periodEnd", "finishDate"))?.let { com.scgo.app.domain.academicYearOf(it) } ?: 0
                    finals.add(FinalMark(subject, period, v, fy))
                }
            }
        }.onFailure { if (it is AuthExpiredException) throw it }

        val real = marks.filter { !isFinalType(it.type) }
        return DiaryBundle(
            lessons = lessons, homework = hw.distinct(), marks = real.distinct(), finals = finals.distinct(), teachers = teachers,
            note = if (failed >= 2) "Домашку и оценки загрузить не удалось — расписание обновлено" else null,
        )
    }

    companion object {
        const val BASE = "https://api.dnevnik.ru/v2"

        /**
         * client_id приложения для OAuth-входа. Значение из документации API Дневник.ру; если
         * сервис откажет, зарегистрируйте своё приложение на api.dnevnik.ru и подставьте его id.
         */
        const val CLIENT_ID = "bb97b3e445a340b9b9cab4b9ea0dbd6f"
        const val REDIRECT = "https://login.dnevnik.ru/oauth2/done"
        const val SCOPE = "CommonInfo,ContactInfo,FriendsAndRelatives,EducationalInfo,Schools,Lessons,Marks,EduGroups,Homeworks"

        fun loginUrl(portal: DnevnikPortal = DnevnikPortal.DNEVNIK): String =
            "${portal.loginBase}?response_type=token&client_id=$CLIENT_ID&scope=$SCOPE&redirect_uri=${portal.redirect}"

        /** Достаёт access_token из адреса возврата (…#access_token=…&…) или null. */
        fun tokenFromUrl(url: String?): String? {
            val u = url ?: return null
            val m = Regex("[#?&]access_token=([^&#]+)").find(u) ?: return null
            return java.net.URLDecoder.decode(m.groupValues[1], "UTF-8").takeIf { it.isNotBlank() }
        }
    }
}
