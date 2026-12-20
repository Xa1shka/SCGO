package com.scgo.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scgo.app.R
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoLogo

@Composable
fun WelcomeScreen(onNetSchool: () -> Unit, onMosh: () -> Unit, onCustom: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Gap(12.dp)
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(150.dp))
        ScgoLogo(size = 38)
        Gap(6.dp)
        Text(
            "Расписание, звонки и перемены — всегда перед глазами",
            color = ScgoColors.TextSecondary, fontSize = 15.sp, textAlign = TextAlign.Center,
        )
        Gap(26.dp)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OptionCard(Icons.Rounded.School, "NetSchool", "Подключить «Сетевой город. Образование» по логину и паролю", onNetSchool)
            OptionCard(Icons.Rounded.School, "Моя школа", "Войти через официальный сайт school.mos.ru (экспериментально)", onMosh)
            OptionCard(Icons.Rounded.CalendarMonth, "Моё расписание", "Без электронного дневника: создайте расписание вручную", onCustom)
        }
        Gap(18.dp)
        Text(
            "Дневник можно подключить или сменить в любой момент в настройках.",
            color = ScgoColors.TextDim, fontSize = 12.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OptionCard(icon: ImageVector, title: String, desc: String, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, tint = ScgoColors.Cyan, modifier = Modifier.size(30.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(desc, color = ScgoColors.TextSecondary, fontSize = 13.sp)
            }
        }
    }
}
