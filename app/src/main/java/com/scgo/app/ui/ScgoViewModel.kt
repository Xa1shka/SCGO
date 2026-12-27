@file:OptIn(ExperimentalCoroutinesApi::class)

package com.scgo.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scgo.app.ScgoApp
import com.scgo.app.data.ScheduleRepository
import com.scgo.app.data.db.BellEntity
import com.scgo.app.data.net.NetSchoolClient
import com.scgo.app.data.net.NsSchool
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.DiaryData
import com.scgo.app.domain.DayEngine
import com.scgo.app.domain.DaySnapshot
import com.scgo.app.domain.Lesson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

sealed interface ConnectState {
    data object Idle : ConnectState
    data object Loading : ConnectState
    data class Error(val message: String) : ConnectState
}

class ScgoViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as ScgoApp).container
    private val repo = c.repo

    val settings: StateFlow<AppSettings?> =
        c.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Домашка, оценки и учителя активного дневника. Источник меняется только в настройках. */
    val diaryData: StateFlow<DiaryData> = c.diary.data

    /** Урок, чьё задание нужно показать в разделе «Дневник» (переход из расписания). */
    private val _diaryFocus = MutableStateFlow<com.scgo.app.domain.DiaryFocus?>(null)
    val diaryFocus: StateFlow<com.scgo.app.domain.DiaryFocus?> = _diaryFocus.asStateFlow()
    fun focusHomework(epochDay: Long, subject: String) { _diaryFocus.value = com.scgo.app.domain.DiaryFocus(epochDay, subject) }
    fun clearDiaryFocus() { _diaryFocus.value = null }

    init {
        viewModelScope.launch {
            c.settings.flow.map { it.source.origin }.distinctUntilChanged().collect { c.diary.load(it) }
        }
    }

    /** Секундный тикер, выровненный по границе секунды. Время берётся из системы каждый раз —
     *  смена часового пояса или системного времени подхватывается автоматически. */
    val now: StateFlow<LocalDateTime> = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(1000L - System.currentTimeMillis() % 1000L + 5L)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDateTime.now())

    val today: StateFlow<LocalDate> = now.map { it.toLocalDate() }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDate.now())
    val nowMinute: StateFlow<Int> = now.map { it.hour * 60 + it.minute }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayLessons: StateFlow<List<Lesson>> = today
        .flatMapLatest { repo.observeLessons(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snapshot: StateFlow<DaySnapshot> = combine(todayLessons, now) { l, n ->
        DayEngine.snapshot(l, n.toLocalTime().toSecondOfDay())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DayEngine.snapshot(emptyList(), 0))

    /** Уроки текущей недели (Пн..Вс) для статистики. */
    val weekLessons: StateFlow<List<List<Lesson>>> = today
        .map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .distinctUntilChanged()
        .flatMapLatest { mon ->
            combine((0..6).map { repo.observeLessons(mon.plusDays(it.toLong())) }) { it.toList() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ----- раздел «Расписание» -----
    private val _selected = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selected.asStateFlow()
    fun selectDate(d: LocalDate) { _selected.value = d }

    val selectedLessons: StateFlow<List<Lesson>> = _selected
        .flatMapLatest { repo.observeLessons(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Дата вместе с её уроками: нужна, чтобы анимация смены дня не показывала чужие уроки. */
    val selectedDay: StateFlow<Pair<LocalDate, List<Lesson>>> = _selected
        .flatMapLatest { d -> repo.observeLessons(d).map { d to it } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDate.now() to emptyList())

    /** Неделя выбранной даты: понедельник и уроки Пн..Вс (для таблицы на всю неделю). */
    val selectedWeek: StateFlow<Pair<LocalDate, List<List<Lesson>>>> = _selected
        .map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .distinctUntilChanged()
        .flatMapLatest { mon ->
            combine((0..6).map { repo.observeLessons(mon.plusDays(it.toLong())) }) { arr -> mon to arr.toList() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDate.now() to emptyList())

    // ----- собственное расписание -----
    fun chooseCustom(className: String, days: Int, onDone: () -> Unit) {
        viewModelScope.launch { repo.useCustom(className.trim(), days); onDone() }
    }

    fun saveLesson(id: Long, days: Set<Int>, number: Int, subject: String, room: String, teacher: String, startMin: Int = -1, endMin: Int = -1) {
        if (subject.isBlank() || days.isEmpty()) return
        viewModelScope.launch { repo.saveCustomLesson(id, days, number, subject, room, teacher, startMin, endMin) }
    }

    fun saveExtraLesson(id: Long, date: LocalDate, number: Int, subject: String, room: String, teacher: String, startMin: Int = -1, endMin: Int = -1) {
        viewModelScope.launch { repo.saveExtraLesson(id, date, number, subject, room, teacher, startMin, endMin) }
    }
    fun deleteLesson(id: Long) { viewModelScope.launch { repo.deleteLesson(id) } }
    suspend fun loadBells(): List<BellEntity> = repo.loadBells()
    fun saveBells(list: List<BellEntity>, onDone: () -> Unit) {
        viewModelScope.launch { repo.saveBells(list); onDone() }
    }

    // ----- подключение аккаунтов -----
    private val _connect = MutableStateFlow<ConnectState>(ConnectState.Idle)
    val connect: StateFlow<ConnectState> = _connect.asStateFlow()
    private val _schools = MutableStateFlow<List<NsSchool>?>(null)
    val schools: StateFlow<List<NsSchool>?> = _schools.asStateFlow()

    fun resetConnect() { _connect.value = ConnectState.Idle; _schools.value = null }

    private var searchJob: Job? = null

    fun searchSchools(url: String, query: String) {
        _connect.value = ConnectState.Loading
        searchJob?.cancel() // устаревший запрос не должен перезаписать свежий результат
        searchJob = viewModelScope.launch {
            try {
                val list = withContext(Dispatchers.IO) { NetSchoolClient(url).searchSchools(query) }
                _schools.value = list
                _connect.value = if (list.isEmpty()) ConnectState.Error("Школы не найдены. Измените запрос.") else ConnectState.Idle
            } catch (e: Exception) {
                _connect.value = ConnectState.Error(ScheduleRepository.friendlyError(e))
            }
        }
    }

    fun connectNetSchool(url: String, school: NsSchool, user: String, pass: String, onDone: () -> Unit) {
        _connect.value = ConnectState.Loading
        viewModelScope.launch {
            try {
                repo.connectNetSchool(url, school.id, school.name, user.trim(), pass)
                _connect.value = ConnectState.Idle
                onDone()
                syncNow()
            } catch (e: Exception) {
                _connect.value = ConnectState.Error(ScheduleRepository.friendlyError(e))
            }
        }
    }

    fun connectMosh(cookies: String?, onDone: () -> Unit) {
        _connect.value = ConnectState.Loading
        viewModelScope.launch {
            try {
                repo.connectMosh(cookies)
                _connect.value = ConnectState.Idle
                onDone()
                syncNow()
            } catch (e: Exception) {
                _connect.value = ConnectState.Error(ScheduleRepository.friendlyError(e))
            }
        }
    }

    fun connectEljur(domain: String, user: String, pass: String, onDone: () -> Unit) {
        _connect.value = ConnectState.Loading
        viewModelScope.launch {
            try {
                repo.connectEljur(domain, user.trim(), pass)
                _connect.value = ConnectState.Idle
                onDone()
                syncNow()
            } catch (e: Exception) {
                _connect.value = ConnectState.Error(ScheduleRepository.friendlyError(e))
            }
        }
    }

    fun connectDnevnik(token: String?, onDone: () -> Unit, portal: com.scgo.app.data.net.DnevnikPortal = com.scgo.app.data.net.DnevnikPortal.DNEVNIK) {
        _connect.value = ConnectState.Loading
        viewModelScope.launch {
            try {
                repo.connectDnevnik(token, portal)
                _connect.value = ConnectState.Idle
                onDone()
                syncNow()
            } catch (e: Exception) {
                _connect.value = ConnectState.Error(ScheduleRepository.friendlyError(e))
            }
        }
    }

    fun disconnect() { viewModelScope.launch { repo.disconnectToCustom() } }

    // ----- синхронизация -----
    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()
    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun syncNow() {
        if (_syncing.value) return
        _syncing.value = true
        viewModelScope.launch {
            val r = repo.syncNow()
            _syncMessage.value = r.message
            // один раз подтягиваем и прошлые недели (с 1 сентября), чтобы старые даты не были пустыми
            if (r.ok && repo.historyDue()) {
                _syncMessage.value = "Загружаю прошлые недели…"
                _syncMessage.value = repo.syncHistory().message
            }
            _syncing.value = false
        }
    }

    /** Полная загрузка прошлых недель: расписание, оценки и итоговые с начала учебного года. */
    fun loadHistory() {
        if (_syncing.value) return
        _syncing.value = true
        _syncMessage.value = "Загружаю прошлые недели…"
        viewModelScope.launch {
            _syncMessage.value = repo.syncHistory().message
            _syncing.value = false
        }
    }

    /** Оценки за прошлый учебный год ([year] — год начала), если дневник их отдаёт. */
    fun loadPastYear(year: Int) {
        if (_syncing.value) return
        _syncing.value = true
        _syncMessage.value = "Загружаю оценки за ${com.scgo.app.domain.yearLabel(year)}…"
        viewModelScope.launch {
            _syncMessage.value = repo.syncPastYear(year).message
            _syncing.value = false
        }
    }

    fun setAutoSync(v: Boolean) { viewModelScope.launch { repo.setAutoSync(v) } }

    // ----- оформление и уведомления -----
    private fun edit(block: suspend () -> Unit) { viewModelScope.launch { block(); repo.refreshAfterSettings() } }
    fun setAccent(v: Int) = edit { c.settings.setAccent(v) }
    fun setGlass(v: Int) = edit { c.settings.setGlass(v) }
    fun setBackground(v: Int) = edit { c.settings.setBackground(v) }
    fun setReminders(v: Boolean) = edit { c.settings.setReminders(v) }
    fun setLead(v: Int) = edit { c.settings.setLead(v) }
    fun setChanges(v: Boolean) = edit { c.settings.setChanges(v) }
    fun setLive(v: Boolean) = edit { c.settings.setLive(v) }
    fun setDigest(v: Boolean) = edit { c.settings.setDigest(v) }
    fun setNewYear(v: Boolean) = edit { c.settings.setNewYear(v) }
    fun setLanguage(v: com.scgo.app.domain.AppLanguage) = edit { if (v.available) c.settings.setLanguage(v.code) }
    fun setCustomUi(v: Boolean) = edit { c.settings.setCustomUi(v) }
    /** Режим «своей кастомизации»: зажатие элемента открывает перемещение и удаление. */
    val editing = kotlinx.coroutines.flow.MutableStateFlow(false)
    fun startEditing() { setCustomUi(true); editing.value = true }
    fun stopEditing() { editing.value = false }

    fun setTabLayout(v: List<String>) = edit { c.settings.setTabLayout(v) }
    fun setHomeLayout(v: List<String>) = edit { c.settings.setHomeLayout(v) }
    fun setStatsLayout(v: List<String>) = edit { c.settings.setStatsLayout(v) }
    fun setStartTab(v: String) = edit { c.settings.setStartTab(v) }
    fun setCardCorner(v: Int) = edit { c.settings.setCardCorner(v) }
    fun resetCustomUi() = edit { c.settings.resetCustomUi() }
    fun setWantedDiary(id: String) = edit { c.settings.setWantedDiary(id) }
    fun markTgPrompted() { viewModelScope.launch { c.settings.setTgPrompted(true) } }
    fun setDevMode(v: Boolean) = edit { c.settings.setDevMode(v) }

    /** Режим разработчика: стереть сохранённые домашку/оценки и скачать заново. */
    fun clearDiaryCache() {
        val origin = settings.value?.source?.origin ?: return
        c.diary.clear(origin)
        syncNow()
    }

    // ----- PIN-код -----
    private val _pinSet = MutableStateFlow(c.pin.isSet())
    val pinSet: StateFlow<Boolean> = _pinSet.asStateFlow()
    fun verifyPin(code: String): Boolean = c.pin.verify(code)
    fun setPin(code: String) { c.pin.set(code); _pinSet.value = true }
    fun clearPin() {
        c.pin.clear()
        com.scgo.app.data.secure.BiometricGate.deleteKey()
        _pinSet.value = false
        _biometricOn.value = false
    }

    // ----- Биометрия (отпечаток / лицо) -----
    private val _biometricOn = MutableStateFlow(c.pin.isBiometricOn())
    val biometricOn: StateFlow<Boolean> = _biometricOn.asStateFlow()
    fun setBiometric(on: Boolean) {
        c.pin.setBiometric(on)
        if (!on) com.scgo.app.data.secure.BiometricGate.deleteKey()
        _biometricOn.value = on
    }
    fun setSubjectColor(subject: String, argb: Int?) = edit { c.settings.setSubjectColor(subject, argb) }
}
