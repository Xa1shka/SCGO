package com.scgo.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.font.FontFamily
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
        .foundationClickable(interactionSource = source, indication = null, onClick = onClick)
}

/** Тонкая белая обводка «в волосок» для всех кнопок. */
val Hair = 0.5.dp

/**
 * Эффект нажатия: пружинное сжатие, размытие (блюр) и белая вспышка от точки касания,
 * которая расходится кругом и гаснет.
 */
@Composable
fun Modifier.pressFx(
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    blurRadius: Dp = 5.dp,
    pressedScale: Float = 0.95f,
    onClick: () -> Unit,
): Modifier {
    var pressed by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, spring(dampingRatio = 0.5f, stiffness = 420f), label = "fxScale")
    val blurDp by animateDpAsState(if (pressed) blurRadius else 0.dp, tween(if (pressed) 120 else 260), label = "fxBlur")
    val bloom by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 100 else 520), label = "fxBloom")
    val latest by rememberUpdatedState(onClick)
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .blur(blurDp, BlurredEdgeTreatment.Unbounded)
        .semantics { role = Role.Button; semanticsOnClick(action = { latest(); true }) }
        .pointerInput(enabled) {
            if (enabled) {
                detectTapGestures(
                    onPress = { o ->
                        origin = o
                        pressed = true
                        try { tryAwaitRelease() } finally { pressed = false }
                    },
                    onTap = { latest() },
                )
            }
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (bloom > 0.01f) {
                val r = (size.maxDimension * (0.5f + 0.8f * (1f - bloom))).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.40f * bloom), Color.Transparent),
                        center = origin, radius = r,
                    ),
                    radius = r, center = origin,
                )
            }
        }
}

/**
 * Замена foundation.clickable для всего приложения: те же параметры плюс эффект нажатия.
 * Если передана [shape], вокруг элемента рисуется тонкая белая обводка.
 */
@Composable
fun Modifier.clickable(enabled: Boolean = true, shape: Shape? = null, onClick: () -> Unit): Modifier {
    val base = pressFx(enabled = enabled, shape = shape ?: RoundedCornerShape(12.dp), blurRadius = 3.dp, pressedScale = 0.97f, onClick = onClick)
    return if (shape != null) base.border(Hair, Color.White.copy(alpha = if (enabled) 0.6f else 0.2f), shape) else base
}

/**
 * «Жидкое стекло»: полупрозрачная заливка, верхний блик, светящаяся обводка
 * и медленный диагональный отблеск, который плывёт по поверхности.
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp), strength: Float = 1f, bright: Boolean = false, sheen: Boolean = true, ticks: Boolean = false): Modifier {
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
            if (ticks) {
                val inset = 10.dp.toPx()
                val len = 8.dp.toPx()
                val w = Hair.toPx().coerceAtLeast(1f)
                val c = Color.White.copy(alpha = 0.55f)
                val x1 = inset; val x2 = size.width - inset
                val y1 = inset; val y2 = size.height - inset
                drawLine(c, Offset(x1, y1), Offset(x1 + len, y1), w); drawLine(c, Offset(x1, y1), Offset(x1, y1 + len), w)
                drawLine(c, Offset(x2, y1), Offset(x2 - len, y1), w); drawLine(c, Offset(x2, y1), Offset(x2, y1 + len), w)
                drawLine(c, Offset(x1, y2), Offset(x1 + len, y2), w); drawLine(c, Offset(x1, y2), Offset(x1, y2 - len), w)
                drawLine(c, Offset(x2, y2), Offset(x2 - len, y2), w); drawLine(c, Offset(x2, y2), Offset(x2, y2 - len), w)
            }
        }
        .border(Hair, rim, shape)
}

/** Карточка «жидкое стекло» с каскадным появлением (сверху вниз) и пружинным нажатием. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 22.dp,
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
    if (onClick != null) m = m.pressFx(shape = shape, blurRadius = 3.dp, pressedScale = 0.975f, onClick = onClick)
    Column(m.glass(shape, bright = highlight != null, ticks = true).padding(contentPadding), content = content)
}

/** Главная кнопка: белая «таблетка» с двойной тонкой обводкой, чёрный текст. */
@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .pressFx(enabled = enabled, shape = shape, onClick = onClick)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFD6D6DB))))
            .border(Hair, Color.White, shape)
            .drawBehind {
                val inset = 3.dp.toPx()
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.35f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - 2 * inset, size.height - 2 * inset),
                    cornerRadius = CornerRadius((size.height - 2 * inset) / 2f),
                    style = Stroke(Hair.toPx().coerceAtLeast(1f)),
                )
            }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

/** Вторичная кнопка: прозрачное стекло с тонкой белой обводкой. */
@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = ScgoColors.Cyan, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.pressFx(shape = shape, onClick = onClick)
            .background(Color.White.copy(alpha = 0.05f))
            .border(Hair, color.copy(alpha = 0.9f), shape)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, fontWeight = FontWeight.Medium, fontSize = 14.sp, textAlign = TextAlign.Center) }
}

/** Заголовок раздела: маркер, подпись с разрядкой и тонкая линия до края. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = 10.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(4.dp).background(Color.White))
        Box(Modifier.width(10.dp))
        Text(
            text.uppercase(), color = ScgoColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            letterSpacing = 2.6.sp, fontFamily = FontFamily.Monospace,
        )
        Box(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(Hair).background(Color.White.copy(alpha = 0.2f)))
    }
}

@Composable
fun ScgoLogo(modifier: Modifier = Modifier, size: Int = 26) {
    Text(
        "SCGO", modifier = modifier,
        style = androidx.compose.ui.text.TextStyle(
            brush = Brush.horizontalGradient(listOf(Color.White, Color(0xFF9A9AA2))),
            fontSize = size.sp, fontWeight = FontWeight.Light, letterSpacing = 8.sp,
        ),
    )
}

/** Кольцо отсчёта: тонкая орбита с метками, светящаяся дуга прогресса и внутренняя вращающаяся орбита. */
@Composable
fun CountdownRing(progress: Float, modifier: Modifier = Modifier, diameter: Dp = 260.dp, content: @Composable BoxScope.() -> Unit) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1000, easing = LinearEasing), label = "ring")
    val orbit = rememberInfiniteTransition(label = "orbit").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(70_000, easing = LinearEasing), RepeatMode.Restart), label = "orbitAngle",
    )
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val center = Offset(cx, cy)
            val outer = size.width / 2f - 2.dp.toPx()
            for (i in 0 until 120) {
                val ang = (i * 3f - 90f) * PI.toFloat() / 180f
                val major = i % 10 == 0
                val len = if (major) 9.dp.toPx() else if (i % 2 == 0) 4.dp.toPx() else 2.dp.toPx()
                drawLine(
                    Color.White.copy(alpha = if (major) 0.55f else 0.16f),
                    Offset(cx + cos(ang) * (outer - len), cy + sin(ang) * (outer - len)),
                    Offset(cx + cos(ang) * outer, cy + sin(ang) * outer),
                    strokeWidth = Hair.toPx().coerceAtLeast(1f),
                )
            }
            val r = outer - 20.dp.toPx()
            val arcTopLeft = Offset(cx - r, cy - r)
            val arcSize = Size(r * 2f, r * 2f)
            drawCircle(Color.White.copy(alpha = 0.16f), radius = r, center = center, style = Stroke(Hair.toPx().coerceAtLeast(1f)))
            if (p > 0.001f) {
                rotate(-90f) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f), startAngle = 0f, sweepAngle = 360f * p, useCenter = false,
                        topLeft = arcTopLeft, size = arcSize, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = Color.White, startAngle = 0f, sweepAngle = 360f * p, useCenter = false,
                        topLeft = arcTopLeft, size = arcSize, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                val ang = (360f * p - 90f) * PI.toFloat() / 180f
                val head = Offset(cx + cos(ang) * r, cy + sin(ang) * r)
                drawCircle(Color.White.copy(alpha = 0.30f), radius = 10.dp.toPx(), center = head)
                drawCircle(Color.White, radius = 4.dp.toPx(), center = head)
            }
            val r2 = r - 26.dp.toPx()
            rotate(orbit.value, center) {
                drawCircle(
                    Color.White.copy(alpha = 0.28f), radius = r2, center = center,
                    style = Stroke(Hair.toPx().coerceAtLeast(1f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 7.dp.toPx()))),
                )
                drawCircle(Color.White.copy(alpha = 0.9f), radius = 2.2.dp.toPx(), center = Offset(cx + r2, cy))
            }
        }
        content()
    }
}

/** Прогресс из тонких делений, как шкала прибора. */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.85f, stiffness = 90f), label = "bar")
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val n = 48
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        val filled = p * n
        for (i in 0 until n) {
            val x = i * (w + gap)
            val tall = if (i % 6 == 0) size.height else size.height * 0.6f
            val top = (size.height - tall) / 2f
            drawRect(Color.White.copy(alpha = 0.12f), Offset(x, top), Size(w, tall))
            val f = (filled - i).coerceIn(0f, 1f)
            if (f > 0f) drawRect(Color.White.copy(alpha = 0.4f + 0.6f * f), Offset(x, top), Size(w, tall))
        }
    }
}

/** Метка-тег: прямоугольник с мелкими скруглениями, тонкая обводка, моноширинный текст. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.clip(shape).background(color.copy(alpha = 0.08f))
            .border(Hair, color.copy(alpha = 0.75f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.6.sp, fontFamily = FontFamily.Monospace)
    }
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
            focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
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
