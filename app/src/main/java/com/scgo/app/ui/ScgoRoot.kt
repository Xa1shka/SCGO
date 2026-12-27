package com.scgo.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import com.scgo.app.ui.theme.ScgoEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import com.scgo.app.ui.theme.glass
import com.scgo.app.ui.theme.springClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextAlign
import com.scgo.app.ui.theme.FitText
import com.scgo.app.ui.theme.Gap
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scgo.app.domain.visibleTabKeys
import com.scgo.app.domain.UiLayout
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

enum class Screen { WELCOME, MAIN, CONNECT_NS, CONNECT_MOSH, CONNECT_ELJUR, CONNECT_DNEVNIK, CONNECT_MOSREG, CONNECT_OTHER, CUSTOM_SETUP, UI_CUSTOMIZER, BELLS, PIN_SET, PIN_CHANGE, PIN_OFF }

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

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colors = listOf(Color(0xFF0D0F12), ScgoColors.Bg0, Color(0xFF060709)),
            ),
        ),
    ) {
        val s = settings
        androidx.compose.runtime.SideEffect {
            if (s != null) {
                ScgoColors.accent = Color(s.accent)
                com.scgo.app.ui.theme.ScgoLayout.corner = (if (s.customUi) s.cardCorner else com.scgo.app.domain.UiLayout.DEFAULT_CORNER).dp
                com.scgo.app.ui.theme.SubjectColors.overrides = s.subjectColors
            }
        }
        if (s != null) androidx.compose.runtime.CompositionLocalProvider(
            com.scgo.app.ui.theme.LocalGlassAlpha provides (s.glassPct / 100f)
        ) {
            BackHandler(enabled = overlay != null) { overlay = null }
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
                                    when (Tab.entries[t]) {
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
                                            onMosreg = { vm.resetConnect(); overlay = Screen.CONNECT_MOSREG },
                                            onOther = { vm.resetConnect(); overlay = Screen.CONNECT_OTHER },
                                            onCustom = { overlay = Screen.CUSTOM_SETUP },
                                            onUiCustomizer = { overlay = Screen.UI_CUSTOMIZER },
                                            onBells = { overlay = Screen.BELLS },
                                            onPin = { m ->
                                                overlay = when (m) {
                                                    com.scgo.app.ui.screens.PinMode.SET -> Screen.PIN_SET
                                                    com.scgo.app.ui.screens.PinMode.CHANGE -> Screen.PIN_CHANGE
                                                    com.scgo.app.ui.screens.PinMode.OFF -> Screen.PIN_OFF
                                                }
                                            },
                                        )
                                    }
                                  }
                                }
                            }
                            BottomBar(visibleTabs, curTab, s, vm) { tab = it }
                        }
                        Screen.CONNECT_NS -> ConnectScreen(vm, initialPage = 1) { overlay = null }
                        Screen.CONNECT_MOSH -> ConnectScreen(vm, initialPage = 0) { overlay = null }
                        Screen.CONNECT_ELJUR -> ConnectScreen(vm, initialPage = 3) { overlay = null }
                        Screen.CONNECT_DNEVNIK -> ConnectScreen(vm, initialPage = 4) { overlay = null }
                        Screen.CONNECT_MOSREG -> ConnectScreen(vm, initialPage = 6, onClose = { overlay = null })
                        Screen.CONNECT_OTHER -> ConnectScreen(vm, initialPage = 2, onClose = { overlay = null }, onCustom = { overlay = Screen.CUSTOM_SETUP })
                        Screen.CUSTOM_SETUP -> CustomSetupScreen(vm, s, firstRun = !s.onboarded) { overlay = null }
                        Screen.UI_CUSTOMIZER -> com.scgo.app.ui.screens.UiCustomizerScreen(vm, s) { overlay = null }
                        Screen.BELLS -> BellsScreen(vm) { overlay = null }
                        Screen.PIN_SET -> com.scgo.app.ui.screens.PinSetupScreen(vm, com.scgo.app.ui.screens.PinMode.SET) { overlay = null }
                        Screen.PIN_CHANGE -> com.scgo.app.ui.screens.PinSetupScreen(vm, com.scgo.app.ui.screens.PinMode.CHANGE) { overlay = null }
                        Screen.PIN_OFF -> com.scgo.app.ui.screens.PinSetupScreen(vm, com.scgo.app.ui.screens.PinMode.OFF) { overlay = null }
                    }
                }
            }
            if (s.newYearOn) SnowOverlay(Modifier.fillMaxSize())
            if (s.onboarded && !s.tgPrompted && overlay == null && !(locked && pinSet)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                com.scgo.app.ui.screens.TelegramDialog(
                    onJoin = { vm.markTgPrompted(); SupportLinks.openUrl(ctx, SupportLinks.CHANNEL) },
                    onLater = { vm.markTgPrompted() },
                )
            }
            if (locked && pinSet) {
                BackHandler { /* пока приложение заблокировано, «Назад» ничего не делает */ }
                com.scgo.app.ui.screens.LockScreen(vm) { locked = false }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BottomBar(
    tabs: List<Tab>,
    selectedOrdinal: Int,
    settings: com.scgo.app.domain.AppSettings,
    vm: ScgoViewModel,
    onSelect: (Int) -> Unit,
) {
    val defaultItems = if (settings.customUi) {
        UiLayout.resolve(settings.tabLayout, UiLayout.tabKeys, UiLayout.lockedTabs)
    } else {
        tabs.map { it.name to true }
    }
    var layoutItems by remember(settings.customUi, settings.tabLayout) { mutableStateOf(defaultItems) }
    var editMode by rememberSaveable { mutableStateOf(false) }
    var showRestore by rememberSaveable { mutableStateOf(false) }
    var draggingTab by remember { mutableStateOf<String?>(null) }
    var dragPointerX by remember { mutableFloatStateOf(0f) }
    val positions = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val latestItems by rememberUpdatedState(layoutItems)
    val latestEditMode by rememberUpdatedState(editMode)
    val navScroll = rememberScrollState()
    val tabMap = tabs.associateBy { it.name }
    val visibleTabs = layoutItems.filter { it.second }.mapNotNull { tabMap[it.first] }
    val homeItems = UiLayout.resolve(settings.homeLayout, UiLayout.homeKeys)

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (settings.customUi && editMode) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Перетаскивай вкладки. Удержи ещё раз без движения, чтобы убрать.",
                    color = ScgoColors.TextDim, fontSize = 10.sp, lineHeight = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { editMode = false }) {
                    Text("Готово", color = ScgoColors.TextPrimary, fontSize = 12.sp)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            val shape = RoundedCornerShape(26.dp)
            Box(
                Modifier.weight(1f).height(68.dp).clip(shape).glass(shape, strength = 0.78f),
            ) {
                Row(
                    Modifier.fillMaxSize().horizontalScroll(navScroll)
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    visibleTabs.forEach { tabItem ->
                        val key = tabItem.name
                        val selected = tabItem.ordinal == selectedOrdinal
                        val dragging = draggingTab == key
                        val transition = rememberInfiniteTransition(label = "tab-reorder-$key")
                        val wiggle by transition.animateFloat(
                            initialValue = -0.5f,
                            targetValue = 0.5f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(115),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "tab-wiggle-$key",
                        )
                        val dragGesture = if (settings.customUi) {
                            Modifier.pointerInput(key) {
                                var wasEditing = false
                                var moved = false
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { start ->
                                        wasEditing = latestEditMode
                                        moved = false
                                        if (!wasEditing) editMode = true
                                        draggingTab = key
                                        dragPointerX = (positions[key]?.first ?: 0f) + start.x
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        if (kotlin.math.abs(amount.x) > 0.5f) moved = true
                                        dragPointerX += amount.x

                                        val currentVisible = latestItems.filter { it.second }
                                        val from = currentVisible.indexOfFirst { it.first == key }
                                        if (from >= 0 && currentVisible.size > 1) {
                                            val target = currentVisible.filterNot { it.first == key }
                                                .firstOrNull { (name, _) ->
                                                    val bounds = positions[name]
                                                    bounds != null && dragPointerX < bounds.first + bounds.second / 2f
                                                }
                                            val to = if (target == null) currentVisible.lastIndex
                                            else currentVisible.indexOfFirst { it.first == target.first }
                                            if (to >= 0 && to != from) {
                                                val visible = currentVisible.toMutableList()
                                                val item = visible.removeAt(from)
                                                visible.add(to, item)
                                                layoutItems = visible + latestItems.filterNot { it.second }
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        val current = latestItems
                                        if (wasEditing && !moved && key !in UiLayout.lockedTabs) {
                                            val hidden = current.map { if (it.first == key) it.first to false else it }
                                            layoutItems = hidden
                                            vm.setTabLayout(UiLayout.encode(hidden))
                                            editMode = true
                                        } else if (moved) {
                                            vm.setTabLayout(UiLayout.encode(current))
                                        }
                                        draggingTab = null
                                    },
                                    onDragCancel = { draggingTab = null },
                                )
                            }
                        } else Modifier

                        Column(
                            Modifier.width(66.dp).fillMaxHeight()
                                .onGloballyPositioned {
                                    positions[key] = it.positionInRoot().x to it.size.width.toFloat()
                                }
                                .graphicsLayer {
                                    if (dragging) {
                                        translationX = dragPointerX - (positions[key]?.first ?: 0f) - (positions[key]?.second ?: 0f) / 2f
                                        scaleX = 1.04f
                                        scaleY = 1.04f
                                        rotationZ = wiggle * 1.7f
                                        shadowElevation = 10.dp.toPx()
                                    } else {
                                        translationX = 0f
                                        scaleX = 1f
                                        scaleY = 1f
                                        rotationZ = if (settings.customUi && editMode) wiggle else 0f
                                        shadowElevation = 0f
                                    }
                                }
                                .clip(RoundedCornerShape(21.dp))
                                .background(if (selected) Color.White.copy(alpha = 0.075f) else Color.Transparent)
                                .then(dragGesture)
                                .clickable(enabled = !editMode) { onSelect(tabItem.ordinal) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                tabItem.icon, contentDescription = tabItem.title,
                                tint = if (selected) ScgoColors.TextPrimary else ScgoColors.TextDim,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                tabItem.title,
                                color = if (selected) ScgoColors.TextPrimary else ScgoColors.TextDim,
                                fontSize = 9.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (settings.customUi) {
                IconButton(onClick = { showRestore = true }, modifier = Modifier.size(42.dp)) {
                    Box(
                        Modifier.size(40.dp).glass(RoundedCornerShape(50), strength = 0.74f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Вернуть элемент", tint = ScgoColors.TextSecondary)
                    }
                }
            }
        }
    }

    if (showRestore) {
        val hiddenTabs = UiLayout.resolve(settings.tabLayout, UiLayout.tabKeys, UiLayout.lockedTabs).filterNot { it.second }
        val hiddenHome = homeItems.filterNot { it.second }
        AlertDialog(
            onDismissRequest = { showRestore = false },
            title = { Text("Вернуть элемент", color = ScgoColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Вкладки", color = ScgoColors.TextSecondary, fontSize = 12.sp)
                    if (hiddenTabs.isEmpty()) Text("Нет скрытых вкладок", color = ScgoColors.TextDim, fontSize = 12.sp)
                    hiddenTabs.forEach { (key, _) ->
                        TextButton(onClick = {
                            val list = UiLayout.resolve(settings.tabLayout, UiLayout.tabKeys, UiLayout.lockedTabs).toMutableList()
                            val i = list.indexOfFirst { it.first == key }
                            if (i >= 0) list[i] = key to true
                            vm.setTabLayout(UiLayout.encode(list))
                            showRestore = false
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(UiLayout.tabTitles[key] ?: key, color = ScgoColors.TextPrimary)
                        }
                    }
                    Gap(6.dp)
                    Text("Блоки главной", color = ScgoColors.TextSecondary, fontSize = 12.sp)
                    if (hiddenHome.isEmpty()) Text("Нет скрытых блоков", color = ScgoColors.TextDim, fontSize = 12.sp)
                    hiddenHome.forEach { (key, _) ->
                        TextButton(onClick = {
                            val list = homeItems.toMutableList()
                            val i = list.indexOfFirst { it.first == key }
                            if (i >= 0) list[i] = key to true
                            vm.setHomeLayout(UiLayout.encode(list))
                            showRestore = false
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(UiLayout.homeTitles[key] ?: key, color = ScgoColors.TextPrimary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showRestore = false }) { Text("Закрыть", color = ScgoColors.TextSecondary) } },
            containerColor = ScgoColors.Surface2,
        )
    }
}
