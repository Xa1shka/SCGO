package com.scgo.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import kotlinx.coroutines.delay

enum class PinMode { SET, CHANGE, OFF }

private const val PIN_LEN = 4

/** Цифровая клавиатура с точками. Когда набраны все цифры — вызывает [onComplete] и очищает ввод. */
@Composable
fun PinPad(title: String, hint: String, error: String?, enabled: Boolean = true, onComplete: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    fun press(d: String) {
        if (!enabled || code.length >= PIN_LEN) return
        val n = code + d
        if (n.length == PIN_LEN) { code = ""; onComplete(n) } else code = n
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 22.sp, fontFamily = ScgoFonts.pixel, textAlign = TextAlign.Center)
        Gap(6.dp)
        Text(hint, color = ScgoColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
        Gap(26.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(PIN_LEN) { i ->
                Box(
                    Modifier.size(14.dp).clip(CircleShape)
                        .background(if (i < code.length) Color.White else ScgoColors.Surface2),
                )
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
                        if (k.isEmpty()) Box(Modifier.size(72.dp)) else Box(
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

/** Экран блокировки: закрывает всё приложение, пока не введён верный PIN. */
@Composable
fun LockScreen(vm: ScgoViewModel, onUnlock: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var fails by remember { mutableIntStateOf(0) }
    var until by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(until) {
        while (System.currentTimeMillis() < until) { now = System.currentTimeMillis(); delay(500) }
        now = System.currentTimeMillis()
    }
    val wait = ((until - now + 999) / 1000).coerceAtLeast(0)
    Box(
        Modifier.fillMaxSize().background(ScgoColors.Bg0).systemBarsPadding()
            // экран непрозрачный и «съедает» касания, чтобы под ним ничего не нажималось
            .plainClickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        PinPad(
            "Введите PIN-код", "SCGO заблокирован",
            if (wait > 0) "Слишком много попыток. Подождите $wait с" else error,
            enabled = wait == 0L,
        ) { code ->
            if (vm.verifyPin(code)) { fails = 0; error = null; onUnlock() }
            else {
                fails++
                error = "Неверный PIN-код"
                if (fails % 5 == 0) until = System.currentTimeMillis() + 30_000
            }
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
                else -> PinPad("Повторите PIN-код", "Введите те же 4 цифры ещё раз", error) { c ->
                    if (c == first) { vm.setPin(c); onClose() } else { error = "PIN-коды не совпали"; step = 1 }
                }
            }
        }
    }
}
