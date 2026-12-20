package com.scgo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Монохромная палитра SCGO: только чёрный, белый и оттенки серого. */
object ScgoColors {
    val Bg0 = Color(0xFF0E0E10)
    val Bg1 = Color(0xFF131315)
    /** Плоские поверхности: карточки и вложенные элементы. Никаких градиентов и свечения. */
    val Surface = Color(0xFF1A1A1D)
    val Surface2 = Color(0xFF26262A)
    val Selected = Color(0xFF34343A)
    val Divider = Color(0xFF2E2E33)
    val Violet = Color(0xFF8A8A92)
    val Blue = Color(0xFF3E3E44)
    /** Раньше настраивался; теперь акцент всегда белый. Поле оставлено для совместимости. */
    var accent by mutableStateOf(Color.White)
    val Cyan: Color get() = Color.White
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB4B4BA)
    val TextDim = Color(0xFF85858C)
    val Success = Color(0xFFFFFFFF)
    val Danger = Color(0xFFD0D0D5)
    val Amber = Color(0xFFE4E4E8)
}

/** Прозрачность стеклянных элементов. */
val LocalGlassAlpha = compositionLocalOf { 1f }

private val palette = longArrayOf(
    0xFFFFFFFF, 0xFFE2E2E6, 0xFFC6C6CC, 0xFFA9A9B0, 0xFF8E8E96,
    0xFFF2F2F5, 0xFFD4D4D9, 0xFFB8B8BE, 0xFF9C9CA3, 0xFFEDEDF0,
)

/** Индивидуальные цвета предметов (обновляются из настроек). */
object SubjectColors {
    var overrides by mutableStateOf<Map<String, Int>>(emptyMap())
}

fun subjectColor(subject: String, overrides: Map<String, Int> = SubjectColors.overrides): Color {
    overrides[subject.trim().lowercase()]?.let { return Color(it) }
    val h = subject.trim().lowercase().hashCode() and 0x7fffffff
    return Color(palette[h % palette.size])
}

@Composable
fun ScgoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White,
            secondary = Color(0xFFC9C9CE),
            background = ScgoColors.Bg0,
            surface = ScgoColors.Bg1,
            onPrimary = Color.Black,
            onSecondary = Color.Black,
            onBackground = ScgoColors.TextPrimary,
            onSurface = ScgoColors.TextPrimary,
        ),
        typography = Typography(),
        content = content,
    )
}
