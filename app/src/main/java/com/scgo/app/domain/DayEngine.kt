package com.scgo.app.domain

sealed interface DayPhase {
    data object NoLessons : DayPhase
    data class BeforeSchool(val first: Lesson, val secLeft: Int) : DayPhase
    data class InLesson(
        val current: Lesson,
        val next: Lesson?,
        val secLeft: Int,
        val secToNext: Int,
        val progress: Float,
    ) : DayPhase
    data class Break(
        val previous: Lesson,
        val next: Lesson,
        val secLeft: Int,
        val progress: Float,
    ) : DayPhase
    data object Finished : DayPhase
}

data class DaySnapshot(
    val phase: DayPhase,
    val total: Int,
    val done: Int,
    val remaining: Int,
    val dayProgress: Float,
    val secToDayEnd: Int,
)

/** Чистая логика: по списку уроков и текущему времени определяет состояние дня. */
object DayEngine {
    fun snapshot(lessons: List<Lesson>, nowSec: Int): DaySnapshot {
        val ls = lessons.sortedBy { it.startMin }
        if (ls.isEmpty()) return DaySnapshot(DayPhase.NoLessons, 0, 0, 0, 0f, 0)

        val dayStart = ls.first().startMin * 60
        val dayEnd = ls.maxOf { it.endMin } * 60
        val done = ls.count { it.endMin * 60 <= nowSec }
        val dayProgress = ((nowSec - dayStart).toFloat() / (dayEnd - dayStart).coerceAtLeast(1)).coerceIn(0f, 1f)
        val toEnd = (dayEnd - nowSec).coerceAtLeast(0)

        val phase: DayPhase = when {
            nowSec < dayStart -> DayPhase.BeforeSchool(ls.first(), dayStart - nowSec)
            nowSec >= dayEnd -> DayPhase.Finished
            else -> {
                val cur = ls.firstOrNull { it.startMin * 60 <= nowSec && nowSec < it.endMin * 60 }
                if (cur != null) {
                    val len = ((cur.endMin - cur.startMin) * 60).coerceAtLeast(1)
                    val next = ls.firstOrNull { it.startMin > cur.startMin && it.startMin * 60 >= cur.endMin * 60 }
                        ?: ls.firstOrNull { it.startMin * 60 > nowSec }
                    DayPhase.InLesson(
                        current = cur,
                        next = next,
                        secLeft = cur.endMin * 60 - nowSec,
                        secToNext = if (next != null) (next.startMin * 60 - nowSec).coerceAtLeast(0) else 0,
                        progress = ((nowSec - cur.startMin * 60).toFloat() / len).coerceIn(0f, 1f),
                    )
                } else {
                    val prev = ls.lastOrNull { it.endMin * 60 <= nowSec }
                    val next = ls.firstOrNull { it.startMin * 60 > nowSec }
                    if (prev != null && next != null) {
                        val len = (next.startMin * 60 - prev.endMin * 60).coerceAtLeast(1)
                        DayPhase.Break(prev, next, next.startMin * 60 - nowSec,
                            ((nowSec - prev.endMin * 60).toFloat() / len).coerceIn(0f, 1f))
                    } else DayPhase.Finished
                }
            }
        }
        return DaySnapshot(phase, ls.size, done, ls.size - done, dayProgress, toEnd)
    }
}
