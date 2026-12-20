package com.scgo.app.domain

import java.time.LocalDate

/** Типовые каникулы российских школ. Даты у школ отличаются, поэтому начало можно поменять в настройках. */
data class VacationDef(val id: String, val name: String, val startMonth: Int, val startDay: Int, val length: Int)

/** Ближайшее (или идущее сейчас) вхождение каникул. [end] — последний день каникул включительно. */
data class VacationState(val def: VacationDef, val start: LocalDate, val end: LocalDate, val ongoing: Boolean)

object Vacations {
    val defs: List<VacationDef> = listOf(
        VacationDef("autumn", "Осенние каникулы", 10, 27, 9),
        VacationDef("winter", "Зимние каникулы", 12, 29, 14),
        VacationDef("spring", "Весенние каникулы", 3, 23, 9),
        VacationDef("summer", "Летние каникулы", 6, 1, 92),
    )

    /** [overrides] — свои даты начала (id -> дата). Устаревшие даты игнорируются. */
    fun resolve(today: LocalDate, overrides: Map<String, LocalDate>): List<VacationState> =
        defs.map { d ->
            val custom = overrides[d.id]?.takeIf { !it.plusDays(d.length - 1L).isBefore(today) }
            val start = custom ?: (today.year - 1..today.year + 1)
                .map { LocalDate.of(it, d.startMonth, d.startDay) }
                .first { !it.plusDays(d.length - 1L).isBefore(today) }
            VacationState(d, start, start.plusDays(d.length - 1L), !start.isAfter(today))
        }.sortedBy { it.start }

    fun plural(n: Long, one: String, few: String, many: String): String {
        val m100 = n % 100
        val m10 = n % 10
        return if (m100 in 11..14) many else when (m10) { 1L -> one; 2L, 3L, 4L -> few; else -> many }
    }
}
