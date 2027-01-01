#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v72 静态回归：主界面视觉深化 + 底部导航菜单与全局下拉菜单统一增强。"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
HOME = APP / "ui/HomeScreen.kt"
NAV = APP / "ui/LiquidCapsuleNav.kt"
MENU = APP / "ui/theme/QfPopupMenu.kt"
PROTECTED = APP / "filetools/MtFileBrowserUi.kt"

checks: list[tuple[str, bool]] = []


def check(name: str, cond: bool) -> None:
    checks.append((name, bool(cond)))


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8")


home = read(HOME)
nav = read(NAV)
menu = read(MENU)

# ── 1. 主界面：Hero、今日状态、搜索空态与滚动进度 ─────────────────
check("首页列表挂载主题滚动进度线", ".qfScrollProgressLine(homeListState, height = 2.dp, description = \"首页滚动进度\")" in home)
check("Hero 右上加入主题光晕与细环", "heroContent.copy(alpha = 0.10f)" in home and "style = Stroke(width = 1.dp.toPx())" in home and "!glass && !ios" in home)
check("Hero 眉题前加入强调圆点", 'Box(Modifier.size(5.dp).clip(CircleShape).background(heroKickerColor))' in home)
check("Hero 统计数字使用等宽数字", 'fontFeatureSettings = "tnum"' in home)

daily_start = home.index("private fun HomeDailyPulse(")
daily_end = home.index("private fun DailyPulseDivider()", daily_start)
daily = home[daily_start:daily_end]
check("今日状态数值使用数字滚动", all(t in daily for t in (
    "rememberAnimatedNumberValue(steps",
    "rememberAnimatedNumberValue(waterCups",
    "rememberAnimatedNumberValue(readingMinutes",
    "compactStepText(animatedSteps.roundToInt())",
    'animatedMinutes.roundToInt().toString()',
)))
check("今日状态饮水格加入圆形进度环", all(t in daily for t in (
    "waterProgress",
    "Canvas(Modifier.matchParentSize())",
    "drawArc(",
    "sweepAngle = 360f * animatedProgress",
    "progress: Float? = null",
)))
check("今日状态分组头加入强调点与胶囊标记", 'Surface(shape = QfShape.capsule, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f))' in daily and '"本机记录"' in daily)

empty_start = home.index("没有找到匹配的功能")
empty_block = home[max(0, empty_start - 900):empty_start + 400]
check("搜索空态使用 QfExpressiveEmptyArt", "QfExpressiveEmptyArt(" in empty_block and "Icons.Default.SearchOff" in empty_block)
check("最近使用标题加入历史图标", "Icons.Default.History" in home and '"最近使用"' in home)

# ── 2. 主界面：分组头、快捷入口、工具卡 ─────────────────────────────
check("章节标题加入主题强调竖条（非 iOS/暖纸）", "visual.style != ThemeStyle.IOS && visual.style != ThemeStyle.VOYAGE" in home and ".width(3.dp)" in home and ".height(15.dp)" in home)
cat_start = home.index("private fun HomeToolCategoryHeader(")
cat_end = home.index("@Composable", cat_start)
cat = home[cat_start:cat_end]
check("工具分类头加入色点软底、计数胶囊与细分隔线", all(t in cat for t in (
    "val categoryTint = homeToolAccent(category)",
    "shape = QfShape.small",
    "shape = QfShape.capsule",
    '"$count 项"',
    "outlineVariant.copy(alpha = 0.30f)",
)))
# 保持旧审计的色标计数契约
check("保留 4 处 val accent = homeToolAccent 与 1 处 ToolAccentColor", home.count("val accent = homeToolAccent") == 4 and home.count("ToolAccentColor(") == 1)

quick_start = home.index("private fun QuickEntryCell(")
quick_end = home.index("@Composable", quick_start)
quick = home[quick_start:quick_end]
check("快捷入口图标块使用分类色渐变与主题描边", all(t in quick for t in (
    "val tileBrush = when",
    "Brush.verticalGradient(",
    "accent.copy(alpha = 0.23f)",
    ".clip(visual.controlShape)",
    ".background(tileBrush)",
    "Modifier.border(tileBorder, visual.controlShape)",
    "textAlign = TextAlign.Center",
)))

grid_start = home.index("private fun ToolGridCard(")
grid = home[grid_start:]
check("工具卡收藏星标带弹性弹跳与颜色过渡", all(t in grid for t in (
    "Animatable(1f)",
    "starPop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 560f))",
    "homeFavoriteTint",
    "scaleX = starPop.value",
    "scaleY = starPop.value",
    'Modifier.size(48.dp).qfClickable(onToggleFavorite)',
)))
check("工具卡图标块升级分类渐变底", "val iconBrush = Brush.verticalGradient(" in grid and "size(40.dp)" in grid and ".background(iconBrush)" in grid)
grid_surface = grid[grid.index("Surface("):grid.index("    }\n}\n", grid.index("Surface(")) + 8]
check("工具卡徽章改用主题胶囊形状", "shape = QfShape.capsule" in grid_surface and "RoundedCornerShape(6.dp)" not in grid_surface)

# ── 3. 底部导航菜单（液态胶囊） ─────────────────────────────────────
check("底部菜单点按整格弹性压缩", all(t in nav for t in (
    "collectIsPressedAsState()",
    "capsuleNavPressScale",
    "QfSpringToken.PressDown else QfSpringToken.PressRelease",
    "0.93f",
)))
check("底部菜单选中图标轻抬（Google/iOS 除外）", "capsuleNavIconLift" in nav and "selected && !isGoogle && !isIos" in nav and "translationY = -1.5f * this.density * iconLift" in nav)
check("底部菜单图标与标签改走颜色过渡", "capsuleNavTint" in nav and "capsuleNavLabelColor" in nav and "animateColorAsState(" in nav)
check("保留导航原有动效与无障碍契约", all(t in nav for t in (
    "capsuleNavIconScale",
    "1.10f",
    "capsuleNavLabelAlpha",
    "alpha = labelAlpha",
    "this.selected = selected",
)))

# ── 4. 全局下拉菜单容器与菜单行 ────────────────────────────────────
check("全局菜单容器按主题选择容器色并去掉紫色 tonal 叠加", "ThemeStyle.VOYAGE -> QfVoyagePalette.raised(LocalThemeDark.current)" in menu and "tonalElevation = 0.dp" in menu and "shadowElevation = 12.dp" in menu)
check("全局菜单保留形状/宽度/全宽契约", all(t in menu for t in (
    "QfPopupDefaults.dialogShape",
    "surfaceContainerHigh",
    "minWidth: Dp = 172.dp",
    "fillWidth: Boolean = false",
)))
item_start = menu.index("fun QfDropdownMenuItem(")
item = menu[item_start:]
check("菜单行实现 48dp 触控高度与主题小圆角", ".heightIn(min = 48.dp)" in item and ".clip(QfShape.small)" in item and 'PaddingValues(horizontal = 10.dp, vertical = 0.dp)' in item)
check("菜单行包含按压高亮、压缩与图标软底", all(t in item for t in (
    "collectIsPressedAsState()",
    "qfMenuHighlight",
    "qfMenuPressScale",
    "feel.pressScale(0.985f)",
    "qfMenuIconBackdrop",
    "size(32.dp)",
)))
check("菜单行禁用态与文字/图标颜色过渡完整", all(t in item for t in (
    "colors.onSurface.copy(alpha = 0.38f)",
    "colors.onSurfaceVariant.copy(alpha = 0.30f)",
    "LocalContentColor provides textColor",
    "LocalTextStyle provides MaterialTheme.typography.bodyMedium",
)))
check("菜单行保持 M3 DropdownMenuItem 常用参数兼容", all(t in item for t in (
    "text: @Composable () -> Unit",
    "leadingIcon: @Composable (() -> Unit)? = null",
    "trailingIcon: @Composable (() -> Unit)? = null",
    "enabled: Boolean = true",
    "onClick: () -> Unit",
)))

# ── 5. 菜单调用接入（受保护文件除外） ───────────────────────────────
raw_users: list[str] = []
missing_import: list[str] = []
for path in sorted(APP.rglob("*.kt")):
    if path == PROTECTED:
        continue
    src = read(path)
    if re.search(r"(?<![\w])DropdownMenuItem\(", src):
        raw_users.append(path.relative_to(APP).as_posix())
    if "QfDropdownMenuItem(" in src:
        pkg = re.search(r"^package\s+([\w.]+)", src, re.M)
        pkg = pkg.group(1) if pkg else ""
        if pkg != "com.toolbox.allinone.ui.theme" and "import com.toolbox.allinone.ui.theme.QfDropdownMenuItem" not in src:
            missing_import.append(path.relative_to(APP).as_posix())
check("除受保护的 MtFileBrowserUi 外无原生 DropdownMenuItem 调用", not raw_users)
check("所有 QfDropdownMenuItem 调用文件均已导入", not missing_import)
check("受保护文件保持未改（仍为原生调用）", read(PROTECTED).count("DropdownMenuItem(") >= 11 and read(PROTECTED).count("QfDropdownMenuItem(") == 0)
check("音乐菜单调用也接入统一菜单行", all("QfDropdownMenuItem(" in read(APP / f) for f in (
    "media/MusicDailyScreen.kt",
    "media/MusicDiscoverScreen.kt",
    "media/MusicLibraryScreen.kt",
    "media/MusicSearchScreen.kt",
    "media/MusicVoyageComponents.kt",
)))

passed = sum(1 for _, ok in checks if ok)
for i, (name, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {name}")
print(f"\n{passed}/{len(checks)} passed")
raise SystemExit(0 if passed == len(checks) else 1)
