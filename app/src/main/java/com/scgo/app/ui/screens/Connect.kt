package com.scgo.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.scgo.app.ui.theme.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.shape.CircleShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.data.net.NsSchool
import com.scgo.app.ui.ConnectState
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoField

@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBack, "Назад", tint = ScgoColors.TextPrimary,
            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(shape = CircleShape, onClick = onBack).padding(10.dp),
        )
        Text(title, color = ScgoColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun ErrorText(state: ConnectState) {
    if (state is ConnectState.Error) {
        Text(state.message, color = ScgoColors.Danger, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun ConnectNetSchoolScreen(vm: ScgoViewModel, onClose: () -> Unit) {
    val state by vm.connect.collectAsStateWithLifecycle()
    val schools by vm.schools.collectAsStateWithLifecycle()
    var url by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<NsSchool?>(null) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val loading = state is ConnectState.Loading

    Column(Modifier.fillMaxSize()) {
        TopBar("NetSchool", onClose)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("1. Регион (адрес сервера)", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Введите адрес «Сетевого города» вашего региона — тот же, что открывается в браузере для входа в дневник.",
                    color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp),
                )
                ScgoField(url, { url = it; chosen = null }, "Адрес, например https://sgo.example.ru", keyboard = KeyboardType.Uri)
                Gap(8.dp)
                ScgoField(query, { query = it }, "Название школы (часть названия)")
                Gap(10.dp)
                GradientButton(if (loading && schools == null) "Поиск…" else "Найти школы", Modifier.fillMaxWidth(), enabled = !loading && url.isNotBlank()) {
                    vm.searchSchools(url, query)
                }
            }

            schools?.takeIf { it.isNotEmpty() }?.let { list ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("2. Школа", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Gap(6.dp)
                    list.take(30).forEach { sc ->
                        val sel = chosen?.id == sc.id
                        Column(
                            Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .background(if (sel) Color.White.copy(alpha = 0.10f) else Color.Transparent).clickable { chosen = sc }.padding(10.dp),
                        ) {
                            Text(sc.name, color = if (sel) ScgoColors.Cyan else ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            if (sc.address.isNotBlank()) Text(sc.address, color = ScgoColors.TextDim, fontSize = 12.sp)
                        }
                    }
                    if (list.size > 30) Text("Показаны первые 30. Уточните название школы.", color = ScgoColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }

            chosen?.let { school ->
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("3. Вход", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(school.name, color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
                    ScgoField(user, { user = it }, "Логин")
                    Gap(8.dp)
                    ScgoField(pass, { pass = it }, "Пароль", password = true)
                    Gap(12.dp)
                    GradientButton(if (loading) "Подключение…" else "Подключить", Modifier.fillMaxWidth(), enabled = !loading && user.isNotBlank() && pass.isNotEmpty()) {
                        vm.connectNetSchool(url, school, user, pass, onClose)
                    }
                    Gap(6.dp)
                    Text(
                        "Если у вашего аккаунта включена CAPTCHA или двухфакторный вход, подключение может не сработать — SCGO не обходит такие защиты.",
                        color = ScgoColors.TextDim, fontSize = 12.sp,
                    )
                }
            }
            if (loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ScgoColors.Cyan) }
            ErrorText(state)
            Gap(20.dp)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ConnectMoshScreen(vm: ScgoViewModel, onClose: () -> Unit) {
    val state by vm.connect.collectAsStateWithLifecycle()
    val loading = state is ConnectState.Loading
    val webViewRef = remember { arrayOfNulls<WebView>(1) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Моя школа", onClose)
        GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("Экспериментально", color = ScgoColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Войдите на официальном сайте ниже (с SMS-кодом, если он нужен). SCGO не видит ваш пароль и не обходит защиту. " +
                    "Когда откроется дневник, нажмите «Я вошёл».",
                color = ScgoColors.TextSecondary, fontSize = 13.sp,
            )
        }
        Gap(8.dp)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        CookieManager.getInstance().setAcceptCookie(true)
                        loadUrl("https://school.mos.ru/")
                        webViewRef[0] = this
                    }
                },
                onRelease = { it.destroy(); webViewRef[0] = null },
            )
        }
        Column(Modifier.padding(16.dp)) {
            ErrorText(state)
            Gap(6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Отмена", Modifier.weight(1f), onClick = onClose)
                GradientButton(if (loading) "Проверка…" else "Я вошёл", Modifier.weight(1f), enabled = !loading) {
                    val cookies = CookieManager.getInstance().getCookie("https://school.mos.ru")
                    vm.connectMosh(cookies, onClose)
                }
            }
        }
    }
}
