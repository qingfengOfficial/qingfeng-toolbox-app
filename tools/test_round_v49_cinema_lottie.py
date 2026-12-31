from pathlib import Path
import json
import re

ROOT = Path(__file__).resolve().parents[1]
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/CinemaHallUi.kt"
player_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaPlayerScreen.kt"
version_path = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt"
changelog_path = ROOT / "CHANGELOG_v2.6.md"
gradle_path = ROOT / "app/build.gradle.kts"
lottie_path = ROOT / "app/src/main/res/raw/cinema_play_pulse.json"

ui = ui_path.read_text(encoding="utf-8")
player = player_path.read_text(encoding="utf-8")
version = version_path.read_text(encoding="utf-8")
preview = preview_path.read_text(encoding="utf-8")
changelog = changelog_path.read_text(encoding="utf-8") if changelog_path.exists() else ""
gradle = gradle_path.read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 依赖与自绘 Lottie 资产
check("新增 Lottie Compose 6.6.0 依赖", 'implementation("com.airbnb.android:lottie-compose:6.6.0")' in gradle)
check("原创 Lottie JSON 存在且合法", lottie_path.exists())
lottie = {}
if lottie_path.exists():
    try:
        lottie = json.loads(lottie_path.read_text(encoding="utf-8"))
    except Exception:
        lottie = {}
layers = lottie.get("layers", []) if isinstance(lottie, dict) else []
names = [x.get("nm") for x in layers if isinstance(x, dict)]
check("Lottie JSON 含 120 帧循环与脉冲环/圆盘/播放三层", lottie.get("fr") == 60 and lottie.get("op") == 120 and names == ["pulse-ring", "core-disc", "play"])
check("Lottie JSON 含缩放/透明/播放键呼吸关键帧", '"a": 1' in lottie_path.read_text(encoding="utf-8") and "46" in lottie_path.read_text(encoding="utf-8") and "96" in lottie_path.read_text(encoding="utf-8") and "[92, 92, 100]" in lottie_path.read_text(encoding="utf-8"))
check("Kotlin 引入 Lottie 组合与 RawRes 规格", all(x in ui for x in ["import com.airbnb.lottie.compose.LottieAnimation", "import com.airbnb.lottie.compose.LottieCompositionSpec", "import com.airbnb.lottie.compose.LottieConstants", "import com.airbnb.lottie.compose.rememberLottieComposition", "import com.toolbox.allinone.R", "LottieCompositionSpec.RawRes(R.raw.cinema_play_pulse)", "LottieConstants.IterateForever"]))

# CinemaPlayLoader
loader = ui[ui.index("internal fun CinemaPlayLoader("):ui.index("private fun CinemaEqualizerBars(")]
check("CinemaPlayLoader 预览/关闭动效走静态 Canvas", "val still = LocalInspectionMode.current || !LocalMotionEnabled.current" in loader and "if (!still) {" in loader and "Canvas(modifier)" in loader)
check("CinemaPlayLoader 设备端播放 Lottie 且解析失败回退静态图", "LottieAnimation(" in loader and "if (composition != null)" in loader and loader.count("Canvas(modifier)") == 1)
check("Hero 骨架中心改用 CinemaPlayLoader 并移除旧静态箭头", "CinemaPlayLoader(" in ui[ui.index("fun CinemaHeroSkeleton("):ui.index("internal fun CinemaOnAirPulse(")] and "Icons.Default.PlayArrow" not in ui[ui.index("fun CinemaHeroSkeleton("):ui.index("internal fun CinemaOnAirPulse(")])
featured = ui[ui.index("fun CinemaFilmCard("):ui.index("private fun CinemaVideoCard(")]
check("横屏视频卡取源遮罩接入 CinemaPlayLoader", "CinemaPlayLoader(Modifier.size(58.dp))" in featured)

# 详情页播放光环
detail = ui[ui.index("fun CinemaFilmDetailContent("):]
check("详情播放键外层 86dp 容器 + CinemaPlayHalo", "Modifier.align(Alignment.Center).size(86.dp)" in detail and "CinemaPlayHalo(Modifier.matchParentSize(), color = Color.White)" in detail and "Modifier.size(54.dp)" in detail)
halo = ui[ui.index("private fun CinemaPlayHalo("):ui.index("fun CinemaHeroSkeleton(")]
check("CinemaPlayHalo 设备端外扩淡出、预览双层静态光环", "initialValue = 0f" in halo and "targetValue = 1f" in halo and "durationMillis = 1900" in halo and "0.31f + 0.14f * progress" in halo and "0.16f" in halo)
check("详情取片源状态改用 CinemaPlayLoader", "CinemaPlayLoader(Modifier.size(40.dp))" in detail)

# 直播均衡器
eq = ui[ui.index("private fun CinemaEqualizerBars("):ui.index("private fun CinemaPlayHalo(")]
check("新增四柱均衡器 3dp×14dp 与交错反向动画", "repeat(4)" in eq and "width(3.dp)" in eq and "height(14.dp)" in eq and "RepeatMode.Reverse" in eq and "460 + index * 90" in eq)
check("均衡器预览/关闭动效时静止为固定柱高", "listOf(0.55f, 0.96f, 0.72f, 0.42f)" in eq and "LocalInspectionMode.current || !LocalMotionEnabled.current" in eq)
channel = ui[ui.index("fun CinemaChannelCard("):ui.index("private fun CinemaHealthChip(")]
check("频道卡当前节目行接入均衡器", "CinemaEqualizerBars(color = scheme.primary)" in channel and channel.index("CinemaEqualizerBars(") < channel.index("nowProgram.title"))

# 播放器界面
check("CinemaOnAirPulse 提升为包内可见供播放器复用", "internal fun CinemaOnAirPulse(" in ui and "CinemaOnAirPulse(color = Color(0xFFFF8A80))" in player)
check("播放器顶部 108dp 与底部 86dp 渐变遮罩", "height(108.dp)" in player and "height(86.dp)" in player and player.count("Brush.verticalGradient(") >= 2)
check("播放器 6 个胶囊统一玻璃描边", player.count("border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))") == 6 and "Color.Black.copy(alpha = 0.42f)" in player)
check("播放器点播副标题统一显示公版片源/线路与倍速", 'else "公版片源 · "' in player and '"点播 · "' in player)
check("缓冲面板改为带文案的深蓝卡片", '"正在缓冲…"' in player and '"正在连接直播源…"' in player and "Color(0xFF6EA8FF)" in player and "RoundedCornerShape(18.dp)" in player)
check("快进快退提示胶囊加描边与深色底", "Color(0xCC0B1220)" in player and "Color.White.copy(alpha = 0.16f)" in player)
check("播放核心逻辑未改（ExoPlayer/PiP/投屏/手势/定时/续播）", all(x in player for x in ["ExoPlayer.Builder(context).build()", "enterPictureInPictureMode(", "DlnaCastSheet(", "GestureDetector(ctx", "sleepMinutes", "VideoCenterStore.updateProgress(", "setPlaybackSpeed(speed)"]))

# 预览不变
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("仍为 6 张清风影厅截图", len(previews) == 6 and preview.count("@PreviewTest") == 6)
check("预览高度保持不变：1112/799/940", 'name = "清风影厅片库", widthDp = 390, heightDp = 1112' in preview and 'name = "清风影厅暗色片库", widthDp = 390, heightDp = 799' in preview and 'name = "清风影厅影片详情", widthDp = 390, heightDp = 940' in preview)

# 公告/日志
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v49 Lottie 与播放器公告并排在 v48 前", 'id = "v2_6_cinema_lottie_2026_12_19"' in ann and ann.index("v2_6_cinema_lottie_2026_12_19") < ann.index("v2_6_cinema_motion_2026_12_19"))
check("公告说明 Lottie/均衡器/能量光环/播放器视觉", all(x in version for x in ["Lottie Compose", "播放脉冲", "均衡器", "能量光环", "缓冲面板"]))
check("版本号冻结 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and "v2_6_cinema_motion_2026_12_19" in version and "v2_5_full_viewer_2026_12_14" in version)
check("CHANGELOG 追加第四十四节 Round v49", "## 四十四、" in changelog and "Round v49" in changelog and "Lottie" in changelog and "均衡器" in changelog and "能量光环" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)