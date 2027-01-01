#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v69 静态回归：关于页按钮与卡片形状全部改走主题令牌，不再写死颜色/圆角。"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
SETTINGS = APP / "ui/screens/SettingsScreen.kt"
BUTTONS = APP / "ui/theme/QfButtons.kt"
QFSHAPE = APP / "ui/theme/QfDesignSystem.kt"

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
buttons = BUTTONS.read_text(encoding="utf-8")
qfshape = QFSHAPE.read_text(encoding="utf-8")

about_start = settings.index('SettingsSection("关于清风工具箱"')
about_end = settings.index("if (showSoftwareUpdate)", about_start)
about = settings[about_start:about_end]

check("设置页源码括号配平", balanced(settings))
check("关于页形状全部改走主题令牌（不再出现硬编码 RoundedCornerShape）", "RoundedCornerShape" not in about)
check("QfShape 已显式导入", "import com.toolbox.allinone.ui.theme.QfShape" in settings)
check("QfButtonDefaults 已显式导入", "import com.toolbox.allinone.ui.theme.QfButtonDefaults" in settings)

# 动作按钮：两个主操作 = 主题默认 tonal 色；四个次操作 = 主题描边；形状全部来自 QfButtonDefaults
check("关于页 6 个动作按钮全部使用 QfButtonDefaults 主题形状", about.count("QfButtonDefaults.shape") >= 4 and about.count("QfButtonDefaults.outlinedShape") >= 8)
check("两个主操作 FilledTonalButton 不再覆盖颜色（走主题 secondaryContainer/onSecondaryContainer）", all(
    token in about for token in (
        "FilledTonalButton(\n                            onClick = { showSoftwareUpdate = true }",
        "FilledTonalButton(\n                        onClick = { openProjectIssues(context) }",
    )
) and "filledTonalButtonColors" not in about and "containerColor" not in about and "contentColor" not in about)
check("所有动作按钮统一主题内边距与高度（10dp 垂直）", about.count(
    "contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)"
) == 6)
check("所有动作按钮统一接入 feelClickRipple 与主题形状", about.count("feelClickRipple(shape = QfButtonDefaults.") == 6)
check("两个主操作无阴影，保留 13sp SemiBold 字阶", about.count("elevation = null") == 2 and about.count("fontSize = 13.sp") == 6)

# 其余关于页元素也走主题形状/字阶
check("版本/作者/构建类型徽章改用 QfShape.capsule", about.count("Surface(shape = QfShape.capsule") == 3)
check("应用图标容器与图标裁切改用主题圆角", "Surface(shape = QfShape.xLarge" in about and ".clip(QfShape.medium)" in about)
check("统计块改用 QfShape.medium", ".clip(QfShape.medium)" in about and "AboutMetricTile" in about)
check("卡内分组标题与设置页分组语言统一（主题主色字阶，去独立竖条）", all(
    token in settings for token in (
        "private fun AboutGroupHeader(title: String) {",
        "style = MochiTheme.textStyles.navTitle,",
        "color = MaterialTheme.colorScheme.primary,",
    )
) and "Modifier.width(3.dp).height(14.dp)" not in settings)

# 主题令牌定义本身确实覆盖多主题
check("QfButtonDefaults.shape 按主题分支（原生/Google/玻璃/iOS/暖纸）", all(
    token in buttons for token in (
        "ThemeStyle.NATIVE -> QfShape.small",
        "ThemeStyle.GOOGLE -> QfShape.capsule",
        "ThemeStyle.GLASS -> QfShape.capsule",
        "ThemeStyle.IOS -> QfShape.capsule",
        "ThemeStyle.VOYAGE -> QfShape.extraSmall",
        "val outlinedShape: Shape",
    )
))
check("QfFilledTonalButton 默认读取主题 filledTonalButtonColors", "colors: ButtonColors = ButtonDefaults.filledTonalButtonColors()" in buttons)
check("QfOutlinedButton 默认读取主题 outlinedButtonColors", "colors: ButtonColors = ButtonDefaults.outlinedButtonColors()" in buttons)
check("QfShape 由 LocalQfShapeScale 驱动", "val medium: Shape @Composable get() = qfShapeFor(LocalQfShapeScale.current.medium)" in qfshape and "val capsule: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.capsule)" in qfshape)

print(f"\n{passed}/{passed} passed")
