#!/usr/bin/env python3
"""v61 静态验收：FeelCurve 非按钮效果 scroll-progress-line / reading-progress-ring / nav-indicator。"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
ok = 0
fail = 0


def check(name, cond):
    global ok, fail
    if cond:
        ok += 1
        print(f"  PASS {name}")
    else:
        fail += 1
        print(f"  FAIL {name}")


def read(path):
    return (APP / path).read_text(encoding="utf-8")


progress_path = APP / "feel/FeelCurveScrollProgress.kt"
nav_path = APP / "feel/FeelCurveNavIndicatorTabs.kt"
check("新增 FeelCurveScrollProgress 组件文件", progress_path.exists())
check("新增 FeelCurveNavIndicatorTabs 组件文件", nav_path.exists())
progress = progress_path.read_text() if progress_path.exists() else ""
nav = nav_path.read_text() if nav_path.exists() else ""

# ── scroll-progress-line ─────────────────────────────────────
check("导出 qfScrollProgressLine 与 qfScrollProgress",
      "fun Modifier.qfScrollProgressLine(" in progress and "fun LazyListState.qfScrollProgress(): Float" in progress)
check("官方默认 height 3dp / smooth 0.2 / glow 0.3",
      all(k in progress for k in ("height: Dp = 3.dp", "smooth: Float = 0.2f", "glow: Float = 0.3f")))
check("官方参数夹取 height 2..6dp / smooth 0.08..0.4 / glow 0..0.8",
      all(k in progress for k in (
          "height.coerceIn(2.dp, 6.dp)", "smooth.coerceIn(0.08f, 0.4f)", "glow.coerceIn(0f, 0.8f)",
      )))
check("每帧按 smooth 向目标比例逼近（withFrameNanos + delta * safeSmooth）",
      "withFrameNanos" in progress and "current.floatValue + delta * safeSmooth" in progress
      and "snapshotFlow { target.value }" in progress and "collectLatest" in progress)
check("顶部/底部边界：顶部 0、无法继续滚动时 1",
      "firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0" in progress
      and "if (!canScrollForward) return 1f" in progress)
check("在绘制阶段读进度并绘制轨道/填充/光晕",
      ".drawWithContent {" in progress and "drawContent()" in progress
      and "val fillWidth = size.width * fraction" in progress
      and "drawRect(brush = glowBrush" in progress)
check("关闭动效直接显示目标比例（返回 target）",
      "return if (motionEnabled) current else target" in progress and "LocalMotionEnabled.current" in progress)
check("进度语义：progressBarRangeInfo + contentDescription",
      "progressBarRangeInfo = ProgressBarRangeInfo(" in progress and "description: String = \"滚动进度\"" in progress)

# ── reading-progress-ring ────────────────────────────────────
check("导出 QfReadingProgressRing",
      "fun QfReadingProgressRing(" in progress)
check("官方默认线宽 6dp（夹取 2..10dp）",
      "strokeWidth: Dp = 6.dp" in progress and "strokeWidth.coerceIn(2.dp, 10.dp)" in progress)
check("从正上方顺时针绘制：startAngle = -90f、sweep = 360f × progress",
      "startAngle = -90f" in progress and "val sweep = 360f * fraction" in progress)
check("中心显示百分比文本并用整数派生避免逐帧重组",
      'text = "$percent%"' in progress and "derivedStateOf { (latestProgress().coerceIn(0f, 1f) * 100f).roundToInt()" in progress)
check("进度环语义：contentDescription + stateDescription + progressBarRangeInfo",
      "clearAndSetSemantics" in progress and 'description: String = "阅读进度"' in progress
      and "stateDescription = \"$percent%\"" in progress)
check("支持自定义配色（主题 primary/阅读器前景色）与光晕关闭",
      "color: Color = MaterialTheme.colorScheme.primary" in progress
      and "trackColor: Color = color.copy(alpha = 0.16f)" in progress
      and "if (safeGlow > 0f)" in progress)

# ── nav-indicator ────────────────────────────────────────────
check("导出 QfNavIndicatorTabs / QfNavIndicatorTab",
      "fun QfNavIndicatorTabs(" in nav and "data class QfNavIndicatorTab(" in nav)
check("官方默认 duration 260 / thickness 2dp / glow true，夹取 120..500 / 1..4dp",
      all(k in nav for k in (
          "durationMs: Int = 260", "thickness: Dp = 2.dp", "glow: Boolean = true",
          "durationMs.coerceIn(120, 500)", "thickness.coerceIn(1.dp, 4.dp)",
      )))
check("官方缓动 cubic-bezier(0.2, 0.8, 0.2, 1) 且无 spring/keyframes",
      "CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)" in nav
      and "spring(" not in nav and "keyframes" not in nav)
check("left/width 共用同一时长过渡，首帧/缩放/关闭动效直接落位",
      "indicatorLeft.animateTo(targetLeft, tween(effectiveMs, easing = NavIndicatorEase))" in nav
      and "indicatorWidth.animateTo(targetWidth, tween(effectiveMs, easing = NavIndicatorEase))" in nav
      and "indicatorLeft.snapTo(targetLeft)" in nav and "indicatorWidth.snapTo(targetWidth)" in nav
      and "val resized = containerWidthPx > 0f && containerWidthPx != lastContainerWidth" in nav
      and "!initialized || !activeChanged || resized || effectiveMs <= 0" in nav)
check("单一指示条按标签实测 boundsInParent 绘制，不逐帧改宽度",
      "boundsInParent()" in nav and "indicatorLeft.value" in nav and "indicatorWidth.value" in nav
      and ".width(" not in nav and "animateContentSize" not in nav)
check("微光随指示条走且只做一次性绘制",
      "if (glow)" in nav and "indicatorColor.copy(alpha = 0.22f)" in nav and "indicatorColor.copy(alpha = 0.50f)" in nav)
check("语义：selectableGroup + Role.Tab + selected 状态 + 焦点环",
      ".selectableGroup()" in nav and "role = Role.Tab" in nav and "selected = selected" in nav
      and "onFocusChanged" in nav and "Modifier.border(2.dp, focusColor, tabShape)" in nav)
check("键盘：方向键/Home/End 移动选中并转移焦点",
      all(k in nav for k in ("Key.DirectionRight", "Key.DirectionLeft", "Key.DirectionUp", "Key.DirectionDown",
                             "Key.MoveHome", "Key.MoveEnd", "requestFocus()")),
      )
check("nav-indicator 无 TODO / console / any / 第三方品牌名",
      not any(x in nav for x in ["TODO", "console.", ": any", " as any", "Voyage", "GSAP"]))

# ── 页面接入 ──────────────────────────────────────────────────
weather = read("ui/screens/WeatherScreenV3.kt")
check("天气主界面接入滚动进度线（白色线 + 顶部遮罩之上、全屏地图之下）",
      "import com.toolbox.allinone.feel.qfScrollProgressLine" in weather
      and "progress = { listState.qfScrollProgress() }" in weather
      and ".zIndex(1f)" in weather and ".zIndex(2f)" in weather
      and weather.index(".zIndex(1f)") < weather.index("WeatherMapFullScreenV3("))
check("天气进度线只读 listState，不覆盖 Hero 点击",
      "Color.White.copy(alpha = 0.92f)" in weather and "pointerInput" not in weather[weather.index(".zIndex(1f)") - 260:weather.index(".zIndex(1f)") + 420])

settings = read("ui/screens/SettingsScreen.kt")
check("设置页主列表接入滚动进度线",
      "val settingsListState = rememberLazyListState()" in settings
      and "state = settingsListState" in settings
      and "qfScrollProgressLine(settingsListState)" in settings)

reader_hub = read("reader/ReaderHubScreen.kt")
check("阅读空间书架接入滚动进度线",
      "val shelfListState = rememberLazyListState()" in reader_hub
      and "state = shelfListState" in reader_hub
      and "qfScrollProgressLine(shelfListState)" in reader_hub)
check("阅读书籍详情进度卡改用 QfReadingProgressRing",
      "QfReadingProgressRing(" in reader_hub
      and "progress = { progress.coerceIn(0, 100) / 100f }" in reader_hub
      and "LinearProgressIndicator(\n                                        progress = { progress.coerceIn(0, 100) / 100f }" not in reader_hub)

discover = read("reader/ReaderDiscoverPage.kt")
check("在线阅读推荐页接入滚动进度线",
      "val listState = rememberLazyListState()" in discover
      and "state = listState" in discover
      and "qfScrollProgressLine(listState)" in discover)
check("推荐页保留 QfElasticTabs / QfStaggerList 既有接入",
      "QfElasticTabs(" in discover and "QfStaggerList(" in discover)

reader_screen = read("reader/ReaderScreen.kt")
check("阅读器底栏进度改用 QfReadingProgressRing 并保持 displayProgress 契约",
      "QfReadingProgressRing(" in reader_screen
      and "progress = { displayProgress }" in reader_screen
      and "val displayProgress = seekPreview ?: if (progressScope == ReaderProgressScope.BOOK) readerBookProgress else displayChapterProgress" in reader_screen
      and "ReaderSeekBar(" in reader_screen and 'contentDescription = "阅读进度"' in reader_screen)
check("阅读器保留书签/翻页/高亮检索既有 FeelCurve 组件",
      all(k in reader_screen for k in ("QfBookmarkToggleButton(", "QfHighlightSearchText(", "QfReadingProgressRing(")))

diagnostics = read("ui/screens/NetworkDiagnosticsScreen.kt")
check("网络诊断标签栏改用 QfNavIndicatorTabs",
      "QfNavIndicatorTabs(" in diagnostics and "tabs = diagTabs" in diagnostics
      and "selectedIndex = mode.ordinal" in diagnostics
      and "DiagMode.entries.getOrNull(index)?.let { switchMode(it) }" in diagnostics)
check("网络诊断移除旧 TabRow/Tab 调用且保留 5 个模式",
      "TabRow(" not in diagnostics
      and not re.search(r"(?<![A-Za-z0-9_])Tab\(", diagnostics)
      and all(k in diagnostics for k in ['PING("Ping")', 'DNS("DNS")', 'TCP("TCP 端口")', 'SUBNET("IP 子网")', 'WOL("唤醒")']))

# ── 跨轮次约束 ───────────────────────────────────────────────
browser = read("filetools/MtFileBrowserUi.kt")
check("未改文件浏览器", not any(k in browser for k in ("QfNavIndicatorTabs", "QfReadingProgressRing", "qfScrollProgressLine")))
check("未新增依赖、未引入第三方品牌名",
      "Voyage" not in progress + nav and "GSAP" not in progress + nav
      and "valentinilk" not in progress + nav)
check("新增组件无 TODO / console / any",
      not any(x in progress + nav for x in ["TODO", "console.", ": any", " as any"]))

print(f"\n{ok}/{ok + fail} passed")
sys.exit(0 if fail == 0 else 1)
