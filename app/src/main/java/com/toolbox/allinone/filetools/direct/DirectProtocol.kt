/*
 * FastShare v1 protocol portions adapted from XNova-FastShare
 * (https://github.com/XNova65/XNova-FastShare), Copyright (c) 2026 XNova65.
 * Licensed under the MIT License; see app/src/main/assets/licenses/FASTSHARE_MIT.txt.
 */
package com.toolbox.allinone.filetools.direct

import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Wire format shared with the FastShare v1 LAN protocol (MIT, https://github.com/XNova65/XNova-FastShare).
 *
 * Control messages are one big-endian 4-byte length followed by UTF-8 JSON, at most 1 MiB.
 * File bodies are a sequence of 4-byte chunk lengths and bytes; a zero length ends the body.
 * The JSON schema and framing are kept byte-compatible so the Windows/Android clients can
 * discover and exchange files with this implementation.
 */
internal object DirectProtocol {
    const val VERSION = 1
    const val TCP_PORT = 39_771
    const val DISCOVERY_PORT = 39_772
    const val MAX_FRAME_BYTES = 1_048_576
    const val MAX_CHUNK_BYTES = 1_048_576

    fun frameWrite(output: OutputStream, message: JSONObject) {
        val payload = message.toString().toByteArray(Charsets.UTF_8)
        require(payload.size in 1..MAX_FRAME_BYTES) { "控制帧过大" }
        DataOutputStream(output).writeInt(payload.size)
        output.write(payload)
        output.flush()
    }

    fun frameRead(input: InputStream): JSONObject {
        val stream = input as? DataInputStream ?: DataInputStream(input)
        val length = try {
            stream.readInt()
        } catch (error: EOFException) {
            throw EOFException("对端在控制帧前断开")
        }
        require(length in 1..MAX_FRAME_BYTES) { "控制帧长度无效" }
        val bytes = ByteArray(length)
        stream.readFully(bytes)
        return JSONObject(bytes.toString(Charsets.UTF_8))
    }

    fun chunkWrite(output: OutputStream, data: ByteArray, length: Int) {
        require(length in 1..minOf(data.size, MAX_CHUNK_BYTES)) { "文件块长度无效" }
        output.write(byteArrayOf((length ushr 24).toByte(), (length ushr 16).toByte(), (length ushr 8).toByte(), length.toByte()))
        output.write(data, 0, length)
    }

    fun chunkWriteTerminator(output: OutputStream) {
        output.write(byteArrayOf(0, 0, 0, 0))
    }

    fun chunkReadInto(input: InputStream, destination: ByteArray): Int {
        val stream = input as? DataInputStream ?: DataInputStream(input)
        val length = try {
            stream.readInt()
        } catch (error: EOFException) {
            throw EOFException("对端在文件块中途断开")
        }
        if (length == 0) return 0
        require(length in 1..MAX_CHUNK_BYTES && length <= destination.size) { "文件块长度无效" }
        stream.readFully(destination, 0, length)
        return length
    }

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    fun sha256Hex(value: String): String =
        sha256(value.toByteArray(Charsets.UTF_8)).lowercase(Locale.ROOT)

    fun normalizeFingerprint(value: String): String =
        value.replace(":", "").replace(" ", "").trim().lowercase(Locale.ROOT)

    /** A display name that can never escape the chosen folder. */
    fun safeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\u0000-\\u001F\\\\/:*?\"<>|]"), "_")
            .replace(Regex("[\\u200B\\u2060\\uFEFF\\u00AD]"), "")
            .replace(Regex("[\\u202A-\\u202E\\u2066-\\u2069]"), "_")
            .trim()
            .trimStart('.')
        return cleaned.ifBlank { "shared-file" }.take(240)
    }

    /** A safe relative folder such as "Holiday/2024", or null for the receive root. */
    fun safeFolder(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.replace('\\', '/').split('/')
            .map(String::trim)
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .take(12)
            .map(::safeFileName)
            .filter { part -> part.any { it != '.' } }
            .joinToString("/")
            .ifBlank { null }
    }

    fun fileArray(files: List<JSONObject>): JSONArray = JSONArray().apply { files.forEach(::put) }

    fun offsetArray(files: List<Pair<String, Long>>): JSONArray = JSONArray().apply {
        files.forEach { (id, offset) ->
            put(JSONObject().put("fileId", id).put("offsetBytes", offset))
        }
    }

    fun longOrNull(objectValue: JSONObject, key: String): Long? =
        if (objectValue.has(key) && !objectValue.isNull(key)) objectValue.optLong(key) else null

    fun intOrNull(objectValue: JSONObject, key: String): Int? =
        if (objectValue.has(key) && !objectValue.isNull(key)) objectValue.optInt(key) else null
}
