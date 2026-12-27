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
import androidx.compose.foundation.layout.height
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
import com.scgo.app.domain.PeriodScheme
import com.scgo.app.domain.detectScheme
import com.scgo.app.domain.finalPeriodNumber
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
    // Вошли в раздел: подгружаем дневник, если локальные данные ещё не загружались или устарели.
    val freshestDataMs = maxOf(s.lastSyncMs, data.updatedMs)
    androidx.compose.runtime.LaunchedEffect(s.source, freshestDataMs) {
        val staleAfterMs = 15L * 60L * 1000L
        if (s.source.synced && (freshestDataMs <= 0L || System.currentTimeMillis() - freshestDataMs >= staleAfterMs)) {
            vm.syncNow()
        }
    }
    // Переход из «Уроков»: открываем вкладку с домашкой; при уходе из раздела выделение сбрасывается.
    androidx.compose.runtime.LaunchedEffect(focus) { if (focus != null) page = 0 }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.clearDiaryFocus() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Дневник", color = ScgoColors.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Домашние задания, оценки и учителя", color = ScgoColors.TextDim, fontSize = 13.sp)

        if (!s.source.synced) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Дневник не подключён", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Gap(6.dp)
                Text(
                    "Подключите NetSchool, «Мою школу», ЭлЖур, Дневник.ру или экспериментальный портал Подмосковья в Настройках — здесь появятся домашние задания, оценки и учителя.",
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
                Text("Данные сохраняются на устройстве и обновляются при входе в этот раздел.", color = ScgoColors.TextDim, fontSize = 12.sp)
                Gap(12.dp)
                GhostButton(if (syncing) "Обновление…" else "Обновить", Modifier.fillMaxWidth()) { if (!syncing) vm.syncNow() }
                if (syncing && data.updatedMs <= 0L) {
                    Text("Загружаю расписание, домашние задания и оценки…", color = ScgoColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
                syncMsg?.let { Text(it, color = ScgoColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Домашка", "Оценки", "Учителя").forEachIndexed { i, t ->
                    SegTab(t, page == i, Modifier.weight(1f)) { page = i }
                }
            }

            when (page) {
                0 -> HomeworkPage(data, today.toEpochDay(), focus) { vm.clearDiaryFocus() }
                1 -> MarksPage(vm, data, today)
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

private fun needFives(sum: Double, w: Double): Int = kotlin.math.ceil((4.5 * w - sum) / 0.5).toInt()

@Composable
private fun MarksPage(vm: ScgoViewModel, data: DiaryData, today: LocalDate) {
    val cur = academicYearOf(today)
    // Деление года (четверти, триместры, семестры) определяется само по итоговым оценкам школы.
    val scheme = androidx.compose.runtime.remember(data.finals) { detectScheme(data.finals) }
    val years = (data.marks.map { academicYearOfDay(it.epochDay) } + data.finals.map { it.yearOr(cur) } + cur)
        .distinct().sortedDescending()
    var yearIdx by rememberSaveable { mutableIntStateOf(0) }
    var period by rememberSaveable { mutableIntStateOf(0) } // 0 — весь год
    val year = years.getOrElse(yearIdx) { years.first() }
    var openSubject by rememberSaveable { mutableStateOf<String?>(null) }
    openSubject?.let { SubjectMarksDialog(it, data, year, period, scheme) { openSubject = null } }

    // Общий переключатель: меняет средний балл, итоговые и оценки по предметам.
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Период", color = ScgoColors.TextDim, fontSize = 12.sp, fontFamily = ScgoFonts.pixel)
        Gap(10.dp)
        if (years.size > 1) {
            FilterChips(years.map { yearLabel(it) }, yearIdx) { yearIdx = it; period = 0 }
            Gap(8.dp)
        } else {
            Text("Учебный год ${yearLabel(year)}", color = ScgoColors.TextSecondary, fontSize = 13.sp)
            Gap(8.dp)
        }
        FilterChips(listOf("Весь год") + (1..scheme.count).map { scheme.label(it) }, period) { period = it }
        Gap(8.dp)
        Text(
            "Выбор меняет средний балл, итоговые оценки и оценки по предметам. Прошлые годы — это прошлые классы.",
            color = ScgoColors.TextDim, fontSize = 12.sp,
        )
    }

    val title = if (period == 0) "за год ${yearLabel(year)}" else "${scheme.label(period)}, ${yearLabel(year)}"
    val inYear = data.marks.filter { academicYearOfDay(it.epochDay) == year }
    val scoped = if (period == 0) inYear else inYear.filter { scheme.periodOfDay(it.epochDay) == period }

    PastYearsCard(vm, data, cur)

    SectionTitle("Итоговые оценки")
    if (data.finals.isEmpty()) {
        EmptyCard(
            "Итоговых оценок пока нет",
            "Они появятся, когда школа выставит их за четверть, семестр или год. Если оценки за прошлые периоды не видны, на вкладке «Уроки» нажмите «Загрузить прошлые недели».",
        )
    } else {
        FinalsBlock(data.finals, year, period)
    }

    SectionTitle("Средний балл · $title")
    val bySubject = scoped.groupBy { it.subject }.toSortedMap()
    val avgs = bySubject.mapNotNull { (subject, list) -> weightedAverage(list)?.let { Triple(subject, it, list.count { m -> markNumber(m.value) != null }) } }
    if (avgs.isEmpty()) {
        EmptyCard("Оценок за этот период нет", "Выберите другой период. Прошлые недели подгружаются на вкладке «Уроки».")
    } else {
        val t = today.toEpochDay()
        GlassCard(Modifier.fillMaxWidth()) {
            val overall = weightedAverage(scoped)
            Text(
                overall?.let { "%.2f".format(it).replace('.', ',') } ?: "—", color = ScgoColors.TextPrimary,
                fontFamily = ScgoFonts.pixel, fontSize = 34.sp,
            )
            Text("по всем оценкам ($title)", color = ScgoColors.TextDim, fontSize = 12.sp)

            // Последние 30 дней и серия без двоек (раньше были на главной).
            val recent = data.marks.filter { it.epochDay in (t - 30)..t }
            val avg30 = weightedAverage(recent)
            val lastLow = data.marks.filter { (markNumber(it.value) ?: 5.0) < 2.5 && it.epochDay <= t }.maxOfOrNull { it.epochDay }
            val streak = lastLow?.let { (t - it).toInt() }
            Gap(12.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat("За 30 дней", avg30?.let { "%.2f".format(it).replace('.', ',') } ?: "—", Modifier.weight(1f))
                MiniStat(
                    "Без двоек",
                    when {
                        streak == null -> "Двоек нет"
                        streak == 0 -> "Двойка сегодня"
                        else -> "$streak ${com.scgo.app.domain.Vacations.plural(streak.toLong(), "день", "дня", "дней")}"
                    },
                    Modifier.weight(1f),
                )
            }
            val last = data.marks.filter { it.epochDay <= t }.sortedByDescending { it.epochDay }.take(3)
            if (last.isNotEmpty()) {
                Gap(14.dp)
                Text("Последние оценки", color = ScgoColors.TextDim, fontSize = 12.sp, fontFamily = ScgoFonts.pixel)
                last.forEach { m ->
                    Gap(8.dp)
                    val d = LocalDate.ofEpochDay(m.epochDay)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(ScgoColors.Surface2), contentAlignment = Alignment.Center) {
                            Text(m.value, color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.subject, color = ScgoColors.TextPrimary, fontSize = 14.sp)
                            Text("%02d.%02d".format(d.dayOfMonth, d.monthValue), color = ScgoColors.TextDim, fontSize = 12.sp)
                        }
                    }
                }
            }
            // Предмет, который проще всего подтянуть до «5».
            var hint: Triple<String, Double, Int>? = null
            scoped.groupBy { it.subject.trim() }.forEach { (subject, list) ->
                val nums = list.mapNotNull { m -> markNumber(m.value)?.let { n -> n to (if (m.weight > 0) m.weight.toDouble() else 1.0) } }
                if (nums.size < 2) return@forEach
                val w = nums.sumOf { it.second }
                val sum = nums.sumOf { it.first * it.second }
                val a = sum / w
                if (a >= 4.5) return@forEach
                val n = needFives(sum, w)
                if (n in 1..8 && (hint == null || n < hint!!.third)) hint = Triple(subject, a, n)
            }
            hint?.let { (subject, a, n) ->
                Gap(12.dp)
                val aText = "%.1f".format(a)
                Text(
                    "Подтянуть: $subject ($aText). Ещё $n ${com.scgo.app.domain.Vacations.plural(n.toLong(), "пятёрка", "пятёрки", "пятёрок")} подряд, и выйдет «5».",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp,
                )
            }

            Gap(16.dp)
            Box(Modifier.fillMaxWidth().height(1.dp).background(ScgoColors.Divider))
            Gap(12.dp)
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
}

/** Загрузка оценок за прошлые учебные годы (если дневник их хранит). Показывается только для годов, по которым данных ещё нет. */
@Composable
private fun PastYearsCard(vm: ScgoViewModel, data: DiaryData, cur: Int) {
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val msg by vm.syncMessage.collectAsStateWithLifecycle()
    val missing = (1..3).map { cur - it }.filter { y ->
        data.marks.none { academicYearOfDay(it.epochDay) == y } && data.finals.none { it.yearOr(cur) == y }
    }
    if (missing.isEmpty()) return
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Прошлые учебные годы", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Gap(4.dp)
        Text(
            "Если дневник хранит оценки прошлых лет, их можно загрузить. После загрузки год появится в списке выше.",
            color = ScgoColors.TextSecondary, fontSize = 13.sp,
        )
        Gap(10.dp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            missing.forEach { y ->
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(if (syncing) ScgoColors.Surface else ScgoColors.Surface2)
                        .clickable(shape = RoundedCornerShape(50)) { if (!syncing) vm.loadPastYear(y) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Загрузить " + yearLabel(y), color = ScgoColors.TextPrimary, fontSize = 13.sp, maxLines = 1) }
            }
        }
        msg?.let { Text(it, color = ScgoColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(ScgoColors.Surface2).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(value, color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Text(label, color = ScgoColors.TextDim, fontSize = 12.sp)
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
private fun SubjectMarksDialog(subject: String, data: DiaryData, initYear: Int, initPeriod: Int, scheme: PeriodScheme, onDismiss: () -> Unit) {
    val cur = academicYearOf(LocalDate.now())
    val marks = data.marks.filter { it.subject == subject }
    val finals = data.finals.filter { it.subject == subject }
    val years = (marks.map { academicYearOfDay(it.epochDay) } + finals.map { it.yearOr(cur) } + cur)
        .distinct().sortedDescending()
    var yearIdx by rememberSaveable { mutableStateOf(years.indexOf(initYear).coerceAtLeast(0)) }
    var quarter by rememberSaveable { mutableStateOf(initPeriod) } // 0 — весь год
    val year = years.getOrElse(yearIdx) { years.first() }
    val inYear = marks.filter { academicYearOfDay(it.epochDay) == year }
    val shown = (if (quarter == 0) inYear else inYear.filter { scheme.periodOfDay(it.epochDay) == quarter }).sortedByDescending { it.epochDay }
    val finalsYear = finals.filter { it.yearOr(cur) == year && (quarter == 0 || finalPeriodNumber(it.period) == quarter) }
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
            FilterChips(listOf("Весь год") + (1..scheme.count).map { scheme.label(it) }, quarter) { quarter = it }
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
 * Итоговые оценки за выбранные год и период (период общий для всей вкладки). Названия периодов берутся из данных школы,
 * поэтому подходят и для четвертей, и для триместров, и для семестров. «Весь год» — таблица по предметам.
 */
@Composable
private fun FinalsBlock(allFinals: List<com.scgo.app.domain.FinalMark>, year: Int, period: Int) {
    val cur = academicYearOf(LocalDate.now())
    val inYear = allFinals.filter { it.yearOr(cur) == year }
    val finals = if (period == 0) inYear else inYear.filter { finalPeriodNumber(it.period) == period }
    if (finals.isEmpty()) {
        EmptyCard("Итоговых за этот период нет", "Школа ещё не выставила их или они не загружены.")
        return
    }
    GlassCard(Modifier.fillMaxWidth()) {
        if (period == 0) {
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
            val rows = finals.sortedBy { it.subject }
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
