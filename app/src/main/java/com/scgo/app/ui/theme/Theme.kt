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
    val Bg0 = Color(0xFF000000)
    val Bg1 = Color(0xFF0B0B0D)
    /** Плоские поверхности: карточки и вложенные элементы. Никаких градиентов и свечения. */
    val Surface = Color(0xFF0F0F11)
    val Surface2 = Color(0xFF19191C)
    val Selected = Color(0xFF242428)
    val Divider = Color(0xFF1F1F22)
    val Violet = Color(0xFF8A8A92)
    val Blue = Color(0xFF3E3E44)
    /** Раньше настраивался; теперь акцент всегда белый. Поле оставлено для совместимости. */
    var accent by mutableStateOf(Color.White)
    val Cyan: Color get() = Color.White
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFB0B0B8)
    val TextDim = Color(0xFF7E7E87)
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
        typography = pixelTypography(),
        content = content,
    )
}

private fun pixelTypography(): Typography {
    val t = Typography()
    fun androidx.compose.ui.text.TextStyle.px() = copy(fontFamily = ScgoFonts.pixel)
    fun androidx.compose.ui.text.TextStyle.tx() = copy(fontFamily = ScgoFonts.text, lineBreak = androidx.compose.ui.text.style.LineBreak.Paragraph)
    return Typography(
        displayLarge = t.displayLarge.px(), displayMedium = t.displayMedium.px(), displaySmall = t.displaySmall.px(),
        headlineLarge = t.headlineLarge.px(), headlineMedium = t.headlineMedium.px(), headlineSmall = t.headlineSmall.px(),
        titleLarge = t.titleLarge.tx(), titleMedium = t.titleMedium.tx(), titleSmall = t.titleSmall.tx(),
        bodyLarge = t.bodyLarge.tx(), bodyMedium = t.bodyMedium.tx(), bodySmall = t.bodySmall.tx(),
        labelLarge = t.labelLarge.tx(), labelMedium = t.labelMedium.tx(), labelSmall = t.labelSmall.tx(),
    )
}
