#!/usr/bin/env python3
"""Round269 one-shot migration: app-module Switch/Slider -> Qf wrappers.

Keeps every call site's arguments untouched; explicit alias imports shadow any
`androidx.compose.material3.*` star import in the same file.
"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java"
IMPORT = {
    "Switch": "import com.toolbox.allinone.ui.theme.QfSwitch as Switch",
    "Slider": "import com.toolbox.allinone.ui.theme.QfSlider as Slider",
}
RAW_IMPORT = {
    "Switch": "import androidx.compose.material3.Switch",
    "Slider": "import androidx.compose.material3.Slider",
}
CALL_RE = {
    "Switch": re.compile(r"(?<![\w.])Switch\s*\("),
    "Slider": re.compile(r"(?<![\w.])Slider\s*\("),
}
FQN_RE = {
    "Switch": "androidx.compose.material3.Switch(",
    "Slider": "androidx.compose.material3.Slider(",
}


def add_import(text: str, line: str) -> str:
    if line in text:
        return text
    lines = text.splitlines()
    last = -1
    for i, current in enumerate(lines):
        if current.startswith("import "):
            last = i
    if last >= 0:
        lines.insert(last + 1, line)
    else:
        package = next((i for i, current in enumerate(lines) if current.startswith("package ")), -1)
        lines.insert(package + 1 if package >= 0 else 0, line)
    return "\n".join(lines) + ("\n" if text.endswith("\n") else "")


def migrate(path: Path, component: str) -> bool:
    text = path.read_text(encoding="utf-8")
    if not CALL_RE[component].search(text):
        return False
    changed = False
    raw = RAW_IMPORT[component]
    alias = IMPORT[component]
    if raw in text:
        text = text.replace(raw, alias)
        changed = True
    elif alias not in text:
        text = add_import(text, alias)
        changed = True
    if FQN_RE[component] in text:
        text = text.replace(FQN_RE[component], f"{component}(")
        changed = True
    if changed:
        path.write_text(text, encoding="utf-8")
    return changed


def main() -> None:
    changed: list[str] = []
    for path in sorted(ROOT.rglob("*.kt")):
        if path.name == "QfIosControls.kt":
            continue
        hit = []
        for component in ("Switch", "Slider"):
            if migrate(path, component):
                hit.append(component)
        if hit:
            changed.append(f"{path.relative_to(ROOT)}: {', '.join(hit)}")
    print("\n".join(changed) if changed else "no changes")
    print(f"changed={len(changed)}")


if __name__ == "__main__":
    main()
