#!/usr/bin/env python3
"""v59 静态验收：全面排查并修复功能主题串味（配色角色 / 形状 / 字阶 / Mochi / 独立路由 / 卡片）。

不编译；只做源码级验收。
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


def check(name: str, cond: bool) -> None:
    checks.append((name, bool(cond)))


# ── 全局字阶与字体偏好透传 ──
theme = read("ui/theme/Theme.kt")
check("全局字阶抽取为 qfThemeTypography 供功能主题复用",
      "fun qfThemeTypography(style: ThemeStyle, fontFamilyChoice: String = \"default\"): Typography" in theme)
check("ToolboxTheme 提供字体偏好并复用字阶函数",
      "val LocalThemeFontFamilyChoice = staticCompositionLocalOf { \"default\" }" in theme
      and "LocalThemeFontFamilyChoice provides fontFamilyChoice" in theme
      and "val appTypography = remember(style, fontFamilyChoice) { qfThemeTypography(style, fontFamilyChoice) }" in theme)
check("全局原生/Google 配色错误色与 surfaceTint 完整",
      "error = Color(0xFFBA1A1A)" in theme and "error = Color(0xFFFFB4AB)" in theme
      and "surfaceTint = Color(0xFF6750A4)" in theme and "surfaceTint = Color(0xFFD0BCFF)" in theme)

# ── 功能主题完整作用域：形状/字阶/Qf 风格/Mochi ──
glass = read("media/MusicGlass.kt")
for token in ("qfShapesForStyle(style, scale)", "qfThemeTypography(style, fontChoice)",
              "LocalThemeStyle provides style", "LocalQfShapeScale provides scale",
              "LocalQfPopupCorner provides scale.extraLarge", "LocalQfIosPalette provides qfIosPalette(dark, seed)",
              "MochiMaterialTheme(useMochiControls = true) { content() }"):
    check(f"MusicThemeScope 覆盖 {token.split('(')[0]}", token in glass)
check("音乐模块不再直接 MaterialTheme 包音乐配色",
      not any("MaterialTheme(colorScheme = musicColorScheme" in p.read_text() for p in (APP / "media").glob("Music*.kt")))
check("音乐独立路由全部升级为 MusicRouteTheme",
      read("ui/MainScreen.kt").count("MusicRouteTheme {") >= 15
      and "MaterialTheme(colorScheme = musicColorScheme(" not in read("ui/MainScreen.kt"))
check("MusicRouteTheme 带音乐环境背景", "MusicAmbientBackdrop(accent = accent) { content() }" in glass)
check("音乐搜索/我的页不再盖住音乐环境背景",
      "background(Color.Transparent)" in read("media/MusicSearchScreen.kt")
      and "containerColor = Color.Transparent" in read("media/MusicProfileScreen.kt"))

video_theme = read("media/VideoTheme.kt")
for token in ("qfShapesForStyle(style, scale)", "qfThemeTypography(style, fontChoice)",
              "LocalThemeStyle provides style", "LocalQfShapeScale provides scale",
              "LocalQfPopupCorner provides 24.dp", "MochiMaterialTheme(useMochiControls = true) { content() }"):
    check(f"VideoThemeScope 覆盖 {token.split('(')[0]}", token in video_theme)
check("视频中心所有主题包裹改走 VideoThemeScope",
      "MaterialTheme(colorScheme = videoColorScheme(" not in read("media/VideoCenterScreen.kt")
      and read("media/VideoCenterScreen.kt").count("VideoThemeScope(cinemaDark) {") >= 15)
check("短剧整页进入 VideoThemeScope（不再只有弹窗包主题）",
      "VideoThemeScope {\n        VideoShortDramaScreenContent(" in read("media/VideoShortDramaScreen.kt"))

cinema_theme = read("media/onlinecinema/CinemaTheme.kt")
for token in ("qfShapesForStyle(style, scale)", "qfThemeTypography(style, fontChoice)",
              "LocalThemeStyle provides style", "LocalQfShapeScale provides scale",
              "LocalQfPopupCorner provides 24.dp", "MochiMaterialTheme(useMochiControls = true) { content() }"):
    check(f"CinemaThemeScope 覆盖 {token.split('(')[0]}", token in cinema_theme)
check("影厅页与播放器均进入 CinemaThemeScope",
      "CinemaThemeScope(LocalThemeDark.current) {" in read("media/onlinecinema/OnlineCinemaScreen.kt")
      and "CinemaThemeScope(dark = true) {" in read("media/onlinecinema/OnlineCinemaPlayerScreen.kt")
      and "private fun OnlineCinemaPlayerScreenContent(" in read("media/onlinecinema/OnlineCinemaPlayerScreen.kt"))

hub = read("reader/ReaderHubScreen.kt")
for token in ("qfShapesForStyle(style, scale)", "qfThemeTypography(style, fontChoice)",
              "LocalThemeStyle provides style", "LocalQfShapeScale provides scale",
              "LocalQfPopupCorner provides 24.dp", "MochiMaterialTheme(useMochiControls = true) { content() }"):
    check(f"ReaderHubTheme 覆盖 {token.split('(')[0]}", token in hub)
check("阅读空间与换源更新页均进入 ReaderHubTheme",
      "ReaderHubTheme {" in hub and "MaterialTheme(colorScheme = readerColorScheme(" not in hub
      and "ReaderHubTheme {" in read("reader/ReaderSourceCenterScreen.kt"))
palette = read("reader/ReaderPalette.kt")
for token in ("qfShapesForStyle(style, scale)", "qfThemeTypography(style, fontChoice)",
              "LocalThemeStyle provides style", "LocalQfShapeScale provides scale",
              "LocalQfPopupCorner provides 24.dp", "MochiMaterialTheme(useMochiControls = true) { content() }"):
    check(f"ReaderThemeScope 覆盖 {token.split('(')[0]}", token in palette)
for role in ("surfaceContainerLowest", "surfaceContainerHigh", "surfaceContainerHighest", "surfaceBright", "surfaceDim", "scrim", "errorContainer"):
    check(f"ReaderThemeScope 补齐 {role}", role in palette)

# ── 配色角色完整性（防止 M3 紫色基线泄漏）──
import re
REQUIRED = [
    "primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "inversePrimary",
    "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
    "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
    "background", "onBackground", "surface", "onSurface", "surfaceVariant", "onSurfaceVariant",
    "surfaceTint", "surfaceBright", "surfaceDim", "surfaceContainerLowest", "surfaceContainerLow",
    "surfaceContainer", "surfaceContainerHigh", "surfaceContainerHighest",
    "inverseSurface", "inverseOnSurface", "outline", "outlineVariant",
    "error", "onError", "errorContainer", "onErrorContainer", "scrim",
]
missing = []
for path in APP.rglob("*.kt"):
    text = path.read_text(encoding="utf-8")
    for m in re.finditer(r'(?:androidx\.compose\.material3\.)?(dark|light)ColorScheme\(', text):
        i = m.end() - 1
        depth = 0
        j = i
        while j < len(text):
            if text[j] == '(':
                depth += 1
            elif text[j] == ')':
                depth -= 1
                if depth == 0:
                    break
            j += 1
        block = text[i:j + 1]
        for role in REQUIRED:
            if not re.search(rf"\b{role}\s*=", block):
                missing.append(f"{path.relative_to(APP)}:{text.count(chr(10), 0, m.start()) + 1}:{role}")
check("全部自定义 ColorScheme 角色完整（0 缺口）", not missing)

# ── 全局原生卡片圆角收敛 ──
design = read("ui/theme/QfDesignSystem.kt")
check("新增 QfTintedSurface 语义底色卡片并走 QfCardDefaults.shape",
      "fun QfTintedSurface(" in design and "shape = QfCardDefaults.shape" in design)
check("网络诊断/日志/罗盘默认卡片迁到 QfSurface/QfTintedSurface",
      "QfSurface(modifier = modifier)" in read("ui/screens/NetworkDiagnosticsScreen.kt")
      and "QfSurface(Modifier.fillMaxWidth().padding(vertical = 4.dp))" in read("ui/screens/LogConsoleScreen.kt")
      and "QfTintedSurface(" in read("ui/screens/CompassScreen.kt"))
check("罗盘屏幕层不再残留原始 Card 调用",
      not re.search(r'(?<![A-Za-z0-9_.])Card\(', read("ui/screens/CompassScreen.kt")))
check("文件预览错误卡/视频工具摘要卡/天气默认卡片走 QfTintedSurface",
      "QfTintedSurface(" in read("filetools/FilePreviewScreen.kt")
      and "QfTintedSurface(" in read("media/videotools/VideoToolkitScreen.kt")
      and "QfTintedSurface(" in read("ui/screens/WeatherScreen.kt"))

# ── 版本约束 ──
gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
check("versionName 2.6 / versionCode 26 未变",
      'versionName = "2.6"' in gradle and "versionCode = 26" in gradle)

passed = sum(1 for _, ok in checks if ok)
for i, (name, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {name}")
if missing:
    print("missing roles:", missing[:10])
print(f"\n{passed}/{len(checks)} passed")
raise SystemExit(0 if passed == len(checks) else 1)
