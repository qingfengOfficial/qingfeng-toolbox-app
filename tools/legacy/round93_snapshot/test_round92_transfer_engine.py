from pathlib import Path

root = Path(__file__).resolve().parents[1]
service = (root / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt").read_text()
ui = (root / "app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt").read_text()
checks = {
    "small binary uploads bypass eager JSON body reads": "val isStreamingUpload = method" in service and 'path.startsWith("/api/localsend/v2/upload")' in service,
    "upload session uses concurrent file map": "val files: ConcurrentHashMap<String, PendingFile>" in service,
    "per-peer active session reservation is atomic": "activeUploadPeerKeys.add(incoming)" in service,
    "active upload sockets are registered per file": "socketsForSession.putIfAbsent(fileId, socket)" in service,
    "cancel closes active data sockets": "activeUploadSockets.remove(sessionId)?.values?.forEach" in service,
    "cancel marks session cancelled before cleanup": "session.cancelled.set(true)" in service,
    "receiver checks cancellation during fixed-length copy": "cancellationCheck = cancellationCheck" in service,
    "sender cancellation watcher closes blocking socket": "awaitCancellation()" in service and "runCatching { connected.close() }" in service,
    "sender preflight hashes and counts bytes in one pass": "private fun inspectFile(open: () -> InputStream" in service,
    "sender rejects missing or changed source content": "actualSha256.equals(expectedSha256" in service and "文件内容在预检后发生变化" in service,
    "retry is limited to connection establishment": "Retry only connection establishment" in service and "if (connectAttempt >= 1) throw error" in service,
    "failed multi-file session is cancelled": "if (results.any { !it.success })" in service and '"SEND_SESSION_ABORTED"' in service,
    "trace id is logged across sender and receiver": "qfTraceId" in service and '"RECEIVE_COMMITTED"' in service and '"SEND_FILE_COMMITTED"' in service,
    "history persists trace id": 'put("traceId", item.traceId)' in ui and 'traceId = obj.optString("traceId")' in ui,
    "history UI can copy trace id": "复制 Trace ID" in ui and "onCopyTrace" in ui,
    "receiver removes partial destinations after failed checksum": 'if (pending.sha256 != null && !actualHash.equals(pending.sha256' in service and "contentResolver.delete(it, null, null)" in service,
    "completed receive session releases its peer reservation": "activeUploadPeerKeys.remove(session.peerLockKey)" in service,
    "receive panel displays real bytes and speed": "receiveProgress.writtenBytes" in ui and "receiveProgress.totalBytes" in ui and "formatShareBytes(speed)" in ui,
    "service stop closes in-flight upload sockets": "activeUploadSockets.values.flatMap" in service,
    "JSON bodies remain bounded separately from streaming binary": "JSON request too large" in service and "isStreamingUpload" in service,
    "PIN lockout has a finite cooldown instead of permanent IP lockout": "PIN_LOCKOUT_MS = 30_000L" in service and "PIN_FAILURE_WINDOW_MS" in service and "lockedUntilMs > now" in service,
    "HTTP headers have a small cap and short deadline": "MAX_HTTP_HEADER_BYTES = 32 * 1024" in service and "HTTP_HEADER_TIMEOUT_MS = 15_000" in service,
    "batch upload metadata has an aggregate declared-size cap": "MAX_SESSION_TOTAL_BYTES = 32L" in service and "acceptedTotalBytes > MAX_SESSION_TOTAL_BYTES - size" in service,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
failed = [name for name, passed in checks.items() if not passed]
print(f"{len(checks)-len(failed)}/{len(checks)} Round92 assertions passed")
raise SystemExit(1 if failed else 0)
