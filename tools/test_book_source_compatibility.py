#!/usr/bin/env python3
"""Offline regression assertions for permissive book-source import behavior."""
from pathlib import Path
root = Path(__file__).resolve().parents[1]
repo = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
ui = (root / "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt").read_text(encoding="utf-8")
checks = {
    "strict validate function removed": "private fun validate(" not in repo and "validate(raw)" not in repo,
    "single and array/nested JSON extraction": "extractSourceObjects(parsed)" in repo and '"bookSourceList"' in repo and '"sources"' in repo,
    "missing source fields do not block import": 'if (items.isEmpty())' in repo and '未命名书源' in repo and 'qf-imported://' in repo,
    "raw source JSON persisted without normalizing source rules": "rawJson = originalRaw" in repo,
    "duplicates support skip/update/keep": all(x in repo for x in ["enum class DuplicateMode { SKIP, UPDATE, KEEP }", "DuplicateMode.SKIP", "DuplicateMode.UPDATE", "DuplicateMode.KEEP"]),
    "persistent IDs allow duplicate source URLs": 'put("id", source.id)' in repo and 'item.optString("id")' in repo,
    "rule editor no longer validates source schema": "No source-rule validation" in repo,
    "search engine handles missing rules at search time": '书源缺少 ruleSearch' in repo,
    "UI exposes duplicate handling modes": all(x in ui for x in ["更新已有", "跳过重复", "全部保留"]),
    "import confirmation is not gated by invalid-source count": 'preview.validSources.isNotEmpty()' in ui and 'preview.messages.none { it.contains("容量不足") }' not in ui,
    "URL import shares mirror fallback": "fetchImportTextFromUrl(target)" in repo and "mirrorCandidates(target)" in repo,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} permissive-import regression assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
