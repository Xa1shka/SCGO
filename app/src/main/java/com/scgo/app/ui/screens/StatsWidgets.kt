package com.scgo.app.ui.screens

import androidx.compose.runtime.setValue
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.FitText
import androidx.compose.foundation.clickable
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.scgo.app.domain.dateLong
import com.scgo.app.domain.fmtHm
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.subjectColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.SectionTitle

@Composable
fun StatsScreen(vm: ScgoViewModel) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Статистика", color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel)
        listOf("TODAY", "WEEK", "LOAD", "SUBJECTS", "WINDOWS", "SHARE").forEach { StatsBlock(vm, it) }
    }
}

/** Один раздел статистики: используется и в «Итогах», и отдельным блоком на главной. */
@Composable
fun StatsBlock(vm: ScgoViewModel, key: String) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val week by vm.weekLessons.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val nowMin by vm.nowMinute.collectAsStateWithLifecycle()
    val todayList by vm.todayLessons.collectAsStateWithLifecycle()

    val todayIdx = today.dayOfWeek.value - 1
    val weekTotal = week.sumOf { it.size }
    val weekMinutes = week.sumOf { d -> d.sumOf { it.endMin - it.startMin } }
    var weekDone = 0
    week.forEachIndexed { i, d ->
        weekDone += when {
            i < todayIdx -> d.size
            i == todayIdx -> d.count { it.endMin <= nowMin }
            else -> 0
        }
    }

    when (key) {
        "TODAY" -> {
        SectionTitle("Сегодня")
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Big("${snap.done}", "пройдено"); Big("${snap.remaining}", "осталось"); Big("${snap.total}", "всего")
            }
            Gap(12.dp)
            ProgressBar(snap.dayProgress)
        }
        }
        "WEEK" -> {
        SectionTitle("Неделя")
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Big("$weekDone", "пройдено"); Big("$weekTotal", "уроков"); Big("${weekMinutes / 60} ч ${weekMinutes % 60} м", "занятий")
            }
            Gap(12.dp)
            ProgressBar(if (weekTotal == 0) 0f else weekDone.toFloat() / weekTotal)
        }
        }
        "LOAD" -> {
        // ---- SCGO Statistics: нагрузка по дням, предметы, «окна», шеринг ----
        SectionTitle("Нагрузка по дням")
        GlassCard(Modifier.fillMaxWidth()) {
            val names = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
            var picked by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(-1) }
            val sel = if (picked < 0) todayIdx else picked
            val max = (week.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                names.forEachIndexed { i, n ->
                    val c = week.getOrNull(i)?.size ?: 0
                    Column(Modifier.clickable { picked = i }.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$c", color = ScgoColors.TextSecondary, fontSize = 11.sp)
                        Box(
                            Modifier.width(22.dp).height((6 + 64f * c / max).dp).clip(RoundedCornerShape(6.dp))
                                .background(if (i == sel) ScgoColors.Cyan else ScgoColors.Violet.copy(alpha = 0.7f))
                        )
                        Text(n, color = if (i == sel) ScgoColors.TextPrimary else ScgoColors.TextDim, fontSize = 11.sp)
                    }
                }
            }
            val day = week.getOrNull(sel).orEmpty()
            val active = week.count { it.isNotEmpty() }.coerceAtLeast(1)
            Gap(10.dp)
            Text("${names[sel]}: уроков — ${day.size}", color = ScgoColors.TextPrimary, fontSize = 18.sp, fontFamily = ScgoFonts.pixel)
            day.sortedBy { it.startMin }.forEach {
                Text("${fmtHm(it.startMin)}  ${it.subject}", color = ScgoColors.TextSecondary, fontSize = 13.sp)
            }
            Text("В среднем за день: ${Math.round(weekTotal.toFloat() / active)}", color = ScgoColors.TextDim, fontSize = 12.sp)
        }
        }
        "SUBJECTS" -> {
        val bySubject = week.flatten().groupBy { it.subject.trim() }
            .map { (k, v) -> Triple(k, v.size, v.sumOf { it.endMin - it.startMin }) }
            .sortedByDescending { it.third }
        if (bySubject.isNotEmpty()) {
            SectionTitle("Предметы за неделю")
            GlassCard(Modifier.fillMaxWidth()) {
                val top = bySubject.first().third.coerceAtLeast(1)
                bySubject.forEachIndexed { i, (name, cnt, min) ->
                    if (i > 0) Gap(10.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, color = subjectColor(name), fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Text("$cnt ур. · $min мин (${min / 60} ч ${min % 60} м)", color = ScgoColors.TextSecondary, fontSize = 12.sp)
                    }
                    Gap(4.dp)
                    ProgressBar(min.toFloat() / top)
                }
            }
        }
        }
        "WINDOWS" -> {
        // «Окно» — редкая, нетипичная перемена. Длительность, которая повторяется чаще двух раз за день
        // (обычные 10-минутные перемены), окном не считается. Из оставшихся берём три самые большие;
        // если третья равна второй, показываем две.
        val allGaps = todayList.sortedBy { it.startMin }.zipWithNext().filter { gapLen(it) > 0 }
        val regular = allGaps.groupingBy { gapLen(it) }.eachCount().filterValues { it > 2 }.keys
        val gaps = allGaps.filter { gapLen(it) !in regular }.sortedByDescending { gapLen(it) }
        val windows = gaps.take(3).let { top ->
            if (top.size == 3 && gapLen(top[2]) == gapLen(top[1])) top.take(2) else top
        }
        SectionTitle("Окна сегодня")
        if (windows.isEmpty()) GlassCard(Modifier.fillMaxWidth()) {
            Text("Все перемены обычные", color = ScgoColors.TextSecondary, fontSize = 14.sp)
        } else windows.forEach { (a, b) ->
            GlassCard(Modifier.fillMaxWidth()) {
                Text("${b.startMin - a.endMin} минут · с ${fmtHm(a.endMin)} до ${fmtHm(b.startMin)}", color = ScgoColors.TextDim, fontSize = 13.sp)
                FitText("${fmtHm(a.endMin)}–${fmtHm(b.startMin)}", color = ScgoColors.TextPrimary, fontSize = 34.sp, minSize = 20.sp, fontFamily = ScgoFonts.pixel)
                Text("${a.subject} → ${b.subject}", color = ScgoColors.TextSecondary, fontSize = 14.sp)
            }
        }
        }
        "SHARE" -> {
        val ctx = LocalContext.current
        GradientButton("Поделиться расписанием на сегодня", Modifier.fillMaxWidth(), enabled = todayList.isNotEmpty()) {
            val text = buildString {
                append("Расписание на ${dateLong(today)}\n")
                todayList.sortedBy { it.startMin }.forEach {
                    append("${it.number}. ${fmtHm(it.startMin)}–${fmtHm(it.endMin)} ${it.subject}")
                    if (it.room.isNotBlank()) append(" (каб. ${it.room})")
                    append('\n')
                }
                append("— SCGO")
            }
            ctx.startActivity(
                Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Поделиться")
            )
        }
        }
    }
}


private fun gapLen(p: Pair<com.scgo.app.domain.Lesson, com.scgo.app.domain.Lesson>): Int = p.second.startMin - p.first.endMin

@Composable
private fun Big(value: String, label: String) {
    Column {
        Text(value, color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel)
        Text(label, color = ScgoColors.TextSecondary, fontSize = 12.sp)
    }
}

