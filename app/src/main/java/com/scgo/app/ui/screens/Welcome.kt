package com.scgo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Icon
import com.scgo.app.ui.theme.glass
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors

@Composable
fun WelcomeScreen(language: com.scgo.app.domain.AppLanguage, onLanguage: (com.scgo.app.domain.AppLanguage) -> Unit, onNetSchool: () -> Unit, onMosh: () -> Unit, onEljur: () -> Unit, onDnevnik: () -> Unit, onOther: () -> Unit, onCustom: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Gap(20.dp)
        androidx.compose.foundation.layout.Box(
            Modifier.size(116.dp).glass(RoundedCornerShape(34.dp), strength = 1.05f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = ScgoColors.TextPrimary,
                modifier = Modifier.size(62.dp),
            )
        }
        Gap(15.dp)
        Text(
            "ТВОЙ УЧЕБНЫЙ РИТМ",
            color = ScgoColors.TextDim, fontSize = 10.sp, letterSpacing = 2.2.sp,
            fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel, textAlign = TextAlign.Center,
        )
        Gap(26.dp)
        Text("ЯЗЫК", color = ScgoColors.TextDim, fontSize = 10.sp, letterSpacing = 2.6.sp, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel)
        Gap(8.dp)
        LanguageSelector(language, onLanguage)
        Gap(26.dp)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OptionCard("01", "NetSchool", "Подключить «Сетевой город. Образование» по логину и паролю", onNetSchool)
            OptionCard("02", "Моя школа", "Войти через официальный сайт «Моей школы» (все регионы)", onMosh)
            OptionCard("03", "ЭлЖур", "Войти по логину и паролю от eljur.ru", onEljur)
            OptionCard("04", "Дневник.ру", "Войти через официальную страницу dnevnik.ru", onDnevnik)
            OptionCard("05", "Другие", "Региональные и новые дневники: Подмосковье, Петербург, Татарстан и другие (экспериментально)", onOther)
            OptionCard("06", "Моё расписание", "Без электронного дневника: создайте расписание вручную", onCustom)
        }
        Gap(22.dp)
        Text(
            "Дневник можно подключить или сменить в любой момент в настройках.",
            color = ScgoColors.TextDim, fontSize = 12.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OptionCard(index: String, title: String, desc: String, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(index, color = ScgoColors.TextDim, fontSize = 12.sp, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel, letterSpacing = 1.6.sp, modifier = Modifier.width(34.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel)
                Gap(2.dp)
                Text(desc, color = ScgoColors.TextDim, fontSize = 12.5.sp)
            }
            Text("→", color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Light)
        }
    }
}
