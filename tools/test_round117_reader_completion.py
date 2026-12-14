from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
read = ROOT / 'app/src/main/java/com/toolbox/allinone/reader'
screen = (read / 'ReaderScreen.kt').read_text()
page = (read / 'ReaderPaginatedSurface.kt').read_text()
curl = (read / 'ReaderIosCurlPaginatedSurface.kt').read_text()
store = (read / 'ReaderAnnotationStore.kt').read_text()
selection = (read / 'ReaderCrossChapterSelection.kt').read_text()
cookies = (read / 'ReaderPersistentCookieStore.kt').read_text()
login = (read / 'ReaderSourceLogin.kt').read_text()
engine = (read / 'ReaderBookSourceRepository.kt').read_text()
rhino = (read / 'ReaderRhinoEngine.kt').read_text()
hub = (read / 'ReaderHubScreen.kt').read_text()
visual = (read / 'ReaderVisualRuleEditor.kt').read_text()
checks = {
    'cross chapter endpoint model uses chapter index and UTF-16 offset': 'data class ReaderTextAnchor' in selection and 'charOffset: Int' in selection,
    'selection exposes ordered cross chapter range': 'val start: ReaderTextAnchor' in selection and 'val end: ReaderTextAnchor' in selection and 'isCrossChapter' in selection,
    'selection projects ranges into each chapter': 'fun localRange(chapterIndex: Int, chapterLength: Int)' in selection,
    'selected quote can be rebuilt from cached chapters': 'fun selectedText(' in selection and 'chapterText(chapter)' in selection,
    'reader caches a bounded number of chapter texts': 'chapterTextCache' in screen and 'takeLast(64)' in screen,
    'long press creates a two endpoint selection': 'selectionAnchorChapterIndex = activeRemoteChapterIndex' in screen and 'ReaderCrossChapterSelection(' in screen,
    'drag selection advances into adjacent chapters': 'selectionEdgeForward = forward' in screen and 'preserveSelection = true' in screen,
    'all reader display modes receive the cross chapter selection': 'crossChapterSelection = crossChapterSelection' in screen and 'selectedTextOverride' in screen and 'crossChapterSelection = crossChapterSelection' in curl,
    'cross chapter selected text uses the named lambda parameter': 'selectedText(selection, chapterText = { chapterTextCache[it] })' in screen,
    'only actual cross chapter boundary pages render endpoint handles': 'crossChapterSelection.start.chapterIndex' in page and 'crossChapterSelection.end.chapterIndex' in page,
    'cross chapter annotations persist endpoint chapter and offset': 'endChapterIndex' in store and 'endChapterOffset' in store,
    'annotation queries include every chapter in annotation span': 'chapterIndex in it.chapterIndex..it.endChapterIndex' in store,
    'cross chapter note is saved as one anchored record': 'fun addCrossChapter(' in store and 'ReaderAnnotationStore.addCrossChapter' in page,
    'old single chapter annotation JSON remains readable': 'item.optInt("chapter", 0)' in store and 'item.optInt("start", -1)' in store,
    'annotation import retains conflict and deletion tombstone merge': 'candidate.updatedAt > current.updatedAt' in store and 'candidate.deletedAt != null' in store,
    'new annotation exports are bound to a book and reject mismatches': '.put("bookId", storageKey(bookKey))' in store and 'exportedBookId != storageKey(bookKey)' in store,
    'annotation import bounds chapter spans to the selection cache window': 'endChapter - chapter > 63' in store and 'endChapterIndex - startChapterIndex > 63' in store,
    'system selectable Android TextView is available from reader toolbar': 'TextView(viewContext)' in page and 'textIsSelectable = true' in page and '系统选择' in page,
    'system selection panel follows the selected reader theme': 'colorScheme.onSurface.toArgb()' in page and 'setTextColor(platformTextColor)' in page,
    'cookie store is persisted by per source digest': 'source_${sha256(sourceId)}' in cookies and 'getSharedPreferences' in cookies,
    'cookie metadata includes host-only secure path and expiry': 'hostOnly' in cookies and 'secure' in cookies and 'path' in cookies and 'expiresAt' in cookies,
    'Expires-only Cookie headers are normalized to Max-Age': 'fun receiveResponse(uri: URI?' in cookies and 'ReaderCookieExpiry.maxAgeFromExpires(header)' in cookies and (read / 'ReaderCookieExpiry.kt').exists(),
    'cookie contents encrypted with Android Keystore AES GCM': 'AES/GCM/NoPadding' in cookies and 'AndroidKeyStore' in cookies,
    'cookie encryption is bound to source ID': 'updateAAD(sourceId.toByteArray' in cookies,
    'login credential encryption is also bound to source ID': 'encrypt(payload.toByteArray(Charsets.UTF_8), sourceId)' in cookies and 'decrypt(bytes, sourceId)' in cookies and 'cipher.updateAAD(sourceId.toByteArray(Charsets.UTF_8))' in cookies,
    'login parser handles Legado login UI fields': 'enum class Type { TEXT, PASSWORD, SELECT, TOGGLE, BUTTON }' in login,
    'login engine supports loginUrl loginJs and loginCheckJs': 'loginJs' in engine and 'loginCheckJs' in engine and 'executeLoginScript' in engine,
    'credentials saved only with explicit opt in and encryption': 'if (success && rememberCredentials) credentialStore.save' in engine and 'AES/GCM/NoPadding' in cookies,
    'login UI is user accessible in source manager': '书源登录' in hub and 'onLogin(source)' in hub,
    'saved login credentials can be explicitly cleared': 'fun forgetCredentials(sourceId: String)' in engine and '清除保存凭据' in hub,
    'visual rule editor covers search toc content explore and login': all(term in visual for term in ['ruleSearch','ruleBookInfo','ruleToc','ruleContent','ruleExplore','loginCheckJs']),
    'visual rule editor wired to advanced raw JSON mode': 'ReaderVisualRuleEditor(' in hub and '高级 JSON' in hub,
    'online diagnosis executes search directory and chapter stages': 'suspend fun diagnoseOnline' in engine and 'search(sourceId, "测试")' in engine and 'listChapters(sourceId, bookUrl)' in engine and 'readChapter(sourceId, firstChapter.url' in engine,
    'online diagnostic status is distinguishable from static': 'online = true' in engine and 'if (report.online)' in hub,
    'Rhino dynamic Ajax shares the source persistent CookieStore': 'ReaderRhinoEngine(cookieStore)' in engine and 'cookieStore?.receiveResponse(current.toURI(), connection.headerFields)' in rhino and 'cookieStore.receiveResponse(currentUrl.toURI(), connection.headerFields)' in engine,
    'Ajax follows POST redirect semantics and cross host credential isolation': 'currentMethod = "GET"' in rhino and 'sameOriginHost' in rhino and 'Authorization' in rhino,
    'music QuickJS and video files remain outside modified reader feature set': 'quickjs' not in rhino.lower() and 'com.toolbox.allinone.music' not in rhino,
    'Gradle wrapper mirror remains original': 'https\\://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip' in (ROOT / 'gradle/wrapper/gradle-wrapper.properties').read_text(),
}
for name, passed in checks.items():
    print(('PASS' if passed else 'FAIL') + ' ' + name)
assert all(checks.values()), [name for name, passed in checks.items() if not passed]
print(f'{len(checks)}/{len(checks)} Round117 source-contract assertions passed')
