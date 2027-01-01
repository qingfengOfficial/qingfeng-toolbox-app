#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v68 静态回归：关于页「软件更新 / 反馈与建议」去掉突兀特效，统一为页面按钮风格。"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
SETTINGS = APP / "ui/screens/SettingsScreen.kt"
MOVING = APP / "feel/FeelCurveActionButtons.kt"
GLASS = APP / "ui/theme/QfLiquidGlassMessageButton.kt"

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


settings = SETTINGS.read_text(encoding="utf-8")
moving = MOVING.read_text(encoding="utf-8")
glass = GLASS.read_text(encoding="utf-8")

about_start = settings.index('SettingsSection("关于清风工具箱"')
about_end = settings.index("if (showSoftwareUpdate)", about_start)
about = settings[about_start:about_end]

check("关于页源码括号配平", balanced(settings) and balanced(moving) and balanced(glass))
check("关于页不再使用流光按钮/深灰液态玻璃按钮", all(
    token not in settings for token in (
        "QfMovingBorderButton", "QfLiquidGlassMessageButton",
    )
))
check("组件本身仍保留在库中（仅解除关于页接入）", all(
    token in moving for token in ("fun QfMovingBorderButton(", "Brush.sweepGradient(beamColors, center = center)")
) and "fun QfLiquidGlassMessageButton(" in glass)
check("设置页显式引入 QfFilledTonalButton 别名", "import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton" in settings)

# 两个高优先级入口统一为轻着色胶囊：primary 12% 底 + primary 文字，无阴影无渐变
check("软件更新改为 FilledTonalButton（主题默认色胶囊）", all(
    token in about for token in (
        "onClick = { showSoftwareUpdate = true }",
        "modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.shape)",
        "shape = QfButtonDefaults.shape,",
        "contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)",
        "elevation = null",
        "Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(17.dp))",
    )
))
check("反馈与建议改为同款 FilledTonalButton（主题默认色胶囊）", all(
    token in about for token in (
        "onClick = { openProjectIssues(context) }",
        "modifier = Modifier.fillMaxWidth().feelClickRipple(shape = QfButtonDefaults.shape)",
        "shape = QfButtonDefaults.shape,",
        "contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)",
        "elevation = null",
        "Icon(Icons.Default.ChatBubbleOutline, null, modifier = Modifier.size(17.dp))",
        '"反馈与建议"',
    )
))
check("两个入口均保留 13sp SemiBold 标签字阶与不换行", about.count(
    "fontSize = 13.sp,\n                                fontWeight = FontWeight.SemiBold,"  # 软件更新
) >= 1 and about.count(
    "fontSize = 13.sp,\n                            fontWeight = FontWeight.SemiBold,"  # 反馈与建议
) >= 1 and "softWrap = false" in about)

# 与同卡片的次要按钮对齐：同形状、同内边距、同图标规格、同字阶
check("软件更新与版本公告成对同高同形同内边距", all(
    token in about for token in (
        "FilledTonalButton(\n                            onClick = { showSoftwareUpdate = true }",
        "OutlinedButton(\n                            onClick = { showAnnouncement = true }",
        "shape = QfButtonDefaults.shape,",
        "shape = QfButtonDefaults.outlinedShape,",
    )
) and about.count("contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)") >= 6)
check("版本公告/源码参考/作者主页/GitHub 主页共用主题描边形状与同规格", all(
    token in about for token in (
        'Icon(Icons.Default.Campaign, null, modifier = Modifier.size(17.dp))',
        'Icon(Icons.Default.Person, null, modifier = Modifier.size(17.dp))',
        'Icon(Icons.Default.Code, null, modifier = Modifier.size(17.dp))',
        'Text("作者主页", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)',
        'Text("GitHub 主页", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)',
    )
))
check("关于页不再出现流光/深色玻璃/硬编码着色参数", all(
    token not in about for token in (
        "thickness = 3.dp", "speedSeconds = 3f", "QfLiquidGlassMessageButton(",
        "filledTonalButtonColors", "primary.copy(alpha = 0.12f)",
    )
))
check("反馈入口说明保留 GitHub Issues 渠道且不重复副标题", "欢迎通过 GitHub Issues 反馈问题与建议。" in about)

print(f"\n{passed}/{passed} passed")
