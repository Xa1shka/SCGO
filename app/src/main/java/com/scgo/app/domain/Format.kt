package com.scgo.app.domain

import java.time.LocalDate

/** Всегда часы:минуты:секунды, например 00:42:15. Используется везде, где показывается отсчёт. */
fun fmtSec(total: Int): String {
    val s = total.coerceAtLeast(0)
    return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

/** Словами: «1 ч 05 мин 12 с», «42 мин 15 с», «30 с». Для уведомлений и подсказок. */
fun fmtDur(total: Int): String {
    val s = total.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return when {
        h > 0 -> "%d ч %02d мин %02d с".format(h, m, sec)
        m > 0 -> "%d мин %02d с".format(m, sec)
        else -> "%d с".format(sec)
    }
}

fun fmtHm(min: Int): String = "%02d:%02d".format((min / 60) % 24, min % 60)

/** "08:30" или "08:30:00" -> минуты; null если формат неверный. */
fun parseHm(s: String): Int? {
    val p = s.trim().split(":")
    if (p.size < 2) return null
    val h = p[0].toIntOrNull() ?: return null
    val m = p[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

private val weekdays = listOf("понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье")
private val weekdaysShort = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private val monthsGen = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)

fun weekdayName(d: LocalDate) = weekdays[d.dayOfWeek.value - 1]
fun weekdayShort(dow: Int) = weekdaysShort[dow - 1]
fun dateLong(d: LocalDate) = "${d.dayOfMonth} ${monthsGen[d.monthValue - 1]}"

fun minutesWord(n: Int): String {
    val m100 = n % 100
    val m10 = n % 10
    return when {
        m100 in 11..14 -> "минут"
        m10 == 1 -> "минута"
        m10 in 2..4 -> "минуты"
        else -> "минут"
    }
}

/**
 * Подпись номера урока. Если по порядку в дне урок другой (например, первый по счёту урок
 * помечен №2), показываем «1 (2)»: порядковый номер и в скобках номер из расписания.
 */
fun lessonNo(l: Lesson, day: List<Lesson>): String {
    val pos = day.sortedBy { it.startMin }.indexOfFirst { it.id == l.id } + 1
    return if (pos > 0 && pos != l.number) "$pos (${l.number})" else "${l.number}"
}
