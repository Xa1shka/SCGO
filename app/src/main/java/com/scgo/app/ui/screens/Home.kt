package com.scgo.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.DayPhase
import com.scgo.app.domain.DaySnapshot
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.Source
import com.scgo.app.domain.UiLayout
import com.scgo.app.domain.dateLong
import com.scgo.app.domain.fmtHm
import com.scgo.app.domain.lessonNo
import com.scgo.app.domain.fmtSec
import com.scgo.app.domain.weekdayName
import com.scgo.app.domain.visibleHomeBlocks
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.CountdownRing
import com.scgo.app.ui.theme.ChimesCard
import com.scgo.app.ui.theme.isNewYearSeason
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ProgressBar
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoLayout
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.SectionTitle
import java.time.LocalDate

private val Tnum = TextStyle(fontFeatureSettings = "tnum")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: ScgoViewModel, settings: AppSettings) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val todayList by vm.todayLessons.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val festive = settings.newYearOn && isNewYearSeason(today)

    val defaultLayout = if (settings.customUi) {
        UiLayout.resolve(settings.homeLayout, UiLayout.homeKeys)
    } else {
        UiLayout.homeKeys.map { it to true }
    }
    var layoutItems by remember(settings.customUi, settings.homeLayout) { mutableStateOf(defaultLayout) }
    var editMode by remember { mutableStateOf(false) }
    var draggingBlock by remember { mutableStateOf<String?>(null) }
    var dragPointerY by remember { mutableFloatStateOf(0f) }
    val itemBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val latestItems by rememberUpdatedState(layoutItems)
    val latestEditMode by rememberUpdatedState(editMode)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (settings.customUi && editMode) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(ScgoColors.Surface.copy(alpha = 0.9f))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Перетаскивай блоки. Удержи ещё раз без движения, чтобы удалить.",
                    color = ScgoColors.TextSecondary, fontSize = 11.sp,
                    lineHeight = 15.sp, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { editMode = false }) {
                    Text("Готово", color = ScgoColors.TextPrimary, fontSize = 12.sp)
                }
            }
        }

        layoutItems.filter { it.second }.forEach { (block, _) ->
            val isDragging = draggingBlock == block
            val transition = rememberInfiniteTransition(label = "home-reorder-$block")
            val wiggle by transition.animateFloat(
                initialValue = -0.55f,
                targetValue = 0.55f,
                animationSpec = infiniteRepeatable(
                    animation = tween(115),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "home-wiggle-$block",
            )

            val reorderGesture = if (settings.customUi) {
                Modifier.pointerInput(block) {
                    var wasEditing = false
                    var moved = false
                    detectDragGesturesAfterLongPress(
                        onDragStart = { start ->
                            wasEditing = latestEditMode
                            moved = false
                            if (!wasEditing) editMode = true
                            draggingBlock = block
                            dragPointerY = (itemBounds[block]?.first ?: 0f) + start.y
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            if (kotlin.math.abs(amount.y) > 0.5f) moved = true
                            dragPointerY += amount.y

                            val currentVisible = latestItems.filter { it.second }
                            val from = currentVisible.indexOfFirst { it.first == block }
                            if (from >= 0 && currentVisible.size > 1) {
                                val target = currentVisible.filterNot { it.first == block }
                                    .firstOrNull { (key, _) ->
                                        val bounds = itemBounds[key]
                                        bounds != null && dragPointerY < bounds.first + bounds.second / 2f
                                    }
                                val to = if (target == null) currentVisible.lastIndex
                                else currentVisible.indexOfFirst { it.first == target.first }
                                if (to >= 0 && to != from) {
                                    val visible = currentVisible.toMutableList()
                                    val item = visible.removeAt(from)
                                    visible.add(to, item)
                                    layoutItems = visible + latestItems.filterNot { it.second }
                                }
                            }
                        },
                        onDragEnd = {
                            val current = latestItems
                            if (wasEditing && !moved) {
                                val hidden = current.map { if (it.first == block) it.first to false else it }
                                layoutItems = hidden
                                vm.setHomeLayout(UiLayout.encode(hidden))
                                editMode = true
                            } else if (moved) {
                                vm.setHomeLayout(UiLayout.encode(current))
                            }
                            draggingBlock = null
                        },
                        onDragCancel = {
                            draggingBlock = null
                        },
                    )
                }
            } else Modifier

            Box(
                Modifier.fillMaxWidth()
                    .onGloballyPositioned {
                        itemBounds[block] = it.positionInRoot().y to it.size.height.toFloat()
                    }
                    .graphicsLayer {
                        val bounds = itemBounds[block]
                        if (isDragging && bounds != null) {
                            translationY = dragPointerY - bounds.first - bounds.second / 2f
                            scaleX = 1.025f
                            scaleY = 1.025f
                            shadowElevation = 12.dp.toPx()
                            rotationZ = wiggle * 1.8f
                        } else {
                            translationY = 0f
                            scaleX = 1f
                            scaleY = 1f
                            shadowElevation = 0f
                            rotationZ = if (settings.customUi && editMode) wiggle else 0f
                        }
                    }
                    .then(reorderGesture),
            ) {
                when (block) {
                    "HEADER" -> Header(today)
                    "CHIMES" -> if (festive) ChimesCard(now)
                    "PHASE" -> PhaseBlock(settings, snap, todayList)
                    "DAY" -> if (snap.total > 0) DayCard(snap)
                    "EXTRAS" -> if (settings.source != Source.NONE) HomeExtras(vm, snap, today)
                }
            }
        }
        Gap(8.dp)
    }
}

@Composable
private fun PhaseBlock(settings: AppSettings, snap: DaySnapshot, todayList: List<Lesson>) {
    when (val p = snap.phase) {
            is DayPhase.NoLessons -> InfoCard(
                "Сегодня уроков нет",
                if (settings.source == Source.CUSTOM) "Добавьте уроки в разделе «Уроки»." else "Отдыхайте или обновите расписание в настройках.",
            )
            is DayPhase.BeforeSchool -> Hero(
                status = "До начала уроков",
                range = lessonRange(p.first),
                title = p.first.subject, subtitle = lessonMeta(p.first),
                caption = "до первого урока", secLeft = p.secLeft,
                progress = 1f - (p.secLeft / 3600f).coerceIn(0f, 1f),
                footer = "Первый урок в ${fmtHm(p.first.startMin)}",
            )
            is DayPhase.InLesson -> {
                Hero(
                    status = "Урок ${lessonNo(p.current, todayList)}",
                    range = lessonRange(p.current),
                    title = p.current.subject, subtitle = lessonMeta(p.current),
                    caption = "до звонка", secLeft = p.secLeft, progress = p.progress,
                    footer = "Закончится в ${fmtHm(p.current.endMin)}",
                )
                if (p.next != null) NextCard("Следующий урок", p.next, p.secToNext)
                else InfoCard("Это последний урок", "После звонка учебный день завершён.")
            }
            is DayPhase.Break -> Hero(
                status = "Перемена",
                range = lessonRange(p.next),
                title = p.next.subject, subtitle = lessonMeta(p.next),
                caption = "до начала урока ${lessonNo(p.next, todayList)}", secLeft = p.secLeft, progress = p.progress,
                footer = "Следующий урок начнётся в ${fmtHm(p.next.startMin)}",
            )
            is DayPhase.Finished -> FinishedCard(snap)
        }
}

@Composable
private fun Header(today: LocalDate) {
    Column(Modifier.fillMaxWidth().padding(top = 9.dp)) {
        Text(
            weekdayName(today).replaceFirstChar { it.uppercase() }, color = ScgoColors.TextPrimary,
            fontSize = 28.sp, fontWeight = FontWeight.SemiBold, lineHeight = 34.sp,
        )
        Text(dateLong(today), color = ScgoColors.TextSecondary, fontSize = 14.sp)
    }
}

private fun lessonRange(l: Lesson) = "${fmtHm(l.startMin)} – ${fmtHm(l.endMin)}"

private fun lessonMeta(l: Lesson): String =
    listOfNotNull(
        l.room.takeIf { it.isNotBlank() }?.let { "каб. $it" },
        l.teacher.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

@Composable
private fun Hero(
    status: String, range: String, title: String, subtitle: String,
    caption: String, secLeft: Int, progress: Float, footer: String,
) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Pill(status, ScgoColors.TextPrimary)
            Box(Modifier.weight(1f))
            Text(range, color = ScgoColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium, style = Tnum)
        }
        Gap(18.dp)
        Text(title, color = ScgoColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        if (subtitle.isNotBlank()) {
            Gap(4.dp)
            Text(subtitle, color = ScgoColors.TextDim, fontSize = 14.sp)
        }
        Gap(12.dp)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CountdownRing(progress, diameter = 188.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(caption, color = ScgoColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Gap(4.dp)
                    Text(
                        fmtSec(secLeft), color = ScgoColors.TextPrimary,
                        fontFamily = ScgoFonts.pixel,
                        style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Medium, fontFamily = ScgoFonts.pixel),
                    )
                }
            }
        }
        Gap(12.dp)
        Text(footer, color = ScgoColors.TextSecondary, fontSize = 14.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun NextCard(label: String, l: Lesson, secTo: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(label)
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.subject, color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Gap(2.dp)
                    Text(
                        listOf("Начало в ${fmtHm(l.startMin)}", lessonMeta(l)).filter { it.isNotBlank() }.joinToString(" · "),
                        color = ScgoColors.TextDim, fontSize = 13.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("через", color = ScgoColors.TextDim, fontSize = 11.sp)
                    Text(fmtSec(secTo), color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium, style = Tnum)
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Gap(4.dp)
        Text(text, color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun FinishedCard(snap: DaySnapshot) {
    GlassCard(Modifier.fillMaxWidth(), corner = ScgoLayout.corner + 4.dp, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
        Pill("День завершён", ScgoColors.TextPrimary)
        Gap(16.dp)
        Text("Уроки закончились", color = ScgoColors.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, lineHeight = 34.sp)
        Gap(6.dp)
        Text("Уроков сегодня: ${snap.total}. Хорошего отдыха.", color = ScgoColors.TextDim, fontSize = 14.sp)
    }
}

@Composable
private fun DayCard(snap: DaySnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Прогресс дня")
        GlassCard(Modifier.fillMaxWidth()) {
            ProgressBar(snap.dayProgress)
            Gap(16.dp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Stat("Пройдено", "${snap.done}", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(ScgoColors.Divider))
                Stat("Осталось", "${snap.remaining}", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(ScgoColors.Divider))
                Stat("До конца дня", fmtSec(snap.secToDayEnd), Modifier.weight(1.7f))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp)) {
        Text(value, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Medium, style = Tnum)
        Text(label, color = ScgoColors.TextDim, fontSize = 12.sp)
    }
}
