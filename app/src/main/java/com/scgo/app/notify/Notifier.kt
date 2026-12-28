package com.scgo.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import com.scgo.app.widgets.WidgetArt
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.scgo.app.MainActivity
import com.scgo.app.R
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.DayPhase
import com.scgo.app.domain.DaySnapshot
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.fmtDur
import com.scgo.app.domain.fmtHm
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Все уведомления SCGO. Показываются только при выданном разрешении POST_NOTIFICATIONS. */
object Notifier {
    private const val CH_REMIND = "scgo_remind"
    private const val CH_LIVE = "scgo_live2"
    private const val CH_CHANGES = "scgo_changes"
    private const val CH_DIGEST = "scgo_digest"
    private const val ID_LIVE = 1001
    private const val ID_CHANGES = 1002
    private const val ID_DIGEST = 1003
    private const val ID_REMIND_BASE = 2000

    const val DIGEST_HOUR = 20

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        fun ch(id: String, name: String, imp: Int) = nm.createNotificationChannel(NotificationChannel(id, name, imp))
        ch(CH_REMIND, "Напоминания об уроках", NotificationManager.IMPORTANCE_HIGH)
        // обычная важность без звука: карточка стоит выше «тихих» и чаще раскрыта целиком
        nm.deleteNotificationChannel("scgo_live")
        nm.createNotificationChannel(
            NotificationChannel(CH_LIVE, "Текущий урок (обратный отсчёт)", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { setSound(null, null); enableVibration(false) },
        )
        ch(CH_CHANGES, "Изменения расписания", NotificationManager.IMPORTANCE_HIGH)
        ch(CH_DIGEST, "Расписание на завтра", NotificationManager.IMPORTANCE_DEFAULT)
    }

    fun canPost(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    private fun post(
        ctx: Context, id: Int, channel: String, title: String, text: String,
        configure: NotificationCompat.Builder.() -> Unit = {},
    ) {
        if (!canPost(ctx)) return
        val b = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_scgo)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .setColor(0xFF8A8A92.toInt())
        b.configure()
        NotificationManagerCompat.from(ctx).notify(id, b.build())
    }

    // ---------- Smart: напоминания и сводка на завтра ----------

    /** Отправляет то, что «подошло по времени». Повторы исключаются через [DedupStore]. */
    fun runDue(
        ctx: Context, s: AppSettings, today: List<Lesson>, tomorrow: List<Lesson>, now: LocalDateTime,
    ) {
        val epochDay = now.toLocalDate().toEpochDay()
        val nowSec = now.toLocalTime().toSecondOfDay()
        val dedup = DedupStore(ctx)
        dedup.prune(epochDay)

        if (s.remindersOn) {
            val sorted = today.sortedBy { it.startMin }
            sorted.forEachIndexed { i, l ->
                val from = l.startMin * 60 - s.reminderLead * 60
                if (nowSec in from until l.startMin * 60 && dedup.firstTime("$epochDay:r:${l.id}:${l.startMin}")) {
                    val mins = ((l.startMin * 60 - nowSec) + 59) / 60
                    val prev = sorted.getOrNull(i - 1)
                    val roomNote = if (prev != null && prev.room.isNotBlank() && l.room.isNotBlank() && prev.room != l.room)
                        "\nСмена кабинета: ${prev.room} → ${l.room}" else ""
                    post(
                        ctx, ID_REMIND_BASE + (l.id % 500).toInt(), CH_REMIND,
                        "${l.subject} начнётся через ${fmtDur(l.startMin * 60 - nowSec)}",
                        "Урок ${l.number}, начало в ${fmtHm(l.startMin)}" + (if (l.room.isNotBlank()) ", каб. ${l.room}" else "") + roomNote,
                    ) { setTimeoutAfter(20 * 60 * 1000L) }
                }
            }
        }

        if (s.digestOn && nowSec >= DIGEST_HOUR * 3600 && tomorrow.isNotEmpty() &&
            dedup.firstTime("${epochDay + 1}:digest")
        ) {
            val t = tomorrow.sortedBy { it.startMin }
            post(
                ctx, ID_DIGEST, CH_DIGEST,
                "Завтра ${t.size} ${plural(t.size)}, начало в ${fmtHm(t.first().startMin)}",
                t.joinToString("\n") { "${it.number}. ${it.subject}" + if (it.room.isNotBlank()) " (${it.room})" else "" },
            )
        }
    }

    // ---------- Живое уведомление: системный обратный отсчёт без расхода батареи ----------

    fun updateLive(ctx: Context, s: AppSettings, snap: DaySnapshot, now: LocalDateTime) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!s.liveOn) { nm.cancel(ID_LIVE); return }
        val zone = ZoneId.systemDefault()
        fun millisAt(min: Int): Long =
            now.toLocalDate().atStartOfDay(zone).plusMinutes(min.toLong()).toInstant().toEpochMilli()
        when (val p = snap.phase) {
            is DayPhase.InLesson -> {
                val l = p.current
                postLive(
                    ctx, chip = "УРОК ${l.number}", title = l.subject,
                    sub = listOfNotNull(l.room.takeIf { it.isNotBlank() }?.let { "каб. $it" }, l.teacher.takeIf { it.isNotBlank() }).joinToString(" · "),
                    range = "${fmtHm(l.startMin)} – ${fmtHm(l.endMin)}", caption = if (p.next != null) "до перемены" else "до конца уроков",
                    endMs = millisAt(l.endMin), progress = p.progress,
                    next = p.next?.let { "Далее: ${it.subject}, начало в ${fmtHm(it.startMin)}" } ?: "Последний урок",
                )
            }
            is DayPhase.Break -> {
                val n = p.next
                postLive(
                    ctx, chip = "ПЕРЕМЕНА", title = "Далее: ${n.subject}",
                    sub = listOfNotNull(n.room.takeIf { it.isNotBlank() }?.let { "каб. $it" }, n.teacher.takeIf { it.isNotBlank() }).joinToString(" · "),
                    range = "${fmtHm(p.previous.endMin)} – ${fmtHm(n.startMin)}", caption = "до урока",
                    endMs = millisAt(n.startMin), progress = p.progress,
                    next = "Урок ${n.number} начнётся в ${fmtHm(n.startMin)}",
                )
            }
            else -> nm.cancel(ID_LIVE)
        }
    }

    /** Красивая карточка вместо обычного уведомления: название, время, прогресс и системный отсчёт (тикает без расхода батареи). */
    private fun postLive(
        ctx: Context, chip: String, title: String, sub: String, range: String, caption: String,
        endMs: Long, progress: Float, next: String,
    ) {
        val left = endMs - System.currentTimeMillis()
        if (left <= 0L) { NotificationManagerCompat.from(ctx).cancel(ID_LIVE); return }
        val dm = ctx.resources.displayMetrics
        val screenDp = dm.widthPixels / dm.density
        val white = Color(0xFFFFFFFF)
        val grey = Color(0xFFB8B8C0)
        val face = runCatching { ResourcesCompat.getFont(ctx, R.font.scgo_pixel) }.getOrNull() ?: Typeface.MONOSPACE

        // одна строка: длинное укорачивается, иначе карточка растёт и обрезается
        fun art(t: String, sp: Float, c: Color, width: Float): Bitmap {
            val p = Paint().apply { typeface = face; textSize = sp * 0.85f * dm.density }
            var cut = t
            while (cut.length > 3 && p.measureText(if (cut == t) cut else "$cut..") > width * dm.density) cut = cut.dropLast(1)
            return WidgetArt.line(ctx, if (cut == t) t else "${cut.trimEnd()}..", sp, c, width, 1)
        }

        // кольцо прогресса, как на главной
        fun ring(): Bitmap {
            val size = (116 * dm.density).toInt()
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            val w = 6 * dm.density
            val box = RectF(w / 2, w / 2, size - w / 2, size - w / 2)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND }
            p.color = 0xFF2C2C32.toInt()
            cv.drawArc(box, 0f, 360f, false, p)
            p.color = 0xFFFFFFFF.toInt()
            cv.drawArc(box, -90f, 360f * progress.coerceIn(0f, 1f), false, p)
            return bmp
        }

        fun views(big: Boolean): RemoteViews {
            val rv = RemoteViews(ctx.packageName, if (big) R.layout.notif_live_big else R.layout.notif_live_small)
            rv.setChronometerCountDown(R.id.n_timer, true)
            rv.setChronometer(R.id.n_timer, SystemClock.elapsedRealtime() + left, null, true)
            if (big) {
                val width = screenDp - 100f
                rv.setImageViewBitmap(R.id.n_chip, art(chip, 13f, grey, width / 2))
                rv.setImageViewBitmap(R.id.n_range, art(range, 12f, grey, width / 2))
                rv.setImageViewBitmap(R.id.n_title, art(title, 24f, white, width))
                rv.setImageViewBitmap(R.id.n_caption, art(caption, 11f, grey, 92f))
                rv.setImageViewBitmap(R.id.n_ring, ring())
                rv.setImageViewBitmap(R.id.n_sub, art(sub.ifEmpty { next }, 12f, grey, width))
            } else {
                val width = (screenDp - 235f).coerceAtLeast(120f)
                rv.setImageViewBitmap(R.id.n_title, art(title.removePrefix("Далее: "), 16f, white, width))
                rv.setImageViewBitmap(R.id.n_sub, art(sub.ifEmpty { range }, 11f, grey, width))
            }
            return rv
        }
        post(ctx, ID_LIVE, CH_LIVE, "$chip · $title", "$caption · $range") {
            setOngoing(true); setAutoCancel(false); setOnlyAlertOnce(true); setShowWhen(false)
            setTimeoutAfter(left) // убирается ровно в ноль, чтобы таймер не уходил в минус
            setStyle(NotificationCompat.DecoratedCustomViewStyle())
            setCustomContentView(views(false))
            setCustomBigContentView(views(true))
        }
    }

    // ---------- Изменения расписания ----------

    fun changes(ctx: Context, lines: List<String>) {
        if (lines.isEmpty()) return
        val shown = lines.take(6).joinToString("\n") + if (lines.size > 6) "\n…и ещё ${lines.size - 6}" else ""
        post(ctx, ID_CHANGES, CH_CHANGES, "Изменения в расписании", shown)
    }

    fun plural(n: Int): String = when {
        n % 100 in 11..14 -> "уроков"
        n % 10 == 1 -> "урок"
        n % 10 in 2..4 -> "урока"
        else -> "уроков"
    }
}

/** Запоминает, какие уведомления уже отправлены (чтобы не дублировать при повторных запусках). */
class DedupStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("scgo_notify", Context.MODE_PRIVATE)

    fun firstTime(key: String): Boolean {
        val set = prefs.getStringSet("sent", emptySet())!!.toMutableSet()
        if (!set.add(key)) return false
        prefs.edit().putStringSet("sent", set).apply()
        return true
    }

    fun prune(epochDay: Long) {
        val set = prefs.getStringSet("sent", emptySet())!!
        val keep = set.filter { (it.substringBefore(':').toLongOrNull() ?: 0L) >= epochDay }.toSet()
        if (keep.size != set.size) prefs.edit().putStringSet("sent", keep).apply()
    }
}
