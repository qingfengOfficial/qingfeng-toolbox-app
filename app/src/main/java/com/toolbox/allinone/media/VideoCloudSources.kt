package com.toolbox.allinone.media

import android.content.Context
import android.util.LruCache
import com.toolbox.allinone.update.AccelRoute
import com.toolbox.allinone.update.GithubAccel
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import com.toolbox.allinone.update.GithubAccelProbeHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.security.MessageDigest

/**
 * R157：云端影视源（与云端音源同一套设计）。
 *
 * - 清单和脚本都放在 GitHub（qingfeng-video-sources），应用不内置脚本字节；
 * - 清单按 added 日期倒序列出，用户自己选要获取哪一个；进入视频模块时若还没装会弹提醒；
 * - 下载走 GithubAccel（先弹窗展示每条加速线路延迟，自动选最低延迟，失败换下一条）；
 * - 更新只按脚本内容 SHA-256 判定，不按版本号（上游原地改脚本也能识别）；
 * - 脚本是 Python TVBox Spider，由 Chaquopy 运行时直接加载执行，9 个默认源随脚本更新。
 */
internal data class VideoCloudSource(
    val id: String,
    val name: String,
    val version: String,
    val date: String,
    val added: String,
    val runtime: String,
    val author: String,
    val license: String,
    val note: String,
    val urls: List<String>,
    val sha256: String?,
    val size: Long,
    val recommended: Boolean,
    val sourceTags: List<String>,
    val risk: String = "",
)

internal data class VideoCloudCatalog(
    val sources: List<VideoCloudSource>,
    val fromRemote: Boolean,
    val message: String? = null,
    val origin: String = "",
    val updated: String = "",
    val fetchedAt: Long = 0L,
    val forced: Boolean = false,
    /** 与云端音源一致：远端清单必须通过分离签名校验，失败回退内置兜底。 */
    val signature: MusicCloudSignature.Result = MusicCloudSignature.Result.SIGNED,
)

internal enum class VideoCloudState {
    NOT_INSTALLED,
    INSTALLED,
    CONTENT_CHANGED,
}

internal object VideoCloudSources {
    const val KIND = "KISHUTO"
    private const val SCHEME = "kishuto"
    private const val ID_PREFIX = "video_cloud_"
    private const val PREFS = "video_cloud_sources_v1"
    private const val KEY_ACTIVE_ID = "active_id"
    private const val KEY_INSTALLED = "installed_json"
    private const val KEY_INSTALLED_LIST = "installed_list_json"
    private const val KEY_CATALOG_SHA = "catalog_sha256"
    private const val KEY_CATALOG_UPDATED = "catalog_updated"
    private const val KEY_SNOOZE_UNTIL = "prompt_snooze_until"
    private const val SNOOZE_DAYS = 3L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    private const val RAW_BASE = "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-video-sources/main/"
    private const val JSD_BASE = "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-video-sources@main/"

    val CATALOG_URLS: List<String> = listOf(
        RAW_BASE + "video-sources.json",
        JSD_BASE + "video-sources.json",
    )

    const val PURGE_URL: String =
        "https://purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-video-sources@main/video-sources.json"

    private const val YF_URL_1 = RAW_BASE + "sources/kishuto-yfusion1-20261129.py"
    private const val YF_URL_2 = JSD_BASE + "sources/kishuto-yfusion1-20261129.py"
    private const val K4_URL_1 = RAW_BASE + "sources/kishuto-kish4-20261122.py"
    private const val K4_URL_2 = JSD_BASE + "sources/kishuto-kish4-20261122.py"

    /** 兜底清单只记 URL 与哈希，不含脚本字节；云端清单取不到时仍能列出可获取项。 */
    val FALLBACK: List<VideoCloudSource> = listOf(
        VideoCloudSource(
            id = "kishuto-yfusion1",
            name = "Kishuto 九源融合版（影探4K·终极融合）",
            version = "20261129.yfusion1",
            date = "2026-11-29",
            added = "2026-12-29",
            runtime = "python",
            author = "Kishuto",
            license = "未声明（仅作个人测试）",
            note = "2026-11-29 融合版：9 个一级源 + 画质分档 + 10bit/假4K 换线 + 首片体检 + 换源抢答。默认源最全，推荐优先使用。",
            urls = listOf(YF_URL_1, YF_URL_2),
            sha256 = "cf7410c34d83c1cd09c4385a858a61656fda5e3cf0d00aa0008dc3488b890e5f",
            size = 876612L,
            recommended = true,
            sourceTags = listOf("影探", "小山", "咕噜", "橘汁", "四源4K", "河豚", "片帝", "未来4K", "找剧"),
        ),
        VideoCloudSource(
            id = "kishuto-kish4",
            name = "Kishuto 九源精简稳定版",
            version = "20261122.kish4",
            date = "2026-11-22",
            added = "2026-12-29",
            runtime = "python",
            author = "Kishuto",
            license = "未声明（仅作个人测试）",
            note = "2026-11-22 精简稳定版：同样 9 个源，逻辑更轻，适合作为融合版异常时的备用脚本。",
            urls = listOf(K4_URL_1, K4_URL_2),
            sha256 = "72888555764a1b2e93793d384d45ccdddf2f84c849a0c0f8d0472c8b3d4780e4",
            size = 690236L,
            recommended = false,
            sourceTags = listOf("影探", "小山", "咕噜", "橘汁", "四源4K", "河豚", "片帝", "未来4K", "找剧"),
        ),
    )

    @Volatile private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context = appContext
        ?: throw IllegalStateException("影视源运行时尚未初始化")

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun scriptDir(context: Context): File = File(context.filesDir, "video_sources").apply { mkdirs() }

    private fun scriptFile(context: Context, id: String): File {
        val safe = id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
        return File(scriptDir(context), "$safe.py")
    }

    fun sourceIdFor(cloudId: String): String =
        if (cloudId.startsWith(ID_PREFIX)) cloudId else ID_PREFIX + cloudId

    fun sortedByDate(sources: List<VideoCloudSource>): List<VideoCloudSource> =
        sources.sortedWith(
            compareByDescending<VideoCloudSource> { normalizeDate(it.added) }
                .thenByDescending { normalizeDate(it.date) }
                .thenByDescending { it.recommended }
        )

    private fun normalizeDate(raw: String): String =
        raw.trim().takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: ""

    // ==================== 清单读取 / 解析 ====================

    suspend fun loadCatalog(context: Context): VideoCloudCatalog = readCatalog(context, force = false)

    suspend fun refreshCatalog(context: Context): VideoCloudCatalog = readCatalog(context, force = true)

    /**
     * 显式刷新：先弹 GitHub 加速探活弹窗（与云端音源/脚本下载同一套体验），
     * 再用探活结果里的最低延迟线路读取清单；用户取消探活时不落兜底清单。
     * 首次进入视频模块的自动读取仍走静默探活，避免与「还没有影视源」提醒叠两层弹窗。
     */
    suspend fun refreshCatalogWithProbe(
        context: Context,
        title: String = "云端影视源加速线路",
        subtitle: String = "读取云端影视源清单前先探测各 GitHub 加速地址延迟，自动选择最低延迟线路",
    ): VideoCloudCatalog {
        val primary = CATALOG_URLS.first()
        val routes = runCatching {
            GithubAccelProbeHub.probeWithDialog(
                rawUrl = primary,
                title = title,
                subtitle = subtitle,
                actionHint = "即将读取云端影视源清单；如需中止请点右侧「取消」。",
            )
        }.getOrElse { error ->
            if (error is GithubAccelProbeCancelledException) throw error
            emptyList()
        }
        return readCatalog(context, force = true, preRanked = routes.takeIf { it.isNotEmpty() })
    }

    private suspend fun readCatalog(
        context: Context,
        force: Boolean,
        preRanked: List<AccelRoute>? = null,
    ): VideoCloudCatalog {
        val primary = CATALOG_URLS.first()
        var purgeOk = false
        if (force) {
            purgeOk = runCatching { MusicSourceStore.fetchUrlText(PURGE_URL).text?.contains("finished") == true }
                .getOrDefault(false)
        }
        // 统一走 GitHubAccel 探活排序（所有加速前缀 + 官方直连）。
        // 旧实现强制刷新时把 jsDelivr 插到最前，导致「加载云端源」绕过 GitHub 加速、优先打 jsDelivr。
        val ranked = when {
            preRanked != null -> preRanked
            else -> runCatching { GithubAccel.rank(primary, force) }.getOrDefault(emptyList())
        }
        val ordered = ranked.map { it.url }.ifEmpty { listOf(primary) }
        val usable = ranked.filter { it.usable }.map { it.url }
        val lines = buildList {
            // 探活可用线路按延迟从低到高优先；失败线路保留在后面兜底；jsDelivr 只作为最后备选。
            addAll(usable)
            addAll(ordered)
            addAll(CATALOG_URLS.drop(1))
        }.distinct()
        val previousSha = prefs(context).getString(KEY_CATALOG_SHA, null)
        var lastError: String? = null
        for (url in lines) {
            val target = withCacheBuster(url, force)
            val text = MusicSourceStore.fetchUrlText(target).text
            if (text.isNullOrBlank()) {
                lastError = "线路无内容 @ " + hostOf(target)
                continue
            }
            val parsed = parseCatalogDocument(text)
            if (parsed.first.isEmpty()) {
                lastError = "云端清单格式无法识别 @ " + hostOf(target)
                continue
            }
            // 与音乐音源生态一致：远端清单要求分离签名（video-sources.json.sig），fail closed。
            // sha256 只能证明脚本与清单一致，签名才能证明清单本身来自仓库主人。
            val signature = MusicCloudSignature.verify(text, fetchCatalogText(signedUrl(target)))
            if (signature != MusicCloudSignature.Result.SIGNED) {
                lastError = "清单" + MusicCloudSignature.label(signature) + " @ " + hostOf(target)
                continue
            }
            val origin = originLabel(url)
            val sha = sha256Hex(text)
            val unchanged = !previousSha.isNullOrBlank() && sha == previousSha
            val message = if (force && unchanged) {
                "强制刷新后清单内容与上次完全一致（updated=" + parsed.second.ifBlank { "未标注" } +
                    "，命中 $origin）" + if (purgeOk) "；已请求 jsDelivr 清缓存" else "；jsDelivr 清缓存请求未成功"
            } else null
            prefs(context).edit()
                .putString(KEY_CATALOG_UPDATED, parsed.second)
                .putString(KEY_CATALOG_SHA, sha)
                .apply()
            return VideoCloudCatalog(
                sources = parsed.first,
                fromRemote = true,
                message = message,
                origin = origin,
                updated = parsed.second,
                fetchedAt = System.currentTimeMillis(),
                forced = force,
                signature = signature,
            )
        }
        return VideoCloudCatalog(
            sources = FALLBACK,
            fromRemote = false,
            message = "云端清单不可用（" + (lastError ?: "网络异常") + "），已用随版本兜底清单",
            origin = "兜底（代码内置）",
            fetchedAt = System.currentTimeMillis(),
            forced = force,
            signature = MusicCloudSignature.Result.SIGNED,
        )
    }

    private fun withCacheBuster(url: String, force: Boolean): String {
        if (!force) return url
        val sep = if (url.contains('?')) '&' else '?'
        return url + sep + "nocache=" + (System.currentTimeMillis() / 1000L)
    }

    /** 签名地址后缀必须插在查询串之前，与音乐云端清单同口径。 */
    private fun signedUrl(url: String): String {
        val query = url.indexOf('?')
        val suffix = MusicCloudSignature.SIGNATURE_SUFFIX
        return if (query < 0) url + suffix else url.substring(0, query) + suffix + url.substring(query)
    }

    private suspend fun fetchCatalogText(url: String): String? =
        MusicSourceStore.fetchUrlText(url).text

    fun parseCatalogDocument(text: String): Pair<List<VideoCloudSource>, String> {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList<VideoCloudSource>() to ""
        return parseCatalog(root) to root.optString("updated").trim()
    }

    private fun parseCatalog(root: JSONObject): List<VideoCloudSource> {
        val array = root.optJSONArray("sources") ?: return emptyList()
        val out = mutableListOf<VideoCloudSource>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val rawId = item.optString("id").trim()
            val name = item.optString("name").trim()
            if (rawId.isBlank() || name.isBlank()) continue
            val urls = buildList {
                item.optJSONArray("urls")?.let { arr ->
                    for (j in 0 until arr.length()) {
                        val u = arr.optString(j).trim()
                        if (u.startsWith("https://") || u.startsWith("http://")) add(u)
                    }
                }
            }
            if (urls.isEmpty()) continue
            val tags = buildList {
                item.optJSONArray("sourceTags")?.let { arr ->
                    for (j in 0 until arr.length()) {
                        val tag = arr.optString(j).trim()
                        if (tag.isNotBlank()) add(tag)
                    }
                }
            }
            out.add(
                VideoCloudSource(
                    id = rawId.removePrefix(ID_PREFIX),
                    name = name,
                    version = item.optString("version").ifBlank { "1.0" },
                    date = item.optString("date").trim(),
                    added = item.optString("added").trim(),
                    runtime = item.optString("runtime").ifBlank { "python" },
                    author = item.optString("author").ifBlank { "未知作者" },
                    license = item.optString("license").ifBlank { "未声明" },
                    note = item.optString("note"),
                    urls = urls,
                    sha256 = item.optString("sha256").trim().lowercase().ifBlank { null },
                    size = item.optLong("size", 0L),
                    recommended = item.optBoolean("recommended", false),
                    sourceTags = tags,
                    risk = item.optString("risk").trim(),
                )
            )
        }
        return out
    }

    fun catalogLine(catalog: VideoCloudCatalog): String {
        val origin = catalog.origin.ifBlank { "未知线路" }
        val updated = catalog.updated.ifBlank { "未标注" }
        val time = if (catalog.fetchedAt <= 0L) "-"
        else java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date(catalog.fetchedAt))
        val signature = if (catalog.fromRemote) MusicCloudSignature.label(catalog.signature) else "内置兜底（无需签名）"
        return "清单：$origin · 更新于 $updated · 读取于 $time · $signature"
    }

    fun originLabel(url: String): String {
        val host = hostOf(url)
        return when {
            host.equals("raw.githubusercontent.com", true) -> "GitHub raw 直连"
            host.contains("jsdelivr", true) -> "jsDelivr"
            host.contains("githubusercontent", true) || host.contains("github.com", true) -> "GitHub $host"
            else -> "$host（GitHub 加速）"
        }
    }

    // ==================== 本机安装 / 状态 / 下载 ====================

    private data class InstalledMeta(
        val id: String,
        val name: String,
        val version: String,
        val date: String,
        val added: String,
        val author: String,
        val license: String,
        val note: String,
        val sourceTags: List<String>,
        val urls: List<String>,
        val sha256: String,
        val installedAt: Long,
        val risk: String = "",
    ) {
        fun toCloudSource(): VideoCloudSource {
            val resolvedUrls = urls.ifEmpty { FALLBACK.firstOrNull { it.id == id }?.urls.orEmpty() }
            return VideoCloudSource(
                id = id, name = name, version = version, date = date, added = added,
                runtime = "python", author = author, license = license, note = note,
                urls = resolvedUrls, sha256 = sha256.ifBlank { null }, size = 0L, recommended = false,
                sourceTags = sourceTags, risk = risk,
            )
        }

        fun toApiSource(): VideoApiSource = VideoApiSource(
            id = sourceIdFor(id),
            name = (if (id.startsWith("local_")) "本地·" else "云端·") + name,
            kind = KIND,
            endpoint = "$SCHEME://$id",
            listPath = "list",
            titlePath = "vod_name",
            urlPath = "vod_id",
            coverPath = "vod_pic",
            descriptionPath = "vod_remarks",
        )
    }

    private fun parseInstalledMeta(obj: JSONObject): InstalledMeta? {
        val id = obj.optString("id").trim().ifBlank { return null }
        val tags = buildList {
            obj.optJSONArray("sourceTags")?.let { arr ->
                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        val urls = buildList {
            obj.optJSONArray("urls")?.let { arr ->
                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        return InstalledMeta(
            id = id,
            name = obj.optString("name"),
            version = obj.optString("version"),
            date = obj.optString("date"),
            added = obj.optString("added"),
            author = obj.optString("author"),
            license = obj.optString("license"),
            note = obj.optString("note"),
            sourceTags = tags,
            urls = urls,
            sha256 = obj.optString("sha256"),
            installedAt = obj.optLong("installedAt", 0L),
            risk = obj.optString("risk"),
        )
    }

    private fun metaToJson(meta: InstalledMeta): JSONObject = JSONObject()
        .put("id", meta.id)
        .put("name", meta.name)
        .put("version", meta.version)
        .put("date", meta.date)
        .put("added", meta.added)
        .put("author", meta.author)
        .put("license", meta.license)
        .put("note", meta.note)
        .put("sourceTags", JSONArray(meta.sourceTags))
        .put("urls", JSONArray(meta.urls))
        .put("sha256", meta.sha256)
        .put("installedAt", meta.installedAt)
        .put("risk", meta.risk)

    /**
     * 与音乐音源生态一致：可同时安装多条云端影视源（脚本文件各自独立），active_id 只标记「主源」，
     * 其余已安装源仍参与聚合搜索；旧版单个 installed_json 首次读取时自动迁移。
     */
    private fun installedMetas(context: Context): List<InstalledMeta> = runCatching {
        val rawList = prefs(context).getString(KEY_INSTALLED_LIST, null)
        if (!rawList.isNullOrBlank()) {
            val arr = JSONArray(rawList)
            return@runCatching buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(::parseInstalledMeta)?.let(::add)
                }
            }
        }
        val legacy = prefs(context).getString(KEY_INSTALLED, null)
            ?.let { runCatching { parseInstalledMeta(JSONObject(it)) }.getOrNull() }
        if (legacy != null) {
            saveInstalledMetas(context, listOf(legacy))
            prefs(context).edit().remove(KEY_INSTALLED).apply()
            listOf(legacy)
        } else emptyList()
    }.getOrDefault(emptyList())

    private fun saveInstalledMetas(context: Context, metas: List<InstalledMeta>) {
        val arr = JSONArray()
        metas.forEach { arr.put(metaToJson(it)) }
        prefs(context).edit()
            .putString(KEY_INSTALLED_LIST, arr.toString())
            .remove(KEY_INSTALLED)
            .apply()
    }

    private fun upsertInstalledMeta(context: Context, meta: InstalledMeta, list: List<InstalledMeta> = installedMetas(context)) {
        val next = list.filterNot { it.id == meta.id } + meta
        saveInstalledMetas(context, next)
    }

    /** 指定 id 的云端影视源元信息（脚本文件存在才返回）。 */
    fun installedCloud(context: Context, id: String): VideoCloudSource? =
        installedMetas(context).firstOrNull { it.id == id && scriptFile(context, it.id).isFile }?.toCloudSource()

    private fun installedMetaOf(context: Context, id: String): InstalledMeta? =
        installedMetas(context).firstOrNull { it.id == id }

    /** 全部已安装云端影视源（与音乐已装 LX 源列表对应）。 */
    fun installedClouds(context: Context): List<VideoCloudSource> =
        installedMetas(context).filter { scriptFile(context, it.id).isFile }.map { it.toCloudSource() }

    fun activeMeta(context: Context): VideoCloudSource? {
        val metas = installedMetas(context).filter { scriptFile(context, it.id).isFile }
        if (metas.isEmpty()) return null
        val active = activeId(context)
        return (metas.firstOrNull { it.id == active } ?: metas.first()).toCloudSource()
    }

    fun activeId(context: Context): String = prefs(context).getString(KEY_ACTIVE_ID, "").orEmpty()

    fun activeScriptFile(context: Context): File? {
        val meta = installedMetas(context).firstOrNull { it.id == activeId(context) } ?: return null
        return scriptFile(context, meta.id).takeIf { it.isFile }
    }

    fun activeScriptText(context: Context): String? =
        activeScriptFile(context)?.let { runCatching { it.readText(Charsets.UTF_8) }.getOrNull() }

    fun scriptText(context: Context, id: String): String? =
        scriptFile(context, id).takeIf { it.isFile }?.let { runCatching { it.readText(Charsets.UTF_8) }.getOrNull() }

    /** 内容哈希记忆化（同音乐 MusicCloudSources.contentSha）：列表重组时避免反复读 800KB 脚本。 */
    private val shaMemo = LruCache<String, String>(8)

    fun installedSha(context: Context, id: String): String? {
        val file = scriptFile(context, id)
        if (!file.isFile) return null
        val key = id + "|" + file.lastModified() + "|" + file.length()
        shaMemo.get(key)?.let { return it }
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        val sha = sha256Hex(text)
        shaMemo.put(key, sha)
        return sha
    }

    fun stateOf(context: Context, cloud: VideoCloudSource): VideoCloudState {
        val local = installedSha(context, cloud.id) ?: return VideoCloudState.NOT_INSTALLED
        val expected = cloud.sha256?.trim()?.lowercase()
        return if (!expected.isNullOrBlank() && local != expected) VideoCloudState.CONTENT_CHANGED
        else VideoCloudState.INSTALLED
    }

    fun isActive(context: Context, cloud: VideoCloudSource): Boolean =
        activeId(context) == cloud.id && scriptFile(context, cloud.id).isFile

    fun activeApiSource(context: Context): VideoApiSource? = activeMeta(context)?.let { cloud ->
        installedMetaOf(context, cloud.id)?.toApiSource()
    }

    /** 所有已安装云端源都进入视频源列表（主源排最前）；聚合搜索会同时用它们。 */
    fun installedApiSources(context: Context): List<VideoApiSource> {
        val active = activeId(context)
        return installedMetas(context)
            .filter { scriptFile(context, it.id).isFile }
            .sortedBy { if (it.id == active) 0 else 1 }
            .map { it.toApiSource() }
    }

    fun isCloudSource(source: VideoApiSource?): Boolean =
        source != null && (source.kind == KIND || source.endpoint.startsWith("$SCHEME://", ignoreCase = true))

    fun cloudIdFromSource(source: VideoApiSource?): String? {
        if (source == null) return null
        val endpoint = source.endpoint.trim()
        if (endpoint.startsWith("$SCHEME://", ignoreCase = true)) {
            val id = endpoint.substring("$SCHEME://".length).substringBefore('?').substringBefore('/').trim()
            if (id.isNotBlank()) return id
        }
        return null
    }

    fun activate(context: Context, cloud: VideoCloudSource): Boolean {
        if (!scriptFile(context, cloud.id).isFile) return false
        val list = installedMetas(context)
        val meta = list.firstOrNull { it.id == cloud.id } ?: InstalledMeta(
            id = cloud.id, name = cloud.name, version = cloud.version, date = cloud.date,
            added = cloud.added, author = cloud.author, license = cloud.license, note = cloud.note,
            sourceTags = cloud.sourceTags, urls = cloud.urls, sha256 = installedSha(context, cloud.id).orEmpty(),
            installedAt = System.currentTimeMillis(), risk = cloud.risk,
        )
        upsertInstalledMeta(context, meta, list)
        prefs(context).edit().putString(KEY_ACTIVE_ID, cloud.id).apply()
        KishutoVideoRuntime.invalidate()
        return true
    }

    fun removeInstalled(context: Context, cloud: VideoCloudSource): Boolean {
        val file = scriptFile(context, cloud.id)
        val existed = file.exists()
        if (existed) runCatching { file.delete() }
        val list = installedMetas(context)
        val removedMeta = list.any { it.id == cloud.id }
        val remaining = list.filterNot { it.id == cloud.id }
        saveInstalledMetas(context, remaining)
        val editor = prefs(context).edit()
        if (activeId(context) == cloud.id) {
            val next = remaining.firstOrNull { scriptFile(context, it.id).isFile }?.id
            if (next != null) editor.putString(KEY_ACTIVE_ID, next) else editor.remove(KEY_ACTIVE_ID)
        }
        editor.apply()
        if (existed || removedMeta) KishutoVideoRuntime.invalidate()
        return existed || removedMeta
    }

    fun candidateUrls(source: VideoCloudSource): List<String> =
        source.urls.flatMap { url -> GithubAccel.candidates(url).map { it.url } }.distinct()

    suspend fun install(
        context: Context,
        cloud: VideoCloudSource,
        probeTemplate: List<AccelRoute>? = null,
        activateAfter: Boolean = true,
    ): Result<VideoCloudSource> = withContext(Dispatchers.IO) {
        // 与音乐 install 一致：清单哈希与本机内容一致时不重复下载（也不重复弹探活）。
        val expectedCloudSha = cloud.sha256?.trim()?.lowercase()
        val currentSha = installedSha(context, cloud.id)
        if (!expectedCloudSha.isNullOrBlank() && currentSha != null && currentSha == expectedCloudSha) {
            if (activateAfter) activate(context, cloud)
            return@withContext Result.success(cloud.copy(sha256 = currentSha))
        }
        val errors = mutableListOf<String>()
        var template = probeTemplate
        val ordered = mutableListOf<String>()
        for (raw in cloud.urls) {
            if (GithubAccel.isAccelerable(raw)) {
                val current = template
                val routes = if (current == null) {
                    try {
                        GithubAccelProbeHub.probeWithDialog(
                            rawUrl = raw,
                            title = "云端影视源加速线路",
                            subtitle = "获取「${cloud.name}」前先探测各加速地址延迟，自动选择最低延迟线路",
                        ).also { template = it }
                    } catch (cancelled: GithubAccelProbeCancelledException) {
                        return@withContext Result.failure(IllegalStateException("已取消从云端获取"))
                    }
                } else {
                    GithubAccel.applyRanking(raw, current)
                }
                ordered += routes.map { it.url }
            } else {
                ordered += GithubAccel.orderedUrls(raw)
            }
        }
        for (url in ordered.distinct()) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val fetched = MusicSourceStore.fetchUrlText(url)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val text = fetched.text
            if (text.isNullOrBlank()) {
                errors += (fetched.error ?: "空内容") + " @ " + hostOf(url)
                continue
            }
            if (text.length > 4 * 1024 * 1024) {
                errors += "脚本超过 4 MB 上限 @ " + hostOf(url)
                continue
            }
            val expected = cloud.sha256?.trim()?.lowercase()
            if (!expected.isNullOrBlank() && sha256Hex(text) != expected) {
                errors += "内容校验失败（上游可能已改动）@ " + hostOf(url)
                continue
            }
            if (!text.contains("class Spider") && !text.contains("def searchContent")) {
                errors += "不是可用的 TVBox Spider 脚本 @ " + hostOf(url)
                continue
            }
            runCatching {
                scriptFile(context, cloud.id).writeText(text, Charsets.UTF_8)
            }.onFailure {
                errors += "保存脚本失败：${it.message?.take(60)}"
                continue
            }
            val meta = InstalledMeta(
                id = cloud.id, name = cloud.name, version = cloud.version, date = cloud.date,
                added = cloud.added, author = cloud.author, license = cloud.license, note = cloud.note,
                sourceTags = cloud.sourceTags, urls = cloud.urls, sha256 = sha256Hex(text),
                installedAt = System.currentTimeMillis(), risk = cloud.risk,
            )
            upsertInstalledMeta(context, meta)
            if (activateAfter) {
                prefs(context).edit().putString(KEY_ACTIVE_ID, cloud.id).apply()
            }
            KishutoVideoRuntime.invalidate()
            return@withContext Result.success(cloud.copy(sha256 = meta.sha256, size = text.toByteArray(Charsets.UTF_8).size.toLong()))
        }
        val detail = errors.take(3).joinToString("；")
        Result.failure(IllegalStateException("云端获取失败（已试 ${ordered.distinct().size} 条线路）：$detail"))
    }

    /**
     * 导入本地 Python 影视源脚本（TVBox Spider 格式：class Spider / def searchContent）。
     * 只保存到应用私有目录并登记为本机来源，不联网；导入后可选设为主源，可在「已保存的接口」中测试或删除。
     */
    suspend fun importLocalScript(
        context: Context,
        displayName: String,
        scriptText: String,
        activateAfter: Boolean = true,
    ): Result<VideoCloudSource> = withContext(Dispatchers.IO) {
        val text = scriptText.trim().removePrefix("\uFEFF")
        if (text.isBlank()) return@withContext Result.failure(IllegalStateException("Python 脚本内容为空"))
        if (text.length > 4 * 1024 * 1024) return@withContext Result.failure(IllegalStateException("Python 脚本超过 4 MB 上限"))
        if (!text.contains("class Spider") && !text.contains("def searchContent")) {
            return@withContext Result.failure(IllegalStateException("不是可用的 TVBox Spider 脚本（需包含 class Spider 或 def searchContent）"))
        }
        val cleanName = displayName.substringBeforeLast('.').trim().ifBlank { "本地 Python 影视源" }.take(60)
        val id = "local_" + System.currentTimeMillis().toString(36) + "_" + kotlin.random.Random.nextInt(1000, 9999)
        val sha = sha256Hex(text)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA).format(java.util.Date())
        runCatching { scriptFile(context, id).writeText(text, Charsets.UTF_8) }
            .onFailure { return@withContext Result.failure(IllegalStateException("保存脚本失败：${it.message ?: "无法写入文件"}")) }
        val meta = InstalledMeta(
            id = id, name = cleanName, version = "本地导入", date = today, added = today,
            author = "本地导入", license = "用户本地脚本", note = "从本机导入的 Python 影视源脚本",
            sourceTags = listOf("本地导入"), urls = emptyList(), sha256 = sha,
            installedAt = System.currentTimeMillis(),
            risk = "本地 Python 脚本具备执行与联网能力，请确认来源可信并仅访问你有权使用的内容",
        )
        upsertInstalledMeta(context, meta)
        if (activateAfter) prefs(context).edit().putString(KEY_ACTIVE_ID, id).apply()
        KishutoVideoRuntime.invalidate()
        Result.success(meta.toCloudSource())
    }

    /** 回滚到代码内置兜底条目（同音乐 rollbackToFallback）：云端清单被改坏或被升级到异常内容时的退路。 */
    suspend fun rollbackToFallback(context: Context, cloud: VideoCloudSource): Result<VideoCloudSource> {
        val builtin = FALLBACK.firstOrNull { it.id == cloud.id }
            ?: return Result.failure(IllegalStateException("内置兜底清单里没有「${cloud.name}」；可移除后重新获取。"))
        // 显式回滚：跳过同哈希短路，强制重下兜底脚本。
        val installed = installedSha(context, cloud.id)
        if (installed != null && builtin.sha256 != null && installed == builtin.sha256) {
            return Result.success(builtin)
        }
        return install(context, builtin, null, activateAfter = false)
    }

    suspend fun probeTemplateFor(
        sources: List<VideoCloudSource>,
        title: String = "云端影视源加速线路",
        subtitle: String = "下载前先探测各加速地址延迟，自动选择最低延迟线路",
    ): List<AccelRoute>? {
        val raw = sources.asSequence().flatMap { it.urls.asSequence() }
            .firstOrNull { GithubAccel.isAccelerable(it) } ?: return null
        return GithubAccelProbeHub.probeWithDialog(raw, title, subtitle)
    }

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun hostOf(url: String): String = runCatching { URI(url).host ?: url }.getOrDefault(url)

    // ==================== 进入视频模块的提醒节流 ====================

    fun snoozePrompt(context: Context) {
        prefs(context).edit().putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + SNOOZE_DAYS * DAY_MS).apply()
    }

    fun isPromptSnoozed(context: Context): Boolean {
        val until = prefs(context).getLong(KEY_SNOOZE_UNTIL, 0L)
        return until > 0L && System.currentTimeMillis() < until
    }

    fun mutePromptForever(context: Context) {
        prefs(context).edit().putLong(KEY_SNOOZE_UNTIL, Long.MAX_VALUE).apply()
    }

    suspend fun fetch(source: VideoApiSource, keyword: String, page: Int = 1): List<VideoEntry> =
        KishutoVideoRuntime.search(requireContext(), source, keyword, page)

    suspend fun detail(source: VideoApiSource, entry: VideoEntry): VideoEntry =
        KishutoVideoRuntime.detail(requireContext(), source, entry)

    suspend fun resolvePlayback(raw: String): ResolvedVideoPlayback =
        KishutoVideoRuntime.resolvePlayback(requireContext(), raw)

    // ==================== 延迟播放地址 ====================

    fun playUrl(flag: String, episodeId: String, cloudId: String = ""): String {
        val builder = android.net.Uri.Builder()
            .scheme(SCHEME).authority("play")
            .appendQueryParameter("f", flag)
            .appendQueryParameter("i", episodeId)
        if (cloudId.isNotBlank()) builder.appendQueryParameter("s", cloudId)
        return builder.build().toString()
    }

    fun isDeferredUrl(raw: String): Boolean =
        raw.startsWith("$SCHEME://play", ignoreCase = true)

    fun deferredLineFlag(raw: String): String = runCatching {
        android.net.Uri.parse(raw).getQueryParameter("f").orEmpty()
    }.getOrDefault("")
}

/**
 * 影视线路健康（学习音乐 MusicSourceScheduler/HealthManager 的简化版）：
 * 记录每条解析线路的成功/失败与冷却，详情页按健康分排序线路，播放时优先用健康线路。
 */
internal object VideoLineHealth {
    private const val PREFS = "video_line_health_v1"
    private const val KEY_STATS = "stats_json"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun read(context: Context): JSONObject = runCatching {
        JSONObject(prefs(context).getString(KEY_STATS, null) ?: "{}")
    }.getOrDefault(JSONObject())

    private fun keyOf(line: String): String = line.trim().take(80)

    fun recordSuccess(context: Context, line: String) {
        val key = keyOf(line)
        if (key.isBlank()) return
        val root = read(context)
        val item = root.optJSONObject(key) ?: JSONObject()
        item.put("ok", item.optInt("ok", 0) + 1)
        item.put("fail", 0)
        item.put("cooldownUntil", 0L)
        item.put("checkedAt", System.currentTimeMillis())
        root.put(key, item)
        prefs(context).edit().putString(KEY_STATS, root.toString()).apply()
    }

    fun recordFailure(context: Context, line: String, reason: String = "") {
        val key = keyOf(line)
        if (key.isBlank()) return
        val root = read(context)
        val item = root.optJSONObject(key) ?: JSONObject()
        val fail = (item.optInt("fail", 0) + 1).coerceAtMost(99)
        item.put("fail", fail)
        if (reason.isNotBlank()) item.put("lastReason", reason.take(60))
        item.put("cooldownUntil", System.currentTimeMillis() + (30_000L * fail).coerceAtMost(300_000L))
        item.put("checkedAt", System.currentTimeMillis())
        root.put(key, item)
        prefs(context).edit().putString(KEY_STATS, root.toString()).apply()
    }

    private fun score(root: JSONObject, line: String): Int {
        val item = root.optJSONObject(keyOf(line)) ?: return 0
        val cooling = item.optLong("cooldownUntil", 0L) > System.currentTimeMillis()
        val raw = item.optInt("ok", 0) - item.optInt("fail", 0) * 2
        return if (cooling) raw - 1000 else raw
    }

    /** 健康分高的线路在前；同分保持脚本原始顺序（稳定排序）。 */
    fun rank(context: Context, lines: List<VideoCmsLine>): List<VideoCmsLine> {
        if (lines.size <= 1) return lines
        val root = read(context)
        return lines.sortedWith(compareByDescending { score(root, it.name) })
    }

    fun summary(context: Context, line: String): String {
        val item = read(context).optJSONObject(keyOf(line)) ?: return "尚未使用"
        val ok = item.optInt("ok", 0)
        val fail = item.optInt("fail", 0)
        val cooling = item.optLong("cooldownUntil", 0L) > System.currentTimeMillis()
        return "成功 $ok / 失败 $fail" + if (cooling) " · 冷却中" else ""
    }
}
