package com.scgo.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import com.scgo.app.ui.theme.UiEdit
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.UiLayout
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.glass
import com.scgo.app.ui.theme.subjectColor
import com.scgo.app.domain.DayPhase
import com.scgo.app.domain.dateLong
import com.scgo.app.domain.fmtSec
import com.scgo.app.domain.weekdayName
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoFonts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

/** Убирает элемент с экрана или возвращает его. */
fun shown(saved: List<String>, defaults: List<String>, key: String, visible: Boolean, locked: Set<String> = emptySet()): List<String> =
    UiLayout.encode(UiLayout.resolve(saved, defaults, locked).map { if (it.first == key) key to visible else it })

/** Перетаскивание как на рабочем столе Android: зажать, перенести; увести вверх — удалить. */
@Composable
fun DragList(
    keys: List<String>, horizontal: Boolean, step: Dp, locked: Set<String>,
    onCommit: (List<String>) -> Unit, onDelete: (String) -> Unit, item: @Composable (String) -> Unit,
) {
    var order by remember(keys) { mutableStateOf(keys) }
    var drag by remember(keys) { mutableStateOf<String?>(null) }
    var off by remember(keys) { mutableStateOf(Offset.Zero) }
    val px = with(LocalDensity.current) { step.toPx() }
    val haptic = LocalHapticFeedback.current
    fun from() = order.indexOf(drag)
    fun to() = (from() + ((if (horizontal) off.x else off.y) / px).roundToInt()).coerceIn(0, order.lastIndex)
    fun armed(): Boolean {
        val k = drag ?: return false
        return k !in locked && if (horizontal) off.y < -px else from() * px + off.y < -px * 0.6f
    }
    val wobble by rememberInfiniteTransition(label = "w").animateFloat(
        -0.7f, 0.7f, infiniteRepeatable(tween(170), RepeatMode.Reverse), label = "a",
    )
    Column {
        val zone by animateFloatAsState(if (drag != null && drag !in locked) 1f else 0f, label = "zone")
        if (!horizontal || drag != null) Box(
            Modifier.fillMaxWidth().height(44.dp).graphicsLayer { alpha = zone }.clip(CircleShape)
                .background(Color.White.copy(alpha = if (armed()) 0.95f else 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Text("✕  Удалить", color = if (armed()) Color.Black else Color.White, fontSize = 14.sp) }
        Box(if (horizontal) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().height(step * order.size)) {
            keys.forEach { k ->
                key(k) {
                    val i = order.indexOf(k)
                    val held = drag == k
                    var slot = i
                    if (drag != null && !held) {
                        if (i > from() && i <= to()) slot--
                        if (i < from() && i >= to()) slot++
                    }
                    val main = if (held) i * px + (if (horizontal) off.x else off.y) else slot * px
                    val pos by animateFloatAsState(main, if (held) snap() else spring(dampingRatio = 0.7f, stiffness = 400f), label = "pos")
                    val lift by animateFloatAsState(if (held) 1.08f else 1f, label = "lift")
                    Box(
                        Modifier.zIndex(if (held) 1f else 0f)
                            .offset {
                                if (horizontal) IntOffset(pos.roundToInt(), if (held) off.y.roundToInt() else 0)
                                else IntOffset(if (held) off.x.roundToInt() else 0, pos.roundToInt())
                            }
                            .graphicsLayer { scaleX = lift; scaleY = lift; rotationZ = if (held) 0f else wobble }
                            .pointerInput(k, keys) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { drag = k; off = Offset.Zero; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                    onDrag = { change, d -> change.consume(); off += d },
                                    onDragCancel = { drag = null; off = Offset.Zero },
                                    onDragEnd = {
                                        if (armed()) onDelete(k) else {
                                            val next = order.toMutableList().also { l -> l.add(to(), l.removeAt(from())) }
                                            order = next; onCommit(next)
                                        }
                                        drag = null; off = Offset.Zero
                                    },
                                )
                            },
                    ) { item(k) }
                }
            }
        }
    }
}

/** Что красим сейчас и включён ли режим правки (нужно расписанию). */
object ColorPick {
    var subject by mutableStateOf<String?>(null)
    var editing by mutableStateOf(false)
}

@Composable
fun EditBlocks(vm: ScgoViewModel, s: AppSettings, block: @Composable (String) -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val week by vm.weekLessons.collectAsStateWithLifecycle()
    val lesson = when (val p = snap.phase) {
        is DayPhase.BeforeSchool -> p.first.subject
        is DayPhase.InLesson -> p.current.subject
        is DayPhase.Break -> p.next.subject
        else -> null
    }
    EditableBlocks(s.homeLayout, UiLayout.homeKeys, UiLayout.homeTitles, { vm.setHomeLayout(it) },
        { k -> when (k) {
            "PHASE" -> listOfNotNull(lesson)
            "SUBJECTS" -> week.flatten().map { it.subject.trim() }.distinct()
            else -> emptyList()
        } }, block)
}

/** Режим правки: настоящие блоки. Зажать и перенести — порядок; зажать и отпустить — меню. */
@Composable
fun EditableBlocks(
    saved: List<String>, defaults: List<String>, titles: Map<String, String>,
    onSave: (List<String>) -> Unit, subjects: (String) -> List<String>, block: @Composable (String) -> Unit,
) {
    val keys = UiLayout.visible(saved, defaults)
    var menu by remember { mutableStateOf<String?>(null) }
    val slop = with(LocalDensity.current) { 12.dp.toPx() }
    var order by remember(keys) { mutableStateOf(keys) }
    var drag by remember(keys) { mutableStateOf<String?>(null) }
    var off by remember(keys) { mutableStateOf(0f) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val gap = with(LocalDensity.current) { 14.dp.toPx() }
    val haptic = LocalHapticFeedback.current

    fun height(k: String) = (heights[k] ?: 0).toFloat()
    fun top(k: String) = order.take(order.indexOf(k)).sumOf { (height(it) + gap).toDouble() }.toFloat()
    fun target(): Int {
        val d = drag ?: return 0
        val center = top(d) + height(d) / 2 + off
        return order.count { it != d && top(it) + height(it) / 2 < center }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        order.forEach { k ->
            key(k) {
                val held = drag == k
                val i = order.indexOf(k)
                val from = order.indexOf(drag)
                val to = target()
                val shift = when {
                    drag == null || held -> 0f
                    i > from && i <= to -> -(height(drag!!) + gap)
                    i < from && i >= to -> height(drag!!) + gap
                    else -> 0f
                }
                val moved by animateFloatAsState(shift, if (drag == null) snap() else spring(stiffness = 400f), label = "shift")
                Box(
                    Modifier.fillMaxWidth().zIndex(if (held) 1f else 0f)
                        .onSizeChanged { heights[k] = it.height }
                        .graphicsLayer {
                            translationY = if (held) off else moved
                            val lift = if (held) 1.03f else 1f
                            scaleX = lift; scaleY = lift
                        },
                ) {
                    var empty by remember { mutableStateOf(false) }
                    Column(
                        Modifier.fillMaxWidth().onSizeChanged { empty = it.height == 0 },
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) { block(k) }
                    // Пустой блок (например, дневник не подключён) всё равно можно двигать.
                    if (empty) Box(
                        Modifier.fillMaxWidth().height(64.dp).glass(RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text(titles[k].orEmpty(), color = ScgoColors.TextDim, fontSize = 14.sp) }
                    // Прозрачный слой сверху: ловит перетаскивание и не даёт нажимать кнопки внутри блока.
                    Box(
                        Modifier.matchParentSize().pointerInput(k) { detectTapGestures { menu = k } }.pointerInput(k, keys) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { drag = k; off = 0f; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDrag = { change, d -> change.consume(); off += d.y },
                                onDragCancel = { drag = null; off = 0f },
                                onDragEnd = {
                                    // Зажал и отпустил на месте — меню; перенёс — новый порядок.
                                    if (kotlin.math.abs(off) < slop) { menu = k; drag = null; off = 0f }
                                    else {
                                        val next = order.toMutableList()
                                        next.remove(k); next.add(target(), k)
                                        drag = null; off = 0f; order = next
                                        onSave(next + saved.filter { it.startsWith("!") })
                                    }
                                },
                            )
                        },
                    )
                    DropdownMenu(expanded = menu == k, onDismissRequest = { menu = null }) {
                        subjects(k).forEach { name ->
                            DropdownMenuItem(text = { Text("Цвет: $name", color = subjectColor(name)) }, onClick = { menu = null; ColorPick.subject = name })
                        }
                        DropdownMenuItem(text = { Text("Цвет карточек") }, onClick = { menu = null; UiEdit.pick = "card:HOME" to "Цвет карточек" })
                        DropdownMenuItem(text = { Text("Цвет кнопок") }, onClick = { menu = null; UiEdit.pick = "el:HOME" to "Цвет кнопок" })
                        DropdownMenuItem(text = { Text("Удалить") }, onClick = { menu = null; onSave(shown(saved, defaults, k, false)) })
                    }
                }
            }
        }
    }
}

/** Ровный круг: ширина и высота заданы явно и не зависят от текста. */
@Composable
private fun RoundButton(label: String, modifier: Modifier = Modifier, size: Dp = 40.dp, onClick: () -> Unit) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color.Black).glass(CircleShape, bright = true).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = ScgoColors.TextPrimary, fontSize = 14.sp) }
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
        Text("Нажмите: цвет\nУдерживайте: действие", Modifier.weight(1f), color = ScgoColors.TextDim, fontSize = 11.sp)
        Chip("Сброс") { vm.resetCustomUi(); vm.stopEditing() }
        Chip("Готово") { vm.stopEditing() }
        Box {
            RoundButton("+") { add = true }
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
        modifier = Modifier.clip(CircleShape).glass(CircleShape, bright = true)
            .combinedClickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    )
}
