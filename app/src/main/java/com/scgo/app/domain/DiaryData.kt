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
data class FinalMark(val subject: String, val period: String, val value: String)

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
