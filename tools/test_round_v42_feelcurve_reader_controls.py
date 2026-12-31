#!/usr/bin/env python3
"""v42 阅读页接入 FeelCurve view-flip / bookmark-toggle 静态验收（不编译、不跑 Gradle）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"
COMP = SRC / "feel/FeelCurveReaderControls.kt"
HUB = SRC / "reader/ReaderHubScreen.kt"
SCREEN = SRC / "reader/ReaderScreen.kt"

checks = []


def check(name, cond, detail=""):
    checks.append((name, bool(cond), detail))


c = COMP.read_text()
hub = HUB.read_text()
screen = SCREEN.read_text()

check("组件文件存在且包名正确", "package com.toolbox.allinone.feel" in c)
check("导出 QfViewFlipButton", "fun QfViewFlipButton(" in c)
check("导出 QfBookmarkToggleButton", "fun QfBookmarkToggleButton(" in c)

# ---- view-flip ----
check("view-flip 官方默认 8dp/320ms", "radius: Dp = 8.dp" in c and "durationMs: Int = 320" in c)
check("view-flip 参数夹取 2..14dp 与 100..1200ms", "radius.coerceIn(2.dp, 14.dp)" in c and "durationMs.coerceIn(100, 1200)" in c)
check("view-flip 绕 X 轴翻转半圈", "Animatable(if (gridMode) 180f else 0f)" in c and "rotationX = angle" in c and "rotationX = angle - 180f" in c)
check("view-flip 双面在 90 度切换 alpha", "alpha = if (angle < 90f) 1f else 0f" in c and "alpha = if (angle >= 90f) 1f else 0f" in c)
check("view-flip 角度只在 graphicsLayer 读取", "val angle = flip.value" in c and "graphicsLayer {" in c)
check("view-flip 透视 cameraDistance", "cameraDistance = cameraDistancePx" in c and "12.dp.toPx()" in c)
check("view-flip 动效关闭直接吸附目标面", "if (!motionEnabled) {" in c and "flip.snapTo(target)" in c)
check("view-flip 使用 tween duration 动画", "flip.animateTo(target, tween(durationMillis = ms, easing = FastOutSlowInEasing))" in c)
check("view-flip 44dp 触控目标与焦点环", ".size(44.dp)" in c and "Modifier.border(2.dp, tint, touchShape)" in c)
check("view-flip 原生可切换语义", "toggleable(" in c and "role = Role.Button" in c and "value = gridMode" in c)
check("view-flip 保留原有无障碍描述", 'listDescription: String = "切换列表布局"' in c and 'gridDescription: String = "切换网格布局"' in c and 'gridStateLabel: String = "网格视图"' in c and 'listStateLabel: String = "列表视图"' in c)
check("view-flip 语义合并与描述", "semantics(mergeDescendants = true)" in c and "contentDescription = if (gridMode) listDescription else gridDescription" in c and "stateDescription = if (gridMode) gridStateLabel else listStateLabel" in c)
check("view-flip 图标底面圆角使用 radius", "RoundedCornerShape(radius.coerceIn(2.dp, 14.dp))" in c)

# ---- bookmark-toggle ----
check("bookmark-toggle 官方默认 12dp/320ms", "lift: Dp = 12.dp" in c and "durationMs: Int = 320" in c)
check("bookmark-toggle 参数夹取 4..24dp 与 100..1200ms", "lift.coerceIn(4.dp, 24.dp)" in c and "durationMs.coerceIn(100, 1200)" in c)
check("bookmark-toggle 官方 SVG 路径", all(k in c for k in (
    "moveTo(5f * unit, 4f * unit)",
    "quadraticTo(5f * unit, 2f * unit, 7f * unit, 2f * unit)",
    "lineTo(17f * unit, 2f * unit)",
    "quadraticTo(19f * unit, 2f * unit, 19f * unit, 4f * unit)",
    "lineTo(19f * unit, 22f * unit)",
    "lineTo(12f * unit, 17f * unit)",
    "lineTo(5f * unit, 22f * unit)",
)))
check("bookmark-toggle 2/24 描边与圆角连接", "Stroke(width = 2f * unit, join = StrokeJoin.Round)" in c)
check("bookmark-toggle 选中实心/未选中空心", "if (checked) {" in c and "drawPath(mark, color = accent)" in c and "val ink = if (checked) accent else tint.copy(alpha = 0.76f)" in c)
check("bookmark-toggle 三段关键帧位移", "(-liftPx) at liftAt" in c and "0f at squashAt" in c and "0f at ms" in c)
check("bookmark-toggle 落下压扁 1.15/0.8", "1.15f at squashAt" in c and "0.8f at squashAt" in c and "1f at ms" in c)
check("bookmark-toggle 关键帧按 1/3、2/3 分段", "(ms / 3f).toInt().coerceAtLeast(1)" in c and "(ms * 2f / 3f).toInt().coerceAtLeast(liftAt)" in c)
check("bookmark-toggle 以底边为支点且只在 graphicsLayer 读取", "transformOrigin = TransformOrigin(0.5f, 1f)" in c and "translationY = liftAnim.value" in c and "scaleX = scaleXAnim.value" in c and "scaleY = scaleYAnim.value" in c)
check("bookmark-toggle 点击触发弹跳且不拦原生", "taps += 1" in c and "onToggle()" in c and "toggleable(" in c and "value = checked" in c)
check("bookmark-toggle 动效关闭不弹起", "if (!motionEnabled) return@LaunchedEffect" in c)
check("bookmark-toggle 焦点环 2dp 与合并语义", "Modifier.border(2.dp, accent, shape)" in c and "semantics(mergeDescendants = true)" in c and 'stateDescription = if (checked) "已收藏" else "未收藏"' in c)
check("bookmark-toggle 文案 10sp 与激活容器", 'fontSize = 10.sp' in c and "accent.copy(alpha = 0.11f)" in c and "horizontal = 4.dp, vertical = 7.dp" in c)

check("新组件无 TODO/any/console/旧动画库", all(t not in c for t in ("TODO", " as any", ": any", "console.log", "GSAP", "android.graphics.Canvas")))
check("新组件无 width/height 动画", "animateDpAsState" not in c and "animateContentSize" not in c)
check("新组件花括号/圆括号配平", c.count("{") == c.count("}") and c.count("(") == c.count(")"), f"{{={c.count('{')}/{c.count('}')} (={c.count('(')}/{c.count(')')}")

# ---- ReaderHubScreen 接入 view-flip ----
check("阅读中心引入 QfViewFlipButton", "import com.toolbox.allinone.feel.QfViewFlipButton" in hub)
check("阅读中心书架视图切换接入翻面键", all(k in hub for k in (
    "QfViewFlipButton(",
    "gridMode = gridMode,",
    "onToggle = { gridMode = !gridMode },",
    "radius = 8.dp,",
    "durationMs = 320,",
)))
check("阅读中心旧视图切换 IconButton 已替换", "contentDescription = if (gridMode) \"切换列表布局\" else \"切换网格布局\"" not in hub and "Icons.Default.ViewList else Icons.Default.GridView" not in hub)
check("阅读中心保留 gridMode 持久化与列表分块", all(k in hub for k in (
    'var gridMode by rememberSaveable { mutableStateOf(true) }',
    "filteredBooks.chunked(if (gridMode) 2 else 1)",
    "GridShelfBookCard(",
    "ShelfBookCard(",
    "animateItem(",
)))

# ---- ReaderScreen 接入 bookmark-toggle ----
check("阅读器引入 QfBookmarkToggleButton", "import com.toolbox.allinone.feel.QfBookmarkToggleButton" in screen)
check("阅读器书签动作接入收藏书签按钮", all(k in screen for k in (
    "QfBookmarkToggleButton(",
    "checked = currentBookmarked,",
    "onToggle = { saveScroll(scrollState.value) },",
    "modifier = Modifier.weight(1f),",
    'label = "书签",',
    "tint = fg,",
    "lift = 7.dp,",
    "durationMs = 320,",
)))
check("阅读器旧书签 ReaderChromeAction 已替换", "ReaderChromeAction(\n                                label = \"书签\"" not in screen and screen.count("ReaderChromeAction(") == 4)
check("阅读器仍保留其余三个底部动作", all(k in screen for k in ('label = "目录"', 'label = if (ttsSpeaking) "停止" else "朗读"', 'label = "排版"', "private fun ReaderChromeAction(")))
check("阅读器书签逻辑与书签面板契约未动", all(k in screen for k in (
    "fun saveScroll(pos: Int)",
    "container.readerPreferences.toggleBookmark(",
    "bookmarks = container.readerPreferences.bookmarks(uri.toString())",
    'ReaderNavChip("书签", bookmarks.size, tab == ReaderNavTab.BOOKMARKS)',
    "bookmarks = bookmarks,",
)))
check("阅读器未残留旧 BookmarkBorder 图标调用", "Icons.Default.BookmarkBorder" not in screen)
check("阅读中心/阅读器未改动既有导入与路由契约", "ReaderScreen(" in screen and "fun ReaderHubScreen(" in hub and "QfRoutes.READER_HUB" not in screen[:200])

ok = sum(1 for _, c_, _ in checks if c_)
for name, passed, detail in checks:
    print(("PASS" if passed else "FAIL"), name, (f" [{detail}]" if detail else ""))
print(f"\n{ok}/{len(checks)} passed")
raise SystemExit(0 if ok == len(checks) else 1)
