package com.scgo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Монохромная основа SCGO: глубокий чёрный, графит и мягкие белые акценты. */
object ScgoColors {
    val Bg0 = Color(0xFF050505)
    val Bg1 = Color(0xFF0A0A0A)
    val Surface = Color(0xCC181818)
    val Surface2 = Color(0xE6222222)
    val Selected = Color(0xFF303030)
    val Divider = Color(0xFF3B3B3B)
    val Violet = Color(0xFFE5E5E5)
    val Blue = Color(0xFFC9C9C9)
    val AccentPurple = Color(0xFFF2F2F2)
    val AccentBlue = Color(0xFFD8D8D8)
    /** Сохранено для совместимости со старыми настройками; активная палитра остаётся монохромной. */
    var accent by mutableStateOf(Color(0xFFF2F2F2))
    val Cyan: Color get() = AccentBlue
    val TextPrimary = Color(0xFFF5F5F5)
    val TextSecondary = Color(0xFFBDBDBD)
    val TextDim = Color(0xFF888888)
    val Success = Color(0xFFD6D6D6)
    val Danger = Color(0xFFA8A8A8)
    val Amber = Color(0xFFC5C5C5)
}

/** Прозрачность стеклянных поверхностей, настраиваемая пользователем. */
val LocalGlassAlpha = compositionLocalOf { 1f }

private val subjectPalette = longArrayOf(
    0xFFE6E6E6, 0xFFCFCFCF, 0xFFB8B8B8, 0xFFA3A3A3,
    0xFF8F8F8F, 0xFFDCDCDC, 0xFFBBBBBB, 0xFF999999,
)

/** Цвет предметов тоже остаётся в пределах серой шкалы. */
object SubjectColors {
    var overrides by mutableStateOf<Map<String, Int>>(emptyMap())
}

fun subjectColor(subject: String, overrides: Map<String, Int> = SubjectColors.overrides): Color {
    overrides[subject.trim().lowercase()]?.let { return Color(it).let { c ->
        val gray = (c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f).coerceIn(0f, 1f)
        Color(gray, gray, gray, c.alpha)
    } }
    val h = subject.trim().lowercase().hashCode() and 0x7fffffff
    return Color(subjectPalette[h % subjectPalette.size])
}

@Composable
fun ScgoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = ScgoColors.AccentPurple,
            secondary = ScgoColors.AccentBlue,
            background = ScgoColors.Bg0,
            surface = ScgoColors.Bg1,
            onPrimary = Color.Black,
            onSecondary = Color.Black,
            onBackground = ScgoColors.TextPrimary,
            onSurface = ScgoColors.TextPrimary,
            error = ScgoColors.TextSecondary,
        ),
        typography = Typography(),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalTextStyle provides MaterialTheme.typography.bodyLarge.copy(fontFamily = ScgoFonts.pixel),
        ) {
            content()
        }
    }
}
