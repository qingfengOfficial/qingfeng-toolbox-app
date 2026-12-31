package com.toolbox.allinone.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

/**
 * GitHub 加速下载（可复用功能层）。
 *
 * 存在的意义：仓库、音源脚本、更新包全都放在 GitHub 上，直连在部分网络下会超时或被限流。
 * 本层统一负责三件事，其它模块（软件更新、云端音源）只调用它，不再各自拼前缀：
 *
 * 1. **候选线路**：`ACCEL_MIRRORS` 里每条公开加速前缀 + 原始地址，最后补官方直连；
 * 2. **探活排序**：并发对每条候选发一个 1 KB 的 Range 探测，按响应耗时从快到慢排序，
 *    429/403/超时的线路排到最后（仍保留，慢网下还有机会），整体结果缓存 [CACHE_TTL_MS]；
 * 3. **下载/取文本**：交给调用方（更新包走 `UpdateDownloader` 的断点续传，音源走 `MusicSourceStore.fetchUrlText`）。
 *
 * 前缀协议与 [Updater.ACCEL_MIRRORS] 一致（hunshcn/gh-proxy，MIT），因此「检查更新」与「云端音源」
 * 共用同一张线路表：改一处即同时生效。
 */
data class AccelRoute(
    val label: String,
    val url: String,
    val accelerated: Boolean,
    val latencyMs: Long = -1L,
    val probed: Boolean = false,
    val failure: String? = null,
) {
    val usable: Boolean get() = probed && latencyMs >= 0L
}

object GithubAccel {

    /** 单条线路探活上限（含建连与首包）。慢于此值的线路仍可用，只是排后面。 */
    const val PROBE_TIMEOUT_MS = 4_000
    const val CACHE_TTL_MS = 10 * 60 * 1000L
    private const val PROBE_RANGE = "bytes=0-1023"
    private const val USER_AGENT = "QingfengToolbox-Android"

    private data class Cached(val at: Long, val routes: List<AccelRoute>)

    private val cache = ConcurrentHashMap<String, Cached>()

    /** 这些主机才值得套加速前缀；jsDelivr 等镜像再加前缀只会 404。 */
    fun isAccelerable(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return host == "raw.githubusercontent.com" ||
            host == "github.com" ||
            host == "www.github.com" ||
            host == "objects.githubusercontent.com" ||
            host == "release-assets.githubusercontent.com" ||
            host == "api.github.com" ||
            host == "gist.githubusercontent.com"
    }

    /** 未探活的候选：加速前缀 + 官方直连（保持固定顺序，用于展示与兜底）。 */
    fun candidates(rawUrl: String): List<AccelRoute> {
        if (rawUrl.isBlank()) return emptyList()
        if (!isAccelerable(rawUrl)) {
            return listOf(AccelRoute("原始地址", rawUrl, accelerated = false))
        }
        return buildList {
            Updater.ACCEL_MIRRORS.forEach { mirror ->
                add(AccelRoute(mirror.label, mirror.prefix + rawUrl, accelerated = true))
            }
            add(AccelRoute("官方直连", rawUrl, accelerated = false))
        }
    }

    /**
     * 探活并按最快优先排序。**[force] = false 时命中缓存（10 分钟）就直接返回**，
     * 避免每次下拉刷新、每次切面板都把全部候选线路重新打一遍。
     */
    suspend fun rank(rawUrl: String, force: Boolean = false): List<AccelRoute> = withContext(Dispatchers.IO) {
        if (rawUrl.isBlank()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        if (!force) {
            cache[rawUrl]?.let { hit ->
                if (now - hit.at in 0 until CACHE_TTL_MS) return@withContext hit.routes
            }
        }
        val routes = candidates(rawUrl)
        val probed = coroutineScope {
            routes.map { route ->
                async { probe(route) }
            }.awaitAll()
        }
        // 探活成功的按耗时升序；失败/未探到的排到末尾，保持原始顺序，作为最后尝试。
        val ordered = probed.filter { it.usable }.sortedBy { it.latencyMs } +
            probed.filterNot { it.usable }.sortedBy { if (it.accelerated) 0 else 1 }
        cache[rawUrl] = Cached(now, ordered)
        ordered
    }

    /**
     * 只读缓存里的排序（不发起探活）。
     * 给 GitHub API 这类「限额敏感」的地址用：探活一次要给每条候选线路各打 1 个请求，60 次/小时的未认证限额经不起。
     */
    fun cachedOrder(rawUrl: String): List<String>? {
        val hit = cache[rawUrl] ?: return null
        if (System.currentTimeMillis() - hit.at !in 0 until CACHE_TTL_MS) return null
        return hit.routes.map { it.url }
    }

    /**
     * 复用一次探活的线路顺序去排另一条同主机 GitHub 地址（例如批量安装多个云端音源）。
     * 前缀与线路标签一一对应，不重新发探测请求。
     */
    fun applyRanking(rawUrl: String, template: List<AccelRoute>): List<AccelRoute> {
        if (rawUrl.isBlank()) return emptyList()
        if (!isAccelerable(rawUrl)) return candidates(rawUrl)
        val mapped = template.mapNotNull { route ->
            if (route.accelerated) {
                Updater.ACCEL_MIRRORS.firstOrNull { it.label == route.label }?.let { mirror ->
                    AccelRoute(mirror.label, mirror.prefix + rawUrl, accelerated = true,
                        latencyMs = route.latencyMs, probed = route.probed, failure = route.failure)
                }
            } else if (route.label == "官方直连") {
                AccelRoute("官方直连", rawUrl, accelerated = false,
                    latencyMs = route.latencyMs, probed = route.probed, failure = route.failure)
            } else null
        }
        return mapped.ifEmpty { candidates(rawUrl) }
    }

    /** 只返回排序后的 URL，便于直接喂给现有下载器。 */
    suspend fun orderedUrls(rawUrl: String, force: Boolean = false): List<String> =
        rank(rawUrl, force).map { it.url }

    /** 更新包下载线路（保持 [UpdateDownloadSource] 类型，兼容既有 UI 文案）。 */
    suspend fun orderedDownloadSources(rawUrl: String, force: Boolean = false): List<UpdateDownloadSource> =
        rank(rawUrl, force).map {
            val label = if (it.usable) "${it.label} · ${it.latencyMs}ms" else it.label
            UpdateDownloadSource(label, it.url, it.accelerated)
        }

    /** 非挂起版：只给「不想探活」的场景（例如纯展示线路数量）。 */
    fun legacySources(rawUrl: String): List<UpdateDownloadSource> =
        candidates(rawUrl).map { UpdateDownloadSource(it.label, it.url, it.accelerated) }

    fun invalidate(rawUrl: String? = null) {
        if (rawUrl == null) cache.clear() else cache.remove(rawUrl)
    }

    /** 探测一条线路：发 Range 请求，收下响应码与首包计时；429/403 视为该线路当前不可用。 */
    private fun probe(route: AccelRoute): AccelRoute {
        val start = System.nanoTime()
        var connection: HttpURLConnection? = null
        return try {
            connection = (URI(route.url).toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                instanceFollowRedirects = true
                connectTimeout = (PROBE_TIMEOUT_MS / 2)
                readTimeout = PROBE_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Range", PROBE_RANGE)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val reason = when (code) {
                    429 -> "限流 429"
                    403 -> "拒绝 403"
                    404 -> "不存在 404"
                    else -> "HTTP $code"
                }
                return route.copy(probed = true, failure = reason)
            }
            // 读一小段确认真的能出字节（有的代理会先回 200 再返回登录页/错误页）。
            val buffer = ByteArray(512)
            val read = connection.inputStream.use { it.read(buffer) }
            val latency = (System.nanoTime() - start) / 1_000_000
            if (read <= 0) route.copy(probed = true, failure = "响应为空") else route.copy(probed = true, latencyMs = latency)
        } catch (error: Exception) {
            route.copy(probed = true, failure = error.javaClass.simpleName)
        } finally {
            runCatching { connection?.disconnect() }
        }
    }
}
