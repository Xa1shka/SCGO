package com.scgo.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.VacationState
import com.scgo.app.domain.Vacations
import com.scgo.app.domain.fmtSec
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoField
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.clickable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val DMY = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val DM = DateTimeFormatter.ofPattern("dd.MM")

private fun daysLeft(v: VacationState, today: LocalDate): Long =
    if (v.ongoing) Duration.between(today.atStartOfDay(), v.end.plusDays(1).atStartOfDay()).toDays()
    else Duration.between(today.atStartOfDay(), v.start.atStartOfDay()).toDays()

/** Счётчики до каникул: ближайшие — крупно с секундами, остальные — строками. */
@Composable
fun VacationsCard(
    now: LocalDateTime, overrides: Map<String, LocalDate>,
    detected: Map<String, Pair<LocalDate, LocalDate>>, modifier: Modifier = Modifier,
) {
    val today = now.toLocalDate()
    val list = remember(today, overrides, detected) { Vacations.resolve(today, overrides, detected) }
    val first = list.first()
    val target = if (first.ongoing) first.end.plusDays(1).atStartOfDay() else first.start.atStartOfDay()
    val secs = Duration.between(now, target).seconds.coerceAtLeast(0)
    val days = secs / 86400
    GlassCard(modifier.fillMaxWidth()) {
        Text(
            if (first.ongoing) "${first.def.name} идут" else "До каникул",
            color = ScgoColors.TextDim, fontSize = 13.sp,
        )
        Gap(2.dp)
        Text(first.def.name.takeIf { !first.ongoing } ?: "До конца:", color = ScgoColors.TextSecondary, fontSize = 14.sp)
        Gap(6.dp)
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedContent(
                targetState = days,
                transitionSpec = {
                    (slideInVertically(tween(300)) { -it / 2 } + fadeIn(tween(300))) togetherWith
                        (slideOutVertically(tween(300)) { it / 2 } + fadeOut(tween(200)))
                },
                label = "vac-days",
            ) { d -> Text("$d", color = ScgoColors.TextPrimary, fontSize = 40.sp, fontFamily = ScgoFonts.pixel) }
            Text(
                " " + Vacations.plural(days, "день", "дня", "дней") + "  " + fmtSec((secs % 86400).toInt()),
                color = ScgoColors.TextSecondary, fontSize = 16.sp, fontFamily = ScgoFonts.pixel,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Text(
            "${first.start.format(DM)} – ${first.end.format(DM)} · ${first.from.label}", color = ScgoColors.TextDim, fontSize = 12.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Gap(12.dp)
        list.drop(1).forEach { v ->
            val d = daysLeft(v, today)
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(v.def.name, color = ScgoColors.TextPrimary, fontSize = 14.sp)
                    Text("${v.start.format(DM)} – ${v.end.format(DM)} · ${v.from.label}", color = ScgoColors.TextDim, fontSize = 11.sp)
                }
                Text(
                    if (v.ongoing) "идут, ещё $d" else "$d " + Vacations.plural(d, "день", "дня", "дней"),
                    color = ScgoColors.TextSecondary, fontSize = 13.sp, fontFamily = ScgoFonts.pixel,
                )
            }
        }
    }
}

/** Настройка начала каникул: у каждой школы свои даты. */
@Composable
fun VacationSettings(vm: ScgoViewModel, overrides: Map<String, LocalDate>, detected: Map<String, Pair<LocalDate, LocalDate>>) {
    val today = LocalDate.now()
    val list = remember(overrides, detected) { Vacations.resolve(today, overrides, detected).sortedBy { v -> Vacations.defs.indexOfFirst { it.id == v.def.id } } }
    var editing by remember { mutableStateOf<VacationState?>(null) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Даты берутся из расписания подключённого дневника: каникулы начинаются на следующий день после последнего урока. Если данных нет, показаны примерные. Нажмите, чтобы указать дату вручную.", color = ScgoColors.TextDim, fontSize = 12.sp)
        list.forEach { v ->
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp))
                    .clickable { editing = v }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(v.def.name, color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text(
                    "${v.start.format(DM)} – ${v.end.format(DM)}\n${v.from.label}",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
    }
    editing?.let { v ->
        var text by remember(v) { mutableStateOf(v.start.format(DMY)) }
        val parsed = runCatching { LocalDate.parse(text.trim(), DMY) }.getOrNull()
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = ScgoColors.Surface,
            title = { Text(v.def.name, color = ScgoColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Первый день каникул (дд.мм.гггг). Длительность — ${v.def.length} дн.", color = ScgoColors.TextDim, fontSize = 13.sp)
                    ScgoField(text, { text = it }, "Дата начала")
                }
            },
            confirmButton = {
                TextButton(enabled = parsed != null, onClick = { vm.setVacationStart(v.def.id, parsed); editing = null }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { vm.setVacationStart(v.def.id, null); editing = null }) { Text("Сбросить") }
            },
        )
    }
}
