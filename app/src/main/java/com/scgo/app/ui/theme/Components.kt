package com.scgo.app.ui.theme

import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Единая мягкая кривая: быстрый старт и очень плавная остановка. */
val ScgoEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Фон приложения: просто ровный тёмный цвет. Параметр variant оставлен для совместимости. */
@Composable
fun GalaxyBackground(modifier: Modifier = Modifier, variant: Int = 0) {
    Box(modifier.fillMaxSize().background(ScgoColors.Bg0))
}

/**
 * Смена экрана/вкладки: содержимое при появлении и исчезновении плавно размывается.
 * Используется внутри AnimatedContent. На Android до 12 блюра нет — остаётся обычное затухание.
 */
@Composable
fun AnimatedContentScope.BlurBox(
    modifier: Modifier = Modifier,
    radius: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    // Размытие только на время перехода (Android 12+): в покое картинка чёткая.
    val r by transition.animateDp(transitionSpec = { tween(300, easing = ScgoEasing) }, label = "blur") {
        if (it == EnterExitState.Visible) 0.dp else 24.dp
    }
    Box(if (r > 0.5.dp) modifier.blur(r, BlurredEdgeTreatment.Unbounded) else modifier, content = content)
}

/** Нажатие с пружинным «проседанием» без стандартной волны. */
@Composable
fun Modifier.springClickable(onClick: () -> Unit): Modifier {
    val tab = LocalUiTab.current
    val editing = tab != null && UiEdit.on
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.25f else 1f,
        animationSpec = spring(dampingRatio = 0.35f, stiffness = 500f), label = "press",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .foundationClickable(interactionSource = source, indication = null, onClick = { if (editing) UiEdit.pick = "el:$tab" to "Цвет кнопок" else onClick() })
}

/** Оставлено для совместимости: бывшая «обводка в волосок». Теперь тонкая линия-разделитель. */
val Hair = 1.dp

/**
 * Эффект нажатия: пружинное сжатие и лёгкое размытие, которое плавно уходит после отпускания.
 */
@Composable
fun Modifier.pressFx(
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    blurRadius: Dp = 0.dp,
    pressedScale: Float = 0.96f,
    editKey: String? = null,
    editTitle: String = "Цвет кнопок",
    clipContent: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val tab = LocalUiTab.current
    val editing = tab != null && UiEdit.on
    val key = editKey ?: "el:$tab"
    // свой цвет мелких кнопок вкладки; карточки и таблетки красят себя сами
    val tint = if (editKey == null && tab != null) UiEdit.color(key) else null
    var pressed by remember { mutableStateOf(false) }
    var tapId by remember { mutableStateOf(0) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    val grow = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    // Каждое касание: элемент вырастает и пружиной возвращается, даже если тап очень короткий.
    LaunchedEffect(tapId) {
        if (tapId == 0) return@LaunchedEffect
        pop.animateTo(1f, tween(110))
        pop.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 380f))
    }
    // Круглая волна расходится от места касания и тает: всегда доигрывается до конца.
    LaunchedEffect(tapId) {
        if (tapId == 0) return@LaunchedEffect
        grow.snapTo(0f); fade.snapTo(1f)
        launch { grow.animateTo(1f, tween(520, easing = ScgoEasing)) }
        delay(140)
        fade.animateTo(0f, tween(380))
    }
    val latest by rememberUpdatedState(onClick)
    return this
        .graphicsLayer {
            // Узкое растёт заметнее, широкие карточки — чуть-чуть, чтобы не вылезать за экран.
            val k = 1f + pop.value * (20.dp.toPx() / size.width.coerceAtLeast(1f)).coerceAtMost(0.18f)
            scaleX = k; scaleY = k
        }
        .semantics { role = Role.Button; semanticsOnClick(action = { latest(); true }) }
        .pointerInput(enabled, editing, key) {
            if (enabled || editing) {
                detectTapGestures(
                    onPress = { p ->
                        touch = p; tapId++; pressed = true
                        try { tryAwaitRelease() } finally { pressed = false }
                    },
                    onTap = { if (editing) UiEdit.pick = key to editTitle else latest() },
                    // в режиме правки удержание выполняет действие (например, переключает раздел)
                    onLongPress = if (editing) ({ _: Offset -> latest() }) else null,
                )
            }
        }
        .then(if (clipContent) Modifier.clip(shape) else Modifier)
        .drawWithContent {
            // подсветка и волна всегда остаются внутри формы, даже если содержимое не обрезается
            val area = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithContent)) }
            tint?.let { clipPath(area) { drawRect(it.copy(alpha = 0.4f)) } }
            drawContent()
            if (fade.value > 0.01f) {
                val maxR = kotlin.math.hypot(size.width, size.height)
                clipPath(area) { drawCircle(Color.White.copy(alpha = 0.14f * fade.value), maxR * grow.value, touch) }
            }
        }
}

/** Замена foundation.clickable для всего приложения: те же параметры плюс эффект нажатия. */
@Composable
fun Modifier.clickable(enabled: Boolean = true, shape: Shape? = null, onClick: () -> Unit): Modifier =
    pressFx(
        enabled = enabled, shape = shape ?: RoundedCornerShape(12.dp), blurRadius = 3.dp, pressedScale = 0.97f,
        clipContent = shape != null, onClick = onClick,
    )

/** Плоская поверхность: один цвет, без градиентов, бликов и обводок. Параметры оставлены для совместимости. */
@Composable
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(22.dp),
    strength: Float = 1f,
    bright: Boolean = false,
    sheen: Boolean = true,
    ticks: Boolean = false,
): Modifier = this.clip(shape)
    // Стекло на чёрном: слабая заливка и тонкий блик по верхней кромке.
    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (bright) 0.12f else 0.065f), Color.White.copy(alpha = 0.02f))))
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (bright) 0.34f else 0.20f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.09f))), shape)

/** Глобальные размеры интерфейса, которые можно менять в «своём интерфейсе». */
object ScgoLayout {
    var corner by mutableStateOf(28.dp)
}

/** Карточка: плоская поверхность, при появлении всплывает снизу из размытия, при нажатии пружинит. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = ScgoLayout.corner,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    highlight: Color? = null,
    shapeOverride: Shape? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = shapeOverride ?: RoundedCornerShape(corner)
    val progress = remember { Animatable(0f) }
    var delayMs by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(delayMs) {
        val d = delayMs
        if (d != null) {
            delay(d)
            progress.animateTo(1f, tween(340, easing = ScgoEasing))
        }
    }
    val p = progress.value
    val tab = LocalUiTab.current
    val cardKey = "card:$tab"
    val cardColor = if (tab != null) UiEdit.color(cardKey) else null
    var m = modifier
        .onGloballyPositioned { if (delayMs == null) delayMs = (it.positionInRoot().y / 14f).toLong().coerceIn(0L, 180L) }
        .graphicsLayer {
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 22f
        }
    if (onClick != null || (tab != null && UiEdit.on)) m = m.pressFx(
        shape = shape, blurRadius = 3.dp, pressedScale = 0.98f,
        editKey = cardKey, editTitle = "Цвет карточек", onClick = onClick ?: {},
    )
    var surface = m.glass(shape, bright = highlight != null)
    if (cardColor != null) surface = surface.background(cardColor.copy(alpha = 0.35f))
    Column(surface.padding(contentPadding), content = content)
}

/**
 * Текст, который сам подгоняется под ширину.
 *  - wrap = false (вкладки, узкие подписи): одна строка, кегль уменьшается до [minSize], без «…».
 *  - wrap = true (кнопки, карточки, заголовки): текст переносится на следующие строки (до [maxLines]),
 *    кегль уменьшается только если не помещается даже так.
 * Важно: пока идёт подгонка, overflow = Clip. С Ellipsis Compose сам обрезает текст и
 * didOverflowWidth всегда false, из-за чего кегль не уменьшался и появлялись «…».
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = 14.sp,
    minSize: TextUnit = 8.sp,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    wrap: Boolean = false,
    maxLines: Int = 3,
) {
    var size by remember(text, fontSize) { mutableStateOf(fontSize) }
    val atMin = size.value <= minSize.value
    // «Труд(технология)» переносится по скобке, а не посреди слова.
    val shownText = if (wrap) text.replace(Regex("(?<=\\p{L})\\("), " (") else text
    Text(
        shownText, modifier = modifier, color = color, fontSize = size, fontFamily = fontFamily, fontWeight = fontWeight,
        // Высота строки растёт вместе со шрифтом, иначе две строки наезжают друг на друга.
        lineHeight = (size.value * 1.2f).sp,
        textAlign = textAlign, maxLines = if (wrap) maxLines else 1, softWrap = wrap,
        overflow = if (wrap && atMin) TextOverflow.Ellipsis else TextOverflow.Clip,
        onTextLayout = { r ->
            val cutWord = wrap && (0 until r.lineCount - 1).any { line ->
                val end = r.getLineEnd(line)
                end in 1 until shownText.length && shownText[end - 1].isLetter() && shownText[end].isLetter()
            }
            if ((r.didOverflowWidth || r.didOverflowHeight || cutWord) && size.value > minSize.value) {
                size = (size.value - 0.5f).coerceAtLeast(minSize.value).sp
            }
        },
    )
}

/** Главная кнопка: плоская белая таблетка с чёрным текстом. */
@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    TintPill(text, modifier, true, Color.Black, enabled, onClick)

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = ScgoColors.TextPrimary, onClick: () -> Unit) =
    TintPill(text, modifier, false, color, true, onClick)

/** Кнопка-таблетка: белая или стеклянная с контуром. */
@Composable
private fun TintPill(text: String, modifier: Modifier, filled: Boolean, color: Color, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val tab = LocalUiTab.current
    val key = "btn:$tab:$text"
    val custom = if (tab != null) UiEdit.color(key) else null
    val fill = custom ?: if (filled) Color(0xFFD6D6DC) else Color.White.copy(alpha = 0.06f)
    val textColor = if (custom == null) color else if (custom.luminance() > 0.4f) Color.Black else Color.White
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .pressFx(enabled = enabled, shape = shape, editKey = key, editTitle = text, onClick = onClick)
            .background(fill, shape)
            .border(1.2.dp, Color.White.copy(alpha = if (filled) 0.5f else 0.18f), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FitText(text, color = textColor, fontSize = 14.sp, minSize = 10.sp, fontFamily = ScgoFonts.text, textAlign = TextAlign.Center, wrap = true)
    }
}

/** Заголовок раздела: обычная серая подпись. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    FitText(
        text, modifier = modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp),
        color = ScgoColors.TextPrimary, fontSize = 17.sp, minSize = 12.sp, fontFamily = ScgoFonts.pixel, wrap = true, maxLines = 2,
    )
}

@Composable
fun ScgoLogo(modifier: Modifier = Modifier, size: Int = 26) {
    Text(
        "tik", modifier = modifier, color = ScgoColors.TextPrimary,
        fontSize = size.sp, fontWeight = FontWeight.Normal, letterSpacing = (size / 8f).sp, fontFamily = ScgoFonts.pixel,
    )
}

/** Кольцо отсчёта: тонкая дорожка и белая дуга прогресса. Ничего лишнего. */
@Composable
fun CountdownRing(progress: Float, modifier: Modifier = Modifier, diameter: Dp = 240.dp, content: @Composable BoxScope.() -> Unit) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1000, easing = LinearEasing), label = "ring")
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = ScgoColors.Surface2, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (p > 0.001f) {
                drawArc(
                    color = Color.White, startAngle = -90f, sweepAngle = 360f * p, useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

/** Плоская полоса прогресса. */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.9f, stiffness = 90f), label = "bar")
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(ScgoColors.Surface2, Offset.Zero, size, r)
        if (p > 0f) drawRoundRect(Color.White, Offset.Zero, Size(size.width * p, size.height), r)
    }
}

/** Метка-статус: маленькая таблетка с лёгкой заливкой. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    FitText(
        text, color = color, fontSize = 12.sp, minSize = 9.sp, fontFamily = ScgoFonts.text, wrap = true, maxLines = 2,
        modifier = modifier.clip(RoundedCornerShape(50)).background(ScgoColors.Surface2)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
fun ScgoField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, password: Boolean = false, singleLine: Boolean = true,
    containerColor: Color = ScgoColors.Surface,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, placeholder = { Text(label, maxLines = 1) }, singleLine = singleLine,
        modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White.copy(alpha = 0.8f), unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
            focusedPlaceholderColor = ScgoColors.TextDim, unfocusedPlaceholderColor = ScgoColors.TextDim,
            focusedTextColor = ScgoColors.TextPrimary, unfocusedTextColor = ScgoColors.TextPrimary,
            cursorColor = Color.White,
            focusedContainerColor = containerColor, unfocusedContainerColor = containerColor,
        ),
    )
}

@Composable
fun Gap(h: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(h))

val screenArrangement = Arrangement.spacedBy(14.dp)

/** Фишка: по тапу текст вырастает и пружинит обратно. */
@Composable
fun Modifier.popOnTap(): Modifier = pressFx(shape = RoundedCornerShape(16.dp), clipContent = false) {}

/** Цифры таймера «перекатываются», когда меняются. */
@Composable
fun RollingText(text: String, color: Color, fontSize: TextUnit) {
    androidx.compose.foundation.layout.Row {
        text.forEach { ch ->
            androidx.compose.animation.AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    (androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn()) togetherWith
                        (androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut())
                },
                label = "digit",
            ) { c -> Text(c.toString(), color = color, fontSize = fontSize, fontFamily = ScgoFonts.pixel) }
        }
    }
}
