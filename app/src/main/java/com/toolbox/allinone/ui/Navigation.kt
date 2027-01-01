package com.toolbox.allinone.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.toolbox.allinone.core.storage.safeString

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Home : Screen("home", "首页", Icons.Default.Home)
    object Weather : Screen("weather", "天气", Icons.Default.Cloud)
    object Clock : Screen("clock", "时钟", Icons.Default.AccessTime)
    object Calendar : Screen("calendar", "日历", Icons.Default.CalendarMonth)
    object Tools : Screen("tools", "全部工具", Icons.Default.Build)
    object Favorites : Screen("favorites", "收藏", Icons.Default.Favorite)
    object Workbench : Screen("workbench", "工作台", Icons.Default.HomeRepairService)
    object GlobalSearch : Screen("global_search", "全局搜索", Icons.Default.Search)
    object BackupRestore : Screen("backup_restore", "备份与恢复", Icons.Default.Backup)
    object Statistics : Screen("statistics", "统计", Icons.Default.Analytics)
    object Records : Screen("records", "记录", Icons.Default.History)
    object Infrared : Screen("infrared", "红外", Icons.Default.SettingsRemote)
    object Settings : Screen("settings", "我的", Icons.Default.Person)
    object Calculator : Screen("tool_calc", "计算器", Icons.Default.Calculate)
    object FileTools : Screen("file_tools", "文件工具", Icons.Default.FolderOpen)
    object Memo : Screen("tool_memo", "备忘录", Icons.Default.Note)
    object Health : Screen("tool_health", "健康", Icons.Default.Favorite)
    object Device : Screen("tool_device", "设备", Icons.Default.PhoneAndroid)
    object Compass : Screen("compass", "指南针", Icons.Default.Explore)
    object ThemeStudio : Screen("theme_studio", "主题工坊", Icons.Default.Palette)
    object Notifications : Screen("notification_center", "通知", Icons.Default.Notifications)
    object Permissions : Screen("permission_center", "权限", Icons.Default.Security)
    object SecretVault : Screen("secret_vault", "密钥保管箱", Icons.Default.VpnKey)
    object Automation : Screen("automation", "自动化", Icons.Default.AutoMode)
}

/**
 * 当前页面是否正在显示底部导航胶囊。可自定义为根 Tab 的工具页据此为底部内容预留空间，
 * 避免悬浮胶囊盖住计算器键盘、备忘录 FAB 或列表最后一项。
 */
val LocalQfBottomChromeVisible = staticCompositionLocalOf { false }

/**
 * 根 Tab 的访问历史返回入口：由 MainScreen 提供，根 Tab 页面在系统返回/顶栏返回时优先调用。
 * 返回 true 表示已由 Tab 历史处理；返回 false 时调用方退回普通 popBackStack。
 */
val LocalQfRootTabBackDispatcher = staticCompositionLocalOf<(() -> Boolean)?> { null }

/** NavBackStackEntry 上的标记：该根 Tab 是通过底部导航切换进入的（而不是从工具列表 push 的）。 */
const val QF_ROOT_TAB_ENTRY_KEY = "qf_root_tab_entry"

/**
 * 根 Tab 目的地外层包装：把 BackHandler 注册在页面内容之前，页面内部的搜索/弹窗/子页
 * BackHandler 仍会在更晚组合时优先；没有内部临时态时，由 Tab 历史或普通返回栈处理。
 */
@Composable
fun QfRootTabBackScope(navController: NavController, content: @Composable () -> Unit) {
    val dispatcher = LocalQfRootTabBackDispatcher.current
    BackHandler(enabled = true) {
        if (dispatcher?.invoke() != true) {
            navController.popBackStack()
        }
    }
    content()
}

/** 可自定义为底部 Tab 的功能页：顶栏返回也要遵循 Tab 访问历史，而不是直接 pop 回首页。 */
@Composable
fun rememberQfBackAction(navController: NavController): () -> Unit {
    val dispatcher = LocalQfRootTabBackDispatcher.current
    return {
        if (dispatcher?.invoke() != true) {
            navController.popBackStack()
        }
    }
}

/**
 * 固定壳层入口：即使被用户从底部导航移除，也保留底部导航以便离开/切换。
 */
val qfShellRootRoutes = setOf(Screen.Home.route, Screen.Tools.route, Screen.Records.route, Screen.Settings.route)

/**
 * 产品默认导航：今天 / 工具 / 记录 / 我的。高频工具不占固定 Tab，由工具页和快捷入口承载。
 */
val defaultBottomTabs = listOf(
    Screen.Home,
    Screen.Tools,
    Screen.Records,
    Screen.Settings
)

val customizableBottomTabs = listOf(
    Screen.Home,
    Screen.Weather,
    Screen.Clock,
    Screen.Tools,
    Screen.Statistics,
    Screen.Records,
    Screen.Favorites,
    Screen.Infrared,
    Screen.Calendar,
    Screen.Calculator,
    Screen.Memo,
    Screen.Health,
    Screen.Device,
    Screen.Automation,
    Screen.Settings
)

fun configuredBottomTabs(prefs: android.content.SharedPreferences): List<Screen> {
    val raw = prefs.safeString("bottom_nav_items", "")?.trim().orEmpty()
    if (raw.isBlank()) return defaultBottomTabs
    val legacy = listOf("home", "weather", "clock", "tools", "infrared", "settings").joinToString(",")
    if (raw == legacy) return defaultBottomTabs
    val byRoute = customizableBottomTabs.associateBy { it.route }
    val result = raw.split(',')
        .mapNotNull { byRoute[it.trim()] }
        .distinctBy { it.route }
        .take(5)
    return if (result.size in 3..5) result else defaultBottomTabs
}

fun navigateToRootTab(
    navController: androidx.navigation.NavHostController,
    route: String,
) {
    // R130：底栏/根模块路由优先走类型安全路由层；未迁移路由保留字符串兼容分支。
    val typed = QfTypedRoute.fromLegacy(route)
    if (typed != null) {
        navController.navigateRootTabTyped(typed)
        return
    }
    if (navController.currentDestination?.route == route) return
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
