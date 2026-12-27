package com.scgo.app.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.Vacations
import java.time.Duration
import java.time.LocalDateTime
import java.time.Month
import kotlin.math.cos
import kotlin.math.sin

private val ROMAN = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")

/**
 * Куранты: циферблат с римскими цифрами, ходом реальных часов и «тикающей» секундной стрелкой
 * (с лёгкой пружиной, как у механизма), плюс мягкая пульсация.
 */
@Composable
fun ChimesClock(now: LocalDateTime, modifier: Modifier = Modifier, diameter: Dp = 190.dp) {
    val sec = now.second
    var acc by remember { mutableFloatStateOf(sec.toFloat()) }
    var lastSec by remember { mutableIntStateOf(sec) }
    LaunchedEffect(sec) {
        acc += ((sec - lastSec + 60) % 60).toFloat()
        lastSec = sec
    }
    val secAngle by animateFloatAsState(acc * 6f, spring(dampingRatio = 0.4f, stiffness = 320f), label = "sec-hand")
    val minAngle = (now.minute + sec / 60f) * 6f
    val hourAngle = ((now.hour % 12) + now.minute / 60f) * 30f

    val pulse by rememberInfiniteTransition(label = "chimes-pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "pulse",
    )
    val paint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        }
    }

    Canvas(modifier.size(diameter)) {
        val c = center
        val r = size.minDimension / 2f
        fun pt(deg: Float, len: Float) = Offset(
            c.x + cos(Math.toRadians(deg - 90.0).toFloat()) * len,
            c.y + sin(Math.toRadians(deg - 90.0).toFloat()) * len,
        )
        // расходящееся кольцо
        drawCircle(Color.White.copy(alpha = (1f - pulse) * 0.22f), r * (0.93f + 0.07f * pulse), c, style = Stroke(1.5.dp.toPx()))
        // циферблат
        drawCircle(ScgoColors.Surface2, r * 0.92f, c)
        drawCircle(Color.White.copy(alpha = 0.9f), r * 0.92f, c, style = Stroke(2.dp.toPx()))
        for (i in 0 until 60) {
            val major = i % 5 == 0
            drawLine(
                Color.White.copy(alpha = if (major) 0.9f else 0.35f),
                pt(i * 6f, r * 0.87f), pt(i * 6f, r * if (major) 0.79f else 0.83f),
                strokeWidth = (if (major) 2f else 1f).dp.toPx(), cap = StrokeCap.Round,
            )
        }
        paint.textSize = r * 0.14f
        drawIntoCanvas { cv ->
            ROMAN.forEachIndexed { i, t ->
                val p = pt(i * 30f, r * 0.64f)
                cv.nativeCanvas.drawText(t, p.x, p.y + paint.textSize * 0.35f, paint)
            }
        }
        // стрелки
        drawLine(Color.White, pt(hourAngle + 180f, r * 0.08f), pt(hourAngle, r * 0.42f), 5.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, pt(minAngle + 180f, r * 0.1f), pt(minAngle, r * 0.62f), 3.5.dp.toPx(), StrokeCap.Round)
        drawLine(ScgoColors.TextSecondary, pt(secAngle + 180f, r * 0.18f), pt(secAngle, r * 0.74f), 1.5.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White, r * 0.045f, c)
        drawCircle(ScgoColors.Surface2, r * 0.02f, c)
    }
}

/** Блок «число + подпись» с прокруткой цифр при смене значения. */
@Composable
private fun TimeBlock(value: Long, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(ScgoColors.Surface2).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically(tween(300)) { -it / 2 } + fadeIn(tween(300))) togetherWith
                    (slideOutVertically(tween(300)) { it / 2 } + fadeOut(tween(200)))
            },
            label = "digit",
        ) { v ->
            Text("%02d".format(v), color = ScgoColors.TextPrimary, fontSize = 26.sp, fontFamily = ScgoFonts.pixel)
        }
        Text(label, color = ScgoColors.TextDim, fontSize = 11.sp)
    }
}

/** Карточка отсчёта до Нового года: куранты + дни/часы/минуты/секунды. В январе — поздравление. */
@Composable
fun ChimesCard(now: LocalDateTime, modifier: Modifier = Modifier) {
    if (now.month == Month.JANUARY) { NewYearCard(now, modifier); return }
    val target = LocalDateTime.of(now.year + 1, 1, 1, 0, 0)
    val total = Duration.between(now, target).seconds.coerceAtLeast(0)
    val days = total / 86400
    GlassCard(modifier.fillMaxWidth().animateContentSize(), corner = 28.dp) {
        Text(
            "До Нового ${now.year + 1} года", color = ScgoColors.TextSecondary, fontSize = 14.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Gap(12.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ChimesClock(now) }
        Gap(14.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeBlock(days, Vacations.plural(days, "день", "дня", "дней"), Modifier.weight(1f))
            TimeBlock((total % 86400) / 3600, "часов", Modifier.weight(1f))
            TimeBlock((total % 3600) / 60, "минут", Modifier.weight(1f))
            TimeBlock(total % 60, "секунд", Modifier.weight(1f))
        }
        AnimatedVisibility(total <= 60) {
            Text(
                if (total <= 10) "$total" else "Последняя минута года!",
                color = ScgoColors.TextPrimary, fontFamily = ScgoFonts.pixel,
                fontSize = if (total <= 10) 40.sp else 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }
    }
}
