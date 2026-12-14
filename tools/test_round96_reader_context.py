#!/usr/bin/env python3
"""Round96 regression checks for request-scoped Legado rule context propagation."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
repo = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
adapter = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderLegadoBookSourceAdapter.kt").read_text(encoding="utf-8")
checks = {
    "search creates a Reader-specific source RuleData session": "val ruleData = ReaderSourceRuleData(source.id)" in repo and "seedUrl = request.jsSeedUrl, ruleData = ruleData" in repo,
    "search field rules retain source JSON and URL seed": "request.jsSeedUrl, rowRuleData)" in repo,
    "explore groups get Reader-specific RuleData sessions": "fetchExploreGroup(source, config, exploreRule, title, url, ReaderSourceRuleData(source.id))" in repo,
    "detail, TOC, and chapter flows preserve source context": all(token in repo for token in ["newAnalyzeRule(root, infoUrl, source.rawJson, sharedRuleData = ruleData)", "sourceJson = source.rawJson,", "value(document, contentRule, finalUrl, source.rawJson, ruleData = ruleData)"]),
    "field extraction shares RuleData": "sharedRuleData: RuleDataInterface? = null" in repo and "newAnalyzeRule(node, pageUrl, sourceJson, seedUrl, ruleData)" in repo,
    "source JS feature is correctly identified by the adapter": 'result += "JavaScript 脚本规则"' in adapter and "含脚本规则（不执行）" not in adapter,
    "import remains permissive": "rawJson = originalRaw" in repo and "private fun validate(" not in repo,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round96 reader-context assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
