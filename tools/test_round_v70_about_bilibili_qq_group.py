#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v70 静态回归：关于与作者页增加哔哩哔哩个人主页与 QQ 讨论群入口。"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SETTINGS = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt"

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


s = SETTINGS.read_text(encoding="utf-8")
author_start = s.index('SettingsSection("作者"')
author_end = s.index("if (showSoftwareUpdate)", author_start)
author = s[author_start:author_end]

check("设置页源码括号配平", balanced(s))
check("哔哩哔哩主页使用解析后的稳定空间地址", 'private const val AUTHOR_BILIBILI_URL = "https://space.bilibili.com/2052730929"' in s)
check("保留短链解析依据注释", "b23.tv/oHaJda2" in s)
check("QQ 群号常量正确", 'private const val QQ_GROUP_NUMBER = "1142359954"' in s)
check("QQ 群资料卡 scheme 带群号与 card_type=group", all(
    token in s for token in (
        "mqqapi://card/show_pslcard",
        "uin=1142359954",
        "card_type=group",
        'private const val QQ_PACKAGE = "com.tencent.mobileqq"',
    )
))
check("openBilibili 外部浏览器打开并 runCatching 兜底", all(
    token in s for token in (
        "private fun openBilibili(context: Context)",
        "val uri = Uri.parse(AUTHOR_BILIBILI_URL)",
        "Intent(Intent.ACTION_VIEW, uri)",
        "runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }",
    )
))
check("joinQqGroup 先唤起手机 QQ，失败兜底复制群号并 Toast", all(
    token in s for token in (
        "private fun joinQqGroup(context: Context)",
        "Uri.parse(QQ_GROUP_JOIN_URL)",
        ".apply { setPackage(QQ_PACKAGE) }",
        "Context.CLIPBOARD_SERVICE",
        'android.content.ClipData.newPlainText("QQ 讨论群", QQ_GROUP_NUMBER)',
        'if (copied) "群号 $QQ_GROUP_NUMBER 已复制，请打开 QQ 搜索加入" else "QQ 讨论群：$QQ_GROUP_NUMBER"',
        "android.widget.Toast.LENGTH_LONG",
    )
))
check("作者区新增哔哩哔哩主页按钮并接入主题描边胶囊规格", all(
    token in author for token in (
        "onClick = { openBilibili(context) }",
        "Icon(Icons.Default.OndemandVideo, null, modifier = Modifier.size(17.dp))",
        'Text("哔哩哔哩主页", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)',
        "shape = QfButtonDefaults.outlinedShape,",
    )
))
check("作者区新增 QQ 讨论群按钮并接入主题描边胶囊规格", all(
    token in author for token in (
        "onClick = { joinQqGroup(context) }",
        "Icon(Icons.Default.Group, null, modifier = Modifier.size(17.dp))",
        'Text("QQ 讨论群", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)',
        "shape = QfButtonDefaults.outlinedShape,",
    )
))
check("作者区直接展示 QQ 讨论群号", '"QQ 讨论群号：$QQ_GROUP_NUMBER"' in author)
check("原有作者/反馈/GitHub 入口保持不变", all(
    token in author for token in (
        "onClick = { openProjectIssues(context) }",
        "onClick = { openAuthorPage(context) }",
        "onClick = { openGitHub(context) }",
        '"作者主页"', '"GitHub 主页"',
    )
))
check("新增按钮均使用统一 ripple 与同款内边距", author.count("contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)") == 5
      and author.count("feelClickRipple(shape = QfButtonDefaults.") == 5)

print(f"\n{passed}/{passed} passed")
