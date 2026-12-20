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

object ScgoColors {
    val Bg0 = Color(0xFF05030F)
    val Bg1 = Color(0xFF0B0826)
    val Violet = Color(0xFF8B5CFF)
    val Blue = Color(0xFF4D7CFF)
    /** Акцентный цвет (настраивается в «Оформлении»). Состояние Compose: смена перерисовывает UI. */
    var accent by mutableStateOf(Color(0xFF4DD9FF))
    val Cyan: Color get() = accent
    val TextPrimary = Color(0xFFF2F0FF)
    val TextSecondary = Color(0xFFB5B0D9)
    val TextDim = Color(0xFF8782B0)
    val Success = Color(0xFF5CE0A8)
    val Danger = Color(0xFFFF6B8B)
    val Amber = Color(0xFFFFB84D)
}

/** Прозрачность стеклянных элементов (на этапе 6 станет настройкой). */
val LocalGlassAlpha = compositionLocalOf { 1f }

private val palette = longArrayOf(
    0xFF8B5CFF, 0xFF4D7CFF, 0xFF4DD9FF, 0xFF5CE0A8, 0xFFFFB84D,
    0xFFFF6B8B, 0xFFB06BFF, 0xFF4DE0D0, 0xFFFF8C5C, 0xFF9BE04D,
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
            primary = ScgoColors.Violet,
            secondary = ScgoColors.Cyan,
            background = ScgoColors.Bg0,
            surface = ScgoColors.Bg1,
            onPrimary = Color.White,
            onSecondary = Color.Black,
            onBackground = ScgoColors.TextPrimary,
            onSurface = ScgoColors.TextPrimary,
        ),
        typography = Typography(),
        content = content,
    )
}
