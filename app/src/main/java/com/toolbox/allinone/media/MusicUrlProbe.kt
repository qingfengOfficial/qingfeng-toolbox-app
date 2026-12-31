package com.toolbox.allinone.media

import android.os.SystemClock

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.concurrent.ConcurrentHashMap
import java.net.HttpURLConnection
import java.net.URL

/** 轻量媒体地址探针：只做 Range 预检，不下载歌曲正文。 */
object MusicUrlProbe {
    private data class Entry(val playable: Boolean, val expiresAt: Long)
    private val cache = ConcurrentHashMap<String, Entry>()
    private const val SUCCESS_TTL_MS = 45_000L
    private const val FAILURE_TTL_MS = 6_000L

    suspend fun isPlayable(url: String): Boolean = withContext(Dispatchers.IO) {
        val normalized = url.trim()
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) return@withContext false
        val now = SystemClock.elapsedRealtime()
        cache[normalized]?.takeIf { it.expiresAt > now }?.let { return@withContext it.playable }
        currentCoroutineContext().ensureActive()
        val playable = try {
            val conn = URL(normalized).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 1_000
                conn.readTimeout = 1_500
                conn.instanceFollowRedirects = true
                conn.requestMethod = "GET"
                conn.setRequestProperty("Range", "bytes=0-1")
                conn.setRequestProperty("Accept", "audio/*,application/octet-stream;q=0.9,*/*;q=0.2")
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) QingfengToolbox")
                val code = conn.responseCode
                currentCoroutineContext().ensureActive()
                val type = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
                val statusOk = code == HttpURLConnection.HTTP_OK ||
                    code == HttpURLConnection.HTTP_PARTIAL || code == 416
                val looksAudio = type.startsWith("audio/") || type == "application/octet-stream" ||
                    type == "application/x-rar-compressed" || type.isBlank()
                val looksNonDocument = type != "text/html" && type != "application/json" && type != "text/plain"
                if (statusOk && code != 416) conn.inputStream.use { it.read(ByteArray(1)) }
                statusOk && (looksAudio || (looksNonDocument && !normalized.substringBefore('?').endsWith(".json", true)))
            } finally {
                conn.disconnect()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        rememberResult(normalized, playable)
        playable
    }

    /** 写入短 TTL 探测缓存：详细探测成功的 URL 也会登记，缓存命中校验可直接复用不再重复发请求。 */
    private fun rememberResult(normalized: String, playable: Boolean) {
        val now = SystemClock.elapsedRealtime()
        cache[normalized] = Entry(playable, now + if (playable) SUCCESS_TTL_MS else FAILURE_TTL_MS)
        if (cache.size > 256) {
            // 先清过期条目；仍超限再删最快过期的（ConcurrentHashMap 无 LRU，firstOrNull 只是任意条目）
            cache.entries.filter { it.value.expiresAt <= now }.forEach { cache.remove(it.key, it.value) }
            if (cache.size > 256) {
                cache.entries.minByOrNull { it.value.expiresAt }?.let { cache.remove(it.key, it.value) }
            }
        }
    }

    data class ProbeResult(
        val playable: Boolean,
        val contentLength: Long,
        val statusCode: Int,
        val contentType: String,
        val bytesRead: Int,
        val latencyMs: Long,
        val failureReason: String = "",
        val host: String = "",
    )

    /** 带失败分类的有限样本探测；只记录主机与响应元数据，不暴露播放 URL。 */
    suspend fun probeWithLengthDetailed(
        url: String,
        targetBytes: Int = 32 * 1024,
        timeoutMs: Long = 2_500L,
    ): ProbeResult = withContext(Dispatchers.IO) {
        val normalized = url.trim()
        val startedAt = SystemClock.elapsedRealtime()
        val host = runCatching { URL(normalized).host }.getOrDefault("-")
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
            return@withContext ProbeResult(false, -1L, -1, "", 0, 0L, "invalid_url", host)
        }
        val deadline = startedAt + timeoutMs.coerceIn(500L, 10_000L)
        currentCoroutineContext().ensureActive()
        var status = -1
        var contentType = ""
        var length = -1L
        var read = 0
        var failure = ""
        var connection: HttpURLConnection? = null
        try {
            val conn = URL(normalized).openConnection() as HttpURLConnection
            connection = conn
            conn.connectTimeout = (timeoutMs / 2).toInt().coerceIn(1_000, 2_000)
            conn.readTimeout = (timeoutMs / 2).toInt().coerceIn(1_000, 2_000)
            conn.instanceFollowRedirects = true
            conn.requestMethod = "GET"
            // 用 Range 强制 206 + Content-Range，服务端 chunked 时也能拿到整曲总长度做试听判定。
            conn.setRequestProperty("Range", "bytes=0-${(targetBytes.coerceAtLeast(1) - 1)}")
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) QingfengToolbox")
            status = conn.responseCode
            currentCoroutineContext().ensureActive()
            contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            val responseLength = runCatching { conn.contentLengthLong }.getOrDefault(-1L)
            val contentRange = conn.getHeaderField("Content-Range").orEmpty()
            val rangeTotal = contentRange.substringAfterLast('/', "").trim().toLongOrNull()
            // 206 响应缺少 Content-Range 总长度时按“未知”处理，不能把 32KB 分片长度当成整曲体积误判试听。
            length = rangeTotal ?: if (status == HttpURLConnection.HTTP_OK) responseLength else -1L
            val statusOk = status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_PARTIAL
            if (!statusOk) {
                failure = when (status) {
                    401, 403 -> "http_auth"
                    404, 410 -> "http_missing"
                    429 -> "http_rate_limited"
                    in 500..599 -> "http_server"
                    else -> "http_status"
                }
            } else if (contentType == "text/html" || contentType == "application/json" || contentType == "text/plain") {
                failure = "non_media_response"
            } else {
                val required = targetBytes.coerceAtLeast(1)
                val stream = conn.inputStream
                stream.use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (read < required) {
                        currentCoroutineContext().ensureActive()
                        if (SystemClock.elapsedRealtime() >= deadline) {
                            failure = "sample_timeout"
                            break
                        }
                        val n = input.read(buf, 0, minOf(buf.size, required - read))
                        if (n <= 0) break
                        read += n
                    }
                }
                if (failure.isBlank() && read < required) {
                    // 短音频/音效整首不足 targetBytes：服务端已把整首（或 Content-Range 剩余部分）读完时
                    // read < required 属于正常结束，不能误判 sample_incomplete 把可播放地址丢弃。
                    val wholeBodyRead = read > 0 && length > 0 && read.toLong() >= minOf(length, required.toLong())
                    failure = when {
                        read == 0 -> "empty_body"
                        wholeBodyRead -> ""
                        else -> "sample_incomplete"
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failure = when (error) {
                is java.net.SocketTimeoutException -> "timeout"
                is java.net.UnknownHostException -> "dns"
                is javax.net.ssl.SSLException -> "tls"
                is java.net.ConnectException -> "connect"
                is java.io.IOException -> "io"
                else -> error.javaClass.simpleName.lowercase()
            }
        } finally {
            runCatching { connection?.disconnect() }
        }
        val result = ProbeResult(
            playable = failure.isBlank(),
            contentLength = length,
            statusCode = status,
            contentType = contentType.ifBlank { "unknown" },
            bytesRead = read,
            latencyMs = SystemClock.elapsedRealtime() - startedAt,
            failureReason = failure,
            host = host,
        )
        rememberResult(normalized, result.playable)
        result
    }

    /** 兼容旧调用：Pair(是否可播放, Content-Length)。 */
    suspend fun probeWithLength(
        url: String,
        targetBytes: Int = 32 * 1024,
        timeoutMs: Long = 2_500L,
    ): Pair<Boolean, Long> {
        val result = probeWithLengthDetailed(url, targetBytes, timeoutMs)
        return result.playable to result.contentLength
    }

    /**
     * 试听版本判别：按"码率×时长"估算完整体积，Content-Length 明显偏小（< 45%）判定为试听/残缺。
     * @param durationMs 歌曲时长（毫秒），<=0 时无法估算 → 返回 false（不判试听，放行）
     * @param br 请求码率（bps），用于估完整体积；调用方传 0 时按 128k 兜底
     * @return true = 疑似试听/完整度不足，应弃用该候选继续回退
     */
    fun isTrialFragment(contentLength: Long, durationMs: Long, br: Int): Boolean {
        if (durationMs <= 0L || contentLength <= 0L) return false
        val bitrate = if (br > 0) br else 128_000
        val expectedBytes = durationMs / 1000L * bitrate / 8L
        // 试听普遍为完整版 20%-40%（如 30s 试听/4min 全曲）；45% 阈值保守，误杀率低
        return contentLength < expectedBytes * 45 / 100
    }
}
