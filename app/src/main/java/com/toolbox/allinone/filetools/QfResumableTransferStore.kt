package com.toolbox.allinone.filetools

import android.content.Context
import android.os.Environment
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.concurrent.withLock

/**
 * Durable storage for the legacy Qingfeng resumable-upload extension.
 * The current FastShare v1 direct transfer path does not use this store.
 *
 * Checkpoint ordering is deliberate: write part -> fd.sync() -> atomically persist metadata.
 * On recovery, bytes beyond the last persisted offset are truncated, so the server never
 * acknowledges data that was not checkpointed durably.
 */
internal class QfResumableTransferStore(context: Context) {
    companion object {
        const val MAX_CHUNK_BYTES = 4 * 1024 * 1024
        const val MAX_FILE_BYTES = 8L * 1024L * 1024L * 1024L
        const val MAX_TOTAL_RESERVED_BYTES = 32L * 1024L * 1024L * 1024L
        const val MAX_SESSIONS = 32
        const val MAX_SESSIONS_PER_PEER = 4
        const val MAX_RETAINED_MARKERS = 128
        const val TTL_MS = 24L * 60L * 60L * 1000L
        private const val META_VERSION = 1
    }

    data class Prepared(
        val resumeId: String,
        val token: String,
        val committedOffset: Long,
        val chunkSize: Int = MAX_CHUNK_BYTES,
        val traceId: String,
    )

    data class Completed(
        val name: String,
        val size: Long,
        val sha256: String,
        val file: File,
        val alreadyCommitted: Boolean,
        val traceId: String,
    )

    data class Progress(val name: String, val writtenBytes: Long, val totalBytes: Long, val traceId: String)

    class IncompleteChunkBodyException(message: String = "Chunk body ended early") : IOException(message)

    private data class Spec(
        var peerIp: String,
        val peerCertificate: String,
        val clientTransferId: String,
        val name: String,
        val size: Long,
        val sha256: String,
        val mimeType: String,
        val relativePath: String,
        val traceId: String,
    )

    private class Entry(
        val id: String,
        val token: String,
        val spec: Spec,
        var offset: Long,
        var createdAt: Long,
        var updatedAt: Long,
        var finalName: String = "",
        var completed: Boolean = false,
    ) {
        val lock = ReentrantLock()
    }

    private val root = File(
        context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.applicationContext.filesDir,
        "QingfengShare",
    )
    // Checkpoint payloads live on app-scoped external storage for large-file capacity; metadata
    // (including scoped resume tokens) stays in internal app storage and is not exposed over USB.
    private val partialDir = File(root, ".qf-resume")
    private val metadataDir = File(context.applicationContext.noBackupFilesDir, "qf_resume_v1")
    private val receivedDir = root
    private val entries = ConcurrentHashMap<String, Entry>()
    private val loadLock = Any()
    @Volatile private var loaded = false

    fun prepare(
        peerIp: String,
        peerCertificate: String,
        clientTransferId: String,
        name: String,
        size: Long,
        sha256: String,
        mimeType: String,
        relativePath: String,
        traceId: String,
        resumeToken: String? = null,
    ): Prepared {
        require(peerIp.isNotBlank() && peerIp.length <= 128) { "Invalid peer address" }
        require(peerCertificate.matches(Regex("[A-F0-9]{64}"))) { "A verified mTLS peer certificate is required" }
        require(clientTransferId.matches(Regex("[A-Za-z0-9_-]{16,64}"))) { "Invalid client transfer ID" }
        require(size in 0..MAX_FILE_BYTES) { "File size exceeds resumable-transfer limit" }
        require(sha256.matches(Regex("(?i)[0-9a-f]{64}"))) { "A SHA-256 digest is required" }
        require(name.isNotBlank() && name.length <= 180 && name.none { it == '/' || it == '\\' || it.code < 0x20 }) { "Invalid file name" }
        ensureLoaded()
        pruneExpired()

        synchronized(loadLock) {
            val existing = entries.values.firstOrNull {
                it.spec.peerCertificate == peerCertificate && it.spec.clientTransferId == clientTransferId
            }
            if (existing != null) {
                val reused = existing.lock.withLock {
                    // cancel()/expiry pruning may remove this entry while prepare waits for its
                    // lock. Never return a stale ID/token that is no longer in the live registry.
                    if (entries[existing.id] !== existing) {
                        null
                    } else {
                        ensureSameSpec(existing.spec, name, size, sha256, mimeType, relativePath)
                        ensureNotExpired(existing)
                        if (!canRebindPeerAddress(existing, peerIp, resumeToken)) {
                            throw IOException("网络地址已变化，需要有效的旧续传 token 才能迁移任务")
                        }
                        existing.spec.peerIp = peerIp
                        reconcileEntry(existing)
                        existing.updatedAt = System.currentTimeMillis()
                        persist(existing)
                        Prepared(existing.id, existing.token, existing.offset, traceId = existing.spec.traceId)
                    }
                }
                if (reused != null) return reused
                // The previous session was cancelled while this request waited; create a fresh one.
            }

            val activeEntries = entries.values.filterNot { it.completed }
            if (activeEntries.size >= MAX_SESSIONS) throw IOException("Too many resumable sessions")
            if (entries.size >= MAX_RETAINED_MARKERS) {
                entries.values.filter { it.completed }.sortedBy { it.updatedAt }
                    .take(entries.size - MAX_RETAINED_MARKERS + 1).forEach { completed ->
                        if (entries.remove(completed.id, completed)) metaFile(completed.id).delete()
                    }
                if (entries.size >= MAX_RETAINED_MARKERS) throw IOException("Too many retained resume markers")
            }
            if (activeEntries.count { it.spec.peerCertificate == peerCertificate } >= MAX_SESSIONS_PER_PEER) {
                throw IOException("Peer resumable-session limit reached")
            }
            val reserved = entries.values.filterNot { it.completed }.sumOf { it.spec.size }
            if (size > MAX_TOTAL_RESERVED_BYTES - reserved) throw IOException("Resumable storage quota exceeded")

            if (!partialDir.exists() && !partialDir.mkdirs()) throw IOException("Cannot create checkpoint data directory")
            if (!metadataDir.exists() && !metadataDir.mkdirs()) throw IOException("Cannot create private checkpoint metadata directory")
            if (!receivedDir.exists() && !receivedDir.mkdirs()) throw IOException("Cannot create receive directory")
            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString().replace("-", "").take(24)
            val token = UUID.randomUUID().toString().replace("-", "")
            val spec = Spec(
                peerIp = peerIp,
                peerCertificate = peerCertificate,
                clientTransferId = clientTransferId,
                name = name,
                size = size,
                sha256 = sha256.lowercase(Locale.ROOT),
                mimeType = mimeType.take(128),
                relativePath = sanitizeRelativePath(relativePath),
                traceId = traceId.takeIf { it.matches(Regex("[A-Za-z0-9_-]{8,32}")) } ?: clientTransferId.take(16),
            )
            val entry = Entry(id, token, spec, 0L, now, now)
            RandomAccessFile(partFile(id), "rw").use { it.setLength(0L); it.fd.sync() }
            persist(entry)
            entries[id] = entry
            return Prepared(id, token, 0L, traceId = spec.traceId)
        }
    }

    fun findExistingPrepared(
        peerIp: String,
        peerCertificate: String,
        clientTransferId: String,
        name: String,
        size: Long,
        sha256: String,
        mimeType: String,
        relativePath: String,
        resumeToken: String? = null,
    ): Prepared? {
        ensureLoaded()
        pruneExpired()
        val existing = entries.values.firstOrNull {
            it.spec.peerCertificate == peerCertificate && it.spec.clientTransferId == clientTransferId
        } ?: return null
        return existing.lock.withLock {
            // A concurrent cancel may have removed this entry after lookup but before lock entry.
            if (entries[existing.id] !== existing) return@withLock null
            ensureSameSpec(existing.spec, name, size, sha256, mimeType, relativePath)
            ensureNotExpired(existing)
            if (!canRebindPeerAddress(existing, peerIp, resumeToken)) {
                throw IOException("网络地址已变化，需要有效的旧续传 token 才能迁移任务")
            }
            existing.spec.peerIp = peerIp
            reconcileEntry(existing)
            existing.updatedAt = System.currentTimeMillis()
            persist(existing)
            Prepared(existing.id, existing.token, existing.offset, traceId = existing.spec.traceId)
        }
    }

    @Throws(IOException::class)
    fun appendChunk(
        resumeId: String,
        token: String,
        peerIp: String,
        peerCertificate: String,
        offset: Long,
        declaredLength: Long,
        input: InputStream,
    ): Long {
        require(declaredLength in 1..MAX_CHUNK_BYTES.toLong()) { "Invalid chunk length" }
        val entry = authorizedEntry(resumeId, token, peerIp, peerCertificate)
        return entry.lock.withLock {
            // Authorization may have changed while this request waited for the entry lock
            // (for example, a legitimate resume prepare rebound the peer to a new IP).
            if (!authorized(entry, token, peerIp, peerCertificate)) throw IOException("Invalid resume authorization")
            ensureNotExpired(entry)
            if (entry.completed) throw IOException("Transfer already committed")
            if (offset != entry.offset) throw ResumeOffsetException(entry.offset)
            if (declaredLength > entry.spec.size - entry.offset) throw IOException("Chunk exceeds declared file size")
            val part = partFile(entry.id)
            if (!part.exists()) throw IOException("Checkpoint data is missing")
            val startOffset = entry.offset
            RandomAccessFile(part, "rw").use { file ->
                if (file.length() < startOffset) throw IOException("Checkpoint data is truncated")
                if (file.length() > startOffset) {
                    file.setLength(startOffset)
                    file.fd.sync()
                }
                file.seek(startOffset)
                val buffer = ByteArray(128 * 1024)
                var remaining = declaredLength
                try {
                    while (remaining > 0L) {
                        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (read < 0) throw IncompleteChunkBodyException()
                        if (read == 0) continue
                        file.write(buffer, 0, read)
                        remaining -= read
                    }
                    file.channel.force(true)
                    entry.offset = startOffset + declaredLength
                    entry.updatedAt = System.currentTimeMillis()
                    persist(entry)
                    entry.offset
                } catch (error: Throwable) {
                    runCatching { file.setLength(startOffset); file.fd.sync() }
                    entry.offset = startOffset
                    throw error
                }
            }
        }
    }

    @Throws(IOException::class)
    fun commit(resumeId: String, token: String, peerIp: String, peerCertificate: String): Completed {
        val entry = authorizedEntry(resumeId, token, peerIp, peerCertificate)
        return entry.lock.withLock {
            if (!authorized(entry, token, peerIp, peerCertificate)) throw IOException("Invalid resume authorization")
            ensureNotExpired(entry)
            if (entry.offset != entry.spec.size) throw IOException("File is incomplete: ${entry.offset}/${entry.spec.size}")
            val wasAlreadyCommitted = entry.completed
            if (!entry.completed) {
                val part = partFile(entry.id)
                if (part.isFile) {
                    if (part.length() != entry.spec.size) throw IOException("Checkpoint size mismatch")
                    val actual = sha256(part)
                    if (!actual.equals(entry.spec.sha256, ignoreCase = true)) throw ResumeChecksumException("Final SHA-256 mismatch")
                } else if (entry.finalName.isBlank()) {
                    throw IOException("Checkpoint data is missing")
                }

                if (entry.finalName.isBlank()) {
                    entry.finalName = uniqueName(entry.spec.name, entry.spec.relativePath)
                    persist(entry) // Persist the destination before the same-filesystem move.
                }
                var destination = finalFile(entry)
                if (!part.exists()) {
                    // A missing part plus a matching persisted destination is the recoverable
                    // crash window after the same-filesystem move and before metadata commit.
                    if (!destination.isFile || destination.length() != entry.spec.size ||
                        !sha256(destination).equals(entry.spec.sha256, true)) {
                        throw IOException("Checkpoint data and published file are both unavailable")
                    }
                } else {
                    // The part still exists, so an existing destination belongs to another file.
                    // Pick another name rather than deduplicating or overwriting user data.
                    if (destination.exists()) {
                        entry.finalName = uniqueName(entry.spec.name, entry.spec.relativePath)
                        persist(entry)
                        destination = finalFile(entry)
                    }
                    var moved = false
                    var attempt = 0
                    while (!moved && attempt < 16) {
                        try {
                            // Same-filesystem move without REPLACE_EXISTING: unlike File.renameTo(),
                            // this explicitly refuses to clobber a concurrently-created filename.
                            Files.move(part.toPath(), destination.toPath())
                            moved = true
                        } catch (_: java.nio.file.FileAlreadyExistsException) {
                            entry.finalName = uniqueName(entry.spec.name, entry.spec.relativePath)
                            persist(entry)
                            destination = finalFile(entry)
                        }
                        attempt++
                    }
                    if (!moved) throw IOException("Cannot publish file without replacing an existing destination")
                }
                entry.completed = true
                entry.updatedAt = System.currentTimeMillis()
                persist(entry)
            }
            val destination = finalFile(entry)
            if (!destination.isFile || destination.length() != entry.spec.size ||
                !sha256(destination).equals(entry.spec.sha256, ignoreCase = true)) {
                throw IOException("Committed file is unavailable or no longer matches its SHA-256")
            }
            Completed(entry.spec.name, entry.spec.size, entry.spec.sha256, destination, alreadyCommitted = wasAlreadyCommitted, traceId = entry.spec.traceId)
        }
    }

    fun progress(resumeId: String, peerIp: String, peerCertificate: String): Progress? {
        ensureLoaded()
        val entry = entries[resumeId] ?: return null
        return entry.lock.withLock {
            if (entry.spec.peerIp != peerIp || entry.spec.peerCertificate != peerCertificate) return@withLock null
            Progress(entry.spec.name, entry.offset, entry.spec.size, entry.spec.traceId)
        }
    }

    fun isAuthorized(resumeId: String, token: String, peerIp: String, peerCertificate: String): Boolean {
        ensureLoaded()
        val entry = entries[resumeId] ?: return false
        return entry.lock.withLock { authorized(entry, token, peerIp, peerCertificate) }
    }

    fun cancel(resumeId: String, token: String, peerIp: String, peerCertificate: String): Boolean {
        ensureLoaded()
        val entry = entries[resumeId] ?: return false
        if (!authorized(entry, token, peerIp, peerCertificate)) return false
        return entry.lock.withLock {
            // Once commit publishes the file, cancellation must not remove its durable receipt
            // and leave a received file that appears to have no matching transfer history.
            if (entry.completed || !authorized(entry, token, peerIp, peerCertificate)) return@withLock false
            if (!entries.remove(resumeId, entry)) return@withLock false
            partFile(resumeId).delete()
            metaFile(resumeId).delete()
            true
        }
    }

    fun pruneExpired(): Int {
        ensureLoaded()
        val now = System.currentTimeMillis()
        var removed = 0
        entries.values.toList().forEach { entry ->
            if (now - entry.updatedAt > TTL_MS && entry.lock.tryLock()) {
                try {
                    if (entries.remove(entry.id, entry)) {
                        partFile(entry.id).delete()
                        metaFile(entry.id).delete()
                        removed++
                    }
                } finally {
                    entry.lock.unlock()
                }
            }
        }
        return removed
    }

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(loadLock) {
            if (loaded) return
            if (metadataDir.exists()) {
                metadataDir.listFiles { file -> file.isFile && file.name.endsWith(".json") }.orEmpty().forEach { meta ->
                    runCatching {
                        val json = JSONObject(meta.readText(Charsets.UTF_8))
                        require(json.optInt("version", -1) == META_VERSION)
                        val id = json.getString("id")
                        require(id.matches(Regex("[a-f0-9]{24}")))
                        val spec = Spec(
                            peerIp = json.getString("peerIp"),
                            peerCertificate = json.getString("peerCertificate"),
                            clientTransferId = json.getString("clientTransferId"),
                            name = json.getString("name"),
                            size = json.getLong("size"),
                            sha256 = json.getString("sha256"),
                            mimeType = json.optString("mimeType", "application/octet-stream"),
                            relativePath = json.optString("relativePath"),
                            traceId = json.optString("traceId", json.optString("clientTransferId").take(16)),
                        )
                        require(spec.peerCertificate.matches(Regex("[A-F0-9]{64}")))
                        require(spec.size in 0..MAX_FILE_BYTES && spec.sha256.matches(Regex("(?i)[0-9a-f]{64}")))
                        val entry = Entry(
                            id = id,
                            token = json.getString("token").also { require(it.matches(Regex("[a-f0-9]{32}"))) },
                            spec = spec,
                            offset = json.getLong("offset").coerceIn(0L, spec.size),
                            createdAt = json.getLong("createdAt"),
                            updatedAt = json.getLong("updatedAt"),
                            finalName = json.optString("finalName"),
                            completed = json.optBoolean("completed"),
                        )
                        require(entry.finalName.isEmpty() || entry.finalName == safeName(entry.finalName))
                        if (entry.completed) {
                            require(entry.finalName.isNotBlank())
                            val final = finalFile(entry)
                            if (!final.isFile || final.length() != spec.size || !sha256(final).equals(spec.sha256, true)) throw IOException("Missing or altered committed file")
                        } else {
                            val part = partFile(id)
                            // A published destination is treated as our crash-recovery result only
                            // when the part has already moved away. If the part remains, the name
                            // may have been occupied by a user's file before publication.
                            val recoverableFinal = !part.exists() && entry.finalName.isNotBlank() &&
                                finalFile(entry).let { final ->
                                    final.isFile && final.length() == spec.size && sha256(final).equals(spec.sha256, true)
                                }
                            if (recoverableFinal) {
                                entry.completed = true
                                entry.updatedAt = System.currentTimeMillis()
                                persist(entry)
                            } else {
                                if (!part.isFile) throw IOException("Missing checkpoint part")
                                if (part.length() < entry.offset) throw IOException("Checkpoint metadata exceeds durable data")
                                if (part.length() > entry.offset) RandomAccessFile(part, "rw").use { it.setLength(entry.offset); it.fd.sync() }
                            }
                        }
                        entries[id] = entry
                    }.onFailure {
                        meta.delete()
                    }
                }
            }
            // Remove abandoned temp/checkpoint files whose metadata did not survive a crash.
            val known = entries.keys.toSet()
            partialDir.listFiles().orEmpty().forEach { file ->
                val id = file.name.substringBefore('.')
                if (file.name.endsWith(".part") && id !in known) file.delete()
            }
            metadataDir.listFiles().orEmpty().filter { it.name.endsWith(".json.tmp") }.forEach { it.delete() }
            loaded = true
        }
    }

    private fun reconcileEntry(entry: Entry) {
        if (entry.completed) {
            val destination = finalFile(entry)
            if (!destination.isFile || destination.length() != entry.spec.size || !sha256(destination).equals(entry.spec.sha256, true)) throw IOException("Committed file no longer exists or has changed")
        } else {
            val part = partFile(entry.id)
            val destination = if (entry.finalName.isNotBlank()) finalFile(entry) else null
            if (!part.exists() && destination != null && destination.isFile && destination.length() == entry.spec.size &&
                sha256(destination).equals(entry.spec.sha256, true)) {
                entry.completed = true
                entry.updatedAt = System.currentTimeMillis()
                persist(entry)
            } else {
                if (!part.isFile) throw IOException("Checkpoint data is missing")
                if (part.length() < entry.offset) throw IOException("Checkpoint data is truncated")
                if (part.length() > entry.offset) RandomAccessFile(part, "rw").use { it.setLength(entry.offset); it.fd.sync() }
            }
        }
    }

    /** IP roaming is allowed only after proving the prior per-transfer token over the same mTLS identity. */
    private fun canRebindPeerAddress(entry: Entry, currentPeerIp: String, resumeToken: String?): Boolean {
        if (entry.spec.peerIp == currentPeerIp) return true
        if (currentPeerIp.isBlank() || currentPeerIp.length > 128 || resumeToken.isNullOrBlank()) return false
        return MessageDigest.isEqual(
            entry.token.toByteArray(Charsets.UTF_8),
            resumeToken.toByteArray(Charsets.UTF_8),
        )
    }

    private fun authorizedEntry(id: String, token: String, peerIp: String, peerCertificate: String): Entry {
        ensureLoaded()
        val entry = entries[id] ?: throw IOException("Unknown resume session")
        if (!authorized(entry, token, peerIp, peerCertificate)) throw IOException("Invalid resume authorization")
        return entry
    }

    private fun authorized(entry: Entry, token: String, peerIp: String, peerCertificate: String): Boolean {
        val tokenMatches = MessageDigest.isEqual(entry.token.toByteArray(Charsets.UTF_8), token.toByteArray(Charsets.UTF_8))
        return tokenMatches && entry.spec.peerIp == peerIp && entry.spec.peerCertificate == peerCertificate
    }

    private fun ensureNotExpired(entry: Entry) {
        if (System.currentTimeMillis() - entry.updatedAt > TTL_MS) throw IOException("Resume session expired")
    }

    private fun ensureSameSpec(spec: Spec, name: String, size: Long, sha256: String, mimeType: String, relativePath: String) {
        if (spec.name != name || spec.size != size || !spec.sha256.equals(sha256, true) ||
            spec.mimeType != mimeType.take(128) || spec.relativePath != sanitizeRelativePath(relativePath)) {
            throw IOException("Client transfer ID was reused for different file content")
        }
    }

    private fun persist(entry: Entry) {
        if (!metadataDir.exists() && !metadataDir.mkdirs()) throw IOException("Cannot persist checkpoint metadata")
        val json = JSONObject().apply {
            put("version", META_VERSION)
            put("id", entry.id)
            put("token", entry.token)
            put("peerIp", entry.spec.peerIp)
            put("peerCertificate", entry.spec.peerCertificate)
            put("clientTransferId", entry.spec.clientTransferId)
            put("name", entry.spec.name)
            put("size", entry.spec.size)
            put("sha256", entry.spec.sha256)
            put("mimeType", entry.spec.mimeType)
            put("relativePath", entry.spec.relativePath)
            put("traceId", entry.spec.traceId)
            put("offset", entry.offset)
            put("createdAt", entry.createdAt)
            put("updatedAt", entry.updatedAt)
            put("finalName", entry.finalName)
            put("completed", entry.completed)
        }.toString().toByteArray(Charsets.UTF_8)
        val target = metaFile(entry.id)
        val temp = File(metadataDir, "${entry.id}.json.tmp")
        RandomAccessFile(temp, "rw").use { file ->
            file.setLength(0L)
            file.write(json)
            file.fd.sync()
        }
        try {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            if (!temp.renameTo(target)) throw IOException("Cannot persist checkpoint metadata")
        } catch (error: Throwable) {
            throw IOException("Cannot persist checkpoint metadata", error)
        }
    }

    private fun partFile(id: String) = File(partialDir, "$id.part")
    private fun metaFile(id: String) = File(metadataDir, "$id.json")
    private fun safeReceiveParent(relativePath: String): File {
        val parent = if (relativePath.isBlank()) receivedDir else File(receivedDir, relativePath)
        val canonicalRoot = receivedDir.canonicalFile
        val canonicalParent = parent.canonicalFile
        if (canonicalParent.path != canonicalRoot.path && !canonicalParent.path.startsWith(canonicalRoot.path + File.separator)) {
            throw IOException("Receive path escaped app storage")
        }
        if (!canonicalParent.exists() && !canonicalParent.mkdirs()) throw IOException("Cannot create receive subdirectory")
        return canonicalParent
    }

    private fun finalFile(entry: Entry): File = File(
        safeReceiveParent(entry.spec.relativePath),
        safeName(entry.finalName.ifBlank { entry.spec.name }),
    )

    private fun uniqueName(raw: String, relativePath: String): String {
        val name = safeName(raw)
        val parent = safeReceiveParent(relativePath)
        if (!File(parent, name).exists()) return name
        val stem = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()
        for (index in 2..9999) {
            val candidate = "$stem ($index)$ext"
            if (!File(parent, candidate).exists()) return candidate
        }
        return "$stem-${System.currentTimeMillis()}$ext"
    }

    private fun safeName(raw: String): String = raw
        .replace('\\', '/')
        .substringAfterLast('/')
        .replace(Regex("[\\u0000-\\u001f<>:\"|?*]"), "_")
        .trim()
        .ifBlank { "未命名文件" }
        .take(180)

    private fun sanitizeRelativePath(raw: String): String = raw
        .replace('\\', '/')
        .split('/')
        .map { it.trim().replace(Regex("[\\\\:*?\"<>|]"), "_") }
        .filter { it.isNotBlank() && it != "." && it != ".." && !it.equals(".qf-resume", ignoreCase = true) }
        .take(24)
        .joinToString("/")
        .take(512)

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(256 * 1024).use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    class ResumeOffsetException(val expectedOffset: Long) : IOException("Unexpected chunk offset; expected $expectedOffset")
    class ResumeChecksumException(message: String) : IOException(message)
}
