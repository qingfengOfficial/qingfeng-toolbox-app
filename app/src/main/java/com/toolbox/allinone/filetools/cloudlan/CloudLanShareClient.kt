package com.toolbox.allinone.filetools.cloudlan

import android.content.Context
import android.net.Uri
import com.toolbox.allinone.filetools.LanShareTlsIdentity
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.HostnameVerifier

/** Pairing payload exchanged only between Qingfeng app instances. */
data class CloudLanPairing(
    val host: String,
    val port: Int,
    val token: String,
    val fingerprint: String,
) {
    fun toJson(): String = JSONObject()
        .put("type", "qingfeng-cloud-share")
        .put("version", 1)
        .put("host", host)
        .put("port", port)
        .put("token", token)
        .put("fingerprint", fingerprint)
        .toString()

    companion object {
        fun parse(raw: String): CloudLanPairing {
            val json = JSONObject(raw.trim())
            require(json.optString("type") == "qingfeng-cloud-share") { "不是清风云枢配对码" }
            require(json.optInt("version") == 1) { "不支持的云枢协议版本" }
            val host = json.getString("host").trim()
            require(host.matches(Regex("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}"))) { "当前云枢版本仅支持 IPv4 局域网地址" }
            val octets = host.split('.').map { it.toIntOrNull() ?: -1 }
            require(octets.size == 4 && octets.all { it in 0..255 }) { "IPv4 地址格式无效" }
            val address = InetAddress.getByName(host)
            require(!address.isAnyLocalAddress && !address.isLoopbackAddress &&
                (address.isSiteLocalAddress || address.isLinkLocalAddress)) { "只允许连接同一局域网内的设备地址" }
            val port = json.getInt("port")
            require(port in 1..65535) { "共享端口无效" }
            val token = json.getString("token")
            require(token.length >= 48 && token.matches(Regex("[A-Za-z0-9_-]+"))) { "配对访问码无效" }
            val fingerprint = json.getString("fingerprint").replace(":", "").uppercase()
            require(fingerprint.matches(Regex("[A-F0-9]{64}"))) { "TLS 证书指纹无效" }
            return CloudLanPairing(host, port, token, fingerprint)
        }
    }
}

data class CloudLanNode(
    val id: String,
    val name: String,
    val mime: String,
    val size: Long,
    val directory: Boolean,
    val modified: Long,
)

/** Native app-to-app client. No WebView, browser URL or HTML endpoint is used. */
class CloudLanShareClient(context: Context) {
    private val appContext = context.applicationContext
    private val identity = LanShareTlsIdentity(appContext)
    private val resumeStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CloudLanDownloadResumeStore(File(appContext.filesDir, "cloudlan_resume"))
    }

    fun getInfo(pairing: CloudLanPairing): JSONObject = requestJson(pairing, "/api/info")

    fun list(pairing: CloudLanPairing, parentId: String? = null): List<CloudLanNode> {
        val path = if (parentId.isNullOrBlank()) "/api/list" else "/api/list?parent=${Uri.encode(parentId)}"
        val json = requestJson(pairing, path)
        val items = json.optJSONArray("items") ?: return emptyList()
        return buildList(items.length()) {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                add(
                    CloudLanNode(
                        id = item.optString("id"),
                        name = item.optString("name", "未命名文件"),
                        mime = item.optString("mime", "application/octet-stream"),
                        size = item.optLong("size", -1L),
                        directory = item.optBoolean("directory"),
                        modified = item.optLong("modified", 0L),
                    )
                )
            }
        }
    }

    /**
     * Downloads one file. Known-size files use app-private resumable checkpoints;
     * unknown-size SAF documents keep the verified one-shot path.
     * Returns the complete number of bytes copied to the stream returned by [openOutput].
     */
    fun download(
        pairing: CloudLanPairing,
        nodeId: String,
        openOutput: () -> OutputStream,
        expectedBytes: Long = -1L,
        expectedModified: Long = 0L,
    ): Long {
        return if (expectedBytes >= 0L) {
            downloadResumable(pairing, nodeId, openOutput, expectedBytes, expectedModified)
        } else {
            downloadUnknownLength(pairing, nodeId, openOutput)
        }
    }

    /** Bytes currently retained for a matching known-size source, or zero when no checkpoint exists. */
    fun resumableBytes(
        pairing: CloudLanPairing,
        nodeId: String,
        expectedBytes: Long,
        expectedModified: Long,
    ): Long = resumeStore.resumableBytes(resumeKey(pairing, nodeId), expectedBytes, expectedModified)

    private fun downloadUnknownLength(
        pairing: CloudLanPairing,
        nodeId: String,
        openOutput: () -> OutputStream,
    ): Long {
        val connection = open(pairing, "/download?id=${Uri.encode(nodeId)}")
        try {
            val code = connection.responseCode
            if (code != 200) {
                val message = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IOException("下载失败（HTTP $code）${message.take(160)}")
            }
            val responseLength = connection.contentLengthLong
            val expectedSha256 = validDigestHeader(connection)
            val digest = MessageDigest.getInstance("SHA-256")
            var receivedBytes = 0L
            openOutput().use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        receivedBytes += count.toLong()
                    }
                }
                CloudLanDownloadLengthGuard.validateReceived(-1L, responseLength, receivedBytes)
                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                CloudLanDownloadSha256Guard.validate(expectedSha256, actualSha256)
                output.flush()
            }
            return receivedBytes
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadResumable(
        pairing: CloudLanPairing,
        nodeId: String,
        openOutput: () -> OutputStream,
        expectedBytes: Long,
        expectedModified: Long,
    ): Long {
        val checkpoint = resumeStore.open(resumeKey(pairing, nodeId), expectedBytes, expectedModified)
        var offset = checkpoint.dataFile.takeIf { it.isFile }?.length() ?: 0L
        try {
            CloudLanDownloadResumeGuard.validateStoredPrefix(offset, expectedBytes)
            if (offset == expectedBytes && checkpoint.sha256 != null) {
                verifyCheckpoint(checkpoint, openOutput)
                return expectedBytes
            }

            val connection = open(pairing, "/download?id=${Uri.encode(nodeId)}")
            if (offset > 0L) connection.setRequestProperty("Range", "bytes=$offset-")
            try {
                val code = connection.responseCode
                if (code == 416) {
                    // A stale checkpoint can point beyond a remote file that has shrunk.
                    // Do not preserve it as a retryable transport interruption.
                    resumeStore.remove(checkpoint)
                    val message = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IllegalStateException("远端文件长度或版本已变化（HTTP 416），已清理旧续传进度；请刷新目录后重新下载。${message.take(120)}")
                }
                if (code !in setOf(200, 206)) {
                    val message = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IOException("下载失败（HTTP $code）${message.take(160)}")
                }

                // If a peer/proxy ignores Range, safely restart from byte zero instead of appending a full body.
                if (offset > 0L && code == 200) {
                    checkpoint.dataFile.writeBytes(byteArrayOf())
                    offset = 0L
                }
                if (offset == 0L) {
                    CloudLanDownloadResumeGuard.validateFullResponse(code, expectedBytes, connection.contentLengthLong)
                } else {
                    CloudLanDownloadResumeGuard.validatePartialResponse(
                        statusCode = code,
                        contentRangeHeader = connection.getHeaderField("Content-Range"),
                        requestedOffset = offset,
                        expectedTotalBytes = expectedBytes,
                        responseLength = connection.contentLengthLong,
                    )
                }

                val responseSha256 = validDigestHeader(connection)
                if (checkpoint.sha256 != null && checkpoint.sha256 != responseSha256) {
                    throw IllegalStateException("远端文件内容已变化，旧续传数据已作废；请刷新目录后重新下载")
                }
                resumeStore.recordDigest(checkpoint, responseSha256)

                val responseExpectedBytes = expectedBytes - offset
                var responseReceivedBytes = 0L
                var nextSyncAt = 1024L * 1024L
                FileOutputStream(checkpoint.dataFile, offset > 0L).use { fileOutput ->
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            val countLong = count.toLong()
                            if (responseReceivedBytes + countLong > responseExpectedBytes) {
                                throw IllegalStateException("远端返回的数据超过文件声明长度，已停止写入")
                            }
                            fileOutput.write(buffer, 0, count)
                            responseReceivedBytes += countLong
                            if (responseReceivedBytes >= nextSyncAt) {
                                fileOutput.flush()
                                fileOutput.fd.sync()
                                resumeStore.touch(checkpoint)
                                nextSyncAt = responseReceivedBytes + 1024L * 1024L
                            }
                        }
                    }
                    fileOutput.flush()
                    fileOutput.fd.sync()
                }
                if (responseReceivedBytes != responseExpectedBytes) {
                    throw IOException("下载中断：本段应接收 $responseExpectedBytes 字节，实际接收 $responseReceivedBytes 字节；已保留续传进度")
                }
                resumeStore.touch(checkpoint)
            } catch (failure: Throwable) {
                // Keep only a prefix whose remote SHA-256 was already pinned. Integrity/protocol
                // failures invalidate it; transport I/O failures remain resumable.
                if (failure !is IOException || checkpoint.sha256 == null) resumeStore.remove(checkpoint)
                throw failure
            } finally {
                connection.disconnect()
            }

            verifyCheckpoint(checkpoint, openOutput)
            return expectedBytes
        } catch (failure: Throwable) {
            // A verified complete checkpoint is retained if copying to the user-selected SAF
            // destination fails, so the next attempt can copy it again without network traffic.
            if (failure !is IOException && checkpoint.dataFile.length() < expectedBytes) {
                resumeStore.remove(checkpoint)
            }
            throw failure
        }
    }

    private fun verifyCheckpoint(
        checkpoint: CloudLanDownloadResumeStore.Checkpoint,
        openOutput: () -> OutputStream,
    ) {
        val expectedSha256 = checkpoint.sha256
            ?: throw IllegalStateException("续传检查点缺少 SHA-256 校验信息")
        if (!checkpoint.dataFile.isFile || checkpoint.dataFile.length() != checkpoint.expectedBytes) {
            resumeStore.remove(checkpoint)
            throw IllegalStateException("本地续传文件长度不完整，已清理检查点")
        }
        val actualSha256 = FileInputStream(checkpoint.dataFile).use(CloudLanDownloadSha256Guard::sha256)
        try {
            CloudLanDownloadSha256Guard.validate(expectedSha256, actualSha256)
        } catch (failure: Throwable) {
            resumeStore.remove(checkpoint)
            throw failure
        }
        try {
            FileInputStream(checkpoint.dataFile).use { input ->
                openOutput().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count > 0) output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
        } catch (failure: IOException) {
            // Keep the verified checkpoint so a new destination can be selected on retry.
            throw failure
        }
        resumeStore.remove(checkpoint)
    }

    private fun validDigestHeader(connection: HttpsURLConnection): String =
        connection.getHeaderField("X-Content-SHA256")
            ?.trim()?.lowercase()
            ?.takeIf { it.matches(Regex("[a-f0-9]{64}")) }
            ?: throw IllegalStateException("远端未提供有效的 SHA-256 完整性校验值")

    private fun resumeKey(pairing: CloudLanPairing, nodeId: String): String =
        "${pairing.host}:${pairing.port}|${pairing.fingerprint}|$nodeId"

    private fun requestJson(pairing: CloudLanPairing, path: String): JSONObject {
        val connection = open(pairing, path)
        try {
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("云枢连接失败（HTTP $code）：${body.take(160)}")
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(pairing: CloudLanPairing, path: String): HttpsURLConnection {
        val connection = URL("https://${pairing.host}:${pairing.port}$path").openConnection() as HttpsURLConnection
        val sslContext = identity.clientContext(pairing.fingerprint)
        connection.sslSocketFactory = sslContext.socketFactory
        // The self-signed device certificate is authenticated by the SHA-256 pin above;
        // hostname verification is not applicable to a numeric LAN address.
        connection.hostnameVerifier = HostnameVerifier { _, _ -> true }
        connection.connectTimeout = 8_000
        connection.readTimeout = 60_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Authorization", "Bearer ${pairing.token}")
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Cache-Control", "no-store")
        return connection
    }
}
