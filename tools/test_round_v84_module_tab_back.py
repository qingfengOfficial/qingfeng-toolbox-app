#!/usr/bin/env python3
"""v84: 模块内 Tab / 详情 / 临时全屏态的系统返回逐级回退静态契约。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PKG = ROOT / "app/src/main/java/com/toolbox/allinone"


def read(rel: str) -> str:
    return (PKG / rel).read_text(encoding="utf-8")


passed = 0


def check(name: str, cond: bool) -> None:
    global passed
    if not cond:
        raise AssertionError(name)
    passed += 1
    print(f"PASS  {name}")


clock = read("ui/screens/ClockScreen.kt")
check(
    "时钟：子标签返回先回世界时钟",
    "BackHandler(enabled = tab != 0) { tab = 0 }" in clock
    and clock.index("BackHandler(enabled = tab != 0)") > clock.index("fun ClockScreen()"),
)

health = read("ui/screens/HealthScreen.kt")
check(
    "健康：子标签返回先回计步",
    "import androidx.activity.compose.BackHandler" in health
    and "BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }" in health,
)

music = read("media/MusicHomeScreen.kt")
check(
    "音乐：非发现标签返回先回发现页，默认页才退出模块",
    "selectedTab != MusicNavTab.DISCOVER -> selectedTabName = MusicNavTab.DISCOVER.name" in music
    and music.index("selectedTab != MusicNavTab.DISCOVER") < music.index("else -> navController.popBackStack()"),
)

hub = read("reader/ReaderHubScreen.kt")
check(
    "阅读中心：非书架标签返回先回书架",
    "BackHandler(enabled = selectedTabName != ReaderHubTab.SHELF.name && !(selectedTabName == ReaderHubTab.ONLINE.name && onlineSearchActive)) {\n        selectedTabName = ReaderHubTab.SHELF.name\n    }" in hub,
)
check(
    "阅读中心：handleReaderHubBack 覆盖搜索/子标签/退出三级",
    "selectedTabName == ReaderHubTab.ONLINE.name && onlineSearchActive -> exitOnlineSearch()" in hub
    and "selectedTabName != ReaderHubTab.SHELF.name -> selectedTabName = ReaderHubTab.SHELF.name" in hub
    and "else -> navController.popBackStack()" in hub.split("fun handleReaderHubBack()", 1)[1][:400],
)

log = read("reader/ReaderLogScreen.kt")
check(
    "阅读日志：系统返回关闭全屏日志页",
    "import androidx.activity.compose.BackHandler" in log
    and "fun ReaderLogScreen(onClose: () -> Unit) {\n    BackHandler(onBack = onClose)" in log,
)

explore = read("reader/ReaderExploreScreen.kt")
check(
    "阅读探索：系统返回关闭全屏探索页",
    "import androidx.activity.compose.BackHandler" in explore
    and "BackHandler(onBack = onClose)" in explore,
)

ir = read("ui/screens/InfraredRemoteScreen.kt")
check(
    "红外遥控：详情返回先清空选中控制器，顶栏使用统一处理器",
    "import androidx.activity.compose.BackHandler" in ir
    and "val handleInfraredBack: () -> Unit = { if (selected != null) selected = null else qfBack() }" in ir
    and "BackHandler(enabled = selected != null) { selected = null }" in ir
    and "onClick = handleInfraredBack" in ir,
)

video = read("media/VideoCenterScreen.kt")
handler = video.split("val videoParentTab: VideoTab? = when (selectedTab) {", 1)[1].split("sourceInfoToShow?.let", 1)[0]
check(
    "视频中心：子标签父级映射完整（接口/服务器→我的，其余→首页）",
    "VideoTab.RECENT -> null" in handler
    and "VideoTab.PROFILE, VideoTab.LOCAL, VideoTab.ONLINE, VideoTab.SEARCH, VideoTab.CINEMA -> VideoTab.RECENT" in handler
    and "VideoTab.SOURCES, VideoTab.SERVERS -> VideoTab.PROFILE" in handler,
)
check(
    "视频中心：返回键层级 全屏→小窗→播放页→收藏→父级标签",
    "videoFloatingWindow || showFavorites || videoParentTab != null" in handler
    and handler.index("isFullscreen -> isFullscreen = false")
    < handler.index("videoFloatingWindow -> videoFloatingWindow = false")
    < handler.index("currentEntry != null -> saveCurrentProgress")
    < handler.index("showFavorites -> showFavorites = false")
    < handler.index("videoParentTab != null -> selectedTab = videoParentTab"),
)

print(f"\nRESULT: {passed}/{passed} v84 module tab/overlay back checks passed.")
