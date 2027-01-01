#!/usr/bin/env python3
"""v47 静态验收：FeelCurve 非按钮效果 `elastic-tabs` 与 `stagger-list`（推荐页排行榜）。"""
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
    return (APP / path).read_text()


tabs_path = APP / "feel/FeelCurveElasticTabs.kt"
stagger_path = APP / "feel/FeelCurveStaggerList.kt"
check("新增 FeelCurveElasticTabs 组件文件", tabs_path.exists())
check("新增 FeelCurveStaggerList 组件文件", stagger_path.exists())
tabs = tabs_path.read_text() if tabs_path.exists() else ""
stagger = stagger_path.read_text() if stagger_path.exists() else ""

# ── elastic-tabs ─────────────────────────────────────────────
check("导出 QfElasticTabs，参数含 durationMs/stretch/gap",
      "fun QfElasticTabs(" in tabs
      and all(k in tabs for k in ("durationMs: Int = 360", "stretch: Dp = 10.dp", "gap: Dp = 4.dp")))
check("官方参数夹取 duration 220..600 / stretch 2..18dp / gap 2..10dp",
      all(k in tabs for k in (
          "durationMs.coerceIn(220, 600)", "stretch.coerceIn(2.dp, 18.dp)", "gap.coerceIn(2.dp, 10.dp)",
      )))
check("官方缓动 cubic-bezier(0.3, 1, 0.4, 1)",
      "CubicBezierEasing(0.3f, 1f, 0.4f, 1f)" in tabs)
check("标签行高 40dp、12sp、选中 600 / 未选中 400",
      ".height(40.dp)" in tabs and "fontSize = 12.sp" in tabs
      and "if (selected) FontWeight.SemiBold else FontWeight.Normal" in tabs)
check("指示条底部 4dp、圆角 2dp、绘制阶段读取动画值（不逐帧重组）",
      "val indicatorHeight = 4.dp" in tabs and "val indicatorCorner = 2.dp" in tabs
      and ".drawBehind {" in tabs and "indicatorWidth.value" in tabs and "indicatorLeft.value" in tabs)
check("拉伸序列：expandedWidth = clamp(target.width + stretch, 0, width)",
      "val expandedWidth = (targetWidth + stretchPx).coerceIn(0f, rowWidth)" in tabs)
check("拉伸居中：expandedLeft = clamp(target.left - (expanded - target)/2, 0, max(0, row - expanded))",
      "val expandedLeft = (targetLeft - (expandedWidth - targetWidth) / 2f)" in tabs
      and ".coerceIn(0f, (rowWidth - expandedWidth).coerceAtLeast(0f))" in tabs)
check("两段时长：split = round(duration × 0.45)，剩余时长回落",
      "val split = (effectiveMs * 0.45f).roundToInt().coerceAtLeast(1)" in tabs
      and "val settle = (effectiveMs - split).coerceAtLeast(1)" in tabs)
check("先拉伸再回落，left 与 width 同步并行动画",
      tabs.count("coroutineScope {") == 2
      and tabs.count("indicatorLeft.animateTo(") == 2
      and tabs.count("indicatorWidth.animateTo(") == 2
      and tabs.index("indicatorLeft.animateTo(expandedLeft") < tabs.index("indicatorLeft.animateTo(targetLeft"))
check("首次布局 / 关闭动效直接落位（snapTo），不播放过渡",
      "if (!initialized || effectiveMs <= 0)" in tabs
      and "indicatorLeft.snapTo(targetLeft)" in tabs and "indicatorWidth.snapTo(targetWidth)" in tabs)
check("未换标签时尺寸变化直接同步，不误播拉伸",
      "val activeChanged = active != lastActive" in tabs and "if (!activeChanged)" in tabs)
check("测量标签边界并观察容器宽度",
      "boundsInParent()" in tabs and "onGloballyPositioned" in tabs and "onSizeChanged" in tabs)
check("键盘：左右循环、Home/End 切换并转移焦点",
      all(k in tabs for k in ("Key.DirectionRight", "Key.DirectionLeft", "Key.MoveHome", "Key.MoveEnd", "requestFocus()"))
      and "KeyEventType.KeyDown" in tabs)
check("标签语义：selectable + selectableGroup + Role.Tab + selected 状态",
      ".selectable(" in tabs and ".selectableGroup()" in tabs
      and "role = Role.Tab" in tabs and "selected = selected" in tabs)
check("焦点可见：2dp focus border",
      "onFocusChanged" in tabs and "Modifier.border(2.dp, focusColor, tabShape)" in tabs)
check("不通过 width/height 动画移动指示条",
      ".width(" not in tabs and "animateContentSize" not in tabs)
check("elastic-tabs 无 TODO / console / any",
      not any(x in tabs for x in ["TODO", "console.", ": any", " as any"]))

# ── stagger-list ─────────────────────────────────────────────
check("导出 QfStaggerList 与 StaggerEntrance",
      "fun <T> QfStaggerList(" in stagger and "private fun StaggerEntrance(" in stagger)
check("官方默认 stagger 30 / duration 320 / rise 12dp / cap 8 / animateAdded true",
      all(k in stagger for k in (
          "staggerMs: Int = 30", "durationMs: Int = 320", "rise: Dp = 12.dp",
          "cap: Int = 8", "animateAdded: Boolean = true",
      )))
check("官方参数夹取 10..100 / 160..700 / 0..32dp / 2..20",
      all(k in stagger for k in (
          "staggerMs.coerceIn(10, 100)", "durationMs.coerceIn(160, 700)",
          "rise.coerceIn(0.dp, 32.dp)", "cap.coerceIn(2, 20)",
      )))
check("缓动使用官方 cubic-bezier(0.2, 0.8, 0.2, 1)（FeelSpec.pressEase）",
      "easing = FeelSpec.pressEase" in stagger
      and "CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)" in read("feel/FeelSpec.kt"))
check("入场只绘制 opacity 与 translateY（graphicsLayer，不逐帧重组）",
      "alpha = progress.value" in stagger
      and "translationY = (1f - progress.value) * risePx" in stagger
      and ".graphicsLayer {" in stagger)
check("延迟 = min(order, cap) × stagger，封顶后不继续等待",
      "min(order.coerceAtLeast(0), cap.coerceAtLeast(0)) * staggerMs.coerceAtLeast(1)" in stagger
      and "if (delayMs > 0) delay(delayMs.toLong())" in stagger)
check("稳定 key：按 key 排序并保留旧行状态",
      "items.map(key)" in stagger and "androidx.compose.runtime.key(id)" in stagger)
check("已知 key 记录：首次整组入场，之后仅 animateAdded 的新 key 入场",
      "val isNew = id !in previousKnown" in stagger
      and "firstFrame || (animateAdded && isNew)" in stagger
      and "SideEffect {" in stagger)
check("新增行按加入顺序编号（addedOrder），旧行不重播",
      "animateAdded && isNew -> addedOrder++" in stagger
      and "firstFrame -> index" in stagger)
check("关闭动效直接静态显示",
      "val shouldAnimate = remember { animate }" in stagger
      and "Animatable(if (shouldAnimate) 0f else 1f)" in stagger
      and "if (!shouldAnimate)" in stagger and "progress.snapTo(1f)" in stagger)
check("卸载取消：动画由 LaunchedEffect/Animatable 托管，无 window/document 监听",
      "LaunchedEffect(Unit)" in stagger and "window" not in stagger and "document" not in stagger)
check("stagger-list 无 TODO / console / any",
      not any(x in stagger for x in ["TODO", "console.", ": any", " as any"]))

# ── 推荐页接入 ────────────────────────────────────────────────
disc = read("reader/ReaderDiscoverPage.kt")
check("推荐页引入 QfElasticTabs 与 QfStaggerList",
      "import com.toolbox.allinone.feel.QfElasticTabs" in disc
      and "import com.toolbox.allinone.feel.QfStaggerList" in disc)
card_start = disc.find("private fun DiscoverRankingCard(")
card_end = disc.find("private fun DiscoverRankingRow(", card_start)
card = disc[card_start:card_end] if card_start >= 0 and card_end > card_start else ""
check("排行榜卡片使用 QfElasticTabs 替换旧胶囊标签行",
      "QfElasticTabs(" in card and "tabs = tabs" in card
      and "selectedIndex = selectedIndex" in card and "onSelect = onSelectTab" in card
      and "horizontalScroll" not in card and "RoundedCornerShape(50)" not in card)
check("排行榜卡片保留标题、实时榜单说明、空态与分隔线",
      all(k in card for k in ('Text("排行榜"', '"实时榜单 · 点击条目查看书籍详情"', '"该榜单暂无书籍"', "HorizontalDivider(")))
check("榜单书籍改用 QfStaggerList（官方默认参数显式传入）",
      all(k in card for k in (
          "QfStaggerList(", "items = books", "key = { discoverBookKey(it) }",
          "staggerMs = 30", "durationMs = 320", "rise = 12.dp", "cap = 8", "animateAdded = true",
      )))
check("每条榜单行仍保留原条目组件、序号、点击跳转与条目间隔线",
      "DiscoverRankingRow(" in card and "rank = index + 1" in card
      and "onClick = { onOpen(book) }" in card
      and "if (index != books.lastIndex)" in card)
check("榜单切换状态仍由 rankingIndex 驱动，没有新增额外页面/演示壳",
      "onSelectTab = { rankingIndex = it }" in disc
      and "DiscoverRankingCard(" in disc)

# ── 跨轮次约束 ───────────────────────────────────────────────
browser = read("filetools/MtFileBrowserUi.kt")
check("未改文件浏览器",
      not any(k in browser for k in ("QfElasticTabs", "QfStaggerList")))
check("未引入第三方品牌名或外部动画库",
      not any(b in tabs + stagger for b in ["Voyage", "voyages", "MeloX", "Moodist", "GSAP", "motion/react"]))
check("阅读器既有 FeelCurve 组件契约未受影响",
      "QfHighlightSearchText(" in read("reader/ReaderScreen.kt")
      and "QfSkeletonFileList(" in read("filetools/cloud/CloudDriveScreen.kt"))

print(f"\n{ok}/{ok + fail} passed")
sys.exit(0 if fail == 0 else 1)
