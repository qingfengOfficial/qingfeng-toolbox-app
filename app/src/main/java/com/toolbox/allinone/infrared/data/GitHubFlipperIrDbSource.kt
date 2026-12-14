package com.toolbox.allinone.infrared.data

import android.content.Context
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.infrared.protocol.IrProtocolRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Runtime IR library source backed by the public Flipper-IRDB repository.
 * Only lightweight directory metadata is downloaded for search; individual
 * .ir files are fetched when the user imports a remote.
 */
class GitHubFlipperIrDbSource(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("toolbox_ir_library", Context.MODE_PRIVATE)
    private val cache = appContext.cacheDir.resolve("ir-library")

    companion object {
        const val DEFAULT_BASE = "https://api.github.com/repos/UberGuidoZ/Flipper-IRDB/contents/"
        const val RAW_BASE = "https://raw.githubusercontent.com/UberGuidoZ/Flipper-IRDB/main/"
        private const val USER_AGENT = "QingfengToolbox/1.0"
        private const val TREES_API = "https://api.github.com/repos/UberGuidoZ/Flipper-IRDB/git/trees/main?recursive=1"

        /** UI 分类 → 仓库真实顶层目录（Flipper-IRDB 真实目录是复数形式，缺失时原样透传） */
        private val CATEGORY_ALIAS = mapOf(
            "TV" to "TVs",
            "AC" to "ACs",
            "Projector" to "Projectors",
            "Fan" to "Fans",
        )

        private fun resolveCategory(category: String): String =
            CATEGORY_ALIAS[category.trim()] ?: category.trim()
    }

    private fun get(url: String, timeoutMs: Int = 12_000): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        return connection.inputStream.use { input -> BufferedReader(InputStreamReader(input)).use { it.readText() } }
    }

    private suspend fun cachedJson(key: String, url: String, ttlMs: Long = 6 * 60 * 60 * 1000L): String = withContext(Dispatchers.IO) {
        cache.mkdirs()
        val file = cache.resolve(key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")
        val now = System.currentTimeMillis()
        if (file.exists() && now - file.lastModified() < ttlMs) return@withContext file.readText()
        runCatching { get(url).also { file.writeText(it) } }.getOrElse {
            if (file.exists()) file.readText() else throw it
        }
    }

    suspend fun search(category: String, brandQuery: String = "", deviceQuery: String = ""): List<OnlineRemoteSummary> = withContext(Dispatchers.IO) {
        val rawCategory = category.trim().ifBlank { "TV" }
        val realCategory = resolveCategory(rawCategory)
        val tree = fetchFileTree()
        val result = mutableListOf<OnlineRemoteSummary>()
        tree.forEach { path ->
            if (result.size >= 80) return@forEach
            if (!path.startsWith("$realCategory/")) return@forEach
            if (!path.endsWith(".ir", ignoreCase = true)) return@forEach
            val brand = inferBrand(path, realCategory)
            val name = path.substringAfterLast('/').removeSuffix(".ir")
            val brandMatch = brandQuery.isBlank() || brand.contains(brandQuery, ignoreCase = true) || name.contains(brandQuery, ignoreCase = true)
            val deviceMatch = deviceQuery.isBlank() || name.contains(deviceQuery, ignoreCase = true)
            if (brandMatch && deviceMatch) {
                result += OnlineRemoteSummary(path, name, realCategory, brand)
            }
        }
        result.sortedBy { it.name.lowercase() }.take(80)
    }

    /**
     * 拉取仓库全量文件树（git trees API，1 个请求），只保留 .ir 文件路径。
     * 结果按 12 小时缓存，避免撞 GitHub 未认证 60 次/小时限流。
     */
    private suspend fun fetchFileTree(): List<String> = withContext(Dispatchers.IO) {
        val text = cachedJson("file_tree_main", TREES_API, ttlMs = 12 * 60 * 60 * 1000L)
        val root = JSONObject(text)
        val tree = root.optJSONArray("tree") ?: return@withContext emptyList()
        val paths = mutableListOf<String>()
        for (i in 0 until tree.length()) {
            val item = tree.optJSONObject(i)
            if (item?.optString("type") == "blob") {
                val p = item.optString("path")
                if (p.endsWith(".ir", ignoreCase = true)) paths += p
            }
        }
        paths
    }

    suspend fun load(summary: OnlineRemoteSummary): OnlineRemote = withContext(Dispatchers.IO) {
        // raw.githubusercontent.com 在当前网络不可达（HTTP 000），改走 api.github.com contents API + raw 响应头
        val text = getFileContent(summary.path)
        val buttons = parseIrFile(text, summary.path)
        OnlineRemote(summary.name, summary.category, summary.brand, summary.path, buttons)
    }

    /** 通过 contents API 拉取单个文件原文（Accept: application/vnd.github.raw，绕开被墙的 raw.githubusercontent.com） */
    private fun getFileContent(path: String): String {
        val url = DEFAULT_BASE + path.split('/').joinToString("/") { it.encodePath() }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", "application/vnd.github.raw")
        return connection.inputStream.use { input -> BufferedReader(InputStreamReader(input)).use { it.readText() } }
    }

    private fun parseIrFile(text: String, path: String): List<OnlineRemoteButton> {
        val blocks = text.split(Regex("\\n\\s*#(?:\\s*\\r?\\n|\\s+\\r?\\n)"))
        val result = mutableListOf<OnlineRemoteButton>()
        blocks.forEach { block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#") }
            val values = HashMap<String, String>()
            lines.forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) values[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
            }
            val name = values["name"] ?: return@forEach
            val type = values["type"] ?: return@forEach
            // parsed 块不写 frequency 字段，按协议定默认载波（SIRC=40k / RC6=36k / 其余 38k）
            val protoName = values["protocol"].orEmpty().uppercase()
            val freq = values["frequency"]?.toIntOrNull() ?: when {
                protoName.startsWith("SIRC") -> 40_000
                protoName == "RC6" || protoName == "RC5" -> 36_000
                else -> 38_000
            }
            val raw = values["data"]?.split(Regex("\\s+"))?.mapNotNull { it.toIntOrNull() }?.filter { it > 0 }?.toIntArray()
            when {
                type.equals("raw", ignoreCase = true) && raw != null && raw.isNotEmpty() -> result += OnlineRemoteButton(name, freq, raw, path)
                type.equals("parsed", ignoreCase = true) -> {
                    val rendered = IrProtocolRenderer.render(
                        values["protocol"].orEmpty(),
                        IrProtocolRenderer.parseHexBytes(values["address"].orEmpty()),
                        IrProtocolRenderer.parseHexBytes(values["command"].orEmpty())
                    )
                    if (rendered != null) result += OnlineRemoteButton(name, freq, rendered, path)
                }
            }
        }
        return result
    }

    private fun inferBrand(path: String, normalizedCategory: String): String {
        val parts = path.split('/')
        val index = parts.indexOf(normalizedCategory)
        return if (index >= 0) parts.getOrNull(index + 1) ?: "未知品牌" else parts.getOrNull(1) ?: "未知品牌"
    }

    private fun String.encodePath(): String = java.net.URLEncoder.encode(this, Charsets.UTF_8.name()).replace("+", "%20")

    fun rememberLastUpdate() { prefs.edit().putLong("last_update", System.currentTimeMillis()).apply() }

    fun lastUpdate(): Long = prefs.getLong("last_update", 0L)

    fun clearMetadataCache() {
        cache.listFiles()?.forEach { if (it.name.endsWith(".json")) runCatching { it.delete() } }
    }
}
