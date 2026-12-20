package com.scgo.app.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.scgo.app.MainActivity
import com.scgo.app.ScgoApp
import com.scgo.app.domain.DayEngine
import com.scgo.app.domain.DayPhase
import com.scgo.app.domain.DaySnapshot
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.fmtHm
import com.scgo.app.ui.theme.subjectColor
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime

private val Ink = Color(0xFFF2F0FF)
private val Dim = Color(0xFFB5B0D9)
private val Violet = Color(0xFF8B5CFF)
private val Panel = Color(0xB30B0826) // полупрозрачная тёмная «стеклянная» панель

/** Данные для виджета на момент обновления. Виджеты не тикают каждую секунду — это экономит батарею. */
class WidgetData(
    val lessons: List<Lesson>,
    val snap: DaySnapshot,
    val accent: Color,
    val colors: Map<String, Int>,
)

private suspend fun load(ctx: Context): WidgetData {
    val c = (ctx.applicationContext as ScgoApp).container
    val s = c.settings.flow.first()
    val now = LocalDateTime.now()
    val lessons = c.repo.observeLessons(now.toLocalDate()).first().sortedBy { it.startMin }
    return WidgetData(lessons, DayEngine.snapshot(lessons, now.toLocalTime().toSecondOfDay()), Color(s.accent), s.subjectColors)
}

private fun mins(sec: Int) = ((sec + 59) / 60).coerceAtLeast(0)
private fun room(l: Lesson) = if (l.room.isBlank()) "" else "каб. ${l.room}"
private fun txt(c: Color, size: Int, bold: Boolean = false) =
    TextStyle(color = ColorProvider(c), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

private val sizes = setOf(DpSize(110.dp, 110.dp), DpSize(180.dp, 110.dp), DpSize(250.dp, 160.dp), DpSize(250.dp, 250.dp))

@Composable
private fun Frame(content: @Composable () -> Unit) {
    Box(
        GlanceModifier.fillMaxSize().background(ColorProvider(Panel)).cornerRadius(22.dp)
            .padding(12.dp).clickable(actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))),
        contentAlignment = Alignment.CenterStart,
    ) { Column(GlanceModifier.fillMaxWidth()) { content() } }
}

@Composable
private fun Label(t: String, c: Color) = Text(t, style = txt(c, 11, true), maxLines = 1)

/** Название, которое мы пишем в «Нет данных»: просим открыть приложение. */
@Composable
private fun Empty(text: String, sub: String? = null) {
    Text(text, style = txt(Ink, 16, true), maxLines = 2)
    if (sub != null) Text(sub, style = txt(Dim, 12), maxLines = 2)
}

// ------------------------------------------------------------ 1. SCGO Live
class LiveWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(sizes)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = load(context)
        provideContent { Frame { LiveContent(d) } }
    }
}

@Composable
private fun LiveContent(d: WidgetData) {
    val tall = LocalSize.current.height >= 150.dp
    when (val p = d.snap.phase) {
        is DayPhase.InLesson -> {
            Label("УРОК ${p.current.number} · SCGO", d.accent)
            Text(p.current.subject, style = txt(Ink, 20, true), maxLines = 2)
            Text(
                listOf(room(p.current), "до ${fmtHm(p.current.endMin)} · ≈${mins(p.secLeft)} мин").filter { it.isNotEmpty() }.joinToString(" · "),
                style = txt(Dim, 13), maxLines = 1,
            )
            if (tall) {
                Spacer(GlanceModifier.height(8.dp))
                LinearProgressIndicator(p.progress, GlanceModifier.fillMaxWidth(), ColorProvider(d.accent), ColorProvider(Color(0x33FFFFFF)))
                Spacer(GlanceModifier.height(8.dp))
                Text(p.next?.let { "Далее: ${it.subject} · ${fmtHm(it.startMin)}" } ?: "Это последний урок", style = txt(Dim, 13), maxLines = 1)
            }
        }
        is DayPhase.Break -> {
            Label("ПЕРЕМЕНА", d.accent)
            Text("≈${mins(p.secLeft)} мин до звонка", style = txt(Ink, 20, true), maxLines = 1)
            Text("Далее: ${p.next.subject} · ${fmtHm(p.next.startMin)}", style = txt(Dim, 13), maxLines = 2)
            if (tall && p.next.room.isNotBlank()) Text(room(p.next), style = txt(Dim, 13))
        }
        is DayPhase.BeforeSchool -> {
            Label("СКОРО УРОКИ", d.accent)
            Text(p.first.subject, style = txt(Ink, 20, true), maxLines = 2)
            Text("в ${fmtHm(p.first.startMin)} · ${room(p.first)}".trimEnd(' ', '·'), style = txt(Dim, 13), maxLines = 1)
        }
        DayPhase.Finished -> Empty("Уроки закончились 🌙", "Хорошего вечера!")
        DayPhase.NoLessons -> Empty("Сегодня уроков нет", "Откройте SCGO, чтобы настроить расписание")
    }
}

// ------------------------------------------------------------ 2. Next Lesson
class NextLessonWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(sizes)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = load(context)
        provideContent { Frame { NextContent(d) } }
    }
}

@Composable
private fun NextContent(d: WidgetData) {
    val (next, secTo) = when (val p = d.snap.phase) {
        is DayPhase.InLesson -> p.next to p.secToNext
        is DayPhase.Break -> p.next to p.secLeft
        is DayPhase.BeforeSchool -> p.first to p.secLeft
        else -> null to 0
    }
    if (next == null) { Empty("Больше уроков нет", "На сегодня всё"); return }
    Label("СЛЕДУЮЩИЙ УРОК", d.accent)
    Text(next.subject, style = txt(Ink, 20, true), maxLines = 2)
    Text("${fmtHm(next.startMin)} · ${room(next)}".trimEnd(' ', '·'), style = txt(Ink, 15), maxLines = 1)
    Text("через ≈${mins(secTo)} мин", style = txt(Dim, 13), maxLines = 1)
}

// ------------------------------------------------------------ 3. Schedule
class ScheduleWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(sizes)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = load(context)
        provideContent { Frame { ScheduleContent(d) } }
    }
}

@Composable
private fun ScheduleContent(d: WidgetData) {
    if (d.lessons.isEmpty()) { Empty("Сегодня уроков нет"); return }
    val h = LocalSize.current.height
    val maxRows = when { h >= 250.dp -> 8; h >= 160.dp -> 5; else -> 3 }
    val curId = (d.snap.phase as? DayPhase.InLesson)?.current?.id
    // Показываем окно вокруг текущего урока, если список не помещается.
    val idx = d.lessons.indexOfFirst { it.id == curId }.coerceAtLeast(0)
    val from = (idx - 1).coerceAtLeast(0).coerceAtMost((d.lessons.size - maxRows).coerceAtLeast(0))
    Label("СЕГОДНЯ", d.accent)
    d.lessons.drop(from).take(maxRows).forEach { l ->
        val cur = l.id == curId
        val past = l.endMin <= (LocalDateTime.now().let { it.hour * 60 + it.minute })
        Row(
            GlanceModifier.fillMaxWidth().padding(vertical = 2.dp, horizontal = 6.dp)
                .then(if (cur) GlanceModifier.background(ColorProvider(Violet.copy(alpha = 0.55f))).cornerRadius(10.dp) else GlanceModifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${l.number}", style = txt(subjectColor(l.subject, d.colors), 13, true), modifier = GlanceModifier.padding(end = 6.dp))
            Text(l.subject, style = txt(if (past) Dim else Ink, 13, cur), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            Text(fmtHm(l.startMin), style = txt(Dim, 12), maxLines = 1)
        }
    }
}

// ------------------------------------------------------------ 4. Countdown
class CountdownWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(sizes)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = load(context)
        provideContent { Frame { CountdownContent(d) } }
    }
}

@Composable
private fun CountdownContent(d: WidgetData) {
    val (label, sec, progress) = when (val p = d.snap.phase) {
        is DayPhase.InLesson -> Triple("до звонка", p.secLeft, p.progress)
        is DayPhase.Break -> Triple("до конца перемены", p.secLeft, p.progress)
        is DayPhase.BeforeSchool -> Triple("до начала уроков", p.secLeft, 0f)
        else -> { Empty(if (d.snap.phase == DayPhase.Finished) "Уроки закончились" else "Сегодня уроков нет"); return }
    }
    val m = mins(sec)
    val big = if (m >= 60) "${m / 60} ч ${m % 60}" else "$m"
    Text(big, style = txt(Ink, 44, true), maxLines = 1)
    Text(if (m >= 60) "мин $label" else "мин · $label", style = txt(d.accent, 13, true), maxLines = 1)
    if (progress > 0f) {
        Spacer(GlanceModifier.height(8.dp))
        LinearProgressIndicator(progress, GlanceModifier.fillMaxWidth(), ColorProvider(d.accent), ColorProvider(Color(0x33FFFFFF)))
    }
}

// ------------------------------------------------------------ 5. Daily Progress
class ProgressWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(sizes)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = load(context)
        provideContent { Frame { ProgressContent(d) } }
    }
}

@Composable
private fun ProgressContent(d: WidgetData) {
    val s = d.snap
    if (s.total == 0) { Empty("Сегодня уроков нет"); return }
    Label("ПРОГРЕСС ДНЯ", d.accent)
    Text("${(s.dayProgress * 100).toInt()}%", style = txt(Ink, 34, true), maxLines = 1)
    LinearProgressIndicator(s.dayProgress, GlanceModifier.fillMaxWidth(), ColorProvider(d.accent), ColorProvider(Color(0x33FFFFFF)))
    Spacer(GlanceModifier.height(6.dp))
    Text("Прошло: ${s.done} · Осталось: ${s.remaining}", style = txt(Dim, 13), maxLines = 1)
}

// ------------------------------------------------------------ приёмники
class LiveWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = LiveWidget() }
class NextLessonWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NextLessonWidget() }
class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ScheduleWidget() }
class CountdownWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CountdownWidget() }
class ProgressWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ProgressWidget() }

val AllWidgets: List<GlanceAppWidget> get() =
    listOf(LiveWidget(), NextLessonWidget(), ScheduleWidget(), CountdownWidget(), ProgressWidget())

object WidgetReceivers {
    val all: List<Class<*>> = listOf(
        LiveWidgetReceiver::class.java, NextLessonWidgetReceiver::class.java, ScheduleWidgetReceiver::class.java,
        CountdownWidgetReceiver::class.java, ProgressWidgetReceiver::class.java,
    )
}
