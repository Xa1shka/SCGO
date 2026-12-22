package com.scgo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.UiLayout
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.SectionTitle
import com.scgo.app.ui.theme.clickable

/**
 * Свой интерфейс (экспериментально): порядок и видимость вкладок и блоков главной, стартовая вкладка, скругление карточек.
 * Доступен только в режиме разработчика. Выключатель возвращает стандартный вид, ничего не стирая.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun UiCustomizerSection(vm: ScgoViewModel, s: AppSettings) {
    SectionTitle("Свой интерфейс · экспериментально")
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Включить свой интерфейс", color = ScgoColors.TextPrimary, fontSize = 15.sp)
                Text(
                    "Менять вкладки и блоки главной местами, скрывать лишнее. Выключите — вернётся стандартный вид.",
                    color = ScgoColors.TextDim, fontSize = 12.sp,
                )
            }
            Switch(
                checked = s.customUi, onCheckedChange = { vm.setCustomUi(it) },
                colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
            )
        }
        if (!s.customUi) return@GlassCard

        Gap(16.dp)
        Text("Вкладки внизу", color = ScgoColors.TextSecondary, fontSize = 13.sp)
        val tabs = UiLayout.resolve(s.tabLayout, UiLayout.tabKeys, UiLayout.lockedTabs)
        ReorderList(
            items = tabs, titles = UiLayout.tabTitles, locked = UiLayout.lockedTabs,
            onChange = { vm.setTabLayout(UiLayout.encode(it)) },
        )

        Gap(16.dp)
        Text("Открывать приложение на вкладке", color = ScgoColors.TextSecondary, fontSize = 13.sp)
        Gap(8.dp)
        val shown = tabs.filter { it.second }.map { it.first }
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shown.forEach { k ->
                val on = (s.startTab.takeIf { it in shown } ?: shown.first()) == k
                Text(
                    UiLayout.tabTitles[k].orEmpty(), fontSize = 13.sp, color = if (on) Color.Black else ScgoColors.TextPrimary,
                    modifier = Modifier.clip(CircleShape).background(if (on) Color.White else ScgoColors.Surface2)
                        .clickable(shape = CircleShape) { vm.setStartTab(k) }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        Gap(16.dp)
        Text("Блоки на главной", color = ScgoColors.TextSecondary, fontSize = 13.sp)
        ReorderList(
            items = UiLayout.resolve(s.homeLayout, UiLayout.homeKeys), titles = UiLayout.homeTitles, locked = emptySet(),
            onChange = { vm.setHomeLayout(UiLayout.encode(it)) },
        )

        Gap(16.dp)
        Text("Скругление карточек: ${s.cardCorner} dp", color = ScgoColors.TextSecondary, fontSize = 13.sp)
        Slider(
            value = s.cardCorner.toFloat(), onValueChange = { vm.setCardCorner(it.toInt()) }, valueRange = 8f..44f,
            colors = SliderDefaults.colors(thumbColor = ScgoColors.Cyan, activeTrackColor = ScgoColors.Violet),
        )

        Gap(8.dp)
        GhostButton("Сбросить расположение и вид", Modifier.fillMaxWidth(), color = ScgoColors.Danger) { vm.resetCustomUi() }
    }
}

/** Список с кнопками «выше» и «ниже» и выключателем видимости. */
@Composable
private fun ReorderList(
    items: List<Pair<String, Boolean>>,
    titles: Map<String, String>,
    locked: Set<String>,
    onChange: (List<Pair<String, Boolean>>) -> Unit,
) {
    items.forEachIndexed { i, (key, visible) ->
        Gap(8.dp)
        Row(
            Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(ScgoColors.Surface2)
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                titles[key] ?: key, modifier = Modifier.weight(1f),
                color = if (visible) ScgoColors.TextPrimary else ScgoColors.TextDim, fontSize = 15.sp,
            )
            MoveButton("↑", i > 0) { onChange(items.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) }
            MoveButton("↓", i < items.lastIndex) { onChange(items.toMutableList().also { it.add(i + 1, it.removeAt(i)) }) }
            Switch(
                checked = visible, enabled = key !in locked,
                onCheckedChange = { v -> onChange(items.toMutableList().also { it[i] = key to v }) },
                colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun MoveButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        label, fontSize = 20.sp, color = if (enabled) ScgoColors.TextPrimary else ScgoColors.TextDim.copy(alpha = 0.4f),
        modifier = Modifier.size(40.dp).clip(CircleShape).clickable(shape = CircleShape) { if (enabled) onClick() }.padding(top = 5.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}
