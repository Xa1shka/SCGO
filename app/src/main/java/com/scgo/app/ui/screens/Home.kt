package com.scgo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.font.FontFamily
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
import com.scgo.app.ui.theme.Hair
import com.scgo.app.ui.theme.SectionTitle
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header(today)
        when (val p = snap.phase) {
            is DayPhase.NoLessons -> InfoCard(
                "Сегодня уроков нет",
                if (settings.source == Source.CUSTOM) "Добавьте уроки в разделе «Расписание»." else "Отдыхайте или обновите расписание в настройках.",
            )
            is DayPhase.BeforeSchool -> Hero(
                status = "До начала", accent = ScgoColors.Amber,
                range = "с ${fmtHm(p.first.startMin)}",
                title = p.first.subject, subtitle = lessonMeta(p.first),
                caption = "до первого урока", secLeft = p.secLeft,
                progress = 1f - (p.secLeft / 3600f).coerceIn(0f, 1f),
                footer = "Первый урок в ${fmtHm(p.first.startMin)}",
            )
            is DayPhase.InLesson -> {
                Hero(
                    status = "Урок ${p.current.number}", accent = subjectColor(p.current.subject),
                    range = "${fmtHm(p.current.startMin)} — ${fmtHm(p.current.endMin)}",
                    title = p.current.subject, subtitle = lessonMeta(p.current),
                    caption = "до звонка", secLeft = p.secLeft, progress = p.progress,
                    footer = "Закончится в ${fmtHm(p.current.endMin)}",
                )
                if (p.next != null) NextCard("Далее", p.next, "через ${fmtSec(p.secToNext)}")
                else InfoCard("Это последний урок", "После звонка учебный день завершён.")
            }
            is DayPhase.Break -> {
                Hero(
                    status = "Перемена", accent = ScgoColors.Cyan,
                    range = "урок ${p.next.number} в ${fmtHm(p.next.startMin)}",
                    title = p.next.subject, subtitle = lessonMeta(p.next),
                    caption = "до конца перемены", secLeft = p.secLeft, progress = p.progress,
                    footer = "Следующий урок: ${p.next.subject}",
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
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        ScgoLogo(size = 20)
        Box(Modifier.weight(1f).padding(horizontal = 14.dp).height(Hair).background(Color.White.copy(alpha = 0.22f)))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                weekdayName(today).uppercase(), color = ScgoColors.TextPrimary, fontSize = 11.sp,
                letterSpacing = 2.4.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium,
            )
            Text(
                dateLong(today).uppercase(), color = ScgoColors.TextDim, fontSize = 11.sp,
                letterSpacing = 2.4.sp, fontFamily = FontFamily.Monospace,
            )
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
    status: String, accent: Color, range: String, title: String, subtitle: String,
    caption: String, secLeft: Int, progress: Float, footer: String,
) {
    GlassCard(Modifier.fillMaxWidth(), highlight = accent, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Pill(status, accent)
            Box(Modifier.weight(1f))
            Text(
                range.uppercase(), color = ScgoColors.TextSecondary, fontSize = 11.sp,
                letterSpacing = 1.8.sp, fontFamily = FontFamily.Monospace,
            )
        }
        Gap(18.dp)
        Text(title, color = ScgoColors.TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Light, lineHeight = 38.sp, letterSpacing = (-0.5).sp)
        if (subtitle.isNotBlank()) {
            Gap(4.dp)
            Text(subtitle, color = ScgoColors.TextDim, fontSize = 13.sp, letterSpacing = 0.3.sp)
        }
        Gap(8.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CountdownRing(progress) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        caption.uppercase(), color = ScgoColors.TextDim, fontSize = 10.sp,
                        letterSpacing = 2.6.sp, fontFamily = FontFamily.Monospace,
                    )
                    Gap(2.dp)
                    Text(
                        fmtSec(secLeft), color = ScgoColors.TextPrimary,
                        style = TextStyle(fontSize = 56.sp, fontWeight = FontWeight.ExtraLight, fontFeatureSettings = "tnum", letterSpacing = (-1).sp),
                    )
                }
            }
        }
        Gap(8.dp)
        Box(Modifier.fillMaxWidth().height(Hair).background(Color.White.copy(alpha = 0.2f)))
        Gap(12.dp)
        Text(
            footer.uppercase(), color = ScgoColors.TextSecondary, fontSize = 11.sp, letterSpacing = 1.8.sp,
            fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NextCard(label: String, l: Lesson, hint: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(label)
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "%02d".format(l.number), color = ScgoColors.TextPrimary,
                    style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.ExtraLight, fontFeatureSettings = "tnum"),
                )
                Box(Modifier.padding(horizontal = 14.dp).width(Hair).height(44.dp).background(Color.White.copy(alpha = 0.3f)))
                Column(Modifier.weight(1f)) {
                    Text(l.subject, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Text(
                        listOf("${fmtHm(l.startMin)}–${fmtHm(l.endMin)}", lessonMeta(l)).filter { it.isNotBlank() }.joinToString(" · "),
                        color = ScgoColors.TextDim, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                    )
                }
                Text(hint, color = ScgoColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light)
        Gap(4.dp)
        Text(text, color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun FinishedCard(snap: DaySnapshot) {
    GlassCard(Modifier.fillMaxWidth(), highlight = ScgoColors.Success, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
        Pill("День завершён", ScgoColors.Success)
        Gap(16.dp)
        Text("Уроки закончились", color = ScgoColors.TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Light, lineHeight = 38.sp)
        Gap(6.dp)
        Text("Уроков сегодня: ${snap.total}. Хорошего отдыха.", color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun DayCard(snap: DaySnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Прогресс дня")
        GlassCard(Modifier.fillMaxWidth()) {
            ProgressBar(snap.dayProgress)
            Gap(16.dp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Stat("Пройдено", "${snap.done}", Modifier.weight(1f))
                Box(Modifier.width(Hair).height(36.dp).background(Color.White.copy(alpha = 0.25f)))
                Stat("Осталось", "${snap.remaining}", Modifier.weight(1f))
                Box(Modifier.width(Hair).height(36.dp).background(Color.White.copy(alpha = 0.25f)))
                Stat("До конца", fmtSec(snap.secToDayEnd), Modifier.weight(1.4f))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp)) {
        Text(value, color = ScgoColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraLight, style = TextStyle(fontFeatureSettings = "tnum"))
        Text(label.uppercase(), color = ScgoColors.TextDim, fontSize = 10.sp, letterSpacing = 1.8.sp, fontFamily = FontFamily.Monospace)
    }
}
