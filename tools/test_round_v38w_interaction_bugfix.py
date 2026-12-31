#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v38w 静态回归：交互 bug 排查（不跑 Gradle）。

覆盖：阅读中心返回键先退在线搜索、天气页顶部渐隐层不再拦截触摸、天气瓦片地图
手势读取最新 points/回调、修复卡片地图未定义 onSelectProvince、视频全屏方向锁
用 dp、音乐封面横滑松手才 seek、日志控制台关闭搜索清空隐藏筛选；以及剩余
IconButton / 按钮 / 日历格 44dp 热区与视频悬浮窗控制行 44dp。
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


# --- 阅读中心：在线搜索态返回优先关闭搜索 ---
hub = read("reader/ReaderHubScreen.kt")
check(
    "阅读中心抽取在线搜索退出并在返回时优先收起",
    "val onlineSearchActive = onlineLoading || onlineLoaded || (onlineError != null && onlineQuery.isNotBlank())" in hub
    and "fun exitOnlineSearch()" in hub
    and "fun handleReaderHubBack()" in hub
    and "BackHandler(enabled = selectedTabName == ReaderHubTab.ONLINE.name && onlineSearchActive) {\n        exitOnlineSearch()\n    }" in hub
    and "onBack = { handleReaderHubBack() }," in hub
    and "onExitSearch = { exitOnlineSearch() }," in hub,
)
check(
    "阅读中心搜索返回注册在自定义阅读器/详情返回之前（低优先级）",
    hub.index("BackHandler(enabled = selectedTabName == ReaderHubTab.ONLINE.name && onlineSearchActive)")
    < hub.index("BackHandler(enabled = customReaderBook != null)")
    < hub.index("BackHandler(enabled = customReaderBook == null && (infoShelfBook != null || infoOnlineBook != null))"),
)

# --- 天气页：顶部渐隐层不再挂空 pointerInput 拦截 Hero 按钮 ---
weather_v3 = read("ui/screens/WeatherScreenV3.kt")
check(
    "天气页顶部渐隐遮罩不挂空 pointerInput",
    ".pointerInput(Unit) {}" not in weather_v3
    and "纯背景 Box 不挂 pointerInput" in weather_v3
    and "import androidx.compose.ui.input.pointer.pointerInput" not in weather_v3,
)

# --- 天气瓦片地图：长寿命 pointerInput 读取最新点位与回调 ---
tile_map = read("ui/screens/WeatherRealTileMap.kt")
check(
    "天气瓦片地图手势用 rememberUpdatedState 读取最新 points 与回调",
    "val latestPoints by rememberUpdatedState(points)" in tile_map
    and "val latestOnMapTap by rememberUpdatedState(onMapTap)" in tile_map
    and "val latestOnSelectProvince by rememberUpdatedState(onSelectProvince)" in tile_map
    and "val currentPoints = latestPoints" in tile_map
    and "currentPoints.forEach { p ->" in tile_map
    and "Modifier.pointerInput(interactive, onMapTap, points)" not in tile_map
    and tile_map.count("latestOnSelectProvince(it.province)") == 2
    and tile_map.count("latestOnMapTap?.invoke()") == 2,
)

# --- 天气地图卡：修复未定义 onSelectProvince，点击省份写回本地状态 ---
map_card = read("ui/screens/WeatherMapCardV3.kt")
check(
    "天气地图卡点击省份不再引用未定义的 onSelectProvince",
    "onSelectProvince" not in map_card
    and "geometry.provinceAt(mapPt.x, mapPt.y)?.let { selectedProvince = it.name }" in map_card,
)

# --- 视频全屏手势：方向锁定阈值改为 dp ---
video = read("media/VideoCenterScreen.kt")
check(
    "视频全屏横竖滑方向锁阈值按 dp 换算而非硬编码像素",
    "val axisLockPx = 26.dp.toPx()" in video
    and "26f" not in video[video.index("val axisLockPx = 26.dp.toPx()"):video.index("val axisLockPx = 26.dp.toPx()") + 1800]
    and "kotlin.math.abs(totalX) > axisLockPx" in video
    and "kotlin.math.abs(totalY) > axisLockPx" in video,
)

# --- 音乐播放页封面：横滑进度拖动只预览，松手提交一次 seek ---
player = read("media/MediaPlayerScreen.kt")
cover_start = player.index("var pendingSeekMs = -1L")
cover = player[cover_start:cover_start + 5200]
check(
    "音乐封面横滑进度拖动中只预览、松手才提交 seek",
    "var pendingSeekMs = -1L" in player
    and "pendingSeekMs = target" in cover
    and "container.media.seekTo(target)" not in cover
    and "if (dragMode == 1 && pendingSeekMs >= 0L) container.media.seekTo(pendingSeekMs)" in cover
    and "pendingSeekMs = -1L" in cover,
)

# --- 日志控制台：关闭搜索清空隐藏筛选 + 返回先关搜索 ---
log_console = read("ui/screens/LogConsoleScreen.kt")
check(
    "日志控制台关闭搜索时同步清空查询且返回键先关搜索",
    "import androidx.activity.compose.BackHandler" in log_console
    and "BackHandler(enabled = searching) {\n        searching = false\n        query = \"\"\n    }" in log_console
    and "if (searching) {\n                            searching = false\n                            query = \"\"\n                        } else {\n                            searching = true\n                        }" in log_console,
)

# --- 视频悬浮窗：控制行、播放键与小胶囊命中区 44dp，窗口高度同步 ---
win = read("media/VideoFloatingWindow.kt")
check(
    "视频悬浮窗控制行/播放键/文本胶囊命中区 44dp 且高度公式同步",
    "windowHeightDp = 44f + widthDp * 9f / 16f + if (controlsVisible) 44f else 0f" in win
    and "windowHeightDp = 44f + widthDp * 9f / 16f" in win
    and ".height(44.dp)\n                        .horizontalScroll(rememberScrollState())" in win
    and "IconButton(\n                        onClick = { if (player.isPlaying) player.pause() else player.play() },\n                        modifier = Modifier.size(44.dp)," in win
    and win.count(".height(44.dp)") >= 3
    and ".size(44.dp)\n                            .clip(RoundedCornerShape(50))\n                            .clickable(onClick = onRestoreFull)" in win
    and "controlsVisible = false" in win
    and "controlsVisible = !controlsVisible" in win
    and "if (enlarged) VIDEO_FLOATING_WINDOW_RESTORE else VIDEO_FLOATING_WINDOW_ENLARGE" in win,
)

# --- 剩余小热区：IconButton 动态扫描（排除 Voyage 迷你条 3 枚豁免） ---
small_buttons: list[str] = []
for path in sorted(APP.rglob("*.kt")):
    src = path.read_text(encoding="utf-8", errors="ignore")
    rel = path.relative_to(APP).as_posix()
    for m in re.finditer(r"(?<![A-Za-z0-9_])IconButton\(", src):
        start = m.start()
        idx = start + len("IconButton")
        depth = 0
        j = idx
        while j < len(src):
            c = src[j]
            if c == "(":
                depth += 1
            elif c == ")":
                depth -= 1
                if depth == 0:
                    break
            j += 1
        call = src[start:j + 1]
        for mm in re.finditer(r"Modifier\.(?:size|width|height)\((\d+(?:\.\d+)?)\.dp\)", call):
            if float(mm.group(1)) < 44:
                if rel == "media/MusicVoyageComponents.kt" and any(
                    k in call[:260] for k in ("onNext", "collapse", "onClose")
                ):
                    continue
                ln = src[:start].count("\n") + 1
                small_buttons.append(f"{rel}:{ln} {mm.group(0)}")
check(
    "全仓 IconButton 触摸目标均 >= 44dp（仅 Voyage 迷你条 3 枚窄条按钮显式豁免）",
    not small_buttons,
)

# --- 剩余按钮/芯片/日历格 44dp ---
checks_44 = {
    "filetools/BatchTaskScreen.kt": "modifier = Modifier.size(44.dp),",
    "media/MusicCloudScreen.kt": "modifier = Modifier.size(44.dp),",
    "media/MusicLibraryScreen.kt": "modifier = Modifier.size(44.dp)",
    "media/RadioScreen.kt": "modifier = Modifier.size(44.dp),",
    "media/MusicVoyageComponents.kt": "modifier = Modifier.size(44.dp).feelPress(modeSource),",
    "media/MusicEcosystemSheet.kt": "modifier = modifier.height(44.dp),",
    "reader/ReaderHubScreen.kt": "modifier = Modifier.size(44.dp),",
    "update/SoftwareUpdateDialog.kt": "modifier = Modifier.size(44.dp),",
    "update/GithubAccelProbe.kt": "modifier = Modifier.height(44.dp),",
    "life/AlmanacScreen.kt": ".size(44.dp)",
    "ui/screens/KizitonwoseCalendarScreen.kt": ".size(44.dp)",
    "ui/screens/WeatherMapCardV3.kt": "modifier = modifier.height(44.dp),",
}
for rel, token in checks_44.items():
    check(f"{rel} 触控目标已提升到 44dp", token in read(rel))
check(
    "音乐搜索删除历史/收藏按钮 44dp",
    read("media/MusicSearchScreen.kt").count("modifier = Modifier.size(44.dp),") == 2,
)

weather_full = read("ui/screens/WeatherMapFullScreenV3.kt")
check(
    "全屏天气地图返回/刷新/复位/图层/省份/底部按钮均 44dp",
    weather_full.count("modifier = Modifier.size(44.dp).clip(CircleShape)") == 2
    and "modifier = Modifier.height(44.dp)," in weather_full
    and "." + "height(44.dp)\n                        .clip(RoundedCornerShape(50))" in weather_full
    and weather_full.count("modifier = Modifier.weight(1f).height(44.dp),") == 2,
)

cinema = read("media/onlinecinema/CinemaHallUi.kt")
check(
    "影院筛选芯片/搜索/播放详情/删除/片单切换/操作按钮与片单 Tab 44dp",
    "modifier = modifier.height(44.dp)," in cinema
    and "onClick = onSearch,\n                    enabled = !searching,\n                    shape = CircleShape,\n                    color = scheme.primary,\n                    modifier = Modifier.size(44.dp)," in cinema
    and cinema.count("modifier = Modifier.height(44.dp),") >= 1
    and "onClick = { onRemove(record) },\n                                modifier = Modifier.size(44.dp)," in cinema
    and "onClick = { onDelete(playlist) },\n                            modifier = Modifier.size(44.dp)," in cinema
    and "modifier = Modifier.weight(1f).height(44.dp)," in cinema
    and "modifier = modifier.height(44.dp)," in cinema,
)

print(f"{passed}/{passed} Round v38w interaction bugfix assertions passed.")
