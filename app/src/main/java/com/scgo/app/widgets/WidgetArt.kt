package com.scgo.app.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.scgo.app.R
import com.scgo.app.domain.DayPhase
import com.scgo.app.domain.fmtHm
import com.scgo.app.domain.lessonNo
import com.scgo.app.domain.weekdayName
import com.scgo.app.ui.theme.subjectColor
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Пиксельный шрифт в виджетах. Glance не умеет свои шрифты, поэтому текст рисуется в картинку
 * (шрифт — res/font/scgo_pixel.ttf, тот же, что и в приложении).
 */
object WidgetArt {
    private val months = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )

    private fun typeface(ctx: Context): Typeface =
        runCatching { ResourcesCompat.getFont(ctx, R.font.scgo_pixel) }.getOrNull() ?: Typeface.MONOSPACE

    private fun paint(ctx: Context, sizePx: Float, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = typeface(ctx); textSize = sizePx; this.color = color
    }

    private fun fit(p: Paint, text: String, maxPx: Float): String {
        if (p.measureText(text) <= maxPx) return text
        val n = p.breakText(text, true, (maxPx - p.measureText("…")).coerceAtLeast(0f), null)
        return text.take(n).trimEnd() + "…"
    }

    /** Одна строка пиксельного текста; ширина по тексту, но не больше [maxWidthDp]. */
    fun line(ctx: Context, text: String, sizeSp: Float, color: Color, maxWidthDp: Float): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val p = paint(ctx, sizeSp * d, color.toArgb())
        val t = fit(p, text, maxWidthDp * d)
        val fm = p.fontMetrics
        val w = p.measureText(t).toInt().coerceAtLeast(1) + 2
        val h = (fm.descent - fm.ascent).toInt() + 2
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { Canvas(it).drawText(t, 0f, -fm.ascent + 1f, p) }
    }

    /**
     * Расписание дня одной картинкой: крупный заголовок, дата и строки «номер · предмет · время».
     * Номер урока подписывается как в приложении: «1 (2)», если по порядку урок другой.
     */
    fun schedule(ctx: Context, wDp: Float, hDp: Float, d: WidgetData, colors: Map<String, Int>): Bitmap {
        val dens = ctx.resources.displayMetrics.density
        val w = (wDp * dens).toInt().coerceAtLeast(1)
        val h = (hDp * dens).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val white = 0xFFFFFFFF.toInt()
        val dim = 0xFF9A9AA2.toInt()

        // заголовок: подгоняем размер под ширину
        var ts = 24f * dens
        val title = paint(ctx, ts, white)
        while (title.measureText("РАСПИСАНИЕ") > w && ts > 10f * dens) { ts -= dens; title.textSize = ts }
        var y = -title.fontMetrics.ascent
        cv.drawText("РАСПИСАНИЕ", 0f, y, title)
        val today = LocalDate.now()
        val dateP = paint(ctx, 11f * dens, dim)
        y += 6f * dens + dateP.textSize
        cv.drawText(
            fit(dateP, "${weekdayName(today).replaceFirstChar { it.uppercase() }}, ${today.dayOfMonth} ${months[today.monthValue - 1]}", w.toFloat()),
            0f, y, dateP,
        )
        y += 10f * dens

        if (d.lessons.isEmpty()) {
            val p = paint(ctx, 15f * dens, white)
            cv.drawText("Сегодня уроков нет", 0f, y + 26f * dens, p)
            return bmp
        }
        val rowH = 27f * dens
        val maxRows = ((h - y) / rowH).toInt().coerceAtLeast(1)
        val now = LocalDateTime.now().let { it.hour * 60 + it.minute }
        val curId = when (val ph = d.snap.phase) {
            is DayPhase.InLesson -> ph.current.id
            else -> null
        }
        val idx = d.lessons.indexOfFirst { it.id == curId }.let { if (it >= 0) it else d.lessons.indexOfFirst { l -> l.endMin > now }.coerceAtLeast(0) }
        val from = (idx - 1).coerceAtLeast(0).coerceAtMost((d.lessons.size - maxRows).coerceAtLeast(0))
        val noW = 38f * dens
        d.lessons.drop(from).take(maxRows).forEach { l ->
            val cur = l.id == curId
            val past = l.endMin <= now
            if (cur) cv.drawRoundRect(RectF(-4f * dens, y, w + 4f * dens, y + rowH - 3f * dens), 8f * dens, 8f * dens,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2E2E33.toInt() })
            val base = y + rowH / 2f + 5f * dens
            val c = subjectColor(l.subject, colors).toArgb()
            val alpha = if (past) 0x80 else 0xFF
            fun withA(col: Int) = (col and 0x00FFFFFF) or (alpha shl 24)
            val noP = paint(ctx, 13f * dens, withA(c))
            cv.drawText(fit(noP, lessonNo(l, d.lessons), noW - 4f * dens), 0f, base, noP)
            val timeP = paint(ctx, 11f * dens, withA(dim))
            val time = fmtHm(l.startMin)
            val tw = timeP.measureText(time)
            cv.drawText(time, w - tw, base, timeP)
            val sp = paint(ctx, 13f * dens, withA(white))
            cv.drawText(fit(sp, l.subject, w - noW - tw - 10f * dens), noW, base, sp)
            y += rowH
        }
        return bmp
    }
}
