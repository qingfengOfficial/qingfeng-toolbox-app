#!/usr/bin/env python3
"""Static audit for the Qf component layer (Round264 button/chip + Round139 controls/progress).

Checks:
1. QfButtons.kt defines five button/chip wrappers and theme-aware shape branches.
2. QfControls.kt defines Checkbox/RadioButton/progress/divider wrappers with theme-aware defaults.
3. No screen imports raw Material3 components covered by the Qf layer.
4. Every file calling a covered component imports the Qf alias (or already calls Qf*).
5. Alias imports are before the first declaration, so the file still parses as imports-first.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone"
BUTTON_WRAPPER = ROOT / "ui/theme/QfButtons.kt"
CONTROL_WRAPPER = ROOT / "ui/theme/QfControls.kt"
WRAPPERS = {BUTTON_WRAPPER, CONTROL_WRAPPER}
BUTTON_COMPONENTS = ["Button", "OutlinedButton", "TextButton", "FilterChip", "FilledTonalButton"]
CONTROL_COMPONENTS = ["Checkbox", "RadioButton", "LinearProgressIndicator", "CircularProgressIndicator", "HorizontalDivider"]
COMPONENTS = BUTTON_COMPONENTS + CONTROL_COMPONENTS
QF = {c: f"Qf{c}" for c in COMPONENTS}


def fail(msg: str) -> None:
    print(f"未通过：{msg}")
    sys.exit(1)


for wrapper_path in WRAPPERS:
    if not wrapper_path.exists():
        fail(f"缺少 {wrapper_path}")

button_wrapper = BUTTON_WRAPPER.read_text(encoding="utf-8")
for comp in BUTTON_COMPONENTS:
    if f"fun {QF[comp]}(" not in button_wrapper:
        fail(f"QfButtons.kt 缺少 {QF[comp]} 包装")
if "object QfButtonDefaults" not in button_wrapper:
    fail("QfButtons.kt 缺少 QfButtonDefaults")
for style in ["NATIVE", "GOOGLE", "GLASS", "IOS", "VOYAGE"]:
    if f"ThemeStyle.{style}" not in button_wrapper:
        fail(f"QfButtonDefaults 缺少 {style} 分支")
for token in ["QfShape.small", "QfShape.capsule", "QfShape.extraSmall"]:
    if token not in button_wrapper:
        fail(f"QfButtonDefaults 缺少 {token}")

control_wrapper = CONTROL_WRAPPER.read_text(encoding="utf-8")
for comp in CONTROL_COMPONENTS:
    if f"fun {QF[comp]}(" not in control_wrapper:
        fail(f"QfControls.kt 缺少 {QF[comp]} 包装")
if "object QfControlDefaults" not in control_wrapper:
    fail("QfControls.kt 缺少 QfControlDefaults")
for style in ["NATIVE", "GOOGLE", "GLASS", "IOS", "VOYAGE"]:
    if f"ThemeStyle.{style}" not in control_wrapper:
        fail(f"QfControlDefaults 缺少 {style} 分支")
for token in ["QfShape.capsule", "QfShape.extraSmall"]:
    if token not in control_wrapper:
        fail(f"QfControlDefaults 缺少 {token}")

raw_pattern = re.compile(
    r"^import androidx\.compose\.material3\.(" + "|".join(COMPONENTS) + r")\s*$",
    re.M,
)
raw_hits = []
alias_missing = []
alias_bad_place = []
files_with_calls = {c: 0 for c in COMPONENTS}
alias_counts = {c: 0 for c in COMPONENTS}

for path in sorted(ROOT.rglob("*.kt")):
    if path in WRAPPERS:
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

print("通过：Qf 按钮/筛选片包装与 Qf 表单/进度/分隔线包装已定义，五套主题分支齐全（含 Google）。")
print("通过：屏幕层不再直接导入 Material3 已覆盖组件：" + "/".join(COMPONENTS) + "。")
print(
    "统计："
    + "，".join(
        f"{c} 调用文件 {files_with_calls[c]} / alias {alias_counts[c]}" for c in COMPONENTS
    )
)
