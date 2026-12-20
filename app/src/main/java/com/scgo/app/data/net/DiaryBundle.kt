package com.scgo.app.data.net

import com.scgo.app.data.db.LessonEntity
import com.scgo.app.domain.FinalMark
import com.scgo.app.domain.HomeworkItem
import com.scgo.app.domain.MarkItem

/** Всё, что клиент дневника скачал за один проход. [teachers] — предмет → учитель. */
data class DiaryBundle(
    val lessons: List<LessonEntity>,
    val homework: List<HomeworkItem>,
    val marks: List<MarkItem>,
    val finals: List<FinalMark>,
    val teachers: Map<String, String>,
    /** Если часть данных не загрузилась — короткое пояснение для пользователя. */
    val note: String? = null,
)

/** Мелкие помощники разбора JSON, общие для клиентов ЭлЖур и Дневник.ру. */
internal object J {
    fun text(o: org.json.JSONObject?, vararg keys: String): String {
        if (o == null) return ""
        for (k in keys) {
            if (!o.has(k) || o.isNull(k)) continue
            val v = o.opt(k)
            val s = when (v) {
                is org.json.JSONObject -> v.optString("name").ifBlank { v.optString("title") }
                else -> v?.toString().orEmpty()
            }.trim()
            if (s.isNotEmpty() && s != "null") return s
        }
        return ""
    }

    fun hm(s: String?): Int? {
        val m = Regex("(\\d{1,2}):(\\d{2})").find(s.orEmpty()) ?: return null
        val h = m.groupValues[1].toInt(); val min = m.groupValues[2].toInt()
        return if (h in 0..23 && min in 0..59) h * 60 + min else null
    }

    fun date(s: String?): java.time.LocalDate? {
        val t = s.orEmpty().trim()
        runCatching { return java.time.LocalDate.parse(t.take(10)) }
        runCatching {
            return java.time.LocalDate.parse(t.take(10), java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        }
        runCatching {
            return java.time.LocalDate.parse(t.take(8), java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
        }
        return null
    }

    /** Значения объекта или элементы массива как список JSONObject/String. */
    fun items(v: Any?): List<Any> = when (v) {
        is org.json.JSONArray -> (0 until v.length()).mapNotNull { v.opt(it) }
        is org.json.JSONObject -> v.keys().asSequence().mapNotNull { v.opt(it) }.toList()
        null -> emptyList()
        else -> listOf(v)
    }
}
