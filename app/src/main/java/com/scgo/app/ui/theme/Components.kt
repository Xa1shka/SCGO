package com.scgo.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

private class Star(val x: Float, val y: Float, val r: Float, val speed: Int, val phase: Float, val base: Float)

/** Тёмный космос: градиент, туманности и мерцающие звёзды (бесшовный цикл 24 секунды). */
@Composable
fun GalaxyBackground(modifier: Modifier = Modifier, variant: Int = 0) {
    val (c1, c2) = when (variant) {
        1 -> ScgoColors.Success to Color(0xFF1FA3C7)
        2 -> Color(0xFFFF4DB8) to ScgoColors.Violet
        3 -> Color(0xFF3A3A5C) to Color(0xFF22223A)
        else -> ScgoColors.Violet to ScgoColors.Blue
    }
    val starCount = if (variant == 3) 35 else 110
    val stars = androidx.compose.runtime.remember {
        val rnd = java.util.Random(7)
        List(110) { Star(rnd.nextFloat(), rnd.nextFloat(), 0.5f + rnd.nextFloat() * 1.4f, 1 + rnd.nextInt(4), rnd.nextFloat(), 0.3f + rnd.nextFloat() * 0.7f) }
    }
    val t by rememberInfiniteTransition(label = "stars").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    Canvas(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(ScgoColors.Bg1, ScgoColors.Bg0)))) {
        drawRect(
            Brush.radialGradient(
                listOf(c1.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.08f), radius = size.width * 0.95f,
            )
        )
        drawRect(
            Brush.radialGradient(
                listOf(c2.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(size.width * 0.95f, size.height * 0.88f), radius = size.width * 1.05f,
            )
        )
        stars.take(starCount).forEach { s ->
            val tw = 0.5f + 0.5f * sin(2f * PI.toFloat() * (t * s.speed + s.phase))
            drawCircle(
                Color.White.copy(alpha = (s.base * (0.3f + 0.7f * tw)).coerceIn(0f, 1f)),
                radius = s.r.dp.toPx(),
                center = Offset(s.x * size.width, s.y * size.height),
            )
        }
    }
}

/** Карточка «стекло»: полупрозрачная заливка, светящаяся рамка. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    highlight: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val a = LocalGlassAlpha.current
    val shape = RoundedCornerShape(corner)
    val border = Brush.linearGradient(
        listOf(
            (highlight ?: Color.White).copy(alpha = if (highlight != null) 0.9f else 0.35f),
            Color.White.copy(alpha = 0.05f),
            ScgoColors.Cyan.copy(alpha = 0.18f),
        )
    )
    var m = modifier
        .clip(shape)
        .background(Color(0xFF0E0B25).copy(alpha = 0.40f * a))
        .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f * a), Color.White.copy(alpha = 0.03f * a))))
        .border(1.dp, border, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(contentPadding), content = content)
}

@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(ScgoColors.Violet, ScgoColors.Blue)))
            .alpha(if (enabled) 1f else 0.4f)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = ScgoColors.Cyan, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.clip(shape).border(1.dp, color.copy(alpha = 0.55f), shape).clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, fontWeight = FontWeight.Medium, fontSize = 14.sp, textAlign = TextAlign.Center) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier = modifier.padding(start = 4.dp, top = 6.dp),
        color = ScgoColors.TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
    )
}

@Composable
fun ScgoLogo(modifier: Modifier = Modifier, size: Int = 26) {
    Text(
        "SCGO", modifier = modifier,
        style = androidx.compose.ui.text.TextStyle(
            brush = Brush.horizontalGradient(listOf(ScgoColors.Violet, ScgoColors.Cyan)),
            fontSize = size.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp,
        ),
    )
}

/** Кольцо обратного отсчёта с плавной анимацией прогресса. */
@Composable
fun CountdownRing(progress: Float, modifier: Modifier = Modifier, diameter: Dp = 250.dp, content: @Composable BoxScope.() -> Unit) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1000, easing = LinearEasing), label = "ring")
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2 + 4.dp.toPx()
            val topLeft = Offset(inset, inset)
            val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
            drawArc(color = Color.White.copy(alpha = 0.07f), startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(stroke))
            rotate(-90f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(ScgoColors.Violet, ScgoColors.Blue, ScgoColors.Cyan, ScgoColors.Violet), center),
                    startAngle = 0f, sweepAngle = 360f * p, useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(800), label = "bar")
    Box(modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
        Box(
            Modifier.fillMaxWidth(p).height(10.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(ScgoColors.Violet, ScgoColors.Cyan)))
        )
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) { Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun ScgoField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, password: Boolean = false, singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = singleLine,
        modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ScgoColors.Cyan, unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
            focusedLabelColor = ScgoColors.Cyan, unfocusedLabelColor = ScgoColors.TextDim,
            focusedTextColor = ScgoColors.TextPrimary, unfocusedTextColor = ScgoColors.TextPrimary,
            cursorColor = ScgoColors.Cyan,
        ),
    )
}

@Composable
fun Gap(h: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(h))

val screenArrangement = Arrangement.spacedBy(14.dp)
