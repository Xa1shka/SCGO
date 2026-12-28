package com.scgo.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.scgo.app.ScgoApp
import com.scgo.app.domain.DayEngine
import com.scgo.app.widgets.AllWidgets
import com.scgo.app.widgets.WidgetReceivers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Единая точка «обновить всё, что зависит от времени/расписания»:
 * виджеты, уведомления, следующий будильник. Вызывается из приложения, синхронизации,
 * будильника, а также после перезагрузки, смены времени и часового пояса.
 */
object ScgoRefresh {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val ACTION = "com.scgo.app.REFRESH"

    fun request(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch { runCatching { run(app) } }
    }

    suspend fun run(ctx: Context) {
        val app = ctx.applicationContext
        val c = (app as ScgoApp).container
        Notifier.ensureChannels(app)
        val s = c.settings.flow.first()
        val now = LocalDateTime.now()
        val today = c.repo.observeLessons(now.toLocalDate()).first()
        val tomorrow = c.repo.observeLessons(now.toLocalDate().plusDays(1)).first()
        val snap = DayEngine.snapshot(today, now.toLocalTime().toSecondOfDay())

        runCatching { AllWidgets.forEach { it.updateAll(app) } }
        if (s.onboarded) {
            runCatching { Notifier.runDue(app, s, today, tomorrow, now) }
            runCatching { Notifier.updateLive(app, s, snap, now) }
        }
        schedule(app, s.remindersOn || s.liveOn || s.digestOn, s.reminderLead, today, now)
    }

    private fun hasWidgets(ctx: Context): Boolean {
        val m = AppWidgetManager.getInstance(ctx)
        return WidgetReceivers.all.any { m.getAppWidgetIds(ComponentName(ctx, it)).isNotEmpty() }
    }

    /** Следующий запуск: ближайшая граница урока / напоминание / сводка / полночь. Экономно по батарее. */
    private fun schedule(
        ctx: Context, notifications: Boolean, lead: Int,
        today: List<com.scgo.app.domain.Lesson>, now: LocalDateTime,
    ) {
        val zone = ZoneId.systemDefault()
        val nowSec = now.toLocalTime().toSecondOfDay()
        val candidates = sortedSetOf<Int>()
        today.forEach { l ->
            candidates += l.startMin * 60
            candidates += l.endMin * 60
            candidates += l.startMin * 60 - lead * 60
        }
        candidates += Notifier.DIGEST_HOUR * 3600
        var nextSec = candidates.firstOrNull { it > nowSec } ?: (24 * 3600 + 60) // сразу после полуночи
        val inSchoolDay = today.isNotEmpty() &&
            nowSec >= today.minOf { it.startMin } * 60 && nowSec < today.maxOf { it.endMin } * 60
        // Во время уроков, если есть виджеты — освежаем «минуты до звонка» каждые 5 минут.
        if (inSchoolDay && hasWidgets(ctx)) nextSec = minOf(nextSec, nowSec + 5 * 60)
        nextSec = minOf(nextSec, nowSec + 3 * 3600) // страховка от дрейфа раз в 3 часа
        val triggerMs = now.toLocalDate().atStartOfDay(zone).plusSeconds(nextSec.toLong()).toInstant().toEpochMilli()

        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            ctx, 77, Intent(ctx, ScgoAlarmReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Точный будильник, чтобы «до урока» и «до перемены» менялись вовремя; без разрешения — неточный.
        val type = if (notifications) AlarmManager.RTC_WAKEUP else AlarmManager.RTC
        val at = triggerMs.coerceAtLeast(System.currentTimeMillis() + 1_000L)
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(type, at, pi)
        else am.setAndAllowWhileIdle(type, at, pi)
    }
}

class ScgoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { ScgoRefresh.run(context) } finally { pending.finish() }
        }
    }
}

/** Перезагрузка, обновление приложения, смена времени/часового пояса — пересчитать всё. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { ScgoRefresh.run(context) } finally { pending.finish() }
        }
    }
}
