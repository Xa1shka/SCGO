package com.scgo.app.data.diary

import android.content.Context
import com.scgo.app.domain.DiaryData
import com.scgo.app.domain.FinalMark
import com.scgo.app.domain.HomeworkItem
import com.scgo.app.domain.MarkItem
import com.scgo.app.domain.TeacherItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Данные дневника (домашка, оценки, учителя) — один небольшой JSON-файл на источник.
 * Отдельно от Room, чтобы не менять схему базы и не рисковать расписанием.
 */
class DiaryStore(context: Context) {
    private val dir = context.applicationContext.filesDir
    private val _data = MutableStateFlow(DiaryData())
    val data: StateFlow<DiaryData> = _data.asStateFlow()
    private var origin: String? = null

    private fun file(o: String) = File(dir, "diary_$o.json")

    /** Загружает сохранённые данные источника (или пустые, если источника нет). */
    @Synchronized
    fun load(o: String?) {
        origin = o
        _data.value = if (o == null) DiaryData() else runCatching { parse(file(o).readText()) }.getOrDefault(DiaryData())
    }

    @Synchronized
    fun save(o: String, d: DiaryData) {
        runCatching { file(o).writeText(toJson(d).toString()) }
        if (origin == o) _data.value = d
    }

    @Synchronized
    fun clear(o: String) {
        runCatching { file(o).delete() }
        if (origin == o) _data.value = DiaryData()
    }

    @Synchronized
    fun read(o: String): DiaryData = runCatching { parse(file(o).readText()) }.getOrDefault(DiaryData())

    private fun toJson(d: DiaryData) = JSONObject().apply {
        put("updated", d.updatedMs)
        put("hw", JSONArray().also { a -> d.homework.forEach { a.put(JSONObject().put("d", it.epochDay).put("s", it.subject).put("t", it.text)) } })
        put("marks", JSONArray().also { a ->
            d.marks.forEach { a.put(JSONObject().put("d", it.epochDay).put("s", it.subject).put("v", it.value).put("w", it.weight).put("t", it.type).put("c", it.comment)) }
        })
        put("fin", JSONArray().also { a -> d.finals.forEach { a.put(JSONObject().put("s", it.subject).put("p", it.period).put("v", it.value).put("y", it.year)) } })
        put("tch", JSONArray().also { a -> d.teachers.forEach { a.put(JSONObject().put("s", it.subject).put("n", it.name)) } })
    }

    private fun parse(text: String): DiaryData {
        val j = JSONObject(text)
        fun <T> arr(key: String, f: (JSONObject) -> T): List<T> {
            val a = j.optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).map { f(a.getJSONObject(it)) }
        }
        return DiaryData(
            homework = arr("hw") { HomeworkItem(it.getLong("d"), it.getString("s"), it.getString("t")) },
            marks = arr("marks") { MarkItem(it.getLong("d"), it.getString("s"), it.getString("v"), it.optInt("w", 1), it.optString("t"), it.optString("c")) },
            finals = arr("fin") { FinalMark(it.getString("s"), it.getString("p"), it.getString("v"), it.optInt("y", 0)) },
            teachers = arr("tch") { TeacherItem(it.getString("s"), it.getString("n")) },
            updatedMs = j.optLong("updated", 0L),
        )
    }
}
