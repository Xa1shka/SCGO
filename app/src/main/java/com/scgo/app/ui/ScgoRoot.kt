package com.scgo.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import com.scgo.app.ui.theme.glass
import com.scgo.app.ui.theme.springClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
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
import com.scgo.app.ui.screens.BellsScreen
import com.scgo.app.ui.screens.ConnectMoshScreen
import com.scgo.app.ui.screens.ConnectNetSchoolScreen
import com.scgo.app.ui.screens.CustomSetupScreen
import com.scgo.app.ui.screens.HomeScreen
import com.scgo.app.ui.screens.ScheduleScreen
import com.scgo.app.ui.screens.SettingsScreen
import com.scgo.app.ui.screens.StatsScreen
import com.scgo.app.ui.screens.WelcomeScreen
import com.scgo.app.ui.screens.WidgetsScreen
import com.scgo.app.ui.theme.GalaxyBackground
import com.scgo.app.ui.theme.ScgoColors

enum class Screen { WELCOME, MAIN, CONNECT_NS, CONNECT_MOSH, CUSTOM_SETUP, BELLS }

private enum class Tab(val title: String, val icon: ImageVector) {
    HOME("Главная", Icons.Rounded.Home),
    SCHEDULE("Расписание", Icons.Rounded.CalendarMonth),
    WIDGETS("Виджеты", Icons.Rounded.Widgets),
    STATS("Статистика", Icons.Rounded.BarChart),
    SETTINGS("Настройки", Icons.Rounded.Settings),
}

@Composable
fun ScgoRoot(vm: ScgoViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var overlay by rememberSaveable { mutableStateOf<Screen?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize().background(ScgoColors.Bg0)) {
        val s = settings
        GalaxyBackground(variant = s?.background ?: 0)
        androidx.compose.runtime.SideEffect {
            if (s != null) {
                ScgoColors.accent = Color(s.accent)
                com.scgo.app.ui.theme.SubjectColors.overrides = s.subjectColors
            }
        }
        if (s != null) androidx.compose.runtime.CompositionLocalProvider(
            com.scgo.app.ui.theme.LocalGlassAlpha provides (s.glassPct / 100f)
        ) {
            BackHandler(enabled = overlay != null) { overlay = null }
            val target = overlay ?: if (s.onboarded) Screen.MAIN else Screen.WELCOME
            AnimatedContent(
                targetState = target,
                transitionSpec = {
                    (fadeIn(tween(380)) + scaleIn(initialScale = 0.94f, animationSpec = tween(380))) togetherWith
                        (fadeOut(tween(200)) + scaleOut(targetScale = 1.04f, animationSpec = tween(200)))
                },
                label = "root",
            ) { scr ->
                Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                    when (scr) {
                        Screen.WELCOME -> WelcomeScreen(
                            onNetSchool = { vm.resetConnect(); overlay = Screen.CONNECT_NS },
                            onMosh = { vm.resetConnect(); overlay = Screen.CONNECT_MOSH },
                            onCustom = { overlay = Screen.CUSTOM_SETUP },
                        )
                        Screen.MAIN -> Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                AnimatedContent(
                                    targetState = tab,
                                    transitionSpec = {
                                        val dir = if (targetState > initialState) 1 else -1
                                        (fadeIn(tween(320)) + slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 300f)) { w -> dir * w / 7 }) togetherWith
                                            (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { w -> -dir * w / 9 })
                                    },
                                    label = "tab",
                                ) { t ->
                                    when (Tab.entries[t]) {
                                        Tab.HOME -> HomeScreen(vm, s)
                                        Tab.SCHEDULE -> ScheduleScreen(vm, s)
                                        Tab.WIDGETS -> WidgetsScreen(s)
                                        Tab.STATS -> StatsScreen(vm)
                                        Tab.SETTINGS -> SettingsScreen(
                                            vm, s,
                                            onNetSchool = { vm.resetConnect(); overlay = Screen.CONNECT_NS },
                                            onMosh = { vm.resetConnect(); overlay = Screen.CONNECT_MOSH },
                                            onCustom = { overlay = Screen.CUSTOM_SETUP },
                                            onBells = { overlay = Screen.BELLS },
                                        )
                                    }
                                }
                            }
                            BottomBar(tab) { tab = it }
                        }
                        Screen.CONNECT_NS -> ConnectNetSchoolScreen(vm) { overlay = null }
                        Screen.CONNECT_MOSH -> ConnectMoshScreen(vm) { overlay = null }
                        Screen.CUSTOM_SETUP -> CustomSetupScreen(vm, s, firstRun = !s.onboarded) { overlay = null }
                        Screen.BELLS -> BellsScreen(vm) { overlay = null }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        val itemW = maxWidth / Tab.entries.size
        val x by animateDpAsState(itemW * selected, spring(dampingRatio = 0.72f, stiffness = 380f), label = "tabx")
        Box(Modifier.fillMaxWidth().glass(shape, strength = 1.1f)) {
            Box(Modifier.matchParentSize()) {
                Box(
                    Modifier.offset(x = x).width(itemW).fillMaxHeight().padding(5.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(com.scgo.app.ui.theme.Hair, Color.White.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
                )
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                Tab.entries.forEachIndexed { i, t ->
                    val sel = i == selected
                    val tint by animateColorAsState(if (sel) Color.White else ScgoColors.TextDim, tween(250), label = "tint")
                    val sc by animateFloatAsState(if (sel) 1.14f else 1f, spring(dampingRatio = 0.5f, stiffness = 380f), label = "sc")
                    Column(
                        Modifier.weight(1f).springClickable { onSelect(i) }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            t.icon, contentDescription = t.title, tint = tint,
                            modifier = Modifier.size(22.dp).graphicsLayer { scaleX = sc; scaleY = sc },
                        )
                        Text(t.title, fontSize = 10.sp, color = tint, maxLines = 1)
                    }
                }
            }
        }
    }
}
