#!/usr/bin/env python3
"""v75→v81 回归：清风影厅播放器改为 NextPlayer 开源控制层（顶栏 / 三键中央 / 细轨进度条 / 圆形动作行 / 锁屏）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
player = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
controls = (base / "media/onlinecinema/NextPlayerCinemaControls.kt").read_text(encoding="utf-8")
version = (base / "core/AppVersion.kt").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 来源与许可
check("控制层头部保留 NextPlayer 上游地址、提交、版权与 GPL-3.0 声明", all(t in controls for t in [
    "https://github.com/anilbeesetti/nextplayer",
    "472ef50b42858d08f2250287136461067a2cd39c",
    "Copyright (C) Anil Kumar Beesetti and NextPlayer contributors",
    "GNU General Public License v3.0",
    "Modifications for 清风工具箱",
]))
check("旧自研玻璃工具轨已移除", "CinemaToolbarAction" not in player and "CinemaToolbarDivider" not in player and "CinemaTransportButton" not in player)

# 顶栏（ControlsTopView 适配）
check("顶栏使用 NextPlayer ControlsTopView 结构：返回圆钮 + 标题/副标题 + 线路钮 + 内联动作 + 更多", all(t in player for t in [
    "CinemaNextControlsTop(",
    "CinemaPlayerTopAction.PLAYLIST",
    "CinemaPlayerTopAction.CAST",
    "lineMenuOpen",
]) and all(t in controls for t in [
    "fun CinemaNextControlsTop(",
    "fixedWidth = 40.dp + 16.dp + 16.dp",
    "actionSlots - 1",
    "fun CinemaPlayerButton(",
    "CinemaPlayerButtonBlackAlpha",
]))
check("顶栏窄屏自适应内联动作与标题最小宽度沿用 NextPlayer 算式", "160.dp" in controls and "/ 48.dp" in controls and "topActions.take(inlineActionCount)" in controls)

# 中央（ControlsMiddleView 适配）
check("中央控制改为 NextPlayer 上一集 / 64dp 播放暂停 / 下一集三键布局", all(t in controls for t in [
    "fun CinemaNextControlsMiddle(",
    "Arrangement.spacedBy(40.dp, alignment = Alignment.CenterHorizontally)",
    "modifier = Modifier.size(64.dp)",
    "modifier = Modifier.size(48.dp)",
    "Icons.Default.SkipPrevious",
    "Icons.Default.SkipNext",
    "Icons.Default.PlayArrow",
    "Icons.Default.Pause",
]) and "CinemaNextControlsMiddle(" in player)

# 底部（ControlsBottomView + PlayerSeekbar SimpleSlider 适配）
check("底栏使用 NextPlayer 时间药丸 + 细轨进度条 + 可横滑圆形动作行", all(t in controls for t in [
    "fun CinemaNextControlsBottom(",
    "CinemaPlayerButtonBlackAlpha",
    "fun CinemaNextSeekbar(",
    "horizontalScroll(state = rememberScrollState())",
]))
check("进度条沿用 NextPlayer 细轨/白色圆钮视觉（4dp 轨 + 16/22dp 圆钮）", all(t in controls for t in [
    "height(4.dp)",
    "Color.White.copy(alpha = 0.5f)",
    "if (focused) 22.dp else 16.dp",
    "shadow(4.dp, CircleShape)",
    ".background(Color.White, CircleShape)",
    "CinemaPlayerAccent",
]))
check("时间药丸可点击切换已播/剩余时间", "showRemainingTime" in player and "onToggleTimeDisplay" in controls and 'append("-")' in controls and "fun formatCinemaPlayerTime(" in player)
check("当前集药丸复用选集抽屉入口", "chapterLabel" in controls and "onChapterClick" in controls and "cinemaEpisodeShortLabel(episode, session.episodeIndex, line.episodes.size)" in player)
check("底栏保留选集/锁屏/画面比例/画中画/投屏/定时/倍速/全屏动作", all(t in player for t in [
    "Icons.AutoMirrored.Filled.PlaylistPlay",
    "Icons.Default.LockOpen",
    "Icons.Default.AspectRatio",
    "Icons.Default.PictureInPictureAlt",
    "Icons.Default.Cast",
    "Icons.Default.Timer",
    "cinemaSpeedLabel(",
    "Icons.Default.ScreenRotation",
]))
check("锁屏后只保留 NextPlayer 同款左上角解锁钮并拦截单击/双击/长按/滑动", all(t in controls for t in [
    "fun CinemaNextLockedControls(",
    "safeDrawingPadding()",
    "Icons.Default.Lock",
]) and all(t in player for t in [
    "CinemaNextLockedControls(",
    "if (controlsLocked) return",
    "if (live || controlsLocked) return false",
    "if (!controlsLocked) toggleControls()",
]))
check("线路选择迁入顶栏下拉并保留当前项勾选与切线路带进度", "CinemaPlayerButton(" in player and "线路 ${sourceIndex + 1}" in player and "QfDropdownMenu(expanded = lineMenuOpen" in player and "pendingSeekMs = exoPlayer.currentPosition.toInt()" in player)
check("画面比例按钮循环 FIT/FILL/ZOOM 并写回 PlayerView", "fun cycleResizeMode()" in player and "AspectRatioFrameLayout.RESIZE_MODE_ZOOM" in player and "update = { view -> view.resizeMode = resizeMode }" in player)
check("底栏动作行复用 NextPlayer 圆形按钮点击区", "CinemaPlayerButton(" in player and "CinemaPlayerButtonBlackAlpha" in controls)

# 保留的清风影厅业务 / 手势 / 反馈
check("缓冲提示显示真实缓冲百分比", 'bufferedPercent in 1..99 -> "正在缓冲 ${bufferedPercent}%"' in player and "bufferedPercent = exoPlayer.bufferedPercentage" in player)
check("双击快进/快退侧边 HUD 且连续双击累计秒数", "CinemaSeekFeedback" in player and "previous.seconds + 10" in player and "FastForward" in player and "FastRewind" in player and 'if (seekHud.forward) "+${seekHud.seconds} 秒" else "-${seekHud.seconds} 秒"' in player)
check("上下滑亮度/音量显示侧边竖向 HUD", "CinemaLevelKind" in player and "CinemaLevelFeedback" in player and "BrightnessMedium" in player and "VolumeUp" in player and "fillMaxHeight(levelHud.fraction.coerceIn(0.04f, 1f))" in player)
check("手势 HUD 自动收起（900ms / 1100ms）", "LaunchedEffect(seekFeedback?.key)" in player and "LaunchedEffect(levelFeedback?.key)" in player and "delay(1_100)" in player)
check("选集抽屉线路名净化并使用新配色", "cinemaFriendlyLineLabel(item.name, index)" in player and "Color(0xFF0B1220)" in player and "RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)" in player)
check("选集当前集标注改为播放中并显示已看进度", '"播放中"' in player and 'activeProgress?.let { "播放中 · $it%" } ?: "播放中"' in player and "已看 $watchedCount/${episodes.size}" in player)
check("片尾卡线路名同样净化内部代号", "lineName = endLine?.let { cinemaFriendlyLineLabel(it.name, session.activeLineIndex) }.orEmpty()" in player)
check("保留睡眠定时/更多/线路三个 QfDropdownMenu 菜单", player.count("QfDropdownMenu(") == 3)
check("版本号仍为 2.6 / 26", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version)
check("未修改云端源加速逻辑", "refreshCatalogWithProbe" in (base / "media/VideoCloudSources.kt").read_text(encoding="utf-8"))
check("未直接导入 Material3 Slider（走 QfSeekBar 统一入口）", "import androidx.compose.material3.Slider" not in controls and "QfSeekBar(" in controls and "fun QfSeekBar(" in (base / "ui/theme/QfIosControls.kt").read_text(encoding="utf-8"))

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
