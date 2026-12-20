package com.scgo.app.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    WInfo("SCGO Live", "Текущий предмет, номер урока, кабинет, время до звонка и следующий предмет.", LiveWidgetReceiver::class.java),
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
                    "Во время уроков минуты до звонка освежаются примерно раз в 5 минут — секундный таймер есть только внутри приложения и в «живом» уведомлении (Настройки → Уведомления): так не тратится батарея.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp,
            )
        }
        infos.forEach { w ->
            GlassCard(Modifier.fillMaxWidth()) {
                Text(w.title, color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Gap(4.dp)
                Text(w.desc, color = ScgoColors.TextSecondary, fontSize = 13.sp)
                Gap(10.dp)
                GhostButton("Добавить на рабочий стол", Modifier.fillMaxWidth()) {
                    val m = AppWidgetManager.getInstance(ctx)
                    if (m.isRequestPinAppWidgetSupported) {
                        m.requestPinAppWidget(ComponentName(ctx, w.receiver), null, null)
                    } else {
                        Toast.makeText(ctx, "Лаунчер не поддерживает быстрое добавление: удерживайте рабочий стол → Виджеты → SCGO", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        Gap(8.dp)
    }
}
