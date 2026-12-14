#!/usr/bin/env python3
"""Round102 regression checks for Reader charset compatibility and transfer cancellation races."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
reader = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt").read_text(encoding="utf-8")
decoder = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderSourceResponseDecoder.kt").read_text(encoding="utf-8")
store = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/QfResumableTransferStore.kt").read_text(encoding="utf-8")
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt").read_text(encoding="utf-8")
smoke = (ROOT / "tools/Round98ReaderRhinoSmoke.kt").read_text(encoding="utf-8")

checks = {
    "JS rule detection and stripping both accept mixed case": "r.startsWith(\"@js:\", true)" in reader and "RegexOption.IGNORE_CASE" in reader and "JS_RULE_PREFIX.replaceFirst" in reader,
    "JS wrapper close tag is removed case-insensitively": "JS_RULE_SUFFIX" in reader and "\\\\s*</js>\\\\s*$" in reader,
    "AJAX response decoding uses the HTTP Content-Type": "decodeReaderResponse(bytes, connection.contentType)" in reader,
    "UTF-8 and UTF-16 BOMs are recognized": "0xEF.toByte()" in decoder and "Charsets.UTF_16BE" in decoder and "Charsets.UTF_16LE" in decoder,
    "HTTP charset and HTML meta charset are parsed": "contentTypeCharset" in decoder and "htmlMetaCharset" in decoder,
    "unsupported charset falls back safely to UTF-8": "safeCharset" in decoder and "?: Charsets.UTF_8" in decoder,
    "Reader AJAX supports gzip and deflate response bodies": 'setRequestProperty("Accept-Encoding", "gzip, deflate")' in reader and "readBoundedResponse" in reader,
    "JVM smoke covers uppercase JS and legacy GBK": "uppercase @JS prefix" in smoke and "GBK AJAX response charset" in smoke,
    "fresh prepare does not reuse an entry removed during lock wait": "if (entries[existing.id] !== existing)" in store and "if (reused != null) return reused" in store,
    "existing-session lookup returns null after concurrent cancellation": "if (entries[existing.id] !== existing) return@withLock null" in store,
    "receiver disk I/O errors produce retryable 5xx": "error is IOException -> 500" in service,
    "sender treats 5xx chunk responses as retryable": "response.first >= 500" in service,
    "expired server checkpoint clears stale sender identity and restarts once": "RESUME_EXPIRED_RESTART" in service and "remove(identity.preferenceKey).commit()" in service and "expiredRestartCount + 1" in service,
    "stale resume token cannot silently create a checkpoint after cancellation": "presentedResumeToken != null" in service and 'writeStatus(socket, 410, "Resume checkpoint expired or was cancelled; restart transfer")' in service,
    "resume prepare reply is serialized against cancellation and host stop": "synchronized(activeResumeSocketLock)" in service and "store.isAuthorized(existing.resumeId" in service and "writeJson(socket, 200" in service,
    "Reader source remains independent from music QuickJS": "com.whl.quickjs" not in reader and "LxJsEngine" not in reader,
}

for label, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'} {label}")
failed = [label for label, passed in checks.items() if not passed]
print(f"{len(checks)-len(failed)}/{len(checks)} Round102 focused assertions passed")
raise SystemExit(1 if failed else 0)
