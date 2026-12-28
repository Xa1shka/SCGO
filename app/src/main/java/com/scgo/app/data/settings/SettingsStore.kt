package com.scgo.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.scgoDataStore by preferencesDataStore(name = "scgo_settings")

class SettingsStore(context: Context) {
    private val ctx = context.applicationContext

    private object K {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val SOURCE = stringPreferencesKey("source")
        val CLASS = stringPreferencesKey("class_name")
        val DAYS = intPreferencesKey("study_days")
        val LAST_SYNC = longPreferencesKey("last_sync")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val LABEL = stringPreferencesKey("account_label")
        val ACCENT = intPreferencesKey("accent")
        val GLASS = intPreferencesKey("glass_pct")
        val BG = intPreferencesKey("background")
        val REMIND = booleanPreferencesKey("remind_on")
        val LEAD = intPreferencesKey("remind_lead")
        val CHANGES = booleanPreferencesKey("changes_on")
        val LIVE = booleanPreferencesKey("live_on")
        val DIGEST = booleanPreferencesKey("digest_on")
        val SUBJ_COLORS = stringPreferencesKey("subject_colors")
        val NEW_YEAR = booleanPreferencesKey("new_year")
        val DEV_MODE = booleanPreferencesKey("dev_mode")
        val LANG = stringPreferencesKey("language")
        val VACATIONS = stringPreferencesKey("vacation_starts")
        val TG_PROMPTED = booleanPreferencesKey("tg_prompted")
        val WANTED_DIARY = stringPreferencesKey("wanted_diary")
        val CUSTOM_UI = booleanPreferencesKey("custom_ui")
        val TAB_LAYOUT = stringPreferencesKey("tab_layout")
        val HOME_LAYOUT = stringPreferencesKey("home_layout")
        val STATS_LAYOUT = stringPreferencesKey("stats_layout")
        val START_TAB = stringPreferencesKey("start_tab")
        val CARD_CORNER = intPreferencesKey("card_corner")
    }

    val flow: Flow<AppSettings> = ctx.scgoDataStore.data.map { p ->
        AppSettings(
            onboarded = p[K.ONBOARDED] ?: false,
            source = p[K.SOURCE]?.let { runCatching { Source.valueOf(it) }.getOrNull() } ?: Source.NONE,
            className = p[K.CLASS] ?: "",
            studyDays = p[K.DAYS] ?: 0b0011111,
            lastSyncMs = p[K.LAST_SYNC] ?: 0L,
            autoSync = p[K.AUTO_SYNC] ?: true,
            accountLabel = p[K.LABEL] ?: "",
            accent = p[K.ACCENT] ?: 0xFF4DD9FF.toInt(),
            glassPct = p[K.GLASS] ?: 100,
            background = p[K.BG] ?: 0,
            remindersOn = p[K.REMIND] ?: true,
            reminderLead = p[K.LEAD] ?: 5,
            changesOn = p[K.CHANGES] ?: true,
            liveOn = p[K.LIVE] ?: false,
            digestOn = p[K.DIGEST] ?: false,
            subjectColors = decodeColors(p[K.SUBJ_COLORS]),
            newYearOn = p[K.NEW_YEAR] ?: true,
            devMode = p[K.DEV_MODE] ?: false,
            language = p[K.LANG] ?: "RU",
            vacationStarts = decodeVacations(p[K.VACATIONS]),
            tgPrompted = p[K.TG_PROMPTED] ?: false,
            wantedDiary = p[K.WANTED_DIARY] ?: "",
            customUi = p[K.CUSTOM_UI] ?: false,
            tabLayout = p[K.TAB_LAYOUT]?.split(",")?.filter { it.isNotBlank() }.orEmpty(),
            statsLayout = p[K.STATS_LAYOUT]?.split(",")?.filter { it.isNotBlank() }.orEmpty(),
            homeLayout = p[K.HOME_LAYOUT]?.split(",")?.filter { it.isNotBlank() }.orEmpty(),
            startTab = p[K.START_TAB] ?: "HOME",
            cardCorner = (p[K.CARD_CORNER] ?: 28).coerceIn(8, 44),
        )
    }

    suspend fun setAccent(v: Int) { ctx.scgoDataStore.edit { it[K.ACCENT] = v } }
    suspend fun setGlass(v: Int) { ctx.scgoDataStore.edit { it[K.GLASS] = v.coerceIn(30, 150) } }
    suspend fun setBackground(v: Int) { ctx.scgoDataStore.edit { it[K.BG] = v } }
    suspend fun setReminders(v: Boolean) { ctx.scgoDataStore.edit { it[K.REMIND] = v } }
    suspend fun setLead(v: Int) { ctx.scgoDataStore.edit { it[K.LEAD] = v.coerceIn(1, 30) } }
    suspend fun setChanges(v: Boolean) { ctx.scgoDataStore.edit { it[K.CHANGES] = v } }
    suspend fun setLive(v: Boolean) { ctx.scgoDataStore.edit { it[K.LIVE] = v } }
    suspend fun setDigest(v: Boolean) { ctx.scgoDataStore.edit { it[K.DIGEST] = v } }
    suspend fun setNewYear(v: Boolean) { ctx.scgoDataStore.edit { it[K.NEW_YEAR] = v } }
    suspend fun setTgPrompted(v: Boolean) { ctx.scgoDataStore.edit { it[K.TG_PROMPTED] = v } }
    suspend fun setCustomUi(v: Boolean) { ctx.scgoDataStore.edit { it[K.CUSTOM_UI] = v } }
    suspend fun setTabLayout(v: List<String>) { ctx.scgoDataStore.edit { it[K.TAB_LAYOUT] = v.joinToString(",") } }
    suspend fun setStatsLayout(v: List<String>) { ctx.scgoDataStore.edit { it[K.STATS_LAYOUT] = v.joinToString(",") } }
    suspend fun setHomeLayout(v: List<String>) { ctx.scgoDataStore.edit { it[K.HOME_LAYOUT] = v.joinToString(",") } }
    suspend fun setStartTab(v: String) { ctx.scgoDataStore.edit { it[K.START_TAB] = v } }
    suspend fun setCardCorner(v: Int) { ctx.scgoDataStore.edit { it[K.CARD_CORNER] = v.coerceIn(8, 44) } }
    /** Сбросить всё «своё» оформление интерфейса к стандартному. */
    suspend fun resetCustomUi() {
        ctx.scgoDataStore.edit {
            it.remove(K.TAB_LAYOUT); it.remove(K.HOME_LAYOUT); it.remove(K.STATS_LAYOUT); it.remove(K.START_TAB); it.remove(K.CARD_CORNER)
            // убрать свои цвета кнопок и карточек, цвета предметов остаются
            val kept = decodeColors(it[K.SUBJ_COLORS]).filterKeys { k -> listOf("el:", "btn:", "card:").none { p -> k.startsWith(p) } }
            it[K.SUBJ_COLORS] = kept.entries.joinToString("\u001E") { e -> e.key + "\u001F" + e.value }
        }
    }
    suspend fun setWantedDiary(id: String) { ctx.scgoDataStore.edit { it[K.WANTED_DIARY] = id } }

    /** date == null — вернуть стандартную дату. */
    suspend fun setVacationStart(id: String, date: java.time.LocalDate?) {
        ctx.scgoDataStore.edit {
            val m = decodeVacations(it[K.VACATIONS]).toMutableMap()
            if (date == null) m.remove(id) else m[id] = date
            it[K.VACATIONS] = m.entries.joinToString("\u001E") { e -> e.key + "\u001F" + e.value }
        }
    }

    private fun decodeVacations(raw: String?): Map<String, java.time.LocalDate> {
        if (raw.isNullOrEmpty()) return emptyMap()
        return raw.split("\u001E").mapNotNull {
            val p = it.split("\u001F")
            val d = p.getOrNull(1)?.let { v -> runCatching { java.time.LocalDate.parse(v) }.getOrNull() }
            if (p.size == 2 && d != null) p[0] to d else null
        }.toMap()
    }

    suspend fun setLanguage(v: String) { ctx.scgoDataStore.edit { it[K.LANG] = v } }
    suspend fun setDevMode(v: Boolean) { ctx.scgoDataStore.edit { it[K.DEV_MODE] = v } }

    /** argb == null — сбросить цвет предмета к автоматическому. */
    suspend fun setSubjectColor(subject: String, argb: Int?) {
        ctx.scgoDataStore.edit {
            val m = decodeColors(it[K.SUBJ_COLORS]).toMutableMap()
            val key = subject.trim().lowercase()
            if (argb == null) m.remove(key) else m[key] = argb
            it[K.SUBJ_COLORS] = m.entries.joinToString("\u001E") { e -> e.key + "\u001F" + e.value }
        }
    }

    private fun decodeColors(raw: String?): Map<String, Int> {
        if (raw.isNullOrEmpty()) return emptyMap()
        return raw.split("\u001E").mapNotNull {
            val p = it.split("\u001F")
            val c = p.getOrNull(1)?.toIntOrNull()
            if (p.size == 2 && c != null) p[0] to c else null
        }.toMap()
    }

    suspend fun setSource(source: Source, label: String = "") {
        ctx.scgoDataStore.edit {
            it[K.SOURCE] = source.name
            it[K.LABEL] = label
            it[K.ONBOARDED] = true
        }
    }

    suspend fun setClassAndDays(className: String, days: Int) {
        ctx.scgoDataStore.edit {
            it[K.CLASS] = className
            it[K.DAYS] = days
        }
    }

    suspend fun setLastSync(ms: Long) { ctx.scgoDataStore.edit { it[K.LAST_SYNC] = ms } }
    suspend fun setAutoSync(v: Boolean) { ctx.scgoDataStore.edit { it[K.AUTO_SYNC] = v } }
}
