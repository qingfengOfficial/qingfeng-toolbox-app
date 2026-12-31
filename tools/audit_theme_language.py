#!/usr/bin/env python3
"""Round263 主题语言静态审计。

不跑 Gradle，只检查“主题不只是换色”的关键代码路径是否仍然存在：
- 形状 scale 同时驱动 MaterialTheme.shapes 与 QfShape
- 五套主题（原生/Google/玻璃/iOS/暖纸）有不同圆角、卡片材质、字体排版
- 共享卡片 / 顶栏 / 章节标题 / 主题预览接入主题语言
- 改动文件括号平衡（忽略字符串与注释）
"""
from __future__ import annotations

import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/toolbox/allinone"
THEME = (SRC / "ui/theme/Theme.kt").read_text(encoding="utf-8")
DESIGN = (SRC / "ui/theme/QfDesignSystem.kt").read_text(encoding="utf-8")
FEATURE = (SRC / "ui/theme/FeatureUi.kt").read_text(encoding="utf-8")
SETTINGS = (SRC / "ui/screens/SettingsScreen.kt").read_text(encoding="utf-8")
STUDIO = (SRC / "ui/screens/ThemeStudioScreen.kt").read_text(encoding="utf-8")
IOS26 = (SRC / "ui/theme/QfIos26.kt").read_text(encoding="utf-8")


def require(name: str, condition: bool, detail: str = "") -> None:
    if not condition:
        raise AssertionError(f"{name} 失败" + (f"：{detail}" if detail else ""))


def check_tokens() -> None:
    require("QfShapeScale", "data class QfShapeScale" in DESIGN)
    require("LocalQfShapeScale", "val LocalQfShapeScale" in DESIGN)
    require("QfShape 使用 scale", "LocalQfShapeScale.current.large" in DESIGN)
    require("QfCardDefaults", "object QfCardDefaults" in DESIGN)
    for key in ("surfaceAlpha", "border", "shadow", "tintAlpha"):
        require(f"QfCardDefaults.{key}", f"val {key}" in DESIGN)


def check_theme_scale() -> None:
    for token in ('"rounded"', '"square"', "ThemeStyle.GOOGLE", "ThemeStyle.GLASS", "ThemeStyle.IOS", "ThemeStyle.VOYAGE", "ThemeStyle.NATIVE"):
        require(f"shapeScale 分支 {token}", token in THEME)
    require("popupCorner 复用 extraLarge", "val popupCorner = shapeScale.extraLarge" in THEME)
    require("LocalQfShapeScale 注入", "LocalQfShapeScale provides shapeScale" in THEME)
    require("排版字距", "headingTracking" in THEME)
    require("排版重量", "headingWeight" in THEME)


def check_components() -> None:
    require("QfSurface 形状", "shape = QfCardDefaults.shape" in DESIGN)
    # 按官方 mochi-compose 规范：正文卡片委托官方 MochiSurface 实色分组表面，不叠加装饰描边/阴影/装饰渐变，玻璃只留给浮层。
    require("QfSurface 委托官方 MochiSurface", "MochiSurface(" in DESIGN)
    require("QfSurface 实色表面", "color = MaterialTheme.colorScheme.surface" in DESIGN)
    require("QfSurface 无装饰边框/阴影/毛玻璃", "shadowElevation = QfCardDefaults" not in DESIGN and "border = QfCardDefaults" not in DESIGN and "QfHazeGlassSurface(" not in DESIGN)
    require("顶栏形状", "shape = QfCardDefaults.shape" in FEATURE)
    require("顶栏边框", "border = QfCardDefaults.border" in FEATURE)
    require("章节标题主题标记", "val marker = style == ThemeStyle.VOYAGE || style == ThemeStyle.IOS" in FEATURE)
    require("Google 章节标题字重", "style == ThemeStyle.GOOGLE" in FEATURE)
    require("FeatureHero 主题形状", "shape = QfShape.medium" in FEATURE)


def check_previews() -> None:
    require("预览 token", "data class QfStylePreview" in DESIGN and "fun qfStylePreview" in DESIGN)
    for label in ("全局毛玻璃 · ${glassScheme.label} · 28dp", "分组卡片 · 26dp 连续圆角", "米纸衬线 · 14dp 小圆角", "实色卡片 · 20dp 圆角", "色调表面 · 16dp 卡片"):
        require(f"预览标签 {label}", label in DESIGN)
    require("设置页预览接入", "qfStylePreview(style)" in SETTINGS)
    require("主题工作室预览接入", "qfStylePreview(id)" in STUDIO)
    require("iOS 背景分支", "val ios = LocalThemeStyle.current == ThemeStyle.IOS" in THEME)
    require("Google 背景分支", "val google = LocalThemeStyle.current == ThemeStyle.GOOGLE" in THEME)
    # R125：iOS 26.5 色板 / 中性玻璃色板 / G2 连续圆角 / 三档玻璃令牌必须存在并接入主题。
    for token in ("data class QfIosPalette", "fun qfIosColorScheme", "fun qfGlassColorScheme", "class QfContinuousShape", "object QfShapes26", "enum class QfGlassGrade", "fun qfGlassSpec"):
        require(f"QfIos26 {token}", token in IOS26)
    require("Theme 接 iOS 色板", "qfIosColorScheme(false, seed)" in THEME and "qfIosColorScheme(true, seed)" in THEME)
    require("Theme 接玻璃色板", "qfGlassColorScheme(seed, resolvedDark, amoled, glassScheme)" in THEME)
    require("玻璃背景去彩色光斑", "RadialGradient" not in THEME.split("fun LiquidGlassBackdrop(")[1].split("fun LiquidGlassSurface(")[0] if "fun LiquidGlassBackdrop(" in THEME else False)


def strip_comments_and_strings(src: str) -> str:
    out = []
    i = 0
    n = len(src)
    in_line = in_block = False
    quote = ""
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if in_line:
            if ch == "\n":
                in_line = False
                out.append("\n")
            i += 1
            continue
        if in_block:
            if ch == "*" and nxt == "/":
                in_block = False
                i += 2
            else:
                if ch == "\n":
                    out.append("\n")
                i += 1
            continue
        if quote:
            if ch == "\\" and i + 1 < n:
                i += 2
                continue
            if ch == quote:
                quote = ""
            i += 1
            continue
        if ch == "/" and nxt == "/":
            in_line = True
            i += 2
            continue
        if ch == "/" and nxt == "*":
            in_block = True
            i += 2
            continue
        if ch in ('"', "'"):
            quote = ch
            i += 1
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def check_balance(path: Path) -> None:
    text = strip_comments_and_strings(path.read_text(encoding="utf-8"))
    pairs = {"(": ")", "{": "}", "[": "]"}
    stack = []
    for ch in text:
        if ch in pairs:
            stack.append(ch)
        elif ch in pairs.values():
            require(f"{path.name} 括号平衡", bool(stack) and pairs[stack.pop()] == ch)
    require(f"{path.name} 括号闭合", not stack, f"剩余 {''.join(stack)}")


def main() -> int:
    try:
        check_tokens()
        check_theme_scale()
        check_components()
        check_previews()
        for name in ("Theme.kt", "QfIos26.kt", "QfMochiMotion.kt", "QfDesignSystem.kt", "LiquidGlassIntegration.kt", "QfHazeGlass.kt", "FeatureUi.kt", "SettingsScreen.kt", "ThemeStudioScreen.kt"):
            check_balance(next(SRC.rglob(name)))
    except AssertionError as error:
        print(f"未通过：{error}")
        return 1
    print("通过：主题形状、材质、排版、顶栏、章节标题与主题预览均已接入主题语言。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
