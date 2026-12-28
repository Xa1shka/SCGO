package com.scgo.app.data.net

import okhttp3.MediaType.Companion.toMediaType
import com.scgo.app.data.db.LessonEntity
import com.scgo.app.domain.FinalMark
import com.scgo.app.domain.HomeworkItem
import com.scgo.app.domain.MarkItem
import com.scgo.app.domain.isFinalType
import com.scgo.app.domain.parseHm
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.nio.charset.Charset
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class NetSchoolAuthException(message: String) : Exception(message)
class AuthExpiredException : Exception("Сессия истекла")
class HttpStatusException(val code: Int) : Exception("HTTP $code")

data class NsSchool(val id: Int, val name: String, val address: String)

/** Разобранная неделя дневника: уроки + домашка + оценки. [assignBySubject] — id задания для запроса учителя. */
data class NsWeek(
    val lessons: List<LessonEntity>,
    val homework: List<HomeworkItem>,
    val marks: List<MarkItem>,
    val finals: List<FinalMark>,
    val assignBySubject: Map<String, Int>,
)

/**
 * Клиент веб-интерфейса «Сетевой город. Образование» (NetSchool), раздел /webapi.
 * Это не публичный документированный API, а интерфейс, которым пользуется сам веб-клиент
 * (протокол описан в открытой библиотеке nm17/netschoolapi). Обход CAPTCHA/2FA не выполняется:
 * если сервер потребует дополнительную защиту, вход завершится понятной ошибкой.
 */
class NetSchoolClient(rawUrl: String) {
    val baseUrl: String = normalizeUrl(rawUrl)
    private var token: String? = null

    private val store = mutableMapOf<String, List<Cookie>>()
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                synchronized(store) {
                    val old = store[url.host].orEmpty().filter { o -> cookies.none { it.name == o.name } }
                    store[url.host] = old + cookies
                }
            }
            override fun loadForRequest(url: HttpUrl): List<Cookie> =
                synchronized(store) { store[url.host].orEmpty() }
        })
        .build()

    private fun req(path: String): Request.Builder =
        Request.Builder()
            .url("$baseUrl/webapi/$path")
            .header("User-Agent", "tik/${com.scgo.app.BuildConfig.VERSION_NAME}")
            .header("Referer", baseUrl)
            .apply { token?.let { header("at", it) } }

    private fun exec(b: Request.Builder): String =
        http.newCall(b.build()).execute().use { r ->
            val body = r.body?.string().orEmpty()
            when {
                r.code == 401 -> throw AuthExpiredException()
                r.code == 409 -> {
                    val msg = runCatching { JSONObject(body).optString("message") }.getOrNull()
                    throw NetSchoolAuthException(msg?.takeIf { it.isNotBlank() } ?: "Неверный логин или пароль")
                }
                !r.isSuccessful -> throw HttpStatusException(r.code)
                else -> body
            }
        }

    fun searchSchools(query: String): List<NsSchool> {
        val q = URLEncoder.encode(query.ifBlank { "У" }, "UTF-8")
        val arr = JSONArray(exec(req("schools/search?name=$q")))
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            NsSchool(
                id = o.optInt("id"),
                name = o.optString("shortName").ifBlank { o.optString("name") },
                address = o.optString("addressString"),
            )
        }.filter { it.id != 0 && it.name.isNotBlank() }
    }

    /** Выполняет вход. Бросает NetSchoolAuthException при неверных данных. */
    fun login(user: String, password: String, schoolId: Int) {
        exec(req("logindata"))
        val meta = JSONObject(exec(req("auth/getdata").post(ByteArray(0).toRequestBody(null))))
        val salt = meta.optString("salt")
        if (salt.isBlank()) throw NetSchoolAuthException("Сервер не вернул параметры входа")

        val pwMd5 = md5Hex(password.toByteArray(Charset.forName("windows-1251")))
        val pw2 = md5Hex(salt.toByteArray() + pwMd5.toByteArray())
        val pw = pw2.take(password.length)

        val form = FormBody.Builder()
            .add("loginType", "1")
            .add("scid", schoolId.toString())
            .add("un", user)
            .add("pw", pw)
            .add("pw2", pw2)
        meta.keys().forEach { k -> if (k != "salt") form.add(k, meta.get(k).toString()) }

        val result = JSONObject(exec(req("login").post(form.build())))
        val at = result.optString("at")
        if (at.isBlank()) {
            throw NetSchoolAuthException(result.optString("message").ifBlank { "Сервер не выдал токен авторизации" })
        }
        token = at

        val init = JSONObject(exec(req("student/diary/init")))
        val students = init.getJSONArray("students")
        if (students.length() == 0) throw NetSchoolAuthException("В аккаунте нет учеников")
        val idx = init.optInt("currentStudentId", 0)
        val st = if (idx in 0 until students.length()) students.getJSONObject(idx) else students.getJSONObject(0)
        studentId = st.getInt("studentId")
        yearId = JSONObject(exec(req("years/current"))).getInt("id")
    }

    private var studentId = -1
    private var yearId = -1

    /** Номер учебного года на сервере для года, отстоящего на [back] лет назад. Предположение: номера идут подряд. */
    fun yearIdBack(back: Int): Int = yearId - back

    /** Номер года из списка самого сервера по году начала (2025 = 2025/26); null, если список не отдан. */
    fun yearIdFor(start: Int): Int? = runCatching {
        val arr = JSONArray(exec(req("mysettings/yearlist")))
        (0 until arr.length()).map { arr.getJSONObject(it) }
            .firstOrNull { it.optString("name").trim().startsWith(start.toString()) }?.getInt("id")
    }.getOrNull()

    private var types: Map<Int, String>? = null

    /** Типы работ: id → название («Домашнее задание», «Контрольная работа», «Итоговая» ...). */
    private fun assignmentTypes(): Map<Int, String> {
        types?.let { return it }
        val m = runCatching {
            val arr = JSONArray(exec(req("grade/assignment/types")))
            (0 until arr.length()).associate { i ->
                val o = arr.getJSONObject(i)
                o.optInt("id") to o.optString("name").ifBlank { o.optString("abbr") }
            }
        }.getOrDefault(emptyMap())
        types = m
        return m
    }

    /** Уроки за [start]..[end] включительно (обычно неделя). */
    fun diary(start: LocalDate, end: LocalDate): List<LessonEntity> = week(start, end).lessons

    /** Неделя целиком: расписание, домашние задания и оценки. */
    fun week(start: LocalDate, end: LocalDate, yearOverride: Int? = null): NsWeek {
        val typeNames = assignmentTypes()
        val body = exec(req("student/diary?studentId=$studentId&yearId=${yearOverride ?: yearId}&weekStart=$start&weekEnd=$end"))
        val days = JSONObject(body).optJSONArray("weekDays")
            ?: return NsWeek(emptyList(), emptyList(), emptyList(), emptyList(), emptyMap())
        val out = mutableListOf<LessonEntity>()
        val hw = mutableListOf<HomeworkItem>()
        val marks = mutableListOf<MarkItem>()
        val finals = mutableListOf<FinalMark>()
        val assign = mutableMapOf<String, Int>()
        for (i in 0 until days.length()) {
            val d = days.getJSONObject(i)
            val date = runCatching { LocalDate.parse(d.getString("date").take(10)) }.getOrNull() ?: continue
            val ls = d.optJSONArray("lessons") ?: continue
            for (j in 0 until ls.length()) {
                val l = ls.getJSONObject(j)
                val subject = l.optString("subjectName").trim()
                if (subject.isEmpty()) continue

                // --- задания: домашка и оценки (не зависят от времени урока) ---
                val asg = l.optJSONArray("assignments")
                if (asg != null) {
                    for (k in 0 until asg.length()) {
                        val a = asg.getJSONObject(k)
                        val typeName = typeNames[a.optInt("typeId", -1)].orEmpty()
                        val name = a.optString("assignmentName").trim().takeIf { it != "null" }.orEmpty()
                        val id = a.optInt("id", 0)
                        if (id != 0) assign.putIfAbsent(subject, id)
                        if (typeName.lowercase().contains("домаш") && name.isNotEmpty()) {
                            hw.add(HomeworkItem(date.toEpochDay(), subject, name))
                        }
                        val mk = a.optJSONObject("mark")
                        val value = if (mk != null && mk.has("mark") && !mk.isNull("mark")) mk.get("mark").toString().trim() else ""
                        if (value.isNotEmpty()) {
                            if (isFinalType(typeName)) {
                                finals.add(FinalMark(subject, com.scgo.app.domain.finalLabelFor(typeName, date.toEpochDay()), value, com.scgo.app.domain.academicYearOf(date)))
                            } else {
                                marks.add(MarkItem(date.toEpochDay(), subject, value, a.optInt("weight", 1), typeName.ifBlank { name }, name))
                            }
                        }
                    }
                }

                val s = parseHm(l.optString("startTime")) ?: continue
                val e = parseHm(l.optString("endTime")) ?: continue
                out.add(LessonEntity(
                    origin = "netschool",
                    dayOfWeek = date.dayOfWeek.value,
                    epochDay = date.toEpochDay(),
                    number = l.optInt("number", j + 1),
                    subject = subject,
                    room = l.optString("room").takeIf { it != "null" }.orEmpty(),
                    teacher = "", // в ответе дневника имя учителя не приходит — см. teacherOf()
                    startMin = s,
                    endMin = e,
                ))
            }
        }
        return NsWeek(out, hw, marks, finals, assign)
    }

    /** Имя учителя по заданию (карточка задания). Пустая строка, если сервер его не отдал. */
    /**
     * Отчёт «Итоговые отметки» — тем же путём, что и сайт: фильтры, постановка в очередь,
     * ожидание готовности по WebSocket (SignalR) и скачивание HTML.
     */
    fun totalMarks(): List<FinalMark> {
        var step = "фильтры"
        try {
            val sources = JSONObject(exec(req("reports/studenttotalmarks"))).getJSONArray("filterSources")
            val selected = org.json.JSONArray()
            for (i in 0 until sources.length()) {
                val f = sources.getJSONObject(i)
                val value = f.optString("defaultValue").takeIf { it.isNotBlank() && it != "null" }
                    ?: f.optJSONArray("items")?.optJSONObject(0)?.optString("value") ?: continue
                selected.put(JSONObject().put("filterId", f.getString("filterId")).put("filterValue", value))
            }
            step = "очередь"
            val body = JSONObject().put("selectedData", selected).put("params", org.json.JSONArray())
                .toString().toRequestBody("application/json".toMediaType())
            val task = JSONObject(exec(req("reports/studenttotalmarks/queue").post(body))).get("taskId")

            step = "ожидание"
            val done = java.util.concurrent.CountDownLatch(1)
            var file: String? = null
            var fail: String? = null
            val end = "\u001e"
            val socket = http.newWebSocket(
                req("signalr/queueHub?access_token=" + java.net.URLEncoder.encode(token.orEmpty(), "UTF-8")).build(),
                object : okhttp3.WebSocketListener() {
                    override fun onOpen(webSocket: okhttp3.WebSocket, response: okhttp3.Response) {
                        webSocket.send("{\"protocol\":\"json\",\"version\":1}$end")
                    }
                    override fun onMessage(webSocket: okhttp3.WebSocket, text: String) {
                        text.split(end).filter { it.isNotBlank() }.forEach { part ->
                            val m = JSONObject(part)
                            if (m.length() == 0) { // ответ на рукопожатие
                                val call = JSONObject().put("type", 1).put("target", "StartTask")
                                    .put("invocationId", "0").put("arguments", org.json.JSONArray().put(task))
                                webSocket.send(call.toString() + end)
                            }
                            val a = m.optJSONArray("arguments")?.optJSONObject(0)
                            when (m.optString("target").lowercase()) {
                                "complete" -> { file = a?.optString("data")?.ifBlank { a.optString("Data") }; done.countDown() }
                                "error" -> { fail = a?.toString() ?: part; done.countDown() }
                            }
                        }
                    }
                    override fun onFailure(webSocket: okhttp3.WebSocket, t: Throwable, response: okhttp3.Response?) {
                        fail = "соединение ${response?.code ?: t.javaClass.simpleName}"; done.countDown()
                    }
                },
            )
            val ready = done.await(30, TimeUnit.SECONDS)
            socket.cancel()
            val id = file?.takeIf { it.isNotBlank() } ?: error(fail ?: if (ready) "пустой ответ" else "сервер не ответил за 30 с")

            step = "разбор"
            val marks = parseTotalMarks(exec(req("files/$id")), com.scgo.app.domain.academicYearOf(LocalDate.now()))
            NsReport.error = if (marks.isEmpty()) "Отчёт загружен, но отметок в нём не найдено" else null
            return marks
        } catch (e: Exception) {
            NsReport.error = "Отчёт с итоговыми: $step — ${e.message ?: e.javaClass.simpleName}"
            return emptyList()
        }
    }

    fun teacherOf(assignmentId: Int): String = runCatching {
        val o = JSONObject(exec(req("student/diary/assigns/$assignmentId?studentId=$studentId")))
        val t = o.optJSONArray("teachers")
        val first = if (t != null && t.length() > 0) t.get(0) else null
        when (first) {
            is JSONObject -> first.optString("name").ifBlank { first.optString("fio") }
            is String -> first
            else -> o.optJSONObject("teacher")?.optString("name").orEmpty()
        }.trim()
    }.getOrDefault("")

    companion object {
        fun normalizeUrl(raw: String): String {
            var u = raw.trim()
            if (u.isEmpty()) throw IllegalArgumentException("Адрес сервера пуст")
            if (!u.contains("://")) u = "https://$u"
            u = u.replaceFirst("http://", "https://")
            u = u.trimEnd('/')
            if (u.endsWith("/webapi")) u = u.removeSuffix("/webapi")
            return u
        }

        private fun md5Hex(bytes: ByteArray): String =
            MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
