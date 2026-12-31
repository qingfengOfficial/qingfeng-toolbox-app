package com.toolbox.allinone.media

import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 通用媒体直链探针（影视取链专用）。
 *
 * 取链脚本/接口返回一个 HTTP 字符串并不代表能播：可能 403/404、跳转登录页、
 * 返回 HTML/JSON 错误页，或者只给了一条失效线路。这里用 GET + Range 读取首段
 * 真实字节做校验，只有通过探测的直链才交给播放器或记为“线路成功”。
 */
object LinkProbe {
    data class Result(
        val ok: Boolean,
        val statusCode: Int,
        val contentType: String,
        val latencyMs: Long,
        val bytesRead: Int,
        val failureReason: String,
        val host: String,
    )

    /** 失败原因转一句用户可读的话，放到“已自动切换线路”的提示里。 */
    fun failureLabel(result: Result): String = when (result.failureReason) {
        "http_auth" -> "HTTP ${result.statusCode}（无权限或签名失效）"
        "http_missing" -> "HTTP ${result.statusCode}（地址不存在）"
        "http_rate_limited" -> "HTTP 429（被限流）"
        "http_server" -> "服务器错误 HTTP ${result.statusCode}"
        "status" -> "HTTP ${result.statusCode}"
        "timeout" -> "连接超时"
        "dns" -> "域名解析失败"
        "tls" -> "TLS 握手失败"
        "connect" -> "无法连接服务器"
        "io" -> "读取响应失败"
        "non_media" -> "返回的是网页或 JSON 而非视频"
        "empty_body" -> "响应体为空"
        "invalid_hls" -> "返回的 HLS 清单无效"
        "invalid_url" -> "不是有效的 HTTP 地址"
        else -> result.failureReason.ifBlank { "HTTP ${result.statusCode}" }
    }

    suspend fun probe(
        url: String,
        headersJson: String = "{}",
        targetBytes: Int = 4 * 1024,
        timeoutMs: Long = 4_000L,
        expectHls: Boolean = false,
        followRedirects: Boolean = true,
    ): Result = withContext(Dispatchers.IO) {
        val startedAt = SystemClock.elapsedRealtime()
        var currentUrl = url.trim()
        var host = runCatching { URL(currentUrl).host }.getOrDefault("-")
        if (!currentUrl.startsWith("http://", true) && !currentUrl.startsWith("https://", true)) {
            return@withContext Result(false, -1, "", 0L, 0, "invalid_url", host)
        }
        val headers = runCatching { JSONObject(headersJson.ifBlank { "{}" }) }.getOrNull()
        val deadline = startedAt + timeoutMs.coerceIn(1_000L, 15_000L)
        var status = -1
        var contentType = ""
        var read = 0
        var failure = ""
        var connection: HttpURLConnection? = null
        val required = targetBytes.coerceAtLeast(128)
        try {
            // 手动跟 301/302/303/307/308（Android HttpURLConnection 对跨协议跳转不会自动跟随）。
            var hops = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                // 总超时预算跨重定向共享：不能每跳都重新拿满 timeout，否则 3 次重定向最坏可拖到十几秒。
                val remainingMs = deadline - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    failure = "timeout"
                    break
                }
                val conn = URL(currentUrl).openConnection() as HttpURLConnection
                connection = conn
                host = runCatching { URL(currentUrl).host }.getOrDefault(host)
                val hopTimeoutMs = (remainingMs / 2).coerceIn(1L, 4_000L).toInt()
                conn.connectTimeout = hopTimeoutMs
                conn.readTimeout = hopTimeoutMs
                conn.instanceFollowRedirects = false
                conn.requestMethod = "GET"
                conn.setRequestProperty("Range", "bytes=0-${required - 1}")
                conn.setRequestProperty("Accept", "*/*")
                var ua = "Mozilla/5.0 (Linux; Android 13) QingfengToolbox"
                if (headers != null) {
                    val keys = headers.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = headers.optString(key).trim()
                        if (value.isBlank()) continue
                        if (key.equals("User-Agent", true)) ua = value
                        // 只透传媒体站点常用请求头，忽略会干扰 Range 预检的连接级头部。
                        if (key.equals("User-Agent", true) || key.equals("Referer", true) ||
                            key.equals("Origin", true) || key.equals("Cookie", true) ||
                            key.equals("Accept", true) || key.equals("Accept-Language", true)
                        ) {
                            runCatching { conn.setRequestProperty(key, value) }
                        }
                    }
                }
                runCatching { conn.setRequestProperty("User-Agent", ua) }
                status = conn.responseCode
                contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
                val location = conn.getHeaderField("Location")
                if (followRedirects && status in listOf(301, 302, 303, 307, 308) && !location.isNullOrBlank() && hops < 3) {
                    val next = runCatching { URL(URL(currentUrl), location).toString() }.getOrNull()
                    runCatching { conn.disconnect() }
                    connection = null
                    if (next.isNullOrBlank() || (!next.startsWith("http://", true) && !next.startsWith("https://", true))) {
                        failure = "status"
                        break
                    }
                    currentUrl = next
                    hops++
                    continue
                }
                break
            }
            if (failure.isBlank()) {
            val statusOk = status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_PARTIAL
            if (!statusOk) {
                failure = when (status) {
                    401, 403 -> "http_auth"
                    404, 410 -> "http_missing"
                    429 -> "http_rate_limited"
                    in 500..599 -> "http_server"
                    else -> "status"
                }
            } else if (contentType == "text/html" || contentType == "application/json" ||
                contentType == "application/xhtml+xml" ||
                (contentType.startsWith("text/") && !isHlsTarget(expectHls, currentUrl))
            ) {
                // HLS 清单允许 text/plain，随后还会校验首行 #EXTM3U；普通视频返回任意 text/* 都视为错误页。
                failure = "non_media"
            } else {
                val conn = connection
                if (conn == null) {
                    failure = "connect"
                } else {
                    conn.inputStream.use { input ->
                        val buf = ByteArray(8 * 1024)
                        val sample = ByteArray(minOf(required, 512))
                        var sampleLen = 0
                        while (read < required) {
                            currentCoroutineContext().ensureActive()
                            if (SystemClock.elapsedRealtime() >= deadline) {
                                // 已读到的字节数不足 targetBytes 时不能当成功：否则“吐 1 字节后卡住”的坏线路也会通过探测。
                                // 正常短响应（整份文件 < targetBytes）会在 input.read 返回 -1 时先结束循环，不会走到这里。
                                failure = "timeout"
                                break
                            }
                            val n = input.read(buf, 0, minOf(buf.size, required - read))
                            if (n <= 0) break
                            if (sampleLen < sample.size) {
                                val copy = minOf(n, sample.size - sampleLen)
                                System.arraycopy(buf, 0, sample, sampleLen, copy)
                                sampleLen += copy
                            }
                            read += n
                        }
                        if (failure.isBlank() && read <= 0) {
                            failure = "empty_body"
                        }
                        // HLS 清单若被服务端标成 text/plain/octet-stream，校验首行已真正包含 #EXTM3U。
                        val looksHlsUrl = isHlsTarget(expectHls, currentUrl)
                        val sampleText = String(sample, 0, sampleLen, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\r', '\n', '\t')
                        if (failure.isBlank() && looksHlsUrl && !sampleText.startsWith("#EXTM3U")) {
                            failure = if (sampleText.startsWith("<")) "non_media" else "invalid_hls"
                        }
                    }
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
        Result(
            ok = failure.isBlank(),
            statusCode = status,
            contentType = contentType.ifBlank { "unknown" },
            latencyMs = SystemClock.elapsedRealtime() - startedAt,
            bytesRead = read,
            failureReason = failure,
            host = host,
        )
    }

    /** HLS 判定忽略 query 与 fragment：...m3u8?token=1#t=3 也必须识别为 m3u8。 */
    private fun isHlsTarget(expectHls: Boolean, url: String): Boolean {
        if (expectHls) return true
        val path = url.substringBefore('#').substringBefore('?')
        return path.endsWith(".m3u8", true)
    }

}
