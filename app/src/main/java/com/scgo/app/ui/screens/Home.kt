package com.scgo.app.ui.screens

import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import com.scgo.app.ui.theme.popOnTap
import com.scgo.app.ui.theme.RollingText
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
import com.scgo.app.ui.theme.FitText
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoLayout
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.SectionTitle
import java.time.LocalDate
import java.time.LocalDateTime
import com.scgo.app.ui.theme.NewYearCard
import com.scgo.app.ui.theme.isNewYearSeason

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
        // Порядок и набор блоков: стандартный или свой (Опции → режим разработчика → Свой интерфейс).
        val editing by vm.editing.collectAsStateWithLifecycle()
        val block: @Composable (String) -> Unit = { key ->
            when (key) {
                "HEADER" -> Header(today)
                "NOTES" -> NotesCard()
                "PHASE" -> PhaseBlock(settings, snap, todayList)
                "NEWYEAR" -> NewYearBlock(settings)
                "DAY" -> if (snap.total > 0) DayCard(snap)
                "WEEK", "HOMEWORK" -> if (settings.source != Source.NONE) HomeExtras(vm, snap, today, key)
                "LOAD", "SUBJECTS", "WINDOWS" -> StatsBlock(vm, key)
            }
        }
        // В режиме правки перетаскиваются сами блоки страницы, а не заглушки.
        if (editing) EditBlocks(vm, settings, block)
        else settings.visibleHomeBlocks().forEach { block(it) }
        Gap(8.dp)
    }
}

@Composable
private fun NewYearBlock(settings: AppSettings) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(1000L - System.currentTimeMillis() % 1000L + 5L) } }
    if (settings.newYearOn && isNewYearSeason(now.toLocalDate())) NewYearCard(now)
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
    Column(Modifier.fillMaxWidth().popOnTap().padding(top = 4.dp)) {
        // Название дня «печатается» по буквам с пиксельным курсором.
        val day = weekdayName(today).replaceFirstChar { it.uppercase() }
        var typed by remember(day) { mutableIntStateOf(0) }
        var cursor by remember { mutableStateOf(true) }
        LaunchedEffect(day) { while (typed < day.length) { delay(70); typed++ } }
        LaunchedEffect(Unit) { while (true) { delay(500); cursor = !cursor } }
        Text(
            day.take(typed) + if (cursor) "_" else " ", color = ScgoColors.TextPrimary,
            fontSize = 34.sp, fontFamily = ScgoFonts.pixel,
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
    val joined = isNewYearSeason(LocalDate.now())
    val low = if (joined) 8.dp else 32.dp
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp), shapeOverride = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = low, bottomEnd = low)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(status, color = ScgoColors.TextPrimary, fontSize = 14.sp)
            Box(Modifier.weight(1f))
            Text(range, color = ScgoColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium, style = Tnum)
        }
        Gap(18.dp)
        FitText(title, modifier = Modifier.popOnTap(), color = ScgoColors.TextPrimary, fontSize = 28.sp, minSize = 18.sp, fontFamily = ScgoFonts.pixel, wrap = true, maxLines = 3)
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
                    RollingText(fmtSec(secLeft), ScgoColors.TextPrimary, 40.sp)
                }
            }
        }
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
                    Text(fmtSec(secTo), color = ScgoColors.TextPrimary, fontSize = 18.sp, fontFamily = ScgoFonts.pixel)
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp) {
        FitText(title, color = ScgoColors.TextPrimary, fontSize = 20.sp, minSize = 14.sp, fontFamily = ScgoFonts.pixel, wrap = true, maxLines = 3)
        Gap(4.dp)
        Text(text, color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun FinishedCard(snap: DaySnapshot) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
        Pill("День завершён", ScgoColors.TextPrimary)
        Gap(16.dp)
        FitText("Уроки закончились", color = ScgoColors.TextPrimary, fontSize = 28.sp, minSize = 18.sp, fontFamily = ScgoFonts.pixel, wrap = true, maxLines = 2)
        Gap(6.dp)
        Text("Уроков сегодня: ${snap.total}. Хорошего отдыха.", color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun DayCard(snap: DaySnapshot) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Text("${snap.done} из ${snap.total}", Modifier.weight(1f), color = ScgoColors.TextPrimary, fontFamily = ScgoFonts.pixel, fontSize = 16.sp)
            Text(fmtSec(snap.secToDayEnd), color = ScgoColors.TextSecondary, fontFamily = ScgoFonts.text, fontSize = 16.sp)
        }
        Gap(12.dp)
        ProgressBar(snap.dayProgress)
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp)) {
        Text(value, color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium, style = Tnum)
        Text(label, color = ScgoColors.TextDim, fontSize = 12.sp)
    }
}
