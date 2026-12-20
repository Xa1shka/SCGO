package com.scgo.app.data.net

import com.scgo.app.data.db.LessonEntity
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
            .header("User-Agent", "SCGO/${com.scgo.app.BuildConfig.VERSION_NAME}")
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

    /** Уроки за [start]..[end] включительно (обычно неделя). */
    fun diary(start: LocalDate, end: LocalDate): List<LessonEntity> {
        val body = exec(req("student/diary?studentId=$studentId&yearId=$yearId&weekStart=$start&weekEnd=$end"))
        val days = JSONObject(body).optJSONArray("weekDays") ?: return emptyList()
        val out = mutableListOf<LessonEntity>()
        for (i in 0 until days.length()) {
            val d = days.getJSONObject(i)
            val date = runCatching { LocalDate.parse(d.getString("date").take(10)) }.getOrNull() ?: continue
            val ls = d.optJSONArray("lessons") ?: continue
            for (j in 0 until ls.length()) {
                val l = ls.getJSONObject(j)
                val s = parseHm(l.optString("startTime")) ?: continue
                val e = parseHm(l.optString("endTime")) ?: continue
                val subject = l.optString("subjectName").trim()
                if (subject.isEmpty()) continue
                out.add(LessonEntity(
                    origin = "netschool",
                    dayOfWeek = date.dayOfWeek.value,
                    epochDay = date.toEpochDay(),
                    number = l.optInt("number", j + 1),
                    subject = subject,
                    room = l.optString("room").takeIf { it != "null" }.orEmpty(),
                    teacher = "", // в ответе дневника имя учителя не приходит
                    startMin = s,
                    endMin = e,
                ))
            }
        }
        return out
    }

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
