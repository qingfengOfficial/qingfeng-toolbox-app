package com.toolbox.allinone.ui

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.media.MediaPlayerRoute
import com.toolbox.allinone.media.MediaPlayerScreen
import com.toolbox.allinone.media.MusicHomeScreen
import com.toolbox.allinone.media.MusicLibraryScreen
import com.toolbox.allinone.media.RadioScreen
import com.toolbox.allinone.media.MusicRouteTheme
import com.toolbox.allinone.core.androidUiProfile
import com.toolbox.allinone.core.storage.safeString
import com.toolbox.allinone.ui.animation.*
import com.toolbox.allinone.ui.screens.*
import com.toolbox.allinone.ui.theme.*
import androidx.compose.ui.graphics.graphicsLayer
import dev.chrisbanes.haze.hazeSource
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop


import kotlin.math.abs
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator

private fun isFullScreenFeatureRoute(route: String): Boolean {
    val exactRoutes = setOf(
        QfRoutes.READER_HUB,
        Screen.GlobalSearch.route,
        Screen.Workbench.route,
        Screen.BackupRestore.route,
        QfRoutes.VIDEO_CENTER,
        QfRoutes.ONLINE_CINEMA,
        QfRoutes.VIDEO_TOOLKIT,
        QfRoutes.MUSIC_LIBRARY,
        QfRoutes.MUSIC_RANKINGS,
        QfRoutes.MUSIC_RECOMMENDATIONS,
        QfRoutes.LOCAL_PLAYLISTS,
        QfRoutes.PLAYLIST_DETAIL,
        QfRoutes.MUSIC_HISTORY,
        QfRoutes.MUSIC_DOWNLOADS,
        MediaPlayerRoute.pattern,
        QfRoutes.FILE_SHARE,
        QfRoutes.CLOUD_DRIVE,
        QfRoutes.PAN_RESOLVER,
        QfRoutes.FILE_BROWSER,
        QfRoutes.FILE_CLEANER,
        QfRoutes.APK_ANALYZER,
        QfRoutes.FILE_INSIGHTS,
        QfRoutes.CONVERSION_TASKS,
        QfRoutes.BATCH_TASKS,
        QfRoutes.TASK_CENTER,
        QfRoutes.RECENT_OPERATIONS,
        QfRoutes.DATA_CENTER,
        QfRoutes.DIAGNOSTICS,
        QfRoutes.SYSTEM_LOGS,
        QfRoutes.LOG_CONSOLE,
        QfRoutes.DESIGN_PREVIEW,
        QfRoutes.OPEN_SOURCE,
        QfRoutes.QUICK_TOOLS,
        Screen.ThemeStudio.route,
        Screen.Notifications.route,
        Screen.Permissions.route,
        Screen.SecretVault.route,
        Screen.Automation.route,
        Screen.Infrared.route,
    )
    return route in exactRoutes ||
        route.startsWith("tool_") ||
        route.startsWith("life_") ||
        route.startsWith("file_") ||
        route.startsWith("media_player") ||
        route.startsWith("music_") ||
        route.startsWith("online_cinema") ||
        route.startsWith("online_playlist/") ||
        route.startsWith("widget_center") ||
        route.startsWith("system_") ||
        route.startsWith("theme_") ||
        route.startsWith("design_")
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
fun MainScreen(
    initialFileRequest: com.toolbox.allinone.ExternalFileRequest? = null,
    initialRoute: String? = null,
    initialRouteToken: Long = 0L
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val context = androidx.compose.ui.platform.LocalContext.current
    val appContainer = remember { AppContainer.from(context) }
    val currentRoute = currentDestination?.route
    val prefs = remember { com.toolbox.allinone.ui.theme.themePrefs(context) }
    var navPreferenceRevision by remember { mutableStateOf(0) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ThemeKeys.NAV_STYLE || key == ThemeKeys.NAV_ITEMS) navPreferenceRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    navPreferenceRevision
    LaunchedEffect(currentRoute) {
        if (!currentRoute.isNullOrBlank()) com.toolbox.allinone.core.AppLogger.i(context, "Navigation", "enter route=$currentRoute")
    }
    LaunchedEffect(initialFileRequest?.token) {
        if (initialFileRequest != null) {
            navController.navigateTyped(QfTypedRoute.FileTools) { launchSingleTop = true }
        }
    }
    LaunchedEffect(initialRoute, initialRouteToken) {
        val route = initialRoute?.takeIf { it.isNotBlank() && it != QfTypedRoute.Home.route } ?: return@LaunchedEffect
        runCatching {
            val typed = QfTypedRoute.fromLegacy(route)
            if (typed != null) {
                navController.navigateTyped(typed) { launchSingleTop = true; restoreState = true }
            } else {
                navController.navigate(route) { launchSingleTop = true; restoreState = true }
            }
        }.onFailure {
            com.toolbox.allinone.core.AppLogger.w(context, "Navigation", "ignored invalid initial route=$route", it)
        }
    }
    val bottomTabs = remember(navPreferenceRevision) { configuredBottomTabs(prefs) }
    // 根 Tab 的访问历史：底部 Tab 之间切换不再一律 popUpTo(首页)，返回时按真实访问顺序回退。
    // 例：首页 → 全部工具 → 记录，返回回到全部工具，再返回才回首页；工具页/详情页仍逐级 pop。
    val rootTabRoutes = remember(bottomTabs) { bottomTabs.map { it.route }.toSet() + qfShellRootRoutes }
    var tabHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingTabEntryRoute by remember { mutableStateOf<String?>(null) }
    fun markRootTabEntry(route: String) {
        pendingTabEntryRoute = route
        val entry = navController.currentBackStackEntry
        if (entry?.destination?.route == route) {
            entry.savedStateHandle[QF_ROOT_TAB_ENTRY_KEY] = true
            pendingTabEntryRoute = null
        }
    }
    fun selectRootTab(route: String) {
        val from = currentRoute
        if (from == route) return
        when {
            route == QfTypedRoute.Home.route -> tabHistory = emptyList()
            from != null && from in rootTabRoutes -> {
                if (tabHistory.lastOrNull() != from) tabHistory = tabHistory + from
            }
        }
        navigateToRootTab(navController, route)
        markRootTabEntry(route)
    }
    fun navigateBackToRootTab(route: String) {
        tabHistory = if (route == QfTypedRoute.Home.route) emptyList() else tabHistory.dropLast(1)
        navigateToRootTab(navController, route)
        markRootTabEntry(route)
    }
    val rootTabBackDispatcher: () -> Boolean = {
        val entry = navController.currentBackStackEntry
        val selectedByTab = entry?.savedStateHandle?.getBoolean(QF_ROOT_TAB_ENTRY_KEY, false) == true
        val previousRoute = navController.previousBackStackEntry?.destination?.route
        val target = tabHistory.lastOrNull()
        if (selectedByTab && previousRoute == QfTypedRoute.Home.route && target != null) {
            navigateBackToRootTab(target)
            true
        } else {
            false
        }
    }
    LaunchedEffect(currentRoute, pendingTabEntryRoute) {
        val target = pendingTabEntryRoute ?: return@LaunchedEffect
        if (currentRoute == target) {
            navController.currentBackStackEntry?.savedStateHandle?.set(QF_ROOT_TAB_ENTRY_KEY, true)
            pendingTabEntryRoute = null
        }
    }
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current
    val motion = qfMotionLanguage()
    val navSlideDivisor = when (motion.flavor) {
        QfMotionFlavor.PAPER -> 18
        QfMotionFlavor.GLASS -> 16
        QfMotionFlavor.IOS -> 22
        QfMotionFlavor.NATIVE -> 24
    }
    val tabEnterScale = motion.enterScale.coerceIn(0.955f, 0.99f)
    val featureEnterScale = (1f - (1f - motion.enterScale) * 0.35f).coerceIn(0.984f, 0.998f)
    val tabExitScale = 1f + (1f - motion.enterScale).coerceAtLeast(0f) * 0.35f
    val featureExitScale = 1f - (1f - motion.enterScale) * 0.22f
    val enterDuration = (motion.navEnterMs * motionScale).toInt().coerceAtLeast(80)
    val exitDuration = (motion.navExitMs * motionScale).toInt().coerceAtLeast(80)
    val navStyle = when (prefs.safeString(ThemeKeys.NAV_STYLE, "glass_capsule")) {
        "glass", "glass_capsule" -> NavigationStyle.GLASS
        "capsule" -> NavigationStyle.CAPSULE
        else -> NavigationStyle.NATIVE
    }
    val qfHazeState = LocalQfHazeState.current
    // R75 #27：backdrop 液态玻璃内容层（NavHost 登记后，底部胶囊用真实 blur + 高光绘制）
    val qfGlassBackdrop = rememberLayerBackdrop()

    // Bottom chrome：①当前路由在自定义底部导航里（含 Calculator/Memo/Health/Device/
    // Infrared/Automation 等原本全屏的工具，被选为根 Tab 时必须保留导航胶囊，否则用户
    // 点进后无路可回）；②Home/Tools/Records/Settings 固定壳层即使被移出 Tab 也保留导航。
    // 未入选 Tab 的全屏工具/详情页仍然沉浸显示。
    val showBottomChrome = remember(currentRoute, bottomTabs) {
        currentRoute != null &&
            (bottomTabs.any { it.route == currentRoute } || currentRoute in qfShellRootRoutes)
    }

    // R126：根 Tab 是平级切换，改用 mochi Page 弹簧（0.42 / 1.00）淡入+轻微缩放，
    // 换目标时继承当前进度；只有进出工具页才用横向滑动，避免“换 Tab 像压栈”。
    val tabSwitchSpec = if (motionEnabled) {
        QfMochiMotion.spec<Float>(QfSpringToken.Page, motionScale)
    } else {
        androidx.compose.animation.core.snap<Float>()
    }
    val isRootTab: (String) -> Boolean = { route -> bottomTabs.any { it.route == route } }
    val haptics = LocalHapticFeedback.current
    val hapticEnabled = LocalHapticEnabled.current
    // 根 Tab 左右顺序：+1 表示向右相邻 Tab（页面从右侧滑入），-1 表示向左相邻 Tab。
    fun rootTabDirection(fromRoute: String?, toRoute: String?): Int {
        val fromIndex = bottomTabs.indexOfFirst { it.route == fromRoute }
        val toIndex = bottomTabs.indexOfFirst { it.route == toRoute }
        return if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
            if (toIndex > fromIndex) 1 else -1
        } else 0
    }
    // 首页（起始页）双击返回退出；其余根 Tab 按访问历史回到上一个 Tab，详情/工具页按各自栈返回。
    // 根 Tab 目的地的返回由 QfRootTabBackScope 在页面内容内注册，优先级高于 NavHost 默认 pop，
    // 页面内部的临时态 BackHandler 更晚注册，仍优先处理（返回先关搜索/选集/编辑态）。
    var lastHomeBackAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(currentRoute) { lastHomeBackAt = 0L }
    BackHandler(enabled = currentRoute == QfTypedRoute.Home.route) {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastHomeBackAt in 0..2000L) {
            (context as? android.app.Activity)?.finish()
        } else {
            lastHomeBackAt = now
            android.widget.Toast.makeText(context, "再按一次退出清风工具箱", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    CompositionLocalProvider(
        LocalQfBottomChromeVisible provides showBottomChrome,
        LocalQfRootTabBackDispatcher provides rootTabBackDispatcher,
    ) {
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        NavHost(
            navController = navController,
            startDestination = QfTypedRoute.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                // 仅在使用玻璃胶囊导航时把页面内容登记为 Haze 源，胶囊内部才能实时模糊/折射背后滚动内容。
                .then(
                    if (showBottomChrome && navStyle == NavigationStyle.GLASS) {
                        Modifier.then(
                            if (qfHazeState != null) Modifier.hazeSource(
                                state = qfHazeState,
                                zIndex = 1f,
                                key = "qf_navhost",
                            ) else Modifier
                        ).layerBackdrop(qfGlassBackdrop)
                    } else Modifier
                ),
            enterTransition = {
                val tabSwitch = isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                val featureTransition = !tabSwitch && (
                    isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                )
                val duration = if (featureTransition) (enterDuration * 0.88f).toInt().coerceIn(90, 620) else enterDuration
                if (!motionEnabled) androidx.compose.animation.EnterTransition.None
                else if (tabSwitch) {
                    val direction = rootTabDirection(initialState.destination.route, targetState.destination.route)
                    val tabDuration = (duration * 0.92f).toInt().coerceIn(140, 460)
                    val scaleSpec = tween<Float>(tabDuration, easing = motion.enterEasing())
                    val fadeSpec = tween<Float>((tabDuration * 0.82f).toInt().coerceAtLeast(80))
                    if (direction == 0) fadeIn(fadeSpec) + scaleIn(initialScale = tabEnterScale, animationSpec = tabSwitchSpec)
                    else slideInHorizontally(
                        initialOffsetX = { width -> if (direction > 0) width else -width },
                        animationSpec = tween(tabDuration, easing = motion.enterEasing())
                    ) + fadeIn(fadeSpec) + scaleIn(initialScale = 0.992f, animationSpec = scaleSpec)
                }
                else fadeIn(animationSpec = tween((duration * 0.86f).toInt().coerceAtLeast(80), easing = LinearOutSlowInEasing)) +
                    slideInHorizontally(
                        // Full-screen tools should feel like entering a workspace, not shifting a card.
                        initialOffsetX = { width -> if (featureTransition) width / (navSlideDivisor * 2) else width / navSlideDivisor },
                        animationSpec = tween(duration, easing = motion.enterEasing())
                    ) +
                    scaleIn(initialScale = featureEnterScale, animationSpec = tween(duration, easing = motion.enterEasing()))
            },
            exitTransition = {
                val tabSwitch = isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                val featureTransition = !tabSwitch && (
                    isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                )
                val duration = if (featureTransition) (exitDuration * 0.88f).toInt().coerceIn(80, 460) else exitDuration
                if (!motionEnabled) androidx.compose.animation.ExitTransition.None
                else if (tabSwitch) {
                    val direction = rootTabDirection(initialState.destination.route, targetState.destination.route)
                    val tabDuration = (duration * 0.92f).toInt().coerceIn(140, 460)
                    val fadeSpec = tween<Float>((tabDuration * 0.82f).toInt().coerceAtLeast(80))
                    if (direction == 0) fadeOut(fadeSpec) + scaleOut(targetScale = tabExitScale, animationSpec = tabSwitchSpec)
                    else slideOutHorizontally(
                        targetOffsetX = { width -> if (direction > 0) -width else width },
                        animationSpec = tween(tabDuration, easing = FastOutLinearInEasing)
                    ) + fadeOut(fadeSpec)
                }
                else fadeOut(animationSpec = tween(duration, easing = FastOutLinearInEasing)) +
                    slideOutHorizontally(
                        targetOffsetX = { width -> if (featureTransition) -width / (navSlideDivisor * 3) else -width / (navSlideDivisor + 6) },
                        animationSpec = tween(duration, easing = LinearOutSlowInEasing)
                    ) +
                    scaleOut(targetScale = featureExitScale, animationSpec = tween(duration, easing = LinearOutSlowInEasing))
            },
            popEnterTransition = {
                val tabSwitch = isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                val featureTransition = !tabSwitch && (
                    isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                )
                val duration = if (featureTransition) (enterDuration * 0.88f).toInt().coerceIn(90, 620) else enterDuration
                if (!motionEnabled) androidx.compose.animation.EnterTransition.None
                else if (tabSwitch) {
                    val direction = rootTabDirection(initialState.destination.route, targetState.destination.route)
                    val tabDuration = (duration * 0.92f).toInt().coerceIn(140, 460)
                    val scaleSpec = tween<Float>(tabDuration, easing = motion.enterEasing())
                    val fadeSpec = tween<Float>((tabDuration * 0.82f).toInt().coerceAtLeast(80))
                    if (direction == 0) fadeIn(fadeSpec) + scaleIn(initialScale = tabEnterScale, animationSpec = tabSwitchSpec)
                    else slideInHorizontally(
                        initialOffsetX = { width -> if (direction > 0) width else -width },
                        animationSpec = tween(tabDuration, easing = motion.enterEasing())
                    ) + fadeIn(fadeSpec) + scaleIn(initialScale = 0.992f, animationSpec = scaleSpec)
                }
                else fadeIn(animationSpec = tween((duration * 0.9f).toInt().coerceAtLeast(80), easing = LinearOutSlowInEasing)) +
                    slideInHorizontally(
                        initialOffsetX = { width -> if (featureTransition) -width / (navSlideDivisor * 2) else -width / navSlideDivisor },
                        animationSpec = tween(duration, easing = motion.enterEasing())
                    ) +
                    scaleIn(initialScale = featureEnterScale, animationSpec = tween(duration, easing = motion.enterEasing()))
            },
            popExitTransition = {
                val tabSwitch = isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                val featureTransition = !tabSwitch && (
                    isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                )
                val duration = if (featureTransition) (exitDuration * 0.88f).toInt().coerceIn(80, 460) else exitDuration
                if (!motionEnabled) androidx.compose.animation.ExitTransition.None
                else if (tabSwitch) {
                    val direction = rootTabDirection(initialState.destination.route, targetState.destination.route)
                    val tabDuration = (duration * 0.92f).toInt().coerceIn(140, 460)
                    val fadeSpec = tween<Float>((tabDuration * 0.82f).toInt().coerceAtLeast(80))
                    if (direction == 0) fadeOut(fadeSpec) + scaleOut(targetScale = tabExitScale, animationSpec = tabSwitchSpec)
                    else slideOutHorizontally(
                        targetOffsetX = { width -> if (direction > 0) -width else width },
                        animationSpec = tween(tabDuration, easing = FastOutLinearInEasing)
                    ) + fadeOut(fadeSpec)
                }
                else fadeOut(animationSpec = tween(duration, easing = FastOutLinearInEasing)) +
                    slideOutHorizontally(
                        targetOffsetX = { width -> if (featureTransition) width / (navSlideDivisor * 3) else width / (navSlideDivisor + 6) },
                        animationSpec = tween(duration, easing = LinearOutSlowInEasing)
                    ) +
                    scaleOut(targetScale = featureExitScale, animationSpec = tween(duration, easing = LinearOutSlowInEasing))
            }
        ) {
            composable(QfTypedRoute.Home.route) { HomeScreen(navController) }
            composable(QfTypedRoute.Weather.route) { QfRootTabBackScope(navController) { WeatherScreenV3() } }
            composable(QfTypedRoute.Clock.route) { QfRootTabBackScope(navController) { ClockScreen() } }
            composable(QfTypedRoute.Calendar.route) { QfRootTabBackScope(navController) { CalendarScreen() } }
            composable(QfTypedRoute.Compass.route) { CompassScreen() }
            composable(QfTypedRoute.Tools.route) { QfRootTabBackScope(navController) { ToolsScreen(navController) } }
            composable(QfTypedRoute.WidgetCenter.route) { com.toolbox.allinone.widget.WidgetCenterScreen(navController) }
            composable(QfTypedRoute.Favorites.route) { QfRootTabBackScope(navController) { FavoritesScreen(navController) } }
            composable(QfTypedRoute.Workbench.route) { WorkbenchScreen(navController) }
            composable(QfTypedRoute.GlobalSearch.route) { entry ->
                val initialQuery = remember(entry) {
                    navController.previousBackStackEntry?.savedStateHandle?.remove<String>("global_search_initial_query").orEmpty()
                }
                GlobalSearchScreen(navController, initialQuery = initialQuery)
            }
            composable(QfTypedRoute.BackupRestore.route) { BackupRestoreScreen(onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.Statistics.route) { QfRootTabBackScope(navController) { StatisticsScreen(navController) } }
            composable(QfTypedRoute.Records.route) { QfRootTabBackScope(navController) { RecordsScreen(navController) } }
            composable(QfTypedRoute.LifeTools.route) { LifeToolsScreen(navController) }
            composable(QfTypedRoute.LifeWishCapsule.route) { WishCapsuleScreen(navController) }
            composable(QfTypedRoute.LifeDecision.route) { DecisionWeightScreen(navController) }
            composable(QfTypedRoute.LifeKnowledgeBase.route) { KnowledgeBaseScreen(navController) }
            composable(QfTypedRoute.LifeWeeklyReview.route) { WeeklyReviewScreen(navController) }
            composable(QfTypedRoute.LifeGrowthTree.route) { GrowthTreeScreen(navController) }
            composable(QfTypedRoute.LifeTimeline.route) { LifeTimelineScreen(navController) }
            composable(QfTypedRoute.LifeVoyagePeriod.route) { com.toolbox.allinone.life.LifeVoyageScreen("period", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageBmi.route) { com.toolbox.allinone.life.LifeVoyageScreen("bmi", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageWoodfish.route) { com.toolbox.allinone.life.LifeVoyageScreen("woodfish", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageLifegrid.route) { com.toolbox.allinone.life.LifeVoyageScreen("lifegrid", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageAlmanac.route) { com.toolbox.allinone.life.LifeVoyageScreen("almanac", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyagePerpetual.route) { com.toolbox.allinone.life.LifeVoyageScreen("perpetual", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageKinship.route) { com.toolbox.allinone.life.LifeVoyageScreen("kinship", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageDanmaku.route) { com.toolbox.allinone.life.LifeVoyageScreen("danmaku", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageScoreboard.route) { com.toolbox.allinone.life.LifeVoyageScreen("scoreboard", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageSubscription.route) { com.toolbox.allinone.life.LifeVoyageScreen("subscription", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageStopwatch.route) { com.toolbox.allinone.life.LifeVoyageScreen("stopwatch", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageRecipe.route) { com.toolbox.allinone.life.LifeVoyageScreen("recipe", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageExtras.route) { com.toolbox.allinone.life.LifeVoyageScreen("extras", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageDailyBrief.route) { com.toolbox.allinone.life.LifeVoyageScreen("daily_brief", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageTodayInHistory.route) { com.toolbox.allinone.life.LifeVoyageScreen("today_in_history", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageHotboard.route) { com.toolbox.allinone.life.LifeVoyageScreen("hotboard", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageGoldPrice.route) { com.toolbox.allinone.life.LifeVoyageScreen("gold_price", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageOilPrice.route) { com.toolbox.allinone.life.LifeVoyageScreen("oil_price", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeVoyageRailway.route) { com.toolbox.allinone.life.LifeVoyageScreen("railway", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeSkillZiwei.route) { com.toolbox.allinone.life.LifeSkillScreen("ziwei", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeSkillNajia.route) { com.toolbox.allinone.life.LifeSkillScreen("najia", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeSkillIngredient.route) { com.toolbox.allinone.life.LifeSkillScreen("ingredient", onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LifeTool.PATTERN) { entry ->
                val toolId = entry.arguments?.getString("toolId")
                if (!toolId.isNullOrBlank()) {
                    com.toolbox.allinone.lifetools.LifeToolWorkspaceScreen(navController, toolId)
                } else {
                    navController.popBackStack()
                }
            }
            composable(QfTypedRoute.Infrared.route) { QfRootTabBackScope(navController) { InfraredRemoteScreen(navController) } }
            composable(QfTypedRoute.ToolIndex.route) { ToolIndexScreen(navController) }
            composable(
                route = QfTypedRoute.ToolHub.PATTERN,
                arguments = listOf(androidx.navigation.navArgument("hubId") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) { entry ->
                ToolHubScreen(navController, entry.arguments?.getString("hubId"))
            }
            composable(QfTypedRoute.ToolManager.route) { ToolManagerScreen(navController) }
            composable(QfTypedRoute.ToolTodo.route) { TodoScreen(navController) }
            composable(QfTypedRoute.ToolCountdown.route) { CountdownScreen(navController) }
            composable(QfTypedRoute.ToolPomodoro.route) { PomodoroScreen(navController) }
            composable(QfTypedRoute.ToolNoise.route) { WhiteNoiseScreen(navController) }
            composable(QfTypedRoute.ToolRadio.route) { RadioScreen(navController) }
            composable(QfTypedRoute.ToolGarbageSort.route) { GarbageSortScreen(navController) }
            composable(QfTypedRoute.ToolBazi.route) { BaziScreen(navController) }
            composable(QfTypedRoute.QuickTools.route) { QuickToolPickerScreen(navController) }
            composable(QfTypedRoute.ToolInfrared.route) { InfraredRemoteScreen(navController) }
            composable(QfTypedRoute.Settings.route) { QfRootTabBackScope(navController) { SettingsScreen(
                onOpenThemeStudio = { navController.navigateTyped(QfTypedRoute.ThemeStudio) },
                onOpenLogs = { navController.navigateTyped(QfTypedRoute.SystemLogs) },
                onOpenLogConsole = { navController.navigateTyped(QfTypedRoute.LogConsole) },
                onOpenNotifications = { navController.navigateTyped(QfTypedRoute.Notifications) },
                onOpenPermissions = { navController.navigateTyped(QfTypedRoute.Permissions) },
                onOpenSecretVault = { navController.navigateTyped(QfTypedRoute.SecretVault) },
                onOpenAutomation = { navController.navigateTyped(QfTypedRoute.Automation) },
                onOpenDesignPreview = { navController.navigateTyped(QfTypedRoute.DesignPreview) },
                onOpenMochiGallery = { navController.navigateTyped(QfTypedRoute.MochiGallery) },
                onOpenBackupRestore = { navController.navigateTyped(QfTypedRoute.BackupRestore) },
                onOpenOpenSource = { navController.navigateTyped(QfTypedRoute.OpenSource) },
                onOpenDiagnostics = { navController.navigateTyped(QfTypedRoute.Diagnostics) },
                onOpenNetworkDiagnostics = { navController.navigateTyped(QfTypedRoute.NetworkDiag) },
                onOpenDeviceInfo = { navController.navigateTyped(QfTypedRoute.ToolDevice) },
                onOpenDataCenter = { navController.navigateTyped(QfTypedRoute.DataCenter) },
                onOpenInfrared = { navController.navigateTyped(QfTypedRoute.ToolInfrared) },
            ) } }
            composable(QfTypedRoute.DesignPreview.route) { DesignSystemPreviewScreen(onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.MochiGallery.route) { MochiGalleryScreen(onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.OpenSource.route) { OpenSourceScreen(onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.ThemeStudio.route) { ThemeStudioScreen(onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.Notifications.route) { NotificationCenterScreen(navController) }
            composable(QfTypedRoute.Permissions.route) { PermissionCenterScreen(navController) }
            composable(QfTypedRoute.SecretVault.route) { SecretVaultScreen(navController) }
            composable(QfTypedRoute.SystemLogs.route) { ErrorLogScreen(onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.LogConsole.route) { LogConsoleScreen(onBack = { navController.popBackStack() }) }
            composable(QfTypedRoute.Automation.route) { QfRootTabBackScope(navController) { com.toolbox.allinone.automation.AutomationScreen(navController) } }
            composable(QfTypedRoute.Calculator.route) { QfRootTabBackScope(navController) { CalculatorScreen(navController) } }
            composable(QfTypedRoute.ToolConverter.route) { ConverterScreen(navController) }
            composable(QfTypedRoute.ToolCurrency.route) { CurrencyScreen(navController) }
            composable(QfTypedRoute.ToolRandom.route) { RandomScreen(navController) }
            composable(QfTypedRoute.ToolText.route) { TextToolsScreen(navController) }
            composable(QfTypedRoute.FileTools.route) { com.toolbox.allinone.filetools.FileToolsScreen(navController, initialUri = initialFileRequest?.uri, initialUriToken = initialFileRequest?.token) }
            composable(QfTypedRoute.PdfToolbox.route) { com.toolbox.allinone.filetools.PdfToolboxScreen(navController) }
            composable(QfTypedRoute.ImageToolbox.route) { com.toolbox.allinone.filetools.ImageToolboxScreen(navController) }
            composable(QfTypedRoute.DocScan.route) { com.toolbox.allinone.filetools.DocScanScreen(navController) }
            composable(QfTypedRoute.ExcelPdf.route) { com.toolbox.allinone.filetools.ExcelPdfScreen(navController) }
            composable(QfTypedRoute.BatchTasks.route) { com.toolbox.allinone.filetools.BatchTaskScreen(navController) }
            composable(QfTypedRoute.TaskCenter.route) { TaskCenterScreen(navController) }
            composable(QfTypedRoute.RecentOperations.route) { RecentOperationsScreen(navController) }
            composable(QfTypedRoute.DataCenter.route) { DataCenterScreen(navController) }
            composable(QfTypedRoute.Diagnostics.route) { DiagnosticScreen(navController) }
            composable(QfTypedRoute.FileShare.route) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }
            composable(QfTypedRoute.CloudLanShare.route) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }
            composable(QfTypedRoute.PanResolver.route) { com.toolbox.allinone.filetools.panresolver.PanResolverScreen(navController) }
            composable(QfTypedRoute.FileBrowser.route) { com.toolbox.allinone.filetools.FileBrowserScreen(navController) }
            composable(com.toolbox.allinone.filetools.FileReaderRoute.pattern) { entry ->
                val payload = entry.arguments?.getString("payload")
                val uri = payload?.let { com.toolbox.allinone.filetools.FileReaderRoute.decode(it) }
                if (uri != null) {
                    com.toolbox.allinone.reader.ReaderScreen(navController, uri)
                } else {
                    navController.popBackStack()
                }
            }
            composable(com.toolbox.allinone.filetools.FileViewerRoute.pattern) { entry ->
                val payload = entry.arguments?.getString("payload")
                val uri = payload?.let { com.toolbox.allinone.filetools.FileViewerRoute.decode(it) }
                if (uri != null) {
                    com.toolbox.allinone.filetools.FilePreviewScreen(navController, uri)
                } else {
                    navController.popBackStack()
                }
            }
            composable(com.toolbox.allinone.filetools.ApkAnalyzerRoute.pattern) { entry ->
                val payload = entry.arguments?.getString("payload")
                val uri = payload?.let { com.toolbox.allinone.filetools.ApkAnalyzerRoute.decode(it) }
                if (uri != null) {
                    com.toolbox.allinone.filetools.ApkAnalyzerScreen(navController, initialUri = uri)
                } else {
                    navController.popBackStack()
                }
            }
            composable(com.toolbox.allinone.imageviewer.ImageViewerRoute.pattern) { entry ->
                val payload = entry.arguments?.getString("payload")
                val uri = payload?.let { com.toolbox.allinone.imageviewer.ImageViewerRoute.decode(it) }
                if (uri != null) {
                    com.toolbox.allinone.imageviewer.ImageViewerScreen(navController, uri)
                } else {
                    navController.popBackStack()
                }
            }
            composable(QfTypedRoute.ReaderHub.route) { com.toolbox.allinone.reader.ReaderHubScreen(navController) }
            composable(QfTypedRoute.VideoCenter.route) { com.toolbox.allinone.media.VideoCenterScreen(navController) }
            composable(QfTypedRoute.OnlineCinema.route) {
                com.toolbox.allinone.media.onlinecinema.OnlineCinemaScreen(navController)
            }
            composable(QfTypedRoute.VideoToolkit.route) {
                com.toolbox.allinone.media.videotools.VideoToolkitScreen(navController)
            }
            composable(QfTypedRoute.AudioToolkit.route) {
                com.toolbox.allinone.media.audio.AudioToolkitScreen(navController)
            }
            composable(QfTypedRoute.ToolExifClean.route) {
                com.toolbox.allinone.security.ExifCleanScreen(onBack = { navController.popBackStack() })
            }
            composable(QfTypedRoute.ToolCollageMaker.route) {
                com.toolbox.allinone.media.CollageMakerScreen(onBack = { navController.popBackStack() })
            }
            composable(QfTypedRoute.ToolDictionary.route) {
                com.toolbox.allinone.texttools.DictionaryScreen(onBack = { navController.popBackStack() })
            }
            composable(QfTypedRoute.ToolHanziStrokes.route) {
                com.toolbox.allinone.texttools.HanziStrokeScreen(onBack = { navController.popBackStack() })
            }
            composable(QfTypedRoute.ToolOfficeLegacy.route) {
                com.toolbox.allinone.filetools.OfficeLegacyScreen(onBack = { navController.popBackStack() })
            }
            composable(QfTypedRoute.ToolCalendarPager.route) {
                com.toolbox.allinone.ui.screens.KizitonwoseCalendarScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "${QfRoutes.ONLINE_CINEMA_PLAY}?token={token}&title={title}&live={live}&series={series}&film={film}&kind={kind}&resume={resume}",
                arguments = listOf(
                    androidx.navigation.navArgument("token") { defaultValue = "" },
                    androidx.navigation.navArgument("title") { defaultValue = "" },
                    androidx.navigation.navArgument("live") { defaultValue = "false" },
                    androidx.navigation.navArgument("series") { defaultValue = "" },
                    androidx.navigation.navArgument("film") { defaultValue = "" },
                    androidx.navigation.navArgument("kind") { defaultValue = "" },
                    androidx.navigation.navArgument("resume") { defaultValue = "0" },
                ),
            ) { entry ->
                com.toolbox.allinone.media.onlinecinema.OnlineCinemaPlayerScreen(
                    navController = navController,
                    encodedUrl = entry.arguments?.getString("token").orEmpty(),
                    encodedTitle = entry.arguments?.getString("title").orEmpty(),
                    live = entry.arguments?.getString("live")?.toBoolean() == true,
                    encodedSeries = entry.arguments?.getString("series").orEmpty(),
                    encodedFilm = entry.arguments?.getString("film").orEmpty(),
                    watchKind = entry.arguments?.getString("kind").orEmpty(),
                    resumeMs = entry.arguments?.getString("resume")?.toLongOrNull() ?: 0L,
                )
            }
            composable(
                route = "${QfRoutes.SHORT_DRAMA_PLAY}?payload={payload}&title={title}&index={index}",
                arguments = listOf(
                    androidx.navigation.navArgument("payload") { defaultValue = "" },
                    androidx.navigation.navArgument("title") { defaultValue = "" },
                    androidx.navigation.navArgument("index") { defaultValue = "0" },
                ),
            ) { entry ->
                com.toolbox.allinone.media.VideoShortDramaScreen(
                    navController = navController,
                    payload = entry.arguments?.getString("payload").orEmpty(),
                    encodedTitle = entry.arguments?.getString("title").orEmpty(),
                    startIndex = entry.arguments?.getString("index")?.toIntOrNull() ?: 0,
                )
            }
            composable(QfTypedRoute.MusicLibrary.route) { MusicHomeScreen(navController, appContainer) }
            // 音乐搜索页（独立全屏：搜索历史 + 实时联想 + 结果列表），包音乐配色
            composable(
                route = "music_search?kw={kw}",
                arguments = listOf(androidx.navigation.navArgument("kw") { defaultValue = "" }),
            ) { entry ->
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicSearchScreen(
                        navController = navController,
                        initialKeyword = entry.arguments?.getString("kw").orEmpty(),
                        appContainer = appContainer,
                    )
                }
            }
            // 音乐二级页面统一包音乐配色，避免跳转后主题割裂。
            composable(QfTypedRoute.MusicRecognize.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicRecognizeScreen(navController)
                }
            }
            composable(QfTypedRoute.MusicRankings.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicRankingsScreen(navController, appContainer)
                }
            }
            composable(QfTypedRoute.MusicRecommendations.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicPlaylistRecommendationsScreen(navController)
                }
            }
            composable(QfTypedRoute.MusicAlbum.PATTERN) { entry ->
                val catalogId = entry.arguments?.getString("catalogId")?.toLongOrNull()
                if (catalogId != null) {
                    MusicRouteTheme {
                        com.toolbox.allinone.media.MusicCatalogDetailScreen(
                            navController = navController,
                            type = com.toolbox.allinone.media.MusicSearchType.ALBUM,
                            catalogId = catalogId,
                        )
                    }
                } else navController.popBackStack()
            }
            composable(QfTypedRoute.MusicArtist.PATTERN) { entry ->
                val catalogId = entry.arguments?.getString("catalogId")?.toLongOrNull()
                if (catalogId != null) {
                    MusicRouteTheme {
                        com.toolbox.allinone.media.MusicCatalogDetailScreen(
                            navController = navController,
                            type = com.toolbox.allinone.media.MusicSearchType.ARTIST,
                            catalogId = catalogId,
                        )
                    }
                } else navController.popBackStack()
            }
            composable(QfTypedRoute.OnlinePlaylist.PATTERN) { entry ->
                val playlistId = entry.arguments?.getString("playlistId")?.toLongOrNull()
                if (playlistId != null) {
                    MusicRouteTheme {
                        com.toolbox.allinone.media.OnlinePlaylistScreenHost(navController, playlistId)
                    }
                } else {
                    navController.popBackStack()
                }
            }
            composable(QfTypedRoute.LocalPlaylists.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.PlaylistListScreen(navController)
                }
            }
            // MUSIC_CLOUD 独立路由已删除：收藏页作为 CLOUD Tab 内嵌于 MusicHomeScreen（B 方案收口），
            // 不再保留双渲染入口，避免同一页面两条路径两种外壳
            composable(QfTypedRoute.MusicHistory.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicHistoryScreen(navController, appContainer)
                }
            }
            composable(QfTypedRoute.MusicDaily.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicDailyScreen(navController, appContainer)
                }
            }
            composable(QfTypedRoute.MusicReport.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicReportScreen(navController, appContainer)
                }
            }
            composable(QfTypedRoute.MusicProfile.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicProfileScreen(navController, appContainer)
                }
            }
            composable(QfTypedRoute.MusicDownloads.route) {
                MusicRouteTheme {
                    com.toolbox.allinone.media.MusicDownloadScreen(navController)
                }
            }
            composable(QfTypedRoute.PlaylistDetail.PATTERN) { entry ->
                val playlistId = entry.arguments?.getString("playlistId")
                if (!playlistId.isNullOrBlank()) {
                    MusicRouteTheme {
                        com.toolbox.allinone.media.PlaylistDetailScreen(navController, playlistId)
                    }
                } else {
                    navController.popBackStack()
                }
            }
            composable(MediaPlayerRoute.pattern) {
                // 播放器纳入音乐模块独立主题作用域：包音乐配色，使播放器跟随音乐主题
                // （否则注册在全局 NavHost 时跳出 musicColorScheme 作用域，配色与迷你条/导航割裂）
                MusicRouteTheme {
                    // uri 优先取路由暂存的（FilePreview 等直接场景），否则播放器内部回退到 MediaState.uri
                    val uri = MediaPlayerRoute.consumeUri()
                    if (uri != null) {
                        MediaPlayerScreen(navController, uri)
                    } else {
                        MediaPlayerScreen(navController)
                    }
                }
            }
            composable(com.toolbox.allinone.filetools.FileViewerRoute.legacyPattern) { entry ->
                val payload = entry.arguments?.getString("payload")
                val uri = payload?.let { com.toolbox.allinone.filetools.FileViewerRoute.decode(it) }
                if (uri != null) {
                    com.toolbox.allinone.filetools.FilePreviewScreen(navController, uri)
                } else {
                    navController.popBackStack()
                }
            }
            composable(QfTypedRoute.FileCleaner.route) { com.toolbox.allinone.filetools.FileCleanerScreen(navController) }
            composable(QfTypedRoute.ApkAnalyzer.route) { com.toolbox.allinone.filetools.ApkAnalyzerScreen(navController) }
            composable(QfTypedRoute.FileInsights.route) { com.toolbox.allinone.filetools.FileInsightsScreen(navController) }
            composable(QfTypedRoute.ConversionTasks.route) { com.toolbox.allinone.filetools.ConversionTaskScreen(navController) }
            composable(QfTypedRoute.ToolPassword.route) { PasswordScreen(navController) }
            composable(QfTypedRoute.Memo.route) { QfRootTabBackScope(navController) { MemoScreen(navController) } }
            composable(QfTypedRoute.ToolQrcode.route) { QRCodeScreen(navController) }
            composable(QfTypedRoute.ToolLevel.route) { LevelScreen(navController) }
            composable(QfTypedRoute.ToolTimer.route) { TimerScreen(navController) }
            composable(QfTypedRoute.ToolFlash.route) { FlashScreen(navController) }
            composable(QfTypedRoute.ToolDate.route) { DateScreen(navController) }
            composable(QfTypedRoute.ToolMagnifier.route) { MagnifierScreen(navController) }
            composable(QfTypedRoute.ToolDevice.route) { QfRootTabBackScope(navController) { DeviceScreen(navController) } }
            composable(QfTypedRoute.AppSearch.route) { AppSearchScreen(navController) }
            composable(QfTypedRoute.ToolSpeed.route) { SpeedScreen(navController) }
            composable(QfTypedRoute.NetworkDiag.route) { NetworkDiagnosticsScreen(navController) }
            composable(QfTypedRoute.ReaderSourceCenter.route) { com.toolbox.allinone.reader.ReaderSourceCenterScreen(navController) }
            composable(QfTypedRoute.ToolHealth.route) { QfRootTabBackScope(navController) { HealthScreen(navController) } }
        }

        // 主题签名层：只画不拦截输入；暖纸墨晕 / 玻璃扫光，iOS 与原生不额外叠加
        QfRouteSignatureOverlay(trigger = currentRoute)

        // 悬浮导航层：真正的悬浮窗式 — 元素各自独立覆盖在内容之上，不挤占内容布局
        if (showBottomChrome) {
            // 全局任务条（有任务时悬浮在导航上方）
            GlobalTaskStrip(
                appContainer = appContainer,
                onOpen = { navController.navigateTyped(QfTypedRoute.BatchTasks) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-68).dp),
            )

            // 底部导航（悬浮胶囊，居中）。左右滑动只在这个导航栏区域生效：
            // 松手时按「位移 ≥44dp 或轻扫速度 ≥420dp/s」切到相邻根 Tab，避免拖到一半误切、也允许反悔拖回。
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .pointerInput(currentRoute, bottomTabs, hapticEnabled) {
                        val distanceThreshold = 44.dp.toPx()
                        val flingThreshold = 420.dp.toPx()
                        var totalDrag = 0f
                        var velocity = 0f
                        var lastDragTime = 0L
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDrag = 0f
                                velocity = 0f
                                lastDragTime = 0L
                            },
                            onDragCancel = {
                                totalDrag = 0f
                                velocity = 0f
                                lastDragTime = 0L
                            },
                            onDragEnd = {
                                val fling = abs(velocity) >= flingThreshold
                                val distance = abs(totalDrag) >= distanceThreshold
                                if (fling || distance) {
                                    val direction = if (fling) velocity else totalDrag
                                    val currentIndex = bottomTabs.indexOfFirst { it.route == currentRoute }
                                    val step = if (direction < 0f) 1 else -1
                                    val target = if (currentIndex >= 0) bottomTabs.getOrNull(currentIndex + step) else null
                                    if (target != null) {
                                        if (hapticEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        selectRootTab(target.route)
                                    }
                                }
                                totalDrag = 0f
                                velocity = 0f
                                lastDragTime = 0L
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                totalDrag += dragAmount
                                val now = change.uptimeMillis
                                if (lastDragTime > 0L) {
                                    val dt = (now - lastDragTime).coerceAtLeast(1L)
                                    val instant = dragAmount * 1000f / dt.toFloat()
                                    velocity = velocity * 0.65f + instant * 0.35f
                                } else {
                                    velocity = 0f
                                }
                                lastDragTime = now
                            },
                        )
                    }
                    .navigationBarsPadding()
                    .padding(bottom = if (navStyle == NavigationStyle.NATIVE) 0.dp else 10.dp),
                contentAlignment = Alignment.Center
            ) {
                when (navStyle) {
                    NavigationStyle.CAPSULE -> CapsuleNavigationBar(
                        currentDestination = currentDestination,
                        tabs = bottomTabs,
                        onNavigate = { route -> selectRootTab(route) }
                    )
                    NavigationStyle.GLASS -> LiquidCapsuleNav(
                        tabs = bottomTabs,
                        currentRoute = currentRoute,
                        onNavigate = { route -> selectRootTab(route) },
                        backdrop = qfGlassBackdrop,
                    )
                    NavigationStyle.NATIVE -> NativeNavigationBar(currentDestination, { route -> selectRootTab(route) }, bottomTabs)
                }
            }
        }
    }
    }
}

@Composable
private fun GlobalTaskStrip(appContainer: AppContainer, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val conversion by appContainer.conversionTasks.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val batch by appContainer.batchTasks.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val runningConversion = conversion.firstOrNull { it.status == "RUNNING" || it.status == "QUEUED" }
    val runningBatch = batch.firstOrNull { it.status == "RUNNING" || it.status == "QUEUED" }
    val failedConversion = conversion.firstOrNull { it.status == "FAILED" }
    val failedBatch = batch.firstOrNull { it.status == "FAILED" }
    val title = runningBatch?.title ?: runningConversion?.sourceName ?: failedBatch?.title ?: failedConversion?.sourceName
    val progress = runningBatch?.progress ?: runningConversion?.progress
    val failed = runningBatch == null && runningConversion == null && (failedBatch != null || failedConversion != null)
    if (title != null && (progress != null || failed)) {
        val themeStyle = LocalThemeStyle.current
        val dark = LocalThemeDark.current
        val stripGlass = qfGlassSpec(QfGlassGrade.REGULAR)
        // R125：iOS 分组卡 26dp 连续圆角；玻璃主题的浮动任务条走 Regular 中性玻璃（允许浮层阴影）。
        val stripShape = when (themeStyle) {
            ThemeStyle.GLASS -> QfShapes26.card
            ThemeStyle.IOS -> QfShapes26.section
            ThemeStyle.GOOGLE -> RoundedCornerShape(16.dp)
            ThemeStyle.VOYAGE -> RoundedCornerShape(24.dp)
            else -> RoundedCornerShape(16.dp)
        }
        val stripSurface = when (themeStyle) {
            ThemeStyle.GLASS -> qfGlassBaseColor(dark).copy(alpha = stripGlass.surfaceAlpha)
            ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.surfaceContainer
            ThemeStyle.IOS -> MaterialTheme.colorScheme.surface
            ThemeStyle.VOYAGE -> QfVoyagePalette.card(dark)
            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        }
        val stripBorder = when (themeStyle) {
            ThemeStyle.GLASS -> qfGlassHairlineColor(QfGlassGrade.REGULAR, dark)
            ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
            // iOS 分组卡无装饰描边。
            ThemeStyle.IOS -> androidx.compose.ui.graphics.Color.Transparent
            ThemeStyle.VOYAGE -> QfVoyagePalette.line(dark)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        }
        val stripShadow = when (themeStyle) {
            ThemeStyle.GLASS -> stripGlass.shadowElevation
            else -> 0.dp
        }
        androidx.compose.material3.Surface(
            modifier = modifier
                .wrapContentWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 12.dp, vertical = 3.dp)
                .clickable(onClick = onOpen),
            shape = stripShape,
            color = if (failed) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f) else stripSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, if (failed) MaterialTheme.colorScheme.error.copy(alpha = 0.38f) else stripBorder),
            shadowElevation = stripShadow
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (failed) Icons.Default.ErrorOutline else Icons.Default.PendingActions, null, Modifier.size(17.dp), tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(7.dp))
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    Text(if (failed) "任务失败" else "$progress%", style = MaterialTheme.typography.labelSmall, color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                }
                if (failed) {
                    Text("打开任务中心查看失败原因并重试", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                } else {
                    LinearProgressIndicator(progress = { com.toolbox.allinone.ui.animation.safeProgress((progress ?: 0) / 100f) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/**
 * 底栏图标：被选中时从 0.86 弹到 1（spring ζ0.42），回退时静默复位。
 * 只做图标，不动指示器与标签宽度，避免和现有胶囊动画抢节奏。
 */
@Composable
private fun PopNavIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tint: androidx.compose.ui.graphics.Color,
    size: androidx.compose.ui.unit.Dp,
) {
    val feel = com.toolbox.allinone.feel.rememberFeelConfig()
    val pop = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && feel.enabled) {
            pop.snapTo(0.86f)
            pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 650f))
        } else {
            pop.snapTo(1f)
        }
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
    )
}

@Composable
private fun NativeNavigationBar(
    currentDestination: androidx.navigation.NavDestination?,
    onNavigate: (String) -> Unit,
    tabs: List<Screen>,
    transparent: Boolean = false
) {
    val background = if (isLiquidGlassTheme() || transparent) {
        MaterialTheme.colorScheme.surface.copy(alpha = if (androidUiProfile().hasBlurRenderEffect) 0.88f else 0.96f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    NavigationBar(
        containerColor = background,
        tonalElevation = if (transparent || isLiquidGlassTheme()) 0.dp else 1.dp
    ) {
        tabs.take(5).forEach { screen ->
            val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
            NavigationBarItem(
                icon = {
                    PopNavIcon(
                        icon = screen.icon,
                        selected = selected,
                        tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 24.dp,
                    )
                },
                label = { Text(screen.title, maxLines = 1) },
                selected = selected,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                onClick = { onNavigate(screen.route) }
            )
        }
    }
}


@Composable
private fun CapsuleNavigationContent(
    currentDestination: androidx.navigation.NavDestination?,
    navController: androidx.navigation.NavHostController,
    tabs: List<Screen>
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 7.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.take(5).forEach { screen ->
            val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
            CapsuleNavItem(
                modifier = Modifier
                    .weight(if (selected) 1.65f else 1f)
                    .height(48.dp),
                icon = screen.icon,
                title = screen.title,
                selected = selected
            ) {
                navigateToRootTab(navController, screen.route)
            }
        }
    }
}

@Composable
private fun CapsuleNavigationBar(
    currentDestination: androidx.navigation.NavDestination?,
    onNavigate: (String) -> Unit,
    tabs: List<Screen>
) {
    val profile = androidUiProfile()
    val shape = RoundedCornerShape(28.dp)
    Surface(
        modifier = Modifier
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(min = 280.dp, max = 410.dp)
            .padding(bottom = 5.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (profile.hasBlurRenderEffect) 0.70f else 0.94f),
        tonalElevation = 0.dp,
        shadowElevation = if (profile.hasBlurRenderEffect) 14.dp else 6.dp
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            CapsuleNavigationContentForBar(currentDestination, onNavigate, tabs)
        }
    }
}

@Composable
private fun CapsuleNavigationContentForBar(
    currentDestination: androidx.navigation.NavDestination?,
    onNavigate: (String) -> Unit,
    tabs: List<Screen>
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 7.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.take(5).forEach { screen ->
            val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
            CapsuleNavItem(
                modifier = Modifier
                    .weight(if (selected) 1.65f else 1f)
                    .height(48.dp),
                icon = screen.icon,
                title = screen.title,
                selected = selected,
                onClick = { onNavigate(screen.route) }
            )
        }
    }
}

@Composable
private fun CapsuleNavItem(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgAlpha by animateFloatAsState(
        if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "capsuleBgAlpha"
    )
    val scale by animateFloatAsState(
        if (selected) 1f else 0.97f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium),
        label = "capsuleScale"
    )
    val labelWidth by animateDpAsState(
        if (selected) (title.length.coerceIn(2, 4) * 14).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        label = "capsuleLabelWidth"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        if (bgAlpha > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.17f * bgAlpha),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.11f * bgAlpha)
                            )
                        )
                    )
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f * bgAlpha), CircleShape)
            )
        }
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            PopNavIcon(
                icon = icon,
                selected = selected,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                size = 21.dp,
            )
            if (selected) {
                Text(
                    title,
                    fontSize = 11.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .width(labelWidth)
                )
            }
        }
    }
}
