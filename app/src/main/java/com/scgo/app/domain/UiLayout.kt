package com.scgo.app.domain

/**
 * Свой интерфейс (экспериментально, включается в режиме разработчика): порядок и видимость вкладок и блоков главной.
 * В настройках порядок хранится списком ключей; скрытый элемент записывается с «!» впереди («!WIDGETS»).
 */
object UiLayout {
    val tabKeys = listOf("HOME", "SCHEDULE", "DIARY", "AI", "WIDGETS", "STATS", "SETTINGS")
    val tabTitles = mapOf(
        "HOME" to "Главная", "SCHEDULE" to "Уроки", "DIARY" to "Дневник", "AI" to "AI",
        "WIDGETS" to "Виджеты", "STATS" to "Итоги", "SETTINGS" to "Опции",
    )
    /** Вкладку «Опции» скрыть нельзя: иначе пользователь не сможет вернуть настройки. */
    val lockedTabs = setOf("SETTINGS")

    val homeKeys = listOf("HEADER", "PHASE", "NEWYEAR", "WEEK", "HOMEWORK", "NOTES", "LOAD", "SUBJECTS", "WINDOWS")
    /** Эти блоки не показаны, пока их не добавят через «+». */
    private val optional = setOf("LOAD", "SUBJECTS", "WINDOWS")
    val homeTitles = mapOf("HEADER" to "Дата", "PHASE" to "Текущий урок", "NEWYEAR" to "Новый год",
        "WEEK" to "Неделя", "HOMEWORK" to "Домашка", "NOTES" to "Заметки", "LOAD" to "Нагрузка по дням",
        "SUBJECTS" to "Предметы за неделю", "WINDOWS" to "Окна сегодня")

    val statsKeys = listOf("TODAY", "WEEK", "LOAD", "SUBJECTS", "WINDOWS", "SHARE")
    val statsTitles = mapOf("TODAY" to "Сегодня", "WEEK" to "Неделя", "LOAD" to "Нагрузка по дням",
        "SUBJECTS" to "Предметы за неделю", "WINDOWS" to "Окна сегодня", "SHARE" to "Поделиться")

    const val DEFAULT_CORNER = 28

    /** Полный порядок элементов с признаком «виден»; неизвестные ключи отбрасываются, недостающие добавляются в конец. */
    fun resolve(saved: List<String>, defaults: List<String>, locked: Set<String> = emptySet()): List<Pair<String, Boolean>> {
        val out = mutableListOf<Pair<String, Boolean>>()
        for (raw in saved) {
            val hidden = raw.startsWith("!")
            val k = raw.removePrefix("!")
            if (k in defaults && out.none { it.first == k }) out += k to (!hidden || k in locked)
        }
        for (k in defaults) if (out.none { it.first == k }) out += k to (k !in optional)
        return out
    }

    fun visible(saved: List<String>, defaults: List<String>, locked: Set<String> = emptySet()): List<String> =
        resolve(saved, defaults, locked).filter { it.second }.map { it.first }

    fun encode(list: List<Pair<String, Boolean>>): List<String> = list.map { if (it.second) it.first else "!" + it.first }
}

/** Вкладки в нужном порядке с учётом «своего интерфейса». */
fun AppSettings.visibleTabKeys(): List<String> =
    if (customUi) UiLayout.visible(tabLayout, UiLayout.tabKeys, UiLayout.lockedTabs) else UiLayout.tabKeys

/** Блоки главной экрана в нужном порядке с учётом «своего интерфейса». */
fun AppSettings.visibleHomeBlocks(): List<String> =
    UiLayout.visible(if (customUi) homeLayout else emptyList(), UiLayout.homeKeys)
