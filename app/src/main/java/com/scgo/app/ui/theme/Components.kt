package com.scgo.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private class Star(val x: Float, val y: Float, val r: Float, val speed: Int, val phase: Float, val base: Float, val layer: Int)

/**
 * Чёрная галактика: мерцающие звёзды в трёх слоях с параллаксом, белые туманности, редкие падающие звёзды.
 * variant: 0 Галактика, 1 Туманность, 2 Звёздная пыль, 3 Пустота.
 */
@Composable
fun GalaxyBackground(modifier: Modifier = Modifier, variant: Int = 0) {
    val starCount = when (variant) { 2 -> 170; 3 -> 40; else -> 110 }
    val nebula = when (variant) { 1 -> 0.20f; 3 -> 0f; 2 -> 0.07f; else -> 0.11f }
    val stars = remember {
        val rnd = java.util.Random(7)
        List(170) {
            Star(
                x = rnd.nextFloat(), y = rnd.nextFloat(), r = 0.5f + rnd.nextFloat() * 1.3f,
                speed = 1 + rnd.nextInt(4), phase = rnd.nextFloat(), base = 0.3f + rnd.nextFloat() * 0.7f,
                layer = rnd.nextInt(3),
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "galaxy")
    val t = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart), label = "twinkle",
    )
    val drift = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(240000, easing = LinearEasing), RepeatMode.Restart), label = "drift",
    )
    val shoot = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart), label = "shoot",
    )
    Canvas(modifier.fillMaxSize().background(Color.Black)) {
        if (nebula > 0f) {
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = nebula), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.08f), radius = size.width * 1.0f,
                )
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = nebula * 0.7f), Color.Transparent),
                    center = Offset(size.width * 0.05f, size.height * 0.92f), radius = size.width * 0.95f,
                )
            )
        }
        val tv = t.value
        val dv = drift.value
        for (i in 0 until starCount) {
            val s = stars[i]
            val tw = 0.5f + 0.5f * sin(2f * PI.toFloat() * (tv * s.speed + s.phase))
            val y = ((s.y + dv * (s.layer + 1)) % 1f) * size.height
            drawCircle(
                Color.White.copy(alpha = (s.base * (0.25f + 0.75f * tw)).coerceIn(0f, 1f)),
                radius = (s.r * (1f + s.layer * 0.3f)).dp.toPx(),
                center = Offset(s.x * size.width, y),
            )
        }
        val sv = shoot.value
        if (sv < 0.12f) {
            val k = sv / 0.12f
            val head = Offset(size.width * (0.95f - 0.55f * k), size.height * (0.06f + 0.28f * k))
            val tail = Offset(head.x + 90.dp.toPx(), head.y - 56.dp.toPx())
            val a = sin(PI.toFloat() * k)
            drawLine(
                brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f * a), Color.Transparent), start = head, end = tail),
                start = head, end = tail, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round,
            )
        }
    }
}

/** Нажатие с пружинным «проседанием» без стандартной волны. */
@Composable
fun Modifier.springClickable(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 420f), label = "press",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/**
 * «Жидкое стекло»: полупрозрачная заливка, верхний блик, светящаяся обводка
 * и медленный диагональный отблеск, который плывёт по поверхности.
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(26.dp), strength: Float = 1f, bright: Boolean = false, sheen: Boolean = true): Modifier {
    val a = (LocalGlassAlpha.current * strength).coerceIn(0f, 2f)
    val phase = if (sheen) {
        rememberInfiniteTransition(label = "sheen").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "sheen",
        )
    } else null
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = (if (bright) 0.95f else 0.6f).coerceAtMost(0.4f + 0.3f * a)),
            Color.White.copy(alpha = 0.05f),
            Color.White.copy(alpha = 0.28f),
        )
    )
    return this
        .clip(shape)
        .background(Color.Black.copy(alpha = (0.34f * a).coerceIn(0f, 0.9f)))
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.13f * a), Color.White.copy(alpha = 0.035f * a))))
        .drawBehind {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f * a), Color.Transparent)),
                size = Size(size.width, size.height * 0.45f),
            )
            val p = phase?.value
            if (p != null) {
                val x0 = (p * 2.2f - 0.9f) * size.width
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.09f * a), Color.Transparent),
                        start = Offset(x0, 0f), end = Offset(x0 + size.width * 0.5f, size.height),
                    )
                )
            }
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent)),
                topLeft = Offset(size.width * 0.12f, 0f),
                size = Size(size.width * 0.76f, 1.dp.toPx()),
            )
        }
        .border(1.dp, rim, shape)
}

/** Карточка «жидкое стекло» с каскадным появлением (сверху вниз) и пружинным нажатием. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    highlight: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    val progress = remember { Animatable(0f) }
    var delayMs by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(delayMs) {
        val d = delayMs
        if (d != null) {
            delay(d)
            progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 140f))
        }
    }
    var m = modifier
        .onGloballyPositioned { if (delayMs == null) delayMs = (it.positionInRoot().y / 7f).toLong().coerceIn(0L, 380L) }
        .graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 60f
            val sc = 0.94f + 0.06f * p
            scaleX = sc
            scaleY = sc
        }
    if (onClick != null) m = m.springClickable(onClick)
    Column(m.glass(shape, bright = highlight != null).padding(contentPadding), content = content)
}

/** Главная кнопка: белая «таблетка» с чёрным текстом. */
@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .then(if (enabled) Modifier.springClickable(onClick) else Modifier)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFD6D6DB))))
            .border(1.dp, Color.White.copy(alpha = 0.8f), shape)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

/** Вторичная кнопка: прозрачное стекло с тонкой рамкой. */
@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = ScgoColors.Cyan, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.springClickable(onClick)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, color.copy(alpha = 0.5f), shape)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, fontWeight = FontWeight.Medium, fontSize = 14.sp, textAlign = TextAlign.Center) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier = modifier.padding(start = 4.dp, top = 6.dp),
        color = ScgoColors.TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp,
    )
}

@Composable
fun ScgoLogo(modifier: Modifier = Modifier, size: Int = 26) {
    Text(
        "SCGO", modifier = modifier,
        style = androidx.compose.ui.text.TextStyle(
            brush = Brush.horizontalGradient(listOf(Color.White, Color(0xFF9A9AA2))),
            fontSize = size.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp,
        ),
    )
}

/** Кольцо обратного отсчёта: белая дуга со свечением, метки по кругу и светящаяся точка на конце. */
@Composable
fun CountdownRing(progress: Float, modifier: Modifier = Modifier, diameter: Dp = 250.dp, content: @Composable BoxScope.() -> Unit) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1000, easing = LinearEasing), label = "ring")
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2 + 10.dp.toPx()
            val topLeft = Offset(inset, inset)
            val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outer = size.width / 2f - 2.dp.toPx()
            for (i in 0 until 60) {
                val ang = (i * 6f - 90f) * PI.toFloat() / 180f
                val len = if (i % 5 == 0) 7.dp.toPx() else 3.dp.toPx()
                drawLine(
                    Color.White.copy(alpha = if (i % 5 == 0) 0.35f else 0.14f),
                    Offset(cx + cos(ang) * (outer - len), cy + sin(ang) * (outer - len)),
                    Offset(cx + cos(ang) * outer, cy + sin(ang) * outer),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            drawArc(
                color = Color.White.copy(alpha = 0.08f), startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(stroke),
            )
            if (p > 0.001f) {
                rotate(-90f) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.16f), startAngle = 0f, sweepAngle = 360f * p, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke * 2.2f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color(0xFF55555C), Color.White, Color(0xFF55555C)), center),
                        startAngle = 0f, sweepAngle = 360f * p, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
                val ang = (360f * p - 90f) * PI.toFloat() / 180f
                val r = arcSize.width / 2f
                val head = Offset(cx + cos(ang) * r, cy + sin(ang) * r)
                drawCircle(Color.White.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = head)
                drawCircle(Color.White, radius = 5.dp.toPx(), center = head)
            }
        }
        content()
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.85f, stiffness = 90f), label = "bar")
    Box(modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.09f))) {
        Box(
            Modifier.fillMaxWidth(p).height(10.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF7C7C82), Color.White)))
        )
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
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
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
            focusedLabelColor = Color.White, unfocusedLabelColor = ScgoColors.TextDim,
            focusedTextColor = ScgoColors.TextPrimary, unfocusedTextColor = ScgoColors.TextPrimary,
            cursorColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.05f), unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
        ),
    )
}

@Composable
fun Gap(h: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(h))

val screenArrangement = Arrangement.spacedBy(14.dp)
