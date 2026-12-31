package com.toolbox.allinone.life

import android.content.SharedPreferences
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * R80：参考实现 剩余生活在线功能共用的公开数据访问层。
 * 数据源为 60s API（https://60s.viki.moe，MIT，Vikiboss/60s），
 * 仅做 GET + 短时本地缓存，不收集或上传用户数据。
 */
object LifeWeb {
    const val API_BASE = "https://60s.viki.moe"
    const val USER_AGENT = "QingFengToolbox/2.6 (Android; life-tools)"

    /** 60s API 主域与公共镜像；按顺序自动回退，并记住最近可用线路。 */
    private val hosts = listOf(
        "https://60s.viki.moe",
        "https://60s.mizhoubaobei.top",
        "https://60s.crystelf.top",
        "https://60s.zellon.top",
        "https://60s-api.viki.moe",
    )

    @Volatile
    private var preferredHost: String? = null
    private val hostCooldownUntil = ConcurrentHashMap<String, Long>()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(9, TimeUnit.SECONDS)
        .build()

    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url).header("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> builder.header(k, v) }
            httpClient.newCall(builder.get().build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val apiMessage = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                    throw IOException(apiMessage.ifBlank { "HTTP ${resp.code}" })
                }
                body
            }
        }

    /**
     * 请求 60s API 并校验外层 {code:200,message,data}，返回原始 JSON 文本。
     * 主域限流（429/1015）、超时、5xx 或响应异常时，自动切换到公共镜像重试；
     * 成功的线路会在进程内记住，下次优先使用。
     */
    suspend fun fetch60sRaw(path: String): String {
        val now = System.currentTimeMillis()
        val ordered = buildList {
            preferredHost?.let { add(it) }
            addAll(hosts)
        }.distinct()
        val (ready, cooling) = ordered.partition { (hostCooldownUntil[it] ?: 0L) <= now }
        val candidates = ready + cooling
        var lastError: Throwable? = null
        val startedAt = System.currentTimeMillis()
        for (host in candidates) {
            if (lastError != null && System.currentTimeMillis() - startedAt > 26_000L) break
            try {
                val raw = getText(
                    host + path,
                    mapOf("Accept" to "application/json", "Referer" to "https://docs.60s.viki.moe/"),
                )
                val root = runCatching { JSONObject(raw) }.getOrElse { throw IOException("返回内容不是有效 JSON") }
                val code = root.optInt("code", 500)
                if (code != 200) throw IOException(root.optString("message").ifBlank { "接口返回 $code" })
                if (!root.has("data")) throw IOException("接口缺少 data 字段")
                preferredHost = host
                hostCooldownUntil.remove(host)
                return raw
            } catch (t: Throwable) {
                hostCooldownUntil[host] = System.currentTimeMillis() + 3 * 60_000L
                lastError = t
            }
        }
        val reason = errorText(lastError ?: IOException("无可用线路"))
        throw IOException("60s API 主站与备用镜像均暂不可用（$reason）")
    }

    fun parseAny(raw: String): Any? = runCatching {
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
    }.getOrNull()

    fun dataFromRaw(raw: String?): Any? {
        if (raw.isNullOrBlank()) return null
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return root.opt("data")
    }

    fun cachePut(prefs: SharedPreferences, key: String, raw: String, savedAt: Long = System.currentTimeMillis()) {
        prefs.edit().putString("web_$key", raw).putLong("web_${key}_at", savedAt).apply()
    }

    fun cacheGet(prefs: SharedPreferences, key: String): String? = prefs.getString("web_$key", null)

    fun cacheSavedAt(prefs: SharedPreferences, key: String): Long = prefs.getLong("web_${key}_at", 0L)

    fun formatTime(ms: Long): String {
        if (ms <= 0L) return "未知"
        return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ms))
    }

    fun formatAgo(ms: Long): String {
        if (ms <= 0L) return "未知"
        val diff = (System.currentTimeMillis() - ms).coerceAtLeast(0L)
        return when {
            diff < 60_000L -> "刚刚"
            diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
            diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
            else -> "${diff / 86_400_000L} 天前"
        }
    }

    fun errorText(t: Throwable): String = t.message.orEmpty().ifBlank { t.javaClass.simpleName }
}