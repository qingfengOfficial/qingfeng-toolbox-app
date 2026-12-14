#!/usr/bin/env python3
"""Tests the offline book-source auditor against a synthetic Legado fixture."""
from pathlib import Path
import importlib.util

ROOT = Path(__file__).resolve().parents[1]
module_path = ROOT / "tools/audit_round100_book_sources.py"
spec = importlib.util.spec_from_file_location("round100_audit", module_path)
module = importlib.util.module_from_spec(spec)
assert spec and spec.loader
spec.loader.exec_module(module)
fixture = ROOT / "tools/fixtures/round100_synthetic_sources.json"
result = module.audit(fixture)
checks = {
    "synthetic array entries parsed": result["input_count"] == 3 and result["object_count"] == 3,
    "all source records remain non-executed metadata": result["sources_with_script_markers"] == 1,
    "all required primary rule groups preserved": all(result["block_presence"].get(k) == 3 for k in ("ruleSearch", "ruleBookInfo", "ruleToc", "ruleContent", "ruleExplore")),
    "search URL option object detected": result["request_options_source_count"] == 1,
    "nested/direct option keys counted": result["request_option_keys"].get("method") == 1 and result["request_option_keys"].get("headers") == 1,
    "book search fields counted": result["field_presence"].get("ruleSearch.bookList") == 3 and result["field_presence"].get("ruleSearch.name") == 3,
    "audit contains no network execution hooks": "urlopen(" not in module_path.read_text(encoding="utf-8") and "subprocess" not in module_path.read_text(encoding="utf-8"),
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round100 corpus audit assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
