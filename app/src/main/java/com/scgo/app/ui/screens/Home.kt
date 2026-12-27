package com.scgo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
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
import com.scgo.app.domain.lessonNo
import com.scgo.app.domain.fmtSec
import com.scgo.app.domain.weekdayName
import com.scgo.app.domain.visibleHomeBlocks
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.CountdownRing
import com.scgo.app.ui.theme.ChimesCard
import com.scgo.app.ui.theme.isNewYearSeason
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoLayout
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.SectionTitle
import java.time.LocalDate

private val Tnum = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun HomeScreen(vm: ScgoViewModel, settings: AppSettings) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val todayList by vm.todayLessons.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val festive = settings.newYearOn && isNewYearSeason(today)
        val now by vm.now.collectAsStateWithLifecycle()
        // Порядок и набор блоков: стандартный или свой (Опции → режим разработчика → Свой интерфейс).
        val editing by vm.editing.collectAsStateWithLifecycle()
        settings.visibleHomeBlocks().forEach { block ->
          EditableBlock(vm, settings, block, editing) {
            when (block) {
                "HEADER" -> Header(today)
                "CHIMES" -> if (festive) ChimesCard(now)
                "PHASE" -> PhaseBlock(settings, snap, todayList)
                "DAY" -> if (snap.total > 0) DayCard(snap)
                "EXTRAS" -> if (settings.source != Source.NONE) HomeExtras(vm, snap, today)
            }
          }
        }
        Gap(8.dp)
    }
}

@Composable
private fun PhaseBlock(settings: AppSettings, snap: DaySnapshot, todayList: List<Lesson>) {
    when (val p = snap.phase) {
            is DayPhase.NoLessons -> InfoCard(
                "Сегодня уроков нет",
                if (settings.source == Source.CUSTOM) "Добавьте уроки в разделе «Уроки»." else "Отдыхайте или обновите расписание в настройках.",
            )
            is DayPhase.BeforeSchool -> Hero(
                status = "До начала уроков",
                range = lessonRange(p.first),
                title = p.first.subject, subtitle = lessonMeta(p.first),
                caption = "до первого урока", secLeft = p.secLeft,
                progress = 1f - (p.secLeft / 3600f).coerceIn(0f, 1f),
                footer = "Первый урок в ${fmtHm(p.first.startMin)}",
            )
            is DayPhase.InLesson -> {
                Hero(
                    status = "Урок ${lessonNo(p.current, todayList)}",
                    range = lessonRange(p.current),
                    title = p.current.subject, subtitle = lessonMeta(p.current),
                    caption = "до звонка", secLeft = p.secLeft, progress = p.progress,
                    footer = "Закончится в ${fmtHm(p.current.endMin)}",
                )
                if (p.next != null) NextCard("Следующий урок", p.next, p.secToNext)
                else InfoCard("Это последний урок", "После звонка учебный день завершён.")
            }
            is DayPhase.Break -> Hero(
                status = "Перемена",
                range = lessonRange(p.next),
                title = p.next.subject, subtitle = lessonMeta(p.next),
                caption = "до начала урока ${lessonNo(p.next, todayList)}", secLeft = p.secLeft, progress = p.progress,
                footer = "Следующий урок начнётся в ${fmtHm(p.next.startMin)}",
            )
            is DayPhase.Finished -> FinishedCard(snap)
        }
}

@Composable
private fun Header(today: LocalDate) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(
            weekdayName(today).replaceFirstChar { it.uppercase() }, color = ScgoColors.TextPrimary,
            fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp,
        )
        Text(dateLong(today), color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

private fun lessonRange(l: Lesson) = "${fmtHm(l.startMin)} – ${fmtHm(l.endMin)}"

private fun lessonMeta(l: Lesson): String =
    listOfNotNull(
        l.room.takeIf { it.isNotBlank() }?.let { "каб. $it" },
        l.teacher.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

@Composable
private fun Hero(
    status: String, range: String, title: String, subtitle: String,
    caption: String, secLeft: Int, progress: Float, footer: String,
) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Pill(status, ScgoColors.TextPrimary)
            Box(Modifier.weight(1f))
            Text(range, color = ScgoColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium, style = Tnum)
        }
        Gap(18.dp)
        Text(title, color = ScgoColors.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, lineHeight = 34.sp)
        if (subtitle.isNotBlank()) {
            Gap(4.dp)
            Text(subtitle, color = ScgoColors.TextDim, fontSize = 14.sp)
        }
        Gap(12.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CountdownRing(progress, diameter = 250.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(caption, color = ScgoColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Gap(4.dp)
                    Text(
                        fmtSec(secLeft), color = ScgoColors.TextPrimary,
                        fontFamily = ScgoFonts.pixel,
                        style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Normal),
                    )
                }
            }
        }
        Gap(12.dp)
        Text(footer, color = ScgoColors.TextSecondary, fontSize = 14.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun NextCard(label: String, l: Lesson, secTo: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(label)
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.subject, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Gap(2.dp)
                    Text(
                        listOf("Начало в ${fmtHm(l.startMin)}", lessonMeta(l)).filter { it.isNotBlank() }.joinToString(" · "),
                        color = ScgoColors.TextDim, fontSize = 13.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("через", color = ScgoColors.TextDim, fontSize = 11.sp)
                    Text(fmtSec(secTo), color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium, style = Tnum)
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Gap(4.dp)
        Text(text, color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun FinishedCard(snap: DaySnapshot) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
        Pill("День завершён", ScgoColors.TextPrimary)
        Gap(16.dp)
        Text("Уроки закончились", color = ScgoColors.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, lineHeight = 34.sp)
        Gap(6.dp)
        Text("Уроков сегодня: ${snap.total}. Хорошего отдыха.", color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun DayCard(snap: DaySnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Прогресс дня")
        GlassCard(Modifier.fillMaxWidth()) {
            ProgressBar(snap.dayProgress)
            Gap(16.dp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Stat("Пройдено", "${snap.done}", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(ScgoColors.Divider))
                Stat("Осталось", "${snap.remaining}", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(ScgoColors.Divider))
                Stat("До конца дня", fmtSec(snap.secToDayEnd), Modifier.weight(1.7f))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp)) {
        Text(value, color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium, style = Tnum)
        Text(label, color = ScgoColors.TextDim, fontSize = 12.sp)
    }
}
