#!/usr/bin/env python3
"""Round262 弹窗容器规范静态审计。

检查三类用户可见弹窗的外层“方框”是否统一到 QfPopupDefaults：
1. AlertDialog：允许不写 shape（继承 MaterialTheme.shapes.extraLarge），
   若显式书写则必须是 QfPopupDefaults.dialogShape。
2. ModalBottomSheet：必须显式使用 QfPopupDefaults.sheetShape（仅上圆角）。
3. 自定义 Dialog（占满宽度的网页/详情浮层）：外层 Surface 必须使用
   QfPopupDefaults.dialogShape；全屏检测遮罩不作为方框弹窗。
4. DropdownMenu：只允许在 ui/theme/QfPopupMenu.kt 的 QfDropdownMenu 包装内出现，
   所有页面必须走 QfDropdownMenu（统一 QfPopupDefaults.dialogShape）。
5. ExposedDropdownMenu：必须显式使用 QfPopupDefaults.dialogShape（货币选择等锚定菜单）。

退出码 0 表示全部通过；1 表示存在违规，并打印文件:行号。
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone"
CALL_RE = re.compile(r"\b(AlertDialog|ModalBottomSheet|DatePickerDialog|TimePickerDialog|Dialog)\s*\(")
MENU_RE = re.compile(r"(?<![A-Za-z0-9_])DropdownMenu\s*\(")
EXPOSED_MENU_RE = re.compile(r"(?<![A-Za-z0-9_])ExposedDropdownMenu\s*\(")
FULLSCREEN_WHITELIST = {"ui/screens/PhoneLabScreen.kt", "ui/screens/WeatherMapFullScreenV3.kt"}
MENU_WRAPPER_WHITELIST = {"ui/theme/QfPopupMenu.kt", "media/MusicDropdownMenu.kt"}
# 音乐模块使用独立「音乐主题」：弹层形状由 musicDialogShape()/musicSheetShape() 统一提供，
# 不跟随全局 QfPopupDefaults；这是模块自有主题的合法例外（与阅读/影厅/视频一致）。
MUSIC_THEME_PREFIX = "media/Music"


def is_music_theme(rel: str) -> bool:
    return rel.startswith(MUSIC_THEME_PREFIX) and rel.endswith(".kt")


def music_shape_ok(rel: str, shape: str, expected: str) -> bool:
    return is_music_theme(rel) and expected in shape


def strip_comments(src: str) -> str:
    """去掉 Kotlin 注释但保留字符串和换行，避免 URL / MIME 里的 /* 误伤代码。"""
    out: list[str] = []
    i = 0
    n = len(src)
    in_line = False
    in_block = False
    quote = ""  # '"' 或 '"""'
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if in_line:
            if ch == "\n":
                in_line = False
                out.append(ch)
            i += 1
            continue
        if in_block:
            if ch == "*" and nxt == "/":
                in_block = False
                i += 2
            else:
                if ch == "\n":
                    out.append(ch)
                i += 1
            continue
        if quote == '"""':
            if src.startswith('"""', i):
                out.append('"""')
                quote = ""
                i += 3
            else:
                out.append(ch)
                i += 1
            continue
        if quote == '"':
            out.append(ch)
            if ch == "\\" and i + 1 < n:
                out.append(nxt)
                i += 2
                continue
            if ch == '"':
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
        if src.startswith('"""', i):
            out.append('"""')
            quote = '"""'
            i += 3
            continue
        if ch == '"':
            out.append(ch)
            quote = '"'
            i += 1
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def call_body(src: str, open_paren: int) -> str:
    depth = 0
    in_str = False
    escape = False
    for i in range(open_paren, len(src)):
        ch = src[i]
        if in_str:
            if escape:
                escape = False
            elif ch == "\\":
                escape = True
            elif ch == '"':
                in_str = False
            continue
        if ch == '"':
            in_str = True
        elif ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
            if depth == 0:
                return src[open_paren + 1 : i]
    return src[open_paren + 1 :]


def top_level_params(body: str) -> dict[str, str]:
    parts, start, depth, in_str, escape = [], 0, 0, False, False
    for i, ch in enumerate(body):
        if in_str:
            if escape:
                escape = False
            elif ch == "\\":
                escape = True
            elif ch == '"':
                in_str = False
            continue
        if ch == '"':
            in_str = True
        elif ch in "({[":
            depth += 1
        elif ch in ")}]":
            depth -= 1
        elif ch == "," and depth == 0:
            parts.append(body[start:i])
            start = i + 1
    parts.append(body[start:])
    out = {}
    for part in parts:
        if "=" not in part:
            continue
        name, value = part.split("=", 1)
        out[name.strip()] = value.strip()
    return out


def main() -> int:
    if not ROOT.is_dir():
        print(f"源码目录不存在：{ROOT}")
        return 2
    violations: list[str] = []
    counts = {"AlertDialog": 0, "ModalBottomSheet": 0, "DatePickerDialog": 0, "TimePickerDialog": 0, "Dialog": 0}
    menu_counts = {"DropdownMenu": 0, "ExposedDropdownMenu": 0}
    for path in sorted(ROOT.rglob("*.kt")):
        rel = path.relative_to(ROOT).as_posix()
        src = strip_comments(path.read_text(encoding="utf-8", errors="ignore"))
        for match in MENU_RE.finditer(src):
            menu_counts["DropdownMenu"] += 1
            line = src.count("\n", 0, match.start()) + 1
            if rel not in MENU_WRAPPER_WHITELIST:
                violations.append(f"{rel}:{line} 原生 DropdownMenu 未走 QfDropdownMenu，弹层圆角会退回方角")
        for match in EXPOSED_MENU_RE.finditer(src):
            menu_counts["ExposedDropdownMenu"] += 1
            line = src.count("\n", 0, match.start()) + 1
            params = top_level_params(call_body(src, match.end() - 1))
            if "QfPopupDefaults.dialogShape" not in params.get("shape", ""):
                violations.append(f"{rel}:{line} ExposedDropdownMenu 未使用 QfPopupDefaults.dialogShape")
        for match in CALL_RE.finditer(src):
            kind = match.group(1)
            counts[kind] += 1
            line = src.count("\n", 0, match.start()) + 1
            body = call_body(src, match.end() - 1)
            # Dialog 的外层 Surface 写在尾随 lambda 里，不在参数括号内。
            dialog_window = body + src[match.end() : match.end() + 4000]
            params = top_level_params(body)
            shape = params.get("shape", "")
            where = f"{rel}:{line}"
            if kind == "AlertDialog":
                if shape and "QfPopupDefaults.dialogShape" not in shape and not music_shape_ok(rel, shape, "musicDialogShape()"):
                    violations.append(f"{where} AlertDialog 显式 shape 未走共享 token：{shape}")
            elif kind in ("DatePickerDialog", "TimePickerDialog"):
                if "QfPopupDefaults.dialogShape" not in shape and not music_shape_ok(rel, shape, "musicDialogShape()"):
                    violations.append(f"{where} {kind} 缺少 QfPopupDefaults.dialogShape")
            elif kind == "ModalBottomSheet":
                if "QfPopupDefaults.sheetShape" not in shape and not music_shape_ok(rel, shape, "musicSheetShape()"):
                    violations.append(f"{where} ModalBottomSheet 缺少 QfPopupDefaults.sheetShape")
            else:
                if rel in FULLSCREEN_WHITELIST:
                    continue
                if "usePlatformDefaultWidth = false" not in body:
                    continue
                if ("QfPopupDefaults.dialogShape" not in dialog_window
                        and "QfPopupDefaults.sideSheetShape" not in dialog_window
                        and not (is_music_theme(rel) and "musicDialogShape()" in dialog_window)):
                    violations.append(f"{where} 自定义全宽 Dialog 外层 Surface 未使用 QfPopupDefaults.dialogShape / sideSheetShape")
    print(f"扫描：AlertDialog {counts['AlertDialog']} 个，"
          f"ModalBottomSheet {counts['ModalBottomSheet']} 个，"
          f"DatePickerDialog {counts['DatePickerDialog']} 个，"
          f"TimePickerDialog {counts['TimePickerDialog']} 个，"
          f"Dialog {counts['Dialog']} 个，"
          f"DropdownMenu {menu_counts['DropdownMenu']} 个，"
          f"ExposedDropdownMenu {menu_counts['ExposedDropdownMenu']} 个")
    if violations:
        print(f"违规 {len(violations)} 处：")
        for item in violations:
            print(" - " + item)
        return 1
    print("通过：弹窗外层圆角与下拉菜单均符合 QfPopupDefaults 规范。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
