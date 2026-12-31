#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v38y 静态回归：液态玻璃消息按钮（参考设计落地 Compose，不跑 Gradle/不编译）。"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
BUTTON = APP / "ui/theme/QfLiquidGlassMessageButton.kt"
SETTINGS = APP / "ui/screens/SettingsScreen.kt"

passed = 0


def check(name: str, cond: bool) -> None:
    global passed
    assert cond, name
    passed += 1
    print(f"PASS  {name}")


def balanced(text: str) -> bool:
    stack = []
    pairs = {")": "(", "]": "[", "}": "{"}
    in_str = False
    in_char = False
    in_line_comment = False
    in_block_comment = False
    escaped = False
    i = 0
    while i < len(text):
        ch = text[i]
        nxt = text[i + 1] if i + 1 < len(text) else ""
        if in_line_comment:
            if ch == "\n":
                in_line_comment = False
        elif in_block_comment:
            if ch == "*" and nxt == "/":
                in_block_comment = False
                i += 1
        elif in_str:
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == '"':
                in_str = False
        elif in_char:
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == "'":
                in_char = False
        elif ch == "/" and nxt == "/":
            in_line_comment = True
            i += 1
        elif ch == "/" and nxt == "*":
            in_block_comment = True
            i += 1
        elif ch == '"':
            in_str = True
        elif ch == "'":
            in_char = True
        elif ch in "([{":
            stack.append(ch)
        elif ch in ")]}":
            if not stack or stack[-1] != pairs[ch]:
                return False
            stack.pop()
        i += 1
    return not stack and not in_str and not in_char and not in_block_comment


button = BUTTON.read_text(encoding="utf-8")
settings = SETTINGS.read_text(encoding="utf-8")

check("组件文件存在且包名正确", "package com.toolbox.allinone.ui.theme" in button)
check("导出 QfLiquidGlassMessageButton 且 props 齐全", all(t in button for t in [
    "fun QfLiquidGlassMessageButton(", "title: String", "subtitle: String", "onClick: () -> Unit",
    "enabled: Boolean = true", "blur: Dp = 33.dp", "tint: Float = 0.13f", "bounce: Float = 0.9f",
    "highlight: Boolean = true", "icon: (@Composable () -> Unit)? = null",
]))
check("组件与设置页花括号配平", balanced(button) and balanced(settings))
check("无占位符/any/日志/遗留 React 代码", all(t not in button for t in [
    "TODO", "其余代码", ": any", "console.log", "useMotionValue", "keyPressedState", "backdropFilter:",
]))

# 尺寸与单层胶囊
check("304x68 胶囊 + 最大宽度 + 34 圆角", all(t in button for t in [
    ".widthIn(max = 304.dp)", ".fillMaxWidth()", ".height(68.dp)", "RoundedCornerShape(34.dp)",
    ".padding(horizontal = 10.dp)", "Arrangement.spacedBy(12.dp)",
]))
check("唯一玻璃面层走 Haze 真实模糊 33dp", all(t in button for t in [
    "LocalQfHazeState.current", ".hazeEffect(", "HazeStyle(",
    "backgroundColor = Color.Transparent", "tints = emptyList()", "blurRadius = blur", "noiseFactor = 0.04f",
]))
check("单层玻璃无底托/第二层玻璃/不透明底", all(t not in button for t in [
    "BottomShelf", ".background(Color.White)", "background = Color.White",
]))
check("FeelCurve MCP 身份与 tint/bounce 参数范围", all(t in button for t in [
    "https://feelcurve.com/effects/liquid-glass-button", "tint.coerceIn(0.04f, 0.32f)",
    "bounce.coerceIn(0f, 1f)", "0.09/0.2", "0.13/0.6", "0.19/0.9",
]))
check("155deg 薄霜着色三档 alpha 由 tint 派生且保持官方比例", all(t in button for t in [
    "glassColor.copy(alpha = tintAlpha)", "glassColor.copy(alpha = tintAlpha * TINT_MID_RATIO)",
    "glassColor.copy(alpha = tintAlpha * TINT_END_RATIO)", "TINT_MID_RATIO = 0.059f / 0.13f",
    "TINT_END_RATIO = 0.098f / 0.13f",
]))
check("顶部光泽 0.75 与 180/112deg 扫光", all(t in button for t in [
    "0.30f * 0.75f", "0.06f * 0.75f", "0.14f * 0.75f", "size.height * 0.62f",
]))
check("1px 高光边与上下内高光/内柔光/外投影", all(t in button for t in [
    "glassColor.copy(alpha = 0.38f)", "glassColor.copy(alpha = 0.78f)", "glassColor.copy(alpha = 0.16f)",
    "glassColor.copy(alpha = 0.06f)", "Color(0xFF030712).copy(alpha = 0.45f)", "elevation = if (motionEnabled) 12.dp else 4.dp",
]))
check("深色半透明衬底兜底可读性", "Color(0xFF030712).copy(alpha = scrimAlpha)" in button and "0.50f" in button)

# 按压 / 悬停 / 指针高光
check("按压只改 transform 且 origin 50% 70%", all(t in button for t in [
    "TransformOrigin(0.5f, 0.7f)", "1f + 0.05f * p", "1f - 0.14f * p", "translationY = -liftPx * h",
    "LaunchedEffect(pressed, motionEnabled, bounceValue)", "press.animateTo(1f, pressSpring)",
    "press.animateTo(0f, releaseSpring)", "remember(bounceValue) { liquidGlassReleaseSpring(bounceValue) }",
]))
check("按下/松手弹簧按 Motion 质量 0.7 与 FeelCurve bounce 映射等价换算", all(t in button for t in [
    "dampingRatio = 34f / (2f * sqrt(640f * 0.7f))", "stiffness = 640f / 0.7f",
    "private fun liquidGlassReleaseSpring(bounce: Float): SpringSpec<Float>",
    "val damping = 36f - 22f * bounce.coerceIn(0f, 1f)", "val mass = 0.7f", "val stiffness = 460f",
    "dampingRatio = damping / (2f * sqrt(stiffness * mass))", "stiffness = stiffness / mass",
    "visibilityThreshold = 0.001f", "bounce 0.9 → 16.2", "bounce 0.6 → 22.8", "36 - 22 * bounce",
]))
check("悬停上浮 2dp / 1.02 缩放 / 箭头 2dp 与 0.78→1", all(t in button for t in [
    "2.dp.toPx()", "val arrowShiftPx = liftPx", "1f + 0.02f * h",
    "translationX = arrowShiftPx * h", "alpha = 0.78f + 0.22f * h", "tween(durationMillis = 180",
]))
check("指针高光 170dp/62%/.6/.85/screen 且静止为 0", all(t in button for t in [
    "170.dp.toPx() / 0.62f", "glassColor.copy(alpha = 0.6f)", "0.85f else 0f",
    "BlendMode.Screen", "highlightAlpha.value", "PointerEventType.Enter", "PointerEventType.Move",
    "PointerEventType.Press", "PointerEventType.Exit", "PointerEventType.Release",
]))
check("键盘空格/Enter 走预览监听且不拦截原生 click", all(t in button for t in [
    "event.key == Key.Spacebar || event.key == Key.Enter", "KeyEventType.KeyDown -> keyPressed = true",
    "KeyEventType.KeyUp -> keyPressed = false", ".onPreviewKeyEvent {", "onClick = onClick", "false\n            }\n            .semantics",
]))
check("失焦/移出/取消归零并复用同一交互状态", all(t in button for t in [
    "if (!it.isFocused) keyPressed = false", "pointerInside = false", "hoverable(hoverSource",
    "collectIsPressedAsState()", "collectIsHoveredAsState()", "enabled = enabled", "role = Role.Button",
]))
check("键盘按下高光收到中心", "if (keyPressed) 0.5f else highlightX" in button and "if (keyPressed) 0.5f else highlightY" in button)
check("reduced-motion 关闭形变/上浮/高光但保留点击与焦点环", all(t in button for t in [
    "val motionEnabled = LocalMotionEnabled.current", "if (!highlight || !motionEnabled || !enabled) return@pointerInput",
    "if (!motionEnabled) {", "press.snapTo(0f)", "if (focused) {", "Modifier.border(2.dp, glassColor.copy(alpha = 0.92f), shape)",
]))

# 内容行
check("左侧 44dp 圆盘 + 22dp 气泡 + 三枚深色圆点", all(t in button for t in [
    ".size(44.dp)", "RoundedCornerShape(22.dp)", "glassColor.copy(alpha = 0.32f)", "glassColor.copy(alpha = 0.10f)",
    "glassColor.copy(alpha = 0.34f)", "glassColor.copy(alpha = 0.62f)", "Modifier.size(22.dp)",
    "listOf(0.30f, 0.50f, 0.70f)", "Color(0xFF0B1220).copy(alpha = 0.55f)",
]))
check("双行文字规格与省略/文字阴影", all(t in button for t in [
    "fontSize = 15.sp", "fontWeight = FontWeight.SemiBold", "lineHeight = 17.4.sp", "letterSpacing = (-0.15).sp",
    "fontSize = 11.sp", "fontWeight = FontWeight.Medium", "Color.White.copy(alpha = 0.8f)",
    "alpha = 0.32f", "alpha = 0.26f", "maxLines = 1", "overflow = TextOverflow.Ellipsis",
]))
check("末尾 28dp 圆盘 + 12dp 细线箭头", all(t in button for t in [
    ".size(28.dp)", "glassColor.copy(alpha = 0.14f)", "glassColor.copy(alpha = 0.12f)", "glassColor.copy(alpha = 0.4f)",
    "Modifier.size(12.dp)", "1.8.dp.toPx()", "color.copy(alpha = 0.95f)", "StrokeCap.Round", "StrokeJoin.Round",
]))
check("零未读点/绿徽标/额外装饰", all(t not in button for t in ["Badge", "0xFF00", "未读", "Green"]))

# 设置页作者区入口
check("设置页作者区接入液态玻璃反馈按钮", all(t in settings for t in [
    "import com.toolbox.allinone.ui.theme.QfLiquidGlassMessageButton",
    "QfLiquidGlassMessageButton(",
    "title = \"反馈与建议\"",
    "subtitle = \"去 GitHub Issues 反馈问题\"",
    "onClick = { openProjectIssues(context) }",
    "Modifier.align(Alignment.CenterHorizontally)",
]))
check("GitHub Issues 打开函数带 runCatching 兜底", all(t in settings for t in [
    "private const val PROJECT_ISSUES_URL = \"https://github.com/qingfengOfficial/qingfeng-toolbox-app/issues\"",
    "private fun openProjectIssues(context: Context)",
    "runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }",
]))
check("保留原有作者主页/GitHub 主页/项目入口契约", all(t in settings for t in [
    "作者主页", "GitHub 主页",
    "PROJECT_GITHUB_URL = \"https://github.com/qingfengOfficial/qingfeng-toolbox-app\"",
    "openProjectPage(context)", "onClick = { openAuthorPage(context) }", "onClick = { openGitHub(context) }",
]))

print(f"\n{passed}/{passed} passed")
