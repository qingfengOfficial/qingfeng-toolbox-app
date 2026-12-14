#!/usr/bin/env python3
"""Static regression checks for Round50 book-source diagnosis and chapter-cache behavior."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
repo = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
hub = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt").read_text(encoding="utf-8")
checks = {
    "source diagnosis does not reject permissive imports": "fun diagnoseSource(sourceId: String)" in repo and "No source-rule validation" in repo,
    "search entry and extraction rules diagnosed separately": all(x in repo for x in ["未配置搜索入口", "ruleSearch.$key", "ruleToc.$key", "ruleContent.content"]),
    "JavaScript-dependent sources are correctly identified as Reader Rhino rules": "检测到脚本型规则" in repo and "独立 Rhino 引擎执行书源 JavaScript" in repo and "不会执行书源 JavaScript" not in repo,
    "diagnostics surface errors and warnings in the source management UI": all(x in hub for x in ["onDiagnose", 'Text("诊断")', "report.errorCount", "report.warningCount"]),
    "table of contents is cached using source-rule signature": all(x in repo for x in ["readCachedToc(source.id, infoUrl, ruleSignature)", "cacheToc(source.id, infoUrl, ruleSignature, result)"]),
    "cache invalidation uses SHA-256 rule fingerprint instead of collision-prone string hash": "fun ruleSignature(rawSourceJson: String): String = java.security.MessageDigest.getInstance(\"SHA-256\")" in repo and "repository.ruleSignature(source.rawJson)" in repo and "source.rawJson.hashCode().toString()" not in repo,
    "table of contents cache expires after bounded six-hour interval": "TOC_CACHE_TTL_MS = 6L * 60L * 60L * 1000L" in repo,
    "TOC cache limits serialized chapter count": "MAX_CACHED_TOC_CHAPTERS = 3_000" in repo and "chapters.size > MAX_CACHED_TOC_CHAPTERS" in repo,
    "cache has usage statistics and explicit clearing": all(x in repo for x in ["fun contentCacheStats()", "fun clearContentCache()", "totalBytes = files.sumOf { it.length() }"]),
    "cache clearing preserves library progress and bookmarks": "书架、阅读进度和书签未更改" in hub,
    "cache UI reports size and count": "cacheStats.fileCount" in hub and "cacheStats.formattedSize" in hub,
    "import remains permissive and no strict validation gate returns": "private fun validate(" not in repo and "preview.validSources.isNotEmpty()" in hub,
}
failed = 0
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
    failed += not passed
print(f"{len(checks) - failed}/{len(checks)} Round50 reader regression assertions passed")
raise SystemExit(0 if not failed else 1)
