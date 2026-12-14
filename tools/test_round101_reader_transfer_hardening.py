#!/usr/bin/env python3
"""Round101 source safeguards for per-book Reader sessions and resumable IP roaming."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
reader = ROOT / "app/src/main/java/com/toolbox/allinone/reader"
repo = (reader / "ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
rhino = (reader / "ReaderRhinoEngine.kt").read_text(encoding="utf-8")
screen = (reader / "ReaderScreen.kt").read_text(encoding="utf-8")
store = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/QfResumableTransferStore.kt").read_text(encoding="utf-8")
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt").read_text(encoding="utf-8")

append = store.split("fun appendChunk(", 1)[1].split("fun commit(", 1)[0]
commit = store.split("fun commit(", 1)[1].split("fun progress(", 1)[0]
checks = {
    # Reader per-book state
    "Reader stores source fallback separately from book variables": "sourceSessionStore = ConcurrentHashMap<String, Any>()" in rhino and "bookSessionStores = LinkedHashMap<String, ConcurrentHashMap<String, Any>>" in rhino,
    "book sessions have a bounded LRU count": "MAX_BOOK_SESSIONS = 8" in rhino and "trimBookSessionsLocked()" in rhino,
    "new searches clear transient source variables but preserve cookies": "fun clearSourceSession()" in rhino and "if (!key.startsWith(COOKIE_SESSION_PREFIX)) sourceSessionStore.remove(key)" in rhino,
    "search rows are isolated before canonical URL is known": "provisionalBookSessionKey(source.id, query, nodeIndex)" in repo and "rekeyActiveBookSession(bookSessionKey(source.id, normalizedBookUrl))" in repo,
    "explore rows are isolated and bad rows are skipped": "provisionalBookSessionKey(source.id, \"explore:$title:$url\", nodeIndex)" in repo and "发现书目节点跳过" in repo,
    "canonical book identity normalizes scheme/host/default port": "uri.scheme?.lowercase(Locale.ROOT)" in repo and "uri.host?.lowercase(Locale.ROOT)" in repo and "defaultPort" in repo,
    "canonical book identity retains query identifiers": "uri.rawQuery?.let { append('?').append(it) }" in repo,
    "detail, TOC, and chapter stages activate the same canonical book session": (
        "activateBookSession(bookSessionKey(source.id, infoUrl))" in repo
        and repo.count("activateBookSession(bookSessionKey(source.id, bookUrl))") >= 2
        and "val page = fetchBookInfoPage(source, bookUrl" in repo
    ),
    "Reader chapter open and prefetch pass parent book URL": "readChapter(sourceId, toc[storedIndex].url, toc[storedIndex].title, bookUrl)" in screen and screen.count("uri.getQueryParameter(\"bookUrl\")") >= 2,
    "Reader explore and TOC cancellation is not swallowed": repo.count("catch (cancelled: kotlinx.coroutines.CancellationException)") >= 4,
    "reader state and runtime remain separate from music QuickJS": "com.whl.quickjs" not in rhino and "LxJsEngine" not in repo,
    # LAN transfer roam and race hardening
    "resumable identity matches certificate and stable client ID": "it.spec.peerCertificate == peerCertificate && it.spec.clientTransferId == clientTransferId" in store,
    "IP rebinding requires the previous transfer token": "private fun canRebindPeerAddress" in store and "MessageDigest.isEqual(" in store and "resumeToken.toByteArray" in store,
    "peer IP changes only after rebind proof passes": store.index("if (!canRebindPeerAddress(existing, peerIp, resumeToken))") < store.index("existing.spec.peerIp = peerIp"),
    "sender identity is certificate-bound rather than IP-bound": "normalizeCertificateFingerprint(peer.fingerprint)" in service and "peer.address" not in service.split("private fun senderResumeIdentity", 1)[1].split("private class ResumeRetryException", 1)[0],
    "expired sender ID cannot leak an old migration token into a new transfer": "if (reusable != null)" in service and "} else null" in service,
    "server rejects expired checkpoints before rebinding": "ensureNotExpired(existing)" in store and "pruneExpired()" in store.split("fun findExistingPrepared(", 1)[1].split("fun appendChunk(", 1)[0],
    "sender forwards previous token in resume prepare": 'identity.resumeToken?.let { put("resumeToken", it) }' in service,
    "sender persists newly issued token before data chunks": service.index('putString(identity.preferenceKey, "${identity.clientTransferId}|${System.currentTimeMillis()}|$token")') < service.index('httpBinaryPost(peer, path, chunk, resumeToken = token)'),
    "server checks old token before approving peer migration": "request.optString(\"resumeToken\").takeIf { it.isNotBlank() }" in service,
    "chunks recheck authorization after acquiring entry lock": "if (!authorized(entry, token, peerIp, peerCertificate)) throw IOException(\"Invalid resume authorization\")" in append,
    "commit rechecks authorization after acquiring entry lock": "if (!authorized(entry, token, peerIp, peerCertificate)) throw IOException(\"Invalid resume authorization\")" in commit,
    "chunk authorization still binds token current IP and certificate": "return tokenMatches && entry.spec.peerIp == peerIp && entry.spec.peerCertificate == peerCertificate" in store,
    "authorization queries synchronize with peer address migration": "return entry.lock.withLock { authorized(entry, token, peerIp, peerCertificate) }" in store,
    "prepare revalidates map membership after waiting on the entry lock": "if (entries[existing.id] !== existing)" in store and store.count("if (entries[existing.id] !== existing)") >= 2,
    "receiver storage IOException is retryable rather than a malformed-client 400": "error is IOException -> 500" in service and "status >= 500" in service.split("private suspend fun sendResumableOne", 1)[1].split("private fun", 1)[0],
    "resume migration retains mTLS gate and does not add plaintext fallback": "resumePeerIdentity(socket) ?: run" in service and "requires verified mTLS" in service and "http://" not in service.split("private suspend fun sendResumableOne", 1)[1].split("private fun", 1)[0],
}
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'} {name}")
failed = [name for name, ok in checks.items() if not ok]
print(f"{len(checks)-len(failed)}/{len(checks)} Round101 focused assertions passed")
raise SystemExit(1 if failed else 0)
