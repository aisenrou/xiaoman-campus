package com.xiaoman.campus.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.ui.chat.ChatScreen
import com.xiaoman.campus.ui.components.GradientOrb
import com.xiaoman.campus.ui.diary.XiaomanDiaryScreen
import com.xiaoman.campus.ui.focus.PomodoroScreen
import com.xiaoman.campus.ui.food.BodyScreen
import com.xiaoman.campus.ui.food.FoodScreen
import com.xiaoman.campus.ui.home.HomeScreen
import com.xiaoman.campus.ui.onboarding.OnboardingScreen
import com.xiaoman.campus.ui.journal.CountdownScreen
import com.xiaoman.campus.ui.journal.JournalScreen
import com.xiaoman.campus.ui.ledger.LedgerScreen
import com.xiaoman.campus.ui.lock.LockScreen
import com.xiaoman.campus.ui.quick.QuickRecordScreen
import com.xiaoman.campus.ui.schedule.ScheduleScreen
import com.xiaoman.campus.ui.settings.AboutScreen
import com.xiaoman.campus.ui.settings.AiSettingsScreen
import com.xiaoman.campus.ui.settings.BackupScreen
import com.xiaoman.campus.ui.settings.ChangelogScreen
import com.xiaoman.campus.ui.settings.DeveloperScreen
import com.xiaoman.campus.ui.settings.GuideScreen
import com.xiaoman.campus.ui.settings.ThanksScreen
import com.xiaoman.campus.ui.settings.ThemeScreen
import com.xiaoman.campus.ui.settings.WidgetGuideScreen
import com.xiaoman.campus.ui.settings.LogsScreen
import com.xiaoman.campus.ui.settings.MemoryScreen
import com.xiaoman.campus.ui.settings.SecurityScreen
import com.xiaoman.campus.ui.settings.SettingsScreen
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.weather.WeatherScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random

object Routes {
    const val HOME = "home"
    const val LEDGER = "ledger"
    const val FOOD = "food"
    const val JOURNAL = "journal"
    const val CHAT = "chat"
    const val SETTINGS = "settings"
    const val SCHEDULE = "schedule"
    const val BODY = "body"
    const val QUICK = "quick"
    const val LOGS = "logs"
    const val BACKUP = "backup"
    const val SECURITY = "security"
    const val AI = "ai"
    const val FOCUS = "focus"
    const val WEATHER = "weather"
    const val MEMORY = "memory"
    const val XIAOMAN_DIARY = "xiaoman_diary"
    const val SOCIAL_LEDGER = "social_ledger"
    const val SECTION_TIMES = "section_times"
    const val THEME = "theme"
    const val GUIDE = "guide"
    const val DEVELOPER = "developer"
    const val ABOUT = "about"
    const val THANKS = "thanks"
    const val CHANGELOG = "changelog"
    const val AUTO_LEDGER = "auto_ledger"
    const val HEALTH = "health"
    const val COUNTDOWN = "countdown"
    const val WIDGETS = "widgets"
}

@Composable
fun AppRoot(
    container: AppContainer,
    openChat: Boolean,
    onOpenChatHandled: () -> Unit
) {
    var settings by remember { mutableStateOf<AppSettings?>(null) }
    LaunchedEffect(Unit) {
        container.settingsStore.flow.collect {
            com.xiaoman.campus.data.schedule.SectionTimes.configure(it.sectionTimes)
            com.xiaoman.campus.data.schedule.SectionTimes.configureSpecial(it.specialPeriods)
            settings = it
        }
    }
    val s = settings
    if (s != null) {
        val systemDark = isSystemInDarkTheme()
        val dark = if (s.darkFollowSystem) systemDark else s.darkMode
        LaunchedEffect(s.uiTheme, dark) {
            XColor.applyTheme(s.uiTheme, dark)
        }
    }
    if (s == null) {
        SplashScreen()
    } else if (!s.onboarded) {
        OnboardingScreen(container, onDone = { })
    } else {
        AppContent(container, s, openChat, onOpenChatHandled)
    }
}

@Composable
private fun SplashScreen() {
    Box(
        Modifier.fillMaxSize().background(XColor.Cream),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GradientOrb(72.dp)
            Spacer(Modifier.height(14.dp))
            Text("小满", style = MaterialTheme.typography.headlineMedium, color = XColor.Ink)
            Spacer(Modifier.height(4.dp))
            Text("把日子过满一点", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
        }
    }
}

@Composable
private fun AppContent(
    container: AppContainer,
    settings: AppSettings,
    openChat: Boolean,
    onOpenChatHandled: () -> Unit
) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val needsLock = settings.lockEnabled && settings.lockHash.isNotBlank()
    var unlocked by remember { mutableStateOf(!needsLock) }
    val latestSettings by rememberUpdatedState(settings)
    val appLifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(Unit) {
        var wentBackground = false
        var stopAt = 0L
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wentBackground = true
                    stopAt = System.currentTimeMillis()
                    com.xiaoman.campus.data.AppLogger.d("Lock", "进入后台")
                }
                Lifecycle.Event.ON_START -> {
                    if (wentBackground && latestSettings.lockEnabled && latestSettings.lockHash.isNotBlank()) {
                        val elapsed = System.currentTimeMillis() - stopAt
                        if (elapsed > latestSettings.lockTimeoutSec * 1000L) {
                            unlocked = false
                            com.xiaoman.campus.data.AppLogger.d("Lock", "超时重新上锁")
                        }
                    }
                    wentBackground = false
                }
                else -> {}
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (needsLock && !unlocked) {
        LockScreen(settings = settings, onUnlock = {
            unlocked = true
            com.xiaoman.campus.data.AppLogger.i("Lock", "解锁成功")
        })
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(settings.proactiveEnabled, settings.proactiveIntervalMin, settings.chatterMode, settings.aiConfigured) {
        if (!settings.proactiveEnabled || !settings.aiConfigured) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val minutes = if (settings.chatterMode) Random.nextInt(3, 11) else settings.proactiveIntervalMin.coerceAtLeast(10)
                delay(minutes * 60_000L)
                container.proactiveService.generate(force = true, foreground = true)
            }
        }
    }

    LaunchedEffect(Unit) {
        container.proactiveService.events.collect { message ->
            val result = snackbar.showSnackbar(
                message = "${latestSettings.aiNickname}：$message",
                actionLabel = "回一句",
                withDismissAction = true,
                duration = androidx.compose.material3.SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                nav.navigate(Routes.CHAT) { launchSingleTop = true }
            }
        }
    }

    LaunchedEffect(openChat) {
        if (openChat) {
            nav.navigate(Routes.CHAT) { launchSingleTop = true }
            onOpenChatHandled()
        }
    }

    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route?.substringBefore("?") ?: Routes.HOME
    val bottomBarRoutes = setOf(Routes.HOME, Routes.LEDGER, Routes.FOOD, Routes.JOURNAL)
    val showBar = currentRoute in bottomBarRoutes

    Scaffold(
        containerColor = XColor.Cream,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showBar) {
                XiaomanBottomBar(currentRoute) { route ->
                    if (route == Routes.CHAT) {
                        nav.navigate(route) { launchSingleTop = true }
                    } else if (route == Routes.HOME) {
                        // 从账本等页面点底部首页时，明确回到首页栈，而不是恢复上一个页面状态。
                        nav.popBackStack(Routes.HOME, false)
                        if (nav.currentDestination?.route != Routes.HOME) {
                            nav.navigate(Routes.HOME) { launchSingleTop = true }
                        }
                    } else {
                        nav.navigate(route) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }
        }
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(bottom = if (showBar) inner.calculateBottomPadding() else 0.dp),
            enterTransition = {
                val from = initialState.destination.route?.substringBefore("?")
                val to = targetState.destination.route?.substringBefore("?")
                if (from in bottomBarRoutes && to in bottomBarRoutes) {
                    // 底部主入口之间用短淡入，不做整页横移，避免“晃”。
                    fadeIn(tween(150))
                } else {
                    slideInHorizontally(
                        animationSpec = tween(210, easing = FastOutSlowInEasing),
                        initialOffsetX = { it / 16 }
                    ) + fadeIn(tween(160))
                }
            },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = {
                val from = initialState.destination.route?.substringBefore("?")
                val to = targetState.destination.route?.substringBefore("?")
                if (from in bottomBarRoutes && to in bottomBarRoutes) fadeIn(tween(140))
                else fadeIn(tween(160))
            },
            popExitTransition = {
                val from = initialState.destination.route?.substringBefore("?")
                val to = targetState.destination.route?.substringBefore("?")
                if (from in bottomBarRoutes && to in bottomBarRoutes) {
                    fadeOut(tween(120))
                } else {
                    slideOutHorizontally(
                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                        targetOffsetX = { it / 16 }
                    ) + fadeOut(tween(130))
                }
            }
        ) {
            composable(Routes.HOME) { HomeScreen(container) { route -> nav.navigate(route) } }
            composable(
                "ledger?add={add}",
                arguments = listOf(navArgument("add") { type = NavType.IntType; defaultValue = 0 })
            ) { entry ->
                LedgerScreen(
                    container,
                    initialAdd = (entry.arguments?.getInt("add") ?: 0) == 1,
                    onOpenSocial = { nav.navigate(Routes.SOCIAL_LEDGER) },
                    onOpenAutoLedger = { nav.navigate(Routes.AUTO_LEDGER) }
                )
            }
            composable(
                "food?add={add}",
                arguments = listOf(navArgument("add") { type = NavType.IntType; defaultValue = 0 })
            ) { entry ->
                FoodScreen(container, initialAdd = (entry.arguments?.getInt("add") ?: 0) == 1) { route -> nav.navigate(route) }
            }
            composable(
                "journal?add={add}&tab={tab}",
                arguments = listOf(
                    navArgument("add") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("tab") { type = NavType.StringType; defaultValue = "diary" }
                )
            ) { entry ->
                JournalScreen(
                    container,
                    initialAdd = (entry.arguments?.getInt("add") ?: 0) == 1,
                    initialTab = entry.arguments?.getString("tab") ?: "diary",
                    onOpenCountdown = { nav.navigate(Routes.COUNTDOWN) }
                )
            }
            composable(Routes.CHAT) {
                ChatScreen(
                    container,
                    onBack = { nav.popBackStack() },
                    onQuickRecord = { nav.navigate(Routes.QUICK) },
                    onAiSettings = { nav.navigate(Routes.AI) },
                    onMemory = { nav.navigate(Routes.MEMORY) },
                    onXiaomanDiary = { nav.navigate(Routes.XIAOMAN_DIARY) }
                )
            }
            composable(Routes.COUNTDOWN) {
                CountdownScreen(container, onBack = { nav.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(container, onBack = { nav.popBackStack() }) { route -> nav.navigate(route) }
            }
            composable(Routes.SCHEDULE) { ScheduleScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.BODY) { BodyScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.QUICK) {
                QuickRecordScreen(
                    container,
                    onBack = { nav.popBackStack() },
                    onOpenBody = { nav.navigate(Routes.BODY) }
                )
            }
            composable(Routes.LOGS) { LogsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.BACKUP) { BackupScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.SECURITY) { SecurityScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.AI) { AiSettingsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.FOCUS) {
                PomodoroScreen(
                    container,
                    onBack = { nav.popBackStack() },
                    onOpenWeather = { nav.navigate(Routes.WEATHER) }
                )
            }
            composable(Routes.WEATHER) { WeatherScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.MEMORY) { MemoryScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.XIAOMAN_DIARY) {
                XiaomanDiaryScreen(container, onBack = { nav.popBackStack() })
            }
            composable(Routes.SOCIAL_LEDGER) {
                com.xiaoman.campus.ui.ledger.SocialLedgerScreen(container, onBack = { nav.popBackStack() })
            }
            composable(Routes.AUTO_LEDGER) {
                com.xiaoman.campus.ui.ledger.AutoLedgerScreen(container, onBack = { nav.popBackStack() })
            }
            composable(Routes.HEALTH) {
                com.xiaoman.campus.ui.settings.HealthScreen(
                    container,
                    onBack = { nav.popBackStack() },
                    onOpenChat = { nav.navigate(Routes.CHAT) }
                )
            }
            composable(Routes.SECTION_TIMES) {
                com.xiaoman.campus.ui.schedule.SectionTimesScreen(container, onBack = { nav.popBackStack() })
            }
            composable(Routes.THEME) { ThemeScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.WIDGETS) { WidgetGuideScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.GUIDE) { GuideScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ABOUT) {
                AboutScreen(
                    onBack = { nav.popBackStack() },
                    onOpenThanks = { nav.navigate(Routes.THANKS) },
                    onOpenChangelog = { nav.navigate(Routes.CHANGELOG) }
                )
            }
            composable(Routes.THANKS) { ThanksScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.CHANGELOG) { ChangelogScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.DEVELOPER) {
                DeveloperScreen(
                    container,
                    onBack = { nav.popBackStack() },
                    onOpenLogs = { nav.navigate(Routes.LOGS) }
                )
            }
        }
    }
}

@Composable
private fun XiaomanBottomBar(currentRoute: String, onNavigate: (String) -> Unit) {
    Surface(
        color = XColor.Paper,
        shadowElevation = 18.dp,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(68.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomItem("首页", Icons.Outlined.Home, currentRoute == Routes.HOME, Modifier.weight(1f)) {
                onNavigate(Routes.HOME)
            }
            BottomItem("账本", Icons.Outlined.AccountBalanceWallet, currentRoute == Routes.LEDGER, Modifier.weight(1f)) {
                onNavigate(Routes.LEDGER)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onNavigate(Routes.CHAT) }) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (XColor.isDark) {
                                        listOf(XColor.PineSoft, XColor.PineMist, XColor.Track)
                                    } else {
                                        listOf(XColor.Pine, XColor.Morning, XColor.Wheat)
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "小满", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("小满", style = MaterialTheme.typography.labelSmall, color = if (currentRoute == Routes.CHAT) XColor.Pine else XColor.InkSecondary)
                }
            }
            BottomItem("饮食", Icons.Outlined.Restaurant, currentRoute == Routes.FOOD, Modifier.weight(1f)) {
                onNavigate(Routes.FOOD)
            }
            BottomItem("手账", Icons.Outlined.MenuBook, currentRoute == Routes.JOURNAL, Modifier.weight(1f)) {
                onNavigate(Routes.JOURNAL)
            }
        }
    }
}

@Composable
private fun BottomItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val alpha by animateFloatAsState(if (selected) 1f else 0.45f, animationSpec = tween(150), label = "navAlpha")
    val indicator by animateColorAsState(
        targetValue = if (selected) XColor.PineSoft else Color.Transparent,
        animationSpec = tween(150),
        label = "navIndicator"
    )
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(width = 38.dp, height = 26.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(indicator),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = XColor.Pine.copy(alpha = alpha), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = XColor.Pine.copy(alpha = alpha)
        )
    }
}
