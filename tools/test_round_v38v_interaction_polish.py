#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v38v 静态回归：UI 增强 + 交互 bug 排查（不跑 Gradle）。

覆盖：文件浏览器返回键先收搜索、电台顶栏/系统返回一致、阅读进度条 44dp + 语义 +
松手提交防跳章、阅读横滑动量判定、迷你播放器跟手切歌、主屏底栏松手判定、队列拖拽
zIndex/animateItem、视频小窗 44dp 热区与主要界面图标按钮 44dp 统一。
"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

passed = 0


def check(name: str, cond: bool) -> None:
    global passed
    assert cond, name
    passed += 1
    print(f"PASS  {name}")


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


def mirror_swipe_commit(drag: float, velocity: float, threshold: float) -> int:
    """松手位移或同向轻扫的 0.998 动量投影越过阈值才切歌；反向甩回取消。"""
    projected = drag + (velocity / 1000.0) * 0.998 / (1.0 - 0.998)
    same = drag != 0 and ((drag > 0) == (velocity > 0))
    if drag <= -threshold or (same and velocity < 0 and projected <= -threshold):
        return 1
    if drag >= threshold or (same and velocity > 0 and projected >= threshold):
        return -1
    return 0


# --- 文件浏览器：返回键先关闭搜索 ---
browser = read("filetools/FileBrowserScreen.kt")
check(
    "文件浏览器返回键优先收起搜索栏",
    "searchActive -> {\n                searchActive = false\n                searchQuery = \"\"\n            }" in browser
    and browser.index("searchActive -> {") < browser.index("left.selected.isNotEmpty() || right.selected.isNotEmpty() -> clearSelection()")
    and "left.selected.isNotEmpty() || right.selected.isNotEmpty() -> clearSelection()" in browser,
)
check("文件浏览器状态条关闭按钮 44dp", "IconButton(onClick = { status = null }, modifier = Modifier.size(44.dp))" in browser)
mt = read("filetools/MtFileBrowserUi.kt")
check(
    "文件底栏上滑用最新回调且消费拖拽事件",
    "val latestOnOpenLocalStorage by rememberUpdatedState(onOpenLocalStorage)" in mt
    and "latestOnOpenLocalStorage()" in mt
    and "onVerticalDrag = { change, amount ->\n                                change.consume()" in mt
    and "dragDistance < -24f" in mt,
)

# --- 电台：顶栏返回与系统返回一致 + 44dp ---
radio = read("media/RadioScreen.kt")
check(
    "电台顶栏返回与系统返回共用折叠悬浮球逻辑",
    "fun handleRadioBack()" in radio
    and "BackHandler(enabled = true) { handleRadioBack() }" in radio
    and "onBack = { handleRadioBack() }" in radio
    and "onBack = { navController.popBackStack() }" not in radio,
)
radio_buttons = re.findall(r"IconButton\([^\n]*Modifier\.size\((\d+(?:\.\d+)?)\.dp\)", radio)
check(
    "电台迷你条与电台卡按钮统一到 44dp",
    bool(radio_buttons) and all(float(v) >= 44 for v in radio_buttons)
    and radio.count("Modifier.size(44.dp)") >= 6,
)

# --- 阅读：进度条 44dp + 语义 + 拖动预览松手提交；横滑动量 ---
reader = read("reader/ReaderScreen.kt")
check(
    "阅读进度条 44dp 热区并补进度语义",
    ".height(44.dp)" in reader
    and 'contentDescription = "阅读进度"' in reader
    and "progressBarRangeInfo = ProgressBarRangeInfo(" in reader
    and "setProgress {" in reader
    and "import androidx.compose.ui.semantics.setProgress" in reader,
)
check(
    "阅读进度条 TRACK 本地跟手、松手统一提交避免拖拽连跳章节",
    "var dragFraction by remember { mutableStateOf<Float?>(null) }" in reader
    and "latestOnSeekFinished(value)" in reader
    and "val latestOnSeek by rememberUpdatedState(onSeek)" in reader
    and "onSeek = { progress -> seekPreview = progress.coerceIn(0f, 1f) }" in reader
    and "applySeek(progress)" in reader
    and "fun applySeek(progress: Float)" in reader
    and "if (target == activeRemoteChapterIndex && paginatedPages.isNotEmpty())" in reader
    and "val displayProgress = seekPreview ?: if (progressScope == ReaderProgressScope.BOOK) readerBookProgress else displayChapterProgress" in reader,
)
check(
    "阅读横滑保留 56dp 阈值并补全动量与状态 key",
    "56.dp.toPx()" in reader
    and "turnReaderPage(forward = horizontalDistance < 0f)" in reader
    and "ReaderPageTurnGeometry.shouldCommit(" in reader
    and "velocityPxPerSec = horizontalVelocity" in reader
    and "thresholdRatio = horizontalSwipeThresholdPx / width" in reader
    and "hasMoreLocalText,\n                        )" in reader,
)

# --- 迷你播放器：跟手平移 + 轻扫动量 + 最新回调 ---
mini = read("media/MediaMiniPlayer.kt")
check(
    "迷你播放器滑动 1:1 跟手且轻扫动量可切歌",
    "val miniSwipeModifier = Modifier" in mini
    and ".graphicsLayer { translationX = if (miniDragging) miniDragDx else 0f }" in mini
    and "val projected = dx + FeelSpec.project(velocity)" in mini
    and "val sameDirection = dx != 0f && (dx > 0f) == (velocity > 0f)" in mini
    and "val goNext = dx <= -threshold || (sameDirection && velocity < 0f && projected <= -threshold)" in mini
    and "val goPrevious = dx >= threshold || (sameDirection && velocity > 0f && projected >= threshold)" in mini
    and ".pointerInput(state.uri, state.queueIndex, hapticEnabled)" in mini,
)
check(
    "迷你播放器手势使用 rememberUpdatedState 避免旧回调",
    "val latestOnNext by rememberUpdatedState(onNext)" in mini
    and "val latestOnPrevious by rememberUpdatedState(onPrevious)" in mini
    and "latestOnNext()" in mini
    and "latestOnPrevious()" in mini
    and mini.count("Modifier.size(44.dp)") >= 4,
)
check(
    "滑动切歌提交选择与动量投影规则（镜像）",
    mirror_swipe_commit(-10, -3000, 180) == 1
    and mirror_swipe_commit(10, 3000, 180) == -1
    and mirror_swipe_commit(-200, 0, 180) == 1
    and mirror_swipe_commit(-100, 100, 180) == 0
    and mirror_swipe_commit(-100, 1200, 180) == 0
    and mirror_swipe_commit(-20, -800, 180) == 1,
)

# --- 主屏底部导航：松手判定 ---
main = read("ui/MainScreen.kt")
check(
    "主屏底部导航滑动改为松手位移/轻扫速度判定",
    "val distanceThreshold = 44.dp.toPx()" in main
    and "val flingThreshold = 420.dp.toPx()" in main
    and "val direction = if (fling) velocity else totalDrag" in main
    and "val instant = dragAmount * 1000f / dt.toFloat()" in main
    and "val threshold = 40.dp.toPx()" not in main
    and "val step = if (direction < 0f) 1 else -1" in main,
)

# --- 队列面板：拖动行置顶 + 重排动画 ---
queue = read("media/MusicQueuePanelSheet.kt")
check(
    "播放队列拖动行置顶且重排/删除有 animateItem 过渡",
    ".then(if (isDragging) Modifier else Modifier.animateItem())" in queue
    and ".zIndex(if (isDragging) 1f else 0f)" in queue
    and "import androidx.compose.ui.zIndex" in queue,
)

# --- 视频小窗：标题栏与关闭键 44dp ---
window = read("media/VideoFloatingWindow.kt")
check(
    "视频小窗关闭按钮 44dp 且窗口高度同步计算",
    "windowHeightDp = 44f + widthDp * 9f / 16f" in window
    and ".height(44.dp)" in window
    and "IconButton(onClick = onClose, modifier = Modifier.size(44.dp))" in window
    and "Modifier.size(26.dp)" not in window,
)

# --- 小热区：主要界面 IconButton 全部 >= 44dp ---
hot_files = [
    "filetools/FileBrowserScreen.kt", "filetools/FileShareUi.kt",
    "media/MusicAccountUi.kt", "media/MusicDailyScreen.kt",
    "media/MusicEcosystemSheet.kt", "media/MusicVoyageComponents.kt",
    "media/RadioScreen.kt", "media/VideoFloatingWindow.kt",
    "media/onlinecinema/CinemaHallUi.kt", "ui/screens/CalculatorScreen.kt",
    "ui/screens/MemoScreen.kt", "ui/screens/NotificationCenterScreen.kt",
    "ui/screens/QuickToolPickerScreen.kt", "ui/screens/SecretVaultScreen.kt",
    "ui/screens/ThemeStudioScreen.kt", "ui/screens/TodoScreen.kt",
    "ui/screens/ToolManagerScreen.kt", "update/AutoUpdateDialog.kt",
    "update/SoftwareUpdateDialog.kt", "widget/WidgetCenterScreen.kt",
]
small_buttons = []
for rel in hot_files:
    src = read(rel)
    # Voyage 迷你条三枚按钮受标题宽度硬约束保留（见简报）；其余 IconButton 必须 >=44dp。
    for m in re.finditer(r"IconButton\([^\n]*Modifier\.size\((\d+(?:\.\d+)?)\.dp\)", src):
        v = float(m.group(1))
        if v < 44:
            line_start = src.rfind("\n", 0, m.start()) + 1
            line = src[line_start:src.find("\n", m.start())]
            if rel == "media/MusicVoyageComponents.kt" and any(k in line for k in ("onNext", "collapse", "onClose")):
                continue
            small_buttons.append(f"{rel}: {line.strip()}")
check(
    f"主要界面图标按钮统一 44dp（扫描 {len(hot_files)} 文件）",
    not small_buttons,
)

print(f"{passed}/{passed} Round v38v interaction polish assertions passed.")
