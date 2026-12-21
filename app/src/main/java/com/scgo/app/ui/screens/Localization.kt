package com.scgo.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.domain.AppLanguage
import com.scgo.app.domain.Country
import com.scgo.app.domain.Countries
import com.scgo.app.domain.DiaryCatalog
import com.scgo.app.domain.DiaryStatus
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoFonts
import com.scgo.app.ui.theme.clickable
import kotlinx.coroutines.delay

/** Ряд плоских «таблеток»-переключателей в стиле приложения. */
@Composable
fun ChipRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val sel = i == selected
            val bg by animateColorAsState(if (sel) Color.White else ScgoColors.Surface2, tween(250), label = "chip-bg")
            val fg by animateColorAsState(if (sel) Color.Black else ScgoColors.TextPrimary, tween(250), label = "chip-fg")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50)).background(bg)
                    .clickable(shape = RoundedCornerShape(50)) { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = fg, fontSize = 13.sp, fontFamily = ScgoFonts.pixel, maxLines = 1) }
        }
    }
}

/** Плавно появляющаяся подпись под переключателем. */
@Composable
private fun SoonNote(visible: Boolean, text: String) {
    AnimatedVisibility(
        visible, enter = fadeIn(tween(250)) + expandVertically(tween(250)),
        exit = fadeOut(tween(200)) + shrinkVertically(tween(200)),
    ) {
        Text(text, color = ScgoColors.TextSecondary, fontSize = 12.5.sp, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
    }
}

/**
 * Выбор языка интерфейса (первый запуск и настройки).
 * Недоступный язык не выбирается: показывается пояснение, что пока есть только русский.
 */
@Composable
fun LanguageSelector(current: AppLanguage, onSelect: (AppLanguage) -> Unit, modifier: Modifier = Modifier) {
    var tapped by remember { mutableStateOf<AppLanguage?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { if (tick > 0) { delay(3500); tapped = null } }
    val langs = AppLanguage.entries
    Column(modifier.fillMaxWidth()) {
        ChipRow(langs.map { it.code }, langs.indexOf(current).coerceAtLeast(0)) { i ->
            val l = langs[i]
            if (l.available) { tapped = null; onSelect(l) } else { tapped = l; tick++ }
        }
        SoonNote(tapped != null, "Язык «${tapped?.nativeName.orEmpty()}» скоро появится. Пока доступен только русский язык.")
    }
}

/** Карточка «Язык» для настроек. */
@Composable
fun LanguageCard(current: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Язык интерфейса", color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Pill(current.nativeName, ScgoColors.TextPrimary)
        }
        Gap(12.dp)
        LanguageSelector(current, onSelect)
    }
}

/**
 * Переключатель страны для каталога дневников. При выборе страны не из РФ предлагает сменить язык
 * интерфейса или остаться на русском. Пока переводов нет, «Сменить язык» недоступен.
 */
@Composable
fun CountrySelector(selected: Country, onLanguage: (AppLanguage) -> Unit = {}, onSelect: (Country) -> Unit) {
    val all = Countries.all
    var pending by remember { mutableStateOf<Country?>(null) }
    ChipRow(all.map { it.code }, all.indexOf(selected).coerceAtLeast(0)) { i ->
        val c = all[i]
        if (c.code == Countries.default.code || c == selected) onSelect(c) else pending = c
    }
    pending?.let { c ->
        val lang = Countries.languageOf(c)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = Color(0xFF0C0C0E),
            shape = RoundedCornerShape(32.dp),
            title = { Text("Язык интерфейса", color = ScgoColors.TextPrimary) },
            text = {
                Text(
                    if (lang.available) "Для региона «${c.name}» можно сменить язык на «${lang.nativeName}» или остаться на русском."
                    else "Для региона «${c.name}» язык «${lang.nativeName}» скоро появится: перевода пока нет. Пока интерфейс доступен только на русском.",
                    color = ScgoColors.TextSecondary, fontSize = 14.sp,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { onSelect(c); pending = null }) { Text("Остаться на русском", color = ScgoColors.Cyan) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    enabled = lang.available,
                    onClick = { onLanguage(lang); onSelect(c); pending = null },
                ) { Text(if (lang.available) "Сменить язык" else "Сменить язык (скоро)", color = if (lang.available) ScgoColors.TextPrimary else ScgoColors.TextDim) }
            },
        )
    }
}

/** Заглушка для стран, у которых дневники ещё не поддерживаются. */
@Composable
fun CountrySoon(country: Country) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Скоро...", color = ScgoColors.TextPrimary, fontSize = 24.sp, fontFamily = ScgoFonts.pixel)
            Gap(8.dp)
            Text(
                "Электронные дневники для региона «${country.name}» скоро будут доступны.",
                color = ScgoColors.TextDim, fontSize = 13.sp, textAlign = TextAlign.Center,
            )
        }
    }
}
