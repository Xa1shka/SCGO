package com.scgo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.fmtHm
import com.scgo.app.domain.weekdayShort
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.clickable
import com.scgo.app.ui.theme.subjectColor
import java.time.LocalDate

/**
 * Название в узкой ячейке: «Труд (технология)» -> «Труд» / «(технология)», «Вероятность и Статистика» -> по словам.
 * Слово переносится на новую строку целиком; шрифт уменьшается только если одно слово шире ячейки.
 */
@Composable
private fun SubjectText(text: String, color: Color) {
    var size by remember(text) { mutableStateOf(11f) }
    Text(
        text.trim(), color = color, fontSize = size.sp, lineHeight = (size + 2f).sp,
        maxLines = 4, softWrap = true, textAlign = TextAlign.Center,
        onTextLayout = { r -> if ((r.hasVisualOverflow || r.lineCount > 3) && size > 7f) size -= 0.5f },
    )
}

/**
 * Таблица предметов на всю неделю: столбцы — дни, строки — номера уроков.
 * Нажатие на ячейку: в «Моём расписании» — правка урока, иначе — подробности.
 */
@Composable
fun WeekTable(
    days: List<LocalDate>, lessons: List<List<Lesson>>, today: LocalDate, nowMin: Int,
    custom: Boolean, onEdit: (Lesson) -> Unit,
) {
    // lessons — Пн..Вс, days — подмножество дней недели, которое показываем
    fun forDay(d: LocalDate): List<Lesson> = lessons.getOrNull(d.dayOfWeek.value - 1).orEmpty()
    val maxNo = days.maxOfOrNull { d -> forDay(d).maxOfOrNull { it.number } ?: 0 } ?: 0
    var details by remember { mutableStateOf<Lesson?>(null) }

    if (maxNo == 0) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("На этой неделе уроков нет", color = ScgoColors.TextPrimary, fontSize = 16.sp)
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.width(36.dp))
            days.forEach { d ->
                val isToday = d == today
                Box(
                    Modifier.weight(1f).padding(horizontal = 2.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (isToday) Color.White else Color.Transparent).padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        weekdayShort(d.dayOfWeek.value), fontSize = 12.sp, fontFamily = ScgoFonts.pixel,
                        color = if (isToday) Color.Black else ScgoColors.TextSecondary,
                    )
                }
            }
        }
        for (n in 1..maxNo) {
            val time = days.firstNotNullOfOrNull { d -> forDay(d).firstOrNull { it.number == n } }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Column(Modifier.width(36.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("$n", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontFamily = ScgoFonts.pixel)
                    if (time != null) Text(fmtHm(time.startMin), color = ScgoColors.TextDim, fontSize = 8.sp)
                }
                days.forEach { d ->
                    val l = forDay(d).firstOrNull { it.number == n }
                    val shape = RoundedCornerShape(10.dp)
                    val live = l != null && d == today && nowMin in l.startMin until l.endMin
                    Box(
                        Modifier.weight(1f).padding(2.dp).heightIn(min = 54.dp).fillMaxHeight().clip(shape)
                            .background(if (l != null) subjectColor(l.subject).copy(alpha = 0.18f) else ScgoColors.Surface)
                            .let { m -> if (live) m.border(1.dp, Color.White, shape) else m }
                            .let { m -> if (l != null) m.clickable(shape = shape) { if (custom || l.manual) onEdit(l) else details = l } else m }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (l != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            SubjectText(l.subject, subjectColor(l.subject))
                            if (l.room.isNotBlank()) Text(l.room, color = ScgoColors.TextDim, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        Gap(90.dp)
    }
    details?.let { l ->
        AlertDialog(
            onDismissRequest = { details = null },
            containerColor = ScgoColors.Surface,
            title = { Text(l.subject, color = ScgoColors.TextPrimary) },
            text = {
                Column {
                    Text("Урок ${l.number} · ${fmtHm(l.startMin)}–${fmtHm(l.endMin)}", color = ScgoColors.TextSecondary)
                    if (l.room.isNotBlank()) Text("Кабинет: ${l.room}", color = ScgoColors.TextSecondary)
                    if (l.teacher.isNotBlank()) Text("Учитель: ${l.teacher}", color = ScgoColors.TextSecondary)
                }
            },
            confirmButton = { TextButton(onClick = { details = null }) { Text("Закрыть") } },
        )
    }
}
