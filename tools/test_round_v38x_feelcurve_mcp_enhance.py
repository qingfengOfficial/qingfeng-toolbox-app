#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v38x 静态回归：接入 FeelCurve MCP 动效规格（不跑 Gradle/不编译）。

素材来源：FeelCurve MCP（https://feelcurve.com/mcp）默认预设
- like-burst：count=16 / radius=92px / bounce=1.35 / duration=640ms
- animated-number：duration=420ms / precision=0 / separators=true
- copy-confirmation：holdMs=1200ms / morphMs=280ms / iconSize=20px
"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

passed = 0


def check(name: str, cond: bool) -> None:
    global passed
    assert cond, name
    passed += 1
    print(f"PASS  {name}")


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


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
    return not stack and not in_str and not in_block_comment


# --- BurstStar：FeelCurve like-burst 默认预设 ---
burst = read("feel/BurstStar.kt")
check(
    "BurstStar 采用 like-burst 参数（16 粒子 / 640ms / 1.35 / 0.76 短轨迹）",
    all(t in burst for t in [
        "private const val LIKE_BURST_COUNT = 16",
        "private const val LIKE_BURST_DURATION_MS = 640",
        "private const val LIKE_BURST_BOUNCE = 1.35f",
        "private const val LIKE_BURST_SHORT_RATIO = 0.76f",
        "private const val LIKE_BURST_FADE_START = 0.68f",
        "private const val LIKE_BURST_LONG_RATIO = 1f",
    ]),
)
check(
    "BurstStar 图标缩放关键帧完整（1→0.82→1.35→0.96→1）",
    all(t in burst for t in [
        "lerpFloat(1f, 0.82f, p / 0.12f)",
        "lerpFloat(0.82f, LIKE_BURST_BOUNCE, (p - 0.12f) / 0.24f)",
        "lerpFloat(LIKE_BURST_BOUNCE, 0.96f, (p - 0.36f) / 0.34f)",
        "lerpFloat(0.96f, 1f, (p - 0.70f) / 0.30f)",
        "val scale = likeBurstScale(burst.value)",
    ]),
)
check(
    "BurstStar 粒子按 2πi/16−π/2 均布且长/短轨迹交错、最后 32% 淡出",
    "val angle = (2.0 * PI * i / LIKE_BURST_COUNT - PI / 2.0)" in burst
    and "val ratio = if (i % 2 == 0) LIKE_BURST_LONG_RATIO else LIKE_BURST_SHORT_RATIO" in burst
    and "if (progress <= LIKE_BURST_FADE_START) 1f" in burst
    and "((1f - progress) / (1f - LIKE_BURST_FADE_START)).coerceIn(0f, 1f)" in burst
    and "private fun likeBurstFade" in burst,
)
check(
    "BurstStar 仅收藏时播放、取消立即清理、初始无粒子、关闭动效跳过",
    "var burstTrigger by remember { mutableIntStateOf(0) }" in burst
    and "val willSelect = !selected" in burst
    and "if (willSelect) {" in burst
    and "burstTrigger += 1" in burst
    and "burstTrigger = 0" in burst
    and "if (burstTrigger == 0 || !feel.enabled) {\n            burst.snapTo(0f)\n            return@LaunchedEffect\n        }" in burst
    and "burst.animateTo(1f, tween(feel.ms(LIKE_BURST_DURATION_MS), easing = LinearEasing))" in burst
    and "burst.snapTo(0f)" in burst,
)
check(
    "BurstStar 外层命中区至少 44dp、星形图标视觉尺寸独立",
    "val touchSize = maxOf(boxSize, 44.dp)" in burst
    and "modifier = modifier.size(touchSize)" in burst
    and ".size(iconSize)" in burst
    and "val burstRadius = (boxSize * 0.95f).coerceIn(24.dp, 44.dp)" in burst,
)

# --- AnimatedNumber：FeelCurve animated-number 默认预设 ---
num = read("feel/AnimatedNumber.kt")
check(
    "AnimatedNumber 默认 420ms + cubic-bezier(0.2,0.8,0.2,1) + 0~2 位小数",
    "private const val ANIMATED_NUMBER_DURATION_MS = 420" in num
    and "private const val ANIMATED_NUMBER_MAX_PRECISION = 2" in num
    and "FeelSpec.pressEase" in num
    and "durationMs: Int = ANIMATED_NUMBER_DURATION_MS" in num
    and "precision: Int = 0" in num
    and "separators: Boolean = true" in num
    and "precision.coerceIn(0, ANIMATED_NUMBER_MAX_PRECISION)" in num,
)
check(
    "AnimatedNumber 支持中途改道、非有限值透传、动效关闭直落目标、末帧精确",
    "var displayed by remember { mutableFloatStateOf(target) }" in num
    and "if (!target.isFinite()) {" in num
    and "if (!displayed.isFinite()) displayed = 0f" in num
    and "if (!feel.enabled || displayed == target) {" in num
    and "val animation = Animatable(displayed)" in num
    and "displayed = target" in num
    and "adaptiveDuration" in num,
)
check(
    "AnimatedNumber 格式化千分位与 tabular-nums（tnum）",
    "NumberFormat.getNumberInstance(Locale.getDefault())" in num
    and "format.isGroupingUsed = separators" in num
    and "format.minimumFractionDigits = digits" in num
    and "format.maximumFractionDigits = digits" in num
    and 'style.copy(fontFeatureSettings = "tnum")' in num
    and "formatAnimatedNumber(displayed" not in num  # 组合内仅经 AnimatedNumberText 格式化
    and "formatAnimatedNumber(animated, precision = precision, separators = separators)" in num,
)
download = read("media/MusicDownloadScreen.kt")
check(
    "音乐下载汇总卡：进行中标题与三枚统计胶囊接入 AnimatedNumberText",
    "import com.toolbox.allinone.feel.AnimatedNumberText" in download
    and "正在下载 $activeCount 首" not in download
    and download.count("AnimatedNumberText(") >= 2
    and "AnimatedNumberText(\n                                value = activeCount.toFloat()," in download
    and "AnimatedNumberText(\n                value = count.toFloat()," in download,
)

# --- CopyConfirmButton：FeelCurve copy-confirmation 默认预设 ---
copy_btn = read("feel/CopyConfirmButton.kt")
check(
    "CopyConfirmButton 采用 holdMs=1200 / morphMs=280 / 图标 20dp / 间距 8dp",
    "holdMs: Int = 1200" in copy_btn
    and "if (feel.enabled) feel.ms(280) else 0" in copy_btn
    and "Modifier.size(20.dp)" in copy_btn
    and "Spacer(Modifier.width(8.dp))" in copy_btn
    and "Icons.Default.Check" in copy_btn
    and "Icons.Default.ContentCopy" in copy_btn,
)
check(
    "CopyConfirmButton 复制失败不伪装成功、连点重新计时、动效关闭跳过变形",
    "val success = runCatching { latestOnCopy() }.getOrDefault(false)" in copy_btn
    and "copied = success" in copy_btn
    and "copySequence += 1" in copy_btn
    and "LaunchedEffect(copySequence)" in copy_btn
    and "delay(holdMs.toLong().coerceAtLeast(1L))" in copy_btn
    and "copied = false" in copy_btn
    and "fadeIn(tween(morphMs))" in copy_btn
    and "scaleIn(initialScale = 0.86f, animationSpec = tween(morphMs))" in copy_btn
    and "heightIn(min = 44.dp)" in copy_btn
    and "QfCopyButtonStyle.Filled" in copy_btn
    and "QfCopyButtonStyle.Outlined" in copy_btn
    and "QfCopyButtonStyle.Text" in copy_btn,
)
cloud = read("filetools/cloudlan/CloudLanShareScreen.kt")
check(
    "云枢局域网分享页：复制网页地址/复制配对码接入 QfCopyConfirmButton 且用 runCatching 保护",
    "import com.toolbox.allinone.feel.QfCopyConfirmButton" in cloud
    and "import com.toolbox.allinone.feel.QfCopyButtonStyle" in cloud
    and cloud.count("QfCopyConfirmButton(") == 2
    and cloud.count("runCatching {\n                                        clipboard.setText(AnnotatedString(webUrl))") == 1
    and cloud.count("runCatching {\n                                clipboard.setText(AnnotatedString(pairing))") == 1
    and "Icons.Default.ContentCopy" not in cloud,
)

# --- 词法括号配平 ---
for rel in ["feel/BurstStar.kt", "feel/AnimatedNumber.kt", "feel/CopyConfirmButton.kt",
            "media/MusicDownloadScreen.kt", "filetools/cloudlan/CloudLanShareScreen.kt"]:
    check(f"{rel} 词法括号配平", balanced(read(rel)))

print(f"{passed}/{passed} Round v38x FeelCurve MCP enhancement assertions passed.")
