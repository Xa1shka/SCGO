package com.scgo.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import com.scgo.app.ui.theme.ScgoEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import com.scgo.app.ui.theme.glass
import com.scgo.app.ui.theme.springClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.remember
import com.scgo.app.domain.UiLayout
import com.scgo.app.ui.screens.EditBar
import com.scgo.app.ui.screens.DragList
import com.scgo.app.ui.screens.shown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextAlign
import com.scgo.app.ui.theme.FitText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scgo.app.domain.visibleTabKeys
import com.scgo.app.ui.screens.BellsScreen
import com.scgo.app.ui.screens.ConnectScreen
import com.scgo.app.ui.screens.CustomSetupScreen
import com.scgo.app.ui.screens.DiaryScreen
import com.scgo.app.ui.screens.HomeScreen
import com.scgo.app.ui.screens.ScheduleScreen
import com.scgo.app.ui.screens.SettingsScreen
import com.scgo.app.ui.screens.StatsScreen
import com.scgo.app.ui.screens.WelcomeScreen
import com.scgo.app.ui.screens.WidgetsScreen
import com.scgo.app.ui.theme.BlurBox
import com.scgo.app.ui.theme.SnowOverlay
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import kotlin.math.abs
import com.scgo.app.ui.theme.ScgoColors

enum class Screen { WELCOME, MAIN, CONNECT_NS, CONNECT_MOSH, CONNECT_ELJUR, CONNECT_DNEVNIK, CONNECT_MOSREG, CONNECT_KUNDELIK, CONNECT_OTHER, CUSTOM_SETUP, BELLS, PIN_SET, PIN_CHANGE, PIN_OFF }

private enum class Tab(val title: String, val icon: ImageVector) {
    HOME("Главная", Icons.Rounded.Home),
    SCHEDULE("Уроки", Icons.Rounded.CalendarMonth),
    DIARY("Дневник", Icons.Rounded.MenuBook),
    AI("AI", Icons.Rounded.AutoAwesome),
    WIDGETS("Виджеты", Icons.Rounded.Widgets),
    STATS("Итоги", Icons.Rounded.BarChart),
    SETTINGS("Опции", Icons.Rounded.Settings),
}

@Composable
fun ScgoRoot(vm: ScgoViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var overlay by rememberSaveable { mutableStateOf<Screen?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var startApplied by rememberSaveable { mutableStateOf(false) }
    val pinSet by vm.pinSet.collectAsStateWithLifecycle()
    // Переход из виджета AI
    val deepTab = com.scgo.app.DeepLink.tab
    androidx.compose.runtime.LaunchedEffect(deepTab) {
        if (deepTab == "ai") { overlay = null; tab = Tab.AI.ordinal }
        com.scgo.app.DeepLink.tab = null
    }
    // При запуске приложение закрыто PIN-кодом (если он задан); блокируется и при сворачивании.
    var locked by rememberSaveable { mutableStateOf(vm.pinSet.value) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP && vm.pinSet.value) locked = true
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Box(Modifier.fillMaxSize().background(ScgoColors.Bg0)) {
        com.scgo.app.ui.theme.Aurora()
        val s = settings
        androidx.compose.runtime.SideEffect {
            if (s != null) {
                ScgoColors.accent = Color(s.accent)
                com.scgo.app.ui.theme.ScgoLayout.corner = 32.dp
                com.scgo.app.ui.theme.SubjectColors.overrides = s.subjectColors
            }
        }
        if (s != null) androidx.compose.runtime.CompositionLocalProvider(
            com.scgo.app.ui.theme.LocalGlassAlpha provides (s.glassPct / 100f)
        ) {
            BackHandler(enabled = overlay != null) { overlay = null }
            val editing by vm.editing.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(editing) { if (editing) tab = Tab.HOME.ordinal }
            BackHandler(enabled = editing && overlay == null) { vm.stopEditing() }
            androidx.compose.runtime.SideEffect { com.scgo.app.ui.theme.UiEdit.on = editing }
            // Вкладки в нужном порядке (стандартном или своём) и вкладка, на которой открывается приложение.
            val visibleTabs = s.visibleTabKeys().mapNotNull { k -> Tab.entries.firstOrNull { it.name == k } }
            val curTab = if (visibleTabs.any { it.ordinal == tab }) tab else visibleTabs.first().ordinal
            androidx.compose.runtime.LaunchedEffect(s.onboarded) {
                if (s.onboarded && !startApplied) {
                    startApplied = true
                    val st = Tab.entries.firstOrNull { it.name == s.startTab && s.customUi }
                    if (st != null && visibleTabs.contains(st) && tab == 0) tab = st.ordinal
                }
            }
            if (s.newYearOn) SnowOverlay(Modifier.fillMaxSize())
            val target = overlay ?: if (s.onboarded) Screen.MAIN else Screen.WELCOME
            AnimatedContent(
                targetState = target,
                transitionSpec = {
                    (fadeIn(tween(300, easing = ScgoEasing)) + scaleIn(initialScale = 0.97f, animationSpec = tween(300, easing = ScgoEasing))) togetherWith
                        (fadeOut(tween(160)) + scaleOut(targetScale = 1.02f, animationSpec = tween(160)))
                },
                label = "root",
            ) { scr ->
                BlurBox(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                    when (scr) {
                        Screen.WELCOME -> WelcomeScreen(
                            language = com.scgo.app.domain.AppLanguage.fromCode(s.language),
                            onLanguage = { vm.setLanguage(it) },
                            onNetSchool = { vm.resetConnect(); overlay = Screen.CONNECT_NS },
                            onMosh = { vm.resetConnect(); overlay = Screen.CONNECT_MOSH },
                            onEljur = { vm.resetConnect(); overlay = Screen.CONNECT_ELJUR },
                            onDnevnik = { vm.resetConnect(); overlay = Screen.CONNECT_DNEVNIK },
                            onOther = { vm.resetConnect(); overlay = Screen.CONNECT_OTHER },
                            onCustom = { overlay = Screen.CUSTOM_SETUP },
                        )
                        Screen.MAIN -> Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                AnimatedContent(
                                    targetState = curTab,
                                    transitionSpec = {
                                        val dir = if (visibleTabs.indexOfFirst { it.ordinal == targetState } > visibleTabs.indexOfFirst { it.ordinal == initialState }) 1 else -1
                                        (fadeIn(tween(260, delayMillis = 50)) + slideInHorizontally(tween(320, easing = ScgoEasing)) { w -> dir * w / 5 }) togetherWith
                                            (fadeOut(tween(140)) + slideOutHorizontally(tween(320, easing = ScgoEasing)) { w -> -dir * w / 6 })
                                    },
                                    label = "tab",
                                ) { t ->
                                  BlurBox(Modifier.fillMaxSize()) {
                                    androidx.compose.runtime.CompositionLocalProvider(
                                        com.scgo.app.ui.theme.LocalUiTab provides Tab.entries[t].name,
                                    ) { when (Tab.entries[t]) {
                                        Tab.HOME -> HomeScreen(vm, s)
                                        Tab.SCHEDULE -> ScheduleScreen(vm, s, onOpenDiary = { tab = Tab.DIARY.ordinal })
                                        Tab.DIARY -> DiaryScreen(vm, s)
                                        Tab.AI -> com.scgo.app.ui.screens.AiScreen()
                                        Tab.WIDGETS -> WidgetsScreen(s)
                                        Tab.STATS -> StatsScreen(vm)
                                        Tab.SETTINGS -> SettingsScreen(
                                            vm, s,
                                            onNetSchool = { vm.resetConnect(); overlay = Screen.CONNECT_NS },
                                            onMosh = { vm.resetConnect(); overlay = Screen.CONNECT_MOSH },
                                            onEljur = { vm.resetConnect(); overlay = Screen.CONNECT_ELJUR },
                                            onDnevnik = { vm.resetConnect(); overlay = Screen.CONNECT_DNEVNIK },
                                            onKundelik = { vm.resetConnect(); overlay = Screen.CONNECT_KUNDELIK },
                                            onMosreg = { vm.resetConnect(); overlay = Screen.CONNECT_MOSREG },
                                            onOther = { vm.resetConnect(); overlay = Screen.CONNECT_OTHER },
                                            onCustom = { overlay = Screen.CUSTOM_SETUP },
                                            onBells = { overlay = Screen.BELLS },
                                            onPin = { m ->
                                                overlay = when (m) {
                                                    com.scgo.app.ui.screens.PinMode.SET -> Screen.PIN_SET
                                                    com.scgo.app.ui.screens.PinMode.CHANGE -> Screen.PIN_CHANGE
                                                    com.scgo.app.ui.screens.PinMode.OFF -> Screen.PIN_OFF
                                                }
                                            },
                                        )
                                    } }
                                  }
                                }
                            }
                            if (editing) EditBar(vm, s) else if (Tab.entries[curTab] != Tab.HOME) NowBar(vm) { tab = Tab.HOME.ordinal }
                            BottomBar(
                                visibleTabs, curTab, editing,
                                onOrder = { keys -> vm.setTabLayout(keys + s.tabLayout.filter { it.startsWith("!") }) },
                                onHide = { k -> vm.setTabLayout(shown(s.tabLayout, UiLayout.tabKeys, k, false, UiLayout.lockedTabs)) },
                            ) { tab = it }
                        }
                        Screen.CONNECT_NS -> ConnectScreen(vm, initialPage = 1) { overlay = null }
                        Screen.CONNECT_MOSH -> ConnectScreen(vm, initialPage = 0) { overlay = null }
                        Screen.CONNECT_ELJUR -> ConnectScreen(vm, initialPage = 3) { overlay = null }
                        Screen.CONNECT_DNEVNIK -> ConnectScreen(vm, initialPage = 4) { overlay = null }
                        Screen.CONNECT_MOSREG -> ConnectScreen(vm, initialPage = 6, onClose = { overlay = null })
                        Screen.CONNECT_KUNDELIK -> ConnectScreen(vm, initialPage = 7, onClose = { overlay = null })
                        Screen.CONNECT_OTHER -> ConnectScreen(vm, initialPage = 2, onClose = { overlay = null }, onCustom = { overlay = Screen.CUSTOM_SETUP })
                        Screen.CUSTOM_SETUP -> CustomSetupScreen(vm, s, firstRun = !s.onboarded) { overlay = null }
                        Screen.BELLS -> BellsScreen(vm) { overlay = null }
                        Screen.PIN_SET -> com.scgo.app.ui.screens.PinSetupScreen(vm, com.scgo.app.ui.screens.PinMode.SET) { overlay = null }
                        Screen.PIN_CHANGE -> com.scgo.app.ui.screens.PinSetupScreen(vm, com.scgo.app.ui.screens.PinMode.CHANGE) { overlay = null }
                        Screen.PIN_OFF -> com.scgo.app.ui.screens.PinSetupScreen(vm, com.scgo.app.ui.screens.PinMode.OFF) { overlay = null }
                    }
                }
            }
            if (s.onboarded && !s.tgPrompted && overlay == null && !(locked && pinSet)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                com.scgo.app.ui.screens.TelegramDialog(
                    onJoin = { vm.markTgPrompted(); SupportLinks.openUrl(ctx, SupportLinks.CHANNEL) },
                    onLater = { vm.markTgPrompted() },
                )
            }
            com.scgo.app.ui.screens.ColorPick.subject?.let { name ->
                com.scgo.app.ui.screens.ColorPickerDialog(name, com.scgo.app.ui.theme.subjectColor(name, s.subjectColors),
                    onDismiss = { com.scgo.app.ui.screens.ColorPick.subject = null }) { argb ->
                    vm.setSubjectColor(name, argb); com.scgo.app.ui.screens.ColorPick.subject = null
                }
            }
            com.scgo.app.ui.theme.UiEdit.pick?.let { (key, title) ->
                com.scgo.app.ui.screens.ColorPickerDialog(title, com.scgo.app.ui.theme.UiEdit.color(key) ?: Color(0xFF8E8E96),
                    onDismiss = { com.scgo.app.ui.theme.UiEdit.pick = null }) { argb ->
                    vm.setSubjectColor(key, argb); com.scgo.app.ui.theme.UiEdit.pick = null
                }
            }
            if (locked && pinSet) {
                BackHandler { /* пока приложение заблокировано, «Назад» ничего не делает */ }
                com.scgo.app.ui.screens.LockScreen(vm) { locked = false }
            }
        }
    }
}

@Composable
private fun BottomBar(
    tabs: List<Tab>, selectedOrdinal: Int, editing: Boolean,
    onOrder: (List<String>) -> Unit, onHide: (String) -> Unit, onSelect: (Int) -> Unit,
) {
    val selected = tabs.indexOfFirst { it.ordinal == selectedOrdinal }.coerceAtLeast(0)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        val itemW = (maxWidth - 12.dp) / tabs.size
        val x by animateDpAsState(itemW * selected, spring(dampingRatio = 0.65f, stiffness = 300f), label = "tabx")
        Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(32.dp)).padding(6.dp)) {
            if (editing) DragList(
                keys = tabs.map { it.name }, horizontal = true, step = itemW, locked = UiLayout.lockedTabs,
                onCommit = onOrder, onDelete = onHide,
            ) { k ->
                val t = Tab.valueOf(k)
                Box(
                    Modifier.width(itemW).height(52.dp)
                        .background(Color.White.copy(alpha = if (t.ordinal == selectedOrdinal) 0.18f else 0f), RoundedCornerShape(50))
                        .pointerInput(t) { detectTapGestures { onSelect(t.ordinal) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(t.icon, t.title, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            } else {
                Box(Modifier.offset(x = x).width(itemW).height(52.dp).glass(RoundedCornerShape(50), bright = true))
                Row(Modifier.fillMaxWidth().height(52.dp)) {
                    tabs.forEachIndexed { i, t ->
                        val sc by animateFloatAsState(if (i == selected) 1.2f else 1f, spring(dampingRatio = 0.4f), label = "sc")
                        Box(Modifier.weight(1f).fillMaxHeight().springClickable { onSelect(t.ordinal) }, contentAlignment = Alignment.Center) {
                            Icon(
                                t.icon, t.title, tint = if (i == selected) Color.White else ScgoColors.TextDim,
                                modifier = Modifier.size(22.dp).graphicsLayer { scaleX = sc; scaleY = sc },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Полоса «что сейчас идёт» над вкладками, как мини-плеер. */
@Composable
private fun NowBar(vm: ScgoViewModel, onClick: () -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val (title, left, progress) = when (val p = snap.phase) {
        is com.scgo.app.domain.DayPhase.InLesson -> Triple(p.current.subject, p.secLeft, p.progress)
        is com.scgo.app.domain.DayPhase.Break -> Triple("Перемена, далее ${p.next.subject}", p.secLeft, p.progress)
        else -> return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).glass(RoundedCornerShape(24.dp)).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text(title, Modifier.weight(1f), color = ScgoColors.TextPrimary, fontSize = 14.sp, maxLines = 1)
            Text(com.scgo.app.domain.fmtSec(left), color = ScgoColors.TextSecondary, fontSize = 14.sp)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(ScgoColors.Divider)) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(Color.White))
        }
    }
}
