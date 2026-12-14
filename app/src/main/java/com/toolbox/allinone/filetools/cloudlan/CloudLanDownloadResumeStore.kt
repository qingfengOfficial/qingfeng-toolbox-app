package com.toolbox.allinone.filetools.cloudlan

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Properties

/** App-private, credential-free checkpoints for resumable Cloud LAN downloads. */
internal class CloudLanDownloadResumeStore(private val directory: File) {
    internal data class Checkpoint(
        val dataFile: File,
        val metadataFile: File,
        val expectedBytes: Long,
        val modified: Long,
        var sha256: String?,
    )

    fun open(key: String, expectedBytes: Long, modified: Long): Checkpoint {
        require(expectedBytes >= 0L) { "未知长度文件不能建立断点续传检查点" }
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("无法创建云枢续传目录")
        }
        cleanup()
        val id = sha256(key)
        val data = File(directory, "$id.part")
        val metadata = File(directory, "$id.meta")
        val properties = load(metadata)
        val compatible = properties != null &&
            properties.getProperty("version") == VERSION &&
            properties.getProperty("expectedBytes")?.toLongOrNull() == expectedBytes &&
            properties.getProperty("modified")?.toLongOrNull() == modified &&
            properties.getProperty("sha256")?.matches(Regex("[a-fA-F0-9]{64}")) == true &&
            data.isFile && data.length() in 0L..expectedBytes
        if (!compatible) {
            data.delete()
            metadata.delete()
            // Reserve one slot for the checkpoint that this new download will create.
            trimCheckpoints(MAX_CHECKPOINTS - 1)
        }
        return Checkpoint(
            dataFile = data,
            metadataFile = metadata,
            expectedBytes = expectedBytes,
            modified = modified,
            sha256 = if (compatible) properties?.getProperty("sha256")?.lowercase() else null,
        )
    }

    fun recordDigest(checkpoint: Checkpoint, digest: String) {
        require(digest.matches(Regex("[a-fA-F0-9]{64}"))) { "远端 SHA-256 格式无效" }
        checkpoint.sha256 = digest.lowercase()
        persist(checkpoint)
    }

    fun touch(checkpoint: Checkpoint) {
        val now = System.currentTimeMillis()
        checkpoint.dataFile.setLastModified(now)
        checkpoint.metadataFile.setLastModified(now)
    }

    fun resumableBytes(key: String, expectedBytes: Long, modified: Long): Long {
        if (expectedBytes < 0L || !directory.isDirectory) return 0L
        val id = sha256(key)
        val data = File(directory, "$id.part")
        val metadata = load(File(directory, "$id.meta")) ?: return 0L
        val compatible = metadata.getProperty("version") == VERSION &&
            metadata.getProperty("expectedBytes")?.toLongOrNull() == expectedBytes &&
            metadata.getProperty("modified")?.toLongOrNull() == modified &&
            metadata.getProperty("sha256")?.matches(Regex("[a-fA-F0-9]{64}")) == true &&
            data.isFile && data.length() in 1L..expectedBytes
        return if (compatible) data.length() else 0L
    }

    fun remove(checkpoint: Checkpoint) {
        checkpoint.dataFile.delete()
        checkpoint.metadataFile.delete()
        File(checkpoint.metadataFile.parentFile, "${checkpoint.metadataFile.name}.tmp").delete()
    }

    private fun persist(checkpoint: Checkpoint) {
        val digest = checkpoint.sha256 ?: return
        val properties = Properties().apply {
            setProperty("version", VERSION)
            setProperty("expectedBytes", checkpoint.expectedBytes.toString())
            setProperty("modified", checkpoint.modified.toString())
            setProperty("sha256", digest)
            setProperty("updatedAt", System.currentTimeMillis().toString())
        }
        val temporary = File(checkpoint.metadataFile.parentFile, "${checkpoint.metadataFile.name}.tmp")
        FileOutputStream(temporary).use { output ->
            properties.store(output, "Qingfeng Cloud LAN resume checkpoint")
            output.fd.sync()
        }
        try {
            Files.move(
                temporary.toPath(),
                checkpoint.metadataFile.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary.toPath(), checkpoint.metadataFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (failure: Throwable) {
            temporary.delete()
            throw IllegalStateException("无法保存云枢续传检查点", failure)
        }
    }

    private fun load(file: File): Properties? = runCatching {
        if (!file.isFile) return null
        Properties().also { properties -> FileInputStream(file).use(properties::load) }
    }.getOrNull()

    private fun cleanup() {
        val now = System.currentTimeMillis()
        directory.listFiles()?.forEach { file ->
            if (file.name.endsWith(".tmp") ||
                (file.name.endsWith(".part") && !File(directory, file.name.removeSuffix(".part") + ".meta").exists()) ||
                (file.lastModified() > 0L && now - file.lastModified() > MAX_AGE_MS)
            ) file.delete()
        }
        trimCheckpoints(MAX_CHECKPOINTS)
    }

    private fun trimCheckpoints(limit: Int) {
        val metadata = directory.listFiles { file -> file.isFile && file.name.endsWith(".meta") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        metadata.drop(limit.coerceAtLeast(0)).forEach { meta ->
            val id = meta.name.removeSuffix(".meta")
            File(directory, "$id.part").delete()
            meta.delete()
        }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    companion object {
        private const val VERSION = "1"
        private const val MAX_CHECKPOINTS = 5
        private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L
    }
}
