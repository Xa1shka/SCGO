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
import androidx.compose.ui.graphics.Brush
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

/** Детализированный циферблат курантов: металлический обод, метки минут, римские цифры и три стрелки. */
@Composable
fun ChimesClock(now: LocalDateTime, modifier: Modifier = Modifier, diameter: Dp = 214.dp) {
    val sec = now.second
    var acc by remember { mutableFloatStateOf(sec.toFloat()) }
    var lastSec by remember { mutableIntStateOf(sec) }
    LaunchedEffect(sec) {
        acc += ((sec - lastSec + 60) % 60).toFloat()
        lastSec = sec
    }
    val secAngle by animateFloatAsState(acc * 6f, spring(dampingRatio = 0.62f, stiffness = 250f), label = "chimes-second")
    val minAngle = (now.minute + sec / 60f) * 6f
    val hourAngle = ((now.hour % 12) + now.minute / 60f) * 30f
    val paint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(236, 236, 236)
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
        }
    }

    Canvas(modifier.size(diameter)) {
        val c = center
        val r = size.minDimension / 2f
        fun pt(deg: Float, len: Float): Offset {
            val a = Math.toRadians(deg - 90.0)
            return Offset(c.x + cos(a).toFloat() * len, c.y + sin(a).toFloat() * len)
        }
        fun shifted(p: Offset, x: Float, y: Float) = Offset(p.x + x, p.y + y)

        // Внешний корпус и световой фасет обода.
        drawCircle(Color.Black.copy(alpha = 0.9f), r * 0.99f, shifted(c, 0f, 2.dp.toPx()))
        drawCircle(
            Brush.radialGradient(
                colors = listOf(Color(0xFF3A3A3A), Color(0xFF171717), Color(0xFF070707)),
                center = c,
                radius = r * 1.02f,
            ), r * 0.985f, c,
        )
        drawCircle(Color.White.copy(alpha = 0.48f), r * 0.965f, c, style = Stroke(1.35.dp.toPx()))
        drawCircle(Color.Black.copy(alpha = 0.9f), r * 0.925f, c, style = Stroke(1.1.dp.toPx()))

        // Стеклянный циферблат с внутренним ободом.
        drawCircle(
            Brush.radialGradient(
                colors = listOf(Color(0xFF242424), Color(0xFF111111), Color(0xFF0A0A0A)),
                center = Offset(c.x - r * 0.22f, c.y - r * 0.30f),
                radius = r * 1.35f,
            ), r * 0.91f, c,
        )
        drawCircle(Color.White.copy(alpha = 0.20f), r * 0.895f, c, style = Stroke(0.9.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.11f), r * 0.69f, c, style = Stroke(0.8.dp.toPx()))

        // 60 минутных делений, основные метки чуть длиннее и ярче.
        for (i in 0 until 60) {
            val major = i % 5 == 0
            val start = if (major) r * 0.855f else r * 0.865f
            val end = if (major) r * 0.765f else r * 0.825f
            drawLine(
                Color.White.copy(alpha = if (major) 0.82f else 0.30f),
                pt(i * 6f, start), pt(i * 6f, end),
                strokeWidth = (if (major) 1.8f else 0.85f).dp.toPx(), cap = StrokeCap.Round,
            )
        }

        // Четыре едва заметных крепёжных точки корпуса.
        for (a in listOf(45f, 135f, 225f, 315f)) {
            val p = pt(a, r * 0.935f)
            drawCircle(Color.Black.copy(alpha = 0.7f), r * 0.022f, shifted(p, 0f, 0.6.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.48f), r * 0.012f, p)
        }

        paint.textSize = r * 0.135f
        drawIntoCanvas { cv ->
            ROMAN.forEachIndexed { i, roman ->
                val p = pt(i * 30f, r * 0.625f)
                paint.alpha = 230
                cv.nativeCanvas.drawText(roman, p.x, p.y + paint.textSize * 0.34f, paint)
            }
        }

        // Стрелки с тонкой тенью, чтобы они ощущались металлическими, а не плоскими линиями.
        drawLine(Color.Black.copy(alpha = 0.7f), shifted(pt(hourAngle + 180f, r * 0.08f), 1.dp.toPx(), 1.dp.toPx()), shifted(pt(hourAngle, r * 0.39f), 1.dp.toPx(), 1.dp.toPx()), 6.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.96f), pt(hourAngle + 180f, r * 0.08f), pt(hourAngle, r * 0.39f), 5.dp.toPx(), StrokeCap.Round)
        drawLine(Color.Black.copy(alpha = 0.65f), shifted(pt(minAngle + 180f, r * 0.10f), 1.dp.toPx(), 1.dp.toPx()), shifted(pt(minAngle, r * 0.60f), 1.dp.toPx(), 1.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
        drawLine(Color(0xFFE7E7E7), pt(minAngle + 180f, r * 0.10f), pt(minAngle, r * 0.60f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.78f), pt(secAngle + 180f, r * 0.18f), pt(secAngle, r * 0.755f), 1.15.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.9f), r * 0.034f, pt(secAngle + 180f, r * 0.18f))

        // Центральная ось с несколькими металлическими слоями.
        drawCircle(Color.Black, r * 0.075f, shifted(c, 0f, 1.dp.toPx()))
        drawCircle(Color(0xFFBDBDBD), r * 0.061f, c)
        drawCircle(Color(0xFF242424), r * 0.028f, c)
        drawCircle(Color.White.copy(alpha = 0.8f), r * 0.012f, c)
    }
}

/** Блок «число + подпись» с прокруткой цифр при смене значения. */
@Composable
private fun TimeBlock(value: Long, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(19.dp), strength = 0.82f).padding(vertical = 10.dp),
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
    GlassCard(modifier.fillMaxWidth().animateContentSize(), corner = 32.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)) {
        Text(
            "КУРАНТЫ · ДО НОВОГО ${now.year + 1} ГОДА", color = ScgoColors.TextSecondary, fontSize = 11.sp,
            letterSpacing = 1.2.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Gap(14.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ChimesClock(now, diameter = 224.dp) }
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
