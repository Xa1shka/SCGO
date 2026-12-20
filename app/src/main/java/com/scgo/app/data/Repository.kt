@file:OptIn(ExperimentalCoroutinesApi::class)

package com.scgo.app.data

import android.content.Context
import com.scgo.app.data.db.BellEntity
import com.scgo.app.data.db.LessonEntity
import com.scgo.app.data.db.ScgoDatabase
import com.scgo.app.data.net.AuthExpiredException
import com.scgo.app.data.net.HttpStatusException
import com.scgo.app.data.net.MoyaShkolaClient
import com.scgo.app.data.net.NetSchoolAuthException
import com.scgo.app.data.net.NetSchoolClient
import com.scgo.app.data.secure.SecureStore
import com.scgo.app.data.settings.SettingsStore
import com.scgo.app.data.sync.SyncScheduler
import com.scgo.app.notify.Notifier
import com.scgo.app.notify.ScgoRefresh
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.net.ssl.SSLException

data class SyncOutcome(val ok: Boolean, val message: String, val retryable: Boolean = false)

class ScheduleRepository(
    private val appContext: Context,
    private val db: ScgoDatabase,
    private val settings: SettingsStore,
    private val secure: SecureStore,
) {
    private val syncLock = Mutex()

    // ---------- чтение ----------

    fun observeLessons(date: LocalDate): Flow<List<Lesson>> =
        settings.flow.map { it.source }.distinctUntilChanged().flatMapLatest { src ->
            val origin = src.origin ?: return@flatMapLatest flowOf(emptyList<Lesson>())
            combine(
                db.lessons().observeDay(origin, date.dayOfWeek.value, date.toEpochDay()),
                db.bells().observeAll(),
            ) { rows, bells ->
                val bm = bells.associateBy { it.number }
                rows.map { it.toDomain(bm) }.sortedBy { it.startMin }
            }
        }

    fun observeBells(): Flow<List<BellEntity>> = db.bells().observeAll()
    suspend fun loadBells(): List<BellEntity> = db.bells().getAll().ifEmpty { defaultBells() }

    private fun LessonEntity.toDomain(bells: Map<Int, BellEntity>): Lesson {
        var s = startMin
        var e = endMin
        if (s < 0 || e < 0) {
            val b = bells[number] ?: defaultBells(number).first()
            s = b.startMin
            e = b.endMin
        }
        return Lesson(id, number, subject, room, teacher, s, e)
    }

    // ---------- собственное расписание ----------

    suspend fun useCustom(className: String, days: Int) {
        disconnectAccounts()
        settings.setClassAndDays(className, days)
        if (db.bells().getAll().isEmpty()) db.bells().upsertAll(defaultBells())
        settings.setSource(Source.CUSTOM)
        ScgoRefresh.request(appContext)
    }

    suspend fun saveCustomLesson(
        id: Long, days: Set<Int>, number: Int, subject: String, room: String, teacher: String,
    ) {
        fun entity(dow: Int, id: Long = 0) = LessonEntity(
            id = id, origin = "custom", dayOfWeek = dow, epochDay = null, number = number,
            subject = subject.trim(), room = room.trim(), teacher = teacher.trim(), startMin = -1, endMin = -1,
        )
        if (id > 0) db.lessons().update(entity(days.first(), id))
        else days.forEach { db.lessons().insert(entity(it)) }
        ScgoRefresh.request(appContext)
    }

    suspend fun deleteLesson(id: Long) { db.lessons().delete(id); ScgoRefresh.request(appContext) }
    suspend fun saveBells(list: List<BellEntity>) { db.bells().replaceAll(list); ScgoRefresh.request(appContext) }

    /** Изменения настроек (напоминания, цвета, «живое» уведомление) — пересчитать виджеты и будильник. */
    fun refreshAfterSettings() = ScgoRefresh.request(appContext)

    // ---------- аккаунты ----------

    suspend fun connectNetSchool(url: String, schoolId: Int, schoolName: String, user: String, password: String) {
        withContext(Dispatchers.IO) {
            val client = NetSchoolClient(url)
            client.login(user, password, schoolId) // реальная проверка: без успешного входа дальше не идём
            disconnectAccounts()
            secure.put("ns_url", client.baseUrl)
            secure.put("ns_school", schoolId.toString())
            secure.put("ns_user", user)
            secure.put("ns_pass", password)
            settings.setSource(Source.NETSCHOOL, "$schoolName · $user")
            if (settings.flow.first().autoSync) SyncScheduler.enable(appContext)
        }
    }

    suspend fun connectMosh(cookies: String?) {
        withContext(Dispatchers.IO) {
            val token = MoyaShkolaClient.tokenFromCookies(cookies)
                ?: throw IllegalStateException(
                    "Не удалось получить сессию «Моей школы». Убедитесь, что вы вошли в дневник. " +
                        "Если вход выполнен, а ошибка повторяется — для вашего аккаунта интеграция недоступна."
                )
            val client = MoyaShkolaClient(token)
            val sid = client.studentId()
            client.schedule(sid, LocalDate.now()) // проверка, что запросы реально работают
            disconnectAccounts()
            secure.put("mosh_token", token)
            secure.put("mosh_student", sid)
            settings.setSource(Source.MOSH, "Моя школа")
            if (settings.flow.first().autoSync) SyncScheduler.enable(appContext)
        }
    }

    /** Отключает электронный дневник: удаляет секреты и скачанное расписание. */
    suspend fun disconnectAccounts() {
        secure.clearAll()
        db.lessons().clearOrigin("netschool")
        db.lessons().clearOrigin("mosh")
        SyncScheduler.disable(appContext)
    }

    suspend fun disconnectToCustom() {
        disconnectAccounts()
        if (db.bells().getAll().isEmpty()) db.bells().upsertAll(defaultBells())
        settings.setSource(Source.CUSTOM)
        ScgoRefresh.request(appContext)
    }

    suspend fun setAutoSync(v: Boolean) {
        settings.setAutoSync(v)
        val src = settings.flow.first().source
        if (v && src.synced) SyncScheduler.enable(appContext) else SyncScheduler.disable(appContext)
    }

    // ---------- синхронизация ----------

    suspend fun syncNow(): SyncOutcome {
        val s: AppSettings = settings.flow.first()
        if (!s.source.synced) return SyncOutcome(true, "Синхронизация не требуется")
        return syncLock.withLock {
            try {
                val origin = s.source.origin!!
                val today = LocalDate.now().toEpochDay()
                val before = withContext(Dispatchers.IO) { db.lessons().fromDay(origin, today) }
                val n = withContext(Dispatchers.IO) {
                    if (s.source == Source.NETSCHOOL) syncNetSchool() else syncMosh()
                }
                settings.setLastSync(System.currentTimeMillis())
                val after = withContext(Dispatchers.IO) { db.lessons().fromDay(origin, today) }
                // Первую синхронизацию (before пуст) не считаем «изменением».
                if (s.changesOn && before.isNotEmpty()) Notifier.changes(appContext, diff(before, after))
                ScgoRefresh.request(appContext)
                SyncOutcome(true, "Обновлено, уроков: $n")
            } catch (e: Exception) {
                SyncOutcome(false, friendlyError(e), retryable = e is IOException)
            }
        }
    }

    /** Человекочитаемый список отличий: отмена, перенос, смена кабинета, новый урок. */
    private fun diff(before: List<LessonEntity>, after: List<LessonEntity>): List<String> {
        fun key(l: LessonEntity) = (l.epochDay ?: 0L) to l.number
        val b = before.associateBy(::key)
        val a = after.associateBy(::key)
        val out = mutableListOf<String>()
        fun day(e: Long): String {
            val d = LocalDate.ofEpochDay(e)
            return "%02d.%02d".format(d.dayOfMonth, d.monthValue)
        }
        val removed = b.filterKeys { it !in a }.values.toMutableList()
        val added = a.filterKeys { it !in b }.values.toMutableList()
        // Перенос: тот же предмет в тот же день исчез с одного номера и появился на другом.
        val iter = removed.iterator()
        while (iter.hasNext()) {
            val r = iter.next()
            val m = added.firstOrNull { it.epochDay == r.epochDay && it.subject.equals(r.subject, true) }
            if (m != null) {
                out += "${day(r.epochDay ?: 0)}: «${r.subject}» перенесён с ${r.number}-го урока на ${m.number}-й"
                added.remove(m); iter.remove()
            }
        }
        removed.forEach { out += "${day(it.epochDay ?: 0)}: отменён ${it.number}-й урок — ${it.subject}" }
        added.forEach { out += "${day(it.epochDay ?: 0)}: новый ${it.number}-й урок — ${it.subject}" }
        for ((k, n) in a) {
            val o = b[k] ?: continue
            if (!o.subject.equals(n.subject, true)) out += "${day(k.first)}: ${n.number}-й урок заменён: ${o.subject} → ${n.subject}"
            else if (o.room != n.room && n.room.isNotBlank()) out += "${day(k.first)}: ${n.subject} — кабинет ${o.room.ifBlank { "?" }} → ${n.room}"
        }
        return out
    }

    private suspend fun syncNetSchool(): Int {
        val url = secure.get("ns_url"); val user = secure.get("ns_user")
        val pass = secure.get("ns_pass"); val school = secure.get("ns_school")?.toIntOrNull()
        if (url == null || user == null || pass == null || school == null) {
            throw NetSchoolAuthException("Данные входа не найдены. Подключите аккаунт заново.")
        }
        val client = NetSchoolClient(url)
        client.login(user, pass, school)
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var count = 0
        for (w in 0..3) {
            val ws = monday.plusWeeks(w.toLong())
            val we = ws.plusDays(6)
            val rows = client.diary(ws, we) // при ошибке сети исключение — старые данные остаются
            db.lessons().replaceRange("netschool", ws.toEpochDay(), we.toEpochDay(), rows)
            count += rows.size
        }
        return count
    }

    private suspend fun syncMosh(): Int {
        val token = secure.get("mosh_token"); val sid = secure.get("mosh_student")
        if (token == null || sid == null) throw AuthExpiredException()
        val client = MoyaShkolaClient(token)
        val today = LocalDate.now()
        var count = 0
        for (d in 0..13) {
            val date = today.plusDays(d.toLong())
            val rows = client.schedule(sid, date)
            db.lessons().replaceRange("mosh", date.toEpochDay(), date.toEpochDay(), rows)
            count += rows.size
        }
        return count
    }

    companion object {
        fun defaultBells(only: Int? = null): List<BellEntity> {
            val all = (1..8).map { n ->
                val start = 8 * 60 + 30 + (n - 1) * 55
                BellEntity(n, start, start + 45)
            }
            return if (only == null) all else listOf(
                all.getOrNull(only - 1) ?: run {
                    val start = 8 * 60 + 30 + (only - 1) * 55
                    BellEntity(only, start.coerceAtMost(23 * 60), (start + 45).coerceAtMost(23 * 60 + 59))
                }
            )
        }

        fun friendlyError(e: Throwable): String = when (e) {
            is NetSchoolAuthException -> e.message ?: "Ошибка входа"
            is AuthExpiredException -> "Сессия истекла. Подключите аккаунт заново."
            is UnknownHostException -> "Сервер не найден. Проверьте адрес и подключение к интернету."
            is SocketTimeoutException -> "Сервер не отвечает. Попробуйте позже."
            is SSLException -> "Не удалось установить защищённое соединение с сервером."
            is HttpStatusException -> "Сервер ответил ошибкой (${e.code})."
            is IOException -> "Нет соединения с интернетом."
            is IllegalArgumentException -> "Неверный адрес сервера."
            is org.json.JSONException -> "Сервер вернул данные в неожиданном формате."
            else -> e.message ?: "Неизвестная ошибка"
        }
    }
}
