package com.scgo.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import com.scgo.app.ui.theme.ScgoEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalHapticFeedback
import com.scgo.app.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.Lesson
import com.scgo.app.domain.Source
import com.scgo.app.domain.dateLong
import com.scgo.app.domain.homeworkFor
import com.scgo.app.domain.fmtHm
import com.scgo.app.domain.lessonNo
import com.scgo.app.domain.minutesWord
import com.scgo.app.domain.parseHm
import com.scgo.app.domain.weekdayName
import com.scgo.app.domain.weekdayShort
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoField
import com.scgo.app.ui.theme.subjectColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private data class Editing(val lesson: Lesson?)

@Composable
fun ScheduleScreen(vm: ScgoViewModel, settings: AppSettings, onOpenDiary: () -> Unit) {
    val selected by vm.selectedDate.collectAsStateWithLifecycle()
    val dayState by vm.selectedDay.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val today by vm.today.collectAsStateWithLifecycle()
    val nowMin by vm.nowMinute.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Editing?>(null) }
    var weekMode by rememberSaveable { mutableStateOf(false) }
    val weekState by vm.selectedWeek.collectAsStateWithLifecycle()

    val custom = settings.source == Source.CUSTOM
    val diary by vm.diaryData.collectAsStateWithLifecycle()
    var noHomework by remember { mutableStateOf<Pair<Lesson, LocalDate>?>(null) }

    // ФИО учителя: если дневник не отдал его в самом уроке, берём из списка учителей по предмету.
    val teachers = remember(diary.teachers) { diary.teachers.associate { it.subject.trim().lowercase() to it.name } }
    fun Lesson.withTeacher(): Lesson =
        if (custom || teacher.isNotBlank()) this else teachers[subject.trim().lowercase()]?.let { copy(teacher = it) } ?: this

    // Преподаватели для выбора в диалоге урока: из дневника и из уже добавленных уроков.
    val knownTeachers = remember(diary.teachers, weekState, dayState) {
        (diary.teachers.map { it.name } + weekState.second.flatten().map { it.teacher } + dayState.second.map { it.teacher })
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }

    /** Нажатие на урок из дневника: к заданию в «Дневнике» или сообщение, что задания нет. */
    fun openLesson(l: Lesson, date: LocalDate) {
        if (diary.homeworkFor(date.toEpochDay(), l.subject).isNotEmpty()) {
            vm.focusHomework(date.toEpochDay(), l.subject)
            onOpenDiary()
        } else noHomework = l to date
    }

    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = (0..6).map { monday.plusDays(it.toLong()) }.filter { d ->
        d == selected || if (custom) settings.studyDays and (1 shl (d.dayOfWeek.value - 1)) != 0 else d.dayOfWeek.value <= 6
    }

    fun isShown(d: LocalDate) =
        if (custom) settings.studyDays and (1 shl (d.dayOfWeek.value - 1)) != 0 else d.dayOfWeek.value <= 6
    /** Следующий (+1) или предыдущий (-1) учебный день. */
    fun step(dir: Int) {
        var d = selected
        repeat(7) {
            d = d.plusDays(dir.toLong())
            if (isShown(d)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                vm.selectDate(d)
                return
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Расписание", color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel)
                    Text(
                        "${weekdayName(selected).replaceFirstChar { it.uppercase() }}, ${dateLong(selected)}",
                        color = ScgoColors.TextSecondary, fontSize = 14.sp,
                    )
                }
                if (selected != today) {
                    Text(
                        "Сегодня", color = ScgoColors.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(shape = RoundedCornerShape(50)) { vm.selectDate(today) }.padding(10.dp),
                    )
                }
                if (settings.source.synced) {
                    Icon(
                        Icons.Rounded.Sync, "Обновить", tint = if (syncing) ScgoColors.TextDim else ScgoColors.Cyan,
                        modifier = Modifier.size(40.dp).clip(CircleShape).clickable(enabled = !syncing, shape = CircleShape) { vm.syncNow() }.padding(8.dp),
                    )
                }
            }
            Gap(10.dp)
            ChipRow(listOf("День", "Неделя"), if (weekMode) 1 else 0) { weekMode = it == 1 }
            Gap(10.dp)
            if (!weekMode) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ChevronLeft, "Предыдущая неделя", tint = ScgoColors.TextSecondary,
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable(shape = CircleShape) { vm.selectDate(selected.minusWeeks(1)) }.padding(4.dp))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEach { d -> DayChip(d, d == selected, d == today, Modifier.weight(1f)) { vm.selectDate(d) } }
                }
                Icon(Icons.Rounded.ChevronRight, "Следующая неделя", tint = ScgoColors.TextSecondary,
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable(shape = CircleShape) { vm.selectDate(selected.plusWeeks(1)) }.padding(4.dp))
            }
            Gap(12.dp)

            // Смена дня: новый день въезжает сбоку, старый уезжает; свайп влево/вправо листает дни.
            Box(
                Modifier.weight(1f).fillMaxWidth().pointerInput(selected, custom, settings.studyDays) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragCancel = { total = 0f },
                        onDragEnd = { if (total < -90f) step(1) else if (total > 90f) step(-1) },
                    ) { _, delta -> total += delta }
                },
            ) {
                AnimatedContent(
                    targetState = dayState,
                    contentKey = { it.first },
                    transitionSpec = {
                        val dir = if (targetState.first >= initialState.first) 1 else -1
                        (fadeIn(tween(260, delayMillis = 40, easing = ScgoEasing)) +
                            slideInHorizontally(tween(320, easing = ScgoEasing)) { w -> dir * w / 4 }) togetherWith
                            (fadeOut(tween(140)) + slideOutHorizontally(tween(320, easing = ScgoEasing)) { w -> -dir * w / 6 })
                    },
                    label = "day",
                ) { (date, list) ->
                    DayContent(
                        date, list.map { it.withTeacher() }, today, nowMin, custom,
                        canLoadHistory = settings.source.synced && !syncing, onLoadHistory = { vm.loadHistory() },
                        onOpen = { openLesson(it, date) },
                    ) { editing = Editing(it) }
                }
            }
            } else {
                val mon = weekState.first
                val shown = (0..6).map { mon.plusDays(it.toLong()) }.filter { d ->
                    isShown(d) || weekState.second.getOrNull(d.dayOfWeek.value - 1).orEmpty().isNotEmpty()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ChevronLeft, "Предыдущая неделя", tint = ScgoColors.TextSecondary,
                        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(shape = CircleShape) { vm.selectDate(selected.minusWeeks(1)) }.padding(4.dp))
                    Text(
                        "${dateLong(mon)} – ${dateLong(mon.plusDays(6))}", color = ScgoColors.TextPrimary, fontSize = 15.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Rounded.ChevronRight, "Следующая неделя", tint = ScgoColors.TextSecondary,
                        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(shape = CircleShape) { vm.selectDate(selected.plusWeeks(1)) }.padding(4.dp))
                }
                Gap(10.dp)
                WeekTable(
                    shown, weekState.second.map { day -> day.map { it.withTeacher() } }, today, nowMin, custom,
                    onOpen = { l, d -> openLesson(l, d) },
                ) { editing = Editing(it) }
            }
        }
        if (settings.source != Source.NONE) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(20.dp).size(58.dp).clip(CircleShape)
                    .background(Color.White)
                    .clickable(shape = CircleShape) { editing = Editing(null) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, "Добавить урок", tint = Color.Black, modifier = Modifier.size(28.dp)) }
        }
    }

    noHomework?.let { (l, d) ->
        AlertDialog(
            onDismissRequest = { noHomework = null },
            containerColor = Color(0xFF0C0C0E),
            shape = RoundedCornerShape(32.dp),
            title = { Text(l.subject, color = ScgoColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${weekdayName(d).replaceFirstChar { it.uppercase() }}, ${dateLong(d)} · урок ${l.number}, ${fmtHm(l.startMin)}–${fmtHm(l.endMin)}", color = ScgoColors.TextDim, fontSize = 13.sp)
                    if (l.room.isNotBlank()) Text("Кабинет: ${l.room}", color = ScgoColors.TextSecondary, fontSize = 14.sp)
                    if (l.teacher.isNotBlank()) Text("Учитель: ${l.teacher}", color = ScgoColors.TextSecondary, fontSize = 14.sp)
                    Gap(4.dp)
                    Text("На данный урок задание не задано.", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            },
            confirmButton = { TextButton(onClick = { noHomework = null }) { Text("Закрыть", color = ScgoColors.Cyan) } },
        )
    }

    editing?.let { e ->
        LessonDialog(
            initial = e.lesson, defaultDay = selected.dayOfWeek.value,
            allowedDays = if (custom) (1..7).toList() else listOf(selected.dayOfWeek.value),
            onDismiss = { editing = null },
            knownTeachers = knownTeachers,
            onSave = { days2, n, subj, room, teacher, st, en ->
                if (custom) vm.saveLesson(e.lesson?.id ?: 0L, days2, n, subj, room, teacher, st, en)
                else vm.saveExtraLesson(e.lesson?.id ?: 0L, selected, n, subj, room, teacher, st, en)
                editing = null
            },
            onDelete = e.lesson?.let { l -> { vm.deleteLesson(l.id); editing = null } },
        )
    }
}

@Composable
private fun DayContent(
    date: LocalDate, lessons: List<Lesson>, today: LocalDate, nowMin: Int, custom: Boolean,
    canLoadHistory: Boolean, onLoadHistory: () -> Unit,
    onOpen: (Lesson) -> Unit,
    onEdit: (Lesson) -> Unit,
) {
    if (lessons.isEmpty()) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("В этот день уроков нет", color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Gap(4.dp)
            Text(
                if (custom) "Нажмите «+», чтобы добавить урок." else "Расписание на этот день ещё не загружено или уроков нет.",
                color = ScgoColors.TextSecondary, fontSize = 14.sp,
            )
            if (!custom && canLoadHistory && date.isBefore(today)) {
                Gap(10.dp)
                Text(
                    "Загрузить прошлые недели", color = ScgoColors.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable(shape = RoundedCornerShape(50), onClick = onLoadHistory).padding(vertical = 8.dp, horizontal = 4.dp),
                )
            }
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 90.dp)) {
            items(lessons.size, key = { lessons[it].id }) { i ->
                val l = lessons[i]
                Column {
                    if (i > 0) {
                        val gap = l.startMin - lessons[i - 1].endMin
                        if (gap > 0) Text(
                            "Перемена $gap ${minutesWord(gap)}", color = ScgoColors.TextDim, fontSize = 12.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        )
                    }
                    val isNow = date == today && nowMin >= l.startMin && nowMin < l.endMin
                    androidx.compose.foundation.layout.Box {
                        LessonRow(l, lessons, isNow, if (custom || l.manual) ({ onEdit(l) }) else ({ onOpen(l) }))
                        // В режиме правки: зажать урок — выбрать цвет предмета.
                        if (ColorPick.editing) androidx.compose.foundation.layout.Box(
                            Modifier.matchParentSize().pointerInput(l.subject) {
                                detectTapGestures(onLongPress = { ColorPick.subject = l.subject })
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayChip(d: LocalDate, selected: Boolean, isToday: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val chipBg by animateColorAsState(if (selected) ScgoColors.Selected else ScgoColors.Surface, tween(240), label = "chip")
    Column(
        modifier.clip(shape)
            .background(chipBg)
            .clickable(shape = shape, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(weekdayShort(d.dayOfWeek.value), fontSize = 12.sp, fontFamily = com.scgo.app.ui.theme.ScgoFonts.text, color = if (selected) Color.White else ScgoColors.TextSecondary)
        Text("${d.dayOfMonth}", fontSize = 16.sp, fontFamily = com.scgo.app.ui.theme.ScgoFonts.text, fontWeight = FontWeight.Normal, color = if (isToday) ScgoColors.Cyan else ScgoColors.TextPrimary)
    }
}

@Composable
private fun LessonRow(l: Lesson, day: List<Lesson>, isNow: Boolean, onClick: (() -> Unit)?) {
    val color = subjectColor(l.subject)
    GlassCard(Modifier.fillMaxWidth(), corner = 24.dp, onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), highlight = if (isNow) color else null) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(fmtHm(l.startMin), color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(fmtHm(l.endMin), color = ScgoColors.TextDim, fontSize = 12.sp)
            }
            Box(Modifier.padding(horizontal = 10.dp).width(4.dp).fillMaxHeight().clip(CircleShape).background(color))
            Column(Modifier.weight(1f)) {
                Text(l.subject, color = color, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)
                if (l.room.isNotBlank()) Text("каб. ${l.room}", color = ScgoColors.TextSecondary, fontSize = 13.sp)
                if (l.teacher.isNotBlank()) Text(l.teacher, color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 16.sp)
            }
            Text("№${lessonNo(l, day)}", color = ScgoColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private val DialogBg = Color(0xFF0C0C0E)

/** Диалог создания/редактирования урока собственного расписания. */
@Composable
private fun LessonDialog(
    initial: Lesson?, defaultDay: Int, allowedDays: List<Int>,
    onDismiss: () -> Unit,
    knownTeachers: List<String>,
    onSave: (Set<Int>, Int, String, String, String, Int, Int) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var room by remember { mutableStateOf(initial?.room ?: "") }
    var teacher by remember { mutableStateOf(initial?.teacher ?: "") }
    var number by remember { mutableStateOf(initial?.number ?: 1) }
    var days by remember { mutableStateOf(setOf(defaultDay)) }
    var ownTime by remember { mutableStateOf(initial?.ownTime == true) }
    var startTxt by remember { mutableStateOf(initial?.let { fmtHm(it.startMin) } ?: "") }
    var endTxt by remember { mutableStateOf(initial?.let { fmtHm(it.endMin) } ?: "") }
    val st = parseHm(startTxt); val en = parseHm(endTxt)
    val timeOk = !ownTime || (st != null && en != null && en > st)
    val suggestions = remember(teacher, knownTeachers) {
        val q = teacher.trim().lowercase()
        knownTeachers.filter { it.lowercase() != q && (q.isEmpty() || it.lowercase().contains(q)) }.take(12)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0C0C0E),
        shape = RoundedCornerShape(32.dp),
        title = { Text(if (initial == null) "Новый урок" else "Урок", color = ScgoColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScgoField(subject, { subject = it }, "Предмет", containerColor = DialogBg)
                ScgoField(room, { room = it }, "Кабинет", keyboard = KeyboardType.Text, containerColor = DialogBg)
                ScgoField(teacher, { teacher = it }, "Преподаватель", containerColor = DialogBg)
                if (suggestions.isNotEmpty()) {
                    Text("Выберите из списка или впишите своего", color = ScgoColors.TextDim, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { t ->
                            Text(
                                t, fontSize = 12.sp, maxLines = 1, color = ScgoColors.TextPrimary,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(ScgoColors.Surface2)
                                    .clickable(shape = RoundedCornerShape(50)) { teacher = t }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Номер урока", color = ScgoColors.TextSecondary, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.Remove, "Меньше", tint = ScgoColors.Cyan, modifier = Modifier.size(36.dp).clip(CircleShape).clickable(shape = CircleShape) { if (number > 1) number-- }.padding(6.dp))
                    Text("$number", color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
                    Icon(Icons.Rounded.Add, "Больше", tint = ScgoColors.Cyan, modifier = Modifier.size(36.dp).clip(CircleShape).clickable(shape = CircleShape) { if (number < 12) number++ }.padding(6.dp))
                }
                if (initial == null && allowedDays.size > 1) {
                    Text("Дни недели", color = ScgoColors.TextSecondary, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        allowedDays.forEach { d ->
                            val on = d in days
                            Text(
                                weekdayShort(d), fontSize = 12.sp, textAlign = TextAlign.Center,
                                color = if (on) Color.White else ScgoColors.TextSecondary,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .background(if (on) ScgoColors.Selected else ScgoColors.Surface2)
                                    .clickable(shape = RoundedCornerShape(10.dp)) { days = if (on) days - d else days + d }
                                    .padding(vertical = 8.dp),
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Своё время урока", color = ScgoColors.TextSecondary, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(checked = ownTime, onCheckedChange = { ownTime = it })
                }
                if (ownTime) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScgoField(startTxt, { startTxt = it }, "Начало", Modifier.weight(1f), KeyboardType.Text, containerColor = DialogBg)
                        ScgoField(endTxt, { endTxt = it }, "Конец", Modifier.weight(1f), KeyboardType.Text, containerColor = DialogBg)
                    }
                    Text(
                        if (timeOk) "Формат 08:30. Перемена — промежуток между концом предыдущего урока и началом этого."
                        else "Укажите время вида 08:30; конец должен быть позже начала.",
                        color = if (timeOk) ScgoColors.TextDim else ScgoColors.Danger, fontSize = 12.sp,
                    )
                } else Text("Время урока берётся из расписания звонков (Опции → Расписание → Звонки и перемены).", color = ScgoColors.TextDim, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(if (initial != null) setOf(defaultDay) else days, number, subject, room, teacher, if (ownTime) st!! else -1, if (ownTime) en!! else -1) },
                enabled = subject.isNotBlank() && days.isNotEmpty() && timeOk,
            ) { Text("Сохранить", color = ScgoColors.Cyan) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Удалить", color = ScgoColors.Danger) }
                TextButton(onClick = onDismiss) { Text("Отмена", color = ScgoColors.TextSecondary) }
            }
        },
    )
}
