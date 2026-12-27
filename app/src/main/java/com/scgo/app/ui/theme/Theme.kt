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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Монохромная основа SCGO: глубокий чёрный, графит и мягкие белые акценты. */
object ScgoColors {
    val Bg0 = Color(0xFF08090B)
    val Bg1 = Color(0xFF0E1013)
    val Surface = Color(0xE014171B)
    val Surface2 = Color(0xF0171A1F)
    val Selected = Color(0xFF25292E)
    val Divider = Color(0xFF292D33)
    val Violet = Color(0xFFB8BBC0)
    val Blue = Color(0xFFAEB2B8)
    val AccentPurple = Color(0xFFC4C7CC)
    val AccentBlue = Color(0xFFADB2B9)
    /** Сохранено для совместимости со старыми настройками; активная палитра остаётся монохромной. */
    var accent by mutableStateOf(Color(0xFFC4C7CC))
    val Cyan: Color get() = AccentBlue
    val TextPrimary = Color(0xFFE3E5E8)
    val TextSecondary = Color(0xFFA1A5AB)
    val TextDim = Color(0xFF777D85)
    val Success = Color(0xFFB8C0BE)
    val Danger = Color(0xFFA7A9AD)
    val Amber = Color(0xFFB9B7B2)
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
            LocalTextStyle provides MaterialTheme.typography.bodyLarge.copy(fontFamily = ScgoFonts.pixel, lineHeight = TextUnit.Unspecified, letterSpacing = 0.1.sp),
        ) {
            content()
        }
    }
}
