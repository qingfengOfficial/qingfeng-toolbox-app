#!/usr/bin/env python3
"""v74 回归：清风影厅播放器统一控制层 + 云端影视源清单走 GitHub 加速。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
player = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
controls = (base / "media/onlinecinema/NextPlayerCinemaControls.kt").read_text(encoding="utf-8")
cloud = (base / "media/VideoCloudSources.kt").read_text(encoding="utf-8")
cloud_ui = (base / "media/VideoCloudSourcesUi.kt").read_text(encoding="utf-8")
center = (base / "media/VideoCenterScreen.kt").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 播放器：单一自绘控制层，关闭原生 PlayerView 控制条
check("PlayerView 关闭原生控制条避免双控制层重叠", "useController = false" in player)
check("移除原生自动显示与原生缓冲层", "controllerAutoShow" not in player and "SHOW_BUFFERING_ALWAYS" not in player)
check("自定义控制层含显隐状态与自动隐藏计时", "var controlsVisible by remember" in player and "delay(3_500)" in player and "controlsVisible = false" in player)
check("单击画面切换控制层，不依赖原生控制条", "override fun onSingleTapConfirmed" in player and "toggleControls()" in player)
check("触摸事件由手势检测器消费，原生控件不再抢事件", "detector.onTouchEvent(event)\n                        true" in player)
check("中央自绘播放控制接入 NextPlayer 三键布局并保留播放/暂停", all(t in player for t in [
    "CinemaNextControlsMiddle(",
    "togglePlayPause()",
    "stepEpisode(-1)",
    "stepEpisode(1)",
]) and all(t in controls for t in [
    "CinemaNextControlsMiddle(",
    "Icons.Default.SkipPrevious",
    "Icons.Default.SkipNext",
    "Icons.Default.PlayArrow",
    "Icons.Default.Pause",
]))
check("缓冲提示改为居中紧凑胶囊且与播放按钮互斥", "overlayVisible && !buffering && error == null" in player and "正在缓冲…" in player and "正在连接直播源…" in player and "RoundedCornerShape(18.dp)" in player)
check("底部进度条与时间显示改为 NextPlayer 风格并保留定位逻辑", "CinemaNextControlsBottom(" in player and "CinemaNextSeekbar(" in controls and "formatCinemaPlayerTime(" in player and "durationMs > 0L" in controls and "exoPlayer.seekTo(target)" in player)
check("线路显示名净化：内部代号降级为线路 N", "internal fun cinemaFriendlyLineLabel(" in player and "cinemaFriendlyLineLabel(rawLineLabel, index)" in player)
check("副标题不再重复倍速", '"点播 · $sourceSummary".trimEnd().trimEnd(\'·\').trimEnd()' in player)

# 云端影视源：清单加载优先 GitHubAccel 探活可用线路，jsDelivr 仅末尾兜底
check("强制刷新不再把 jsDelivr 提到最前", "jsdelivrFirst" not in cloud and "if (force) addAll(" not in cloud)
check("清单读取统一走 GithubAccel.rank 探活排序", "GithubAccel.rank(primary, force)" in cloud)
check("探活可用线路优先、jsDelivr 仅末尾备选", "val usable = ranked.filter { it.usable }.map { it.url }" in cloud and "addAll(CATALOG_URLS.drop(1))" in cloud and cloud.index("addAll(usable)") < cloud.index("addAll(CATALOG_URLS.drop(1))"))
check("显式刷新先弹 GitHub 加速探活弹窗并复用排序结果", "suspend fun refreshCatalogWithProbe(" in cloud and "GithubAccelProbeHub.probeWithDialog(" in cloud and "preRanked = routes.takeIf { it.isNotEmpty() }" in cloud)
check("取消探活不会落兜底清单", "if (error is GithubAccelProbeCancelledException) throw error" in cloud)
check("加速线路来源明确标注 GitHub 加速", '"$host（GitHub 加速）"' in cloud)
check("清单刷新入口使用带探活弹窗的刷新", "refreshCatalogWithProbe(context)" in cloud_ui and "refreshCatalogWithProbe(context)" in center)
check("取消刷新有明确提示且不崩溃", "已取消刷新云端影视源清单" in cloud_ui and "GithubAccelProbeCancelledException" in center)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
