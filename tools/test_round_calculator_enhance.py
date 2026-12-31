#!/usr/bin/env python3
"""Static regression checks for the enhanced calculator page."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens"
CALC = BASE / "calculator"

screen = (BASE / "CalculatorScreen.kt").read_text()
vm = (CALC / "CalculatorViewModel.kt").read_text()
state = (CALC / "CalculatorState.kt").read_text()
action = (CALC / "CalculatorAction.kt").read_text()
tools = (BASE / "ToolsScreen.kt").read_text()

checks = [
    ("calculator persists history with json", "AndroidViewModel" in vm and "JSONArray" in vm and "persistHistory" in vm and '"history"' in vm),
    ("calculator restores persisted angle and science mode", 'prefs.getBoolean("scientific"' in vm and 'prefs.getBoolean("degrees"' in vm),
    ("calculator supports memory actions", all(x in action for x in ["MemoryAdd", "MemorySubtract", "MemoryRecall", "MemoryClear"]) and "updateMemory" in vm and "val memory: Double? = null" in state),
    ("calculator persists memory value", 'putString("memory"' in vm and 'getString("memory"' in vm),
    ("calculator adds advanced scientific functions", all(x in vm for x in ['"asin"', '"acos"', '"atan"', '"sinh"', '"cosh"', '"tanh"', '"cbrt"', '"exp"', '"fact"', '"square"', '"cube"', '"inv"']) and "factorial(value)" in vm and "gammaLanczos" in vm and "676.5203681218851" in vm),
    ("calculator handles contextual percent", "base * value / 100.0" in vm and "baseExpression + operator" in vm),
    ("calculator exposes live preview", "fun preview(): String?" in vm and "preview = preview" in screen and "= $preview" in screen),
    ("calculator toggles sign on grouped expression", "expression.endsWith(')')" in vm and '"-($expression)"' in vm),
    ("calculator history list uses stable unique keys", "itemsIndexed(" in screen and "key = { index, item ->" in screen),
    ("calculator removed fixed-height non-scrollable history", "userScrollEnabled = false" not in screen and "height(74.dp)" not in screen),
    ("calculator supports copying display and history results", "ClipboardManager" in screen and "ContentCopy" in screen and "copyText(" in screen),
    ("calculator has memory controls in ui", all(x in screen for x in ['"M+"', '"M-"', '"MR"', '"MC"']) and "formatMemoryValue" in screen),
    ("calculator tool description updated", "记忆运算" in tools and "自动保存历史" in tools),
]

passed = 0
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    passed += 1 if ok else 0
print(f"{passed}/{len(checks)} calculator static checks passed")
raise SystemExit(0 if passed == len(checks) else 1)