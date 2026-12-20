package com.scgo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.DayPhase
import com.scgo.app.domain.DaySnapshot
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.Source
import com.scgo.app.domain.dateLong
import com.scgo.app.domain.fmtHm
import com.scgo.app.domain.fmtSec
import com.scgo.app.domain.weekdayName
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.CountdownRing
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoLogo
import com.scgo.app.ui.theme.subjectColor
import java.time.LocalDate

@Composable
fun HomeScreen(vm: ScgoViewModel, settings: AppSettings) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header(today)
        when (val p = snap.phase) {
            is DayPhase.NoLessons -> InfoCard(
                "Сегодня уроков нет",
                if (settings.source == Source.CUSTOM) "Добавьте уроки в разделе «Расписание»." else "Отдыхайте или обновите расписание в настройках.",
            )
            is DayPhase.BeforeSchool -> Hero(
                status = "До начала уроков", accent = ScgoColors.Amber,
                title = p.first.subject, subtitle = lessonMeta(p.first),
                caption = "До начала урока", secLeft = p.secLeft,
                progress = 1f - (p.secLeft / 3600f).coerceIn(0f, 1f),
                footer = "Первый урок в ${fmtHm(p.first.startMin)}",
            )
            is DayPhase.InLesson -> {
                Hero(
                    status = "Урок ${p.current.number}", accent = subjectColor(p.current.subject),
                    title = p.current.subject, subtitle = lessonMeta(p.current),
                    caption = "До звонка", secLeft = p.secLeft, progress = p.progress,
                    footer = "Закончится в ${fmtHm(p.current.endMin)}",
                )
                if (p.next != null) NextCard("Следующий урок", p.next, "через ${fmtSec(p.secToNext)}")
                else InfoCard("Это последний урок", "После звонка учебный день завершён.")
            }
            is DayPhase.Break -> {
                Hero(
                    status = "Перемена", accent = ScgoColors.Cyan,
                    title = "Далее: ${p.next.subject}", subtitle = lessonMeta(p.next),
                    caption = "До конца перемены", secLeft = p.secLeft, progress = p.progress,
                    footer = "Урок ${p.next.number} начнётся в ${fmtHm(p.next.startMin)}",
                )
            }
            is DayPhase.Finished -> FinishedCard(snap)
        }
        if (snap.total > 0) DayCard(snap)
        Gap(8.dp)
    }
}

@Composable
private fun Header(today: LocalDate) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ScgoLogo(size = 28)
        Box(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(weekdayName(today).replaceFirstChar { it.uppercase() }, color = ScgoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(dateLong(today), color = ScgoColors.TextSecondary, fontSize = 13.sp)
        }
    }
}

private fun lessonMeta(l: Lesson): String =
    listOfNotNull(
        l.room.takeIf { it.isNotBlank() }?.let { "каб. $it" },
        l.teacher.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

@Composable
private fun Hero(
    status: String, accent: Color, title: String, subtitle: String,
    caption: String, secLeft: Int, progress: Float, footer: String,
) {
    GlassCard(Modifier.fillMaxWidth(), highlight = accent) {
        Pill(status, accent)
        Gap(10.dp)
        Text(title, color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
        if (subtitle.isNotBlank()) Text(subtitle, color = ScgoColors.TextSecondary, fontSize = 14.sp)
        Gap(10.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CountdownRing(progress) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(caption, color = ScgoColors.TextSecondary, fontSize = 13.sp)
                    Text(
                        fmtSec(secLeft), color = ScgoColors.TextPrimary,
                        style = TextStyle(fontSize = 52.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
        Gap(6.dp)
        Text(footer, color = ScgoColors.TextSecondary, fontSize = 14.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun NextCard(label: String, l: Lesson, hint: String) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(label.uppercase(), color = ScgoColors.TextDim, fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold)
        Gap(6.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(end = 12.dp)) { Pill("№${l.number}", subjectColor(l.subject)) }
            Column(Modifier.weight(1f)) {
                Text(l.subject, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    listOf("${fmtHm(l.startMin)}–${fmtHm(l.endMin)}", lessonMeta(l)).filter { it.isNotBlank() }.joinToString(" · "),
                    color = ScgoColors.TextSecondary, fontSize = 13.sp,
                )
            }
            Text(hint, color = ScgoColors.Cyan, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Gap(4.dp)
        Text(text, color = ScgoColors.TextSecondary, fontSize = 14.sp)
    }
}

@Composable
private fun FinishedCard(snap: DaySnapshot) {
    GlassCard(Modifier.fillMaxWidth(), highlight = ScgoColors.Success) {
        Pill("Учебный день завершён", ScgoColors.Success)
        Gap(12.dp)
        Text("Уроки закончились 🎉", color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Gap(4.dp)
        Text("Сегодня пройдено уроков: ${snap.total}. Хорошего отдыха!", color = ScgoColors.TextSecondary, fontSize = 14.sp)
    }
}

@Composable
private fun DayCard(snap: DaySnapshot) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("ПРОГРЕСС ДНЯ", color = ScgoColors.TextDim, fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold)
        Gap(10.dp)
        ProgressBar(snap.dayProgress)
        Gap(12.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("Пройдено", "${snap.done}")
            Stat("Осталось", "${snap.remaining}")
            Stat("До конца дня", fmtSec(snap.secToDayEnd))
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(value, color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(fontFeatureSettings = "tnum"))
        Text(label, color = ScgoColors.TextSecondary, fontSize = 12.sp)
    }
}
