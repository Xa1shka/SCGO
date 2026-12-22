package com.scgo.app.domain

/** Домашнее задание. [epochDay] — на какой день/урок оно задано. */
data class HomeworkItem(val epochDay: Long, val subject: String, val text: String)

/** Обычная (текущая) оценка. */
data class MarkItem(
    val epochDay: Long,
    val subject: String,
    val value: String,
    val weight: Int,
    val type: String,
    val comment: String,
)

/** Итоговая оценка за период (четверть, триместр, полугодие, год). */
data class FinalMark(
    val subject: String, val period: String, val value: String,
    /** Начало учебного года (2025 = 2025/26); 0 — дневник год не сообщил, считаем текущим. */
    val year: Int = 0,
)

/** Начало учебного года для даты: с сентября — этот год, до сентября — прошлый. */
fun academicYearOf(d: java.time.LocalDate): Int = if (d.monthValue >= 9) d.year else d.year - 1

fun academicYearOfDay(epochDay: Long): Int = academicYearOf(java.time.LocalDate.ofEpochDay(epochDay))

fun yearLabel(y: Int): String = "$y/${"%02d".format((y + 1) % 100)}"

/**
 * Четверть учебного года по календарю: сен–окт — 1, ноя–дек — 2, янв–мар — 3, апр–авг — 4.
 * Границы приблизительные: у школ они свои, а дневник даты четвертей не отдаёт.
 */
fun quarterOfDay(epochDay: Long): Int = when (java.time.LocalDate.ofEpochDay(epochDay).monthValue) {
    9, 10 -> 1
    11, 12 -> 2
    1, 2, 3 -> 3
    else -> 4
}

fun FinalMark.yearOr(current: Int): Int = if (year > 0) year else current

/** Урок, к домашке которого перешли из расписания: [epochDay] — дата урока. */
data class DiaryFocus(val epochDay: Long, val subject: String)

/** Домашка на конкретный урок (предмет без учёта регистра и пробелов по краям). */
fun DiaryData.homeworkFor(epochDay: Long, subject: String): List<HomeworkItem> {
    val key = subject.trim().lowercase()
    return homework.filter { it.epochDay == epochDay && it.subject.trim().lowercase() == key }
}

data class TeacherItem(val subject: String, val name: String)

data class DiaryData(
    val homework: List<HomeworkItem> = emptyList(),
    val marks: List<MarkItem> = emptyList(),
    val finals: List<FinalMark> = emptyList(),
    val teachers: List<TeacherItem> = emptyList(),
    val updatedMs: Long = 0L,
) {
    val isEmpty: Boolean get() = homework.isEmpty() && marks.isEmpty() && finals.isEmpty() && teachers.isEmpty()
}

/** Числовое значение оценки ("5", "4,5", "5-") или null для "Н", "Б", "зачёт" и т.п. */
fun markNumber(value: String): Double? {
    val v = value.trim().replace(',', '.')
    val m = Regex("^([1-5](?:\\.\\d+)?)").find(v) ?: return null
    return m.value.toDoubleOrNull()
}

/** Средневзвешенный балл по предмету; null, если числовых оценок нет. */
fun weightedAverage(marks: List<MarkItem>): Double? {
    var sum = 0.0
    var w = 0.0
    for (m in marks) {
        val n = markNumber(m.value) ?: continue
        val k = if (m.weight > 0) m.weight.toDouble() else 1.0
        sum += n * k
        w += k
    }
    return if (w > 0) sum / w else null
}

/** Название типа работы похоже на итоговую оценку за период? */
fun isFinalType(typeName: String): Boolean {
    val t = typeName.lowercase()
    return listOf("итог", "четверт", "триместр", "полугод", "семестр", "годов").any { t.contains(it) }
}


/** Схема учебных периодов школы: определяется по итоговым оценкам, которые отдаёт дневник. */
enum class PeriodScheme(val count: Int, private val noun: String) {
    QUARTERS(4, "четверть"), TRIMESTERS(3, "триместр"), SEMESTERS(2, "семестр");

    fun label(n: Int): String = "$n $noun"

    /** Номер периода по календарю (границы приблизительные: дневник даты периодов не отдаёт). */
    fun periodOfDay(epochDay: Long): Int {
        val m = java.time.LocalDate.ofEpochDay(epochDay).monthValue
        return when (this) {
            QUARTERS -> quarterOfDay(epochDay)
            TRIMESTERS -> when (m) { 9, 10, 11 -> 1; 12, 1, 2 -> 2; else -> 3 }
            SEMESTERS -> if (m in 9..12) 1 else 2
        }
    }
}

fun detectScheme(finals: List<FinalMark>): PeriodScheme {
    val t = finals.joinToString(" ") { it.period.lowercase() }
    return when {
        "триместр" in t -> PeriodScheme.TRIMESTERS
        "семестр" in t || "полугод" in t -> PeriodScheme.SEMESTERS
        else -> PeriodScheme.QUARTERS
    }
}

/** Выбор схемы периодов в настройках: 0 — авто (по данным дневника), 1 — четверти, 2 — триместры, 3 — семестры. */
fun schemeOf(choice: Int, finals: List<FinalMark>): PeriodScheme = when (choice) {
    1 -> PeriodScheme.QUARTERS
    2 -> PeriodScheme.TRIMESTERS
    3 -> PeriodScheme.SEMESTERS
    else -> detectScheme(finals)
}

private val romanPeriod = mapOf("i" to 1, "ii" to 2, "iii" to 3, "iv" to 4)

/**
 * Номер периода в названии итоговой («2 четверть» -> 2, «II триместр» -> 2); 0 — годовая или итоговая без номера.
 * Даты («25.12») из названия вырезаются, иначе число месяца принималось за номер периода.
 */
fun finalPeriodNumber(period: String): Int {
    val t = period.lowercase().replace(Regex("\\d{1,2}[./]\\d{1,2}([./]\\d{2,4})?"), " ")
    val hasPeriodWord = listOf("четверт", "триместр", "полугод", "семестр").any { t.contains(it) }
    val annual = !hasPeriodWord && ((t.contains("год")) || t.contains("итог"))
    if (annual) return 0
    Regex("\\d+").find(t)?.value?.toIntOrNull()?.let { return it }
    Regex("\\b(iv|iii|ii|i)\\b").find(t)?.value?.let { return romanPeriod[it] ?: 0 }
    return 0
}

/**
 * Читаемое название итоговой по типу работы и дате выставления («Четвертная», 25 декабря -> «2 четверть»).
 * Если тип не похож на период — возвращается как есть, без даты.
 */
fun finalLabelFor(typeName: String, epochDay: Long): String {
    val t = typeName.lowercase()
    val scheme = when {
        t.contains("триместр") -> PeriodScheme.TRIMESTERS
        t.contains("полугод") || t.contains("семестр") -> PeriodScheme.SEMESTERS
        t.contains("четверт") -> PeriodScheme.QUARTERS
        else -> null
    }
    if (scheme != null) {
        val n = Regex("\\d+").find(t)?.value?.toIntOrNull() ?: scheme.periodOfDay(epochDay)
        return scheme.label(n.coerceIn(1, scheme.count))
    }
    if (t.contains("год")) return "Годовая"
    return typeName.ifBlank { "Итоговая" }
}
