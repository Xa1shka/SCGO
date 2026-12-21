package com.scgo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.domain.DaySnapshot
import com.scgo.app.domain.MarkItem
import com.scgo.app.domain.Vacations
import com.scgo.app.domain.dateLong
import com.scgo.app.domain.markNumber
import com.scgo.app.domain.weightedAverage
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.SectionTitle
import com.scgo.app.ui.theme.clickable
import java.time.LocalDate
import kotlin.math.ceil

private val Tnum = TextStyle(fontFeatureSettings = "tnum")

/** Дополнительные карточки главной: неделя, домашка на ближайший учебный день, оценки и серия без двоек. */
@Composable
fun HomeExtras(vm: ScgoViewModel, snap: DaySnapshot, today: LocalDate) {
    val week by vm.weekLessons.collectAsStateWithLifecycle()
    val diary by vm.diaryData.collectAsStateWithLifecycle()
    WeekCard(week, snap, today)
    HomeworkCard(diary.homework.map { Triple(it.epochDay, it.subject, it.text) }, today)
    MarksCard(diary.marks, today)
}

// ---------------------------------------------------------------- неделя

@Composable
private fun WeekCard(week: List<List<com.scgo.app.domain.Lesson>>, snap: DaySnapshot, today: LocalDate) {
    if (week.size < 7) return
    val idx = today.dayOfWeek.value - 1
    val total = week.sumOf { it.size }
    if (total == 0) return
    val left = (idx + 1..6).sumOf { week[it].size } + snap.remaining
    val done = (total - left).coerceIn(0, total)
    val toWeekend = 6 - today.dayOfWeek.value // Пн=5 ... Пт=1, Сб/Вс — уже выходные

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Неделя")
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (toWeekend <= 0) "Выходные!" else "До выходных: $toWeekend ${Vacations.plural(toWeekend.toLong(), "день", "дня", "дней")}",
                    color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Pill("$done / $total", ScgoColors.TextSecondary)
            }
            Gap(12.dp)
            ProgressBar(done.toFloat() / total)
            Gap(8.dp)
            Text(
                if (left == 0) "Все уроки недели позади." else "Осталось уроков за неделю: $left",
                color = ScgoColors.TextDim, fontSize = 13.sp,
            )
        }
    }
}

// ---------------------------------------------------------------- домашка

@Composable
private fun HomeworkCard(items: List<Triple<Long, String, String>>, today: LocalDate) {
    val horizon = today.toEpochDay() + 7
    val nextDay = items.map { it.first }.filter { it > today.toEpochDay() && it <= horizon }.minOrNull() ?: return
    val list = items.filter { it.first == nextDay && it.third.isNotBlank() }
    if (list.isEmpty()) return
    val date = LocalDate.ofEpochDay(nextDay)
    val title = if (nextDay == today.toEpochDay() + 1) "Домашка на завтра" else "Домашка на ${dateLong(date)}"

    val doneKeys = rememberSaveable(
        saver = listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<String>, String>(
            save = { it.toList() }, restore = { it.toMutableStateList() },
        ),
    ) { mutableStateListOf<String>() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        GlassCard(Modifier.fillMaxWidth()) {
            val shown = list.take(6)
            shown.forEachIndexed { i, (day, subject, text) ->
                val key = "$day|$subject|${text.hashCode()}"
                val done = key in doneKeys
                if (i > 0) Gap(10.dp)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable { if (done) doneKeys.remove(key) else doneKeys.add(key) },
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        Modifier.padding(top = 2.dp).size(20.dp).clip(RoundedCornerShape(7.dp))
                            .background(if (done) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Transparent)
                            .border(1.5.dp, if (done) androidx.compose.ui.graphics.Color.White else ScgoColors.TextDim, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (done) Text("✓", color = androidx.compose.ui.graphics.Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(
                            subject, color = if (done) ScgoColors.TextDim else ScgoColors.TextPrimary,
                            fontSize = 15.sp, fontWeight = FontWeight.Medium,
                            textDecoration = if (done) TextDecoration.LineThrough else null,
                        )
                        Text(
                            text.trim(), color = ScgoColors.TextDim, fontSize = 13.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            textDecoration = if (done) TextDecoration.LineThrough else null,
                        )
                    }
                }
            }
            if (list.size > shown.size) {
                Gap(8.dp)
                Text("И ещё ${list.size - shown.size} — в разделе «Дневник»", color = ScgoColors.TextDim, fontSize = 12.sp)
            }
            Gap(10.dp)
            val left = shown.count { "${it.first}|${it.second}|${it.third.hashCode()}" !in doneKeys }
            Text(
                if (left == 0) "Всё сделано. Можно выдыхать." else "Осталось сделать: $left",
                color = ScgoColors.TextSecondary, fontSize = 13.sp,
            )
        }
    }
}

// ---------------------------------------------------------------- оценки

private fun needFives(sum: Double, w: Double): Int = ceil((4.5 * w - sum) / 0.5).toInt()

@Composable
private fun MarksCard(marks: List<MarkItem>, today: LocalDate) {
    if (marks.isEmpty()) return
    val t = today.toEpochDay()
    val recent = marks.filter { it.epochDay in (t - 30)..t }
    val avg = weightedAverage(recent)

    // Серия без двоек: дней с последней «1» или «2».
    val lastLow = marks.filter { (markNumber(it.value) ?: 5.0) < 2.5 && it.epochDay <= t }.maxOfOrNull { it.epochDay }
    val streak = lastLow?.let { (t - it).toInt() }

    // Предмет, который проще всего подтянуть до «5»: нужно меньше всего пятёрок подряд.
    var hint: Triple<String, Double, Int>? = null
    recent.groupBy { it.subject.trim() }.forEach { (subject, list) ->
        val nums = list.mapNotNull { m -> markNumber(m.value)?.let { n -> n to (if (m.weight > 0) m.weight.toDouble() else 1.0) } }
        if (nums.size < 2) return@forEach
        val w = nums.sumOf { it.second }
        val sum = nums.sumOf { it.first * it.second }
        val a = sum / w
        if (a >= 4.5) return@forEach
        val n = needFives(sum, w)
        if (n in 1..8 && (hint == null || n < hint!!.third)) hint = Triple(subject, a, n)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Оценки")
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        avg?.let { "%.2f".format(it) } ?: "—", color = ScgoColors.TextPrimary,
                        fontFamily = ScgoFonts.pixel, style = TextStyle(fontSize = 34.sp), 
                    )
                    Text("средний балл за 30 дней", color = ScgoColors.TextDim, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        when {
                            streak == null -> "Двоек нет"
                            streak == 0 -> "Двойка сегодня"
                            else -> "$streak ${Vacations.plural(streak.toLong(), "день", "дня", "дней")}"
                        },
                        color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium, style = Tnum,
                    )
                    Text("без двоек", color = ScgoColors.TextDim, fontSize = 12.sp)
                }
            }
            val last = marks.filter { it.epochDay <= t }.sortedByDescending { it.epochDay }.take(3)
            if (last.isNotEmpty()) {
                Gap(14.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    last.forEach { m -> Pill("${m.value} · ${m.subject.take(12)}", ScgoColors.TextSecondary) }
                }
            }
            hint?.let { (subject, a, n) ->
                Gap(14.dp)
                val aText = "%.1f".format(a)
                Text(
                    "Подтянуть: $subject ($aText). Ещё $n ${Vacations.plural(n.toLong(), "пятёрка", "пятёрки", "пятёрок")} подряд, и выйдет «5».",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp,
                )
            }
        }
    }
}
