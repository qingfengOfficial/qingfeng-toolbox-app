#!/usr/bin/env python3
"""Static source regression checks for Qingfeng resumable upload v1.

These assertions verify wiring and guardrails; they do not replace Kotlin compilation or
real-device interruption/restart tests.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
service_path = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt"
store_path = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/QfResumableTransferStore.kt"
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt"
service = service_path.read_text(encoding="utf-8")
store = store_path.read_text(encoding="utf-8")
ui = ui_path.read_text(encoding="utf-8")
checks = {
    "capability endpoint is mTLS-only": 'method == "GET" && path == "/api/qf/v1/capabilities"' in service and 'resumePeerIdentity(socket) == null' in service,
    "capability explicitly advertises resumable v1": 'put("qfResumableUploadV1", true)' in service,
    "resumable sender is enabled only for HTTPS peers": 'peer.protocol.equals("https", ignoreCase = true)' in service and 'httpJsonGet(peer, "/api/qf/v1/capabilities")' in service,
    "non-supporting peers fall through to unchanged LocalSend prepare-upload": 'val prepPath = "/api/localsend/v2/prepare-upload"' in service,
    "resume prepare is a separate QF endpoint": 'path == "/api/qf/v1/resume/prepare"' in service,
    "resume chunk is a separate raw streaming endpoint": 'path.startsWith("/api/qf/v1/resume/chunk")' in service and 'path.startsWith("/api/qf/v1/resume/chunk")' in service,
    "chunk size is capped at 4 MiB": 'const val MAX_CHUNK_BYTES = 4 * 1024 * 1024' in store,
    "chunk requests require exact Content-Length": 'contentLength == null || contentLength !in 1..QfResumableTransferStore.MAX_CHUNK_BYTES.toLong()' in service,
    "only exact next offset is accepted": 'if (offset != entry.offset) throw ResumeOffsetException(entry.offset)' in store,
    "interrupted chunk body rolls back and uses a retryable 408 response": 'IncompleteChunkBodyException' in store and 'writeStatus(socket, 408' in service and 'SocketTimeoutException' in service,
    "chunk writes are bounded streaming writes": 'val buffer = ByteArray(128 * 1024)' in store and 'while (remaining > 0L)' in store,
    "chunk data is fsynced before metadata checkpoint": 'file.channel.force(true)' in store and 'persist(entry)' in store,
    "metadata is atomically replaced": 'StandardCopyOption.ATOMIC_MOVE' in store and 'StandardCopyOption.REPLACE_EXISTING' in store,
    "checkpoint metadata lives in Android no-backup internal storage": 'metadataDir = File(context.applicationContext.noBackupFilesDir, "qf_resume_v1")' in store,
    "partial payload remains in app-scoped storage": 'partialDir = File(root, ".qf-resume")' in store,
    "restart recovery truncates unacknowledged tail": 'if (part.length() > entry.offset)' in store and 'setLength(entry.offset)' in store,
    "crash after final rename reconciles completed marker": 'recoverableFinal' in store and 'entry.completed = true' in store,
    "commit checks exact size and final SHA-256": 'entry.offset != entry.spec.size' in store and 'Final SHA-256 mismatch' in store,
    "previously committed file is re-hashed before idempotent receipt": 'Committed file is unavailable or no longer matches its SHA-256' in store,
    "published files are moved without replace-existing semantics": 'Files.move(part.toPath(), destination.toPath())' in store and 'part.renameTo(destination)' not in store and 'FileAlreadyExistsException' in store,
    "filename collisions are retried without overwriting user files": 'var attempt = 0' in store and 'attempt < 16' in store and 'uniqueName(entry.spec.name, entry.spec.relativePath)' in store,
    "commit publishes to sanitized relative path": 'safeReceiveParent(entry.spec.relativePath)' in store and 'safeName(entry.finalName' in store,
    "path traversal and private checkpoint folder are excluded": 'it != ".."' in store and '!it.equals(".qf-resume", ignoreCase = true)' in store,
    "session quotas are enforced": 'MAX_SESSIONS = 32' in store and 'MAX_SESSIONS_PER_PEER = 4' in store and 'MAX_TOTAL_RESERVED_BYTES' in store,
    "retained completed markers are bounded": 'MAX_RETAINED_MARKERS = 128' in store,
    "resume state expires after 24 hours": 'TTL_MS = 24L * 60L * 60L * 1000L' in store,
    "periodic expiry cleanup is started with host": 'resumeCleanupJob = scope.launch' in service and 'resumableTransferStore.pruneExpired()' in service,
    "sender persists client transfer ID across process restarts": 'qf_resume_sender_v1' in service and 'prefs.edit().putString(key' in service,
    "sender refreshes the stable transfer ID lease and retains the previous resume token": 'prefs.edit().putString(key, "$transferId|$now|${resumeToken.orEmpty()}").commit()' in service and 'identity.resumeToken?.let { put("resumeToken", it) }' in service,
    "lost chunk ACK re-queries authoritative server offset": 'val preparedResponse = httpJsonPost(' in service and '"/api/qf/v1/resume/prepare"' in service and 'committedOffset' in service,
    "prepare retries only transient server statuses, not user rejection": 'status == 408 || status == 425 || status == 429 || status >= 500' in service and 'ResumeFatalException("接收端拒绝断点续传准备' in service,
    "chunk retries distinguish transient statuses from fatal auth errors": 'response.first == 408 || response.first == 409 || response.first == 425 || response.first == 429' in service,
    "commit treats denied/expired sessions as fatal and checksum mismatch as fatal": 'committed.first == 400 || committed.first == 403 || committed.first == 410' in service and 'committed.first == 422' in service,
    "sender hashes skipped prefix and uploaded chunks": 'digest.update(skipBuffer, 0, read)' in service and 'digest.update(chunk)' in service,
    "sender cancels on source mutation": 'ResumeFatalException("源文件在断点续传期间发生变化' in service and '/api/qf/v1/resume/cancel?resumeId=' in service,
    "fatal resume errors revoke the receiver checkpoint": 'if (error is ResumeFatalException)' in service and 'NonCancellable + Dispatchers.IO' in service and 'resumeToken = token' in service,
    "resume token is sent in a dedicated header, not a URL query": 'private const val HEADER_RESUME_TOKEN = "x-qf-resume-token"' in service and 'headers[HEADER_RESUME_TOKEN]' in service and 'resumeToken = token' in service and '/api/qf/v1/resume/cancel?resumeId=${URLEncoder.encode(resumeId, "UTF-8")}&token=' not in service and '/api/qf/v1/resume/chunk?resumeId=${URLEncoder.encode(resumeId, "UTF-8")}&token=' not in service,
    "chunk endpoint binds ID and offset in path while keeping token out of query": '"/api/qf/v1/resume/chunk?resumeId=${URLEncoder.encode(resumeId, "UTF-8")}&offset=$offset"' in service,
    "commit and cancel require token header": 'handleResumeCommit(s, path, headers)' in service and 'handleResumeCancel(s, path, headers)' in service and service.count('headers[HEADER_RESUME_TOKEN]') >= 3,
    "cancel validates token before closing active chunk sockets": 'resumableTransferStore.isAuthorized(resumeId, token, identity.first, identity.second)' in service and 'activeResumeSockets.remove(resumeId)' in service,
    "cancel socket close precedes store lock/delete": service.index('activeResumeSockets.remove(resumeId)?.keys') < service.index('resumableTransferStore.cancel(resumeId, token', service.index('private fun handleResumeCancel')),
    "sender cancellation attempts remote cleanup": 'withContext(NonCancellable + Dispatchers.IO)' in service and 'activeResumeToken' in service,
    "manual approval timeout exceeds receiver 30s approval window": 'RESUME_PREPARE_READ_TIMEOUT_MS = 40_000' in service and 'readTimeoutMs = RESUME_PREPARE_READ_TIMEOUT_MS' in service,
    "resume socket registration is serialized and rechecks authorization": 'synchronized(activeResumeSocketLock)' in service and 'computeIfAbsent(resumeId)' in service and 'isAuthorized(resumeId, token, identity.first, identity.second)' in service,
    "resume cancellation holds registry lock through checkpoint deletion": 'synchronized(activeResumeSocketLock)' in service and service.index('activeResumeSockets.remove(resumeId)') < service.index('resumableTransferStore.cancel(resumeId, token', service.index('private fun handleResumeCancel')),
    "completed receive is not cancelled or orphaned": 'if (entry.completed || !authorized(entry, token, peerIp, peerCertificate)) return@withLock false' in store and 'Transfer already committed; received file was retained' in service,
    "incoming approval remains in place for first-time transfers": 'files = listOf(IncomingFile(clientTransferId, name, size, mimeType))' in service and 'decision.await()' in service,
    "receiver progress callback reports durable chunk progress": 'onReceiveProgress?.invoke(identity.first, progress.name, progress.writtenBytes, progress.totalBytes)' in service,
    "same Trace ID crosses resume prepare/chunk/commit": 'put("traceId", traceId)' in service and 'TransferTrace.log(progress.traceId, "RESUME_CHUNK_DURABLE"' in service and 'completed.traceId' in service,
    "failed resumed transfers retain the receiver's persisted Trace ID": 'ResumeTransferException(val traceId: String' in service and 'failureTraceId = (error as? ResumeTransferException)?.traceId' in service,
    "commit distinguishes unauthorized and expired session errors": 'error.message?.contains("authorization", true)' in service and 'error.message?.contains("expired", true)' in service,
    "sender UI distinguishes resumable completion": '断点续传完成' in service,
    "UI documents LocalSend compatibility fallback": 'LocalSend 兼容设备保持标准传输' in ui,
    "service stop closes active resumable sockets but retains checkpoints": 'activeResumeSockets.values.flatMap { it.keys }.forEach' in service and 'activeResumeSockets.clear()' in service,
    "host stop is serialized against late socket registration": 'resumeHostStopping = true' in service and 'resumeHostStopping = false' in service and 'if (resumeHostStopping)' in service,
    "chunk socket finalizer shares registration/cancel lock": 'finally {\n            synchronized(activeResumeSocketLock)' in service,
}
for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + label)
failed = [name for name, passed in checks.items() if not passed]
print(f"{len(checks) - len(failed)}/{len(checks)} Round93 source assertions passed")
raise SystemExit(1 if failed else 0)
