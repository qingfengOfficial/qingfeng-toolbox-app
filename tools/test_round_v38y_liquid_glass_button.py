#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v38y/v39 静态回归：液态玻璃消息按钮（按 FeelCurve 官方演示源代码对齐，不跑 Gradle/不编译）。"""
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
    "enabled: Boolean = true", "blur: Dp = 10.dp", "tint: Float = 0.13f", "bounce: Float = 0.6f",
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
check("唯一玻璃面层走 Haze 真实模糊（官方默认 10dp）", all(t in button for t in [
    "LocalQfHazeState.current", ".hazeEffect(", "HazeStyle(",
    "backgroundColor = Color.Transparent", "tints = emptyList()", "blurRadius = blur", "noiseFactor = 0.04f",
]))
check("单层玻璃无底托/第二层玻璃/不透明底", all(t not in button for t in [
    "BottomShelf", ".background(Color.White)", "background = Color.White",
]))
check("FeelCurve MCP 身份与 tint/bounce 参数范围 + 官方默认", all(t in button for t in [
    "https://feelcurve.com/effects/liquid-glass-button", "tint.coerceIn(0.04f, 0.32f)",
    "bounce.coerceIn(0f, 1f)", "0.09/0.2", "0.13/0.6", "0.19/0.9",
    "默认 blur 10dp / tint 0.13 / bounce 0.6", "blur = 33.dp, bounce = 0.9f",
]))
check("155deg 薄霜着色三档 alpha 由 tint 派生且保持官方比例", all(t in button for t in [
    "glassColor.copy(alpha = tintAlpha)", "glassColor.copy(alpha = tintAlpha * TINT_MID_RATIO)",
    "glassColor.copy(alpha = tintAlpha * TINT_END_RATIO)", "TINT_MID_RATIO = 0.059f / 0.13f",
    "TINT_END_RATIO = 0.098f / 0.13f",
]))
check("顶部光泽 0.75 与 180/112deg 扫光", all(t in button for t in [
    "0.30f * 0.75f", "0.06f * 0.75f", "0.14f * 0.75f", "size.height * 0.62f",
]))
check("1px 高光边与上下内高光/内柔光 + 官方双层外投影", all(t in button for t in [
    "glassColor.copy(alpha = 0.38f)", "glassColor.copy(alpha = 0.78f)", "glassColor.copy(alpha = 0.16f)",
    "glassColor.copy(alpha = 0.06f)", "Color(0xFF030712).copy(alpha = 0.45f)",
    "elevation = if (motionEnabled) 14.dp else 4.dp", "Color(0xFF030712).copy(alpha = 0.2f)",
    "elevation = if (motionEnabled) 3.dp else 1.dp",
]))
check("官方深色半透明衬底 22%→34% 渐变兜底可读性", all(t in button for t in [
    "Color(0xFF0C1226).copy(alpha = scrimStart)", "Color(0xFF0C1226).copy(alpha = scrimEnd)",
    "scrimStart = if (dark) 0.22f else 0.48f", "scrimEnd = if (dark) 0.34f else 0.58f",
]))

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
check("悬停上浮 2dp / 1.02 缩放 / 箭头 2dp 与 0.78→1 + 官方 hover 弹簧 300/26/mass 0.7", all(t in button for t in [
    "2.dp.toPx()", "val arrowShiftPx = liftPx", "1f + 0.02f * h",
    "translationX = arrowShiftPx * h", "alpha = 0.78f + 0.22f * h",
    "val hover = remember { Animatable(0f) }", "hover.animateTo(if (hovered) 1f else 0f, hoverSpring)",
    "private val hoverSpring = spring<Float>(", "dampingRatio = 26f / (2f * sqrt(300f * 0.7f))",
    "stiffness = 300f / 0.7f", "visibilityThreshold = 0.001f", "stiffness 300 / damping 26 / mass 0.7",
]) and "tween(" not in button)
check("指针高光/边缘受光/暗色对照区按官方参数且随 hover/press 渐显", all(t in button for t in [
    "170.dp.toPx() / 0.62f", "glassColor.copy(alpha = 0.6f)", "BlendMode.Screen",
    "120.dp.toPx() / 0.68f", "glassColor.copy(alpha = 0.92f)",
    "150.dp.toPx() / 0.72f", "Color(0xFF080E20).copy(alpha = 0.42f)", "BlendMode.Multiply",
    "maxOf(hover.value, press.value).coerceIn(0f, 1f)", "sheen * 0.85f else 0f",
    "PointerEventType.Enter", "PointerEventType.Move", "PointerEventType.Press",
]))
check("高光只讲 --mx/--my 状态驱动，不保留旧 pointerInside / highlightAlpha", all(t not in button for t in [
    "highlightAlpha", "pointerInside", "PointerEventType.Exit", "PointerEventType.Release",
]))
check("键盘空格/Enter 走预览监听且不拦截原生 click", all(t in button for t in [
    "event.key == Key.Spacebar || event.key == Key.Enter", "KeyEventType.KeyDown -> keyPressed = true",
    "KeyEventType.KeyUp -> keyPressed = false", ".onPreviewKeyEvent {", "onClick = onClick", "false\n            }\n            .semantics",
]))
check("失焦清按键、移出悬停归零、复用同一交互状态", all(t in button for t in [
    "if (!it.isFocused) keyPressed = false", "hoverable(hoverSource",
    "collectIsPressedAsState()", "collectIsHoveredAsState()", "enabled = enabled", "role = Role.Button",
    "LaunchedEffect(hovered, motionEnabled, enabled)", "hover.animateTo(if (hovered) 1f else 0f, hoverSpring)",
]))
check("键盘按下高光收到中心", "if (keyPressed) 0.5f else highlightX" in button and "if (keyPressed) 0.5f else highlightY" in button)
check("reduced-motion 关闭形变/上浮/高光但保留点击与焦点环", all(t in button for t in [
    "val motionEnabled = LocalMotionEnabled.current", "if (!highlight || !motionEnabled || !enabled) return@pointerInput",
    "if (!motionEnabled) {", "press.snapTo(0f)", "hover.snapTo(0f)", "if (focused) {",
    "Modifier.border(2.dp, glassColor.copy(alpha = 0.92f), shape)",
    "if (motionEnabled && enabled && highlight) sheen * 0.85f else 0f",
]))

# 内容行
check("左侧 44dp 圆盘 + 官方 MessageGlyph 气泡/三枚深色圆点细节", all(t in button for t in [
    ".size(44.dp)", "RoundedCornerShape(22.dp)", "glassColor.copy(alpha = 0.32f)", "glassColor.copy(alpha = 0.10f)",
    "glassColor.copy(alpha = 0.34f)", "glassColor.copy(alpha = 0.62f)", "glassColor.copy(alpha = 0.12f)",
    "Brush.linearGradient(", "start = Offset(sizePx * 0.34f, 0f)", "end = Offset(sizePx * 0.66f, sizePx)",
    "Color(0xFF040814).copy(alpha = 0.25f)", ".size(22.dp)", "graphicsLayer { alpha = 0.94f }",
    "color.copy(alpha = 0.96f)", "20.5f * unit, 12.9f * unit", "CornerRadius(2.85f * unit, 2.85f * unit)",
    "listOf(8.3f, 12f, 15.7f)", "Color(0xFF18203A).copy(alpha = 0.42f)", "1.15f * unit", "11.2f * unit",
]))
check("双行文字规格与省略/文字阴影（副标题 1.3 行高/0.005em 字距）", all(t in button for t in [
    "fontSize = 15.sp", "fontWeight = FontWeight.SemiBold", "lineHeight = 17.4.sp", "letterSpacing = (-0.15).sp",
    "fontSize = 11.sp", "fontWeight = FontWeight.Medium", "Color.White.copy(alpha = 0.8f)",
    "lineHeight = 14.3.sp", "letterSpacing = 0.055.sp", "Arrangement.spacedBy(1.dp)",
    "alpha = 0.32f", "alpha = 0.26f", "maxLines = 1", "overflow = TextOverflow.Ellipsis",
]))
check("末尾 28dp 圆盘 + 官方 16→12 折线箭头", all(t in button for t in [
    ".size(28.dp)", "glassColor.copy(alpha = 0.14f)", "glassColor.copy(alpha = 0.12f)", "glassColor.copy(alpha = 0.4f)",
    ".size(12.dp)", "val scale = size.width / 16f",
    "moveTo(6f * scale, 3.5f * scale)", "lineTo(10.5f * scale, 8f * scale)", "lineTo(6f * scale, 12.5f * scale)",
    "width = 1.8f * scale", "color.copy(alpha = 0.95f)", "StrokeCap.Round", "StrokeJoin.Round",
]))
check("零未读点/绿徽标/额外装饰", all(t not in button for t in ["Badge", "0xFF00", "未读", "Green"]))

# 设置页作者区入口（v68：浅色卡片上的深灰玻璃胶囊过于突兀，关于页改用与同页按钮一致的 FilledTonalButton）
check("设置页作者区接入与主题统一的反馈按钮（不再使用深灰液态玻璃）", all(t in settings for t in [
    "import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton",
    "onClick = { openProjectIssues(context) }",
    'Text(\n                            "反馈与建议"',
    "shape = QfButtonDefaults.shape,",
]) and "QfLiquidGlassMessageButton" not in settings and "filledTonalButtonColors" not in settings)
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
