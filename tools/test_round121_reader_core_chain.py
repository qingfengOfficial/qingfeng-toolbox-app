#!/usr/bin/env python3
"""Round121 source-contract checks for the focused online book-source chain."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
reader = ROOT / "app/src/main/java/com/toolbox/allinone/reader"
repo = (reader / "ReaderBookSourceRepository.kt").read_text()
hub = (reader / "ReaderHubScreen.kt").read_text()

# Keep assertions scoped to the functions under test so unrelated references do not satisfy them.
def body(source: str, signature: str, next_signature: str) -> str:
    start = source.index(signature)
    end = source.index(next_signature, start)
    return source[start:end]

diagnostic = body(repo, "suspend fun diagnoseOnline(", "suspend fun search(")
read_chapter = body(repo, "suspend fun readChapter(", "suspend fun readBook(")
search_ui = body(hub, "suspend fun searchOnline()", "val sourceImportLauncher")

checks = {
    "online diagnosis exercises the same detail-plus-TOC API as opening a book": "loadBook(sourceId, bookUrl)" in diagnostic,
    "online diagnosis reports resolved book title and author": "在线书籍详情阶段通过" in diagnostic and "info.title" in diagnostic and "info.author" in diagnostic,
    "online diagnosis reports TOC result count independently": "在线目录阶段通过" in diagnostic and "chapters.size" in diagnostic,
    "online diagnosis proceeds to the first chapter body": "readChapter(sourceId, firstChapter.url" in diagnostic,
    "disabled sources are rejected before login/session work": read_chapter.index("if (!source.enabled)") < read_chapter.index("ensureAuthentication(source)"),
    "aggregate search timeout matches its actual 15 second budget": "withTimeoutOrNull(15_000)" in search_ui and "15 秒内返回" in search_ui,
    "aggregate timeout with no partial result is no longer mislabeled as an empty search": "书源聚合搜索等待超过 15 秒" in search_ui,
    "completed aggregate failures with no results are reported explicitly": "已完成聚合搜索，但 ${failures.get()} 个书源不可用或超时" in search_ui,
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
print(f"{sum(checks.values())}/{len(checks)} Round121 reader core-chain assertions passed.")
raise SystemExit(0 if all(checks.values()) else 1)
