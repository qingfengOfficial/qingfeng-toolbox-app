package com.toolbox.allinone.ui

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder

/**
 * R130：类型安全路由层。
 *
 * 现有 172 个业务目的地仍以字符串路由注册；导航壳层与主要入口先迁移为密封类型
 * [QfTypedRoute]，跳转统一走 [navigateTyped] / [navigateRootTabTyped]，避免手写路由常量
 * 拼错。未迁移的旧路由由 [fromLegacy] 兼容桥继续可用，后续可逐个替换。
 */
sealed class QfTypedRoute(val route: String) {
    data object Home : QfTypedRoute(Screen.Home.route)
    data object Tools : QfTypedRoute(Screen.Tools.route)
    data object Records : QfTypedRoute(Screen.Records.route)
    data object Settings : QfTypedRoute(Screen.Settings.route)
    data object Weather : QfTypedRoute(Screen.Weather.route)
    data object Clock : QfTypedRoute(Screen.Clock.route)
    data object Calendar : QfTypedRoute(Screen.Calendar.route)
    data object Calculator : QfTypedRoute(Screen.Calculator.route)
    data object Memo : QfTypedRoute(Screen.Memo.route)
    // Health / Device 统一由下面的 ToolHealth / ToolDevice 表示，避免 tool_health、tool_device 出现重复路由对象。
    data object Compass : QfTypedRoute(Screen.Compass.route)
    data object Favorites : QfTypedRoute(Screen.Favorites.route)
    data object Workbench : QfTypedRoute(Screen.Workbench.route)
    data object GlobalSearch : QfTypedRoute(Screen.GlobalSearch.route)
    data object BackupRestore : QfTypedRoute(Screen.BackupRestore.route)
    data object Statistics : QfTypedRoute(Screen.Statistics.route)
    data object FileTools : QfTypedRoute(Screen.FileTools.route)
    data object ThemeStudio : QfTypedRoute(Screen.ThemeStudio.route)
    data object Notifications : QfTypedRoute(Screen.Notifications.route)
    data object Permissions : QfTypedRoute(Screen.Permissions.route)
    data object SecretVault : QfTypedRoute(Screen.SecretVault.route)
    data object Automation : QfTypedRoute(Screen.Automation.route)
    data object Infrared : QfTypedRoute(Screen.Infrared.route)
    data object DesignPreview : QfTypedRoute(QfRoutes.DESIGN_PREVIEW)
    data object MochiGallery : QfTypedRoute(QfRoutes.MOCHI_GALLERY)
    data object WidgetCenter : QfTypedRoute("widget_center")

    // ===== R131：QfRoutes 全量静态常量对应的类型路由（按常量名 PascalCase 生成） =====
    data object LifeTools : QfTypedRoute(QfRoutes.LIFE_TOOLS)
    data object LifeWishCapsule : QfTypedRoute(QfRoutes.LIFE_WISH_CAPSULE)
    data object LifeDecision : QfTypedRoute(QfRoutes.LIFE_DECISION)
    data object LifeKnowledgeBase : QfTypedRoute(QfRoutes.LIFE_KNOWLEDGE_BASE)
    data object LifeWeeklyReview : QfTypedRoute(QfRoutes.LIFE_WEEKLY_REVIEW)
    data object LifeGrowthTree : QfTypedRoute(QfRoutes.LIFE_GROWTH_TREE)
    data object LifeTimeline : QfTypedRoute(QfRoutes.LIFE_TIMELINE)
    data object LifeVoyagePeriod : QfTypedRoute(QfRoutes.LIFE_VOYAGE_PERIOD)
    data object LifeVoyageBmi : QfTypedRoute(QfRoutes.LIFE_VOYAGE_BMI)
    data object LifeVoyageWoodfish : QfTypedRoute(QfRoutes.LIFE_VOYAGE_WOODFISH)
    data object LifeVoyageLifegrid : QfTypedRoute(QfRoutes.LIFE_VOYAGE_LIFEGRID)
    data object LifeVoyageAlmanac : QfTypedRoute(QfRoutes.LIFE_VOYAGE_ALMANAC)
    data object LifeVoyagePerpetual : QfTypedRoute(QfRoutes.LIFE_VOYAGE_PERPETUAL)
    data object LifeVoyageKinship : QfTypedRoute(QfRoutes.LIFE_VOYAGE_KINSHIP)
    data object LifeVoyageDanmaku : QfTypedRoute(QfRoutes.LIFE_VOYAGE_DANMAKU)
    data object LifeVoyageScoreboard : QfTypedRoute(QfRoutes.LIFE_VOYAGE_SCOREBOARD)
    data object LifeVoyageSubscription : QfTypedRoute(QfRoutes.LIFE_VOYAGE_SUBSCRIPTION)
    data object LifeVoyageStopwatch : QfTypedRoute(QfRoutes.LIFE_VOYAGE_STOPWATCH)
    data object LifeVoyageRecipe : QfTypedRoute(QfRoutes.LIFE_VOYAGE_RECIPE)
    data object LifeVoyageExtras : QfTypedRoute(QfRoutes.LIFE_VOYAGE_EXTRAS)
    data object LifeVoyageDailyBrief : QfTypedRoute(QfRoutes.LIFE_VOYAGE_DAILY_BRIEF)
    data object LifeVoyageTodayInHistory : QfTypedRoute(QfRoutes.LIFE_VOYAGE_TODAY_IN_HISTORY)
    data object LifeVoyageHotboard : QfTypedRoute(QfRoutes.LIFE_VOYAGE_HOTBOARD)
    data object LifeVoyageGoldPrice : QfTypedRoute(QfRoutes.LIFE_VOYAGE_GOLD_PRICE)
    data object LifeVoyageOilPrice : QfTypedRoute(QfRoutes.LIFE_VOYAGE_OIL_PRICE)
    data object LifeVoyageRailway : QfTypedRoute(QfRoutes.LIFE_VOYAGE_RAILWAY)
    data object LifeSkillZiwei : QfTypedRoute(QfRoutes.LIFE_SKILL_ZIWEI)
    data object LifeSkillNajia : QfTypedRoute(QfRoutes.LIFE_SKILL_NAJIA)
    data object LifeSkillIngredient : QfTypedRoute(QfRoutes.LIFE_SKILL_INGREDIENT)
    data object ToolHubTime : QfTypedRoute(QfRoutes.TOOL_HUB_TIME)
    data object ToolHubSensor : QfTypedRoute(QfRoutes.TOOL_HUB_SENSOR)
    data object ToolHubNetwork : QfTypedRoute(QfRoutes.TOOL_HUB_NETWORK)
    data object ToolHubDevice : QfTypedRoute(QfRoutes.TOOL_HUB_DEVICE)
    data object ToolHubDocs : QfTypedRoute(QfRoutes.TOOL_HUB_DOCS)
    data object ToolHubReading : QfTypedRoute(QfRoutes.TOOL_HUB_READING)
    data object ToolIndex : QfTypedRoute(QfRoutes.TOOL_INDEX)
    data object ToolManager : QfTypedRoute(QfRoutes.TOOL_MANAGER)
    data object QuickTools : QfTypedRoute(QfRoutes.QUICK_TOOLS)
    data object ToolInfrared : QfTypedRoute(QfRoutes.TOOL_INFRARED)
    data object SystemLogs : QfTypedRoute(QfRoutes.SYSTEM_LOGS)
    data object LogConsole : QfTypedRoute(QfRoutes.LOG_CONSOLE)
    data object BatchTasks : QfTypedRoute(QfRoutes.BATCH_TASKS)
    data object TaskCenter : QfTypedRoute(QfRoutes.TASK_CENTER)
    data object RecentOperations : QfTypedRoute(QfRoutes.RECENT_OPERATIONS)
    data object DataCenter : QfTypedRoute(QfRoutes.DATA_CENTER)
    data object Diagnostics : QfTypedRoute(QfRoutes.DIAGNOSTICS)
    data object OpenSource : QfTypedRoute(QfRoutes.OPEN_SOURCE)
    data object FileShare : QfTypedRoute(QfRoutes.FILE_SHARE)
    data object CloudLanShare : QfTypedRoute(QfRoutes.CLOUD_LAN_SHARE)
    data object PanResolver : QfTypedRoute(QfRoutes.PAN_RESOLVER)
    data object FileBrowser : QfTypedRoute(QfRoutes.FILE_BROWSER)
    data object PdfToolbox : QfTypedRoute(QfRoutes.PDF_TOOLBOX)
    data object ImageToolbox : QfTypedRoute(QfRoutes.IMAGE_TOOLBOX)
    data object DocScan : QfTypedRoute(QfRoutes.DOC_SCAN)
    data object ExcelPdf : QfTypedRoute(QfRoutes.EXCEL_PDF)
    data object FileCleaner : QfTypedRoute(QfRoutes.FILE_CLEANER)
    data object ApkAnalyzer : QfTypedRoute(QfRoutes.APK_ANALYZER)
    data object MusicLibrary : QfTypedRoute(QfRoutes.MUSIC_LIBRARY)
    data object ReaderHub : QfTypedRoute(QfRoutes.READER_HUB)
    data object VideoCenter : QfTypedRoute(QfRoutes.VIDEO_CENTER)
    data object OnlineCinema : QfTypedRoute(QfRoutes.ONLINE_CINEMA)
    data object OnlineCinemaPlay : QfTypedRoute(QfRoutes.ONLINE_CINEMA_PLAY)
    data object ShortDramaPlay : QfTypedRoute(QfRoutes.SHORT_DRAMA_PLAY)
    data object VideoToolkit : QfTypedRoute(QfRoutes.VIDEO_TOOLKIT)
    data object AudioToolkit : QfTypedRoute(QfRoutes.AUDIO_TOOLKIT)
    data object MusicSearch : QfTypedRoute(QfRoutes.MUSIC_SEARCH)
    data object LocalPlaylists : QfTypedRoute(QfRoutes.LOCAL_PLAYLISTS)
    data object MusicHistory : QfTypedRoute(QfRoutes.MUSIC_HISTORY)
    data object MusicDaily : QfTypedRoute(QfRoutes.MUSIC_DAILY)
    data object MusicReport : QfTypedRoute(QfRoutes.MUSIC_REPORT)
    data object MusicProfile : QfTypedRoute(QfRoutes.MUSIC_PROFILE)
    data object MusicRankings : QfTypedRoute(QfRoutes.MUSIC_RANKINGS)
    data object MusicRecommendations : QfTypedRoute(QfRoutes.MUSIC_RECOMMENDATIONS)
    data object MusicDownloads : QfTypedRoute(QfRoutes.MUSIC_DOWNLOADS)
    data object MusicRecognize : QfTypedRoute(QfRoutes.MUSIC_RECOGNIZE)
    data object FileInsights : QfTypedRoute(QfRoutes.FILE_INSIGHTS)
    data object ConversionTasks : QfTypedRoute(QfRoutes.CONVERSION_TASKS)
    data object ToolConverter : QfTypedRoute(QfRoutes.TOOL_CONVERTER)
    data object ToolCurrency : QfTypedRoute(QfRoutes.TOOL_CURRENCY)
    data object ToolRandom : QfTypedRoute(QfRoutes.TOOL_RANDOM)
    data object ToolText : QfTypedRoute(QfRoutes.TOOL_TEXT)
    data object ToolPassword : QfTypedRoute(QfRoutes.TOOL_PASSWORD)
    data object ToolQrcode : QfTypedRoute(QfRoutes.TOOL_QRCODE)
    data object ToolLevel : QfTypedRoute(QfRoutes.TOOL_LEVEL)
    data object ToolTimer : QfTypedRoute(QfRoutes.TOOL_TIMER)
    data object ToolTodo : QfTypedRoute(QfRoutes.TOOL_TODO)
    data object ToolCountdown : QfTypedRoute(QfRoutes.TOOL_COUNTDOWN)
    data object ToolPomodoro : QfTypedRoute(QfRoutes.TOOL_POMODORO)
    data object ToolNoise : QfTypedRoute(QfRoutes.TOOL_NOISE)
    data object ToolRadio : QfTypedRoute(QfRoutes.TOOL_RADIO)
    data object ToolGarbageSort : QfTypedRoute(QfRoutes.TOOL_GARBAGE_SORT)
    data object ToolBazi : QfTypedRoute(QfRoutes.TOOL_BAZI)
    data object ToolFlash : QfTypedRoute(QfRoutes.TOOL_FLASH)
    data object ToolDate : QfTypedRoute(QfRoutes.TOOL_DATE)
    data object ToolMagnifier : QfTypedRoute(QfRoutes.TOOL_MAGNIFIER)
    data object ToolDevice : QfTypedRoute(QfRoutes.TOOL_DEVICE)
    data object AppSearch : QfTypedRoute(QfRoutes.APP_SEARCH)
    data object ToolSpeed : QfTypedRoute(QfRoutes.TOOL_SPEED)
    data object NetworkDiag : QfTypedRoute(QfRoutes.NETWORK_DIAG)
    data object ToolExifClean : QfTypedRoute(QfRoutes.TOOL_EXIF_CLEAN)
    data object ToolCollageMaker : QfTypedRoute(QfRoutes.TOOL_COLLAGE_MAKER)
    data object ToolDictionary : QfTypedRoute(QfRoutes.TOOL_DICTIONARY)
    data object ToolHanziStrokes : QfTypedRoute(QfRoutes.TOOL_HANZI_STROKES)
    data object ToolOfficeLegacy : QfTypedRoute(QfRoutes.TOOL_OFFICE_LEGACY)
    data object ToolCalendarPager : QfTypedRoute(QfRoutes.TOOL_CALENDAR_PAGER)
    data object ReaderSourceCenter : QfTypedRoute(QfRoutes.READER_SOURCE_CENTER)
    data object ToolHealth : QfTypedRoute(QfRoutes.TOOL_HEALTH)

    /** 带参数路由：类型化构造，拼接规则只在各数据类内部维护。 */
    data class LifeTool(val toolId: String) : QfTypedRoute("life_tool/$toolId") {
        companion object { const val PATTERN = "life_tool/{toolId}" }
    }

    data class ToolHub(val hubId: String) : QfTypedRoute("tool_hub/$hubId") {
        companion object { const val PATTERN = "tool_hub/{hubId}" }
    }

    data class PlaylistDetail(val playlistId: String) : QfTypedRoute("playlist_detail/$playlistId") {
        companion object { const val PATTERN = "playlist_detail/{playlistId}" }
    }

    data class MusicAlbum(val catalogId: String) : QfTypedRoute("music_album/$catalogId") {
        companion object { const val PATTERN = "music_album/{catalogId}" }
    }

    data class MusicArtist(val catalogId: String) : QfTypedRoute("music_artist/$catalogId") {
        companion object { const val PATTERN = "music_artist/{catalogId}" }
    }

    data class OnlinePlaylist(val playlistId: String) : QfTypedRoute("online_playlist/$playlistId") {
        companion object { const val PATTERN = "online_playlist/{playlistId}" }
    }

    companion object {
        private const val LIFE_TOOL_PREFIX = "life_tool/"
        private const val TOOL_HUB_PREFIX = "tool_hub/"
        private const val PLAYLIST_DETAIL_PREFIX = "playlist_detail/"
        private const val MUSIC_ALBUM_PREFIX = "music_album/"
        private const val MUSIC_ARTIST_PREFIX = "music_artist/"
        private const val ONLINE_PLAYLIST_PREFIX = "online_playlist/"

        // 改用 lazy：避免 release/R8 下伴生对象静态初始化阶段提前触碰各 data object，
        // 触发 QfTypedRoute.<clinit> 循环初始化导致启动 ExceptionInInitializerError。
        val all: List<QfTypedRoute> by lazy { listOf(
            Home, Tools, Records, Settings, Weather, Clock, Calendar, Calculator, Memo,
            Compass, Favorites, Workbench, GlobalSearch, BackupRestore, Statistics, FileTools, ThemeStudio,
            Notifications, Permissions, SecretVault, Automation, Infrared, DesignPreview, MochiGallery, WidgetCenter,
            LifeTools, LifeWishCapsule, LifeDecision, LifeKnowledgeBase, LifeWeeklyReview, LifeGrowthTree,
            LifeTimeline, LifeVoyagePeriod, LifeVoyageBmi, LifeVoyageWoodfish, LifeVoyageLifegrid,
            LifeVoyageAlmanac, LifeVoyagePerpetual, LifeVoyageKinship, LifeVoyageDanmaku,
            LifeVoyageScoreboard, LifeVoyageSubscription, LifeVoyageStopwatch, LifeVoyageRecipe,
            LifeVoyageExtras, LifeVoyageDailyBrief, LifeVoyageTodayInHistory, LifeVoyageHotboard,
            LifeVoyageGoldPrice, LifeVoyageOilPrice, LifeVoyageRailway, LifeSkillZiwei, LifeSkillNajia,
            LifeSkillIngredient, ToolHubTime, ToolHubSensor, ToolHubNetwork, ToolHubDevice, ToolHubDocs, ToolHubReading, ToolIndex, ToolManager, QuickTools,
            ToolInfrared, SystemLogs, LogConsole, BatchTasks, TaskCenter, RecentOperations, DataCenter,
            Diagnostics, OpenSource, FileShare, CloudLanShare, PanResolver, FileBrowser,
            PdfToolbox, ImageToolbox, DocScan, ExcelPdf, FileCleaner, ApkAnalyzer, MusicLibrary,
            ReaderHub, VideoCenter, OnlineCinema, OnlineCinemaPlay, ShortDramaPlay, VideoToolkit,
            AudioToolkit, MusicSearch, LocalPlaylists, MusicHistory, MusicDaily, MusicReport,
            MusicProfile, MusicRankings, MusicRecommendations, MusicDownloads, MusicRecognize,
            FileInsights, ConversionTasks, ToolConverter, ToolCurrency, ToolRandom, ToolText, ToolPassword, ToolQrcode, ToolLevel, ToolTimer, ToolTodo, ToolCountdown, ToolPomodoro,
            ToolNoise, ToolRadio, ToolGarbageSort, ToolBazi, ToolFlash, ToolDate, ToolMagnifier, ToolDevice, AppSearch, ToolSpeed, NetworkDiag, ToolExifClean, ToolCollageMaker, ToolDictionary, ToolHanziStrokes,
            ToolOfficeLegacy, ToolCalendarPager, ReaderSourceCenter, ToolHealth,
        ) }

        private val byRoute: Map<String, QfTypedRoute> by lazy { all.associateBy { it.route } }

        /** 把旧字符串路由解析为类型路由；未迁移或含未知参数的路由返回 null。 */
        fun fromLegacy(route: String?): QfTypedRoute? {
            if (route.isNullOrBlank()) return null
            byRoute[route]?.let { return it }
            return when {
                route.startsWith(LIFE_TOOL_PREFIX) -> route.removePrefix(LIFE_TOOL_PREFIX).takeIf { it.isNotBlank() }?.let(::LifeTool)
                route.startsWith(TOOL_HUB_PREFIX) -> route.removePrefix(TOOL_HUB_PREFIX).takeIf { it.isNotBlank() }?.let(::ToolHub)
                route.startsWith(PLAYLIST_DETAIL_PREFIX) -> route.removePrefix(PLAYLIST_DETAIL_PREFIX).takeIf { it.isNotBlank() }?.let(::PlaylistDetail)
                route.startsWith(MUSIC_ALBUM_PREFIX) -> route.removePrefix(MUSIC_ALBUM_PREFIX).takeIf { it.isNotBlank() }?.let(::MusicAlbum)
                route.startsWith(MUSIC_ARTIST_PREFIX) -> route.removePrefix(MUSIC_ARTIST_PREFIX).takeIf { it.isNotBlank() }?.let(::MusicArtist)
                route.startsWith(ONLINE_PLAYLIST_PREFIX) -> route.removePrefix(ONLINE_PLAYLIST_PREFIX).takeIf { it.isNotBlank() }?.let(::OnlinePlaylist)
                else -> null
            }
        }

        /** 底栏 / 模块定义转类型路由。 */
        fun fromScreen(screen: Screen): QfTypedRoute? = byRoute[screen.route]
    }
}

/** 类型路由跳转：底层仍写入 [QfTypedRoute.route]，可与现有字符串 NavHost 共存。 */
fun NavController.navigateTyped(
    route: QfTypedRoute,
    builder: NavOptionsBuilder.() -> Unit = {},
) {
    navigate(route.route) {
        // 默认单顶：连续点击入口/结果卡不会把同一页面重复压栈，导致返回要按多次。
        // 调用方若确有需要，可在 builder 里显式覆盖 launchSingleTop。
        launchSingleTop = true
        builder()
    }
}

/** 根 Tab 切换：保存/恢复各自返回栈，行为与旧 navigateToRootTab 一致，但参数为类型路由。 */
fun NavController.navigateRootTabTyped(route: QfTypedRoute) {
    if (currentDestination?.route == route.route) return
    navigateTyped(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}