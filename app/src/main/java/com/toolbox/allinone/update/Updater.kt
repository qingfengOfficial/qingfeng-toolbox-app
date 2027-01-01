package com.toolbox.allinone.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.util.Locale
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors

/** 已发布的新版本信息。 */
data class UpdateInfo(
    val version: String,
    val title: String,
    val body: String,
    val downloadUrl: String?,
    val releaseUrl: String,
    val downloadSizeBytes: Long? = null,
    val downloadFileName: String? = null,
)

/** 公开的 GitHub 加速前缀（兼容 hunshcn/gh-proxy 的「前缀 + 原始 GitHub URL」协议）。 */
data class UpdateMirror(
    val label: String,
    val prefix: String,
)

/** 一次更新下载可用的线路：先加速前缀，最后官方直连。 */
data class UpdateDownloadSource(
    val label: String,
    val url: String,
    val accelerated: Boolean,
)

/** 将“无更新”和“网络/API 出错”分开，避免把离线误报成已经是最新版。 */
sealed class UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(
        val latestVersion: String,
        val installedVersion: String,
        val installedIsNewerThanPublished: Boolean,
    ) : UpdateCheckResult()
    data class Failed(val reason: String) : UpdateCheckResult()
}

/**
 * GitHub Release 更新检查。
 * 每次应用从后台重新回到前台都会请求 latest release；不在本地长期缓存检查结果。
 */
object Updater {
    private const val REPO = "qingfengOfficial/qingfeng-kit"
    private const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val RELEASES_LATEST = "https://github.com/$REPO/releases/latest"
    private const val USER_AGENT = "QingfengToolbox-Android"

    /**
     * 2026-12-31 实测可用的公开 GitHub 加速前缀（兼容开源 gh-proxy 的「前缀 + 原始 GitHub URL」协议）。
     * 覆盖官方直连、gh-proxy 多节点与其它公开镜像；下载前会并发探活按延迟排序，失败自动换下一条，最后回退官方直连。
     * 主要供本应用 Release 下载、云端音源/影视源脚本与清单拉取使用。
     * 上游参考：https://github.com/hunshcn/gh-proxy （MIT）
     */
    val ACCEL_MIRRORS: List<UpdateMirror> = listOf(
        UpdateMirror("gh-proxy.org", "https://gh-proxy.org/"),
        UpdateMirror("gh-proxy.com", "https://gh-proxy.com/"),
        UpdateMirror("v4.gh-proxy.org", "https://v4.gh-proxy.org/"),
        UpdateMirror("edgeone.gh-proxy.org", "https://edgeone.gh-proxy.org/"),
        UpdateMirror("hk.gh-proxy.org", "https://hk.gh-proxy.org/"),
        UpdateMirror("gh.monlor.com", "https://gh.monlor.com/"),
        UpdateMirror("tvv.tw", "https://tvv.tw/"),
        UpdateMirror("ghproxy.monkeyray.net", "https://ghproxy.monkeyray.net/"),
        UpdateMirror("ghp.keleyaa.com", "https://ghp.keleyaa.com/"),
        UpdateMirror("ghproxy.felicity.land", "https://ghproxy.felicity.land/"),
        UpdateMirror("xsadwsd.kdns.fr", "https://xsadwsd.kdns.fr/"),
        UpdateMirror("wget.la", "https://wget.la/"),
        UpdateMirror("cdn.crashmc.com", "https://cdn.crashmc.com/"),
        UpdateMirror("ghproxy.net", "https://ghproxy.net/"),
        UpdateMirror("ghfile.geekertao.top", "https://ghfile.geekertao.top/"),
    )

    private val API_ENDPOINTS: List<String> = buildList {
        add(API_LATEST)
        add("https://gh-proxy.org/$API_LATEST")
        add("https://gh-proxy.com/$API_LATEST")
        add("https://edgeone.gh-proxy.org/$API_LATEST")
        add("https://v4.gh-proxy.org/$API_LATEST")
        add("https://hk.gh-proxy.org/$API_LATEST")
        add("https://tvv.tw/$API_LATEST")
        add("https://ghproxy.net/$API_LATEST")
        add("https://wget.la/$API_LATEST")
    }

    /** 下载线路（未探活，固定顺序）：公开加速前缀 → GitHub 官方直连。仅供展示与兜底。 */
    fun downloadSources(info: UpdateInfo): List<UpdateDownloadSource> {
        val raw = info.downloadUrl ?: return emptyList()
        return GithubAccel.legacySources(raw)
    }

    /**
     * 下载线路（R110）：先并发探活所有线路，按响应最快排序再交给下载器。
     * 探活结果有 10 分钟缓存，避免每次重试都重新打一轮请求。
     */
    suspend fun orderedDownloadSources(info: UpdateInfo, force: Boolean = false): List<UpdateDownloadSource> {
        val raw = info.downloadUrl ?: return emptyList()
        return GithubAccel.orderedDownloadSources(raw, force)
    }

    suspend fun checkDetailed(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val json = fetchLatest()
            val tag = json.optString("tag_name")
                .removePrefix("v").removePrefix("V").trim()
            if (tag.isBlank()) return@withContext UpdateCheckResult.Failed("GitHub Release 未提供有效版本号")

            val comparison = compareVersion(tag, currentVersion)
            if (comparison <= 0) {
                return@withContext UpdateCheckResult.UpToDate(
                    latestVersion = tag,
                    installedVersion = currentVersion,
                    installedIsNewerThanPublished = comparison < 0,
                )
            }

            val releaseUrl = json.optString("html_url")
                .takeIf(::isTrustedReleaseUrl) ?: RELEASES_LATEST
            // 发布里同时有 universal / arm64 / x86_64 三份，不能拿第一份了事：
            // 先找 universal，再按设备 ABI 匹配，最后才退回任意一份。
            val abiTokens = android.os.Build.SUPPORTED_ABIS.map { abi ->
                when {
                    abi.startsWith("arm64") -> "arm64"
                    abi.startsWith("armeabi") -> "armeabi"
                    abi.startsWith("x86_64") -> "x86_64"
                    abi.startsWith("x86") -> "x86"
                    else -> abi
                }
            }
            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize: Long? = null
            json.optJSONArray("assets")?.let { assets ->
                val candidates = mutableListOf<Triple<String, String, Long?>>()
                for (index in 0 until assets.length()) {
                    val asset = assets.optJSONObject(index) ?: continue
                    val name = asset.optString("name")
                    val candidate = asset.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && isTrustedDownloadUrl(candidate)) {
                        candidates += Triple(name, candidate, asset.optLong("size").takeIf { it > 0L })
                    }
                }
                apkUrl = candidates.firstOrNull { it.first.contains("universal", ignoreCase = true) }?.second
                    ?: candidates.firstOrNull { (name, _, _) -> abiTokens.any { token -> name.contains(token, ignoreCase = true) } }?.second
                    ?: candidates.firstOrNull()?.second
                val picked = candidates.firstOrNull { it.second == apkUrl }
                apkName = picked?.first
                apkSize = picked?.third
            }

            UpdateCheckResult.Available(
                UpdateInfo(
                    version = tag,
                    title = json.optString("name").ifBlank { "清风工具箱 v$tag" },
                    body = json.optString("body"),
                    downloadUrl = apkUrl,
                    releaseUrl = releaseUrl,
                    downloadSizeBytes = apkSize,
                    downloadFileName = apkName,
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            UpdateCheckResult.Failed(error.message?.takeIf { it.isNotBlank() } ?: "网络请求失败")
        }
    }

    /** 兼容旧调用点：仅当确实发现新版本时返回信息。 */
    suspend fun check(currentVersion: String): UpdateInfo? =
        (checkDetailed(currentVersion) as? UpdateCheckResult.Available)?.info

    /**
     * 并发请求 GitHub 官方 API 与全部公开加速 API，谁先返回有效 Release JSON 就用谁。
     * 之前串行尝试时，直连在部分网络下被限流/超时后要排队等好几秒才轮到镜像，
     * 冷启动自动检查看起来像“没有检测更新”；这里用线程池竞速 + 单条短超时，
     * 拿到首个成功响应立即返回，不等待慢线路超时结束。
     */
    private fun fetchLatest(): JSONObject {
        val endpoints = API_ENDPOINTS
        val executor = Executors.newFixedThreadPool(endpoints.size) { runnable ->
            Thread(runnable, "qf-update-probe").apply { isDaemon = true }
        }
        val completion = ExecutorCompletionService<Pair<String, Result<JSONObject>>>(executor)
        endpoints.forEach { endpoint ->
            completion.submit {
                val direct = endpoint == API_LATEST
                val attempt = runCatching {
                    fetchJson(
                        endpoint = endpoint,
                        connectTimeoutMs = if (direct) 2_500 else 3_000,
                        readTimeoutMs = if (direct) 4_000 else 5_500,
                    )
                }
                endpoint to attempt
            }
        }
        val failures = ArrayList<String>()
        try {
            var finished = 0
            while (finished < endpoints.size) {
                val (_, attempt) = completion.take().get()
                finished++
                val json = attempt.getOrNull()
                if (json != null && (json.has("tag_name") || json.has("assets"))) return json
                failures += attempt.exceptionOrNull()?.message
                    ?: if (json == null) "返回为空" else "返回内容不是 Release JSON"
            }
            throw IllegalStateException(
                failures.lastOrNull()?.takeIf { it.isNotBlank() }
                    ?: "直连与加速线路均无法访问 GitHub Release"
            )
        } finally {
            executor.shutdownNow()
        }
    }

    private fun fetchJson(endpoint: String, connectTimeoutMs: Int, readTimeoutMs: Int): JSONObject {
        val connection = (URI(endpoint).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            requestMethod = "GET"
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("Cache-Control", "no-cache")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = runCatching { connection.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull()
                throw IllegalStateException(
                    when (code) {
                        403, 429 -> "GitHub API 请求次数受限，请稍后再试"
                        404 -> "更新仓库暂未发布 Release"
                        else -> "GitHub API HTTP $code${detail?.take(180)?.let { "：$it" }.orEmpty()}"
                    }
                )
            }
            val payload = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONObject(payload)
        } finally {
            connection.disconnect()
        }
    }

    private fun isTrustedReleaseUrl(value: String): Boolean = runCatching {
        val url = URI(value)
        url.scheme.equals("https", true) && url.host.equals("github.com", true) &&
            url.path.startsWith("/$REPO/releases/")
    }.getOrDefault(false)

    private fun isTrustedDownloadUrl(value: String): Boolean = runCatching {
        val url = URI(value)
        url.scheme.equals("https", true) && url.host.lowercase(Locale.ROOT) in setOf(
            "github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com"
        )
    }.getOrDefault(false)

    private data class ParsedVersion(
        val core: List<Long>,
        val prerelease: List<String>?,
    )

    private fun parseVersion(value: String): ParsedVersion? = runCatching {
        val normalized = value.trim().removePrefix("v").removePrefix("V").substringBefore('+')
        if (normalized.isBlank()) return null
        val sections = normalized.split('-', limit = 2)
        val coreParts = sections.first().split('.')
        if (coreParts.isEmpty() || coreParts.any { part -> part.isBlank() || part.any { !it.isDigit() } }) return null
        val core = coreParts.map { it.toLongOrNull() ?: return null }
        val prerelease = sections.getOrNull(1)?.split('.')?.also { parts ->
            if (parts.any(String::isBlank)) return null
        }
        ParsedVersion(core, prerelease)
    }.getOrNull()

    /** SemVer 风格比较：支持 2.10 > 2.9、2.3 == 2.3.0，正式版高于同核心版本的预发布版。 */
    fun compareVersion(a: String, b: String): Int {
        val left = parseVersion(a) ?: return a.compareTo(b, ignoreCase = true)
        val right = parseVersion(b) ?: return a.compareTo(b, ignoreCase = true)
        val coreLength = maxOf(left.core.size, right.core.size)
        for (index in 0 until coreLength) {
            val l = left.core.getOrElse(index) { 0L }
            val r = right.core.getOrElse(index) { 0L }
            if (l != r) return l.compareTo(r)
        }

        val leftPre = left.prerelease
        val rightPre = right.prerelease
        if (leftPre == null && rightPre == null) return 0
        if (leftPre == null) return 1
        if (rightPre == null) return -1

        val identifierCount = minOf(leftPre.size, rightPre.size)
        for (index in 0 until identifierCount) {
            val l = leftPre[index]
            val r = rightPre[index]
            val ln = l.toLongOrNull()
            val rn = r.toLongOrNull()
            val result = when {
                ln != null && rn != null -> ln.compareTo(rn)
                ln != null -> -1
                rn != null -> 1
                else -> l.compareTo(r, ignoreCase = true)
            }
            if (result != 0) return result
        }
        return leftPre.size.compareTo(rightPre.size)
    }
}
