#!/usr/bin/env python3
"""Static checks for Reader-only Legado java.put/get continuity across rule stages."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
iface = (ROOT / "app/src/main/java/io/legado/app/model/analyzeRule/RuleScriptEvaluator.kt").read_text(encoding="utf-8")
analyze = (ROOT / "app/src/main/java/io/legado/app/model/analyzeRule/AnalyzeRule.kt").read_text(encoding="utf-8")
url = (ROOT / "app/src/main/java/io/legado/app/model/analyzeRule/AnalyzeUrl.kt").read_text(encoding="utf-8")
engine = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt").read_text(encoding="utf-8")
repo = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
screen = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt").read_text(encoding="utf-8")
checks = {
    "evaluator session hooks are optional for non-Reader callers": "fun putSessionValue(key: String, value: String?) = Unit" in iface and "fun getSessionValue(key: String): String? = null" in iface,
    "AnalyzeRule java.put persists to injected Reader session": "scriptEvaluator?.putSessionValue(key, value)" in analyze,
    "AnalyzeRule java.get falls back to injected Reader session": "scriptEvaluator?.getSessionValue(key)" in analyze,
    "AnalyzeUrl java.put/get use the same bridge": "scriptEvaluator?.putSessionValue(key, value)" in url and "scriptEvaluator?.getSessionValue(key)" in url,
    "Reader Rhino bounds value size and total session entries": "override fun putSessionValue(key: String, value: String?)" in engine and all(token in engine for token in ["MAX_SESSION_VALUE_CHARS", "MAX_SESSION_ENTRIES", "MAX_SESSION_KEY_CHARS"]),
    "Reader CookieStore retains a source-specific namespace": "class ReaderSourceRuleData" in repo and '"qf-reader-source:$sourceId"' in repo,
    "Reader per-book JS sessions use canonical book URL keys": "private fun bookSessionKey(sourceId: String, bookUrl: String)" in repo and "canonicalBookIdentity(bookUrl)" in repo,
    "book session canonicalization preserves query and removes fragments": "uri.rawQuery" in repo and "uri.rawFragment" not in repo.split("private fun canonicalBookIdentity", 1)[1].split("private fun provisionalBookSessionKey", 1)[0],
    "chapter open and prefetch carry the parent book URL": "readChapter(sourceId, toc[storedIndex].url, toc[storedIndex].title, bookUrl)" in screen and screen.count('uri.getQueryParameter("bookUrl")') >= 2,
    "search, explore, TOC, chapter and book readers use Reader RuleData": repo.count("ReaderSourceRuleData(source.id)") >= 4,
    "music runtime remains absent from Reader session bridge": "com.whl.quickjs" not in engine and "LxJsEngine" not in repo,
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round100 cross-stage session assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
