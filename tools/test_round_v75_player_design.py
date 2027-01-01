#!/usr/bin/env python3
"""v75 回归：清风影厅播放器界面统一设计（顶栏工具轨 / 玻璃控制坞 / 手势 HUD / 选集抽屉）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
player = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
version = (base / "core/AppVersion.kt").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

check("顶栏使用单一玻璃工具轨承载倍速/定时/更多/全屏", "CinemaToolbarAction(" in player and "CinemaToolbarDivider()" in player and "fun CinemaToolbarAction(" in player and "fun CinemaToolbarDivider()" in player)
check("工具轨动作统一 44dp 触控高度与无障碍语义", ".height(44.dp)" in player and "this.contentDescription = contentDescription" in player)
check("倍速显示统一走 cinemaSpeedLabel，不再出现 1.0x", "fun cinemaSpeedLabel(" in player and '.replace(".0x"' not in player)
check("定时菜单带图标与当前项勾选", "sleepMenu" in player and "Icons.Default.Timer" in player and "trailingIcon = {" in player)
check("中央控制改为单个玻璃胶囊（非五个散落圆钮）", "CinemaTransportButton(" in player and "Color(0x990B1220)" in player and "horizontalArrangement = Arrangement.spacedBy(6.dp)" in player)
check("中央播放键保持 58dp 主操作", "Modifier.size(58.dp)" in player)
check("底部控制坞为圆角玻璃面板并限宽居中", "Modifier.widthIn(max = 720.dp).fillMaxWidth()" in player and "RoundedCornerShape(22.dp)" in player and "Color(0xCC0B1220)" in player)
check("进度时间使用等宽数字样式", player.count('fontFeatureSettings = "tnum"') == 2 and "MaterialTheme.typography.labelSmall.copy(" in player)
check("未知时长时显示缓冲进度轨道", "progress = { (bufferedPercent / 100f)" in player and "drawStopIndicator = {}" in player)
check("缓冲提示显示真实缓冲百分比", 'bufferedPercent in 1..99 -> "正在缓冲 ${bufferedPercent}%"' in player and "bufferedPercent = exoPlayer.bufferedPercentage" in player)
check("双击快进/快退侧边 HUD 且连续双击累计秒数（不呼出整套控件）", "CinemaSeekFeedback" in player and "previous.seconds + 10" in player and "FastForward" in player and "FastRewind" in player and 'if (seekHud.forward) "+${seekHud.seconds} 秒" else "-${seekHud.seconds} 秒"' in player)
check("上下滑亮度/音量显示侧边竖向 HUD", "CinemaLevelKind" in player and "CinemaLevelFeedback" in player and "BrightnessMedium" in player and "VolumeUp" in player and "fillMaxHeight(levelHud.fraction.coerceIn(0.04f, 1f))" in player)
check("手势 HUD 自动收起（900ms / 1100ms）", "LaunchedEffect(seekFeedback?.key)" in player and "LaunchedEffect(levelFeedback?.key)" in player and "delay(1_100)" in player)
check("选集抽屉线路名净化并使用新配色", "cinemaFriendlyLineLabel(item.name, index)" in player and "Color(0xFF0B1220)" in player and "RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)" in player)
check("选集当前集标注改为播放中并显示已看进度", '"播放中"' in player and 'activeProgress?.let { "播放中 · $it%" } ?: "播放中"' in player and "已看 $watchedCount/${episodes.size}" in player)
check("片尾卡线路名同样净化内部代号", "lineName = endLine?.let { cinemaFriendlyLineLabel(it.name, session.activeLineIndex) }.orEmpty()" in player)
check("保留两个 QfDropdownMenu 兼容旧菜单审计", player.count("QfDropdownMenu(") == 2)
check("保留 108dp 顶栏与 86dp 底栏渐变兼容", "height(108.dp)" in player and "height(86.dp)" in player)
check("版本号仍为 2.6 / 26", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version)
check("未修改云端源加速逻辑", "refreshCatalogWithProbe" in (base / "media/VideoCloudSources.kt").read_text(encoding="utf-8"))

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
