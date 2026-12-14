#!/usr/bin/env python3
"""Static contract tests for the Legado-backed source runtime refactor."""
from pathlib import Path
root = Path(__file__).resolve().parents[1]
reader = root / "app/src/main/java/com/toolbox/allinone/reader"
adapter = (reader / "ReaderLegadoBookSourceAdapter.kt").read_text(encoding="utf-8")
repo = (reader / "ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
rhino = (reader / "ReaderRhinoEngine.kt").read_text(encoding="utf-8")
source_analyzer = (root / "app/src/main/java/io/legado/app/utils/SourceAnalyzer.kt").read_text(encoding="utf-8")
checks = {
    "upstream BookSource parser is the normalization entry": "BookSource.fromJson(rawJson)" in adapter,
    "old Legado field mapping is reused": all(x in source_analyzer for x in ["ruleSearchUrl", "ruleSearchList", "ruleFindUrl", "ruleChapterList", "ruleBookContent"]),
    "runtime view preserves raw unknown fields by copying the JSON": "JSONObject(raw.toString()).apply" in adapter,
    "runtime view normalizes all five upstream rule groups": all(f'put("{field}"' in adapter for field in ["ruleSearch", "ruleExplore", "ruleBookInfo", "ruleToc", "ruleContent"]),
    "source import still persists original JSON": "rawJson = originalRaw" in repo,
    "search uses normalized BookSource runtime config": "val config = runtimeConfig(source)" in repo.split("suspend fun search(sourceId: String, query: String): List<OnlineNovel> = withContext", 1)[1].split("suspend fun explore", 1)[0],
    "explore accepts old categorized URLs and JS-returned data": all(x in repo for x in ["parseExploreEntries(exploreRaw", 'item.indexOf("::")', "readerRhinoEngine.applyJsRule", 'evaluated.split(Regex("(?:\\\\r?\\\\n|&&)+"))']),
    "explore parser also accepts JSON arrays and objects": "jsonValue is JSONArray" in repo and "jsonValue is JSONObject" in repo,
    "TOC chapter and whole-book stages normalize the source": repo.count("val config = runtimeConfig(source)") >= 5,
    "dynamic header rules use Reader Rhino": "readerRhinoEngine.applyJsRule(" in repo.split("private fun headers(config: JSONObject)", 1)[1].split("private fun fetch", 1)[0],
    "AnalyzeRule remains injected with Reader Rhino and ajax bridge": "scriptEvaluator = readerRhinoEngine" in repo and "ajaxOverride = readerRhinoEngine::ajax" in repo,
    "Reader Rhino AJAX retains private-network and redirect safeguards": "isAllowedReaderUrl(current)" in rhino and "MAX_REDIRECTS" in rhino and "isNonPublicAddress(address)" in rhino,
    "music QuickJS stays outside source runtime": "com.whl.quickjs" not in repo and "LxJsEngine" not in repo,
    "no direct URL encryption/migration was introduced": "AES/GCM" not in repo and "encryptDownloadUrl" not in repo and "migrateDownloadUrl" not in repo,
}
for name, ok in checks.items():
    print(f"{'PASS' if ok else 'FAIL'}  {name}")
print(f"{sum(checks.values())}/{len(checks)} Round109 book-source refactor assertions passed")
raise SystemExit(0 if all(checks.values()) else 1)
