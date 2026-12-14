/*
 * FastShare v1 protocol portions adapted from XNova-FastShare
 * (https://github.com/XNova65/XNova-FastShare), Copyright (c) 2026 XNova65.
 * Licensed under the MIT License; see app/src/main/assets/licenses/FASTSHARE_MIT.txt.
 */
package com.toolbox.allinone.filetools.direct

import android.content.Context
import org.json.JSONObject
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/** Pinned-TLS sender for the FastShare v1 protocol. */
internal class DirectClient(
    private val context: Context,
    private val identity: com.toolbox.allinone.filetools.LanShareTlsIdentity,
) {
    private val cancelled = AtomicBoolean(false)

    fun cancel() {
        cancelled.set(true)
    }

    fun send(
        peer: DirectPeer,
        files: List<DirectFileSpec>,
        senderName: String,
        onProgress: (fileIndex: Int, percent: Int, fileName: String) -> Unit,
    ): DirectSendResult {
        if (files.isEmpty()) return DirectSendResult(false, 0, 0, "没有选择文件")
        if (peer.certificateFingerprint.length != 64) {
            return DirectSendResult(false, 0, 0, "对方 TLS 指纹无效，已拒绝连接")
        }
        cancelled.set(false)
        val ids = files.map { it.id.lowercase() }
        require(ids.all { it.matches(Regex("[0-9a-f]{32}")) }) { "文件 ID 必须为 32 位十六进制" }
        val total = files.sumOf { it.size.coerceAtLeast(0) }
        var completed = 0L
        var socket: javax.net.ssl.SSLSocket? = null
        return try {
            val secure = identity.createDirectClientSocket(
                peer.address,
                peer.port.takeIf { it in 1..65535 } ?: DirectProtocol.TCP_PORT,
                peer.certificateFingerprint,
            )
            socket = secure
            val input = secure.inputStream
            val output = secure.outputStream
            secure.soTimeout = 120_000

            DirectProtocol.frameWrite(output, JSONObject().apply {
                put("type", "hello")
                put("protocolVersion", DirectProtocol.VERSION)
                put("sessionId", peer.sessionId)
                put("senderDeviceId", identity.identity().fingerprintSha256.take(32).lowercase())
                put("senderName", senderName.take(80))
            })
            val helloAck = DirectProtocol.frameRead(input)
            require(helloAck.optString("type") == "helloAck") { "对方未接受会话" }
            require(helloAck.optInt("protocolVersion", 0) == DirectProtocol.VERSION) { "对方协议版本不兼容" }
            require(helloAck.optString("sessionId") == peer.sessionId) { "对方会话不匹配" }

            DirectProtocol.frameWrite(output, JSONObject().apply {
                put("type", "offer")
                put("sessionId", peer.sessionId)
                put("files", DirectProtocol.fileArray(files.map { file ->
                    JSONObject().apply {
                        put("fileId", file.id.lowercase())
                        put("displayName", file.name)
                        put("mimeType", file.mimeType.ifBlank { "application/octet-stream" })
                        put("sizeBytes", file.size)
                        file.folder?.let { put("folder", it) }
                    }
                }))
            })

            secure.soTimeout = 120_000
            val decision = DirectProtocol.frameRead(input)
            require(decision.optString("type") == "decision" && decision.optString("sessionId") == peer.sessionId) {
                "对方返回了无效决定"
            }
            if (!decision.optBoolean("accepted", false)) {
                return DirectSendResult(false, 0, 0, "对方拒绝接收：${decision.optString("reason").ifBlank { "未说明原因" }}")
            }
            secure.soTimeout = 300_000

            val resume = DirectProtocol.frameRead(input)
            require(resume.optString("type") == "resume" && resume.optString("sessionId") == peer.sessionId) {
                "对方未返回续传状态"
            }
            val offsets = parseOffsets(resume, ids)
            files.forEachIndexed { index, file ->
                if (cancelled.get()) throw InterruptedException("已取消发送")
                val offset = offsets.getValue(file.id.lowercase())
                require(offset in 0..file.size) { "对方返回的续传偏移无效" }
                DirectProtocol.frameWrite(output, JSONObject().apply {
                    put("type", "fileStart")
                    put("fileId", file.id.lowercase())
                    put("offsetBytes", offset)
                    put("lengthBytes", file.size - offset)
                })
                val digest = MessageDigest.getInstance("SHA-256")
                file.open().use { source ->
                    var prefix = offset
                    val buffer = ByteArray(DirectProtocol.MAX_CHUNK_BYTES)
                    while (prefix > 0) {
                        val read = source.read(buffer, 0, minOf(buffer.size.toLong(), prefix).toInt())
                        if (read < 0) throw EOFException("文件在续传偏移前结束")
                        digest.update(buffer, 0, read)
                        prefix -= read
                    }
                    var remaining = file.size - offset
                    var lastUpdate = System.currentTimeMillis()
                    while (remaining > 0) {
                        if (cancelled.get()) {
                            DirectProtocol.chunkWriteTerminator(output)
                            DirectProtocol.frameWrite(output, JSONObject().apply {
                                put("type", "cancel")
                                put("sessionId", peer.sessionId)
                                put("reason", "发送方取消")
                            })
                            throw InterruptedException("已取消发送")
                        }
                        val read = source.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (read < 0) throw EOFException("文件在发送完成前结束：${file.name}")
                        DirectProtocol.chunkWrite(output, buffer, read)
                        digest.update(buffer, 0, read)
                        remaining -= read
                        completed += read
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate >= 200L || remaining == 0L) {
                            lastUpdate = now
                            val percent = if (file.size <= 0) 100 else
                                (((file.size - remaining) * 100L) / file.size).toInt().coerceIn(0, 100)
                            onProgress(index, percent, file.name)
                        }
                    }
                    DirectProtocol.chunkWriteTerminator(output)
                    output.flush()
                }
                DirectProtocol.frameWrite(output, JSONObject().apply {
                    put("type", "fileComplete")
                    put("fileId", file.id.lowercase())
                    put("sha256", digest.digest().joinToString("") { "%02x".format(it) })
                })
                val ack = DirectProtocol.frameRead(input)
                require(ack.optString("type") == "ack" &&
                    ack.optString("fileId") == file.id.lowercase() &&
                    ack.optLong("verifiedBytes", -1) == file.size) { "对方未通过 ${file.name} 的校验" }
            }
            DirectProtocol.frameWrite(output, JSONObject().apply {
                put("type", "complete")
                put("sessionId", peer.sessionId)
                put("completedFileCount", files.size)
            })
            DirectSendResult(true, files.size, total, "已发送 ${files.size} 个文件")
        } catch (error: InterruptedException) {
            DirectSendResult(false, 0, completed, "发送已取消")
        } catch (error: Throwable) {
            DirectSendResult(false, 0, completed, error.message ?: error.javaClass.simpleName)
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun parseOffsets(resume: JSONObject, ids: List<String>): Map<String, Long> {
        val array = resume.optJSONArray("files") ?: throw IllegalArgumentException("续传状态缺少文件偏移")
        val result = HashMap<String, Long>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val id = item.optString("fileId").lowercase()
            if (id !in ids) continue
            result[id] = item.optLong("offsetBytes", 0L).coerceAtLeast(0L)
        }
        require(result.keys == ids.toSet()) { "续传状态文件不完整" }
        return result
    }
}
