#!/usr/bin/env python3
"""Source-level regression assertions for the custom book-source -> chapter reader flow.

These checks protect the wiring but do not replace Android/Kotlin compilation or runtime tests.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
hub = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt").read_text(encoding="utf-8")
engine = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
library = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderLibraryRepository.kt").read_text(encoding="utf-8")
checks = [
    ("custom search results open through the source reader", "onOpen = { book -> openOnlineBook(book) }" in hub and "fun openOnlineBook(book: OnlineNovel)" in hub),
    ("custom source book metadata and table of contents are loaded through the rule engine", "bookSourceEnginePool.loadBook(" in hub and "customReaderBookInfo = loaded.info" in hub),
    ("chapter bodies are read with ruleContent and source cache", "bookSourceEnginePool.readChapter(sourceId, chapter.url, chapter.title, (book.bookUrl ?: book.textUrl))" in hub and "suspend fun readChapter(" in engine and "bookUrl: String = chapterUrl" in engine),
    ("chapter selection exposes a reader UI", "private fun CustomSourceReaderOverlay(" in hub and "章节目录" in hub and "章节正文" in hub),
    ("reader has previous/next chapter navigation", "onPreviousChapter" in hub and "onNextChapter" in hub and 'Text("上一章")' in hub and 'Text("下一章")' in hub),
    ("reading font size can be adjusted", 'Text("A−")' in hub and 'Text("A+")' in hub and "fontSizeSp = customReaderFontSize" in hub),
    ("chapter changes persist local reading progress", "repository.updateReadingPosition(" in hub and "chapterIndex = index" in hub and "progress =" in hub),
    ("saved custom books reopen through source reader instead of raw HTML viewer", "fun openShelfBook(book: ShelfBook)" in hub and 'uri?.scheme == "qfbook"' in hub and "loadCustomBook(novel)" in hub),
    ("system Back returns to contents before closing the reader", "BackHandler(enabled = customReaderBook != null)" in hub and "customReaderChapterIndex = -1" in hub),
    ("request race guards bind results to source, book URL and chapter index", "(customReaderBook?.bookUrl ?: customReaderBook?.textUrl) == (book.bookUrl ?: book.textUrl)" in hub and "customReaderChapterIndex == index" in hub),
    ("shelf repository preserves chapter index and position", "chapterIndex = if (book.chapterIndex > 0) book.chapterIndex else existing?.chapterIndex ?: 0" in library and "fun updateReadingPosition" in library),
]
failed = 0
for name, ok in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}")
    failed += not ok
print(f"{len(checks) - failed}/{len(checks)} custom-source reader regression assertions passed.")
raise SystemExit(1 if failed else 0)
