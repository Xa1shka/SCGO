package com.scgo.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import com.scgo.app.ui.theme.ScgoEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scgo.app.data.net.DnevnikPortal
import com.scgo.app.data.net.DnevnikRuClient
import com.scgo.app.data.net.NsSchool
import com.scgo.app.domain.Countries
import com.scgo.app.domain.DiaryCatalog
import com.scgo.app.domain.DiaryStatus
import com.scgo.app.domain.Regions
import com.scgo.app.ui.ConnectState
import com.scgo.app.ui.ScgoViewModel
import com.scgo.app.ui.SupportLinks
import com.scgo.app.ui.theme.Gap
import com.scgo.app.ui.theme.GhostButton
import com.scgo.app.ui.theme.GlassCard
import com.scgo.app.ui.theme.GradientButton
import com.scgo.app.ui.theme.Pill
import com.scgo.app.ui.theme.ScgoColors
import com.scgo.app.ui.theme.ScgoField
import com.scgo.app.ui.theme.clickable
import kotlinx.coroutines.delay

@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBack, "Назад", tint = ScgoColors.TextPrimary,
            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(shape = CircleShape, onClick = onBack).padding(10.dp),
        )
        Text(title, color = ScgoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun ErrorText(state: ConnectState) {
    if (state is ConnectState.Error) {
        Text(state.message, color = ScgoColors.Danger, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Переключатель с плавно «едущей» плашкой. */
@Composable
private fun SegmentedSwitch(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(50)
    BoxWithConstraints(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape).background(ScgoColors.Surface)) {
        val itemW = maxWidth / options.size
        val x by animateDpAsState(itemW * selected, tween(300, easing = ScgoEasing), label = "segX")
        Box(Modifier.offset(x = x).width(itemW).height(48.dp).padding(4.dp).clip(shape).background(ScgoColors.Selected))
        Row(Modifier.fillMaxWidth().height(48.dp)) {
            options.forEachIndexed { i, title ->
                val tint by animateColorAsState(if (i == selected) Color.White else ScgoColors.TextDim, tween(220), label = "segTint")
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(shape = shape) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(title, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Normal, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel, maxLines = 1) }
            }
        }
    }
}

/** Горизонтальная лента вкладок: пять пунктов не помещаются в один ряд, поэтому лента прокручивается. */
@Composable
private fun DiaryTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(selected) { scroll.animateScrollTo((selected - 1).coerceAtLeast(0) * 260) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, title ->
            val on = i == selected
            val bg by animateColorAsState(if (on) Color.White else ScgoColors.Surface, tween(220), label = "tabBg")
            val fg by animateColorAsState(if (on) Color.Black else ScgoColors.TextDim, tween(220), label = "tabFg")
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(bg)
                    .clickable(shape = RoundedCornerShape(50)) { onSelect(i) }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) { Text(title, color = fg, fontSize = 13.sp, fontFamily = com.scgo.app.ui.theme.ScgoFonts.pixel, maxLines = 1, softWrap = false) }
        }
    }
}

/** Один экран подключения дневника: «Моя школа» · «NetSchool» · «Другие». */
@Composable
fun ConnectScreen(vm: ScgoViewModel, initialPage: Int, onCustom: (() -> Unit)? = null, onClose: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(initialPage) }
    var expId by rememberSaveable { mutableStateOf<String?>(null) }
    /** Страница подключения дневника из каталога: готовые — на своей вкладке, остальные — страница «экспериментального» дневника. */
    fun openDiary(id: String) {
        vm.resetConnect()
        when (DiaryCatalog.byId(id)?.tab) {
            null -> { expId = id; page = 5 }
            else -> page = DiaryCatalog.byId(id)!!.tab!!
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Подключение дневника", onClose)
        // Порядок как в начальном меню: 1 NetSchool, 2 Моя школа, 3 ЭлЖур, 4 Дневник.ру, 5 Другие.
        val tabPages = listOf(1, 0, 3, 4, 2)
        val tabIdx = when (page) { 1 -> 0; 0 -> 1; 3 -> 2; 4 -> 3; else -> 4 }
        DiaryTabs(listOf("NetSchool", "Моя школа", "ЭлЖур", "Дневник.ру", "Другие"), tabIdx) {
            if (it != tabIdx) { vm.resetConnect(); page = tabPages[it] }
        }
        Gap(10.dp)
        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (fadeIn(tween(260, delayMillis = 40)) + slideInHorizontally(tween(320, easing = ScgoEasing)) { w -> dir * w / 5 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(320, easing = ScgoEasing)) { w -> -dir * w / 6 })
            },
            label = "connectPage",
        ) { p ->
            when (p) {
                0 -> MoshContent(vm, onClose)
                1 -> NetSchoolContent(vm, onClose, onOpenDiary = { id -> openDiary(id) })
                3 -> EljurContent(vm, onClose)
                4 -> DnevnikContent(vm, onClose)
                6 -> DnevnikContent(vm, onClose, DnevnikPortal.MOSREG)
                5 -> ExperimentalDiaryContent(vm, DiaryCatalog.byId(expId)) { vm.resetConnect(); page = 2 }
                else -> DiariesContent(
                    vm,
                    onOpenPage = { vm.resetConnect(); page = it },
                    onOpenExp = { vm.resetConnect(); expId = it; page = 5 },
                    onCustom = onCustom,
                )
            }
        }
    }
}

@Composable
private fun NotFoundCard(title: String, text: String) {
    val ctx = LocalContext.current
    GlassCard(Modifier.fillMaxWidth()) {
        Text(title, color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(text, color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        GhostButton("Написать в чат (#правка)", Modifier.fillMaxWidth()) { SupportLinks.report(ctx, SupportLinks.TAG_FIX) }
    }
}

@Composable
private fun NetSchoolContent(vm: ScgoViewModel, onClose: () -> Unit, onOpenDiary: (String) -> Unit) {
    val state by vm.connect.collectAsStateWithLifecycle()
    val schools by vm.schools.collectAsStateWithLifecycle()
    var regionQuery by rememberSaveable { mutableStateOf("") }
    var regionTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var serverUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var schoolQuery by rememberSaveable { mutableStateOf("") }
    var chosen by remember { mutableStateOf<NsSchool?>(null) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val loading = state is ConnectState.Loading

    val q = regionQuery.trim()
    val urlMode = Regions.looksLikeUrl(q)
    val matches = remember(q) { if (urlMode || q.length < 2) emptyList() else Regions.search(q) }

    // Ссылка вставлена вручную — принимаем её после короткой паузы в наборе.
    LaunchedEffect(q) {
        if (Regions.looksLikeUrl(q)) { delay(700); serverUrl = q; regionTitle = null }
    }
    // Автопоиск школ: пауза, чтобы не слать запрос на каждую букву.
    LaunchedEffect(serverUrl, schoolQuery) {
        val url = serverUrl ?: return@LaunchedEffect
        delay(if (schoolQuery.isEmpty()) 0L else 450L)
        vm.searchSchools(url, schoolQuery.trim())
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("1. Регион", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Начните вводить регион — например, «Краснодарский край». Можно сразу вставить ссылку на свой Сетевой город.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp),
            )
            ScgoField(
                regionQuery,
                {
                    regionQuery = it
                    if (!Regions.looksLikeUrl(it)) { serverUrl = null; regionTitle = null }
                    chosen = null; schoolQuery = ""; vm.resetConnect()
                },
                "Регион или ссылка", keyboard = KeyboardType.Text,
            )
            if (matches.isNotEmpty() && regionTitle == null) {
                Gap(8.dp)
                matches.forEach { r ->
                    Column(
                        Modifier.fillMaxWidth().clickable(shape = RoundedCornerShape(12.dp)) {
                            regionQuery = r.name; regionTitle = r.name; serverUrl = r.sgoUrl
                            chosen = null; schoolQuery = ""; vm.resetConnect()
                        }.padding(horizontal = 6.dp, vertical = 9.dp),
                    ) {
                        Text(r.name, color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            when {
                                r.sgoUrl != null -> "Адрес сервера найден"
                                r.note != null -> "Не «Сетевой город» или нужна своя ссылка"
                                else -> "Адреса пока нет в каталоге"
                            },
                            color = ScgoColors.TextDim, fontSize = 12.sp,
                        )
                    }
                }
            }
            serverUrl?.let { Text("Сервер: $it", color = ScgoColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            val alt = DiaryCatalog.byId(Regions.altDiaryOf(regionTitle))
            if (alt != null && regionTitle != null) {
                Gap(10.dp)
                InlineLink(
                    before = "В регионе «$regionTitle» школьники пользуются дневником «${alt.name}». Чтобы подключить его, ",
                    link = "нажмите сюда",
                    after = ".",
                ) { onOpenDiary(alt.id) }
            }
        }

        when {
            q.length >= 2 && !urlMode && matches.isEmpty() && regionTitle == null -> NotFoundCard(
                "Регион не найден",
                "Введите название корректно — например, «Краснодарский край» — либо вставьте ссылку на ваш Сетевой город (вида https://sgo.example.ru). Если не получается, напишите в чат SCGO с тегом #правка.",
            )
            regionTitle != null && serverUrl == null -> NotFoundCard(
                "Для региона «$regionTitle» адреса пока нет",
                (Regions.noteOf(regionTitle) ?: "") + (if (Regions.noteOf(regionTitle) != null) "\n\n" else "") +
                    "Если у вас «Сетевой город», вставьте в поле выше ссылку на него — ту, что открывается в браузере при входе в дневник. Или напишите в чат SCGO с тегом #правка — мы добавим регион.",
            )
        }

        if (serverUrl != null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("2. Школа", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Gap(8.dp)
                ScgoField(schoolQuery, { schoolQuery = it; chosen = null }, "Название или номер школы")
                val list = schools.orEmpty()
                if (list.isNotEmpty()) {
                    Gap(6.dp)
                    list.take(30).forEach { sc ->
                        val sel = chosen?.id == sc.id
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (sel) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable { chosen = sc }.padding(10.dp),
                        ) {
                            Text(sc.name, color = if (sel) ScgoColors.Cyan else ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            if (sc.address.isNotBlank()) Text(sc.address, color = ScgoColors.TextDim, fontSize = 12.sp)
                        }
                    }
                    if (list.size > 30) Text("Показаны первые 30. Уточните название школы.", color = ScgoColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (!loading && schools?.isEmpty() == true) NotFoundCard(
                "Школа не нашлась",
                "Проверьте название и ссылку на Сетевой город. Если всё верно, а школы нет в списке — напишите в чат SCGO с тегом #правка.",
            )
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
                    vm.connectNetSchool(serverUrl.orEmpty(), school, user, pass, onClose)
                }
                Gap(6.dp)
                Text(
                    "Если у аккаунта включена CAPTCHA, двухфакторный вход или вход только через Госуслуги, подключение по логину и паролю может не сработать — SCGO не обходит такие защиты.",
                    color = ScgoColors.TextDim, fontSize = 12.sp,
                )
            }
        }
        if (loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ScgoColors.Cyan) }
        if (schools?.isEmpty() != true) ErrorText(state)
        Gap(20.dp)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MoshContent(vm: ScgoViewModel, onClose: () -> Unit) {
    val state by vm.connect.collectAsStateWithLifecycle()
    val loading = state is ConnectState.Loading
    val webViewRef = remember { arrayOfNulls<WebView>(1) }

    // «Назад» листает историю сайта, а не закрывает экран.
    BackHandler {
        val w = webViewRef[0]
        if (w != null && w.canGoBack()) w.goBack() else onClose()
    }

    Column(Modifier.fillMaxSize()) {
        GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("Все регионы РФ", color = ScgoColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Работает во всех регионах. Войдите на официальном сайте ниже (с SMS-кодом, если он нужен). " +
                    "SCGO не видит ваш пароль и не обходит защиту. Когда откроется дневник, нажмите «Я вошёл».",
                color = ScgoColors.TextSecondary, fontSize = 13.sp,
            )
        }
        Gap(8.dp)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))) {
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

@Composable
private fun EljurContent(vm: ScgoViewModel, onClose: () -> Unit) {
    val state by vm.connect.collectAsStateWithLifecycle()
    var school by rememberSaveable { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val loading = state is ConnectState.Loading
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("ЭлЖур", color = ScgoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Откройте в браузере страницу входа вашей школы в ЭлЖур: адрес выглядит как school123.eljur.ru. Впишите сюда school123 или вставьте всю ссылку, затем логин и пароль от ЭлЖур.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
            ScgoField(school, { school = it; vm.resetConnect() }, "Школа в ЭлЖур (school123)", keyboard = KeyboardType.Uri)
            Gap(8.dp)
            ScgoField(user, { user = it }, "Логин")
            Gap(8.dp)
            ScgoField(pass, { pass = it }, "Пароль", password = true)
            Gap(12.dp)
            GradientButton(
                if (loading) "Подключение…" else "Подключить",
                Modifier.fillMaxWidth(),
                enabled = !loading && school.isNotBlank() && user.isNotBlank() && pass.isNotEmpty(),
            ) { vm.connectEljur(school, user, pass, onClose) }
            Gap(6.dp)
            Text(
                "Логин и пароль хранятся только на телефоне в зашифрованном виде и отправляются только в ЭлЖур.",
                color = ScgoColors.TextDim, fontSize = 12.sp,
            )
        }
        if (loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ScgoColors.Cyan) }
        ErrorText(state)
        Gap(20.dp)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DnevnikContent(vm: ScgoViewModel, onClose: () -> Unit, portal: DnevnikPortal = DnevnikPortal.DNEVNIK) {
    val state by vm.connect.collectAsStateWithLifecycle()
    val loading = state is ConnectState.Loading
    val webViewRef = remember { arrayOfNulls<WebView>(1) }
    var finished by remember { mutableStateOf(false) }

    BackHandler {
        val w = webViewRef[0]
        if (w != null && w.canGoBack()) w.goBack() else onClose()
    }

    Column(Modifier.fillMaxSize()) {
        GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                "Войдите на официальной странице (${portal.site}) ниже: по логину и паролю от портала или через Госуслуги — на странице есть оба способа. Это экспериментальное подключение. SCGO не видит ваш пароль: " +
                    "после входа приложение получит только токен доступа и закроет экран само.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp,
            )
        }
        Gap(8.dp)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        fun grab(url: String?): Boolean {
                            val t = DnevnikRuClient.tokenFromUrl(url) ?: return false
                            if (!finished) { finished = true; vm.connectDnevnik(t, onClose, portal) }
                            return true
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean =
                                grab(request?.url?.toString())
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) { grab(url) }
                            override fun onPageFinished(view: WebView?, url: String?) { grab(url) }
                        }
                        loadUrl(DnevnikRuClient.loginUrl(portal))
                        webViewRef[0] = this
                    }
                },
                onRelease = { it.destroy(); webViewRef[0] = null },
            )
        }
        Column(Modifier.padding(16.dp)) {
            if (loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ScgoColors.Cyan) }
            ErrorText(state)
            Gap(6.dp)
            GhostButton("Отмена", Modifier.fillMaxWidth(), onClick = onClose)
        }
    }
}

/** Пункт «Другие»: региональные и ещё не активные дневники, а для России ещё и «Моё расписание» (пункт 6). */
@Composable
private fun DiariesContent(vm: ScgoViewModel, onOpenPage: (Int) -> Unit, onOpenExp: (String) -> Unit, onCustom: (() -> Unit)?) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val wanted = settings?.wantedDiary.orEmpty()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        var country by rememberSaveable { mutableStateOf(Countries.default.code) }
        CountrySelector(Countries.byCode(country)) { country = it.code }
        if (!Countries.byCode(country).available) CountrySoon(Countries.byCode(country))
        val list = if (country == Countries.default.code) DiaryCatalog.others(country) else DiaryCatalog.forCountry(country)
        list.forEach { d ->
            val experimental = d.tab == null
            GlassCard(Modifier.fillMaxWidth()) {
                // Статус — отдельной строкой над названием, чтобы длинное название не сжималось до 1–2 букв в строке.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(d.status.label, ScgoColors.TextPrimary)
                    if (wanted == d.id) Pill("Выбран", ScgoColors.Cyan)
                }
                Gap(10.dp)
                Text(d.name, color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
                Text(d.desc, color = ScgoColors.TextDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = if (experimental) 6.dp else 12.dp))
                if (experimental && d.status == DiaryStatus.SOON) {
                    Text(
                        "Автоматический вход и загрузка расписания, домашки и оценок для этой платформы ещё не реализованы. Не вводите здесь пароль: используйте только официальный сайт до появления интеграции в SCGO.",
                        color = ScgoColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp),
                    )
                    if (d.site.isNotBlank()) {
                        GhostButton("Открыть официальный сайт", Modifier.fillMaxWidth()) { SupportLinks.openUrl(ctx, d.site) }
                    } else {
                        GradientButton("Запросить подключение", Modifier.fillMaxWidth()) { SupportLinks.report(ctx, SupportLinks.TAG_FIX) }
                    }
                } else if (experimental) {
                    Text(
                        "Экспериментальный дневник: вход пока в разработке. Его нельзя считать подключённым, пока SCGO не проверит загрузку данных.",
                        color = ScgoColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp),
                    )
                    GradientButton(if (wanted == d.id) "Выбран · подробности" else "Выбрать", Modifier.fillMaxWidth()) {
                        vm.setWantedDiary(d.id); onOpenExp(d.id)
                    }
                } else {
                    GradientButton("Подключить", Modifier.fillMaxWidth()) { onOpenPage(d.tab!!) }
                }
            }
        }
        if (country == Countries.default.code && onCustom != null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Моё расписание", color = ScgoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("Без электронного дневника: создайте расписание вручную", color = ScgoColors.TextDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                GhostButton("Создать расписание", Modifier.fillMaxWidth(), onClick = onCustom)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Нет вашего дневника?", color = ScgoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text("Напишите в чат SCGO с тегом #правка: регион, школа и название дневника.", color = ScgoColors.TextDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            GhostButton("Хочу в SCGO (#правка)", Modifier.fillMaxWidth()) { SupportLinks.report(ctx, SupportLinks.TAG_FIX) }
        }
        Gap(20.dp)
    }
}


/** Текст со ссылкой внутри предложения: кликабельно только слово [link]. */
@Composable
private fun InlineLink(before: String, link: String, after: String, onClick: () -> Unit) {
    val text = androidx.compose.ui.text.buildAnnotatedString {
        append(before)
        pushStringAnnotation("link", "go")
        withStyle(
            androidx.compose.ui.text.SpanStyle(
                color = ScgoColors.Cyan, fontWeight = FontWeight.SemiBold,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
            ),
        ) { append(link) }
        pop()
        append(after)
    }
    androidx.compose.foundation.text.ClickableText(
        text, style = androidx.compose.ui.text.TextStyle(color = ScgoColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp),
    ) { off -> if (text.getStringAnnotations("link", off, off).isNotEmpty()) onClick() }
}

/** Страница дневника из каталога, у которого вход ещё не реализован: честно говорит об этом и ведёт на сайт и в чат. */
@Composable
private fun ExperimentalDiaryContent(vm: ScgoViewModel, d: com.scgo.app.domain.Diary?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (d == null) {
            NotFoundCard("Дневник не найден", "Выберите дневник в списке «Другие».")
        } else GlassCard(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(d.status.label, ScgoColors.TextPrimary)
                if (settings?.wantedDiary == d.id) Pill("Выбран", ScgoColors.Cyan)
            }
            Gap(10.dp)
            Text(d.name, color = ScgoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            Text(d.desc, color = ScgoColors.TextDim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
            Text(
                "Для этой платформы пока нет проверенного способа входа и загрузки расписания, домашки и оценок. Не вводите пароль в сторонние формы; до появления интеграции используйте официальный сайт или «Моё расписание». " +
                    "Можно отправить запрос на подключение в чат SCGO.",
                color = ScgoColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp),
            )
            if (d.site.isNotBlank()) {
                GhostButton("Открыть официальный сайт", Modifier.fillMaxWidth()) { SupportLinks.openUrl(ctx, d.site) }
                Gap(8.dp)
            }
            GradientButton("Хочу в SCGO (#правка)", Modifier.fillMaxWidth()) { SupportLinks.report(ctx, SupportLinks.TAG_FIX) }
        }
        GhostButton("К списку дневников", Modifier.fillMaxWidth(), onClick = onBack)
        Gap(20.dp)
    }
}
