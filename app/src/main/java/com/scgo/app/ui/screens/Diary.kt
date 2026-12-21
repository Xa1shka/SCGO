package com.scgo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.DiaryData
import com.scgo.app.domain.academicYearOf
import com.scgo.app.domain.academicYearOfDay
import com.scgo.app.domain.quarterOfDay
import com.scgo.app.domain.yearLabel
import com.scgo.app.domain.yearOr
import com.scgo.app.domain.DiaryFocus
import com.scgo.app.domain.homeworkFor
import com.scgo.app.domain.markNumber
import com.scgo.app.domain.weightedAverage
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.SectionTitle
import com.scgo.app.ui.theme.clickable
import com.scgo.app.ui.theme.subjectColor
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

private val ruLocale = Locale("ru")

/** Раздел «Дневник»: домашка, оценки (итоговые и текущие), учителя. Дневник меняется только в настройках. */
@Composable
fun DiaryScreen(vm: ScgoViewModel, s: AppSettings) {
    val data by vm.diaryData.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val syncMsg by vm.syncMessage.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableIntStateOf(0) }
    val focus by vm.diaryFocus.collectAsStateWithLifecycle()
    // Переход из «Уроков»: открываем вкладку с домашкой; при уходе из раздела выделение сбрасывается.
    androidx.compose.runtime.LaunchedEffect(focus) { if (focus != null) page = 0 }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.clearDiaryFocus() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Дневник", color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFamily = ScgoFonts.pixel)

        if (!s.source.synced) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Дневник не подключён", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Gap(6.dp)
                Text(
                    "Подключите дневник (NetSchool, «Моя школа», ЭлЖур или Дневник.ру) в Настройках — здесь появятся домашние задания, оценки и учителя.",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp,
                )
            }
        } else {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Pill(s.source.label, ScgoColors.Cyan)
                    Text(
                        if (data.updatedMs > 0) "Обновлено " + SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(data.updatedMs))
                        else "Ещё не загружено",
                        color = ScgoColors.TextDim, fontSize = 12.sp,
                    )
                }
                if (s.accountLabel.isNotBlank()) {
                    Gap(6.dp)
                    Text(
                        s.accountLabel.substringBefore(" · "), color = ScgoColors.TextPrimary, fontSize = 14.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    )
                }
                Gap(4.dp)
                Text("Сменить дневник можно только в Настройках", color = ScgoColors.TextDim, fontSize = 12.sp)
                Gap(12.dp)
                GhostButton(if (syncing) "Обновление…" else "Обновить", Modifier.fillMaxWidth()) { if (!syncing) vm.syncNow() }
                syncMsg?.let { Text(it, color = ScgoColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Домашка", "Оценки", "Учителя").forEachIndexed { i, t ->
                    SegTab(t, page == i, Modifier.weight(1f)) { page = i }
                }
            }

            when (page) {
                0 -> HomeworkPage(data, today.toEpochDay(), focus) { vm.clearDiaryFocus() }
                1 -> MarksPage(data)
                else -> TeachersPage(data)
            }
        }
        Gap(8.dp)
    }
}

@Composable
private fun SegTab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.clip(shape).background(if (selected) Color.White else ScgoColors.Surface2)
            .clickable(shape = shape, onClick = onClick).padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) Color.Black else ScgoColors.TextPrimary, fontSize = 13.sp, fontFamily = ScgoFonts.pixel, maxLines = 1)
    }
}

@Composable
private fun EmptyCard(title: String, sub: String) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Gap(4.dp)
        Text(sub, color = ScgoColors.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun SubjectRow(subject: String, teacher: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(subjectColor(subject)))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(subject, color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!teacher.isNullOrBlank()) Text(teacher, color = ScgoColors.TextDim, fontSize = 12.sp)
        }
    }
}

private fun teacherMap(data: DiaryData): Map<String, String> =
    data.teachers.associate { it.subject.trim().lowercase() to it.name }

private fun dayLabel(epoch: Long, today: Long): String {
    val d = LocalDate.ofEpochDay(epoch)
    val dow = d.dayOfWeek.getDisplayName(TextStyle.SHORT, ruLocale).replaceFirstChar { it.uppercase() }
    val base = "$dow, ${"%02d.%02d".format(d.dayOfMonth, d.monthValue)}"
    return when (epoch - today) {
        0L -> "Сегодня · $base"
        1L -> "Завтра · $base"
        else -> base
    }
}

// ---------------- домашка ----------------

@Composable
private fun HomeworkPage(data: DiaryData, todayEpoch: Long, focus: DiaryFocus?, onClearFocus: () -> Unit) {
    val tm = teacherMap(data)
    focus?.let { f ->
        val items = data.homeworkFor(f.epochDay, f.subject)
        GlassCard(Modifier.fillMaxWidth(), highlight = subjectColor(f.subject)) {
            Text("Задание на урок · " + dayLabel(f.epochDay, todayEpoch), color = ScgoColors.TextDim, fontSize = 13.sp, fontFamily = ScgoFonts.pixel)
            Gap(10.dp)
            SubjectRow(f.subject, tm[f.subject.trim().lowercase()])
            if (items.isEmpty()) {
                Text("На данный урок задание не задано.", color = ScgoColors.TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
            } else items.forEach { h ->
                Text(h.text, color = ScgoColors.TextPrimary, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
            }
            Gap(10.dp)
            GhostButton("Скрыть", Modifier.fillMaxWidth(), onClick = onClearFocus)
        }
    }
    val upcoming = data.homework.filter { it.epochDay >= todayEpoch }.groupBy { it.epochDay }.toSortedMap()
    val past = data.homework.filter { it.epochDay < todayEpoch && it.epochDay >= todayEpoch - 7 }
        .groupBy { it.epochDay }.toSortedMap(compareByDescending<Long> { it })

    if (upcoming.isEmpty() && past.isEmpty()) {
        EmptyCard("Домашних заданий нет", "Задания появятся после синхронизации, если учителя их задали.")
        return
    }
    if (upcoming.isEmpty()) EmptyCard("На ближайшие дни ничего не задано", "Ниже — задания за прошлую неделю.")
    upcoming.forEach { (day, items) ->
        GlassCard(Modifier.fillMaxWidth()) {
            Text(dayLabel(day, todayEpoch), color = ScgoColors.TextDim, fontSize = 13.sp, fontFamily = ScgoFonts.pixel)
            items.forEach { h ->
                Gap(12.dp)
                SubjectRow(h.subject, tm[h.subject.trim().lowercase()])
                Text(h.text, color = ScgoColors.TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
            }
        }
    }
    if (past.isNotEmpty()) {
        SectionTitle("Прошедшие (7 дней)")
        past.forEach { (day, items) ->
            GlassCard(Modifier.fillMaxWidth()) {
                Text(dayLabel(day, todayEpoch), color = ScgoColors.TextDim, fontSize = 13.sp, fontFamily = ScgoFonts.pixel)
                items.forEach { h ->
                    Gap(12.dp)
                    SubjectRow(h.subject, tm[h.subject.trim().lowercase()])
                    Text(h.text, color = ScgoColors.TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
                }
            }
        }
    }
}

// ---------------- оценки ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarksPage(data: DiaryData) {
    var openSubject by rememberSaveable { mutableStateOf<String?>(null) }
    openSubject?.let { SubjectMarksDialog(it, data) { openSubject = null } }
    SectionTitle("Итоговые оценки")
    if (data.finals.isEmpty()) {
        EmptyCard(
            "Итоговых оценок пока нет",
            "Они появятся, когда школа выставит их за четверть, семестр или год. Если оценки за прошлые периоды не видны, на вкладке «Расписание» нажмите «Загрузить прошлые недели».",
        )
    } else {
        FinalsBlock(data.finals)
    }

    SectionTitle("Средний балл")
    val bySubject = data.marks.groupBy { it.subject }.toSortedMap()
    val avgs = bySubject.mapNotNull { (subject, list) -> weightedAverage(list)?.let { Triple(subject, it, list.count { m -> markNumber(m.value) != null }) } }
    if (avgs.isEmpty()) {
        EmptyCard("Текущих оценок пока нет", "Средний балл считается по оценкам за последние недели.")
    } else {
        GlassCard(Modifier.fillMaxWidth()) {
            avgs.forEachIndexed { idx, (subject, avg, n) ->
                if (idx > 0) Gap(10.dp)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable(shape = RoundedCornerShape(12.dp)) { openSubject = subject }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(subject, color = ScgoColors.TextPrimary, fontSize = 15.sp)
                        Text("оценок: $n · нажмите, чтобы открыть", color = ScgoColors.TextDim, fontSize = 12.sp)
                    }
                    Text("%.2f".format(avg), color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Gap(12.dp)
            Text(
                "Расчёт приложения по весам оценок. Это не оценка школы и итоговая может отличаться.",
                color = ScgoColors.TextDim, fontSize = 12.sp,
            )
        }
    }

    SectionTitle("Текущие оценки")
    val subjectsWithMarks = bySubject.keys.toList()
    if (subjectsWithMarks.isEmpty()) {
        EmptyCard("Оценок нет", "Пока ни одной оценки не загружено.")
    } else {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Выберите предмет: откроются оценки по четвертям и годам", color = ScgoColors.TextDim, fontSize = 12.sp)
            Gap(8.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                subjectsWithMarks.forEach { subj ->
                    Text(
                        subj, fontSize = 13.sp, maxLines = 1, color = ScgoColors.TextPrimary,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(ScgoColors.Surface2)
                            .clickable(shape = RoundedCornerShape(50)) { openSubject = subj }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** Ряд плашек-фильтров с горизонтальной прокруткой. */
@Composable
private fun FilterChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, t ->
            val on = i == selected
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (on) Color.White else ScgoColors.Surface2)
                    .clickable(shape = RoundedCornerShape(50)) { onSelect(i) }.padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t, color = if (on) Color.Black else ScgoColors.TextPrimary, fontSize = 13.sp, maxLines = 1) }
        }
    }
}

/** Окно предмета: оценки и итоговые за любой учебный год и четверть. */
@Composable
private fun SubjectMarksDialog(subject: String, data: DiaryData, onDismiss: () -> Unit) {
    val cur = academicYearOf(LocalDate.now())
    val marks = data.marks.filter { it.subject == subject }
    val finals = data.finals.filter { it.subject == subject }
    val years = (marks.map { academicYearOfDay(it.epochDay) } + finals.map { it.yearOr(cur) } + cur)
        .distinct().sortedDescending()
    var yearIdx by rememberSaveable { mutableStateOf(0) }
    var quarter by rememberSaveable { mutableStateOf(0) } // 0 — весь год
    val year = years.getOrElse(yearIdx) { years.first() }
    val inYear = marks.filter { academicYearOfDay(it.epochDay) == year }
    val shown = (if (quarter == 0) inYear else inYear.filter { quarterOfDay(it.epochDay) == quarter }).sortedByDescending { it.epochDay }
    val finalsYear = finals.filter { it.yearOr(cur) == year }
    val teacher = teacherMap(data)[subject.trim().lowercase()]

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 640.dp)
                .clip(RoundedCornerShape(28.dp)).background(ScgoColors.Surface).padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(subjectColor(subject)))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(subject, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    if (!teacher.isNullOrBlank()) Text(teacher, color = ScgoColors.TextDim, fontSize = 12.sp)
                }
            }
            Gap(12.dp)
            if (years.size > 1) {
                FilterChips(years.map { yearLabel(it) }, yearIdx) { yearIdx = it; quarter = 0 }
                Gap(8.dp)
            } else Text("Учебный год ${yearLabel(year)}", color = ScgoColors.TextDim, fontSize = 12.sp)
            FilterChips(listOf("Весь год", "1 четверть", "2 четверть", "3 четверть", "4 четверть"), quarter) { quarter = it }
            Gap(12.dp)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                weightedAverage(shown)?.let {
                    Text("Средний балл: " + "%.2f".format(it).replace('.', ','), color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Gap(8.dp)
                }
                if (finalsYear.isNotEmpty()) {
                    Text("Итоговые", color = ScgoColors.TextDim, fontSize = 12.sp, fontFamily = ScgoFonts.pixel)
                    finalsYear.sortedWith(compareBy(periodOrder) { it.period.trim() }).forEach { f ->
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(f.period, color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(f.value, color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Gap(12.dp)
                }
                if (shown.isEmpty()) {
                    Text(
                        "Оценок за этот период нет. Прошлые периоды подгружаются кнопкой «Загрузить прошлые недели» на вкладке «Уроки». " +
                            "Границы четвертей приблизительные — по календарю.",
                        color = ScgoColors.TextSecondary, fontSize = 13.sp,
                    )
                } else {
                    Text("Оценки (${shown.size})", color = ScgoColors.TextDim, fontSize = 12.sp, fontFamily = ScgoFonts.pixel)
                    shown.forEach { m ->
                        Gap(10.dp)
                        val d = LocalDate.ofEpochDay(m.epochDay)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(ScgoColors.Surface2),
                                contentAlignment = Alignment.Center,
                            ) { Text(m.value, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                            Spacer(Modifier.width(12.dp))
                            val sub = listOf(m.type, "%02d.%02d.%d".format(d.dayOfMonth, d.monthValue, d.year), if (m.weight > 1) "вес ${m.weight}" else "")
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            Text(sub, color = ScgoColors.TextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
            Gap(12.dp)
            GhostButton("Закрыть", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

// ---------------- учителя ----------------

@Composable
private fun TeachersPage(data: DiaryData) {
    val tm = teacherMap(data)
    val subjects = (data.teachers.map { it.subject } + data.homework.map { it.subject } +
        data.marks.map { it.subject } + data.finals.map { it.subject })
        .map { it.trim() }.filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    if (subjects.isEmpty()) {
        EmptyCard("Список предметов пуст", "Предметы и учителя появятся после синхронизации.")
        return
    }
    GlassCard(Modifier.fillMaxWidth()) {
        subjects.forEachIndexed { idx, subject ->
            if (idx > 0) Gap(14.dp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(subjectColor(subject)))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(subject, color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(tm[subject.lowercase()] ?: "Учитель не указан", color = ScgoColors.TextDim, fontSize = 13.sp)
                }
            }
        }
    }
}


// ---------------- итоговые по периодам ----------------

/** Порядок периодов: по номеру («1», «2» …), годовые и итоговые — в конце. */
private fun periodKey(p: String): Triple<Int, Int, String> {
    val t = p.lowercase()
    val annual = if (t.contains("год") && !t.contains("полугод") || t.contains("итог") && !t.contains("четверт")) 1 else 0
    val n = Regex("\\d+").find(t)?.value?.toIntOrNull() ?: 0
    return Triple(annual, n, t)
}

private val periodOrder = Comparator<String> { a, b ->
    val x = periodKey(a); val y = periodKey(b)
    compareValuesBy(x, y, { it.first }, { it.second }, { it.third })
}

/**
 * Итоговые оценки с выбором периода. Периоды берутся из самих данных школы, поэтому подходят и для четвертей,
 * и для триместров, и для семестров/полугодий. «Все» — таблица по предметам.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinalsBlock(allFinals: List<com.scgo.app.domain.FinalMark>) {
    val cur = academicYearOf(LocalDate.now())
    val years = allFinals.map { it.yearOr(cur) }.distinct().sortedDescending()
    var yearIdx by rememberSaveable { mutableStateOf(0) }
    val year = years.getOrElse(yearIdx) { years.first() }
    if (years.size > 1) {
        FilterChips(years.map { "Год " + yearLabel(it) }, yearIdx) { yearIdx = it }
        Gap(10.dp)
    }
    val finals = allFinals.filter { it.yearOr(cur) == year }
    val periods = finals.map { it.period.trim() }.distinct().sortedWith(periodOrder)
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val sel = picked?.takeIf { it in periods }
    if (periods.size > 1) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf<String?>(null) + periods).forEach { p ->
                val on = p == sel
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(if (on) Color.White else ScgoColors.Surface2)
                        .clickable(shape = RoundedCornerShape(50)) { picked = p }.padding(horizontal = 16.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(p ?: "Все", color = if (on) Color.Black else ScgoColors.TextPrimary, fontSize = 13.sp, maxLines = 1) }
            }
        }
        Gap(10.dp)
    }
    GlassCard(Modifier.fillMaxWidth()) {
        if (sel == null) {
            finals.groupBy { it.subject }.toSortedMap().entries.forEachIndexed { idx, (subject, list) ->
                if (idx > 0) Gap(14.dp)
                Text(subject, color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                list.sortedWith(compareBy(periodOrder) { it.period.trim() }).forEach { f ->
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(f.period, color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(f.value, color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            val rows = finals.filter { it.period.trim() == sel }.sortedBy { it.subject }
            rows.forEachIndexed { idx, f ->
                if (idx > 0) Gap(10.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(f.subject, color = ScgoColors.TextPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(f.value, color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            val nums = rows.mapNotNull { markNumber(it.value) }
            if (nums.isNotEmpty()) {
                Gap(14.dp)
                Text(
                    "Средний итоговый балл: " + "%.2f".format(nums.average()).replace('.', ','),
                    color = ScgoColors.TextSecondary, fontSize = 13.sp,
                )
            }
        }
    }
}
