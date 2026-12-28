package com.scgo.app.ui.screens

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import android.content.Context
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.AppSettings
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.widgets.AiWidgetReceiver
import com.scgo.app.widgets.CountdownWidgetReceiver
import com.scgo.app.widgets.LiveWidgetReceiver
import com.scgo.app.widgets.NextLessonWidgetReceiver
import com.scgo.app.widgets.ProgressWidgetReceiver
import com.scgo.app.widgets.ScheduleWidgetReceiver

private class WInfo(val title: String, val desc: String, val receiver: Class<*>)

private val infos = listOf(
    WInfo("tik Live", "Текущий предмет, номер урока, кабинет, время до звонка и следующий предмет.", LiveWidgetReceiver::class.java),
    WInfo("Next Lesson", "Следующий предмет, время начала, кабинет и сколько осталось до него.", NextLessonWidgetReceiver::class.java),
    WInfo("Schedule", "Расписание на сегодня; текущий урок подсвечен.", ScheduleWidgetReceiver::class.java),
    WInfo("Countdown", "Крупный обратный отсчёт до ближайшего звонка.", CountdownWidgetReceiver::class.java),
    WInfo("Daily Progress", "Прогресс учебного дня, пройденные и оставшиеся уроки.", ProgressWidgetReceiver::class.java),
    WInfo("AI", "Быстрый вопрос локальному ИИ, кнопки «Фото», «Объясни», «Проверь» и последний ответ. Работает без интернета.", AiWidgetReceiver::class.java),
)

@Composable
fun WidgetsScreen(s: AppSettings) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Виджеты", color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel)
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Как это работает", color = ScgoColors.Cyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Gap(4.dp)
            Text(
                "Виджеты прозрачные, изменяют размер и обновляются при смене урока/перемены, после синхронизации, перезагрузки и смены времени. " +
                    "Во время уроков минуты до звонка освежаются примерно раз в 5 минут — секундный таймер есть только внутри приложения и в «живом» уведомлении (Опции → Уведомления): так не тратится батарея.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp,
            )
        }
        var tapped by remember { mutableStateOf<String?>(null) }
        val view = LocalView.current
        val scope = rememberCoroutineScope()
        var ask by remember { mutableStateOf(false) }
        if (ask) AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text("Нужно разрешение") },
            text = { Text("Телефон не показал окно добавления. Проверьте разрешение «Ярлыки на рабочем столе». Если оно уже включено, добавьте вручную: сведите два пальца на рабочем столе или удерживайте пустое место → Виджеты → tik.") },
            confirmButton = { TextButton(onClick = { ask = false; openShortcutPermission(ctx) }) { Text("Разрешить") } },
            dismissButton = {
                TextButton(onClick = {
                    ask = false
                    ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("На рабочий стол") }
            },
        )
        infos.forEach { w ->
            GlassCard(Modifier.fillMaxWidth()) {
                Text(w.title, color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Gap(4.dp)
                Text(w.desc, color = ScgoColors.TextSecondary, fontSize = 13.sp)
                Gap(10.dp)
                GhostButton("Добавить на рабочий стол", Modifier.fillMaxWidth()) {
                    val m = AppWidgetManager.getInstance(ctx)
                    val sent = m.isRequestPinAppWidgetSupported &&
                        m.requestPinAppWidget(ComponentName(ctx, w.receiver), null, null)
                    // Системное окно забирает фокус. Если фокус остался у нас, запрос проигнорирован.
                    scope.launch { delay(1200); if (!sent || view.hasWindowFocus()) ask = true }
                    // Некоторые лаунчеры (vivo, Xiaomi) молча игнорируют запрос, поэтому подсказка нужна всегда.
                    tapped = w.title
                }
                if (tapped == w.title) {
                    Gap(10.dp)
                    Text(
                        "Если добавить не получается: удерживайте пустое место рабочего стола → Виджеты → tik.",
                        color = ScgoColors.TextSecondary, fontSize = 13.sp,
                    )
                }
            }
        }
        Gap(8.dp)
    }
}

/** Страница разрешения на ярлыки у vivo и Xiaomi; на остальных — настройки приложения. */
private fun openShortcutPermission(ctx: Context) {
    val pkg = ctx.packageName
    val tries = listOf(
        Intent("permission.intent.action.softPermissionDetail")
            .setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity")
            .putExtra("packagename", pkg),
        Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", pkg),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
    )
    tries.firstOrNull { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
}
