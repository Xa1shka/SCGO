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
fun SnowOverlay(modifier: Modifier = Modifier, count: Int = 35) {
    val flakes = remember {
        List(count) {
            val r = 1.2f + Random.nextFloat() * 2.6f
            Flake(
                x = Random.nextFloat(), y = Random.nextFloat(), r = r,
                speed = 0.025f + r * 0.012f + Random.nextFloat() * 0.02f,
                amp = 0.01f + Random.nextFloat() * 0.03f,
                freq = 0.4f + Random.nextFloat() * 0.8f,
                phase = Random.nextFloat() * 6.28f,
                alpha = 0.10f + Random.nextFloat() * 0.25f,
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

private fun daysWord(n: Long): String {
    val m100 = n % 100
    val m10 = n % 10
    return if (m100 in 11..14) "дней" else when (m10) { 1L -> "день"; 2L, 3L, 4L -> "дня"; else -> "дней" }
}

/** Карточка на главной: отсчёт до Нового года, а в январе — поздравление. */
@Composable
fun NewYearCard(now: LocalDateTime, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth(), shapeOverride = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 32.dp, bottomEnd = 32.dp)) {
        if (now.month == Month.JANUARY) {
            Text("С Новым ${now.year} годом!", color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Normal, fontFamily = ScgoFonts.text)
            Gap(4.dp)
            Text("Лёгкой учёбы и долгих каникул.", color = ScgoColors.TextDim, fontSize = 14.sp)
        } else {
            val target = LocalDateTime.of(now.year + 1, 1, 1, 0, 0)
            val total = Duration.between(now, target).seconds.coerceAtLeast(0)
            val days = total / 86400
            Text("До Нового ${now.year + 1} года", color = ScgoColors.TextDim, fontSize = 13.sp)
            Gap(4.dp)
            Text(
                "$days ${daysWord(days)}  ${fmtSec((total % 86400).toInt())}",
                color = ScgoColors.TextPrimary, fontFamily = ScgoFonts.pixel,
                style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Normal),
            )
        }
    }
}
