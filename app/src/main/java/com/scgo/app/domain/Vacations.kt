package com.scgo.app.domain

import java.time.LocalDate

/** Типовые каникулы российских школ. Даты у школ отличаются, поэтому начало можно поменять в настройках. */
data class VacationDef(val id: String, val name: String, val startMonth: Int, val startDay: Int, val length: Int)

/** Откуда взяты даты: вручную, из расписания дневника или стандартные (примерные). */
enum class VacFrom(val label: String) { MANUAL("вручную"), DIARY("из дневника"), DEFAULT("примерно") }

/** Ближайшее (или идущее сейчас) вхождение каникул. [end] — последний день каникул включительно. */
data class VacationState(
    val def: VacationDef, val start: LocalDate, val end: LocalDate, val ongoing: Boolean,
    val from: VacFrom = VacFrom.DEFAULT,
)

object Vacations {
    val defs: List<VacationDef> = listOf(
        VacationDef("autumn", "Осенние каникулы", 10, 27, 9),
        VacationDef("winter", "Зимние каникулы", 12, 29, 14),
        VacationDef("spring", "Весенние каникулы", 3, 23, 9),
        VacationDef("summer", "Летние каникулы", 6, 1, 92),
    )

    /**
     * Приоритет дат: свои (вручную) > найденные в расписании дневника > стандартные.
     * [detected] — id -> (первый день, последний день), см. [detect].
     */
    fun resolve(
        today: LocalDate, overrides: Map<String, LocalDate>,
        detected: Map<String, Pair<LocalDate, LocalDate>> = emptyMap(),
    ): List<VacationState> =
        defs.map { d ->
            val manual = overrides[d.id]?.takeIf { !it.plusDays(d.length - 1L).isBefore(today) }
            val diary = detected[d.id]?.takeIf { !it.second.isBefore(today) }
            when {
                manual != null -> manual.let { VacationState(d, it, it.plusDays(d.length - 1L), !it.isAfter(today), VacFrom.MANUAL) }
                diary != null -> VacationState(d, diary.first, diary.second, !diary.first.isAfter(today), VacFrom.DIARY)
                else -> {
                    val start = (today.year - 1..today.year + 1)
                        .map { LocalDate.of(it, d.startMonth, d.startDay) }
                        .first { !it.plusDays(d.length - 1L).isBefore(today) }
                    VacationState(d, start, start.plusDays(d.length - 1L), !start.isAfter(today))
                }
            }
        }.sortedBy { it.start }

    /**
     * Находит каникулы в загруженном расписании дневника: полоса дат без уроков, где не меньше
     * пяти будних дней, между двумя учебными днями. Каникулы начинаются на следующий день после
     * последнего урока (например, последний урок 29.12 — каникулы с 30.12) и заканчиваются
     * накануне первого урока после них. Конец расписания (горизонт синхронизации) за каникулы не считается.
     */
    fun detect(lessonDays: Set<LocalDate>, today: LocalDate): Map<String, Pair<LocalDate, LocalDate>> {
        val days = lessonDays.sorted()
        val found = mutableListOf<Pair<LocalDate, LocalDate>>()
        for (i in 0 until days.size - 1) {
            val start = days[i].plusDays(1)
            val end = days[i + 1].minusDays(1)
            if (end.isBefore(start)) continue
            var weekdays = 0
            var d = start
            while (!d.isAfter(end)) { if (d.dayOfWeek.value <= 5) weekdays++; d = d.plusDays(1) }
            if (weekdays >= 5) found += start to end
        }
        val result = mutableMapOf<String, Pair<LocalDate, LocalDate>>()
        found.forEach { br ->
            // подходящие каникулы — ближайшие по дате начала (в пределах 45 дней)
            val best = defs.minByOrNull { def ->
                (br.first.year - 1..br.first.year + 1).minOf { y ->
                    kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(y, def.startMonth, def.startDay), br.first))
                }
            } ?: return@forEach
            val dist = (br.first.year - 1..br.first.year + 1).minOf { y ->
                kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(y, best.startMonth, best.startDay), br.first))
            }
            if (dist <= 45 && !result.containsKey(best.id)) result[best.id] = br
        }
        return result
    }

    fun plural(n: Long, one: String, few: String, many: String): String {
        val m100 = n % 100
        val m10 = n % 10
        return if (m100 in 11..14) many else when (m10) { 1L -> one; 2L, 3L, 4L -> few; else -> many }
    }
}
