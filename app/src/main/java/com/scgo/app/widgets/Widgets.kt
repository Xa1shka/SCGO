package com.scgo.app.widgets

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.ContentScale
import androidx.glance.appwidget.AndroidRemoteViews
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
import androidx.glance.layout.width
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.scgo.app.MainActivity
import com.scgo.app.R
import com.scgo.app.ScgoApp
import com.scgo.app.domain.DayEngine
import com.scgo.app.domain.DayPhase
import com.scgo.app.domain.DaySnapshot
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.fmtHm
import com.scgo.app.domain.lessonNo
import com.scgo.app.ui.theme.subjectColor
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime

private val Ink = Color(0xFFFFFFFF)
private val Dim = Color(0xFFC9C9CE)
private val Violet = Color(0xFF8E8E96)
private val Panel = Color(0xF2131315) // плоская тёмная панель
private val Mark = Color(0xFF2E2E33)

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
    return WidgetData(lessons, DayEngine.snapshot(lessons, now.toLocalTime().toSecondOfDay()), Color.White, s.subjectColors)
}

private fun room(l: Lesson) = if (l.room.isBlank()) "" else "каб. ${l.room}"
private fun txt(c: Color, size: Int, bold: Boolean = false) =
    TextStyle(color = ColorProvider(c), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

private val sizes = setOf(DpSize(110.dp, 110.dp), DpSize(180.dp, 110.dp), DpSize(250.dp, 160.dp), DpSize(250.dp, 250.dp))

@Composable
private fun Frame(content: @Composable () -> Unit) {
    Box(
        GlanceModifier.fillMaxSize().background(ColorProvider(Panel)).cornerRadius(24.dp)
            .padding(14.dp).clickable(actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))),
        contentAlignment = Alignment.CenterStart,
    ) { Column(GlanceModifier.fillMaxWidth()) { content() } }
}

@Composable
private fun FrameFull(content: @Composable () -> Unit) {
    Box(
        GlanceModifier.fillMaxSize().background(ColorProvider(Panel)).cornerRadius(24.dp)
            .padding(14.dp).clickable(actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))),
    ) { Column(GlanceModifier.fillMaxSize()) { content() } }
}

/**
 * Живой отсчёт в часах, минутах и секундах. Это системный Chronometer внутри RemoteViews:
 * лаунчер сам обновляет его каждую секунду, приложение и батарея не нагружаются.
 * Если осталось меньше часа, показывается 00:ММ:СС, иначе Ч:ММ:СС.
 */
@Composable
private fun LiveTimer(secLeft: Int, sizeSp: Int, color: Color = Ink) {
    val ctx = LocalContext.current
    val sec = secLeft.coerceAtLeast(0)
    // подгоняем кегль под ширину виджета, чтобы цифры никогда не обрезались до «8:04:…»
    val digits = if (sec < 3600) 6 else 5
    val em = digits * 0.64f + 2 * 0.34f
    val fitSp = ((LocalSize.current.width.value - 30f) / em).toInt().coerceAtLeast(12)
    val size = minOf(sizeSp, fitSp)
    val rv = RemoteViews(ctx.packageName, R.layout.widget_timer).apply {
        setChronometerCountDown(R.id.timer, true)
        setChronometer(R.id.timer, SystemClock.elapsedRealtime() + sec * 1000L, if (sec < 3600) "00:%s" else null, true)
        setTextColor(R.id.timer, color.toArgb())
        setTextViewTextSize(R.id.timer, TypedValue.COMPLEX_UNIT_SP, size.toFloat())
    }
    AndroidRemoteViews(rv)
}

private fun span(l: Lesson) = "${fmtHm(l.startMin)} – ${fmtHm(l.endMin)}"

/** Пиксельная строка текста (рисуется в картинку шрифтом приложения). */
@Composable
private fun Pixel(t: String, sizeSp: Int, c: Color, maxLines: Int = 2) {
    val ctx = LocalContext.current
    val maxW = LocalSize.current.width.value - 30f
    Image(ImageProvider(WidgetArt.line(ctx, t, sizeSp.toFloat(), c, maxW, maxLines)), null)
}

@Composable
private fun Label(t: String, c: Color) = Pixel(t.uppercase(), 11, c, 2)

/** Название, которое мы пишем в «Нет данных»: просим открыть приложение. */
@Composable
private fun Empty(text: String, sub: String? = null) {
    Pixel(text, 16, Ink)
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
            Label("Урок ${lessonNo(p.current, d.lessons)} · до звонка", Dim)
            LiveTimer(p.secLeft, if (tall) 34 else 28)
            Pixel(p.current.subject, 17, Ink)
            Text(
                listOf(span(p.current), room(p.current)).filter { it.isNotEmpty() }.joinToString(" · "),
                style = txt(Dim, 13), maxLines = 3,
            )
            if (tall) {
                Spacer(GlanceModifier.height(8.dp))
                LinearProgressIndicator(p.progress, GlanceModifier.fillMaxWidth(), ColorProvider(d.accent), ColorProvider(Mark))
                Spacer(GlanceModifier.height(8.dp))
                Text(
                    p.next?.let { "Далее: урок ${lessonNo(it, d.lessons)} · ${it.subject} · начало в ${fmtHm(it.startMin)}" } ?: "Это последний урок",
                    style = txt(Dim, 13), maxLines = 3,
                )
            }
        }
        is DayPhase.Break -> {
            Label("Перемена · до начала урока ${lessonNo(p.next, d.lessons)}", Dim)
            LiveTimer(p.secLeft, if (tall) 34 else 28)
            Pixel(p.next.subject, 17, Ink)
            Text(
                listOf("начало в ${fmtHm(p.next.startMin)}", room(p.next)).filter { it.isNotEmpty() }.joinToString(" · "),
                style = txt(Dim, 13), maxLines = 3,
            )
        }
        is DayPhase.BeforeSchool -> {
            Label("До начала уроков · урок ${lessonNo(p.first, d.lessons)}", Dim)
            LiveTimer(p.secLeft, if (tall) 34 else 28)
            Pixel(p.first.subject, 17, Ink)
            Text(
                listOf("начало в ${fmtHm(p.first.startMin)}", room(p.first)).filter { it.isNotEmpty() }.joinToString(" · "),
                style = txt(Dim, 13), maxLines = 3,
            )
        }
        DayPhase.Finished -> Empty("Уроки закончились", "Хорошего вечера!")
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
    Label("Следующий урок ${lessonNo(next, d.lessons)} · начнётся через", Dim)
    LiveTimer(secTo, 30)
    Pixel(next.subject, 17, Ink)
    Text(
        listOf("начало в ${fmtHm(next.startMin)}", "конец в ${fmtHm(next.endMin)}", room(next)).filter { it.isNotEmpty() }.joinToString(" · "),
        style = txt(Dim, 13), maxLines = 3,
    )
}

// ------------------------------------------------------------ 3. Schedule
class ScheduleWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(sizes)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = load(context)
        provideContent { FrameFull { ScheduleContent(d) } }
    }
}

@Composable
private fun ScheduleContent(d: WidgetData) {
    val ctx = LocalContext.current
    val size = LocalSize.current
    val bmp = WidgetArt.schedule(ctx, size.width.value - 28f, size.height.value - 28f, d, d.colors)
    Image(ImageProvider(bmp), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Fit)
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
        is DayPhase.Break -> Triple("до начала урока", p.secLeft, p.progress)
        is DayPhase.BeforeSchool -> Triple("до начала уроков", p.secLeft, 0f)
        else -> { Empty(if (d.snap.phase == DayPhase.Finished) "Уроки закончились" else "Сегодня уроков нет"); return }
    }
    Label(label, Dim)
    LiveTimer(sec, 40)
    if (progress > 0f) {
        Spacer(GlanceModifier.height(8.dp))
        LinearProgressIndicator(progress, GlanceModifier.fillMaxWidth(), ColorProvider(d.accent), ColorProvider(Mark))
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
    Label("Прогресс дня · до конца уроков", Dim)
    if (s.secToDayEnd > 0) LiveTimer(s.secToDayEnd, 30) else Text("Готово", style = txt(Ink, 28, true), maxLines = 1)
    Spacer(GlanceModifier.height(6.dp))
    LinearProgressIndicator(s.dayProgress, GlanceModifier.fillMaxWidth(), ColorProvider(d.accent), ColorProvider(Mark))
    Spacer(GlanceModifier.height(6.dp))
    Text("${(s.dayProgress * 100).toInt()}% · прошло ${s.done} · осталось ${s.remaining}", style = txt(Dim, 13), maxLines = 2)
}

// ------------------------------------------------------------ 6. AI
class AiWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(sizes)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = (context.applicationContext as ScgoApp).container
        val q = c.ai.lastQuestion
        val a = c.ai.lastAnswer
        val ready = c.ai.hasReadyModel()
        provideContent { FrameFull { AiContent(q, a, ready) } }
    }
}

private fun aiIntent(ctx: Context, action: String) =
    Intent(ctx, MainActivity::class.java).setAction("com.scgo.app.AI_$action")
        .putExtra("tab", "ai").putExtra("ai_action", action)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

@Composable
private fun AiChip(label: String, action: String, modifier: GlanceModifier) {
    val ctx = LocalContext.current
    Box(
        modifier.background(ColorProvider(Mark)).cornerRadius(16.dp).padding(horizontal = 8.dp, vertical = 9.dp)
            .clickable(actionStartActivity(aiIntent(ctx, action))),
        contentAlignment = Alignment.Center,
    ) { Pixel(label, 11, Ink, 1) }
}

@Composable
private fun AiContent(question: String, answer: String, ready: Boolean) {
    val ctx = LocalContext.current
    val size = LocalSize.current
    val tall = size.height >= 150.dp
    val wide = size.width >= 240.dp
    Pixel("AI", 24, Ink, 1)
    Spacer(GlanceModifier.height(2.dp))
    Text(if (ready) "Работает без интернета" else "Откройте, чтобы скачать модель", style = txt(Dim, 12), maxLines = 1)
    Spacer(GlanceModifier.height(8.dp))
    // «строка ввода»: нажатие открывает чат с клавиатурой
    Box(
        GlanceModifier.fillMaxWidth().background(ColorProvider(Mark)).cornerRadius(18.dp).padding(horizontal = 12.dp, vertical = 11.dp)
            .clickable(actionStartActivity(aiIntent(ctx, "ask"))),
    ) { Text("Спросите что угодно…", style = txt(Dim, 13), maxLines = 1) }
    if (answer.isNotBlank() && tall) {
        Spacer(GlanceModifier.height(8.dp))
        Text(question.ifBlank { "Последний ответ" }, style = txt(Ink, 12, true), maxLines = 1)
        Text(answer.replace("**", "").replace("#", ""), style = txt(Dim, 12), maxLines = if (size.height >= 230.dp) 6 else 3)
    }
    Spacer(GlanceModifier.height(10.dp))
    Row(GlanceModifier.fillMaxWidth()) {
        AiChip("ФОТО", "camera", GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(6.dp))
        AiChip("ОБЪЯСНИ", "explain", GlanceModifier.defaultWeight())
        if (wide) {
            Spacer(GlanceModifier.width(6.dp))
            AiChip("ПРОВЕРЬ", "check", GlanceModifier.defaultWeight())
        }
    }
}

// ------------------------------------------------------------ приёмники
class LiveWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = LiveWidget() }
class NextLessonWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NextLessonWidget() }
class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ScheduleWidget() }
class CountdownWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CountdownWidget() }
class ProgressWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ProgressWidget() }
class AiWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = AiWidget() }

val AllWidgets: List<GlanceAppWidget> get() =
    listOf(LiveWidget(), NextLessonWidget(), ScheduleWidget(), CountdownWidget(), ProgressWidget(), AiWidget())

object WidgetReceivers {
    val all: List<Class<*>> = listOf(
        LiveWidgetReceiver::class.java, NextLessonWidgetReceiver::class.java, ScheduleWidgetReceiver::class.java,
        CountdownWidgetReceiver::class.java, ProgressWidgetReceiver::class.java, AiWidgetReceiver::class.java,
    )
}
