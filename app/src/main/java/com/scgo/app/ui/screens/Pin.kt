package com.scgo.app.ui.screens

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.scgo.app.data.secure.BiometricGate
import com.scgo.app.ui.BiometricUi
import com.scgo.app.ui.BiometricUi.findActivity
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GradientButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.clickable
import androidx.compose.foundation.clickable as plainClickable

enum class PinMode { SET, CHANGE, OFF }

private const val PIN_LEN = 4

/** Цифровая клавиатура с точками. Когда набраны все цифры — вызывает [onComplete] и очищает ввод. */
@Composable
fun PinPad(
    title: String, hint: String, error: String?, enabled: Boolean = true,
    /** Иконка биометрии слева от нуля; null — пустая ячейка. */
    bioIcon: ImageVector? = null, onBio: () -> Unit = {},
    onComplete: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var attempts by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val shake = remember { Animatable(0f) }
    // Неверный PIN: точки трясутся.
    androidx.compose.runtime.LaunchedEffect(attempts, error) {
        if (!error.isNullOrEmpty()) {
            for (x in listOf(28f, -24f, 18f, -12f, 6f, 0f)) { shake.animateTo(x, tween(55)) }
        }
    }
    fun press(d: String) {
        if (!enabled || code.length >= PIN_LEN) return
        val n = code + d
        code = n
        // Даём последней точке доиграть анимацию и только потом проверяем.
        if (n.length == PIN_LEN) scope.launch { delay(320); code = ""; attempts++; onComplete(n) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 22.sp, fontFamily = ScgoFonts.pixel, textAlign = TextAlign.Center)
        Gap(6.dp)
        Text(hint, color = ScgoColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
        Gap(26.dp)
        Row(Modifier.graphicsLayer { translationX = shake.value }, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(PIN_LEN) { i ->
                val on = i < code.length
                // Точка «прилетает»: из большой размытой собирается в чёткую.
                val k by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 350f), label = "dot")
                Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(16.dp).clip(CircleShape).background(ScgoColors.Surface2))
                    if (on) Box(
                        Modifier.size(16.dp)
                            .graphicsLayer { scaleX = 3f - 2f * k; scaleY = 3f - 2f * k; alpha = k.coerceIn(0f, 1f) }
                            .blur((8f * (1f - k)).coerceAtLeast(0f).dp, BlurredEdgeTreatment.Unbounded)
                            .clip(CircleShape).background(Color.White),
                    )
                }
            }
        }
        Gap(14.dp)
        Text(
            error.orEmpty().ifEmpty { " " }, color = ScgoColors.Danger, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Gap(14.dp)
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "<"))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    row.forEach { k ->
                        if (k.isEmpty()) {
                            if (bioIcon != null) BioKey(bioIcon, enabled, onBio) else Box(Modifier.size(72.dp))
                        } else Box(
                            Modifier.size(72.dp).clip(CircleShape).background(ScgoColors.Surface)
                                .clickable(shape = CircleShape) {
                                    if (k == "<") { if (enabled && code.isNotEmpty()) code = code.dropLast(1) } else press(k)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (k == "<") "⌫" else k, color = ScgoColors.TextPrimary,
                                fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFamily = ScgoFonts.pixel,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Кнопка биометрии слева от нуля: плавно «выпрыгивает» при появлении экрана. */
@Composable
private fun BioKey(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(350, delayMillis = 120)) +
                scaleIn(spring(dampingRatio = 0.5f, stiffness = 260f), initialScale = 0.3f),
        ) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(ScgoColors.Surface)
                    .clickable(shape = CircleShape) { if (enabled) onClick() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = "Войти по биометрии", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }
    }
}

/** Экран блокировки: закрывает всё приложение, пока не введён верный PIN. */
@Composable
fun LockScreen(vm: ScgoViewModel, onUnlock: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }

    // ----- биометрия -----
    val ctx = LocalContext.current
    val bioOn by vm.biometricOn.collectAsStateWithLifecycle()
    val bioReady = bioOn && remember(bioOn) { BiometricGate.isAvailable(ctx) }
    val bioKind = remember { BiometricGate.kind(ctx) }
    val unlock by rememberUpdatedState(onUnlock)
    var prompting by remember { mutableStateOf(false) }
    fun askBiometric() {
        if (prompting) return
        val activity = ctx.findActivity() ?: return
        val cipher = BiometricGate.newCipher()
        if (cipher == null) {
            // биометрические данные в системе изменились — ключ аннулирован, остаётся PIN
            vm.setBiometric(false)
            error = "Биометрические данные изменились. Введите PIN-код и включите вход заново в настройках"
            return
        }
        prompting = true
        BiometricUi.prompt(
            activity, "Вход в SCGO", "Подтвердите, что это вы", "Ввести PIN-код", cipher,
            onSuccess = { prompting = false; error = null; unlock() },
            onError = { code, msg -> prompting = false; if (!BiometricUi.isSilent(code)) error = msg },
        )
    }
    // Запрос показывается сам при каждом открытии блокировки (когда приложение на переднем плане)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(bioReady) {
        if (bioReady) lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { askBiometric() }
    }

    Box(
        Modifier.fillMaxSize().background(ScgoColors.Bg0).systemBarsPadding()
            // экран непрозрачный и «съедает» касания, чтобы под ним ничего не нажималось
            .plainClickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        PinPad(
            "Введите PIN-код", "SCGO заблокирован",
            error,
            bioIcon = if (bioReady) BiometricUi.icon(bioKind) else null,
            onBio = { askBiometric() },
        ) { code ->
            // число попыток не ограничено, паузы между попытками нет
            if (vm.verifyPin(code)) { error = null; onUnlock() } else error = "Неверный PIN-код"
        }
    }
}

/** Установка, смена и отключение PIN-кода. */
@Composable
fun PinSetupScreen(vm: ScgoViewModel, mode: PinMode, onClose: () -> Unit) {
    // 0 — текущий PIN, 1 — новый, 2 — повтор нового
    var step by remember { mutableIntStateOf(if (mode == PinMode.SET) 1 else 0) }
    var first by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        TopBar("PIN-код", onClose)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (step) {
                0 -> PinPad(
                    "Текущий PIN-код",
                    if (mode == PinMode.OFF) "Введите, чтобы отключить защиту" else "Введите, чтобы продолжить",
                    error,
                ) { c ->
                    if (vm.verifyPin(c)) {
                        error = null
                        if (mode == PinMode.OFF) { vm.clearPin(); onClose() } else step = 1
                    } else error = "Неверный PIN-код"
                }
                1 -> PinPad("Новый PIN-код", "Придумайте 4 цифры", error) { c -> first = c; error = null; step = 2 }
                2 -> PinPad("Повторите PIN-код", "Введите те же 4 цифры ещё раз", error) { c ->
                    if (c == first) {
                        vm.setPin(c)
                        // при создании PIN предлагаем биометрию, если она настроена на устройстве
                        if (mode == PinMode.SET && BiometricGate.isAvailable(ctx)) { error = null; step = 3 } else onClose()
                    } else { error = "PIN-коды не совпали"; step = 1 }
                }
                else -> BiometricOffer(
                    kind = BiometricGate.kind(ctx), error = error,
                    onEnable = {
                        error = null
                        BiometricUi.enable(ctx, vm, onDone = onClose, onError = { error = it })
                    },
                    onSkip = onClose,
                )
            }
        }
    }
}

/** Предложение включить биометрию сразу после создания PIN-кода. */
@Composable
private fun BiometricOffer(kind: BiometricGate.Kind, error: String?, onEnable: () -> Unit, onSkip: () -> Unit) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    val pulse = rememberInfiniteTransition(label = "bio-pulse")
    val ring by pulse.animateFloat(
        initialValue = 1f, targetValue = 1.45f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart), label = "ring",
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.45f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart), label = "ring-a",
    )
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(400)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 220f), initialScale = 0.85f),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(96.dp).graphicsLayer { scaleX = ring; scaleY = ring; alpha = ringAlpha }
                        .border(2.dp, Color.White, CircleShape),
                )
                Box(Modifier.size(96.dp).clip(CircleShape).background(ScgoColors.Surface), contentAlignment = Alignment.Center) {
                    Icon(BiometricUi.icon(kind), null, tint = Color.White, modifier = Modifier.size(48.dp))
                }
            }
            Gap(20.dp)
            Text(
                BiometricUi.title(kind) + "?", color = ScgoColors.TextPrimary, fontSize = 22.sp,
                fontFamily = ScgoFonts.pixel, textAlign = TextAlign.Center,
            )
            Gap(8.dp)
            Text(BiometricUi.offerText(kind), color = ScgoColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
            Gap(10.dp)
            Text(
                error.orEmpty().ifEmpty { " " }, color = ScgoColors.Danger, fontSize = 13.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Gap(14.dp)
            GradientButton("Включить", Modifier.fillMaxWidth(), onClick = onEnable)
            Gap(10.dp)
            GhostButton("Не сейчас", Modifier.fillMaxWidth(), onClick = onSkip)
        }
    }
}
