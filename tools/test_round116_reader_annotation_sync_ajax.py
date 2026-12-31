from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
store = (ROOT / 'app/src/main/java/com/toolbox/allinone/reader/ReaderAnnotationStore.kt').read_text()
rhino = (ROOT / 'app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt').read_text()
cookies = (ROOT / 'app/src/main/java/com/toolbox/allinone/reader/ReaderPersistentCookieStore.kt').read_text()
surface = (ROOT / 'app/src/main/java/com/toolbox/allinone/reader/ReaderPaginatedSurface.kt').read_text()
checks = {
    'bounded 8 MiB annotation import': 'MAX_IMPORT_CHARS = 8 * 1024 * 1024' in store,
    'annotation import format validation': 'qf-reader-annotations-v1' in store and '不支持的批注文件格式' in store,
    'annotation tombstone persisted': '.put("deletedAt", record.deletedAt ?: JSONObject.NULL)' in store,
    'annotation update timestamp': 'updatedAt = System.currentTimeMillis()' in store,
    'merge newest edit wins': 'candidate.updatedAt > current.updatedAt' in store,
    'delete tombstone wins tie': 'candidate.deletedAt != null && current.deletedAt == null' in store,
    'legacy local annotation fields remain readable': 'item.optInt("chapter", 0)' in store and 'item.optInt("start", -1)' in store,
    'reader-only JS options object bridge': 'fun ajax(url: String, options: Any?): String? = engine.ajax(url, options)' in rhino,
    'POST dynamic request support': 'connection.requestMethod = currentMethod' in rhino and 'currentMethod == "POST"' in rhino and 'currentBody' in rhino,
    'custom request headers': 'options.headers.forEach' in rhino,
    'redirects manually processed': 'connection.instanceFollowRedirects = false' in rhino and 'connection.getHeaderField("Location")' in rhino,
    'redirect Set-Cookie captured with Expires-aware cookie parser': 'cookieStore?.receiveResponse(current.toURI(), connection.headerFields)' in rhino and 'fun receiveResponse(uri: URI?' in cookies and 'ReaderCookieExpiry.maxAgeFromExpires(header)' in cookies,
    'source-scoped persistent cookie jar': 'ReaderPersistentCookieStore' in cookies and 'storageKey = "source_${sha256(sourceId)}"' in cookies,
    'request body bounded': 'MAX_AJAX_REQUEST_BYTES = 256 * 1024' in rhino,
    'response body bounded': 'MAX_AJAX_RESPONSE_BYTES = 4 * 1024 * 1024' in rhino,
    'unsafe request headers rejected': 'proxy-authorization' in rhino and 'content-length' in rhino,
    'selection handles have pointer drag hit testing': 'selectionHandlePoint' in surface and 'awaitFirstDown' in surface and 'drag(down.id)' in surface,
    'selection handles map pointer back to UTF-16 chapter offsets': 'element.chapterPosition + bestIndex' in surface and ('latestOnSelectionRangeChange.value?.invoke(updated)' in surface or 'onSelectionRangeChange(updated)' in surface),
    'annotation import/sync is exposed in reader UI': '导入/同步' in surface and 'importAndMergeJson' in surface,
    'redirect does not forward credentials cross-host': 'sameOriginHost' in rhino and 'Authorization' in rhino,
    'cookie expiry and explicit deletion are processed': 'expiresAt' in cookies and 'cookie.hasExpired()' in cookies and 'entries.removeAll { sameCookie(it.cookie, normalized) }' in cookies,
    'cookie contents encrypted at rest': 'AES/GCM/NoPadding' in cookies and 'AndroidKeyStore' in cookies and 'updateAAD(sourceId.toByteArray' in cookies,
    'music QuickJS not referenced': 'com.toolbox.allinone.music' not in rhino and 'quickjs' not in rhino.lower(),
}
for label, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ' ' + label)
assert all(checks.values()), [k for k,v in checks.items() if not v]
print(f'{len(checks)}/{len(checks)} checks passed')
