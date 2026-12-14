package com.toolbox.allinone.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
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
import com.toolbox.allinone.media.musicColorScheme
import com.toolbox.allinone.core.androidUiProfile
import com.toolbox.allinone.ui.animation.*
import com.toolbox.allinone.ui.screens.*
import com.toolbox.allinone.ui.theme.*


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
    initialRoute: String? = null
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
            navController.navigate(Screen.FileTools.route) { launchSingleTop = true }
        }
    }
    LaunchedEffect(initialRoute) {
        val route = initialRoute?.takeIf { it.isNotBlank() && it != Screen.Home.route } ?: return@LaunchedEffect
        runCatching {
            navController.navigate(route) {
                launchSingleTop = true
                restoreState = true
            }
        }.onFailure {
            com.toolbox.allinone.core.AppLogger.w(context, "Navigation", "ignored invalid initial route=$route", it)
        }
    }
    val bottomTabs = remember(navPreferenceRevision) { configuredBottomTabs(prefs) }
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
    val navStyle = when (prefs.getString(ThemeKeys.NAV_STYLE, "glass_capsule")) {
        "glass", "glass_capsule" -> NavigationStyle.GLASS
        "capsule" -> NavigationStyle.CAPSULE
        else -> NavigationStyle.NATIVE
    }

    // Bottom chrome belongs to shell-level destinations only. Full-screen modules and
    // detail tools stay immersive even if a user accidentally adds their route to a custom
    // tab configuration; Back/navigation remains owned by the NavController.
    val showBottomChrome = remember(currentRoute, bottomTabs) {
        currentRoute != null &&
            !isFullScreenFeatureRoute(currentRoute) &&
            bottomTabs.any { it.route == currentRoute }
    }

    // 根 Tab 之间是平级切换，用淡入+轻微缩放；只有进出工具页才用横向滑动，避免“换 Tab 像压栈”。
    val isRootTab: (String) -> Boolean = { route -> bottomTabs.any { it.route == route } }
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            enterTransition = {
                val featureTransition = isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                val duration = if (featureTransition) (enterDuration * 0.88f).toInt().coerceIn(90, 620) else enterDuration
                val tabSwitch = !featureTransition && isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                if (!motionEnabled) androidx.compose.animation.EnterTransition.None
                else if (tabSwitch) fadeIn(animationSpec = tween(duration, easing = LinearOutSlowInEasing)) +
                    scaleIn(initialScale = tabEnterScale, animationSpec = tween(duration, easing = motion.enterEasing()))
                else fadeIn(animationSpec = tween((duration * 0.86f).toInt().coerceAtLeast(80), easing = LinearOutSlowInEasing)) +
                    slideInHorizontally(
                        // Full-screen tools should feel like entering a workspace, not shifting a card.
                        initialOffsetX = { width -> if (featureTransition) width / (navSlideDivisor * 2) else width / navSlideDivisor },
                        animationSpec = tween(duration, easing = motion.enterEasing())
                    ) +
                    scaleIn(initialScale = featureEnterScale, animationSpec = tween(duration, easing = motion.enterEasing()))
            },
            exitTransition = {
                val featureTransition = isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                val duration = if (featureTransition) (exitDuration * 0.88f).toInt().coerceIn(80, 460) else exitDuration
                val tabSwitch = !featureTransition && isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                if (!motionEnabled) androidx.compose.animation.ExitTransition.None
                else if (tabSwitch) fadeOut(animationSpec = tween(duration, easing = FastOutLinearInEasing)) +
                    scaleOut(targetScale = tabExitScale, animationSpec = tween(duration, easing = LinearOutSlowInEasing))
                else fadeOut(animationSpec = tween(duration, easing = FastOutLinearInEasing)) +
                    slideOutHorizontally(
                        targetOffsetX = { width -> if (featureTransition) -width / (navSlideDivisor * 3) else -width / (navSlideDivisor + 6) },
                        animationSpec = tween(duration, easing = LinearOutSlowInEasing)
                    ) +
                    scaleOut(targetScale = featureExitScale, animationSpec = tween(duration, easing = LinearOutSlowInEasing))
            },
            popEnterTransition = {
                val featureTransition = isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                val duration = if (featureTransition) (enterDuration * 0.88f).toInt().coerceIn(90, 620) else enterDuration
                val tabSwitch = !featureTransition && isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                if (!motionEnabled) androidx.compose.animation.EnterTransition.None
                else if (tabSwitch) fadeIn(animationSpec = tween(duration, easing = LinearOutSlowInEasing)) +
                    scaleIn(initialScale = tabEnterScale, animationSpec = tween(duration, easing = motion.enterEasing()))
                else fadeIn(animationSpec = tween((duration * 0.9f).toInt().coerceAtLeast(80), easing = LinearOutSlowInEasing)) +
                    slideInHorizontally(
                        initialOffsetX = { width -> if (featureTransition) -width / (navSlideDivisor * 2) else -width / navSlideDivisor },
                        animationSpec = tween(duration, easing = motion.enterEasing())
                    ) +
                    scaleIn(initialScale = featureEnterScale, animationSpec = tween(duration, easing = motion.enterEasing()))
            },
            popExitTransition = {
                val featureTransition = isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||
                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())
                val duration = if (featureTransition) (exitDuration * 0.88f).toInt().coerceIn(80, 460) else exitDuration
                val tabSwitch = !featureTransition && isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())
                if (!motionEnabled) androidx.compose.animation.ExitTransition.None
                else if (tabSwitch) fadeOut(animationSpec = tween(duration, easing = FastOutLinearInEasing)) +
                    scaleOut(targetScale = tabExitScale, animationSpec = tween(duration, easing = LinearOutSlowInEasing))
                else fadeOut(animationSpec = tween(duration, easing = FastOutLinearInEasing)) +
                    slideOutHorizontally(
                        targetOffsetX = { width -> if (featureTransition) width / (navSlideDivisor * 3) else width / (navSlideDivisor + 6) },
                        animationSpec = tween(duration, easing = LinearOutSlowInEasing)
                    ) +
                    scaleOut(targetScale = featureExitScale, animationSpec = tween(duration, easing = LinearOutSlowInEasing))
            }
        ) {
            composable(Screen.Home.route) { HomeScreen(navController) }
            composable(Screen.Weather.route) { WeatherScreenV3() }
            composable(Screen.Clock.route) { ClockScreen() }
            composable(Screen.Calendar.route) { CalendarScreen() }
            composable(Screen.Compass.route) { CompassScreen() }
            composable(Screen.Tools.route) { ToolsScreen(navController) }
            composable("widget_center") { com.toolbox.allinone.widget.WidgetCenterScreen(navController) }
            composable(Screen.Favorites.route) { FavoritesScreen(navController) }
            composable(Screen.Workbench.route) { WorkbenchScreen(navController) }
            composable(Screen.GlobalSearch.route) { entry ->
                val initialQuery = remember(entry) {
                    navController.previousBackStackEntry?.savedStateHandle?.remove<String>("global_search_initial_query").orEmpty()
                }
                GlobalSearchScreen(navController, initialQuery = initialQuery)
            }
            composable(Screen.BackupRestore.route) { BackupRestoreScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Statistics.route) { StatisticsScreen(navController) }
            composable(Screen.Records.route) { RecordsScreen(navController) }
            composable(QfRoutes.LIFE_TOOLS) { LifeToolsScreen(navController) }
            composable(QfRoutes.LIFE_WISH_CAPSULE) { WishCapsuleScreen(navController) }
            composable(QfRoutes.LIFE_DECISION) { DecisionWeightScreen(navController) }
            composable(QfRoutes.LIFE_KNOWLEDGE_BASE) { KnowledgeBaseScreen(navController) }
            composable(QfRoutes.LIFE_WEEKLY_REVIEW) { WeeklyReviewScreen(navController) }
            composable(QfRoutes.LIFE_GROWTH_TREE) { GrowthTreeScreen(navController) }
            composable(QfRoutes.LIFE_TIMELINE) { LifeTimelineScreen(navController) }
            composable("life_tool/{toolId}") { entry ->
                val toolId = entry.arguments?.getString("toolId")
                if (!toolId.isNullOrBlank()) {
                    com.toolbox.allinone.lifetools.LifeToolWorkspaceScreen(navController, toolId)
                } else {
                    navController.popBackStack()
                }
            }
            composable(Screen.Infrared.route) { InfraredRemoteScreen(navController) }
            composable(QfRoutes.TOOL_INDEX) { ToolIndexScreen(navController) }
            composable(
                route = QfRoutes.TOOL_HUB,
                arguments = listOf(androidx.navigation.navArgument("hubId") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) { entry ->
                ToolHubScreen(navController, entry.arguments?.getString("hubId"))
            }
            composable(QfRoutes.TOOL_MANAGER) { ToolManagerScreen(navController) }
            composable(QfRoutes.TOOL_TODO) { TodoScreen(navController) }
            composable(QfRoutes.TOOL_COUNTDOWN) { CountdownScreen(navController) }
            composable(QfRoutes.TOOL_POMODORO) { PomodoroScreen(navController) }
            composable(QfRoutes.TOOL_NOISE) { WhiteNoiseScreen(navController) }
            composable(QfRoutes.TOOL_GARBAGE_SORT) { GarbageSortScreen(navController) }
            composable(QfRoutes.TOOL_BAZI) { BaziScreen(navController) }
            composable(QfRoutes.QUICK_TOOLS) { QuickToolPickerScreen(navController) }
            composable(QfRoutes.TOOL_INFRARED) { InfraredRemoteScreen(navController) }
            composable(Screen.Settings.route) { SettingsScreen(
                onOpenThemeStudio = { navController.navigate(Screen.ThemeStudio.route) },
                onOpenLogs = { navController.navigate("system_logs") },
                onOpenLogConsole = { navController.navigate(QfRoutes.LOG_CONSOLE) },
                onOpenNotifications = { navController.navigate(Screen.Notifications.route) },
                onOpenPermissions = { navController.navigate(Screen.Permissions.route) },
                onOpenSecretVault = { navController.navigate(Screen.SecretVault.route) },
                onOpenAutomation = { navController.navigate(Screen.Automation.route) },
                onOpenDesignPreview = { navController.navigate(QfRoutes.DESIGN_PREVIEW) },
                onOpenBackupRestore = { navController.navigate(Screen.BackupRestore.route) },
                onOpenOpenSource = { navController.navigate(QfRoutes.OPEN_SOURCE) },
                onOpenDiagnostics = { navController.navigate(QfRoutes.DIAGNOSTICS) },
                onOpenApiDebugger = { navController.navigate(QfRoutes.API_DEBUGGER) },
                onOpenNetworkDiagnostics = { navController.navigate(QfRoutes.NETWORK_DIAG) },
                onOpenDeviceInfo = { navController.navigate(QfRoutes.TOOL_DEVICE) },
                onOpenDataCenter = { navController.navigate(QfRoutes.DATA_CENTER) },
                onOpenInfrared = { navController.navigate(QfRoutes.TOOL_INFRARED) },
            ) }
            composable(QfRoutes.DESIGN_PREVIEW) { DesignSystemPreviewScreen(onBack = { navController.popBackStack() }) }
            composable(QfRoutes.OPEN_SOURCE) { OpenSourceScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.ThemeStudio.route) { ThemeStudioScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Notifications.route) { NotificationCenterScreen(navController) }
            composable(Screen.Permissions.route) { PermissionCenterScreen(navController) }
            composable(Screen.SecretVault.route) { SecretVaultScreen(navController) }
            composable(QfRoutes.SYSTEM_LOGS) { ErrorLogScreen(onBack = { navController.popBackStack() }) }
            composable(QfRoutes.LOG_CONSOLE) { LogConsoleScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Automation.route) { com.toolbox.allinone.automation.AutomationScreen(navController) }
            composable("tool_calc") { CalculatorScreen(navController) }
            composable(QfRoutes.TOOL_CONVERTER) { ConverterScreen(navController) }
            composable(QfRoutes.TOOL_CURRENCY) { CurrencyScreen(navController) }
            composable(QfRoutes.TOOL_RANDOM) { RandomScreen(navController) }
            composable(QfRoutes.TOOL_TEXT) { TextToolsScreen(navController) }
            composable("file_tools") { com.toolbox.allinone.filetools.FileToolsScreen(navController, initialUri = initialFileRequest?.uri, initialUriToken = initialFileRequest?.token) }
            composable(QfRoutes.PDF_TOOLBOX) { com.toolbox.allinone.filetools.PdfToolboxScreen(navController) }
            composable(QfRoutes.IMAGE_TOOLBOX) { com.toolbox.allinone.filetools.ImageToolboxScreen(navController) }
            composable(QfRoutes.PHONE_LAB) { PhoneLabScreen(navController) }
            composable(QfRoutes.DOC_SCAN) { com.toolbox.allinone.filetools.DocScanScreen(navController) }
            composable(QfRoutes.EXCEL_PDF) { com.toolbox.allinone.filetools.ExcelPdfScreen(navController) }
            composable(QfRoutes.BATCH_TASKS) { com.toolbox.allinone.filetools.BatchTaskScreen(navController) }
            composable(QfRoutes.TASK_CENTER) { TaskCenterScreen(navController) }
            composable(QfRoutes.RECENT_OPERATIONS) { RecentOperationsScreen(navController) }
            composable(QfRoutes.DATA_CENTER) { DataCenterScreen(navController) }
            composable(QfRoutes.DIAGNOSTICS) { DiagnosticScreen(navController) }
            composable(QfRoutes.FILE_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }
            composable(QfRoutes.CLOUD_LAN_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }
            composable(QfRoutes.PAN_RESOLVER) { com.toolbox.allinone.filetools.panresolver.PanResolverScreen(navController) }
            composable(QfRoutes.FILE_BROWSER) { com.toolbox.allinone.filetools.FileBrowserScreen(navController) }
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
            composable(com.toolbox.allinone.imageviewer.ImageViewerRoute.pattern) { entry ->
                val payload = entry.arguments?.getString("payload")
                val uri = payload?.let { com.toolbox.allinone.imageviewer.ImageViewerRoute.decode(it) }
                if (uri != null) {
                    com.toolbox.allinone.imageviewer.ImageViewerScreen(navController, uri)
                } else {
                    navController.popBackStack()
                }
            }
            composable(QfRoutes.READER_HUB) { com.toolbox.allinone.reader.ReaderHubScreen(navController) }
            composable(QfRoutes.VIDEO_CENTER) { com.toolbox.allinone.media.VideoCenterScreen(navController) }
            composable(QfRoutes.ONLINE_CINEMA) {
                com.toolbox.allinone.media.onlinecinema.OnlineCinemaScreen(navController)
            }
            composable(QfRoutes.VIDEO_TOOLKIT) {
                com.toolbox.allinone.media.videotools.VideoToolkitScreen(navController)
            }
            composable(
                route = "${QfRoutes.ONLINE_CINEMA_PLAY}?token={token}&title={title}&live={live}",
                arguments = listOf(
                    androidx.navigation.navArgument("token") { defaultValue = "" },
                    androidx.navigation.navArgument("title") { defaultValue = "" },
                    androidx.navigation.navArgument("live") { defaultValue = "false" },
                ),
            ) { entry ->
                com.toolbox.allinone.media.onlinecinema.OnlineCinemaPlayerScreen(
                    navController = navController,
                    encodedUrl = entry.arguments?.getString("token").orEmpty(),
                    encodedTitle = entry.arguments?.getString("title").orEmpty(),
                    live = entry.arguments?.getString("live")?.toBoolean() == true,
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
            composable(QfRoutes.MUSIC_LIBRARY) { MusicHomeScreen(navController, appContainer) }
            // 音乐搜索页（独立全屏：搜索历史 + 实时联想 + 结果列表），包音乐配色
            composable(
                route = "music_search?kw={kw}",
                arguments = listOf(androidx.navigation.navArgument("kw") { defaultValue = "" }),
            ) { entry ->
                MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                    com.toolbox.allinone.media.MusicSearchScreen(
                        navController = navController,
                        initialKeyword = entry.arguments?.getString("kw").orEmpty(),
                        appContainer = appContainer,
                    )
                }
            }
            // 音乐二级页面统一包音乐配色，避免跳转后主题割裂。
            composable(QfRoutes.MUSIC_RANKINGS) {
                MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                    com.toolbox.allinone.media.MusicRankingsScreen(navController, appContainer)
                }
            }
            composable(QfRoutes.MUSIC_RECOMMENDATIONS) {
                MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                    com.toolbox.allinone.media.MusicPlaylistRecommendationsScreen(navController)
                }
            }
            composable("music_album/{catalogId}") { entry ->
                val catalogId = entry.arguments?.getString("catalogId")?.toLongOrNull()
                if (catalogId != null) {
                    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                        com.toolbox.allinone.media.MusicCatalogDetailScreen(
                            navController = navController,
                            type = com.toolbox.allinone.media.MusicSearchType.ALBUM,
                            catalogId = catalogId,
                        )
                    }
                } else navController.popBackStack()
            }
            composable("music_artist/{catalogId}") { entry ->
                val catalogId = entry.arguments?.getString("catalogId")?.toLongOrNull()
                if (catalogId != null) {
                    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                        com.toolbox.allinone.media.MusicCatalogDetailScreen(
                            navController = navController,
                            type = com.toolbox.allinone.media.MusicSearchType.ARTIST,
                            catalogId = catalogId,
                        )
                    }
                } else navController.popBackStack()
            }
            composable("online_playlist/{playlistId}") { entry ->
                val playlistId = entry.arguments?.getString("playlistId")?.toLongOrNull()
                if (playlistId != null) {
                    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                        com.toolbox.allinone.media.OnlinePlaylistScreenHost(navController, playlistId)
                    }
                } else {
                    navController.popBackStack()
                }
            }
            composable(QfRoutes.LOCAL_PLAYLISTS) {
                MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                    com.toolbox.allinone.media.PlaylistListScreen(navController)
                }
            }
            // MUSIC_CLOUD 独立路由已删除：收藏页作为 CLOUD Tab 内嵌于 MusicHomeScreen（B 方案收口），
            // 不再保留双渲染入口，避免同一页面两条路径两种外壳
            composable(QfRoutes.MUSIC_HISTORY) {
                MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                    com.toolbox.allinone.media.MusicHistoryScreen(navController, appContainer)
                }
            }
            composable(QfRoutes.MUSIC_DOWNLOADS) {
                MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                    com.toolbox.allinone.media.MusicDownloadScreen(navController)
                }
            }
            composable(QfRoutes.PLAYLIST_DETAIL) { entry ->
                val playlistId = entry.arguments?.getString("playlistId")
                if (!playlistId.isNullOrBlank()) {
                    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
                        com.toolbox.allinone.media.PlaylistDetailScreen(navController, playlistId)
                    }
                } else {
                    navController.popBackStack()
                }
            }
            composable(MediaPlayerRoute.pattern) {
                // 播放器纳入音乐模块独立主题作用域：包音乐配色，使播放器跟随音乐主题
                // （否则注册在全局 NavHost 时跳出 musicColorScheme 作用域，配色与迷你条/导航割裂）
                MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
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
            composable(QfRoutes.FILE_CLEANER) { com.toolbox.allinone.filetools.FileCleanerScreen(navController) }
            composable(QfRoutes.FILE_INSIGHTS) { com.toolbox.allinone.filetools.FileInsightsScreen(navController) }
            composable(QfRoutes.CONVERSION_TASKS) { com.toolbox.allinone.filetools.ConversionTaskScreen(navController) }
            composable(QfRoutes.TOOL_COLOR) { ColorScreen(navController) }
            composable(QfRoutes.TOOL_PASSWORD) { PasswordScreen(navController) }
            composable("tool_memo") { MemoScreen(navController) }
            composable(QfRoutes.TOOL_QRCODE) { QRCodeScreen(navController) }
            composable(QfRoutes.TOOL_LEVEL) { LevelScreen(navController) }
            composable(QfRoutes.TOOL_TIMER) { TimerScreen(navController) }
            composable(QfRoutes.TOOL_FLASH) { FlashScreen(navController) }
            composable(QfRoutes.TOOL_DATE) { DateScreen(navController) }
            composable(QfRoutes.TOOL_MAGNIFIER) { MagnifierScreen(navController) }
            composable(QfRoutes.TOOL_ICONS) { IconsScreen(navController) }
            composable(QfRoutes.TOOL_DEVICE) { DeviceScreen(navController) }
            composable(QfRoutes.APP_SEARCH) { AppSearchScreen(navController) }
            composable(QfRoutes.TOOL_SPEED) { SpeedScreen(navController) }
            composable(QfRoutes.NETWORK_DIAG) { NetworkDiagnosticsScreen(navController) }
            composable(QfRoutes.API_DEBUGGER) { com.toolbox.allinone.devtools.ApiDebuggerScreen(navController) }
            composable(QfRoutes.TOTP) { com.toolbox.allinone.security.TotpScreen(navController) }
            composable(QfRoutes.TOOL_CRYPTO) { com.toolbox.allinone.security.CryptoHashScreen(navController) }
            composable(QfRoutes.READER_SOURCE_CENTER) { com.toolbox.allinone.reader.ReaderSourceCenterScreen(navController) }
            composable(QfRoutes.TOOL_HEALTH) { HealthScreen(navController) }
        }

        // 主题签名层：只画不拦截输入；暖纸墨晕 / 玻璃扫光，iOS 与原生不额外叠加
        QfRouteSignatureOverlay(trigger = currentRoute)

        // 悬浮导航层：真正的悬浮窗式 — 元素各自独立覆盖在内容之上，不挤占内容布局
        if (showBottomChrome) {
            // 全局任务条（有任务时悬浮在导航上方）
            GlobalTaskStrip(
                appContainer = appContainer,
                onOpen = { navController.navigate(QfRoutes.BATCH_TASKS) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (-68).dp),
            )

            // 底部导航（悬浮胶囊，居中）
            when (navStyle) {
                NavigationStyle.CAPSULE -> Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CapsuleNavigationBar(
                        currentDestination = currentDestination,
                        tabs = bottomTabs,
                        onNavigate = { route -> navigateToRootTab(navController, route) }
                    )
                }
                NavigationStyle.GLASS -> Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidCapsuleNav(
                        tabs = bottomTabs,
                        currentRoute = currentRoute,
                        onNavigate = { route -> navigateToRootTab(navController, route) }
                    )
                }
                NavigationStyle.NATIVE -> Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    NativeNavigationBar(currentDestination, navController, bottomTabs)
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
        val stripShape = when (themeStyle) {
            ThemeStyle.GLASS -> RoundedCornerShape(20.dp)
            ThemeStyle.GOOGLE -> RoundedCornerShape(16.dp)
            ThemeStyle.IOS -> RoundedCornerShape(16.dp)
            ThemeStyle.VOYAGE -> RoundedCornerShape(12.dp)
            else -> RoundedCornerShape(16.dp)
        }
        val stripSurface = when (themeStyle) {
            ThemeStyle.GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.surfaceContainer
            ThemeStyle.IOS -> MaterialTheme.colorScheme.surface
            ThemeStyle.VOYAGE -> QfVoyagePalette.card(dark)
            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        }
        val stripBorder = when (themeStyle) {
            ThemeStyle.GLASS -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.42f)
            ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
            ThemeStyle.IOS -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ThemeStyle.VOYAGE -> QfVoyagePalette.line(dark)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        }
        val stripShadow = if (themeStyle == ThemeStyle.GLASS) 10.dp else 0.dp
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

@Composable
private fun NativeNavigationBar(
    currentDestination: androidx.navigation.NavDestination?,
    navController: androidx.navigation.NavHostController,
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
                icon = { Icon(screen.icon, contentDescription = screen.title) },
                label = { Text(screen.title, maxLines = 1) },
                selected = selected,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                onClick = { navigateToRootTab(navController, screen.route) }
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
            Icon(
                icon,
                contentDescription = title,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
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
