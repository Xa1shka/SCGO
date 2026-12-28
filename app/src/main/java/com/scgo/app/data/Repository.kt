@file:OptIn(ExperimentalCoroutinesApi::class)

package com.scgo.app.data

import android.content.Context
import com.scgo.app.data.db.BellEntity
import com.scgo.app.data.db.LessonEntity
import com.scgo.app.data.db.ScgoDatabase
import com.scgo.app.data.diary.DiaryStore
import com.scgo.app.data.net.AuthExpiredException
import com.scgo.app.data.net.HttpStatusException
import com.scgo.app.data.net.DiaryBundle
import com.scgo.app.data.net.DnevnikPortal
import com.scgo.app.data.net.DnevnikRuClient
import com.scgo.app.data.net.EljurClient
import com.scgo.app.data.net.MoyaShkolaClient
import com.scgo.app.data.net.NetSchoolAuthException
import com.scgo.app.data.net.NetSchoolClient
import com.scgo.app.data.secure.SecureStore
import com.scgo.app.data.settings.SettingsStore
import com.scgo.app.data.sync.SyncScheduler
import com.scgo.app.notify.Notifier
import com.scgo.app.notify.ScgoRefresh
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.DiaryData
import com.scgo.app.domain.FinalMark
import com.scgo.app.domain.HomeworkItem
import com.scgo.app.domain.MarkItem
import com.scgo.app.domain.TeacherItem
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
    val diary: DiaryStore,
) {
    private val syncLock = Mutex()

    // ---------- чтение ----------

    fun observeLessons(date: LocalDate): Flow<List<Lesson>> =
        settings.flow.map { it.source }.distinctUntilChanged().flatMapLatest { src ->
            val origin = src.origin ?: return@flatMapLatest flowOf(emptyList<Lesson>())
            combine(
                db.lessons().observeDay(origin, date.dayOfWeek.value, date.toEpochDay()),
                // уроки, добавленные вручную поверх расписания дневника
                if (origin == "custom") flowOf(emptyList()) else db.lessons().observeDay("extra", date.dayOfWeek.value, date.toEpochDay()),
                db.bells().observeAll(),
            ) { rows, extra, bells ->
                val bm = bells.associateBy { it.number }
                (rows + extra).map { it.toDomain(bm) }.sortedWith(compareBy({ it.startMin }, { it.number }))
            }
        }

    fun observeBells(): Flow<List<BellEntity>> = db.bells().observeAll()
    /** Дни, на которые у источника есть уроки (с даты [from]) — по ним определяются каникулы. */
    suspend fun lessonDays(origin: String, from: LocalDate): Set<LocalDate> =
        db.lessons().fromDay(origin, from.toEpochDay()).mapNotNull { it.epochDay }.map { LocalDate.ofEpochDay(it) }.toSet()

    suspend fun loadBells(): List<BellEntity> = db.bells().getAll().ifEmpty { defaultBells() }

    private fun LessonEntity.toDomain(bells: Map<Int, BellEntity>): Lesson {
        var s = startMin
        var e = endMin
        if (s < 0 || e < 0) {
            val b = bells[number] ?: defaultBells(number).first()
            s = b.startMin
            e = b.endMin
        }
        return Lesson(id, number, subject, room, teacher, s, e, manual = origin == "extra", ownTime = startMin >= 0 && endMin >= 0)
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
        startMin: Int = -1, endMin: Int = -1,
    ) {
        fun entity(dow: Int, id: Long = 0) = LessonEntity(
            id = id, origin = "custom", dayOfWeek = dow, epochDay = null, number = number,
            subject = subject.trim(), room = room.trim(), teacher = teacher.trim(), startMin = startMin, endMin = endMin,
        )
        if (id > 0) db.lessons().update(entity(days.first(), id))
        else days.forEach { db.lessons().insert(entity(it)) }
        ScgoRefresh.request(appContext)
    }

    /** Урок, добавленный вручную на конкретную дату (для подключённого дневника). Синхронизация его не трогает. */
    suspend fun saveExtraLesson(id: Long, date: LocalDate, number: Int, subject: String, room: String, teacher: String, startMin: Int = -1, endMin: Int = -1) {
        val e = LessonEntity(
            id = id, origin = "extra", dayOfWeek = date.dayOfWeek.value, epochDay = date.toEpochDay(), number = number,
            subject = subject.trim(), room = room.trim(), teacher = teacher.trim(), startMin = startMin, endMin = endMin,
        )
        if (id > 0) db.lessons().update(e) else db.lessons().insert(e)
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
            settings.setSource(Source.NETSCHOOL, schoolName)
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

    suspend fun connectEljur(domain: String, user: String, password: String) {
        withContext(Dispatchers.IO) {
            val client = EljurClient(domain)
            client.login(user, password) // реальная проверка входа
            disconnectAccounts()
            secure.put("elj_vendor", client.vendor)
            secure.put("elj_user", user)
            secure.put("elj_pass", password)
            settings.setSource(Source.ELJUR, client.accountTitle.ifBlank { "${client.vendor}.eljur.ru" })
            if (settings.flow.first().autoSync) SyncScheduler.enable(appContext)
        }
    }

    private fun portalOf(s: Source) = when (s) {
        Source.MOSREG -> DnevnikPortal.MOSREG
        Source.KUNDELIK -> DnevnikPortal.KUNDELIK
        else -> DnevnikPortal.DNEVNIK
    }

    suspend fun connectDnevnik(token: String?, portal: DnevnikPortal = DnevnikPortal.DNEVNIK) {
        withContext(Dispatchers.IO) {
            val t = token?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Не удалось получить доступ к порталу. Войдите на странице и дождитесь возврата в приложение.")
            val ctx = DnevnikRuClient(t, portal).context() // проверка: токен реально работает
            disconnectAccounts()
            secure.put("dn_token", t)
            settings.setSource(when (portal) {
                DnevnikPortal.MOSREG -> Source.MOSREG
                DnevnikPortal.KUNDELIK -> Source.KUNDELIK
                else -> Source.DNEVNIK
            }, ctx.title.ifBlank { portal.title })
            if (settings.flow.first().autoSync) SyncScheduler.enable(appContext)
        }
    }

    /** Отключает электронный дневник: удаляет секреты и скачанное расписание. */
    suspend fun disconnectAccounts() {
        secure.clearAll()
        db.lessons().clearOrigin("netschool")
        db.lessons().clearOrigin("mosh")
        db.lessons().clearOrigin("eljur")
        db.lessons().clearOrigin("dnevnik")
        db.lessons().clearOrigin("mosreg")
        diary.clear("netschool")
        diary.clear("mosh")
        diary.clear("eljur")
        diary.clear("dnevnik")
        diary.clear("mosreg")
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
                val (n, note) = withContext(Dispatchers.IO) {
                    when (s.source) {
                        Source.NETSCHOOL -> syncNetSchool()
                        Source.ELJUR -> syncEljur()
                        Source.DNEVNIK, Source.MOSREG, Source.KUNDELIK -> syncDnevnik(s.source)
                        else -> syncMosh()
                    }
                }
                settings.setLastSync(System.currentTimeMillis())
                val after = withContext(Dispatchers.IO) { db.lessons().fromDay(origin, today) }
                // Первую синхронизацию (before пуст) не считаем «изменением».
                if (s.changesOn && before.isNotEmpty()) Notifier.changes(appContext, diff(before, after))
                ScgoRefresh.request(appContext)
                SyncOutcome(true, "Обновлено, уроков: $n" + (note?.let { ". $it" } ?: ""))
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

    private val noDiaryNote = "Домашку и оценки загрузить не удалось — расписание обновлено"

    /** Заменяет данные за [fromDay] и позже новыми, более старые оставляет как были. */
    private fun mergeMarks(old: List<MarkItem>, fresh: List<MarkItem>, fromDay: Long): List<MarkItem> =
        (old.filter { it.epochDay < fromDay } + fresh).distinct().sortedByDescending { it.epochDay }

    private suspend fun syncNetSchool(): Pair<Int, String?> {
        val url = secure.get("ns_url"); val user = secure.get("ns_user")
        val pass = secure.get("ns_pass"); val school = secure.get("ns_school")?.toIntOrNull()
        if (url == null || user == null || pass == null || school == null) {
            throw NetSchoolAuthException("Данные входа не найдены. Подключите аккаунт заново.")
        }
        val client = NetSchoolClient(url)
        client.login(user, pass, school)
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var count = 0
        val hw = mutableListOf<HomeworkItem>()
        val marks = mutableListOf<MarkItem>()
        val finals = mutableListOf<FinalMark>()
        val assign = linkedMapOf<String, Int>()
        for (w in 0..3) {
            val ws = monday.plusWeeks(w.toLong())
            val we = ws.plusDays(6)
            val wk = client.week(ws, we) // при ошибке сети исключение — старые данные остаются
            db.lessons().replaceRange("netschool", ws.toEpochDay(), we.toEpochDay(), wk.lessons)
            count += wk.lessons.size
            hw += wk.homework; marks += wk.marks; finals += wk.finals
            wk.assignBySubject.forEach { (k, v) -> assign.putIfAbsent(k, v) }
        }
        // Прошлые недели нужны только для оценок. Сбой тут не должен ломать расписание.
        val pastFrom = monday.minusWeeks(8)
        var diaryOk = true
        runCatching {
            for (w in 1L..8L) {
                val ws = monday.minusWeeks(w)
                val wk = client.week(ws, ws.plusDays(6))
                hw += wk.homework; marks += wk.marks; finals += wk.finals
                wk.assignBySubject.forEach { (k, v) -> assign.putIfAbsent(k, v) }
            }
        }.onFailure { diaryOk = false }
        finals += client.totalMarks()

        runCatching {
            val old = diary.read("netschool")
            // Учителя: берём ранее найденных, недостающих спрашиваем у сервера (не больше 25 запросов).
            val known = old.teachers.associate { it.subject to it.name }.toMutableMap()
            var budget = 25
            for ((subject, id) in assign) {
                if (known[subject].isNullOrBlank() && budget > 0) {
                    budget--
                    val n = client.teacherOf(id)
                    if (n.isNotBlank()) known[subject] = n
                }
            }
            val fromDay = pastFrom.toEpochDay()
            diary.save("netschool", DiaryData(
                homework = hw.distinct().sortedBy { it.epochDay },
                marks = if (diaryOk) mergeMarks(old.marks, marks.distinct(), fromDay) else (old.marks + marks).distinct().sortedByDescending { it.epochDay },
                finals = (old.finals + finals).distinctBy { Triple(it.subject, it.period, it.year) }.sortedBy { it.subject },
                teachers = known.map { TeacherItem(it.key, it.value) }.filter { it.name.isNotBlank() }.sortedBy { it.subject },
                updatedMs = System.currentTimeMillis(),
            ))
        }.onFailure { return count to noDiaryNote }
        return count to (if (diaryOk) null else "Часть прошлых недель с оценками загрузить не удалось")
    }

    /** Сохраняет скачанное: уроки — по диапазону, дневник — слиянием с уже имеющимся. */
    private suspend fun saveBundle(origin: String, b: DiaryBundle, lessonsFrom: LocalDate, lessonsTo: LocalDate, marksFrom: LocalDate) {
        db.lessons().replaceRange(origin, lessonsFrom.toEpochDay(), lessonsTo.toEpochDay(), b.lessons)
        val old = diary.read(origin)
        val teachers = linkedMapOf<String, String>()
        old.teachers.forEach { teachers[it.subject] = it.name }
        teachers.putAll(b.teachers)
        diary.save(origin, DiaryData(
            homework = (old.homework.filter { it.epochDay < lessonsFrom.minusWeeks(1).toEpochDay() } + b.homework).distinct().sortedBy { it.epochDay },
            marks = mergeMarks(old.marks, b.marks, marksFrom.toEpochDay()),
            finals = (b.finals + old.finals).distinctBy { Triple(it.subject, it.period, it.year) }.sortedBy { it.subject },
            teachers = teachers.map { TeacherItem(it.key, it.value) }.filter { it.name.isNotBlank() }.sortedBy { it.subject },
            updatedMs = System.currentTimeMillis(),
        ))
    }

    private suspend fun syncEljur(): Pair<Int, String?> {
        val vendor = secure.get("elj_vendor"); val user = secure.get("elj_user"); val pass = secure.get("elj_pass")
        if (vendor == null || user == null || pass == null) throw NetSchoolAuthException("Данные входа не найдены. Подключите аккаунт заново.")
        val client = EljurClient(vendor)
        client.login(user, pass)
        val today = LocalDate.now()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val to = monday.plusWeeks(4).minusDays(1)
        val marksFrom = today.minusDays(90)
        // неделя назад — только ради домашки; уроки сохраняются с понедельника этой недели
        val b = client.bundle(monday.minusWeeks(1), to, marksFrom)
        saveBundle("eljur", b, monday, to, marksFrom)
        return b.lessons.size to b.note
    }

    private suspend fun syncDnevnik(source: Source): Pair<Int, String?> {
        val token = secure.get("dn_token") ?: throw AuthExpiredException()
        val client = DnevnikRuClient(token, portalOf(source))
        val ctx = client.context()
        val today = LocalDate.now()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val to = monday.plusWeeks(4).minusDays(1)
        val marksFrom = today.minusDays(90)
        val b = client.bundle(ctx, monday, to, marksFrom)
        saveBundle(source.origin!!, b, monday, to, marksFrom)
        return b.lessons.size to b.note
    }

    private suspend fun syncMosh(): Pair<Int, String?> {
        val token = secure.get("mosh_token"); val sid = secure.get("mosh_student")
        if (token == null || sid == null) throw AuthExpiredException()
        val client = MoyaShkolaClient(token)
        val today = LocalDate.now()
        var count = 0
        val teachers = linkedMapOf<String, String>()
        for (d in 0..13) {
            val date = today.plusDays(d.toLong())
            val rows = client.schedule(sid, date)
            db.lessons().replaceRange("mosh", date.toEpochDay(), date.toEpochDay(), rows)
            count += rows.size
            rows.forEach { if (it.teacher.isNotBlank()) teachers.putIfAbsent(it.subject, it.teacher) }
        }
        val old = diary.read("mosh")
        var failed = 0
        val hw = runCatching { client.homework(sid, today.minusDays(7), today.plusDays(14)) }.onFailure { failed++ }.getOrNull()
        val marksFrom = today.minusDays(90)
        val marks = runCatching { client.marks(sid, marksFrom, today) }.onFailure { failed++ }.getOrNull()
        val finals = runCatching { client.finals(sid) }.onFailure { failed++ }.getOrNull()
        old.teachers.forEach { teachers.putIfAbsent(it.subject, it.name) }
        diary.save("mosh", DiaryData(
            homework = (hw ?: old.homework).distinct().sortedBy { it.epochDay },
            marks = if (marks != null) mergeMarks(old.marks, marks.distinct(), marksFrom.toEpochDay()) else old.marks,
            finals = if (!finals.isNullOrEmpty()) finals.distinct().sortedBy { it.subject } else old.finals,
            teachers = teachers.map { TeacherItem(it.key, it.value) }.sortedBy { it.subject },
            updatedMs = System.currentTimeMillis(),
        ))
        return count to (if (failed == 3) noDiaryNote else null)
    }

    // ---------- история: прошлые недели учебного года ----------

    private val histPrefs get() = appContext.getSharedPreferences("scgo_hist", Context.MODE_PRIVATE)

    /** Начало текущего учебного года: 1 сентября. */
    private fun yearStart(today: LocalDate): LocalDate =
        LocalDate.of(if (today.monthValue >= 9) today.year else today.year - 1, 9, 1)

    /** Нужно ли подгрузить прошлые недели автоматически (ещё ни разу не удавалось и последняя попытка была давно). */
    suspend fun historyDue(): Boolean {
        val origin = settings.flow.first().source.origin ?: return false
        if (histPrefs.getLong("ok_$origin", 0L) > 0L) return false
        return System.currentTimeMillis() - histPrefs.getLong("try_$origin", 0L) > 6 * 3600_000L
    }

    /** Прошлые уроки, оценки и итоговые с начала учебного года (1 сентября) по вчерашнюю неделю. */
    suspend fun syncHistory(): SyncOutcome {
        val s: AppSettings = settings.flow.first()
        if (!s.source.synced) return SyncOutcome(true, "Для собственного расписания история не нужна")
        return syncLock.withLock {
            val origin = s.source.origin!!
            histPrefs.edit().putLong("try_$origin", System.currentTimeMillis()).apply()
            try {
                val today = LocalDate.now()
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val from = yearStart(today).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val to = monday.minusDays(1)
                if (from.isAfter(to)) return@withLock SyncOutcome(true, "Прошлых недель пока нет")
                val (n, note) = withContext(Dispatchers.IO) {
                    when (s.source) {
                        Source.NETSCHOOL -> historyNetSchool(from, to)
                        Source.ELJUR -> historyEljur(from, to, today)
                        Source.DNEVNIK, Source.MOSREG, Source.KUNDELIK -> historyDnevnik(s.source, from, to, today)
                        else -> historyMosh(from, to, today)
                    }
                }
                if (note == null) histPrefs.edit().putLong("ok_$origin", System.currentTimeMillis()).apply()
                ScgoRefresh.request(appContext)
                SyncOutcome(true, "Прошлые недели загружены, уроков: $n" + (note?.let { ". $it" } ?: ""))
            } catch (e: Exception) {
                SyncOutcome(false, friendlyError(e), retryable = e is IOException)
            }
        }
    }

    /**
     * Оценки и итоговые за прошлый учебный год ([year] — год начала, 2025 = 2025/26), если дневник их отдаёт.
     * Уроки и домашка прошлых лет не нужны, поэтому грузятся только оценки.
     */
    suspend fun syncPastYear(year: Int): SyncOutcome {
        val s: AppSettings = settings.flow.first()
        if (!s.source.synced) return SyncOutcome(true, "Для собственного расписания прошлые годы не нужны")
        return syncLock.withLock {
            try {
                val today = LocalDate.now()
                val curY = com.scgo.app.domain.academicYearOf(today)
                if (year >= curY) return@withLock SyncOutcome(true, "Это текущий учебный год")
                val origin = s.source.origin!!
                val from = LocalDate.of(year, 9, 1)
                val to = LocalDate.of(year + 1, 8, 31)
                fun count(): Int = diary.read(origin).let { d ->
                    d.marks.count { com.scgo.app.domain.academicYearOfDay(it.epochDay) == year } +
                        d.finals.count { (if (it.year > 0) it.year else curY) == year }
                }
                val before = count()
                val note = withContext(Dispatchers.IO) {
                    when (s.source) {
                        Source.NETSCHOOL -> pastNetSchool(from, to, curY - year)
                        Source.ELJUR -> pastEljur(from)
                        Source.DNEVNIK, Source.MOSREG, Source.KUNDELIK -> pastDnevnik(s.source, from)
                        else -> pastMosh(from, to)
                    }
                }
                val got = count() - before
                ScgoRefresh.request(appContext)
                val label = com.scgo.app.domain.yearLabel(year)
                SyncOutcome(true, if (got > 0) "Оценки за $label загружены: $got" + (note?.let { ". $it" } ?: "")
                else "За $label дневник не отдал оценок. Возможно, он не хранит этот год для вашего аккаунта.")
            } catch (e: Exception) {
                SyncOutcome(false, friendlyError(e), retryable = e is IOException)
            }
        }
    }

    private suspend fun pastNetSchool(from: LocalDate, to: LocalDate, back: Int): String? {
        val url = secure.get("ns_url"); val user = secure.get("ns_user")
        val pass = secure.get("ns_pass"); val school = secure.get("ns_school")?.toIntOrNull()
        if (url == null || user == null || pass == null || school == null) {
            throw NetSchoolAuthException("Данные входа не найдены. Подключите аккаунт заново.")
        }
        val client = NetSchoolClient(url)
        client.login(user, pass, school)
        val yid = client.yearIdFor(from.year) ?: client.yearIdBack(back)
        val marks = mutableListOf<MarkItem>(); val finals = mutableListOf<FinalMark>()
        var failed = 0; var weeks = 0; var lastErr: Exception? = null
        var ws = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        while (!ws.isAfter(to)) {
            weeks++
            try {
                val wk = client.week(ws, ws.plusDays(6), yid)
                marks += wk.marks; finals += wk.finals
            } catch (e: NetSchoolAuthException) { throw e
            } catch (e: AuthExpiredException) { throw e
            } catch (e: Exception) { failed++; lastErr = e }
            ws = ws.plusWeeks(1)
        }
        if (failed >= weeks) throw (lastErr ?: IOException("Нет соединения с интернетом."))
        addToDiary("netschool", emptyList(), marks.distinct(), finals.distinct(), emptyMap())
        return if (failed > 0) "Часть недель загрузить не удалось" else null
    }

    private suspend fun pastEljur(from: LocalDate): String? {
        val vendor = secure.get("elj_vendor"); val user = secure.get("elj_user"); val pass = secure.get("elj_pass")
        if (vendor == null || user == null || pass == null) throw NetSchoolAuthException("Данные входа не найдены. Подключите аккаунт заново.")
        val client = EljurClient(vendor)
        client.login(user, pass)
        // Расписание берём на одну неделю (оно не нужно), оценки — с начала нужного года.
        val b = client.bundle(from, from.plusDays(6), from)
        addToDiary("eljur", emptyList(), b.marks, b.finals, emptyMap())
        return b.note
    }

    private suspend fun pastDnevnik(source: Source, from: LocalDate): String? {
        val token = secure.get("dn_token") ?: throw AuthExpiredException()
        val client = DnevnikRuClient(token, portalOf(source))
        val ctx = client.context()
        val b = client.bundle(ctx, from, from.plusDays(6), from)
        addToDiary(source.origin!!, emptyList(), b.marks, b.finals, emptyMap())
        return b.note
    }

    private suspend fun pastMosh(from: LocalDate, to: LocalDate): String? {
        val token = secure.get("mosh_token"); val sid = secure.get("mosh_student")
        if (token == null || sid == null) throw AuthExpiredException()
        val client = MoyaShkolaClient(token)
        var fail = 0
        val marks = runCatching { client.marks(sid, from, to) }.onFailure { fail++ }.getOrNull().orEmpty()
        val finals = runCatching { client.finals(sid) }.onFailure { fail++ }.getOrNull().orEmpty()
        addToDiary("mosh", emptyList(), marks.distinct(), finals.distinct(), emptyMap())
        return if (fail > 0) "Часть данных загрузить не удалось" else null
    }

    /** Добавляет скачанное к уже сохранённому дневнику, ничего не стирая. */
    private fun addToDiary(
        origin: String, hw: List<HomeworkItem>, marks: List<MarkItem>, finals: List<FinalMark>, teachers: Map<String, String>,
    ) {
        val old = diary.read(origin)
        val t = linkedMapOf<String, String>()
        teachers.forEach { (k, v) -> if (v.isNotBlank()) t[k] = v }
        old.teachers.forEach { t[it.subject] = it.name }
        diary.save(origin, DiaryData(
            homework = (old.homework + hw).distinct().sortedBy { it.epochDay },
            marks = (old.marks + marks).distinct().sortedByDescending { it.epochDay },
            finals = (finals + old.finals).distinctBy { Triple(it.subject, it.period, it.year) }.sortedBy { it.subject },
            teachers = t.map { TeacherItem(it.key, it.value) }.sortedBy { it.subject },
            updatedMs = System.currentTimeMillis(),
        ))
    }

    private suspend fun historyNetSchool(from: LocalDate, to: LocalDate): Pair<Int, String?> {
        val url = secure.get("ns_url"); val user = secure.get("ns_user")
        val pass = secure.get("ns_pass"); val school = secure.get("ns_school")?.toIntOrNull()
        if (url == null || user == null || pass == null || school == null) {
            throw NetSchoolAuthException("Данные входа не найдены. Подключите аккаунт заново.")
        }
        val client = NetSchoolClient(url)
        client.login(user, pass, school)
        var count = 0; var failed = 0; var lastErr: Exception? = null
        val hw = mutableListOf<HomeworkItem>(); val marks = mutableListOf<MarkItem>(); val finals = mutableListOf<FinalMark>()
        var ws = from
        while (!ws.isAfter(to)) {
            val we = ws.plusDays(6)
            try {
                val wk = client.week(ws, we)
                db.lessons().replaceRange("netschool", ws.toEpochDay(), we.toEpochDay(), wk.lessons)
                count += wk.lessons.size
                hw += wk.homework; marks += wk.marks; finals += wk.finals
            } catch (e: NetSchoolAuthException) { throw e
            } catch (e: AuthExpiredException) { throw e
            } catch (e: Exception) { failed++; lastErr = e }
            ws = ws.plusWeeks(1)
        }
        val weeks = java.time.temporal.ChronoUnit.WEEKS.between(from, to).toInt() + 1
        if (failed >= weeks) throw (lastErr ?: IOException("Нет соединения с интернетом."))
        finals += client.totalMarks()
        addToDiary("netschool", hw.distinct(), marks.distinct(), finals.distinct(), emptyMap())
        return count to (if (failed > 0) "Не удалось загрузить недель: $failed — нажмите загрузку ещё раз" else null)
    }

    private suspend fun historyEljur(from: LocalDate, to: LocalDate, today: LocalDate): Pair<Int, String?> {
        val vendor = secure.get("elj_vendor"); val user = secure.get("elj_user"); val pass = secure.get("elj_pass")
        if (vendor == null || user == null || pass == null) throw NetSchoolAuthException("Данные входа не найдены. Подключите аккаунт заново.")
        val client = EljurClient(vendor)
        client.login(user, pass)
        var count = 0; var failed = 0; var lastErr: Exception? = null
        var cs = from
        var first = true
        while (!cs.isAfter(to)) {
            val ce = minOf(cs.plusWeeks(4).minusDays(1), to)
            try {
                // оценки скачиваем один раз за весь период (на остальных кусках «с завтрашнего дня» = пусто)
                val b = client.bundle(cs, ce, if (first) from else today.plusDays(1))
                db.lessons().replaceRange("eljur", cs.toEpochDay(), ce.toEpochDay(), b.lessons)
                count += b.lessons.size
                addToDiary("eljur", b.homework, b.marks, b.finals, b.teachers)
                first = false
            } catch (e: AuthExpiredException) { throw e
            } catch (e: Exception) { failed++; lastErr = e }
            cs = ce.plusDays(1)
        }
        if (count == 0 && failed > 0) throw (lastErr ?: IOException("Нет соединения с интернетом."))
        return count to (if (failed > 0) "Часть периодов загрузить не удалось" else null)
    }

    private suspend fun historyDnevnik(source: Source, from: LocalDate, to: LocalDate, today: LocalDate): Pair<Int, String?> {
        val token = secure.get("dn_token") ?: throw AuthExpiredException()
        val origin = source.origin!!
        val client = DnevnikRuClient(token, portalOf(source))
        val ctx = client.context()
        var count = 0; var failed = 0; var lastErr: Exception? = null
        var cs = from
        var first = true
        while (!cs.isAfter(to)) {
            val ce = minOf(cs.plusWeeks(8).minusDays(1), to)
            try {
                val b = client.bundle(ctx, cs, ce, if (first) from else today.plusDays(1))
                db.lessons().replaceRange(origin, cs.toEpochDay(), ce.toEpochDay(), b.lessons)
                count += b.lessons.size
                addToDiary(origin, b.homework, b.marks, b.finals, b.teachers)
                first = false
            } catch (e: AuthExpiredException) { throw e
            } catch (e: Exception) { failed++; lastErr = e }
            cs = ce.plusDays(1)
        }
        if (count == 0 && failed > 0) throw (lastErr ?: IOException("Нет соединения с интернетом."))
        return count to (if (failed > 0) "Часть периодов загрузить не удалось" else null)
    }

    private suspend fun historyMosh(from: LocalDate, to: LocalDate, today: LocalDate): Pair<Int, String?> {
        val token = secure.get("mosh_token"); val sid = secure.get("mosh_student")
        if (token == null || sid == null) throw AuthExpiredException()
        val client = MoyaShkolaClient(token)
        var count = 0; var failed = 0; var streak = 0
        val teachers = linkedMapOf<String, String>()
        var d = maxOf(from, to.minusDays(160)) // «Моя школа» отдаёт расписание по одному дню, поэтому берём до ~5 месяцев назад
        while (!d.isAfter(to)) {
            if (d.dayOfWeek != DayOfWeek.SUNDAY) {
                try {
                    val rows = client.schedule(sid, d)
                    db.lessons().replaceRange("mosh", d.toEpochDay(), d.toEpochDay(), rows)
                    count += rows.size
                    rows.forEach { if (it.teacher.isNotBlank()) teachers.putIfAbsent(it.subject, it.teacher) }
                    streak = 0
                } catch (e: AuthExpiredException) { throw e
                } catch (e: Exception) { failed++; streak++; if (streak >= 6) throw e }
            }
            d = d.plusDays(1)
        }
        var diaryFail = 0
        val marks = runCatching { client.marks(sid, from, today) }.onFailure { diaryFail++ }.getOrNull().orEmpty()
        val finals = runCatching { client.finals(sid) }.onFailure { diaryFail++ }.getOrNull().orEmpty()
        addToDiary("mosh", emptyList(), marks.distinct(), finals.distinct(), teachers)
        return count to (if (failed > 0 || diaryFail > 0) "Часть данных загрузить не удалось" else null)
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
