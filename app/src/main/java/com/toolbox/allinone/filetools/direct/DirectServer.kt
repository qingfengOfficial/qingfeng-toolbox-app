/*
 * FastShare v1 protocol portions adapted from XNova-FastShare
 * (https://github.com/XNova65/XNova-FastShare), Copyright (c) 2026 XNova65.
 * Licensed under the MIT License; see app/src/main/assets/licenses/FASTSHARE_MIT.txt.
 */
package com.toolbox.allinone.filetools.direct

import android.content.Context
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket

/**
 * TLS receiver for the FastShare v1 protocol. One transfer runs at a time; a second sender
 * waits for the slot and is declined if it cannot get it.
 */
internal class DirectServer(
    private val context: Context,
    private val identity: com.toolbox.allinone.filetools.LanShareTlsIdentity,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        fun onOffer(offer: DirectOffer, respond: (Boolean) -> Unit)
        fun onProgress(fileName: String, written: Long, total: Long)
        fun onFileReceived(fileName: String, bytes: Long, savedUri: String, mimeType: String, senderName: String, relativeFolder: String)
        fun onStatus(message: String)
    }

    private val running = AtomicBoolean(false)
    private val store = DirectStore(context)
    private val executor = Executors.newSingleThreadExecutor()
    private val transferSlot = Semaphore(1)
    private var serverSocket: SSLServerSocket? = null
    private var session: DirectSession? = null
    private val activeSockets = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()

    fun start(session: DirectSession): Boolean {
        if (!running.compareAndSet(false, true)) return false
        this.session = session
        return try {
            val address = InetAddress.getByName(session.address)
            val listener = identity.createDirectServerSocketUnbound()
            listener.bind(InetSocketAddress(address, session.port), 16)
            listener.soTimeout = 1_000
            serverSocket = listener
            executor.execute { acceptLoop(listener) }
            callbacks.onStatus("接收服务已启动：${session.address}:${session.port}")
            true
        } catch (error: Throwable) {
            running.set(false)
            serverSocket = null
            callbacks.onStatus("接收服务启动失败：${error.message ?: error.javaClass.simpleName}")
            false
        }
    }

    private fun acceptLoop(listener: SSLServerSocket) {
        while (running.get() && !listener.isClosed) {
            try {
                val socket = listener.accept() as SSLSocket
                activeSockets += socket
                Thread({
                    try {
                        handle(socket)
                    } catch (error: Throwable) {
                        if (running.get()) callbacks.onStatus("接收中断：${error.message ?: error.javaClass.simpleName}")
                    } finally {
                        activeSockets -= socket
                        runCatching { socket.close() }
                    }
                }, "qf-direct-receive").apply { isDaemon = true }.start()
            } catch (_: java.net.SocketTimeoutException) {
                continue
            } catch (error: Throwable) {
                if (!running.get() || listener.isClosed) break
            }
        }
    }

    private fun handle(raw: SSLSocket) {
        raw.tcpNoDelay = true
        raw.keepAlive = true
        raw.soTimeout = 15_000
        raw.startHandshake()
        val peerFingerprint = runCatching { identity.certificateFingerprint(raw) }.getOrNull()
            ?.let(DirectProtocol::normalizeFingerprint)
        val current = session ?: return
        raw.inputStream.use { input ->
            raw.outputStream.use { output ->
                val hello = DirectProtocol.frameRead(input)
                require(hello.optString("type") == "hello") { "不是文件发送请求" }
                require(hello.optInt("protocolVersion", 0) == DirectProtocol.VERSION) { "协议版本不兼容" }
                require(hello.optString("sessionId") == current.sessionId) { "接收会话已过期" }
                val senderName = hello.optString("senderName").ifBlank { "附近设备" }.take(80)
                DirectProtocol.frameWrite(output, JSONObject().apply {
                    put("type", "helloAck")
                    put("protocolVersion", DirectProtocol.VERSION)
                    put("sessionId", current.sessionId)
                    put("receiverDeviceId", current.deviceId)
                    put("receiverName", current.displayName)
                })

                if (!transferSlot.tryAcquire(120, TimeUnit.SECONDS)) {
                    DirectProtocol.frameWrite(output, JSONObject().apply {
                        put("type", "decision")
                        put("sessionId", current.sessionId)
                        put("accepted", false)
                        put("reason", "接收端正忙")
                    })
                    return
                }
                try {
                    val offerMessage = DirectProtocol.frameRead(input)
                    require(offerMessage.optString("type") == "offer") { "缺少文件清单" }
                    require(offerMessage.optString("sessionId") == current.sessionId) { "文件清单会话不匹配" }
                    val files = parseOffer(offerMessage)
                    val offer = DirectOffer(senderName, peerFingerprint, files)
                    val decision = CompletableFuture<Boolean>()
                    callbacks.onOffer(offer) { accepted ->
                        decision.complete(accepted)
                    }
                    val accepted = try {
                        decision.get(120, TimeUnit.SECONDS)
                    } catch (_: Throwable) {
                        false
                    }
                    DirectProtocol.frameWrite(output, JSONObject().apply {
                        put("type", "decision")
                        put("sessionId", current.sessionId)
                        put("accepted", accepted)
                        if (!accepted) put("reason", "接收方已拒绝")
                    })
                    if (!accepted) return

                    val offsets = files.associate { it.id to store.length(current.sessionId, it.id) }
                    DirectProtocol.frameWrite(output, JSONObject().apply {
                        put("type", "resume")
                        put("sessionId", current.sessionId)
                        put("files", DirectProtocol.offsetArray(files.map { it.id to offsets.getValue(it.id) }))
                    })

                    var total = files.sumOf { it.size }
                    var completed = offsets.values.sum()
                    files.forEach { file ->
                        val start = DirectProtocol.frameRead(input)
                        if (start.optString("type") == "cancel") {
                            store.clearSession(current.sessionId)
                            return
                        }
                        require(start.optString("type") == "fileStart" && start.optString("fileId") == file.id) {
                            "文件起始帧无效"
                        }
                        val offset = offsets.getValue(file.id)
                        require(start.optLong("offsetBytes", -1) == offset) { "接收偏移不一致" }
                        require(start.optLong("lengthBytes", -1) == file.size - offset) { "文件长度不一致" }

                        val digest = store.digestPrefix(current.sessionId, file.id, offset)
                        if (file.size == 0L) store.emptyPart(current.sessionId, file.id)
                        val outputFile = store.openAppend(current.sessionId, file.id, offset)
                        var remaining = file.size - offset
                        var lastUpdate = System.currentTimeMillis()
                        outputFile.use { destination ->
                            val buffer = ByteArray(DirectProtocol.MAX_CHUNK_BYTES)
                            while (remaining > 0) {
                                val length = DirectProtocol.chunkReadInto(input, buffer)
                                if (length == 0) {
                                    val next = DirectProtocol.frameRead(input)
                                    if (next.optString("type") == "cancel") {
                                        store.clearSession(current.sessionId)
                                        return
                                    }
                                    throw java.io.IOException("发送方在文件完成前结束")
                                }
                                require(length.toLong() <= remaining) { "文件块超出声明的长度" }
                                destination.write(buffer, 0, length)
                                digest.update(buffer, 0, length)
                                remaining -= length
                                completed += length
                                val now = System.currentTimeMillis()
                                if (now - lastUpdate >= 200L || remaining == 0L) {
                                    lastUpdate = now
                                    callbacks.onProgress(file.name, completed, total)
                                }
                            }
                            // Every body ends with a zero-length chunk.
                            require(DirectProtocol.chunkReadInto(input, buffer) == 0) { "文件体结束标记缺失" }
                        }

                        val completeMessage = DirectProtocol.frameRead(input)
                        if (completeMessage.optString("type") == "cancel") {
                            store.clearSession(current.sessionId)
                            return
                        }
                        require(completeMessage.optString("type") == "fileComplete" &&
                            completeMessage.optString("fileId") == file.id) { "文件完成帧无效" }
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        val expected = DirectProtocol.normalizeFingerprint(completeMessage.optString("sha256"))
                        val uri = store.publish(
                            current.sessionId,
                            file.id,
                            file.name,
                            file.mimeType,
                            file.folder,
                            file.size,
                            expected,
                            actual,
                        )
                        DirectProtocol.frameWrite(output, JSONObject().apply {
                            put("type", "ack")
                            put("fileId", file.id)
                            put("verifiedBytes", file.size)
                        })
                        callbacks.onFileReceived(
                            fileName = file.name,
                            bytes = file.size,
                            savedUri = uri.toString(),
                            mimeType = file.mimeType,
                            senderName = senderName,
                            relativeFolder = DirectProtocol.safeFolder(file.folder).orEmpty(),
                        )
                    }

                    val complete = DirectProtocol.frameRead(input)
                    require(complete.optString("type") == "complete" &&
                        complete.optString("sessionId") == current.sessionId &&
                        complete.optInt("completedFileCount", -1) == files.size) {
                        "传输完成帧不匹配"
                    }
                    callbacks.onStatus("已接收 ${files.size} 个校验通过的文件")
                } finally {
                    transferSlot.release()
                }
            }
        }
    }

    private fun parseOffer(message: JSONObject): List<DirectOfferFile> {
        val raw = message.optJSONArray("files") ?: throw IllegalArgumentException("文件清单为空")
        require(raw.length() in 1..10_000) { "文件数量无效" }
        val ids = HashSet<String>()
        return (0 until raw.length()).map { index ->
            val item = raw.getJSONObject(index)
            val id = item.optString("fileId")
            require(id.matches(Regex("[0-9a-fA-F]{32}"))) { "文件 ID 无效" }
            require(ids.add(id.lowercase())) { "文件 ID 重复" }
            val name = DirectProtocol.safeFileName(item.optString("displayName"))
            val size = item.optLong("sizeBytes", -1)
            require(size >= 0) { "文件大小无效" }
            DirectOfferFile(
                id = id.lowercase(),
                name = name,
                size = size,
                mimeType = item.optString("mimeType").ifBlank { "application/octet-stream" },
                folder = DirectProtocol.safeFolder(item.optString("folder").ifBlank { null }),
            )
        }
    }

    fun cancelActive() {
        activeSockets.forEach { runCatching { it.close() } }
        session?.let { store.clearSession(it.sessionId) }
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        activeSockets.forEach { runCatching { it.close() } }
        activeSockets.clear()
        session?.let { store.clearSession(it.sessionId) }
        session = null
        executor.shutdownNow()
    }
}
