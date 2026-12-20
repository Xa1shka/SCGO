package com.scgo.app.ui.screens

import androidx.compose.foundation.background
import com.scgo.app.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.data.db.BellEntity
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.fmtHm
import com.scgo.app.domain.parseHm
import com.scgo.app.domain.weekdayShort
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoField

/** Выбор класса и учебных дней. При первом запуске включает режим «Моё расписание». */
@Composable
fun CustomSetupScreen(vm: ScgoViewModel, s: AppSettings, firstRun: Boolean, onClose: () -> Unit) {
    var cls by remember { mutableStateOf(s.className) }
    var days by remember { mutableStateOf(s.studyDays) }

    Column(Modifier.fillMaxSize()) {
        TopBar(if (firstRun) "Моё расписание" else "Класс и дни", onClose)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Класс", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Gap(8.dp)
                ScgoField(cls, { cls = it }, "Например, 9Б")
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Учебные дни", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Gap(10.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (1..7).forEach { d ->
                        val bit = 1 shl (d - 1)
                        val on = days and bit != 0
                        Text(
                            weekdayShort(d), textAlign = TextAlign.Center, fontSize = 14.sp,
                            color = if (on) Color.White else ScgoColors.TextSecondary,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (on) ScgoColors.Violet.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.07f))
                                .clickable(shape = RoundedCornerShape(12.dp)) { days = days xor bit }.padding(vertical = 12.dp),
                        )
                    }
                }
            }
            Text(
                "Уроки добавляются в разделе «Расписание», время звонков — в Настройки → Звонки и перемены. " +
                    "Электронный дневник можно подключить позже в настройках.",
                color = ScgoColors.TextDim, fontSize = 12.sp,
            )
            GradientButton(if (firstRun) "Начать" else "Сохранить", Modifier.fillMaxWidth(), enabled = days != 0) {
                vm.chooseCustom(cls, days, onClose)
            }
            Gap(20.dp)
        }
    }
}

/** Редактор расписания звонков + быстрый генератор по длительности урока и перемены. */
@Composable
fun BellsScreen(vm: ScgoViewModel, onClose: () -> Unit) {
    val rows = remember { mutableStateListOf<Pair<String, String>>() }
    var genStart by remember { mutableStateOf("08:30") }
    var genLesson by remember { mutableStateOf("45") }
    var genBreak by remember { mutableStateOf("10") }
    var genCount by remember { mutableStateOf("7") }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val b = vm.loadBells()
        rows.clear()
        rows.addAll(b.map { fmtHm(it.startMin) to fmtHm(it.endMin) })
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Звонки и перемены", onClose)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Быстрая настройка", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Gap(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScgoField(genStart, { genStart = it }, "Начало", Modifier.weight(1f), KeyboardType.Number)
                    ScgoField(genCount, { genCount = it }, "Уроков", Modifier.weight(1f), KeyboardType.Number)
                }
                Gap(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScgoField(genLesson, { genLesson = it }, "Урок, мин", Modifier.weight(1f), KeyboardType.Number)
                    ScgoField(genBreak, { genBreak = it }, "Перемена, мин", Modifier.weight(1f), KeyboardType.Number)
                }
                Gap(10.dp)
                GhostButton("Сгенерировать звонки", Modifier.fillMaxWidth()) {
                    val st = parseHm(genStart); val ln = genLesson.toIntOrNull(); val br = genBreak.toIntOrNull(); val n = genCount.toIntOrNull()
                    if (st == null || ln == null || br == null || n == null || ln !in 5..120 || br !in 0..60 || n !in 1..12) {
                        error = "Проверьте значения: время вида 08:30, урок 5–120 мин, перемена 0–60, уроков 1–12."
                    } else if (st + n * ln + (n - 1) * br >= 24 * 60) {
                        error = "Получается слишком поздно — уменьшите число уроков."
                    } else {
                        error = null
                        rows.clear()
                        var t = st
                        repeat(n) { rows.add(fmtHm(t) to fmtHm(t + ln)); t += ln + br }
                    }
                }
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Text("Расписание звонков", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Gap(8.dp)
                rows.forEachIndexed { i, (a, b) ->
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1}", color = ScgoColors.Cyan, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 4.dp))
                        ScgoField(a, { rows[i] = it to b }, "Начало", Modifier.weight(1f), KeyboardType.Number)
                        ScgoField(b, { rows[i] = a to it }, "Конец", Modifier.weight(1f), KeyboardType.Number)
                    }
                }
                Gap(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GhostButton("+ звонок", Modifier.weight(1f)) {
                        val last = rows.lastOrNull()?.second?.let { parseHm(it) } ?: (8 * 60 + 25)
                        val st = (last + 10).coerceAtMost(22 * 60)
                        if (rows.size < 12) rows.add(fmtHm(st) to fmtHm(st + 45))
                    }
                    GhostButton("− звонок", Modifier.weight(1f), color = ScgoColors.Danger) { if (rows.size > 1) rows.removeAt(rows.lastIndex) }
                }
            }
            error?.let { Text(it, color = ScgoColors.Danger, fontSize = 14.sp) }
            GradientButton("Сохранить", Modifier.fillMaxWidth()) {
                val parsed = rows.mapIndexed { i, (a, b) ->
                    val s = parseHm(a); val e = parseHm(b)
                    if (s == null || e == null) null else BellEntity(i + 1, s, e)
                }
                val bad = parsed.indexOfFirst { it == null }
                val list = parsed.filterNotNull()
                when {
                    bad >= 0 -> error = "Звонок ${bad + 1}: время должно быть в формате 08:30."
                    list.any { it.endMin <= it.startMin } -> error = "Конец урока должен быть позже начала."
                    list.zipWithNext().any { (x, y) -> y.startMin < x.endMin } -> error = "Уроки не должны пересекаться."
                    else -> { error = null; vm.saveBells(list, onClose) }
                }
            }
            Gap(20.dp)
        }
    }
}
