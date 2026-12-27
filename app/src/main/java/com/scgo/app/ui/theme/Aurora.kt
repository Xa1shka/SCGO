package com.scgo.app.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Медленно плывущее сияние под стеклом: сирень, мята и персик на чернильном фоне. */
@Composable
fun Aurora() {
    val t by rememberInfiniteTransition(label = "aurora").animateFloat(
        0f, 1f, infiniteRepeatable(tween(14000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t",
    )
    Canvas(Modifier.fillMaxSize()) {
        fun blob(color: Long, x: Float, y: Float, r: Float) {
            val center = Offset(size.width * x, size.height * y)
            val radius = size.width * r
            drawCircle(Brush.radialGradient(listOf(Color(color), Color.Transparent), center, radius), radius, center)
        }
        blob(0x558F7BFF, 0.05f + 0.5f * t, 0.12f, 0.85f)
        blob(0x335EEAD4, 1f - 0.4f * t, 0.48f + 0.1f * t, 0.75f)
        blob(0x2EFF9E7A, 0.2f + 0.3f * t, 0.95f - 0.12f * t, 0.8f)
    }
}
