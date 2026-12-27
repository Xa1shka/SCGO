package com.scgo.app.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily

/**
 * Единый округлый системный шрифт вместо прежнего пиксельного начертания.
 * Имя pixel оставлено, чтобы не менять десятки существующих вызовов в экранах.
 */
object ScgoFonts {
    var pixel: FontFamily = FontFamily(Typeface.create("sans-serif-rounded", Typeface.NORMAL))

    fun init(ctx: Context) {
        pixel = FontFamily(Typeface.create("sans-serif-rounded", Typeface.NORMAL))
    }
}
