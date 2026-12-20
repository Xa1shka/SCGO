package com.scgo.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.fmtSec
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import kotlin.math.sin
import kotlin.random.Random

/** Новогодний сезон: весь декабрь и первые две недели января. */
fun isNewYearSeason(d: LocalDate): Boolean =
    d.month == Month.DECEMBER || (d.month == Month.JANUARY && d.dayOfMonth <= 14)

private class Flake(
    val x: Float, val y: Float, val r: Float, val speed: Float,
    val amp: Float, val freq: Float, val phase: Float, val alpha: Float,
)

/** Падающий снег поверх интерфейса. Касания не перехватывает; кадр рисуется без перекомпозиции. */
@Composable
fun SnowOverlay(modifier: Modifier = Modifier, count: Int = 55) {
    val flakes = remember {
        List(count) {
            val r = 1.2f + Random.nextFloat() * 2.6f
            Flake(
                x = Random.nextFloat(), y = Random.nextFloat(), r = r,
                speed = 0.025f + r * 0.012f + Random.nextFloat() * 0.02f,
                amp = 0.01f + Random.nextFloat() * 0.03f,
                freq = 0.4f + Random.nextFloat() * 0.8f,
                phase = Random.nextFloat() * 6.28f,
                alpha = 0.35f + Random.nextFloat() * 0.5f,
            )
        }
    }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { n ->
                if (last != 0L) time += ((n - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = n
            }
        }
    }
    Canvas(modifier) {
        val t = time
        flakes.forEach { f ->
            val y = ((f.y + t * f.speed) % 1f) * size.height
            val x = (((f.x + sin(t * f.freq + f.phase) * f.amp) % 1f + 1f) % 1f) * size.width
            drawCircle(Color.White.copy(alpha = f.alpha), f.r.dp.toPx(), Offset(x, y))
        }
    }
}

private val bulbColors = listOf(Color(0xFFFF5A5F), Color(0xFFFFC857), Color(0xFF4ADE80), Color(0xFF60A5FA))

/** Гирлянда с мерцающими огоньками. */
@Composable
fun Garland(modifier: Modifier = Modifier) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { n -> time = n / 1_000_000_000f }
    }
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        val w = size.width
        val y0 = 2.dp.toPx()
        val yc = 28.dp.toPx()
        val wire = Path().apply {
            moveTo(0f, y0)
            quadraticBezierTo(w / 2f, yc, w, y0)
        }
        drawPath(wire, ScgoColors.Divider, style = Stroke(1.5.dp.toPx()))
        val n = 9
        for (i in 0..n) {
            val t = i / n.toFloat()
            val y = (1 - t) * (1 - t) * y0 + 2 * (1 - t) * t * yc + t * t * y0
            val glow = 0.45f + 0.55f * (0.5f + 0.5f * sin(time * 2.2f + i * 1.7f))
            val c = bulbColors[i % bulbColors.size]
            val p = Offset(t * w, y + 6.dp.toPx())
            drawCircle(c.copy(alpha = 0.22f * glow), 9.dp.toPx(), p)
            drawCircle(c.copy(alpha = glow), 4.dp.toPx(), p)
        }
    }
}

private fun daysWord(n: Long): String {
    val m100 = n % 100
    val m10 = n % 10
    return if (m100 in 11..14) "дней" else when (m10) { 1L -> "день"; 2L, 3L, 4L -> "дня"; else -> "дней" }
}

/** Карточка на главной: отсчёт до Нового года, а в январе — поздравление. */
@Composable
fun NewYearCard(now: LocalDateTime, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth(), corner = 24.dp) {
        if (now.month == Month.JANUARY) {
            Text("🎄 С Новым ${now.year} годом!", color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Gap(4.dp)
            Text("Лёгкой учёбы и долгих каникул.", color = ScgoColors.TextDim, fontSize = 14.sp)
        } else {
            val target = LocalDateTime.of(now.year + 1, 1, 1, 0, 0)
            val total = Duration.between(now, target).seconds.coerceAtLeast(0)
            val days = total / 86400
            Text("🎄 До Нового ${now.year + 1} года", color = ScgoColors.TextDim, fontSize = 13.sp)
            Gap(4.dp)
            Column {
                Text(
                    "$days ${daysWord(days)}  ${fmtSec((total % 86400).toInt())}",
                    color = ScgoColors.TextPrimary,
                    style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}
