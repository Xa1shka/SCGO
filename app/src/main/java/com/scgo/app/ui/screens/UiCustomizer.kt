package com.scgo.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.UiLayout
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.ScgoColors

/** Сдвигает видимый элемент на соседнее видимое место ([d] = -1 или 1). */
fun moved(saved: List<String>, defaults: List<String>, key: String, d: Int, locked: Set<String> = emptySet()): List<String> {
    val list = UiLayout.resolve(saved, defaults, locked).toMutableList()
    val from = list.indexOfFirst { it.first == key }
    var to = from + d
    while (to in list.indices && !list[to].second) to += d
    if (from >= 0 && to in list.indices) list.add(to, list.removeAt(from))
    return UiLayout.encode(list)
}

/** Убирает элемент с экрана или возвращает его. */
fun shown(saved: List<String>, defaults: List<String>, key: String, visible: Boolean, locked: Set<String> = emptySet()): List<String> =
    UiLayout.encode(UiLayout.resolve(saved, defaults, locked).map { if (it.first == key) key to visible else it })

@Composable
fun EditMenu(
    open: Boolean, back: String, forward: String, removable: Boolean,
    onDismiss: () -> Unit, onMove: (Int) -> Unit, onHide: () -> Unit,
) {
    DropdownMenu(expanded = open, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text(back) }, onClick = { onDismiss(); onMove(-1) })
        DropdownMenuItem(text = { Text(forward) }, onClick = { onDismiss(); onMove(1) })
        if (removable) DropdownMenuItem(text = { Text("Удалить") }, onClick = { onDismiss(); onHide() })
    }
}

/** Блок главной: в режиме кастомизации обведён рамкой, по зажатию открывается меню. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditableBlock(vm: ScgoViewModel, s: AppSettings, key: String, editing: Boolean, content: @Composable () -> Unit) {
    if (!editing) { content(); return }
    var menu by remember(key) { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().border(1.dp, ScgoColors.TextDim, shape)) {
        Column(Modifier.fillMaxWidth().padding(6.dp)) {
            Text(UiLayout.homeTitles[key].orEmpty(), color = ScgoColors.TextDim, fontSize = 11.sp)
            content()
        }
        // Слой поверх блока перехватывает нажатия, чтобы внутри ничего не сработало случайно.
        Box(Modifier.matchParentSize().combinedClickable(onClick = {}, onLongClick = { menu = true }))
        EditMenu(
            menu, "Выше", "Ниже", removable = true, onDismiss = { menu = false },
            onMove = { vm.setHomeLayout(moved(s.homeLayout, UiLayout.homeKeys, key, it)) },
            onHide = { vm.setHomeLayout(shown(s.homeLayout, UiLayout.homeKeys, key, false)) },
        )
    }
}

/** Маленькая панель режима: «+» возвращает удалённое, «Сброс» и «Готово». */
@Composable
fun EditBar(vm: ScgoViewModel, s: AppSettings) {
    var add by remember { mutableStateOf(false) }
    val blocks = UiLayout.resolve(s.homeLayout, UiLayout.homeKeys).filter { !it.second }.map { it.first }
    val tabs = UiLayout.resolve(s.tabLayout, UiLayout.tabKeys, UiLayout.lockedTabs).filter { !it.second }.map { it.first }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        Chip("Сброс") { vm.resetCustomUi(); vm.stopEditing() }
        Chip("Готово") { vm.stopEditing() }
        Box {
            Chip("+") { add = true }
            DropdownMenu(expanded = add, onDismissRequest = { add = false }) {
                if (blocks.isEmpty() && tabs.isEmpty()) DropdownMenuItem(text = { Text("Всё уже на экране") }, onClick = { add = false })
                blocks.forEach { k ->
                    DropdownMenuItem(text = { Text(UiLayout.homeTitles[k].orEmpty()) }, onClick = {
                        add = false; vm.setHomeLayout(shown(s.homeLayout, UiLayout.homeKeys, k, true))
                    })
                }
                tabs.forEach { k ->
                    DropdownMenuItem(text = { Text("Вкладка «${UiLayout.tabTitles[k]}»") }, onClick = {
                        add = false; vm.setTabLayout(shown(s.tabLayout, UiLayout.tabKeys, k, true, UiLayout.lockedTabs))
                    })
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    @OptIn(ExperimentalFoundationApi::class)
    Text(
        label, color = ScgoColors.TextPrimary, fontSize = 14.sp,
        modifier = Modifier.clip(CircleShape).background(ScgoColors.Surface2)
            .combinedClickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    )
}
