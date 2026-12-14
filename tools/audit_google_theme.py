#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round265 Google Material 3 主题静态审计。"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"

FILES = {
    "theme": JAVA / "ui/theme/Theme.kt",
    "design": JAVA / "ui/theme/QfDesignSystem.kt",
    "buttons": JAVA / "ui/theme/QfButtons.kt",
    "motion": JAVA / "ui/theme/QfMotionLanguage.kt",
    "feature": JAVA / "ui/theme/FeatureUi.kt",
    "home": JAVA / "ui/HomeScreen.kt",
    "nav": JAVA / "ui/LiquidCapsuleNav.kt",
    "main": JAVA / "ui/MainScreen.kt",
    "settings": JAVA / "ui/screens/SettingsScreen.kt",
    "studio": JAVA / "ui/screens/ThemeStudioScreen.kt",
}

errors = []

def read(key):
    p = FILES[key]
    if not p.exists():
        errors.append(f"缺少文件：{p.relative_to(ROOT)}")
        return ""
    return p.read_text(encoding="utf-8")

def need(key, needle, label):
    text = read(key)
    if needle not in text:
        errors.append(f"{label}：未找到 {needle!r}（{FILES[key].relative_to(ROOT)}）")

# 1. 枚举与主题入口
theme = read("theme")
if "enum class ThemeStyle { NATIVE, GOOGLE, GLASS, IOS, VOYAGE }" not in theme:
    errors.append("ThemeStyle 未加入 GOOGLE")
need("theme", '"google" -> ThemeStyle.GOOGLE', "主题风格解析")
need("theme", "buildGoogleLightScheme()", "Google 浅色方案")
need("theme", "buildGoogleDarkScheme(amoled)", "Google 深色方案")
need("theme", "systemDynamicScheme ?: if (resolvedDark) buildGoogleDarkScheme(amoled) else buildGoogleLightScheme()", "Google 动态取色优先")

# 2. M3 基线色与动态色
for color in ["0xFF6750A4", "0xFFEADDFF", "0xFF21005D", "0xFF625B71", "0xFFE8DEF8", "0xFF7D5260", "0xFFFFD8E4", "0xFFFFFBFE", "0xFF1C1B1F", "0xFFF3EDF7", "0xFFECE6F0"]:
    if color not in theme:
        errors.append(f"Google 浅色基线缺少 {color}")
for color in ["0xFFD0BCFF", "0xFF381E72", "0xFF4F378B", "0xFFCCC2DC", "0xFF4A4458", "0xFFEFB8C8", "0xFF211F26", "0xFF2B2930", "0xFF49454F"]:
    if color not in theme:
        errors.append(f"Google 深色基线缺少 {color}")
if "dynamicLightColorScheme" not in theme or "dynamicDarkColorScheme" not in theme:
    errors.append("Google 动态取色未接入 dynamicLight/DarkColorScheme")

# 3. 形状阶 / 排版 / 背景
for needle, label in [
    ("ThemeStyle.GOOGLE -> QfShapeScale(", "Google 形状阶"),
    ("extraSmall = 4.dp, small = 8.dp, medium = 12.dp, large = 16.dp, extraLarge = 28.dp", "Google 4/8/12/16/28dp"),
    ("ThemeStyle.GOOGLE -> WallpaperBackdrop(", "Google 背景分支"),
]:
    need("theme", needle, label)
if "ThemeStyle.GOOGLE -> 0.sp" not in theme or "ThemeStyle.GOOGLE -> null" not in theme:
    errors.append("Google 排版未使用 Roboto 默认字距/字重")

# 4. 卡片材质与按钮形状
need("design", "ThemeStyle.GOOGLE -> 1f", "Google 卡片实色表面")
need("design", "ThemeStyle.GOOGLE -> 0.dp", "Google 卡片零阴影")
need("design", "ThemeStyle.GOOGLE -> 0f", "Google 卡片去品牌渐变")
need("design", '"google" -> QfStylePreview(', "Google 样式预览")
need("buttons", "ThemeStyle.GOOGLE -> QfShape.capsule", "Google 胶囊按钮")
need("buttons", "ThemeStyle.GOOGLE -> QfShape.small", "Google 小圆角文字按钮")

# 5. 页面接入
for key, needle, label in [
    ("home", "val google = style == ThemeStyle.GOOGLE", "首页主题分支"),
    ("home", "google -> RoundedCornerShape(28.dp)", "首页 Hero 28dp"),
    ("home", "surfaceContainerHigh", "首页色调表面"),
    ("home", "primaryContainer", "首页 Hero 色调容器"),
    ("nav", "isGoogle", "导航栏主题分支"),
    ("nav", "secondaryContainer", "导航栏选中指示器"),
    ("main", "ThemeStyle.GOOGLE", "底部任务条主题分支"),
    ("settings", '"google"', "设置页 Google 入口"),
    ("settings", '"Google 风格"', "设置页 Google 文案"),
    ("settings", '"Google Material 3"', "主题预览 Google 标题"),
    ("studio", '"google"', "主题工作室 Google 入口"),
    ("studio", '"Google 风格"', "主题工作室 Google 文案"),
    ("motion", "ThemeStyle.GOOGLE -> NativeMotion", "Google 标准动效"),
    ("feature", "ThemeStyle.GOOGLE", "章节标题 Google 字重"),
]:
    need(key, needle, label)


def when_blocks(text, header):
    """Yield the body of each `header { ... }` block, skipping strings/comments."""
    pos = 0
    while True:
        start = text.find(header, pos)
        if start < 0:
            return
        brace = text.find("{", start + len(header) - 1)
        if brace < 0:
            return
        depth = 0
        i = brace
        while i < len(text):
            c = text[i]
            if c == '"':
                i += 1
                while i < len(text):
                    if text[i] == "\\":
                        i += 2
                        continue
                    if text[i] == '"':
                        break
                    i += 1
            elif c == "/" and i + 1 < len(text) and text[i + 1] == "/":
                while i < len(text) and text[i] != "\n":
                    i += 1
            elif c == "/" and i + 1 < len(text) and text[i + 1] == "*":
                i += 2
                while i + 1 < len(text) and not (text[i] == "*" and text[i + 1] == "/"):
                    i += 1
                i += 1
            elif c == "{":
                depth += 1
            elif c == "}":
                depth -= 1
                if depth == 0:
                    yield text[brace + 1:i]
                    break
            i += 1
        pos = start + len(header)


for key, header in [
    ("theme", "when (style) {"),
    ("buttons", "when (LocalThemeStyle.current) {"),
    ("design", "when (LocalThemeStyle.current) {"),
]:
    blocks = list(when_blocks(read(key), header))
    if not blocks:
        errors.append(f"{FILES[key].relative_to(ROOT)} 未找到 {header!r}")
    for index, block in enumerate(blocks, 1):
        if "ThemeStyle.GOOGLE" not in block and '"google"' not in block:
            errors.append(f"{FILES[key].relative_to(ROOT)} 第 {index} 个 {header} 缺少 GOOGLE 分支")

# 6. Compose Preview 入口
need("theme", "styleOverride: ThemeStyle? = null", "预览主题覆盖参数")
need("theme", "val style = styleOverride ?: when", "预览主题覆盖生效")
build_gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
if 'debugImplementation("androidx.compose.ui:ui-tooling")' not in build_gradle:
    errors.append("app/build.gradle.kts 缺少 debugImplementation ui-tooling")
preview_count = 0
for key in ("home", "settings", "studio"):
    text = read(key)
    if "@Preview(" not in text:
        errors.append(f"{FILES[key].relative_to(ROOT)} 缺少 @Preview 入口")
    preview_count += text.count("@Preview(")
if preview_count < 3:
    errors.append(f"@Preview 入口不足：{preview_count}")
for key in ("home", "settings", "studio"):
    if "styleOverride = ThemeStyle.GOOGLE" not in read(key):
        errors.append(f"{FILES[key].relative_to(ROOT)} 预览未固定 Google 主题")

# 6. 全量 ThemeStyle.GOOGLE 引用数量
count = sum(t.count("ThemeStyle.GOOGLE") for t in [read(k) for k in FILES])
if count < 25:
    errors.append(f"ThemeStyle.GOOGLE 分支过少：{count}，可能遗漏 exhaustive when")

# 7. 简单括号平衡（跳过字符串与注释）
def balance(text):
    pairs = {"(": ")", "[": "]", "{": "}"}
    stack = []
    i = 0
    n = len(text)
    while i < n:
        c = text[i]
        if c == '"':
            i += 1
            while i < n:
                if text[i] == "\\":
                    i += 2
                    continue
                if text[i] == '"':
                    break
                i += 1
        elif c == "/" and i + 1 < n and text[i + 1] == "/":
            while i < n and text[i] != "\n":
                i += 1
        elif c == "/" and i + 1 < n and text[i + 1] == "*":
            i += 2
            while i + 1 < n and not (text[i] == "*" and text[i + 1] == "/"):
                i += 1
            i += 1
        elif c in pairs:
            stack.append((c, i))
        elif c in pairs.values():
            if not stack or pairs[stack[-1][0]] != c:
                return f"括号不平衡：{c} @ {i}"
            stack.pop()
        i += 1
    if stack:
        return f"括号未闭合：{stack[-1][0]} @ {stack[-1][1]}"
    return ""

for key in FILES:
    problem = balance(read(key))
    if problem:
        errors.append(f"{FILES[key].relative_to(ROOT)} {problem}")

if errors:
    print("Google 主题静态审计：失败")
    for e in errors:
        print("  -", e)
    sys.exit(1)
print("Google 主题静态审计：通过")
print(f"  ThemeStyle.GOOGLE 引用：{count}；@Preview：{preview_count}")
print("  检查：枚举/动态色/基线色/形状阶/排版/卡片/按钮/首页/导航/设置/工作室/动效/预览入口/穷举 when/括号")
