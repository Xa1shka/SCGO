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
        val minSp = if (maxLines == 1) (sizeSp * 0.5f).coerceAtLeast(7f) else (sizeSp * 0.72f).coerceAtLeast(9f)
        val (p, lines) = layout(ctx, text, sizeSp, minSp, color.toArgb(), maxWidthDp * d, maxLines)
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
     * Расписание дня одной картинкой: заголовок, дата и по одной строке на урок «номер · предмет · время».
     * Показываются ВСЕ уроки дня: высота строки и кегль подбираются под размер виджета, длинное название
     * переносится по словам (до 3 строк), а если не помещается — шрифт уменьшается. Цветом предмета окрашено название.
     */
    fun schedule(ctx: Context, wDp: Float, hDp: Float, d: WidgetData, colors: Map<String, Int>): Bitmap {
        val dens = ctx.resources.displayMetrics.density
        val w = (wDp * dens).toInt().coerceAtLeast(1)
        val h = (hDp * dens).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val white = 0xFFFFFFFF.toInt()
        val dim = 0xFF9A9AA2.toInt()

        // заголовок ужимается по ширине, но не переносится
        var ts = 24f * dens
        val title = paint(ctx, ts, white)
        while (title.measureText("РАСПИСАНИЕ") > w && ts > 10f * dens) { ts -= dens; title.textSize = ts }
        var y = -title.fontMetrics.ascent
        cv.drawText("РАСПИСАНИЕ", 0f, y, title)
        val today = LocalDate.now()
        val dateP = paint(ctx, 11f * dens, dim)
        val dateText = "${weekdayName(today).replaceFirstChar { it.uppercase() }}, ${today.dayOfMonth} ${months[today.monthValue - 1]}"
        while (dateP.measureText(dateText) > w && dateP.textSize > 7f * dens) dateP.textSize -= 0.5f * dens
        y += 6f * dens + dateP.textSize
        cv.drawText(fit(dateP, dateText, w.toFloat()), 0f, y, dateP)
        y += 12f * dens

        if (d.lessons.isEmpty()) {
            val p = paint(ctx, 15f * dens, white)
            cv.drawText(fit(p, "Сегодня уроков нет", w.toFloat()), 0f, y + 20f * dens, p)
            return bmp
        }

        val n = d.lessons.size
        val labels = d.lessons.map { lessonNo(it, d.lessons) }
        val room = (h - y - 2f * dens).coerceAtLeast(n * 8f * dens)
        val oneRow = minOf(28f * dens, room / n)
        val maxSp = (oneRow / dens * 0.5f).coerceIn(7f, 14f)
        val minSp = 7f
        val gap = 8f * dens
        val now = LocalDateTime.now().let { it.hour * 60 + it.minute }
        val curId = (d.snap.phase as? DayPhase.InLesson)?.current?.id

        // Подбираем кегль: название переносится по словам («Труд / (технология)»,
        // «Вероятность / и / Статистика»), а если всё вместе не влезает по высоте — шрифт уменьшается.
        var sp = maxSp
        var lines: List<List<String>> = emptyList()
        var heights: List<Float> = emptyList()
        var subjP = paint(ctx, sp * dens, white)
        var noW = 0f
        var timeW = 0f
        var timeP = paint(ctx, sp * dens, dim)
        var lh = 0f
        while (true) {
            subjP = paint(ctx, sp * dens, white)
            timeP = paint(ctx, (sp * 0.78f).coerceAtLeast(6f) * dens, dim)
            val noP0 = paint(ctx, sp * dens, white)
            noW = labels.maxOf { noP0.measureText(it) } + gap
            timeW = timeP.measureText("00:00-00:00")
            val subjW = (w - noW - timeW - gap).coerceAtLeast(30f * dens)
            val fm = subjP.fontMetrics
            lh = (fm.descent - fm.ascent) * 1.08f
            lines = d.lessons.map { wrap(subjP, it.subject, subjW).take(3) }
            val pad = 6f * dens
            heights = lines.map { maxOf(oneRow, it.size * lh + pad) }
            val wordsFit = d.lessons.all { l -> l.subject.split(' ').all { subjP.measureText(it) <= subjW } }
            if ((wordsFit && heights.sum() <= room) || sp <= minSp) break
            sp -= 0.5f
        }
        val subjW = (w - noW - timeW - gap).coerceAtLeast(30f * dens)
        // на самом минимуме: если всё равно не влезло — слишком длинные строки получают «…», высоты ужимаются
        lines = lines.map { ls -> ls.map { fit(subjP, it, subjW) } }
        val scale = if (heights.sum() > room) room / heights.sum() else 1f
        val noP = paint(ctx, sp * dens, white)
        val fm = noP.fontMetrics
        val textH = fm.descent - fm.ascent

        var top = y
        d.lessons.forEachIndexed { i, l ->
            val rowH = heights[i] * scale
            val cur = l.id == curId
            val past = l.endMin <= now
            val alpha = if (past) 0x80 else 0xFF
            fun withA(col: Int) = (col and 0x00FFFFFF) or (alpha shl 24)
            if (cur) cv.drawRoundRect(
                RectF(-4f * dens, top, w + 4f * dens, top + rowH),
                8f * dens, 8f * dens, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2E2E33.toInt() },
            )
            // номер и время стоят по центру строки, название (цветное) — блоком из 1–3 строк
            val centerBase = top + (rowH - textH) / 2f - fm.ascent
            noP.color = withA(white)
            cv.drawText(labels[i], 0f, centerBase, noP)
            timeP.color = withA(dim)
            val time = "${fmtHm(l.startMin)}-${fmtHm(l.endMin)}"
            cv.drawText(time, w - timeP.measureText(time), centerBase, timeP)

            subjP.color = withA(subjectColor(l.subject, colors).toArgb())
            val block = (lines[i].size - 1) * lh + textH
            var by = top + (rowH - block) / 2f - fm.ascent
            lines[i].forEach { t -> cv.drawText(t, noW, by, subjP); by += lh }
            top += rowH
        }
        return bmp
    }
}
