package com.scgo.app.ui.screens

import com.scgo.app.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.scgo.app.BuildConfig
import com.scgo.app.ui.SupportLinks
import com.scgo.app.domain.AppSettings
import com.scgo.app.domain.Countries
import com.scgo.app.domain.DiaryCatalog
import com.scgo.app.domain.DiaryStatus
import com.scgo.app.domain.Source
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.SectionTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    vm: ScgoViewModel, s: AppSettings,
    onNetSchool: () -> Unit, onMosh: () -> Unit, onEljur: () -> Unit, onDnevnik: () -> Unit, onCustom: () -> Unit, onBells: () -> Unit,
    onPin: (PinMode) -> Unit,
) {
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val syncMsg by vm.syncMessage.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Настройки", color = ScgoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel)

        SectionTitle("Дневник и аккаунт")
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Источник расписания", color = ScgoColors.TextSecondary, fontSize = 13.sp)
                Pill(s.source.label, ScgoColors.Cyan)
            }
            if (s.accountLabel.isNotBlank()) {
                Gap(6.dp)
                Text(
                    s.accountLabel.substringBefore(" · "), color = ScgoColors.TextPrimary, fontSize = 15.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
            if (s.source == Source.CUSTOM && s.className.isNotBlank()) {
                Gap(6.dp)
                Text("Класс: ${s.className}", color = ScgoColors.TextPrimary, fontSize = 15.sp)
            }
            Gap(14.dp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (s.source) {
                    Source.NETSCHOOL -> GhostButton("Сменить аккаунт NetSchool", Modifier.fillMaxWidth(), onClick = onNetSchool)
                    Source.ELJUR -> GhostButton("Сменить аккаунт ЭлЖур", Modifier.fillMaxWidth(), onClick = onEljur)
                    Source.DNEVNIK -> GhostButton("Войти в Дневник.ру заново", Modifier.fillMaxWidth(), onClick = onDnevnik)
                    else -> {}
                }
                if (s.source != Source.CUSTOM) {
                    GhostButton("Перейти на «Моё расписание»", Modifier.fillMaxWidth(), onClick = onCustom)
                }
                if (s.source.synced) {
                    GhostButton("Отключить аккаунт", Modifier.fillMaxWidth(), color = ScgoColors.Danger) { vm.disconnect() }
                }
            }
        }

        Gap(4.dp)
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "Выберите дневник — в разделе «Дневник» появятся домашка, оценки (итоговые и текущие) и учителя. " +
                    "Менять дневник можно только здесь.",
                color = ScgoColors.TextDim, fontSize = 12.sp,
            )
            Gap(10.dp)
            var country by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(Countries.default.code) }
            CountrySelector(Countries.byCode(country), onLanguage = { vm.setLanguage(it) }) { country = it.code }
            if (!Countries.byCode(country).available) { Gap(12.dp); CountrySoon(Countries.byCode(country)) }
            DiaryCatalog.forCountry(country).forEach { d ->
                Gap(12.dp)
                val active = d.source != null && d.source == s.source
                val open: (() -> Unit)? = when (d.tab) {
                    1 -> onNetSchool
                    0 -> onMosh
                    3 -> onEljur
                    4 -> onDnevnik
                    else -> if (d.site.isNotBlank()) ({ SupportLinks.openUrl(ctx, d.site) }) else null
                }
                Row(
                    Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .let { m -> if (open != null) m.clickable(onClick = open) else m }
                        .padding(vertical = 4.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(d.name, color = if (open != null) ScgoColors.TextPrimary else ScgoColors.TextDim, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(d.desc, color = ScgoColors.TextDim, fontSize = 12.sp)
                    }
                    Pill(
                        when {
                            active -> "Выбран"
                            d.status == DiaryStatus.SOON -> "Скоро"
                            d.status == DiaryStatus.BETA -> "Бета"
                            else -> "Выбрать"
                        },
                        if (active) ScgoColors.Cyan else ScgoColors.TextSecondary,
                    )
                }
            }
        }

        if (s.source.synced) {
            SectionTitle("Синхронизация")
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    if (s.lastSyncMs > 0) "Последняя: " + SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(s.lastSyncMs))
                    else "Ещё не выполнялась",
                    color = ScgoColors.TextPrimary, fontSize = 15.sp,
                )
                syncMsg?.let { Text(it, color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
                Gap(12.dp)
                GradientButton(if (syncing) "Синхронизация…" else "Синхронизировать сейчас", Modifier.fillMaxWidth(), enabled = !syncing) { vm.syncNow() }
                Gap(10.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Автосинхронизация", color = ScgoColors.TextPrimary, fontSize = 15.sp)
                        Text("Раз в 6 часов при наличии интернета", color = ScgoColors.TextDim, fontSize = 12.sp)
                    }
                    Switch(
                        checked = s.autoSync, onCheckedChange = { vm.setAutoSync(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
                    )
                }
            }
        }

        if (s.source == Source.CUSTOM) {
        SectionTitle("Моё расписание")
        GlassCard(Modifier.fillMaxWidth()) {
            SettingRow("Звонки и перемены", "Время начала и окончания уроков", onBells)
            Gap(10.dp)
            SettingRow("Класс и учебные дни", "Для режима «Моё расписание»", onCustom)
        }
        }

        SectionTitle("Каникулы")
        val detectedVac by vm.detectedVacations.collectAsStateWithLifecycle()
        VacationSettings(vm, s.vacationStarts, detectedVac)

        NotificationsSection(vm, s)

        SectionTitle("Язык")
        LanguageCard(com.scgo.app.domain.AppLanguage.fromCode(s.language)) { vm.setLanguage(it) }

        SectionTitle("Оформление")
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Новогоднее настроение", color = ScgoColors.TextPrimary, fontSize = 15.sp)
                    Text("Снег на всех экранах. Отсчёт до Нового года на главной — в декабре и первой половине января", color = ScgoColors.TextDim, fontSize = 12.sp)
                }
                Switch(
                    checked = s.newYearOn, onCheckedChange = { vm.setNewYear(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
                )
            }
        }

        SubjectColorsSection(vm, s)

        SectionTitle("Безопасность")
        GlassCard(Modifier.fillMaxWidth()) {
            val pinSet by vm.pinSet.collectAsStateWithLifecycle()
            if (!pinSet) {
                SettingRow("PIN-код", "Закрыть приложение четырёхзначным кодом при запуске и после сворачивания") { onPin(PinMode.SET) }
            } else {
                SettingRow("Сменить PIN-код", "PIN-код включён") { onPin(PinMode.CHANGE) }
                Gap(10.dp)
                BiometricRow(vm)
                SettingRow("Отключить PIN-код", "Потребуется ввести текущий код") { onPin(PinMode.OFF) }
            }
        }

        CommunitySection()

        SectionTitle("О приложении")
        var taps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "SCGO ${BuildConfig.VERSION_NAME} (сборка ${BuildConfig.VERSION_CODE})", color = ScgoColors.TextPrimary, fontSize = 15.sp,
                modifier = Modifier.clickable {
                    taps++
                    if (taps >= 7) { taps = 0; vm.setDevMode(!s.devMode) }
                },
            )
            Gap(4.dp)
            Text(
                "Пароли хранятся только на устройстве в зашифрованном виде. Данные для входа отправляются только на сервер вашей школы.",
                color = ScgoColors.TextDim, fontSize = 12.sp,
            )
        }

        // Скрыто: включается семью нажатиями на версию.
        if (s.devMode) {
        SectionTitle("Для разработчиков")
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Режим разработчика", color = ScgoColors.TextPrimary, fontSize = 15.sp)
                    Text("Диагностика и служебные действия. Выключить — семь нажатий на версию", color = ScgoColors.TextDim, fontSize = 12.sp)
                }
                Switch(
                    checked = s.devMode, onCheckedChange = { vm.setDevMode(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
                )
            }
            if (s.devMode) {
                val diary by vm.diaryData.collectAsStateWithLifecycle()
                val pinOn by vm.pinSet.collectAsStateWithLifecycle()
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                val report = buildString {
                    appendLine("SCGO ${BuildConfig.VERSION_NAME} (сборка ${BuildConfig.VERSION_CODE})")
                    appendLine("Android API ${android.os.Build.VERSION.SDK_INT}, ${android.os.Build.MODEL}")
                    appendLine("Источник: ${s.source.label} (${s.source.origin ?: "—"})")
                    appendLine("Автосинхронизация: ${if (s.autoSync) "вкл" else "выкл"}")
                    appendLine(
                        "Последняя синхронизация: " +
                            if (s.lastSyncMs > 0) SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(Date(s.lastSyncMs)) else "не было"
                    )
                    appendLine("Сообщение синхронизации: ${syncMsg ?: "—"}")
                    appendLine("Дневник: домашка ${diary.homework.size}, оценки ${diary.marks.size}, итоговые ${diary.finals.size}, учителя ${diary.teachers.size}")
                    append("PIN-код: ${if (pinOn) "включён" else "выключен"}")
                }
                Gap(12.dp)
                Text(report, color = ScgoColors.TextSecondary, fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                Gap(12.dp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("Скопировать отчёт", Modifier.fillMaxWidth()) {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(report))
                    }
                    if (s.source.synced) {
                        GhostButton(if (syncing) "Синхронизация…" else "Синхронизировать принудительно", Modifier.fillMaxWidth()) { if (!syncing) vm.syncNow() }
                        GhostButton("Очистить кэш дневника и загрузить заново", Modifier.fillMaxWidth(), color = ScgoColors.Danger) { vm.clearDiaryCache() }
                    }
                }
            }
        }
        }
        Gap(8.dp)
    }
}

@Composable
private fun SettingRow(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp)) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(sub, color = ScgoColors.TextDim, fontSize = 12.sp)
    }
}

/** Переключатель быстрого входа по отпечатку/лицу. Показывается, только если биометрия настроена на устройстве. */
@Composable
private fun BiometricRow(vm: ScgoViewModel) {
    val ctx = LocalContext.current
    val on by vm.biometricOn.collectAsStateWithLifecycle()
    val kind = androidx.compose.runtime.remember { com.scgo.app.data.secure.BiometricGate.kind(ctx) }
    val available = androidx.compose.runtime.remember(on) { com.scgo.app.data.secure.BiometricGate.isAvailable(ctx) }
    var error by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    if (!available && !on) return
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(com.scgo.app.ui.BiometricUi.title(kind), color = ScgoColors.TextPrimary, fontSize = 15.sp)
                Text("Разблокировка без ввода PIN-кода", color = ScgoColors.TextDim, fontSize = 12.sp)
            }
            Switch(
                checked = on,
                onCheckedChange = { want ->
                    error = null
                    if (want) com.scgo.app.ui.BiometricUi.enable(ctx, vm, onDone = {}, onError = { error = it })
                    else vm.setBiometric(false)
                },
                colors = SwitchDefaults.colors(checkedTrackColor = ScgoColors.Violet, checkedThumbColor = Color.White),
            )
        }
        error?.let { Text(it, color = ScgoColors.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
    }
}
