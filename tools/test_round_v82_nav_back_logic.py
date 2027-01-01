#!/usr/bin/env python3
"""v82: 全应用页面跳转/返回逻辑审计（未编译轮次的静态契约）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"


def read(rel: str) -> str:
    return (SRC / rel).read_text(encoding="utf-8")


main = read("ui/MainScreen.kt")
nav = read("ui/Navigation.kt")
typed = read("ui/QfTypedRoutes.kt")
liquid = read("ui/LiquidCapsuleNav.kt")
activity = read("MainActivity.kt")
cinema_player = read("media/onlinecinema/OnlineCinemaPlayerScreen.kt")
memo = read("ui/screens/MemoScreen.kt")
secret = read("ui/screens/SecretVaultScreen.kt")
clock = read("ui/screens/ClockScreen.kt")
weather = read("ui/screens/WeatherScreen.kt")
media_player = read("media/MediaPlayerScreen.kt")
log_console = read("ui/screens/LogConsoleScreen.kt")
online_playlist = read("media/OnlinePlaylistScreenHost.kt")
playlist = read("media/PlaylistScreen.kt")
cloud = read("filetools/cloud/CloudDriveScreen.kt")
notification = read("ui/screens/NotificationCenterScreen.kt")

checks = [
    ("MainScreen 保持类型化首页为起点", "startDestination = QfTypedRoute.Home.route" in main),
    ("底部导航对自定义根 Tab 完整显示（不再被全屏路由误隐藏）",
     "bottomTabs.any { it.route == currentRoute } || currentRoute in qfShellRootRoutes" in main
     and "!isFullScreenFeatureRoute(currentRoute)" not in main),
    ("固定壳层被移出 Tab 时仍保留导航胶囊",
     "val qfShellRootRoutes = setOf(Screen.Home.route, Screen.Tools.route, Screen.Records.route, Screen.Settings.route)" in nav),
    ("根 Tab 平级切换优先于全屏路由动画判定",
     main.count("val tabSwitch = isRootTab(initialState.destination.route.orEmpty()) && isRootTab(targetState.destination.route.orEmpty())") == 4
     and main.count("val featureTransition = !tabSwitch && (") == 4),
    ("全部子页面可读取当前底部导航胶囊可见态", "LocalQfBottomChromeVisible provides showBottomChrome" in main
     and "val LocalQfBottomChromeVisible = staticCompositionLocalOf { false }" in nav),
    ("无选中 Tab 时不再错误高亮第 1 项",
     "val hasSelection = selectedIndex >= 0" in liquid
     and "alpha = if (hasSelection) 1f else 0f" in liquid),
    ("首页双击返回才退出应用", "BackHandler(enabled = currentRoute == QfTypedRoute.Home.route)" in main
     and "再按一次退出清风工具箱" in main
     and "(context as? android.app.Activity)?.finish()" in main),
    ("类型化跳转默认单顶，防重复压栈", "launchSingleTop = true\n        builder()" in typed),
    ("系统返回/通知路由带 token，重复点同一路由仍会触发", "initialRouteToken: Long = 0L" in main
     and "LaunchedEffect(initialRoute, initialRouteToken)" in main
     and "private fun requestRoute(raw: String?)" in activity
     and "initialRouteToken = routeRequestToken.value" in activity),
    ("外部文件分享不再与初始路由重复跳转两次", 'initialRoute.value = "file_tools"' not in activity
     and "ExternalFileRequest(stream, requestToken)" in activity),
    ("播放器顶栏返回与系统返回共用层级关闭函数",
     "fun handlePlayerBack()" in cinema_player
     and "handlePlayerBack()\n    }" in cinema_player
     and "onBackClick = { handlePlayerBack() }" in cinema_player),
    ("日志控制台顶栏返回先退出搜索", "onBack = handleBack" in log_console
     and "if (searching) {" in log_console.split("val handleBack: () -> Unit = {")[1].split("val tabTitles")[0]),
    ("备忘录编辑器返回先回列表、搜索态返回先关搜索",
     "BackHandler(onBack = onDismiss)" in memo and "BackHandler(enabled = showSearch)" in memo
     and "IconButton(onClick = handleMemoBack)" in memo),
    ("密钥编辑器返回先回列表", "BackHandler(onBack = onDismiss)" in secret),
    ("天气城市搜索/API 设置返回先关浮层", weather.count("BackHandler(onBack = onDismiss)") >= 2),
    ("世界时钟添加城市返回先关子页", "fun AddWorldCitySheet(onDismiss: () -> Unit, onAdd: (WorldCity) -> Unit)" in clock
     and clock.split("fun AddWorldCitySheet")[1].split("Scaffold(")[0].find("BackHandler(onBack = onDismiss)") >= 0),
    ("播放器全屏歌词返回先退出歌词", "BackHandler(enabled = showLyrics) { showLyrics = false }" in media_player),
    ("在线歌单勾选模式返回先退出勾选", "BackHandler(enabled = selectionMode)" in online_playlist
     and "onBack = handlePlaylistBack" in online_playlist),
    ("本地歌单管理模式返回先退出管理", "BackHandler(enabled = manageMode)" in playlist
     and "onBack = handlePlaylistBack" in playlist),
    ("云枢网盘返回先逐级退回文件夹", "BackHandler(enabled = connected && folderStack.isNotEmpty())" in cloud
     and "onBack = handleCloudBack" in cloud),
    ("通知中心兼容工具别名且忽略失效路由", "resolveToolDestination(record.route)" in notification
     and "runCatching { navController.navigate(target) { launchSingleTop = true } }" in notification),
    ("文件选择链路统一单顶跳转",
     "FileViewerRoute.create(entry.file.uri)) { launchSingleTop = true }" in read("filetools/FileBrowserScreen.kt")
     and "FileViewerRoute.create(uri)) { launchSingleTop = true }" in read("filetools/FileToolsScreen.kt")
     and "ImageViewerRoute.create(file.uri)) { launchSingleTop = true }" in read("filetools/FilePreviewScreen.kt")),
]

# 可自定义为底部 Tab 的页面全部为悬浮胶囊预留底部空间
chrome_screens = {
    "ui/screens/CalculatorScreen.kt", "ui/screens/CalendarScreen.kt", "ui/screens/ClockScreen.kt",
    "ui/screens/DeviceScreen.kt", "ui/screens/FavoritesScreen.kt", "ui/screens/HealthScreen.kt",
    "ui/screens/InfraredRemoteScreen.kt", "ui/screens/MemoScreen.kt", "ui/screens/StatisticsScreen.kt",
    "ui/screens/WeatherScreen.kt", "automation/AutomationScreen.kt",
}
missing = [f for f in sorted(chrome_screens) if "LocalQfBottomChromeVisible" not in read(f)]
checks.append(("自定义根 Tab 页面均预留底部胶囊空间", not missing))

failed = []
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    if not ok:
        failed.append(name)
if missing:
    print("缺少底部预留: " + ", ".join(missing))
print(f"\nRESULT: {len(checks) - len(failed)}/{len(checks)} v82 navigation/back checks passed.")
raise SystemExit(1 if failed else 0)
