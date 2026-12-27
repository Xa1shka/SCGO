package com.scgo.app.domain

/** Источник расписания. */
enum class Source(val label: String, val origin: String?) {
    NONE("Не выбран", null),
    CUSTOM("Моё расписание", "custom"),
    NETSCHOOL("NetSchool", "netschool"),
    MOSH("Моя школа", "mosh"),
    ELJUR("ЭлЖур", "eljur"),
    DNEVNIK("Дневник.ру", "dnevnik"),
    MOSREG("Подмосковье", "mosreg"),
    KUNDELIK("Kundelik.kz", "kundelik");

    val synced: Boolean get() = this == NETSCHOOL || this == MOSH || this == ELJUR || this == DNEVNIK || this == MOSREG || this == KUNDELIK
}

/** Урок, готовый к показу. Время — минуты от полуночи. */
data class Lesson(
    val id: Long,
    val number: Int,
    val subject: String,
    val room: String,
    val teacher: String,
    val startMin: Int,
    val endMin: Int,
    /** Урок добавлен вручную поверх расписания дневника. */
    val manual: Boolean = false,
    /** У урока собственное время (не из таблицы звонков). */
    val ownTime: Boolean = false,
)

data class AppSettings(
    val onboarded: Boolean = false,
    val source: Source = Source.NONE,
    val className: String = "",
    /** Битовая маска учебных дней: бит 0 = Пн ... бит 6 = Вс. */
    val studyDays: Int = 0b0011111,
    val lastSyncMs: Long = 0L,
    val autoSync: Boolean = true,
    val accountLabel: String = "",
    // --- оформление ---
    val accent: Int = 0xFF4DD9FF.toInt(),
    /** Непрозрачность стеклянных элементов, 30..150 (%). */
    val glassPct: Int = 100,
    val background: Int = 0,
    // --- уведомления ---
    val remindersOn: Boolean = true,
    val reminderLead: Int = 5,
    val changesOn: Boolean = true,
    val liveOn: Boolean = false,
    val digestOn: Boolean = false,
    /** Индивидуальные цвета предметов: ключ — название в нижнем регистре. */
    val subjectColors: Map<String, Int> = emptyMap(),
    /** Новогоднее оформление (снег, гирлянда, отсчёт) в сезон. */
    val newYearOn: Boolean = true,
    /** Режим разработчика: диагностика и служебные действия в настройках. */
    val devMode: Boolean = false,
    /** Язык интерфейса (код). Пока доступен только RU. */
    val language: String = "RU",
    /** Свои даты начала каникул: id -> дата. */
    val vacationStarts: Map<String, java.time.LocalDate> = emptyMap(),
    /** Предложение вступить в Telegram-канал уже показывалось. */
    val tgPrompted: Boolean = false,
    /** Выбранный экспериментальный дневник из каталога (id), вход в который ещё не готов. */
    val wantedDiary: String = "",
    // --- свой интерфейс (экспериментально, режим разработчика) ---
    val customUi: Boolean = false,
    /** Порядок вкладок: ключи, скрытые — с «!» впереди. Пусто — стандартный порядок. */
    val tabLayout: List<String> = emptyList(),
    /** Порядок блоков главной (так же). */
    val homeLayout: List<String> = emptyList(),
    val statsLayout: List<String> = emptyList(),
    /** Вкладка, на которой открывается приложение. */
    val startTab: String = "HOME",
    /** Скругление карточек, dp. */
    val cardCorner: Int = 28,
)
