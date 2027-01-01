#!/usr/bin/env python3
"""v78：底部胶囊导航选中指示器必须居中于对应 tab 格，修复相对图标左偏。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
nav = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/LiquidCapsuleNav.kt").read_text(encoding="utf-8")

passed = 0


def check(name: str, ok: bool) -> None:
    global passed
    if not ok:
        raise SystemExit(f"FAIL {name}")
    passed += 1
    print(f"  PASS {name}")


check("指示器宽度独立计算（Google 只托图标，其余整格内缩）",
      "val indicatorWidth = if (isGoogle) (tabW - 8.dp).coerceAtLeast(40.dp) else tabW - hPad * 2" in nav)
check("指示器起点含 Row 左边距 + 格内居中偏移",
      "val indicatorStartX = hPad + (tabW - indicatorWidth) / 2" in nav)
check("Box 使用 indicatorStartX 而非旧的 hPad",
      "x = indicatorStartX," in nav and "x = hPad,\n                    // Google/M3" not in nav)
check("宽度使用 indicatorWidth", ".width(indicatorWidth)" in nav)
check("滑动画布高光中心与选中格中心（hPad + tabW/2）一致",
      "(indicatorOffset.value.dp + hPad + tabW / 2).toPx()" in nav)
check("Row 与指示器共用 hPad 内边距", "Row(Modifier.fillMaxHeight().padding(horizontal = hPad))" in nav)

print(f"\n{passed}/{passed} passed")
