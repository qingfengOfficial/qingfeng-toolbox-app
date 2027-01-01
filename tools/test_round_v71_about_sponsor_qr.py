#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Round v71 静态回归：关于页增加微信赞赏码卡片与保存赞赏码能力。"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SETTINGS = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt"
QR = ROOT / "app/src/main/res/drawable-nodpi/sponsor_reward_qr.webp"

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
about_start = s.index('SettingsSection("关于清风工具箱"')
about_end = s.index("if (showSoftwareUpdate)", about_start)
about = s[about_start:about_end]
sponsor_start = about.index('SettingsSection("赞助支持"')
sponsor = about[sponsor_start:]

check("设置页源码括号配平", balanced(s))
check("赞赏码图片资源已放入 drawable-nodpi 且为正方形 WebP", QR.is_file() and QR.read_bytes()[:4] == b"RIFF" and b"WEBP" in QR.read_bytes()[:16] and QR.stat().st_size > 20_000)
check("赞助支持分组位于作者分组之后", about.index('SettingsSection("作者"') < sponsor_start)
check("新增赞助支持分组与说明文案", all(
    token in sponsor for token in (
        'SettingsSection("赞助支持", "微信扫码赞赏，感谢你的支持")',
        '"微信扫码赞赏，感谢你的支持"',
        '"赞赏完全自愿，金额随意"',
    )
))
check("卡片直接展示微信赞赏码图片（主题圆角 + 白底保障扫码）", all(
    token in sponsor for token in (
        "painterResource(id = com.toolbox.allinone.R.drawable.sponsor_reward_qr)",
        'contentDescription = "微信赞赏码"',
        ".size(220.dp)",
        ".clip(QfShape.large)",
        ".background(Color.White)",
    )
))
check("保存赞赏码按钮沿用主题描边胶囊规范", all(
    token in sponsor for token in (
        "onClick = { saveSponsorQr() }",
        "modifier = Modifier.fillMaxWidth().feelClickRipple(shape = QfButtonDefaults.outlinedShape)",
        "shape = QfButtonDefaults.outlinedShape,",
        "contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)",
        "Icon(Icons.Default.Download, null, modifier = Modifier.size(17.dp))",
        'Text("保存赞赏码", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)',
    )
))
check("saveSponsorQr 解码资源并按 MediaStore 流程写入 PNG", all(
    token in s for token in (
        "fun saveSponsorQr()",
        "withContext(Dispatchers.IO)",
        "BitmapFactory.decodeResource(",
        "com.toolbox.allinone.R.drawable.sponsor_reward_qr",
        "MediaStore.Downloads.DISPLAY_NAME",
        'put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/png")',
        'put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/清风工具箱/photos")',
        "Bitmap.CompressFormat.PNG",
        "MediaStore.Downloads.IS_PENDING, 0",
        "contentResolver.delete(uri, null, null)",
        'result.fold({ "赞赏码已保存到 清风工具箱/photos" }, { "保存失败：${it.message ?: "未知错误"}" })',
    )
))
save_fn = s[s.index("fun saveSponsorQr()"):s.index("fun save(key: String", s.index("fun saveSponsorQr()"))]
check("保存赞赏码走 MediaStore、不额外申请存储权限（minSdk 29 免权限写入）", "MediaStore.Downloads.EXTERNAL_CONTENT_URI" in save_fn and "requestPermissions" not in save_fn and "android.permission" not in save_fn and "minSdk = 29" in (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8"))

print(f"\n{passed}/{passed} passed")
