from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
reader = ROOT / 'app/src/main/java/com/toolbox/allinone/reader'
repo = (reader / 'ReaderBookSourceRepository.kt').read_text()
hub = (reader / 'ReaderHubScreen.kt').read_text()
adapter = (reader / 'ReaderLegadoBookSourceAdapter.kt').read_text()

checks = {
    'engine pool exposes the dedicated detail lookup': 'suspend fun getBookInfo(' in repo and 'it.getBookInfo(sourceId, bookUrl' in repo,
    'engine pool exposes a single-request book plus TOC load': 'suspend fun loadBook(' in repo and 'it.loadBook(sourceId, bookUrl' in repo,
    'book detail uses the same Legado AnalyzeRule runtime and source Rhino bridge': 'newAnalyzeRule(root, infoUrl, source.rawJson, sharedRuleData = ruleData)' in repo,
    'detail initialization rule runs before metadata fields': 'analyzer.getElement(initRule)' in repo and repo.index('analyzer.getElement(initRule)') < repo.index('val title = BookHelp.formatBookName'),
    'book name and author are normalized with upstream Legado helpers': 'BookHelp.formatBookName(field("name"))' in repo and 'BookHelp.formatBookAuthor(field("author"))' in repo,
    'category intro word count latest chapter cover and TOC URL are extracted': all(token in repo for token in ['field("intro").htmlFormat()', 'analyzer.getStringList(rule)', 'field("wordCount")', 'field("lastChapter")', 'field("coverUrl", asUrl = true)', 'field("tocUrl", asUrl = true)']),
    'each optional book-info field fails independently': 'onFailure { ReaderLog.w(logTag, "详情字段解析失败' in repo and '.getOrDefault("")' in repo,
    'TOC reuses the already fetched detail response when it is the same page': 'toc = page.root' in repo and 'tocFinalUrl = page.finalUrl' in repo,
    'detail and TOC share the same source rule context': 'val ruleData = page.ruleData' in repo and 'val ruleData: ReaderSourceRuleData' in repo,
    'book info and TOC are returned as one result': 'data class ReaderLoadedBook(' in repo and 'ReaderLoadedBook(page.info, result)' in repo,
    'legacy listChapters API delegates to the new unified chain': 'loadBook(sourceId, bookUrl).chapters' in repo,
    'the reader opens books through the unified book-info and TOC flow': 'bookSourceEnginePool.loadBook(' in hub and 'customReaderBookInfo = loaded.info' in hub,
    'detail view shows cover description category and metadata': all(token in hub for token in ['bookInfo?.coverUrl', 'bookInfo?.intro', 'bookInfo?.kind', 'bookInfo?.wordCount', 'bookInfo?.latestChapterTitle']),
    'book metadata enriches the local shelf entry': 'saveOnlineBookToShelf(enrichedBook)' in hub,
    'source import remains permissive and does not reject incomplete rule groups': 'Import intentionally remains permissive' in adapter and 'rawJson' in adapter,
    'reader source engine remains isolated from music runtime': 'ReaderRhinoEngine' in repo and 'ReaderRhinoEngine' in repo and 'MusicQuickJs' not in repo,
}

for label, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + '  ' + label)
print(f'{sum(checks.values())}/{len(checks)} Round119 core book-info assertions passed.')
raise SystemExit(0 if all(checks.values()) else 1)
