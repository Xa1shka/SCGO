@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.scgo.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.scgo.app.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.domain.AppSettings
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.SectionTitle
import com.scgo.app.ui.theme.subjectColor

private val accents = longArrayOf(0xFFFFFFFF, 0xFFE2E2E6, 0xFFC6C6CC, 0xFFA9A9B0, 0xFF8E8E96, 0xFF6F6F76)
private val bgNames = listOf("Галактика", "Туманность", "Звёздная пыль", "Пустота")

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(color)
            .border(if (selected) 2.dp else 0.dp, Color.White, CircleShape)
            .clickable(shape = CircleShape, onClick = onClick)
    )
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ScgoColors.TextPrimary, fontSize = 15.sp)
            Text(sub, color = ScgoColors.TextDim, fontSize = 12.sp)
        }
        Switch(
            checked = checked, onCheckedChange = com.scgo.app.ui.theme.editGuard(onChange),
            colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
        )
    }
}

@Composable
fun AppearanceSection(vm: ScgoViewModel, s: AppSettings) {
    SectionTitle("Оформление")
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Прозрачность элементов: ${s.glassPct}%", color = ScgoColors.TextSecondary, fontSize = 13.sp)
        Slider(
            value = s.glassPct.toFloat(), onValueChange = com.scgo.app.ui.theme.editGuard<Float> { vm.setGlass(it.toInt()) }, valueRange = 30f..150f,
            colors = SliderDefaults.colors(thumbColor = ScgoColors.Cyan, activeTrackColor = ScgoColors.Violet),
        )
        Text("Фон", color = ScgoColors.TextSecondary, fontSize = 13.sp)
        Gap(8.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            bgNames.forEachIndexed { i, n ->
                val sel = s.background == i
                Text(
                    n, fontSize = 13.sp, color = if (sel) Color.White else ScgoColors.TextSecondary,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (sel) ScgoColors.Violet.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f))
                        .clickable(shape = CircleShape) { vm.setBackground(i) }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
fun NotificationsSection(vm: ScgoViewModel, s: AppSettings) {
    // Android 13+: разрешение запрашиваем в момент, когда пользователь включает уведомления.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun withPerm(f: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        f()
    }
    SectionTitle("Уведомления tik Smart")
    GlassCard(Modifier.fillMaxWidth()) {
        ToggleRow("Напоминания об уроках", "За ${s.reminderLead} мин до начала, со сменой кабинета", s.remindersOn) { v -> if (v) withPerm { vm.setReminders(true) } else vm.setReminders(false) }
        if (s.remindersOn) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("За ${s.reminderLead} мин", color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.size(width = 70.dp, height = 20.dp))
                Slider(
                    value = s.reminderLead.toFloat(), onValueChange = com.scgo.app.ui.theme.editGuard<Float> { vm.setLead(it.toInt()) }, valueRange = 1f..30f,
                    colors = SliderDefaults.colors(thumbColor = ScgoColors.Cyan, activeTrackColor = ScgoColors.Violet),
                )
            }
        }
        ToggleRow("Изменения расписания", "Отмены, переносы, замены и смена кабинета после синхронизации", s.changesOn) { v -> if (v) withPerm { vm.setChanges(true) } else vm.setChanges(false) }
        ToggleRow("Живой отсчёт в шторке", "Текущий урок/перемена с системным таймером до звонка", s.liveOn) { v -> if (v) withPerm { vm.setLive(true) } else vm.setLive(false) }
        ToggleRow("Расписание на завтра", "Вечером в 20:00: что взять и во сколько начало", s.digestOn) { v -> if (v) withPerm { vm.setDigest(true) } else vm.setDigest(false) }
        Gap(6.dp)
        Text(
            "Напоминания приходят через неточный будильник Android (в пределах нескольких минут) — так экономится батарея.",
            color = ScgoColors.TextDim, fontSize = 12.sp,
        )
    }
}

@Composable
fun ColorPickerDialog(title: String, initial: Color, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var h by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(if (start[1] < 0.05f) 0.6f else start[1]) }
    var v by remember { mutableFloatStateOf(if (start[2] < 0.2f) 1f else start[2]) }
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, sat, v))
    val sliderColors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(argb))
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ScgoColors.Surface,
        title = { Text(title, color = ScgoColors.TextPrimary, fontSize = 18.sp) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(argb)))
                Gap(6.dp)
                Text("#%06X".format(argb and 0xFFFFFF), color = ScgoColors.TextDim, fontSize = 12.sp)
                Text("Оттенок", color = ScgoColors.TextSecondary, fontSize = 12.sp)
                Slider(value = h, onValueChange = { h = it }, valueRange = 0f..360f, colors = sliderColors)
                Text("Насыщенность", color = ScgoColors.TextSecondary, fontSize = 12.sp)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f, colors = sliderColors)
                Text("Яркость", color = ScgoColors.TextSecondary, fontSize = 12.sp)
                Slider(value = v, onValueChange = { v = it }, valueRange = 0.1f..1f, colors = sliderColors)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(argb) }) { Text("Готово", color = ScgoColors.TextPrimary) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = ScgoColors.TextSecondary) } },
    )
}

@Composable
fun SubjectColorsSection(vm: ScgoViewModel, s: AppSettings) {
    val week by vm.weekLessons.collectAsStateWithLifecycle()
    val diary by vm.diaryData.collectAsStateWithLifecycle()
    val subjects = (week.flatten().map { it.subject } + diary.homework.map { it.subject } + diary.marks.map { it.subject })
        .map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.sorted()
    var pickerFor by remember { mutableStateOf<String?>(null) }
    SectionTitle("Цвета предметов")
    GlassCard(Modifier.fillMaxWidth()) {
        if (subjects.isEmpty()) {
            Text("Предметы появятся здесь, когда на этой неделе будут уроки.", color = ScgoColors.TextDim, fontSize = 13.sp)
        }
        subjects.forEachIndexed { i, name ->
            if (i > 0) Gap(12.dp)
            val current = subjectColor(name, s.subjectColors)
            val custom = s.subjectColors[name.trim().lowercase()]?.takeIf { c -> accents.none { it.toInt() == c } }
            Text(name, color = current, fontSize = 15.sp)
            Gap(6.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accents.forEach { a -> Swatch(Color(a), current == Color(a)) { vm.setSubjectColor(name, a.toInt()) } }
                if (custom != null) Swatch(Color(custom), true) { pickerFor = name }
                Text(
                    "Свой цвет", fontSize = 12.sp, color = ScgoColors.TextPrimary,
                    modifier = Modifier.clip(CircleShape).background(ScgoColors.Surface2)
                        .clickable(shape = CircleShape) { pickerFor = name }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Text(
                    "Авто", fontSize = 12.sp, color = ScgoColors.TextSecondary,
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                        .clickable(shape = CircleShape) { vm.setSubjectColor(name, null) }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
    pickerFor?.let { name ->
        ColorPickerDialog(name, subjectColor(name, s.subjectColors), onDismiss = { pickerFor = null }) { argb ->
            vm.setSubjectColor(name, argb)
            pickerFor = null
        }
    }
}
