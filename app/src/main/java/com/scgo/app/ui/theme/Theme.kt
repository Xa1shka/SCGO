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

/** Тёмная палитра SCGO: чёрная основа, холодный фиолетовый и голубой акценты. */
object ScgoColors {
    val Bg0 = Color(0xFF050507)
    val Bg1 = Color(0xFF09090D)
    val Surface = Color(0xFF101015)
    val Surface2 = Color(0xFF17171F)
    val Selected = Color(0xFF211A2D)
    val Divider = Color(0xFF2A2634)
    val Violet = Color(0xFFB879FF)
    val Blue = Color(0xFF57A6FF)
    val AccentPurple = Color(0xFFB879FF)
    val AccentBlue = Color(0xFF57A6FF)
    /** Поле оставлено для совместимости с сохранёнными настройками старых версий. */
    var accent by mutableStateOf(Color(0xFFB879FF))
    val Cyan: Color get() = AccentBlue
    val TextPrimary = Color(0xFFF8F7FC)
    val TextSecondary = Color(0xFFB8B5C2)
    val TextDim = Color(0xFF85818F)
    val Success = Color(0xFF7ED7B2)
    val Danger = Color(0xFFFF7F9D)
    val Amber = Color(0xFFFFCB79)
}

/** Прозрачность стеклянных элементов. */
val LocalGlassAlpha = compositionLocalOf { 1f }

private val palette = longArrayOf(
    0xFFB879FF, 0xFF57A6FF, 0xFFD58AFF, 0xFF829BFF, 0xFF73C6FF,
    0xFFA99CFF, 0xFF6ED9E8, 0xFFC17FFF, 0xFF8F8EFF, 0xFF81B7FF,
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
            primary = ScgoColors.AccentPurple,
            secondary = ScgoColors.AccentBlue,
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
