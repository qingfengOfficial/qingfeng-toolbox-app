/*
 * FastShare v1 protocol portions adapted from XNova-FastShare
 * (https://github.com/XNova65/XNova-FastShare), Copyright (c) 2026 XNova65.
 * Licensed under the MIT License; see app/src/main/assets/licenses/FASTSHARE_MIT.txt.
 */
package com.toolbox.allinone.filetools.direct

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Private partial files plus atomic publication into Download/清风工具箱/files/清风快传. */
internal class DirectStore(private val context: Context) {
    private val root: File = File(context.cacheDir, "qf_direct")

    fun partFile(sessionId: String, fileId: String): File {
        val safeSession = sessionId.takeIf { it.matches(Regex("[0-9a-fA-F]{1,64}")) } ?: "session"
        val safeFile = fileId.takeIf { it.matches(Regex("[0-9a-fA-F]{1,64}")) } ?: "file"
        return File(File(root, safeSession), "$safeFile.part")
    }

    fun length(sessionId: String, fileId: String): Long =
        partFile(sessionId, fileId).takeIf(File::isFile)?.length() ?: 0L

    fun digestPrefix(sessionId: String, fileId: String, offset: Long): MessageDigest {
        val digest = MessageDigest.getInstance("SHA-256")
        if (offset <= 0) return digest
        val file = partFile(sessionId, fileId)
        require(file.isFile && file.length() >= offset) { "断点文件长度不符" }
        FileInputStream(file).use { input ->
            var remaining = offset
            val buffer = ByteArray(256 * 1024)
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (read < 0) throw java.io.EOFException("断点文件提前结束")
                digest.update(buffer, 0, read)
                remaining -= read
            }
        }
        return digest
    }

    fun openAppend(sessionId: String, fileId: String, offset: Long): OutputStream {
        val file = partFile(sessionId, fileId)
        file.parentFile?.mkdirs()
        if (offset == 0L) {
            return FileOutputStream(file, false)
        }
        require(file.isFile && file.length() == offset) { "断点文件与接收偏移不一致" }
        return FileOutputStream(file, true)
    }

    fun emptyPart(sessionId: String, fileId: String): File {
        val file = partFile(sessionId, fileId)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(0))
        return file
    }

    /**
     * Verify the complete file, then publish it to Download/清风工具箱/files/清风快传. The partial file is
     * removed only after MediaStore accepted the bytes.
     */
    fun publish(
        sessionId: String,
        fileId: String,
        fileName: String,
        mimeType: String,
        folder: String?,
        expectedSize: Long,
        expectedSha256: String,
        actualSha256: String,
    ): Uri {
        val part = partFile(sessionId, fileId)
        val actualSize = if (part.isFile) part.length() else 0L
        require(actualSize == expectedSize) { "接收文件长度不匹配" }
        if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
            discard(sessionId, fileId)
            throw java.io.IOException("接收文件 SHA-256 校验失败")
        }
        val relative = buildString {
            append(Environment.DIRECTORY_DOWNLOADS)
            append("/清风工具箱/files/清风快传")
            DirectProtocol.safeFolder(folder)?.let { append('/').append(it) }
        }
        val displayName = uniqueName(relative, DirectProtocol.safeFileName(fileName))
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
            put(MediaStore.Downloads.RELATIVE_PATH, relative)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw java.io.IOException("无法在下载目录创建接收文件")
        try {
            context.contentResolver.openOutputStream(uri, "w")?.use { output ->
                if (part.isFile) {
                    FileInputStream(part).use { input -> input.copyTo(output, 256 * 1024) }
                }
                output.flush()
            } ?: throw java.io.IOException("无法写入接收文件")
            context.contentResolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                null,
                null,
            )
            part.delete()
            return uri
        } catch (error: Throwable) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            throw error
        }
    }

    fun discard(sessionId: String, fileId: String) {
        runCatching { partFile(sessionId, fileId).delete() }
    }

    fun clearSession(sessionId: String) {
        runCatching { File(root, sessionId).deleteRecursively() }
    }

    fun copyToPart(sessionId: String, fileId: String, input: InputStream): Long {
        val file = partFile(sessionId, fileId)
        file.parentFile?.mkdirs()
        var copied = 0L
        FileOutputStream(file, false).use { output ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                copied += read
            }
        }
        return copied
    }

    private fun uniqueName(relativePath: String, requested: String): String {
        val resolver = context.contentResolver
        var candidate = requested
        for (index in 1..999) {
            val exists = resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME}=? AND ${MediaStore.Downloads.RELATIVE_PATH}=?",
                arrayOf(candidate, relativePath),
                null,
            )?.use { it.moveToFirst() } ?: false
            if (!exists) return candidate
            val dot = requested.lastIndexOf('.')
            val stem = if (dot > 0) requested.substring(0, dot) else requested
            val extension = if (dot > 0) requested.substring(dot) else ""
            candidate = "$stem ($index)$extension"
        }
        return "${System.currentTimeMillis()}_$requested"
    }
}
