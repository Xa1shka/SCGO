package com.scgo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.AppSettings
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors

/** Короткая инструкция; редактирование происходит прямо на главной и в нижней навигации. */
@Composable
fun UiCustomizerScreen(vm: ScgoViewModel, s: AppSettings, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад", tint = ScgoColors.TextPrimary)
            }
            Spacer(Modifier.width(8.dp))
            Text("Мой интерфейс", color = ScgoColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Режим редактирования", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        if (s.customUi) "Удерживай элементы прямо на экране" else "Включи, чтобы изменять расположение",
                        color = ScgoColors.TextDim, fontSize = 12.sp,
                    )
                }
                Switch(
                    checked = s.customUi,
                    onCheckedChange = vm::setCustomUi,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = ScgoColors.TextSecondary,
                        checkedThumbColor = ScgoColors.Bg0,
                        uncheckedTrackColor = ScgoColors.Surface2,
                        uncheckedThumbColor = ScgoColors.TextSecondary,
                    ),
                )
            }
        }

        Text("Как это работает", color = ScgoColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        GlassCard(Modifier.fillMaxWidth()) {
            InstructionRow("01", Icons.Rounded.TouchApp, "Зажми и потяни", "Удерживай блок или вкладку и сразу веди пальцем в новое место. Элемент мягко покачивается, пока включено редактирование.")
            Gap(18.dp)
            InstructionRow("02", Icons.Rounded.DeleteOutline, "Чтобы удалить", "Удержи тот же элемент ещё раз, но не двигай палец. Он исчезнет без всплывающего меню.")
            Gap(18.dp)
            InstructionRow("03", Icons.Rounded.DragHandle, "Верни элемент", "Нажми «+» рядом с нижней панелью и выбери, что вернуть.")
        }

        Text(
            "Порядок сохраняется автоматически. Кнопка «Готово» завершает редактирование. Исходное расположение можно восстановить сбросом.",
            color = ScgoColors.TextDim, fontSize = 13.sp, lineHeight = 19.sp,
        )
        GhostButton("Сбросить расположение", Modifier.fillMaxWidth()) { vm.resetCustomUi() }
    }
}

@Composable
private fun InstructionRow(number: String, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.Top) {
        Text(number, color = ScgoColors.TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
        Icon(icon, contentDescription = null, tint = ScgoColors.TextSecondary, modifier = Modifier.size(21.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = ScgoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = ScgoColors.TextDim, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
