package com.scgo.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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

/** Полноэкранный редактор. Открывается из меню режима разработчика, а не из обычных настроек. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun UiCustomizerScreen(vm: ScgoViewModel, s: AppSettings, onBack: () -> Unit) {
    val tabs = UiLayout.resolve(s.tabLayout, UiLayout.tabKeys, UiLayout.lockedTabs)
    val home = UiLayout.resolve(s.homeLayout, UiLayout.homeKeys)
    val tabVisible = tabs.filter { it.second }.map { it.first }
    var selectedGroup by rememberSaveable { mutableStateOf("") }
    var selectedKey by rememberSaveable { mutableStateOf("") }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var addGroup by rememberSaveable { mutableStateOf("HOME") }

    val currentItems = when (selectedGroup) {
        "TABS" -> tabs
        "HOME" -> home
        else -> emptyList()
    }
    val currentTitles = if (selectedGroup == "TABS") UiLayout.tabTitles else UiLayout.homeTitles
    val selectedIndex = currentItems.indexOfFirst { it.first == selectedKey }
    val selectedVisible = currentItems.getOrNull(selectedIndex)?.second == true
    val selectedLocked = selectedGroup == "TABS" && selectedKey in UiLayout.lockedTabs

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад", tint = ScgoColors.TextPrimary)
                }
                Spacer(Modifier.width(6.dp))
                Text("Своя кастомизация", color = ScgoColors.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Включить свой интерфейс", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text("Свой порядок вкладок и блоков на главной", color = ScgoColors.TextDim, fontSize = 12.sp)
                    }
                    Switch(
                        checked = s.customUi,
                        onCheckedChange = { vm.setCustomUi(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
                    )
                }
            }

            if (!s.customUi) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Редактор выключен", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("Включите свой интерфейс, чтобы удержанием менять порядок элементов, скрывать их и возвращать через кнопку +.", color = ScgoColors.TextDim, fontSize = 13.sp)
                }
            } else {
                Text("Удерживайте элемент, чтобы переместить его или убрать с экрана. Скрытые элементы можно вернуть кнопкой +.", color = ScgoColors.TextDim, fontSize = 13.sp, lineHeight = 18.sp)

                SectionTitle("Нижнее меню")
                GlassCard(Modifier.fillMaxWidth()) {
                    tabs.forEach { (key, visible) ->
                        LayoutElementRow(
                            title = UiLayout.tabTitles[key] ?: key,
                            visible = visible,
                            locked = key in UiLayout.lockedTabs,
                            onLongPress = { selectedGroup = "TABS"; selectedKey = key },
                        )
                    }
                }

                SectionTitle("Блоки на главной")
                GlassCard(Modifier.fillMaxWidth()) {
                    home.forEach { (key, visible) ->
                        LayoutElementRow(
                            title = UiLayout.homeTitles[key] ?: key,
                            visible = visible,
                            locked = false,
                            onLongPress = { selectedGroup = "HOME"; selectedKey = key },
                        )
                    }
                }

                SectionTitle("Стартовый экран")
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("На какой вкладке открывать SCGO", color = ScgoColors.TextSecondary, fontSize = 13.sp)
                    Gap(10.dp)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tabVisible.forEach { key ->
                            val on = (s.startTab.takeIf { it in tabVisible } ?: tabVisible.firstOrNull()) == key
                            Text(
                                UiLayout.tabTitles[key].orEmpty(), fontSize = 12.sp,
                                color = if (on) ScgoColors.TextPrimary else ScgoColors.TextSecondary,
                                modifier = Modifier.clip(CircleShape)
                                    .background(if (on) Brush.linearGradient(listOf(ScgoColors.AccentPurple.copy(alpha = 0.22f), ScgoColors.AccentBlue.copy(alpha = 0.18f))) else Brush.linearGradient(listOf(ScgoColors.Surface2, ScgoColors.Surface2)))
                                    .border(0.8.dp, Brush.linearGradient(listOf(ScgoColors.AccentPurple.copy(alpha = if (on) 0.85f else 0.35f), ScgoColors.AccentBlue.copy(alpha = if (on) 0.85f else 0.35f))), CircleShape)
                                    .clickable(shape = CircleShape) { vm.setStartTab(key) }
                                    .padding(horizontal = 13.dp, vertical = 9.dp),
                            )
                        }
                    }
                }

                SectionTitle("Форма карточек")
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Скругление: ${s.cardCorner} dp", color = ScgoColors.TextSecondary, fontSize = 13.sp)
                    Slider(
                        value = s.cardCorner.toFloat(),
                        onValueChange = { vm.setCardCorner(it.toInt()) },
                        valueRange = 8f..44f,
                        colors = SliderDefaults.colors(thumbColor = ScgoColors.AccentBlue, activeTrackColor = ScgoColors.Violet),
                    )
                }

                SubjectColorsSection(vm, s)

                GhostButton("Сбросить расположение", Modifier.fillMaxWidth()) { vm.resetCustomUi() }
            }
            Gap(10.dp)
        }

        if (s.customUi) {
            FloatingActionButton(
                onClick = { addGroup = "HOME"; showAdd = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(54.dp),
                containerColor = ScgoColors.Surface2,
                contentColor = ScgoColors.TextPrimary,
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Добавить элемент", tint = ScgoColors.AccentBlue)
            }
        }
    }

    if (selectedKey.isNotEmpty() && selectedIndex >= 0) {
        AlertDialog(
            onDismissRequest = { selectedKey = "" },
            title = { Text(currentTitles[selectedKey] ?: selectedKey, color = ScgoColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Настройте положение этого элемента.", color = ScgoColors.TextDim, fontSize = 13.sp)
                    EditorAction("Переместить выше", selectedIndex > 0) {
                        val list = currentItems.toMutableList()
                        list.add(selectedIndex - 1, list.removeAt(selectedIndex))
                        if (selectedGroup == "TABS") vm.setTabLayout(UiLayout.encode(list)) else vm.setHomeLayout(UiLayout.encode(list))
                        selectedKey = ""
                    }
                    EditorAction("Переместить ниже", selectedIndex < currentItems.lastIndex) {
                        val list = currentItems.toMutableList()
                        list.add(selectedIndex + 1, list.removeAt(selectedIndex))
                        if (selectedGroup == "TABS") vm.setTabLayout(UiLayout.encode(list)) else vm.setHomeLayout(UiLayout.encode(list))
                        selectedKey = ""
                    }
                    if (!selectedLocked && selectedVisible) {
                        EditorAction("Убрать с экрана", true) {
                            val list = currentItems.toMutableList()
                            list[selectedIndex] = list[selectedIndex].first to false
                            if (selectedGroup == "TABS") vm.setTabLayout(UiLayout.encode(list)) else vm.setHomeLayout(UiLayout.encode(list))
                            selectedKey = ""
                        }
                    }
                    if (!selectedVisible) {
                        EditorAction("Вернуть на экран", true) {
                            val list = currentItems.toMutableList()
                            list[selectedIndex] = list[selectedIndex].first to true
                            if (selectedGroup == "TABS") vm.setTabLayout(UiLayout.encode(list)) else vm.setHomeLayout(UiLayout.encode(list))
                            selectedKey = ""
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedKey = "" }) { Text("Готово", color = ScgoColors.AccentBlue) } },
            containerColor = ScgoColors.Surface,
        )
    }

    if (showAdd) {
        val addItems = if (addGroup == "TABS") tabs else home
        val hidden = addItems.filterNot { it.second }
        val labels = if (addGroup == "TABS") UiLayout.tabTitles else UiLayout.homeTitles
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Добавить элемент", color = ScgoColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AddGroupChip("Главная", addGroup == "HOME") { addGroup = "HOME" }
                        AddGroupChip("Меню", addGroup == "TABS") { addGroup = "TABS" }
                    }
                    if (hidden.isEmpty()) {
                        Text("Все элементы этого раздела уже добавлены.", color = ScgoColors.TextDim, fontSize = 13.sp)
                    } else {
                        hidden.forEach { (key, _) ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(ScgoColors.Surface2)
                                    .clickable(shape = RoundedCornerShape(14.dp)) {
                                        val list = addItems.toMutableList()
                                        val i = list.indexOfFirst { it.first == key }
                                        if (i >= 0) list[i] = key to true
                                        if (addGroup == "TABS") vm.setTabLayout(UiLayout.encode(list)) else vm.setHomeLayout(UiLayout.encode(list))
                                        showAdd = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(labels[key] ?: key, color = ScgoColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 14.sp)
                                Icon(Icons.Rounded.Add, contentDescription = "Добавить", tint = ScgoColors.AccentBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAdd = false }) { Text("Закрыть", color = ScgoColors.AccentBlue) } },
            containerColor = ScgoColors.Surface,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LayoutElementRow(title: String, visible: Boolean, locked: Boolean, onLongPress: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp))
            .background(if (visible) ScgoColors.Surface2 else ScgoColors.Bg1)
            .border(0.7.dp, if (visible) ScgoColors.Divider else ScgoColors.Divider.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), color = if (visible) ScgoColors.TextPrimary else ScgoColors.TextDim, fontSize = 14.sp)
        Text(
            when { locked -> "Закреплён"; visible -> "Удержать"; else -> "Скрыт" },
            color = if (visible) ScgoColors.AccentBlue else ScgoColors.TextDim,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun EditorAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(text, color = if (enabled) ScgoColors.TextPrimary else ScgoColors.TextDim)
    }
}

@Composable
private fun AddGroupChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text, color = if (selected) ScgoColors.TextPrimary else ScgoColors.TextSecondary, fontSize = 12.sp,
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) ScgoColors.Selected else ScgoColors.Surface2)
            .clickable(shape = CircleShape, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    )
}
