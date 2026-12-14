#!/usr/bin/env python3
"""Static audit for the Qf button/chip component layer (Round264).

Checks:
1. QfButtons.kt defines the five wrappers and theme-aware shape branches.
2. No screen imports the raw Material3 Button/OutlinedButton/TextButton/FilterChip.
3. Every file that calls one of those components imports the Qf alias (or already calls Qf*).
4. Alias imports are before the first declaration, so the file still parses as imports-first.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone"
WRAPPER = ROOT / "ui/theme/QfButtons.kt"
COMPONENTS = ["Button", "OutlinedButton", "TextButton", "FilterChip", "FilledTonalButton"]
QF = {c: f"Qf{c}" for c in COMPONENTS}


def fail(msg: str) -> None:
    print(f"未通过：{msg}")
    sys.exit(1)


if not WRAPPER.exists():
    fail(f"缺少 {WRAPPER}")

wrapper = WRAPPER.read_text(encoding="utf-8")
for comp in COMPONENTS:
    if f"fun {QF[comp]}(" not in wrapper:
        fail(f"QfButtons.kt 缺少 {QF[comp]} 包装")
if "object QfButtonDefaults" not in wrapper:
    fail("QfButtons.kt 缺少 QfButtonDefaults")
for style in ["NATIVE", "GOOGLE", "GLASS", "IOS", "VOYAGE"]:
    if f"ThemeStyle.{style}" not in wrapper:
        fail(f"QfButtonDefaults 缺少 {style} 分支")
for token in ["QfShape.small", "QfShape.capsule", "QfShape.extraSmall"]:
    if token not in wrapper:
        fail(f"QfButtonDefaults 缺少 {token}")

raw_pattern = re.compile(
    r"^import androidx\.compose\.material3\.(Button|OutlinedButton|TextButton|FilterChip|FilledTonalButton)\s*$",
    re.M,
)
raw_hits = []
alias_missing = []
alias_bad_place = []
files_with_calls = {c: 0 for c in COMPONENTS}
alias_counts = {c: 0 for c in COMPONENTS}

for path in sorted(ROOT.rglob("*.kt")):
    if path == WRAPPER:
        continue
    text = path.read_text(encoding="utf-8")
    lines = text.splitlines()
    is_theme = "/ui/theme/" in path.as_posix()

    raw = raw_pattern.findall(text)
    if raw:
        raw_hits.append((path, raw))

    for comp in COMPONENTS:
        call = re.search(rf"(?<![\w]){comp}\s*\(", text)
        if not call:
            continue
        files_with_calls[comp] += 1
        alias = f"import com.toolbox.allinone.ui.theme.{QF[comp]} as {comp}"
        if alias in text:
            alias_counts[comp] += 1
            idx = lines.index(alias)
            for j in range(idx + 1, len(lines)):
                s = lines[j].strip()
                if not s or s.startswith("import ") or s.startswith("//") or s.startswith("@"):
                    continue
                break
            if idx > 0 and lines[idx - 1].strip() and not lines[idx - 1].startswith("import "):
                alias_bad_place.append((path, comp, idx + 1))
        elif f"{QF[comp]}(" not in text:
            # The three files inside ui/theme are allowed to call Qf* directly; this branch
            # catches anything that still resolves to Material3.
            alias_missing.append((path, comp))

if raw_hits:
    print("残留 Material3 组件导入：")
    for path, names in raw_hits[:20]:
        print(f"  {path}: {', '.join(names)}")
    fail(f"{len(raw_hits)} 个文件仍直接导入 Material3 组件")

if alias_missing:
    print("缺少 Qf alias 的调用文件：")
    for path, comp in alias_missing[:20]:
        print(f"  {path}: {comp}")
    fail(f"{len(alias_missing)} 个调用点没有接入 Qf 包装")

if alias_bad_place:
    print("alias 导入位置可疑：")
    for path, comp, line in alias_bad_place[:20]:
        print(f"  {path}:{line} {comp}")
    fail("存在位于代码之后的 alias 导入")

print("通过：Qf 按钮/筛选片包装已定义，五套主题形状分支齐全（含 Google）。")
print("通过：屏幕层不再直接导入 Material3 Button/OutlinedButton/TextButton/FilterChip/FilledTonalButton。")
print(
    "统计："
    + "，".join(
        f"{c} 调用文件 {files_with_calls[c]} / alias {alias_counts[c]}" for c in COMPONENTS
    )
)
