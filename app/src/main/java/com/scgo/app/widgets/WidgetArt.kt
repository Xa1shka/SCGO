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

    /** Разбивает текст по словам на строки не шире [maxPx]; слишком длинные слова режет по буквам. */
    private fun wrap(p: Paint, text: String, maxPx: Float): List<String> {
        val out = ArrayList<String>()
        var cur = ""
        for (word in text.split(' ').filter { it.isNotEmpty() }) {
            var w = word
            while (p.measureText(w) > maxPx) {
                val n = p.breakText(w, true, maxPx, null).coerceAtLeast(1)
                if (cur.isNotEmpty()) { out += cur; cur = "" }
                out += w.take(n); w = w.drop(n)
            }
            val t = if (cur.isEmpty()) w else "$cur $w"
            if (p.measureText(t) <= maxPx) cur = t else { out += cur; cur = w }
        }
        if (cur.isNotEmpty()) out += cur
        return out.ifEmpty { listOf("") }
    }

    /**
     * Текст целиком: сначала переносится по словам, при нехватке места шрифт уменьшается до [minSizeSp],
     * и только если и так не помещается, последняя строка получает «…».
     */
    private fun layout(ctx: Context, text: String, sizeSp: Float, minSizeSp: Float, color: Int, maxPx: Float, maxLines: Int): Pair<Paint, List<String>> {
        val d = ctx.resources.displayMetrics.density
        var s = sizeSp
        while (true) {
            val p = paint(ctx, s * d, color)
            val lines = wrap(p, text, maxPx)
            if (lines.size <= maxLines) return p to lines
            if (s <= minSizeSp) {
                val cut = lines.take(maxLines).toMutableList()
                cut[maxLines - 1] = fit(p, cut[maxLines - 1] + "…", maxPx).let { if (it.endsWith("…")) it else "$it…" }
                return p to cut
            }
            s = (s - 1f).coerceAtLeast(minSizeSp)
        }
    }

    /** Блок пиксельного текста с переносом строк (до [maxLines]), по ширине не больше [maxWidthDp]. */
    fun line(ctx: Context, text: String, sizeSp: Float, color: Color, maxWidthDp: Float, maxLines: Int = 2): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val (p, lines) = layout(ctx, text, sizeSp, (sizeSp * 0.72f).coerceAtLeast(9f), color.toArgb(), maxWidthDp * d, maxLines)
        val fm = p.fontMetrics
        val lh = (fm.descent - fm.ascent) * 1.12f
        val w = lines.maxOf { p.measureText(it) }.toInt().coerceAtLeast(1) + 2
        val h = (lh * (lines.size - 1) + (fm.descent - fm.ascent)).toInt() + 3
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        lines.forEachIndexed { i, t -> cv.drawText(t, 0f, -fm.ascent + 1f + i * lh, p) }
        return bmp
    }

    /**
     * Расписание дня одной картинкой: крупный заголовок, дата и строки «номер · предмет · время».
     * Номер урока подписывается как в приложении: «1 (2)». Длинные названия переносятся на вторую строку
     * или чуть уменьшаются — ничего не обрезается.
     */
    fun schedule(ctx: Context, wDp: Float, hDp: Float, d: WidgetData, colors: Map<String, Int>): Bitmap {
        val dens = ctx.resources.displayMetrics.density
        val w = (wDp * dens).toInt().coerceAtLeast(1)
        val h = (hDp * dens).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val white = 0xFFFFFFFF.toInt()
        val dim = 0xFF9A9AA2.toInt()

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
            cv.drawText("Сегодня уроков нет", 0f, y + 26f * dens, paint(ctx, 15f * dens, white))
            return bmp
        }

        // ширины колонок считаем по самым длинным значениям, чтобы «1 (2)» никогда не обрезалось
        val noProbe = paint(ctx, 13f * dens, white)
        val timeProbe = paint(ctx, 11f * dens, dim)
        val gap = 8f * dens
        val labels = d.lessons.map { lessonNo(it, d.lessons) }
        val noW = (labels.maxOf { noProbe.measureText(it) } + gap).coerceAtMost(w * 0.3f)
        val timeW = timeProbe.measureText("00:00")
        val subjW = (w - noW - timeW - gap).coerceAtLeast(40f * dens)

        class Row(val lesson: com.scgo.app.domain.Lesson, val label: String, val p: Paint, val lines: List<String>, val hPx: Float)
        val padV = 5f * dens
        val rows = d.lessons.mapIndexed { i, l ->
            val (p, lines) = layout(ctx, l.subject, 13f, 10f, white, subjW, 2)
            val lh = (p.fontMetrics.descent - p.fontMetrics.ascent) * 1.1f
            Row(l, labels[i], p, lines, lh * lines.size + padV * 2)
        }

        val now = LocalDateTime.now().let { it.hour * 60 + it.minute }
        val curId = (d.snap.phase as? DayPhase.InLesson)?.current?.id
        val idx = d.lessons.indexOfFirst { it.id == curId }.let { if (it >= 0) it else d.lessons.indexOfFirst { l -> l.endMin > now }.coerceAtLeast(0) }
        val room = h - y
        fun span(from: Int): Int { var acc = 0f; var n = 0; while (from + n < rows.size && acc + rows[from + n].hPx <= room) { acc += rows[from + n].hPx; n++ }; return n }
        var from = (idx - 1).coerceAtLeast(0)
        // если внизу осталось место — подтягиваем предыдущие уроки
        while (from > 0 && span(from - 1) >= rows.size - (from - 1)) from--
        val count = span(from).coerceAtLeast(1)

        rows.drop(from).take(count).forEach { r ->
            val l = r.lesson
            val cur = l.id == curId
            val past = l.endMin <= now
            val alpha = if (past) 0x80 else 0xFF
            fun withA(col: Int) = (col and 0x00FFFFFF) or (alpha shl 24)
            if (cur) cv.drawRoundRect(RectF(-4f * dens, y, w + 4f * dens, y + r.hPx - 2f * dens), 8f * dens, 8f * dens,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2E2E33.toInt() })
            val fm = r.p.fontMetrics
            val lh = (fm.descent - fm.ascent) * 1.1f
            val first = y + padV - fm.ascent
            val c = subjectColor(l.subject, colors).toArgb()
            val noP = paint(ctx, 13f * dens, withA(c))
            cv.drawText(r.label, 0f, first, noP)
            val timeP = paint(ctx, 11f * dens, withA(dim))
            val time = fmtHm(l.startMin)
            cv.drawText(time, w - timeP.measureText(time), first, timeP)
            r.p.color = withA(white)
            r.lines.forEachIndexed { i, t -> cv.drawText(t, noW, first + i * lh, r.p) }
            y += r.hPx
        }
        return bmp
    }
}
