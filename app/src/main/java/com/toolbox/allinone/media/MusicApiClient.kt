/*
 * SPDX-License-Identifier: GPL-3.0-only
 * Catalog entity/search data-flow portions adapted from MeloX
 * (https://github.com/youshen2/MeloX), especially Core/Models/Music/MusicModels.swift
 * and Core/Networking/NeteaseAPI.swift. Android networking remains native Kotlin.
 */
package com.toolbox.allinone.media
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.ConcurrentHashMap

/**
 * 在线音源 API 客户端。
 *
 * 上层 UI 只依赖本适配层，不直接绑定某个第三方节点；因此可以在“直连通道 / 自建代理 /
 * NeteaseCloudMusicApi 兼容服务”之间切换。未登录状态覆盖发现、搜索、榜单、歌单、歌词、
 * 播放地址等核心能力；账号能力由兼容服务自行暴露。
 */
/** 搜索范围，映射 NeteaseCloudMusicApi 的 /cloudsearch type 参数。 */
enum class MusicSearchType(val code: Int, val title: String) {
    SONG(1, "单曲"),
    ALBUM(10, "专辑"),
    ARTIST(100, "歌手"),
    PLAYLIST(1000, "歌单")
}

object MusicApiClient {
    /**
     * 取链并发闸：搜索/播放连发时（列表自动连播），第三方音源接口（酷我/网易云/QQ）
     * 并发一多就限流返回空 → 兜底全部失败。限制同时取链数量；3 个槽位中至少留出 1 个给当前播放/手动音源切换。
     */
    private val urlGate = kotlinx.coroutines.sync.Semaphore(3)

    /**
     * 发现页竞速专用进程级 scope：不挂调用方协程。
     * 若用 withContext 的子协程，返回前会等子协程收尾，而取消无法打断阻塞 HttpURLConnection
     * → 4s 总闸实际形同虚设（旧实现）；独立 scope 下首达即返，慢平台自行超时收尾。
     */
    private val raceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 音乐日志：Logcat 打点 + 内存/文件收集（QFMUSIC），方便真机抓日志定位。 */
    fun logd(tag: String, msg: String) { MusicLog.d(tag, msg) }
    fun loge(tag: String, msg: String) { MusicLog.e(tag, msg) }

    /** 默认代理地址（可被用户在设置里覆盖） */
    const val DEFAULT_BASE = "https://zm.wwoyun.cn"
    /** 旧默认地址已 503；启动时迁移，避免老用户继续吃到死节点。 */
    private const val LEGACY_DEFAULT_BASE = "https://netease-cloud-music-api-eta-woad.vercel.app"
    /** 默认代理的备用节点：只在用户没改过地址时启用，避免把自建代理请求带到第三方。 */
    private val FALLBACK_BASES = listOf(
        "https://api.neteasemusic.davidblackcn.online",
    )
    /** 记住最近一次成功的托管节点，避免每次请求都先撞一遍 503 主节点。 */
    @Volatile
    private var lastGoodBase: String? = null
    /** 音乐源模式：网易云官方直连（默认，无需配置） */
    const val MODE_NETEASE_DIRECT = "netease_direct"
    /** 音乐源模式：自定义 API 代理（NeteaseCloudMusicApi 兼容） */
    const val MODE_CUSTOM_PROXY = "custom_proxy"

    /** 跨线程可见性：UI 写、IO 读（取链/补链在后台线程），必须 @Volatile（审查 P2-5） */
    @Volatile
    var baseUrl: String = DEFAULT_BASE
    /** 诊断/展示用：优先返回最近一次真正请求成功的托管节点，不泄露签名。 */
    fun activeBase(): String = lastGoodBase?.takeIf { it.isNotBlank() } ?: baseUrl
    @Volatile
    var sourceMode: String = MODE_NETEASE_DIRECT

    /** 全局 application context（ToolboxApp 注入，用于 LX 模式检测） */
    @Volatile
    var appContext: android.content.Context? = null

    /** LX 搜索结果缓存：网易云兼容 songId → LX 原生 id（hash/songmid），取链用 */
    private val lxSearchCache = java.util.concurrent.ConcurrentHashMap<Long, LxMusicResolver.LxSearchItem>()
    private const val MAX_LX_CACHE = 256
    /** 网易云/目录歌曲的元信息缓存：用户切换平台时必须能用歌名+歌手跨平台搜索，不能因缺 LX 项直接锁死网易云。 */
    private val catalogMetaCache = java.util.concurrent.ConcurrentHashMap<Long, LxMusicResolver.LxSearchItem>()
    private const val SONG_META_PREFIX = "song_meta_"

    /**
     * QQ 歌手/专辑目录：QQ 侧实体 id 是数字 singer_id / albumID，但接口要用字符串 mid。
     * 目录路由只传 Long catalogId，这里把 QQ 目录实体编码为负数（网易云目录 id 全为正数，不会冲突）：
     * `-(rawId * 10 + kind)`，kind=1 歌手、kind=2 专辑；mid/名称/封面写入 music_api prefs 以便进程重建后仍可打开。
     */
    private const val QQ_CATALOG_PREFIX = "qq_catalog_"
    private const val QQ_CATALOG_KIND_ARTIST = 1
    private const val QQ_CATALOG_KIND_ALBUM = 2
    private data class QqCatalogRef(
        val mid: String,
        val name: String = "",
        val coverUrl: String = "",
        val subtitle: String = "",
        val detail: String = "",
        val kind: Int = 0,
    )
    private val qqCatalogCache = java.util.concurrent.ConcurrentHashMap<Long, QqCatalogRef>()

    private fun qqCatalogId(rawId: Long, kind: Int): Long = -(rawId * 10L + kind)

    private fun qqCatalogKind(id: Long): Int = ((-id) % 10L).toInt()

    private fun rememberQqCatalog(context: Context?, id: Long, ref: QqCatalogRef) {
        qqCatalogCache[id] = ref
        val ctx = context ?: return
        val o = JSONObject().apply {
            put("mid", ref.mid)
            put("name", ref.name)
            put("coverUrl", ref.coverUrl)
            put("subtitle", ref.subtitle)
            put("detail", ref.detail)
            put("kind", ref.kind)
        }
        ctx.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .edit().putString("$QQ_CATALOG_PREFIX$id", o.toString()).apply()
    }

    private fun restoreQqCatalog(context: Context?, id: Long): QqCatalogRef? {
        qqCatalogCache[id]?.let { return it }
        val ctx = context ?: return null
        val raw = ctx.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .getString("$QQ_CATALOG_PREFIX$id", null) ?: return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val mid = o.optString("mid").takeIf { it.isNotBlank() } ?: return null
        val ref = QqCatalogRef(
            mid = mid,
            name = o.optString("name"),
            coverUrl = o.optString("coverUrl"),
            subtitle = o.optString("subtitle"),
            detail = o.optString("detail"),
            kind = o.optInt("kind", 0),
        )
        qqCatalogCache[id] = ref
        return ref
    }

    /** 记住用户在设置里配置的 baseUrl */
    fun loadBase(context: Context) {
        val prefs = context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
        val saved = prefs.getString("base_url", DEFAULT_BASE) ?: DEFAULT_BASE
        baseUrl = if (saved == LEGACY_DEFAULT_BASE) DEFAULT_BASE else saved
        lastGoodBase = null
    }

    /** 记住用户选择的音乐源模式 */
    fun loadMode(context: Context) {
        val prefs = context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
        sourceMode = prefs.getString("source_mode", MODE_NETEASE_DIRECT) ?: MODE_NETEASE_DIRECT
    }

    fun saveMode(context: Context, mode: String) {
        sourceMode = mode
        context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .edit().putString("source_mode", mode).apply()
    }

    /** 当前是否为网易云官方直连模式 */
    fun isDirectMode(): Boolean = sourceMode == MODE_NETEASE_DIRECT

    fun saveBase(context: Context, url: String) {
        val normalized = url.trim().trimEnd('/')
        baseUrl = if (normalized == LEGACY_DEFAULT_BASE) DEFAULT_BASE else normalized
        lastGoodBase = null
        context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .edit().putString("base_url", baseUrl).apply()
    }

    /** GET 请求返回 JSONObject；失败抛异常。不调 disconnect() 复用 keep-alive 连接（提速）。 */
    fun get(path: String, params: Map<String, String> = emptyMap()): JSONObject {
        // 默认节点 2026-12 已 503；默认地址自动切备用，自建地址不污染。
        val managed = listOf(DEFAULT_BASE) + FALLBACK_BASES
        val bases = if (baseUrl in managed) {
            val preferred = lastGoodBase?.takeIf { it in managed } ?: baseUrl
            listOf(preferred) + managed.filter { it != preferred }
        } else {
            listOf(baseUrl)
        }
        var last: Throwable? = null
        for (base in bases.distinct()) {
            try {
                val json = getFrom(base, path, params)
                if (baseUrl in managed) lastGoodBase = base
                return json
            } catch (t: Throwable) {
                last = t
                loge("MusicApiClient", "GET $base$path 失败: ${t.message}")
            }
        }
        throw last ?: IllegalStateException("no music api base")
    }

    private fun getFrom(base: String, path: String, params: Map<String, String>): JSONObject {
        val sb = StringBuilder("$base$path")
        if (params.isNotEmpty()) {
            sb.append('?')
            params.forEach { (k, v) ->
                sb.append(URLEncoder.encode(k, "UTF-8")).append('=')
                    .append(URLEncoder.encode(v, "UTF-8")).append('&')
            }
        }
        val conn = URL(sb.toString().trimEnd('&')).openConnection() as HttpURLConnection
        conn.connectTimeout = 7_000
        conn.readTimeout = 9_000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) QingFengToolbox")
        conn.setRequestProperty("Connection", "keep-alive")
        return try {
            if (conn.responseCode in 200..299) {
                val reader = BufferedReader(conn.inputStream.reader(Charsets.UTF_8))
                val text = reader.use { it.readText() }
                JSONObject(text)
            } else {
                error("HTTP ${conn.responseCode}")
            }
        } finally {
            // 不调 conn.disconnect()：保持连接池复用
        }
    }

    /** 在线搜索歌曲（按当前音乐源模式分派；直连模式失败自动回退代理） */
    suspend fun searchAny(keywords: String, limit: Int = 30): List<OnlineSong> {
        // LX 自定义音源优先：启用 LX 时搜索走脚本源
        val ctx = appContext
        val selectedPlatform = ctx?.let { MusicSourceStore.searchPlatform(it) }
        // 阿哔/汽水没有接入稳定公开搜索通道；不能拿网易云结果冒充该平台。
        if (selectedPlatform == MusicSourceStore.SearchPlatform.BILIBILI ||
            selectedPlatform == MusicSourceStore.SearchPlatform.QISHUI
        ) return emptyList()
        logd("searchAny", "平台=" + (ctx?.let { MusicSourceStore.searchPlatform(it).title } ?: "null") + " script=" + (ctx?.let { LxRuntime.isLxActive(it) } ?: false))
        // 只有“聚合”才允许 JS 多源混合搜索；单平台必须走该平台自己的通道，
        // 否则启用任意 LX 源后，选 QQ/咪咕也会被脚本结果顶掉，重新变成跨平台冒充。
        if (ctx != null && LxRuntime.isLxActive(ctx) &&
            selectedPlatform == MusicSourceStore.SearchPlatform.AGGREGATE
        ) {
            // 【多源】所有启用 JS 源并发搜索，去重合并（优先使用 JS 音源搜索）
            val lxResults = runCatching { LxRuntime.searchAll(ctx, keywords, limit) }.getOrNull()
            if (!lxResults.isNullOrEmpty()) {
                val mapped = lxResults.mapIndexed { index, item ->
                    // 用稳定的伪 id 关联缓存（hash 或 songmid 作为 Long id 的种子）
                    val pseudoId = stableLxId(item)
                    rememberLxItem(ctx, pseudoId, item)
                    item.toOnlineSong(pseudoId)
                }
                return MusicSearchRules.sortByPlayCount(mapped)
            }
            // LX 搜索无结果时回退原通道
        }
        // 搜索源跟随用户选择：酷狗/QQ 走真实平台 API（不再固定网易云）
        if (ctx != null) {
            val plat = MusicSourceStore.searchPlatform(ctx)
            val key = when (plat) {
                MusicSourceStore.SearchPlatform.KUGOU -> "kugou"
                MusicSourceStore.SearchPlatform.QQ -> "qq"
                MusicSourceStore.SearchPlatform.KUWO -> "kuwo"
                MusicSourceStore.SearchPlatform.MIGU -> "migu"
                // 【真聚合】不再落到网易云空壳：走 LxMusicResolver.searchByPlatform("aggregate") 多平台并发合并
                MusicSourceStore.SearchPlatform.AGGREGATE -> "aggregate"
                else -> null
            }
            if (key != null) {
                val real = runCatching { LxMusicResolver.searchByPlatform(key, keywords, limit) }.getOrNull().orEmpty()
                if (real.isNotEmpty()) {
                    val mapped = real.mapIndexed { index, item ->
                        val pseudoId = stableLxId(item)
                        rememberLxItem(ctx, pseudoId, item)
                        item.toOnlineSong(pseudoId)
                    }
                    return MusicSearchRules.sortByPlayCount(mapped)
                }
                // 关键：QQ/酷狗/酷我/咪咕/聚合这些显式平台通道失败时必须返回空，
                // 绝不能继续落到下面的网易云直连——否则界面选的是 QQ，列表却全是网易云歌曲。
                MusicLog.w("search", "平台=${plat.title} 搜索无结果（不回退网易云） keyword=$keywords")
                return emptyList()
            }
        }
        if (isDirectMode()) {
            // 新版 GET /api/cloudsearch/pc 优先；空结果也视为失败，继续走老 GET → weapi → 代理
            val modern = runCatching { NcmDirectClient.searchCloudGet(keywords, limit) }.getOrNull().orEmpty()
            if (modern.isNotEmpty()) return MusicSearchRules.sortByPlayCount(modern)
            val legacy = runCatching { NcmDirectClient.searchGet(keywords, limit) }.getOrNull().orEmpty()
            if (legacy.isNotEmpty()) return MusicSearchRules.sortByPlayCount(legacy)
            val weapi = runCatching { NcmDirectClient.search(keywords, limit) }.getOrNull().orEmpty()
            if (weapi.isNotEmpty()) return MusicSearchRules.sortByPlayCount(weapi)
        }
        return MusicSearchRules.sortByPlayCount(search(keywords, limit))
    }

    /** 排行榜（按模式分派；GET 直连优先→weapi→代理）；offset 用于榜单翻页。 */
    suspend fun toplistAny(idx: Int = 0, limit: Int = 20, offset: Int = 0): List<OnlineSong> {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 100)
        if (isDirectMode()) {
            val direct = runCatching { NcmDirectClient.toplistGet(idx, safeLimit, safeOffset) }.getOrNull().orEmpty()
            if (direct.isNotEmpty()) return direct
            val weapi = runCatching { NcmDirectClient.toplist(idx, safeLimit, safeOffset) }.getOrNull().orEmpty()
            if (weapi.isNotEmpty()) return weapi
        }
        return toplist(idx, safeLimit, safeOffset)
    }

    /** 根据当前搜索平台加载分类榜单；每个平台返回的歌曲都保留原始平台 ID 与封面信息。 */
    suspend fun rankingForCurrentPlatform(category: Int, limit: Int = 30, offset: Int = 0): List<OnlineSong> {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 100)
        val ctx = appContext
        val platform = ctx?.let { MusicSourceStore.searchPlatform(it).id } ?: "netease"
        val ncmIndex = when (category) { 2 -> 1; 4 -> 2; 5 -> 3; else -> 0 }
        if (platform == "netease") return toplistAny(ncmIndex, safeLimit, safeOffset)
        if (platform == "aggregate") {
            // 聚合页的“热歌/新歌”接口没有统一 offset，先多取再按 offset 截取；
            // 网易云榜单仍走真实 offset。
            val fetchLimit = (safeOffset + safeLimit).coerceAtMost(100)
            return when (category) {
                1 -> discoverHotAny(fetchLimit).drop(safeOffset)
                2 -> discoverNewAny(fetchLimit).drop(safeOffset)
                4 -> toplistAny(2, safeLimit, safeOffset)
                5 -> toplistAny(3, safeLimit, safeOffset)
                else -> discoverHotAny(fetchLimit).drop(safeOffset)
            }
        }
        val keyword = when (category) { 2 -> "新歌榜"; 4 -> "飙升榜"; 5 -> "原创榜"; else -> "热歌榜" }
        val fetchLimit = (safeOffset + safeLimit).coerceAtMost(100)
        if (platform in setOf("qq", "kugou", "kuwo", "migu")) {
            val items = runCatching {
                LxMusicResolver.discoverRanking(platform, category, safeLimit, safeOffset)
            }.getOrDefault(emptyList()).ifEmpty {
                // 某个平台的榜单接口临时失效时，用同平台自己的分类搜索兜底，
                // 不再让界面只剩网易云有内容或把别家榜单冒充成本平台。
                runCatching {
                    LxMusicResolver.searchByPlatform(platform, keyword, fetchLimit)
                }.getOrDefault(emptyList()).drop(safeOffset)
            }
            if (ctx != null && items.isNotEmpty()) return items.map { item ->
                val pseudoId = stableLxId(item)
                rememberLxItem(ctx, pseudoId, item)
                item.toOnlineSong(pseudoId)
            }
        }
        // B 站/汽水等目前没有统一可用的公开榜单协议：使用当前平台搜索通道检索分类词，
        // 不静默冒充官方榜单；返回空时由界面显示明确的不可用提示。
        return runCatching { searchAny(keyword, MusicSearchType.SONG, fetchLimit) }
            .getOrDefault(emptyList()).drop(safeOffset)
    }

    /**
     * 官方排行榜列表。直连模式走官方 GET；自定义代理模式先走兼容 API 的 /toplist，
     * 代理缺少该接口或返回结构异常时再回退直连，避免用户切换 API 模式后榜单区空白。
     */
    suspend fun toplistListAny(): List<NcmToplistInfo> {
        // 官方榜单目录是网易云接口；单平台 QQ/酷狗/酷我/阿哔/汽水时不能把网易云榜单冒充成该平台内容。
        val selected = appContext?.let { MusicSourceStore.searchPlatform(it) }
        if (selected != null && selected != MusicSourceStore.SearchPlatform.NETEASE &&
            selected != MusicSourceStore.SearchPlatform.AGGREGATE
        ) return emptyList()
        if (isDirectMode()) {
            return runCatching { NcmDirectClient.toplistListGet() }.getOrDefault(emptyList())
        }
        val proxyResult = withContext(Dispatchers.IO) {
            runCatching {
                val json = get("/toplist")
                val array = json.optJSONArray("list")
                    ?: json.optJSONObject("data")?.optJSONArray("list")
                    ?: json.optJSONObject("result")?.optJSONArray("list")
                    ?: JSONArray()
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val id = item.optLong("id")
                    val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    if (id <= 0L) return@mapNotNull null
                    NcmToplistInfo(
                        id = id,
                        name = name,
                        description = item.optString("description"),
                        coverUrl = normalizeMusicImageUrl(
                            item.optString("coverImgUrl")
                                .ifBlank { item.optString("coverUrl") }
                                .ifBlank { item.optString("picUrl") }
                        ),
                        playCount = item.optLong("playCount"),
                        subscribedCount = item.optLong("subscribedCount"),
                        trackCount = item.optInt("trackCount"),
                        updateFrequency = item.optString("updateFrequency"),
                        type = item.optString("ToplistType"),
                        copywriter = item.optString("copywriter"),
                        creatorName = item.optJSONObject("creator")?.optString("nickname").orEmpty(),
                        updateTime = item.optLong("updateTime", item.optLong("trackUpdateTime", 0L)),
                    )
                }
            }.getOrDefault(emptyList())
        }
        if (proxyResult.isNotEmpty()) return proxyResult
        return runCatching { NcmDirectClient.toplistListGet() }.getOrDefault(emptyList())
    }

    /**
     * 热门歌手：网易云/聚合走网易云歌手榜；QQ 走 musicu
     * `music.musichallSinger.SingerList/GetSingerListIndex`（匿名实测可用），点开进入 QQ 歌手详情。
     */
    suspend fun topArtistsAny(limit: Int = 50): List<MusicCatalogEntry> = withContext(Dispatchers.IO) {
        val selected = appContext?.let { MusicSourceStore.searchPlatform(it) }
        if (selected == MusicSourceStore.SearchPlatform.QQ) {
            return@withContext runCatching { qqArtistEntries(limit) }.getOrDefault(emptyList())
        }
        if (selected != null && selected != MusicSourceStore.SearchPlatform.NETEASE &&
            selected != MusicSourceStore.SearchPlatform.AGGREGATE
        ) return@withContext emptyList()
        val json = if (isDirectMode()) {
            runCatching { NcmDirectClient.topArtistListGet() }.getOrNull()
        } else {
            runCatching { get("/toplist/artist") }.getOrNull()
        } ?: return@withContext emptyList()
        val array = json.optJSONObject("list")?.optJSONArray("artists")
            ?: json.optJSONArray("artists")
            ?: json.optJSONObject("data")?.optJSONArray("artists")
            ?: return@withContext emptyList()
        parseArtistEntries(array, limit)
    }

    /** QQ 热门歌手列表：结果注册到负数 catalogId，供目录详情页按 singerMid 查询歌曲与专辑。 */
    private suspend fun qqArtistEntries(limit: Int): List<MusicCatalogEntry> {
        val ctx = appContext ?: return emptyList()
        val singers = LxMusicResolver.qqSingerList(page = 1, limit = limit.coerceIn(1, 100))
        return singers.mapNotNull { singer ->
            if (singer.id <= 0L || singer.mid.isBlank()) return@mapNotNull null
            val catalogId = qqCatalogId(singer.id, QQ_CATALOG_KIND_ARTIST)
            val subtitle = singer.area.ifBlank { "QQ音乐" }
            val cover = singer.coverUrl.ifBlank {
                "https://y.gtimg.cn/music/photo_new/T001R500x500M000${singer.mid}.jpg"
            }
            rememberQqCatalog(ctx, catalogId, QqCatalogRef(
                mid = singer.mid,
                name = singer.name,
                coverUrl = cover,
                subtitle = subtitle,
                detail = "",
                kind = QQ_CATALOG_KIND_ARTIST,
            ))
            MusicCatalogEntry(
                id = catalogId,
                type = MusicSearchType.ARTIST,
                title = singer.name,
                subtitle = subtitle,
                coverUrl = cover,
                detail = "",
            )
        }
    }

    /** 把 LxSearchItem 列表转为 OnlineSong 列表：注册稳定伪 id，保证目录页点播能回查 songmid/hash。 */
    private fun rememberQqSongs(ctx: Context, items: List<LxMusicResolver.LxSearchItem>): List<OnlineSong> =
        items.map { item ->
            val pseudoId = stableLxId(item)
            rememberLxItem(ctx, pseudoId, item)
            item.toOnlineSong(pseudoId)
        }

    /** QQ 歌手/专辑目录详情：数据来自匿名可用的 musicu 歌手/专辑模块。 */
    private suspend fun qqCatalogDetail(
        ctx: Context,
        type: MusicSearchType,
        catalogId: Long,
        ref: QqCatalogRef,
    ): MusicCatalogPage? {
        if (type == MusicSearchType.ALBUM) {
            val items = LxMusicResolver.qqAlbumSongs(ref.mid, 200)
            val songs = rememberQqSongs(ctx, items)
            if (songs.isEmpty() && ref.name.isBlank()) return null
            val first = items.firstOrNull()
            val cover = ref.coverUrl.ifBlank { first?.coverUrl.orEmpty() }
            val title = ref.name.ifBlank { first?.album.orEmpty() }.ifBlank { "未知专辑" }
            val subtitle = ref.subtitle.ifBlank { first?.artist.orEmpty() }
            val metadata = listOfNotNull(
                songs.size.takeIf { it > 0 }?.let { "$it 首" },
                ref.detail.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            return MusicCatalogPage(
                id = catalogId,
                type = MusicSearchType.ALBUM,
                title = title,
                subtitle = subtitle,
                coverUrl = cover,
                metadata = metadata,
                songs = songs,
            )
        }
        if (type == MusicSearchType.ARTIST) {
            val songItems = LxMusicResolver.qqSingerSongs(ref.mid, 100)
            val songs = rememberQqSongs(ctx, songItems)
            val albums = LxMusicResolver.qqSingerAlbums(ref.mid, 50).mapNotNull { album ->
                if (album.id <= 0L || album.mid.isBlank()) return@mapNotNull null
                val albumCatalogId = qqCatalogId(album.id, QQ_CATALOG_KIND_ALBUM)
                val detail = listOfNotNull(
                    album.publishDate.takeIf { it.isNotBlank() },
                    album.albumType.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                rememberQqCatalog(ctx, albumCatalogId, QqCatalogRef(
                    mid = album.mid,
                    name = album.name,
                    coverUrl = album.coverUrl,
                    subtitle = album.singerName.ifBlank { ref.name },
                    detail = detail,
                    kind = QQ_CATALOG_KIND_ALBUM,
                ))
                MusicCatalogEntry(
                    id = albumCatalogId,
                    type = MusicSearchType.ALBUM,
                    title = album.name,
                    subtitle = album.singerName.ifBlank { ref.name },
                    coverUrl = album.coverUrl.ifBlank {
                        "https://y.gtimg.cn/music/photo_new/T002R300x300M000${album.mid}.jpg"
                    },
                    detail = detail,
                )
            }
            val metadata = listOfNotNull(
                songs.size.takeIf { it > 0 }?.let { "热门歌曲 $it 首" },
                albums.size.takeIf { it > 0 }?.let { "专辑 $it 张" },
            ).joinToString(" · ")
            return MusicCatalogPage(
                id = catalogId,
                type = MusicSearchType.ARTIST,
                title = ref.name.ifBlank { "未知歌手" },
                subtitle = ref.subtitle,
                coverUrl = ref.coverUrl,
                metadata = metadata,
                songs = songs,
                relatedAlbums = albums,
            )
        }
        return null
    }

    /**
     * 发现页热歌榜：严格跟随用户选择的 API 平台。
     * - 网易云：官方热歌榜
     * - QQ / 酷狗 / 酷我 / 咪咕：各自榜单或本平台搜索；空结果不回退网易云
     * - 聚合：保留多平台竞速（只有用户明确选“聚合”时才混平台）
     * - 阿哔 / 汽水：没有稳定公开榜单/搜索，直接返回空，不借用其它平台内容
     */
    suspend fun discoverHotAny(limit: Int = 20): List<OnlineSong> {
        val ctx = appContext
        val platform = ctx?.let { MusicSourceStore.searchPlatform(it) } ?: MusicSourceStore.SearchPlatform.QQ
        return when (platform) {
            MusicSourceStore.SearchPlatform.NETEASE -> toplistAny(0, limit)
            MusicSourceStore.SearchPlatform.AGGREGATE -> discoverHotAggregate(limit)
            MusicSourceStore.SearchPlatform.QQ,
            MusicSourceStore.SearchPlatform.KUGOU,
            MusicSourceStore.SearchPlatform.KUWO,
            MusicSourceStore.SearchPlatform.MIGU -> {
                platformRanking(platform.id, 1, limit).ifEmpty {
                    platformSearchSongs("热歌榜", limit)
                }
            }
            MusicSourceStore.SearchPlatform.BILIBILI,
            MusicSourceStore.SearchPlatform.QISHUI -> platformSearchSongs("热歌榜", limit)
        }
    }

    /** 发现页新歌：严格跟随用户选择的 API 平台；不回退其它平台。 */
    suspend fun discoverNewAny(limit: Int = 12): List<OnlineSong> {
        val ctx = appContext
        val platform = ctx?.let { MusicSourceStore.searchPlatform(it) } ?: MusicSourceStore.SearchPlatform.QQ
        return when (platform) {
            MusicSourceStore.SearchPlatform.NETEASE -> toplistAny(1, limit)
            MusicSourceStore.SearchPlatform.AGGREGATE -> discoverNewAggregate(limit)
            MusicSourceStore.SearchPlatform.QQ,
            MusicSourceStore.SearchPlatform.KUGOU,
            MusicSourceStore.SearchPlatform.KUWO,
            MusicSourceStore.SearchPlatform.MIGU -> {
                platformRanking(platform.id, 2, limit).ifEmpty {
                    platformSearchSongs("新歌榜", limit)
                }
            }
            MusicSourceStore.SearchPlatform.BILIBILI,
            MusicSourceStore.SearchPlatform.QISHUI -> emptyList()
        }
    }

    /** 单平台榜单：只调用该平台自己的排行榜接口，不回退其它平台。 */
    private suspend fun platformRanking(platformKey: String, category: Int, limit: Int): List<OnlineSong> {
        val ctx = appContext ?: return emptyList()
        val items = runCatching { LxMusicResolver.discoverRanking(platformKey, category, limit) }
            .getOrDefault(emptyList())
        if (items.isEmpty()) return emptyList()
        return items.map { item ->
            val pseudoId = stableLxId(item)
            rememberLxItem(ctx, pseudoId, item)
            item.toOnlineSong(pseudoId)
        }
    }

    /** 单平台搜索兜底：searchAny 会按当前平台分派，不会混入其它平台。 */
    private suspend fun platformSearchSongs(keyword: String, limit: Int): List<OnlineSong> =
        runCatching { searchAny(keyword, MusicSearchType.SONG, limit) }.getOrDefault(emptyList())

    /** 只有“聚合”选项才允许的多平台竞速；首达非空即用。 */
    private suspend fun discoverHotAggregate(limit: Int): List<OnlineSong> {
        val ctx = appContext ?: return toplistAny(0, limit)
        val winner = CompletableDeferred<Pair<String, List<OnlineSong>>>()
        val pending = java.util.concurrent.atomic.AtomicInteger(4)
        listOf("qq", "kuwo", "netease", "migu").forEach { plat ->
            raceScope.launch {
                try {
                    runCatching {
                        val r: List<OnlineSong> = when (plat) {
                            "qq" -> LxMusicResolver.discoverQq(limit).map { item ->
                                val pseudoId = stableLxId(item)
                                rememberLxItem(ctx, pseudoId, item)
                                item.toOnlineSong(pseudoId)
                            }
                            "kuwo" -> LxMusicResolver.discoverKuwo(limit).map { item ->
                                val pseudoId = stableLxId(item)
                                rememberLxItem(ctx, pseudoId, item)
                                item.toOnlineSong(pseudoId)
                            }
                            "migu" -> platformRanking("migu", 1, limit)
                            else -> toplistAny(0, limit)
                        }
                        if (r.isNotEmpty()) winner.complete(plat to r)
                    }
                } finally {
                    if (pending.decrementAndGet() == 0) winner.complete("" to emptyList())
                }
            }
        }
        val first = withTimeoutOrNull(4_000) { winner.await() }
        return first?.second ?: emptyList()
    }

    /** 只有“聚合”选项才允许的多平台新歌竞速。 */
    private suspend fun discoverNewAggregate(limit: Int): List<OnlineSong> {
        val ctx = appContext ?: return toplistAny(1, limit)
        val winner = CompletableDeferred<Pair<String, List<OnlineSong>>>()
        val pending = java.util.concurrent.atomic.AtomicInteger(4)
        listOf("qq", "kuwo", "netease", "migu").forEach { plat ->
            raceScope.launch {
                try {
                    runCatching {
                        val r: List<OnlineSong> = when (plat) {
                            "qq" -> platformRanking("qq", 2, limit)
                            "kuwo" -> platformRanking("kuwo", 2, limit)
                            "migu" -> platformRanking("migu", 2, limit)
                            else -> toplistAny(1, limit)
                        }
                        if (r.isNotEmpty()) winner.complete(plat to r)
                    }
                } finally {
                    if (pending.decrementAndGet() == 0) winner.complete("" to emptyList())
                }
            }
        }
        val first = withTimeoutOrNull(4_000) { winner.await() }
        return first?.second ?: emptyList()
    }

    /** 推荐歌单（按模式分派；weapi→代理） */
    suspend fun personalizedPlaylistsAny(limit: Int = 10): List<OnlinePlaylist> {
        val selected = appContext?.let { MusicSourceStore.searchPlatform(it) }
        if (selected != null && selected != MusicSourceStore.SearchPlatform.NETEASE &&
            selected != MusicSourceStore.SearchPlatform.AGGREGATE
        ) return emptyList()
        return if (isDirectMode()) {
            runCatching { NcmDirectClient.personalizedPlaylists(limit) }.getOrElse {
                runCatching { personalizedPlaylists(limit) }.getOrDefault(emptyList())
            }
        } else personalizedPlaylists(limit)
    }

    /**
     * 歌单推荐广场。空分类使用每日推荐接口，指定分类使用热门歌单接口；
     * 统一兼容代理常见的 `playlists` / `result` JSON 形态，失败返回空列表供 UI 展示重试态。
     */
    suspend fun playlistRecommendationsAny(category: String? = null, limit: Int = 40): List<OnlinePlaylist> {
        val selected = appContext?.let { MusicSourceStore.searchPlatform(it) }
        if (selected != null && selected != MusicSourceStore.SearchPlatform.NETEASE &&
            selected != MusicSourceStore.SearchPlatform.AGGREGATE
        ) return emptyList()
        val safeLimit = limit.coerceIn(1, 100)
        if (category.isNullOrBlank() || category == "每日推荐") return personalizedPlaylistsAny(safeLimit)

        // Use the provider selected by the user first. Direct mode must not silently issue
        // category requests through the user-configured third-party proxy base URL.
        if (isDirectMode()) {
            // Keep category semantics honest: if the requested category has no response, return
            // an empty list so the screen can show retry/fallback messaging instead of silently
            // presenting unrelated daily recommendations under (for example) “摇滚”.
            return runCatching { NcmDirectClient.playlistCategory(category, safeLimit) }.getOrDefault(emptyList())
        }

        suspend fun loadFromApi(): List<OnlinePlaylist> = withContext(Dispatchers.IO) {
            runCatching {
                val json = get(
                    "/top/playlist",
                    mapOf("cat" to category, "limit" to safeLimit.toString(), "order" to "hot"),
                )
                val list = json.optJSONArray("playlists")
                    ?: json.optJSONObject("result")?.optJSONArray("playlists")
                    ?: json.optJSONObject("data")?.optJSONArray("playlists")
                    ?: json.optJSONArray("result")
                    ?: JSONArray()
                (0 until minOf(list.length(), safeLimit)).mapNotNull { index ->
                    parseOnlinePlaylist(list.optJSONObject(index) ?: return@mapNotNull null)
                }
            }.getOrDefault(emptyList())
        }

        val proxied = loadFromApi()
        if (proxied.isNotEmpty()) return proxied
        return runCatching { NcmDirectClient.playlistCategory(category, safeLimit) }.getOrDefault(emptyList())
    }

    /** 歌单详情（按模式分派；GET 直连优先→weapi→代理） */
    suspend fun playlistDetailAny(id: Long, limit: Int = 200): List<OnlineSong> {
        if (isDirectMode()) {
            val direct = runCatching { NcmDirectClient.playlistDetailGet(id, limit) }.getOrNull().orEmpty()
            if (direct.isNotEmpty()) return direct
            val weapi = runCatching { NcmDirectClient.playlistDetail(id, limit) }.getOrNull().orEmpty()
            if (weapi.isNotEmpty()) return weapi
        }
        return playlistDetail(id, limit)
    }

    /** 歌单元数据（封面/简介/作者/标签/播放与收藏统计）。 */
    suspend fun playlistInfoAny(id: Long): OnlinePlaylist? {
        if (id <= 0L) return null
        if (isDirectMode()) {
            runCatching { NcmDirectClient.playlistInfoGet(id) }.getOrNull()?.let { return it }
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val json = get("/playlist/detail", mapOf("id" to id.toString()))
                val playlist = json.optJSONObject("playlist")
                    ?: json.optJSONObject("result")?.optJSONObject("playlist")
                    ?: json.optJSONObject("data")?.optJSONObject("playlist")
                    ?: json.optJSONObject("result")?.takeIf { it.has("id") && it.has("name") }
                    ?: return@withContext null
                parseOnlinePlaylist(playlist)
            }.getOrNull()
        } ?: runCatching { NcmDirectClient.playlistInfoGet(id) }.getOrNull()
    }

    /**
     * 歌单/榜单详情页统一入口：一次返回元数据 + 完整曲目。
     * 旧版 /api/playlist/detail 返回完整 tracks；v6 只给游客 10 首预览，因此直连端优先旧接口。
     */
    suspend fun playlistDetailPageAny(id: Long, limit: Int = 200): MusicPlaylistDetail? {
        if (id <= 0L) return null
        val songs = runCatching { playlistDetailAny(id, limit) }.getOrDefault(emptyList())
        val info = runCatching { playlistInfoAny(id) }.getOrNull()
        if (info == null && songs.isEmpty()) return null
        val resolved = info ?: OnlinePlaylist(
            id = id,
            name = "歌单",
            coverUrl = songs.firstOrNull()?.coverUrl.orEmpty(),
            trackCount = songs.size,
            playCount = 0L,
        )
        return MusicPlaylistDetail(
            playlist = resolved.copy(
                trackCount = if (resolved.trackCount > 0) resolved.trackCount else songs.size,
                coverUrl = resolved.coverUrl.ifBlank { songs.firstOrNull()?.coverUrl.orEmpty() },
            ),
            songs = songs,
            isChart = resolved.official || resolved.name.contains("榜"),
        )
    }

    /** 每日推荐歌曲：直连 v3 discovery，代理走 /recommend/songs；都带推荐理由。 */
    suspend fun dailyRecommendationsAny(limit: Int = 40): MusicDailyRecommendation {
        // 每日推荐是网易云账号能力；其它平台不拿网易云歌单冒充“今日推荐”，由界面改用本平台热歌。
        val selected = appContext?.let { MusicSourceStore.searchPlatform(it) }
        if (selected != null && selected != MusicSourceStore.SearchPlatform.NETEASE &&
            selected != MusicSourceStore.SearchPlatform.AGGREGATE
        ) return MusicDailyRecommendation(musicDailyDateLabel())
        val safeLimit = limit.coerceIn(1, 100)
        if (isDirectMode()) {
            return runCatching { NcmDirectClient.dailyRecommendations(safeLimit) }
                .getOrDefault(MusicDailyRecommendation(musicDailyDateLabel()))
        }
        val proxied = withContext(Dispatchers.IO) {
            runCatching {
                val json = get("/recommend/songs")
                val data = json.optJSONObject("data") ?: json.optJSONObject("recommend") ?: json
                val array = data.optJSONArray("dailySongs")
                    ?: data.optJSONArray("recommend")
                    ?: return@withContext MusicDailyRecommendation(musicDailyDateLabel())
                val songs = (0 until minOf(safeLimit, array.length())).mapNotNull { index ->
                    parseSong(array.optJSONObject(index) ?: return@mapNotNull null)
                }
                val reasons = mutableMapOf<Long, String>()
                data.optJSONArray("recommendReasons")?.let { reasonsArray ->
                    for (index in 0 until reasonsArray.length()) {
                        val reason = reasonsArray.optJSONObject(index) ?: continue
                        val songId = reason.optLong("songId", 0L)
                        val text = reason.optString("reason").ifBlank { reason.optString("reasonText") }
                        if (songId > 0L && text.isNotBlank()) reasons[songId] = text
                    }
                }
                MusicDailyRecommendation(musicDailyDateLabel(), songs, reasons)
            }.getOrDefault(MusicDailyRecommendation(musicDailyDateLabel()))
        }
        return if (proxied.songs.isNotEmpty()) proxied else runCatching {
            NcmDirectClient.dailyRecommendations(safeLimit)
        }.getOrDefault(MusicDailyRecommendation(musicDailyDateLabel()))
    }

    /** 播放地址解析结果：url + 实际命中的音源/音质标签（供播放状态单源展示，不再丢失）。 */
    data class UrlResolution(
        val url: String,
        val source: String,
        val quality: String,
    )

    /** 播放地址（按模式分派：GET 直连取 br 音质→weapi→代理）。只要 URL 时用这个；需要音源标签用 [resolveUrlAny]。 */
    suspend fun songUrlAny(songId: Long, br: Int = 320000): String? = resolveUrlAny(songId, br)?.url

    /** 同 [songUrlAny]，但返回实际命中的音源/音质标签。 */
    suspend fun resolveUrlAny(songId: Long, br: Int = 320000): UrlResolution? =
        resolveUrlAnySource(songId, br, MusicPlaybackPreferences.AUTO)

    /** 按用户指定音源取链：自动=多平台择优；JS/QQ/酷我/酷狗/网易云/咪咕=严格只用该平台，失败如实返回。只要 URL 时用这个。 */
    suspend fun songUrlAnySource(songId: Long, br: Int = 320000, source: String = MusicPlaybackPreferences.AUTO): String? =
        resolveUrlAnySource(songId, br, source)?.url

    /** 同 [songUrlAnySource]，但返回实际命中的音源/音质标签（回退时标签也跟着变，不撒谎）。 */
    suspend fun resolveUrlAnySource(
        songId: Long,
        br: Int = 320000,
        source: String = MusicPlaybackPreferences.AUTO,
        /** 音源/音质切换强制刷新：true 时跳过 45s URL 缓存，重新走完整取链探测（否则缓存命中返回旧 URL，切换不生效）。 */
        bypassCache: Boolean = false,
    ): UrlResolution? {
        val trace = MusicLog.newTrace(songId, source, br)
        trace.event("request.begin", "running", "bypassCache=$bypassCache")
        // 总闸：AUTO 16s / 指定源 12s（回退链各层共享全部预算，单次调用一次跑完，
        // 不再分"指定音源取链"+"智能取链"两轮重复跑 MusicPlaybackResolver.resolve）。
        // 超时返回 null 与"全失败"返回 null 需区分：下方按耗时打点，避免静默截断被误判为全败。
        // 【截断根因】旧实现把外层总闸的全部预算（16s/12s）原样交给 MusicPlaybackResolver.resolve，
        // 回退链一旦跑满，后面的 neteaseFallback（同在这个总闸内）一毫秒都拿不到就被取消，表现为“链路总是截断”。
        // 现在总闸 = 回退链预算 + 网易云兜底预留；回退链的截止时刻从总闸起点反推，排队等 urlGate 的时间也算在内。
        // 【禁止默认回退网易云】只有用户明确选择“网易云”时才允许最终网易云兜底；
        // AUTO 模式先原生直连（试听会被 probe 拒绝）→ JS 多源 → 跨源，失败就如实失败，避免 VIP 曲目被 30 秒试听接管。
        val allowNeteaseFallback = source == MusicPlaybackPreferences.NETEASE
        val chainBudgetMs = if (source == MusicPlaybackPreferences.AUTO) 18_000L else 12_000L
        // 只有明确选“网易云”需要给最终兜底预留时间；AUTO/QQ/酷我/酷狗/咪咕/JS 不再偷偷回退网易云。
        val fallbackReserveMs = if (allowNeteaseFallback) 6_000L else 0L
        val budgetMs = chainBudgetMs + fallbackReserveMs
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val gateDeadlineAt = startedAt + budgetMs
        val resolved = try {
            kotlinx.coroutines.withTimeoutOrNull(budgetMs) {
                MusicRequestCoordinator.resolveUrl(
                    songId = songId,
                    br = br,
                    source = source,
                    requestMode = if (bypassCache) "force_refresh" else "normal",
                ) {
                urlGate.withPermit {
                val ctx = appContext
                if (ctx != null && !bypassCache) {
                    MusicUrlCache.get(ctx, songId, br, source)?.let { cached ->
                        // 「所有取链都探测」但不拖慢复用：这里走轻量 1 字节 Range 校验，且取链时
                        // 详细探测已把成功结果登记进 MusicUrlProbe 短缓存，正常缓存命中是 0 网络开销；
                        // 只有探针缓存过期/失败时才发一次极小请求，失败则丢弃缓存重新完整取链。
                        val startedProbeAt = android.os.SystemClock.elapsedRealtime()
                        if (MusicUrlProbe.isPlayable(cached.url)) {
                            trace.event(
                                "cache.lookup",
                                "hit",
                                "actualSource=${cached.source} quality=${cached.quality} verify=${android.os.SystemClock.elapsedRealtime() - startedProbeAt}ms",
                            )
                            trace.event("request.end", "cache_hit")
                            return@withPermit UrlResolution(cached.url, cached.source, cached.quality)
                        }
                        trace.event("cache.lookup", "stale", "urlProbe=failed verify=${android.os.SystemClock.elapsedRealtime() - startedProbeAt}ms")
                        MusicUrlCache.remove(ctx, songId, br, source)
                    }
                }

                val startedAt = android.os.SystemClock.elapsedRealtime()
                trace.event("cache.lookup", if (bypassCache) "bypass" else "miss")
                trace.event("request.gate", "acquired", "wait=${startedAt - (gateDeadlineAt - budgetMs)}ms")
                val lxItem = if (ctx != null) {
                    lxSearchCache[songId] ?: restoreLxItem(ctx, songId) ?: restoreCatalogMeta(ctx, songId)
                } else null
                if (ctx != null && lxItem != null) {
                    trace.event("request.metadata", "ready", "title=${lxItem.title.take(60)} artist=${lxItem.artist.take(60)} platform=${lxItem.platform}")
                    trace.event("resolver.start", "running", "budget=${(gateDeadlineAt - android.os.SystemClock.elapsedRealtime() - fallbackReserveMs).coerceAtLeast(0)}ms")
                    // 【单轮取链】指定源取链直接用全量预算调用 resolve；
                    // 只有「自动 / 网易云」在链失败后才走网易云兜底；手动指定其它平台严格按所选平台，失败如实返回。
                    val chainLeftMs = (gateDeadlineAt - android.os.SystemClock.elapsedRealtime() - fallbackReserveMs)
                        .coerceIn(4_000L, chainBudgetMs)
                    val resolved = try {
                        MusicPlaybackResolver.resolve(ctx, songId, lxItem, br, source, budgetMs = chainLeftMs, traceId = trace.id)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        trace.event("resolver.cancelled", "cancelled")
                        throw cancelled
                    } catch (error: Exception) {
                        trace.event("resolver.error", "error", "type=${error.javaClass.simpleName}")
                        null
                    }
                    if (resolved != null) {
                        val latency = android.os.SystemClock.elapsedRealtime() - startedAt
                        cacheResolution(
                            ctx, songId, br, source,
                            UrlResolution(resolved.url, resolved.source, resolved.quality)
                        )
                        trace.event("resolver.result", "success", "actualSource=${resolved.source} actualQuality=${resolved.quality} latency=${latency}ms")
                        // 对照 LX toggleMusicInfo：备用平台取链成功则记住，原平台成功则清除，下次优先探测。
                        val resolvedLabel = MusicPlaybackResolver.platformLabel(resolved.source)
                        if (resolvedLabel != MusicPlaybackResolver.platformLabel(lxItem.platform)) {
                            MusicToggleSourceMemory.remember(ctx, songId, resolvedLabel)
                        } else {
                            MusicToggleSourceMemory.forget(ctx, songId)
                        }
                        rememberUrlSongId(ctx, resolved.url, songId)
                        return@withPermit UrlResolution(resolved.url, resolved.source, resolved.quality)
                    }
                    val itemPlatform = lxItem.platform.lowercase()
                    val isNeteaseItem = itemPlatform == "wy" || itemPlatform == "netease" || itemPlatform.contains("网易")
                    val realNcmId = (lxItem.sourceSongId.ifBlank { lxItem.songmid.orEmpty() }).toLongOrNull()?.takeIf { it > 0L }
                    if (allowNeteaseFallback && isNeteaseItem && realNcmId != null) {
                        trace.event("resolver.result", "no_candidate", "fallback=netease id=$realNcmId")
                        // 【网易云兜底】仅用于网易云歌曲（且只用真实网易云 id，不能拿 LX 伪 id 当网易云 id 请求）
                        val fallback = neteaseFallback(realNcmId, br, cacheSource = source, ctx = ctx, traceId = trace.id)
                        trace.event("fallback.netease", if (fallback == null) "failed" else "success", "actualSource=${fallback?.source ?: "none"}")
                        return@withPermit fallback
                    }
                    // 指定平台/非网易云歌曲：不跨平台冒充，明确失败，由播放器保持当前播放并提示。
                    trace.event("resolver.result", "no_candidate", "fallback=disabled source=$source platform=${lxItem.platform}")
                    return@withPermit null
                }
                resolveUrlAnyInner(songId, br, cacheSource = source, traceId = trace.id)
                }
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            trace.event("request.end", "cancelled", "elapsed=${android.os.SystemClock.elapsedRealtime() - startedAt}ms")
            throw cancelled
        }
        if (resolved == null && android.os.SystemClock.elapsedRealtime() - startedAt >= budgetMs) {
            trace.event("request.end", "timeout", "budget=${budgetMs}ms")
            MusicLog.e("play", "trace=${trace.id} 取链总闸截断 song=$songId pref=$source budget=${budgetMs}ms")
        } else {
            trace.event("request.end", if (resolved == null) "failed" else "success", "actualSource=${resolved?.source ?: "none"} actualQuality=${resolved?.quality ?: "none"}")
        }
        return resolved
    }

    /** 缓存取链结果：只写请求音源对应的键，绝不把指定音源结果镜像进 AUTO，避免 AUTO 读回网易云试听/旧结果。 */
    private fun cacheResolution(
        ctx: Context?,
        songId: Long,
        br: Int,
        cacheSource: String,
        result: UrlResolution,
    ) {
        if (ctx == null) return
        val payload = MusicPlaybackResolver.Result(result.url, result.source, result.quality)
        MusicUrlCache.put(ctx, songId, br, cacheSource, payload)
    }

    /**
     * 网易云兜底：resolve 四层回退全失败后的最终回退。
     * 旧设计中 resolveUrlAnyInner 会先重跑一遍 MusicPlaybackResolver.resolve（浪费 8s），
     * 现改为独立函数，只做网易云直连/代理取链，不再重复跑 resolve。
     */
    private suspend fun neteaseFallback(
        songId: Long,
        br: Int,
        cacheSource: String = MusicPlaybackPreferences.AUTO,
        ctx: Context? = appContext,
        traceId: String? = null,
    ): UrlResolution? {
        MusicLog.trace(traceId, "fallback.netease.start", "running", "song=$songId br=$br mode=${if (isDirectMode()) "direct" else "proxy"}")
        val quality = MusicPlaybackPreferences.qualityLabelForBr(br)
        val accountCookie = ctx?.let { app ->
            runCatching { MusicAccountRepository.session(app, MusicAccountPlatform.NETEASE)?.allCookies() }.getOrNull()
        }?.takeIf { it.isNotBlank() }
        val accountLabel = if (accountCookie != null) "网易云 · 登录账号" else "网易云 · 直连"

        // 网易云兜底取链也必须逐个探测：直连/接口/代理返回的 URL 可能已签名过期或被限流，
        // 探测不通过就继续尝试下一条，绝不把未验证地址交给播放器。
        suspend fun accept(url: String?, sourceLabel: String, stepStartedAt: Long): UrlResolution? {
            if (url.isNullOrBlank()) return null
            val probe = MusicUrlProbe.probeWithLengthDetailed(url, targetBytes = 2 * 1024, timeoutMs = 2_500L)
            if (!probe.playable) {
                MusicLog.trace(
                    traceId,
                    "fallback.netease.probe",
                    "failed",
                    "source=$sourceLabel reason=${probe.failureReason} status=${probe.statusCode} elapsed=${probe.latencyMs}ms",
                )
                return null
            }
            ctx?.let { app -> MusicSourceHealthManager.recordSuccess(app, "网易云", android.os.SystemClock.elapsedRealtime() - stepStartedAt) }
            val result = UrlResolution(url, sourceLabel, quality)
            cacheResolution(ctx, songId, br, cacheSource, result)
            MusicLog.trace(
                traceId,
                "fallback.netease.probe",
                "success",
                "source=$sourceLabel status=${probe.statusCode} probe=${probe.latencyMs}ms elapsed=${android.os.SystemClock.elapsedRealtime() - stepStartedAt}ms",
            )
            return result
        }

        if (isDirectMode()) {
            val directStartedAt = android.os.SystemClock.elapsedRealtime()
            MusicLog.trace(traceId, "fallback.netease.direct_get", "running")
            accept(
                runCatchingCancellable { NcmDirectClient.songUrlGet(songId, br, accountCookie) }.getOrNull(),
                accountLabel,
                directStartedAt,
            )?.let {
                MusicLog.trace(traceId, "fallback.netease.end", "success", "actualSource=${it.source} elapsed=${android.os.SystemClock.elapsedRealtime() - directStartedAt}ms")
                return it
            }
            MusicLog.trace(traceId, "fallback.netease.direct_get", "empty_or_unprobed", "elapsed=${android.os.SystemClock.elapsedRealtime() - directStartedAt}ms")

            val fallbackStartedAt = android.os.SystemClock.elapsedRealtime()
            MusicLog.trace(traceId, "fallback.netease.direct_api", "running")
            accept(
                runCatchingCancellable { NcmDirectClient.songUrl(songId, br, accountCookie) }.getOrNull(),
                accountLabel,
                fallbackStartedAt,
            )?.let {
                MusicLog.trace(traceId, "fallback.netease.end", "success", "actualSource=${it.source} elapsed=${android.os.SystemClock.elapsedRealtime() - fallbackStartedAt}ms")
                return it
            }
            MusicLog.trace(traceId, "fallback.netease.direct_api", "empty_or_unprobed", "elapsed=${android.os.SystemClock.elapsedRealtime() - fallbackStartedAt}ms")

            val proxyStartedAt = android.os.SystemClock.elapsedRealtime()
            MusicLog.trace(traceId, "fallback.netease.proxy", "running")
            accept(
                runCatchingCancellable { songUrl(songId, neteaseLevelForBr(br)) }.getOrNull(),
                "网易云 · 代理",
                proxyStartedAt,
            )?.let {
                MusicLog.trace(traceId, "fallback.netease.end", "success", "actualSource=${it.source} elapsed=${android.os.SystemClock.elapsedRealtime() - proxyStartedAt}ms")
                return it
            }
            MusicLog.trace(traceId, "fallback.netease.proxy", "empty_or_unprobed", "elapsed=${android.os.SystemClock.elapsedRealtime() - proxyStartedAt}ms")
            ctx?.let { MusicSourceHealthManager.recordFailure(it, "网易云") }
            MusicLog.trace(traceId, "fallback.netease.end", "failed")
            return null
        }

        val proxyStartedAt = android.os.SystemClock.elapsedRealtime()
        // 自定义代理模式下也优先尝试本机原生账号取链：Cookie 不经过第三方代理。
        if (accountCookie != null) {
            accept(
                runCatchingCancellable { NcmDirectClient.songUrlAccountOrGuest(songId, br, accountCookie) }.getOrNull(),
                "网易云 · 登录账号",
                proxyStartedAt,
            )?.let {
                MusicLog.trace(traceId, "fallback.netease.end", "success", "actualSource=${it.source} elapsed=${android.os.SystemClock.elapsedRealtime() - proxyStartedAt}ms")
                return it
            }
        }
        MusicLog.trace(traceId, "fallback.netease.proxy", "running")
        return accept(
            runCatchingCancellable { songUrl(songId, neteaseLevelForBr(br)) }.getOrNull(),
            "网易云 · 代理",
            proxyStartedAt,
        )?.also {
            MusicLog.trace(traceId, "fallback.netease.end", "success", "actualSource=${it.source} elapsed=${android.os.SystemClock.elapsedRealtime() - proxyStartedAt}ms")
        } ?: run {
            ctx?.let { app -> MusicSourceHealthManager.recordFailure(app, "网易云", "netease_proxy_failed") }
            MusicLog.trace(traceId, "fallback.netease.end", "failed", "elapsed=${android.os.SystemClock.elapsedRealtime() - proxyStartedAt}ms")
            null
        }
    }

    private suspend fun resolveUrlAnyInner(
        songId: Long,
        br: Int,
        cacheSource: String = MusicPlaybackPreferences.AUTO,
        traceId: String? = null,
    ): UrlResolution? {
        val ctx = appContext
        val lxItem = if (ctx != null) {
            lxSearchCache[songId] ?: restoreLxItem(ctx, songId) ?: restoreCatalogMeta(ctx, songId)
        } else null

        if (ctx != null && lxItem != null) {
            MusicLog.d("play", "智能取链 start id=$songId item=${lxItem.title}/${lxItem.artist} platform=${lxItem.platform} br=$br")
            val startedAt = android.os.SystemClock.elapsedRealtime()
            val resolved = runCatchingCancellable {
                MusicPlaybackResolver.resolve(ctx, songId, lxItem, br, traceId = traceId)
            }.getOrNull()
            if (resolved != null) {
                val latency = android.os.SystemClock.elapsedRealtime() - startedAt
                cacheResolution(
                    ctx, songId, br, cacheSource,
                    UrlResolution(resolved.url, resolved.source, resolved.quality)
                )
                MusicLog.d("play", "智能取链 success source=${resolved.source} quality=${resolved.quality} latency=${latency}ms")
                rememberUrlSongId(ctx, resolved.url, songId)
                return UrlResolution(resolved.url, resolved.source, resolved.quality)
            }
            MusicLog.d("play", "智能取链 failed item=${lxItem.title}; platform=${lxItem.platform}")
            val itemPlatform = lxItem.platform.lowercase()
            val isNeteaseItem = itemPlatform == "wy" || itemPlatform == "netease" || itemPlatform.contains("网易")
            val realNcmId = (lxItem.sourceSongId.ifBlank { lxItem.songmid.orEmpty() }).toLongOrNull()?.takeIf { it > 0L }
            if (cacheSource == MusicPlaybackPreferences.NETEASE && isNeteaseItem && realNcmId != null) {
                return neteaseFallback(realNcmId, br, cacheSource = cacheSource, ctx = ctx, traceId = traceId)
            }
            return null
        }

        // 无歌曲元信息：只有明确选择“网易云”才可按真实网易云 id 走兜底；AUTO/其它平台不静默切网易云。
        if (cacheSource == MusicPlaybackPreferences.NETEASE) {
            return neteaseFallback(songId, br, cacheSource = cacheSource, ctx = ctx, traceId = traceId)
        }
        return null
    }

    /** runCatching for suspend operations without swallowing coroutine cancellation. */
    private suspend fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    /**
     * AMLL TTML DB 逐词歌词（网易云 YRC 直链，jsDelivr 镜像国内可达）。
     * 直链：https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics/{id}.yrc
     * 命中返回 YRC 文本，404/失败返回 null（走原链路兜底）。
     */
    suspend fun amllYrcGet(neteaseId: Long): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val url = "https://cdn.jsdelivr.net/gh/amll-dev/amll-ttml-db@main/ncm-lyrics/$neteaseId.yrc"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 6_000
            conn.readTimeout = 6_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) QingFengToolbox")
            conn.instanceFollowRedirects = true
            if (conn.responseCode != 200) return@runCatching null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /** 歌词完整数据：普通 LRC + 翻译 + 网易云 YRC 逐字歌词。 */
    suspend fun lyricDetailedAny(songId: Long): MusicLyricPayload {
        // LX 歌曲优先：songId 若在 LX 搜索缓存里（伪 id），走平台歌词（酷狗 hash / QQ songmid）
        // 缓存 miss 时尝试从持久化恢复（App 重启后仍可查）
        var lxItem = lxSearchCache[songId]
        if (lxItem == null) {
            appContext?.let { lxItem = restoreLxItem(it, songId) }
        }
        val resolvedLx = lxItem
        // AMLL TTML DB 只对网易云真实 ID 有意义；LX 伪 ID 必然 404，先查会白等 6 秒。
        if (resolvedLx == null) {
            val amllYrc = runCatching { amllYrcGet(songId) }.getOrNull()
            if (!amllYrc.isNullOrBlank()) return MusicLyricPayload(lrc = "", yrc = amllYrc)
        }
        if (resolvedLx != null) {
            // 先走已导入 LX 脚本的标准 lyric 动作（可同时返回翻译/罗马音/YRC），
            // 脚本未声明或执行失败时再回退到原生平台歌词接口。
            val scriptLyrics = appContext?.let { ctx ->
                runCatching { LxRuntime.resolveLyric(ctx, resolvedLx) }.getOrNull()
            }
            if (scriptLyrics != null && (scriptLyrics.lrc.isNotBlank() || scriptLyrics.yrc.isNotBlank())) {
                return scriptLyrics
            }
            // 原生平台歌词：酷狗优先 KRC、QQ 优先 QRC，保留翻译/罗马音；旧 LRC 接口只作兜底。
            val nativeLyrics = runCatching { LxMusicResolver.lyricDetailed(resolvedLx) }.getOrNull()
            if (nativeLyrics != null && (nativeLyrics.lrc.isNotBlank() || nativeLyrics.yrc.isNotBlank())) {
                return nativeLyrics
            }
            // LX 的网易云条目没有 hash/songmid，但保留真实数字 songId；直接拿网易云歌词。
            if (resolvedLx.platform == "wy" || resolvedLx.platform == "netease") {
                val neteaseId = resolvedLx.sourceSongId.toLongOrNull()
                if (neteaseId != null && neteaseId > 0L) {
                    val ncmLyrics = runCatching {
                        if (isDirectMode()) NcmDirectClient.lyricGetDetailed(neteaseId)
                        else lyricDetailed(neteaseId)
                    }.getOrNull()
                    if (ncmLyrics != null && (ncmLyrics.lrc.isNotBlank() || ncmLyrics.yrc.isNotBlank())) {
                        return ncmLyrics
                    }
                }
            }
        }
        return if (isDirectMode()) {
            runCatching { NcmDirectClient.lyricGetDetailed(songId) }.getOrElse {
                runCatching { NcmDirectClient.lyricDetailed(songId) }.getOrElse {
                    runCatching { lyricDetailed(songId) }.getOrDefault(MusicLyricPayload())
                }
            }
        } else lyricDetailed(songId)
    }

    /** 普通歌词兼容入口。 */
    suspend fun lyricAny(songId: Long): String = lyricDetailedAny(songId).lrc

    /** 在线搜索歌曲，返回 [OnlineSong] 列表 */
    suspend fun search(keywords: String, limit: Int = 30): List<OnlineSong> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            // 新版优先 /cloudsearch；路由不存在或返回 200 错误体时回退 /search。
            val modern = runCatching {
                get("/cloudsearch", mapOf(
                    "keywords" to keywords,
                    "type" to "1",
                    "limit" to limit.toString(),
                ))
            }.getOrNull()
            val modernSongs = modern?.optJSONObject("result")?.optJSONArray("songs")
            val songs = modernSongs ?: runCatching {
                get("/search", mapOf("keywords" to keywords, "limit" to limit.toString()))
            }.getOrNull()?.optJSONObject("result")?.optJSONArray("songs")
                ?: return@withContext emptyList()
            parseSongs(songs, limit)
        }.getOrDefault(emptyList())
    }
    /** 代理返回的网易云 URL：跳过 freeTrialInfo 非空的 30 秒试听链接，只接受完整版。 */
    private fun firstFullNcmUrl(json: JSONObject?): String? {
        val data = json?.optJSONArray("data") ?: return null
        for (i in 0 until data.length()) {
            val song = data.optJSONObject(i) ?: continue
            val trial = song.opt("freeTrialInfo")
            if (trial != null && trial != JSONObject.NULL) continue
            val url = song.optString("url")
            if (url.isNotBlank() && url != "null") return url
        }
        return null
    }

    /** 获取歌曲播放地址（可指定音质） */
    suspend fun songUrl(songId: Long, level: String = "standard"): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val modern = runCatching {
                get("/song/url/v1", mapOf("id" to songId.toString(), "level" to level))
            }.getOrNull()
            firstFullNcmUrl(modern) ?: run {
                val legacy = get("/song/url", mapOf("id" to songId.toString(), "level" to level))
                firstFullNcmUrl(legacy)
            }
        }.getOrNull()
    }

    /** 获取完整歌词（兼容 NeteaseCloudMusicApi 的 lrc/tlyric/yrc 字段）。 */
    suspend fun lyricDetailed(songId: Long): MusicLyricPayload = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/lyric", mapOf("id" to songId.toString()))
            MusicLyricPayload(
                lrc = json.optJSONObject("lrc")?.optString("lyric").orEmpty(),
                translation = json.optJSONObject("tlyric")?.optString("lyric").orEmpty(),
                yrc = json.optJSONObject("yrc")?.optString("lyric").orEmpty(),
                roman = json.optJSONObject("romalrc")?.optString("lyric").orEmpty(),
            )
        }.getOrDefault(MusicLyricPayload())
    }

    /** 普通歌词兼容入口。 */
    suspend fun lyric(songId: Long): String = lyricDetailed(songId).lrc

    /** 通用搜索：歌曲 / 专辑 / 歌手 / 歌单。直连通道只保证歌曲搜索，其它类型走兼容 API。 */
    suspend fun searchAny(keywords: String, type: MusicSearchType, limit: Int = 30): List<OnlineSong> {
        // 单曲搜索必须先按当前平台分派（QQ/酷狗/酷我/咪咕各自通道）；只有专辑/歌手/歌单目录仍是网易云能力。
        if (type == MusicSearchType.SONG) return searchAny(keywords, limit)
        val selectedPlatform = appContext?.let { MusicSourceStore.searchPlatform(it) }
        if (selectedPlatform != null &&
            selectedPlatform != MusicSourceStore.SearchPlatform.NETEASE &&
            selectedPlatform != MusicSourceStore.SearchPlatform.AGGREGATE
        ) return emptyList()
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = get("/cloudsearch", mapOf("keywords" to keywords, "type" to type.code.toString(), "limit" to limit.toString()))
                val result = json.optJSONObject("result") ?: return@withContext emptyList()
                when (type) {
                    MusicSearchType.ALBUM -> parseAlbumSearchResults(result.optJSONArray("albums"), limit)
                    MusicSearchType.ARTIST -> parseArtistSearchResults(result.optJSONArray("artists"), limit)
                    MusicSearchType.PLAYLIST -> parsePlaylistsAsSongs(result.optJSONArray("playlists"), limit)
                    MusicSearchType.SONG -> parseSongs(result.optJSONArray("songs"), limit)
                }
            }.getOrDefault(emptyList())
        }
    }

    /**
     * 强类型目录搜索：仅返回 Album / Artist / Playlist 目录实体，不混入 OnlineSong。
     * Discover 旧入口仍保留兼容包装；独立搜索页使用本方法，确保目录实体无法进入播放队列。
     */
    suspend fun searchCatalogAny(keywords: String, type: MusicSearchType, limit: Int = 30): List<MusicCatalogEntry> =
        withContext(Dispatchers.IO) {
            val selectedPlatform = appContext?.let { MusicSourceStore.searchPlatform(it) }
            if (selectedPlatform != null &&
                selectedPlatform != MusicSourceStore.SearchPlatform.NETEASE &&
                selectedPlatform != MusicSourceStore.SearchPlatform.AGGREGATE
            ) return@withContext emptyList()
            if (type == MusicSearchType.SONG) return@withContext emptyList()
            try {
                val json = get("/cloudsearch", mapOf(
                    "keywords" to keywords,
                    "type" to type.code.toString(),
                    "limit" to limit.toString(),
                ))
                val result = json.optJSONObject("result") ?: return@withContext emptyList()
                when (type) {
                    MusicSearchType.ALBUM -> parseAlbumEntries(result.optJSONArray("albums"), limit)
                    MusicSearchType.ARTIST -> parseArtistEntries(result.optJSONArray("artists"), limit)
                    MusicSearchType.PLAYLIST -> parsePlaylistEntries(result.optJSONArray("playlists"), limit)
                    MusicSearchType.SONG -> emptyList()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                emptyList()
            }
        }

    /** 热搜关键词，供搜索页做联想/入口。 */
    suspend fun hotSearchKeywords(limit: Int = 12): List<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/search/hot/detail")
            val data = json.optJSONArray("data") ?: return@withContext emptyList()
            (0 until minOf(limit, data.length())).mapNotNull { i -> data.optJSONObject(i)?.optString("searchWord")?.takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    /** 热搜：跟随搜索平台（QQ→smartbox、酷我→热歌搜索、其他→网易云）。 */
    suspend fun hotSearchAny(limit: Int = 8): List<String> {
        val ctx = appContext
        if (ctx != null) {
            val plat = MusicSourceStore.searchPlatform(ctx)
            if (plat == MusicSourceStore.SearchPlatform.BILIBILI ||
                plat == MusicSourceStore.SearchPlatform.QISHUI
            ) return emptyList()
            return when (plat) {
                MusicSourceStore.SearchPlatform.QQ ->
                    runCatching { LxMusicResolver.hotKeywordsQq(limit) }.getOrDefault(emptyList())
                MusicSourceStore.SearchPlatform.KUWO ->
                    runCatching { LxMusicResolver.hotKeywordsKuwo(limit) }.getOrDefault(emptyList())
                MusicSourceStore.SearchPlatform.KUGOU ->
                    runCatching { LxMusicResolver.hotKeywordsKugou(limit) }.getOrDefault(emptyList())
                MusicSourceStore.SearchPlatform.MIGU ->
                    runCatching { LxMusicResolver.hotKeywordsMigu(limit) }.getOrDefault(emptyList())
                MusicSourceStore.SearchPlatform.NETEASE,
                MusicSourceStore.SearchPlatform.AGGREGATE -> hotSearchKeywords(limit)
                else -> emptyList()
            }
        }
        return emptyList()
    }

    /** 搜索框默认词。 */
    suspend fun searchDefault(): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { get("/search/default").optString("data").takeIf { it.isNotBlank() }.orEmpty() }.getOrDefault("")
    }

    /** 首页新歌速递。 */
    suspend fun personalizedNewSongs(limit: Int = 20): List<OnlineSong> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/personalized/newsong", mapOf("limit" to limit.toString()))
            val result = json.optJSONArray("result") ?: return@withContext emptyList()
            (0 until minOf(limit, result.length())).mapNotNull { i ->
                val wrapper = result.optJSONObject(i) ?: return@mapNotNull null
                val song = wrapper.optJSONObject("song") ?: wrapper
                parseSong(song)
            }
        }.getOrDefault(emptyList())
    }

    /** 歌单分类。返回名字用于二级筛选 UI。 */
    suspend fun playlistCategories(): List<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/playlist/catlist")
            val cats = mutableListOf<String>()
            json.optJSONArray("sub")?.let { arr ->
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let(cats::add)
            }
            cats.distinct()
        }.getOrDefault(emptyList())
    }

    /**
     * 加载专辑/歌手目录页。模型和页面分层参考 MeloX 的 Artist / Album / Song 设计：
     * 目录实体不再伪装成 OnlineSong 播放条目，只有 songs 才进入播放队列。
     */
    suspend fun catalogDetail(type: MusicSearchType, id: Long): MusicCatalogPage? = withContext(Dispatchers.IO) {
        if (id == 0L || type == MusicSearchType.SONG || type == MusicSearchType.PLAYLIST) return@withContext null
        if (id < 0L) {
            if (type != MusicSearchType.ALBUM && type != MusicSearchType.ARTIST) return@withContext null
            val ctx = appContext ?: return@withContext null
            val ref = restoreQqCatalog(ctx, id) ?: return@withContext null
            val expectedKind = if (type == MusicSearchType.ALBUM) QQ_CATALOG_KIND_ALBUM else QQ_CATALOG_KIND_ARTIST
            if (qqCatalogKind(id) != expectedKind) return@withContext null
            return@withContext runCatching { qqCatalogDetail(ctx, type, id, ref) }.getOrNull()
        }
        runCatching {
            when (type) {
                MusicSearchType.ALBUM -> {
                    val json = get("/album", mapOf("id" to id.toString()))
                    val album = json.optJSONObject("album") ?: json.optJSONObject("data")?.optJSONObject("album")
                        ?: return@runCatching null
                    val artists = jsonArtistNames(album)
                    val artistArray = album.optJSONArray("artists")
                        ?: album.optJSONObject("artist")?.let { JSONArray().put(it) }
                    val relatedArtists = parseArtistEntries(artistArray, 12)
                    val songs = parseSongs(json.optJSONArray("songs") ?: json.optJSONObject("data")?.optJSONArray("songs"), 200)
                    val publishTime = album.optLong("publishTime", 0L).takeIf { it > 0L }
                        ?.let { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date(it)) }
                    val meta = listOfNotNull(
                        album.optInt("size").takeIf { it > 0 }?.let { "$it 首" },
                        album.optString("type").takeIf { it.isNotBlank() },
                        publishTime,
                    ).joinToString(" · ")
                    MusicCatalogPage(
                        id = id,
                        type = MusicSearchType.ALBUM,
                        title = album.optString("name", "未知专辑"),
                        subtitle = artists,
                        coverUrl = album.optString("picUrl").ifBlank { album.optString("blurPicUrl") },
                        description = album.optString("description").ifBlank { album.optString("briefDesc") },
                        metadata = meta,
                        songs = songs,
                        relatedArtists = relatedArtists,
                    )
                }
                MusicSearchType.ARTIST -> {
                    val detailJson = get("/artist/detail", mapOf("id" to id.toString()))
                    val artist = detailJson.optJSONObject("data")?.optJSONObject("artist")
                        ?: detailJson.optJSONObject("artist")
                        ?: detailJson.optJSONObject("data")
                        ?: return@runCatching null
                    val songs = artistSongs(id, 100)
                    val albumsJson = get("/artist/album", mapOf("id" to id.toString(), "limit" to "50", "offset" to "0"))
                    val albumArray = albumsJson.optJSONArray("hotAlbums")
                        ?: albumsJson.optJSONArray("albums")
                        ?: albumsJson.optJSONObject("artist")?.optJSONArray("hotAlbums")
                    val related = parseAlbumEntries(albumArray, 50)
                    val alias = artist.optJSONArray("alias")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }.joinToString(" / ")
                    }.orEmpty()
                    val info = listOfNotNull(
                        artist.optInt("musicSize").takeIf { it > 0 }?.let { "$it 首作品" },
                        artist.optInt("albumSize").takeIf { it > 0 }?.let { "$it 张专辑" },
                    ).joinToString(" · ")
                    MusicCatalogPage(
                        id = id,
                        type = MusicSearchType.ARTIST,
                        title = artist.optString("name", "未知歌手"),
                        subtitle = alias,
                        coverUrl = artist.optString("img1v1Url").ifBlank { artist.optString("avatar") }.ifBlank { artist.optString("picUrl") },
                        description = artist.optString("briefDesc").ifBlank { artist.optString("description") },
                        metadata = info,
                        songs = songs,
                        relatedAlbums = related,
                    )
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun jsonArtistNames(obj: JSONObject): String {
        val artists = obj.optJSONArray("artists") ?: obj.optJSONArray("ar")
        if (artists != null) {
            val names = (0 until artists.length()).mapNotNull { index ->
                artists.optJSONObject(index)?.optString("name")?.takeIf { it.isNotBlank() }
            }
            if (names.isNotEmpty()) return names.joinToString(" / ")
        }
        return obj.optJSONObject("artist")?.optString("name").orEmpty()
    }

    private fun parseArtistEntries(array: JSONArray?, limit: Int): List<MusicCatalogEntry> {
        if (array == null) return emptyList()
        return (0 until minOf(limit, array.length())).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id")
            val name = item.optString("name").takeIf { it.isNotBlank() }
            if (id <= 0L || name == null) return@mapNotNull null
            MusicCatalogEntry(
                id = id,
                type = MusicSearchType.ARTIST,
                title = name,
                subtitle = item.optJSONArray("alias")?.let { aliases ->
                    (0 until aliases.length()).map { aliases.optString(it) }.filter { it.isNotBlank() }.joinToString(" / ")
                }.orEmpty(),
                coverUrl = item.optString("img1v1Url").ifBlank { item.optString("picUrl") }.ifBlank { item.optString("avatar") },
                detail = listOfNotNull(
                    item.optInt("albumSize").takeIf { it > 0 }?.let { "$it 张专辑" },
                    item.optInt("musicSize").takeIf { it > 0 }?.let { "$it 首作品" },
                ).joinToString(" · "),
            )
        }
    }

    private fun parsePlaylistEntries(array: JSONArray?, limit: Int): List<MusicCatalogEntry> {
        if (array == null) return emptyList()
        return (0 until minOf(limit, array.length())).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id")
            val name = item.optString("name").takeIf { it.isNotBlank() }
            if (id <= 0L || name == null) return@mapNotNull null
            val creator = item.optJSONObject("creator")?.optString("nickname").orEmpty()
            val detail = listOfNotNull(
                item.optInt("trackCount").takeIf { it > 0 }?.let { "$it 首歌曲" },
                item.optLong("playCount").takeIf { it > 0L }?.let { "播放 ${formatMusicCount(it)}" },
            ).joinToString(" · ")
            MusicCatalogEntry(
                id = id,
                type = MusicSearchType.PLAYLIST,
                title = name,
                subtitle = creator,
                coverUrl = item.optString("coverImgUrl").ifBlank { item.optString("picUrl") },
                detail = detail,
            )
        }
    }

    private fun parseAlbumEntries(array: JSONArray?, limit: Int): List<MusicCatalogEntry> {
        if (array == null) return emptyList()
        return (0 until minOf(limit, array.length())).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id")
            val name = item.optString("name").takeIf { it.isNotBlank() }
            if (id <= 0L || name == null) return@mapNotNull null
            MusicCatalogEntry(
                id = id,
                type = MusicSearchType.ALBUM,
                title = name,
                subtitle = jsonArtistNames(item),
                coverUrl = item.optString("picUrl").ifBlank { item.optString("blurPicUrl") },
                detail = item.optInt("size").takeIf { it > 0 }?.let { "$it 首" }.orEmpty(),
            )
        }
    }

    /** 专辑详情中的歌曲。 */
    suspend fun albumSongs(albumId: Long, limit: Int = 100): List<OnlineSong> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/album", mapOf("id" to albumId.toString()))
            val songs = json.optJSONArray("songs") ?: return@withContext emptyList()
            parseSongs(songs, limit)
        }.getOrDefault(emptyList())
    }

    /** 歌手热门歌曲。 */
    suspend fun artistSongs(artistId: Long, limit: Int = 50): List<OnlineSong> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/artist/songs", mapOf("id" to artistId.toString(), "limit" to limit.toString()))
            val songs = json.optJSONArray("songs") ?: return@withContext emptyList()
            parseSongs(songs, limit)
        }.getOrDefault(emptyList())
    }

    /** 歌曲评论摘要。UI 可选择只显示数量/摘要，不需要复制完整评论正文。 */
    suspend fun commentSummary(songId: Long, limit: Int = 20): MusicCommentSummary? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/comment/music", mapOf("id" to songId.toString(), "limit" to limit.toString()))
            val total = json.optInt("total", 0)
            val hot = json.optJSONArray("hotComments") ?: JSONArray()
            val comments = (0 until minOf(limit, hot.length())).mapNotNull { i ->
                val obj = hot.optJSONObject(i) ?: return@mapNotNull null
                MusicComment(
                    user = obj.optJSONObject("user")?.optString("nickname").orEmpty(),
                    likedCount = obj.optInt("likedCount", 0),
                    text = obj.optString("content").orEmpty(),
                )
            }
            MusicCommentSummary(total, comments)
        }.getOrNull()
    }

    /** 记录播放 url -> songId 映射（供播放页歌词查询用） */
    fun rememberUrlSongId(context: Context, url: String, songId: Long) {
        context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .edit().putLong("url_song_${url.hashCode()}", songId).apply()
        sweepMusicApiPrefs(context)
    }

    /** 持久化 LX 搜索结果（songId → 原生 id hash/songmid），供重启后取链/歌词恢复 */
    fun rememberLxItem(context: Context, songId: Long, item: LxMusicResolver.LxSearchItem) {
        // 内存缓存上限：超限清空重建（搜索项是临时数据，prefs 持久层不受影响，重建只多一次 prefs 读）
        if (lxSearchCache.size >= MAX_LX_CACHE) lxSearchCache.clear()
        lxSearchCache[songId] = item
        val o = org.json.JSONObject().apply {
            put("title", item.title)
            put("artist", item.artist)
            put("album", item.album)
            put("hash", item.hash ?: "")
            put("songmid", item.songmid ?: "")
            put("durationMs", item.durationMs)
            put("coverUrl", item.coverUrl)
            put("platform", item.platform)
            put("sourceSongId", item.sourceSongId)
        }
        context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .edit().putString("lx_item_$songId", o.toString()).apply()
        sweepMusicApiPrefs(context)
    }

    /**
     * 记住在线歌曲（网易云/其它目录结果）的元信息，供之后切换平台时构造跨平台搜索条件。
     * LX 搜索项已有 lxSearchCache，不在这里覆盖。写入 SharedPreferences，App 重启后仍可切源。
     */
    fun rememberOnlineSong(context: Context, song: OnlineSong) {
        if (song.id <= 0L || song.title.isBlank()) return
        if (lxSearchCache.containsKey(song.id)) return
        val firstTag = song.platformTag.split('/').firstOrNull { it.isNotBlank() }.orEmpty()
        val platform = when {
            firstTag.contains("酷狗") -> "kg"
            firstTag.contains("QQ", ignoreCase = true) -> "tx"
            firstTag.contains("酷我") -> "kw"
            firstTag.contains("咪咕") -> "mg"
            else -> "wy"
        }
        rememberCatalogSongMeta(context, song.id, song.title, song.artist, song.album, song.durationMs, song.coverUrl, platform)
    }

    /** 记住当前播放歌曲的元信息（播放页切源/错误恢复时，历史队列可能没有缓存元信息）。 */
    fun rememberCatalogSongMeta(
        context: Context,
        songId: Long,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        coverUrl: String,
        platform: String = "wy",
    ) {
        if (songId <= 0L || title.isBlank()) return
        if (lxSearchCache.containsKey(songId)) return
        val normalizedPlatform = platform.ifBlank { "wy" }
        val numericId = songId.toString()
        val item = LxMusicResolver.LxSearchItem(
            title = title,
            artist = artist,
            album = album,
            songmid = if (normalizedPlatform == "wy" || normalizedPlatform == "netease") numericId else null,
            durationMs = durationMs,
            coverUrl = coverUrl,
            platform = normalizedPlatform,
            sourceSongId = if (normalizedPlatform == "wy" || normalizedPlatform == "netease") numericId else "",
        )
        if (catalogMetaCache.size >= MAX_LX_CACHE) catalogMetaCache.clear()
        catalogMetaCache[songId] = item
        val o = org.json.JSONObject().apply {
            put("title", item.title)
            put("artist", item.artist)
            put("album", item.album)
            put("songmid", item.songmid.orEmpty())
            put("durationMs", item.durationMs)
            put("coverUrl", item.coverUrl)
            put("platform", item.platform)
            put("sourceSongId", item.sourceSongId)
        }
        context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .edit().putString(SONG_META_PREFIX + songId, o.toString()).apply()
        sweepMusicApiPrefs(context)
    }

    private fun restoreCatalogMeta(context: Context, songId: Long): LxMusicResolver.LxSearchItem? {
        catalogMetaCache[songId]?.let { return it }
        val raw = context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .getString(SONG_META_PREFIX + songId, null) ?: return null
        return runCatching {
            val o = org.json.JSONObject(raw)
            val platform = o.optString("platform").ifBlank { "wy" }
            LxMusicResolver.LxSearchItem(
                title = o.optString("title"),
                artist = o.optString("artist"),
                album = o.optString("album"),
                songmid = o.optString("songmid").ifBlank { null },
                durationMs = o.optLong("durationMs"),
                coverUrl = o.optString("coverUrl"),
                platform = platform,
                sourceSongId = o.optString("sourceSongId"),
            ).also {
                if (catalogMetaCache.size >= MAX_LX_CACHE) catalogMetaCache.clear()
                catalogMetaCache[songId] = it
            }
        }.getOrNull()
    }

    /**
     * 账号歌单曲目直接按平台原生 ID 注册取链项：
     * 避免把已登录平台的会员曲目二次搜索成其它平台匿名结果；网易云/QQ 原生取链随后可携带账号 Cookie。
     */
    fun rememberAccountTrack(context: Context, track: MusicAccountTrack): OnlineSong? {
        val platform = when (track.platformId) {
            "netease" -> "wy"
            "qq" -> "tx"
            else -> return null
        }
        val id = track.id.trim()
        if (id.isBlank()) return null
        val item = LxMusicResolver.LxSearchItem(
            title = track.title,
            artist = track.artist,
            album = track.album,
            songmid = id,
            durationMs = track.durationMs,
            coverUrl = track.coverUrl,
            platform = platform,
            sourceSongId = id,
        )
        val pseudoId = stableLxId(item)
        rememberLxItem(context, pseudoId, item)
        return item.toOnlineSong(pseudoId)
    }

    /** 【P2 清理】music_api prefs 键无上限增长（url_song_* 与 lx_item_* 每首歌一条）。
     *  仅清理这两类缓存前缀键（base_url/source_mode 等配置键绝不触碰）；
     *  超量时删除最旧的一半（SharedPreferences 不保存插入时间，退化为删一半缓存键控制总量）。 */
    private fun sweepMusicApiPrefs(context: Context) {
        val prefs = context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
        val cacheKeys = prefs.all.keys.filter {
            it.startsWith("url_song_") || it.startsWith("lx_item_") || it.startsWith(SONG_META_PREFIX)
        }
        if (cacheKeys.size <= 1024) return
        val toRemove = cacheKeys.take(cacheKeys.size / 2)
        val editor = prefs.edit()
        toRemove.forEach { editor.remove(it) }
        editor.apply()
    }

    /** 从持久化恢复 LX 搜索项（启动后首次取链/歌词时调用） */
    fun restoreLxItem(context: Context, songId: Long): LxMusicResolver.LxSearchItem? {
        lxSearchCache[songId]?.let { return it }
        val raw = context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
            .getString("lx_item_$songId", null) ?: return null
        return runCatching {
            val o = org.json.JSONObject(raw)
            LxMusicResolver.LxSearchItem(
                title = o.optString("title"),
                artist = o.optString("artist"),
                album = o.optString("album"),
                hash = o.optString("hash").ifBlank { null },
                songmid = o.optString("songmid").ifBlank { null },
                durationMs = o.optLong("durationMs"),
                coverUrl = o.optString("coverUrl"),
                platform = o.optString("platform").ifBlank { "" },
                sourceSongId = o.optString("sourceSongId"),
            ).also {
                // 内存缓存上限（与 rememberLxItem 一致）
                if (lxSearchCache.size >= MAX_LX_CACHE) lxSearchCache.clear()
                lxSearchCache[songId] = it
            }
        }.getOrNull()
    }
    /** 根据播放 url 反查 songId（无则 null） */
    fun songIdForUrl(context: Context, url: String): Long? {
        val prefs = context.getSharedPreferences("music_api", Context.MODE_PRIVATE)
        val id = prefs.getLong("url_song_${url.hashCode()}", -1L)
        return if (id > 0) id else null
    }

    /** 根据播放 url 反查封面：优先 LX 搜索缓存/目录元信息，其次网易云歌曲详情，
     *  最后按歌名/歌手跨平台补封面（QQ → 网易云 → iTunes），解决酷狗等平台接口不返回封面的问题。
     *  suspend + 强制 IO：内部是阻塞 HttpURLConnection，不允许在主线程调用。 */
    suspend fun coverUrlFor(
        context: Context,
        url: String,
        fallbackTitle: String = "",
        fallbackArtist: String = "",
    ): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val songId = songIdForUrl(context, url)
        val lxItem = songId?.let { restoreLxItem(context, it) ?: restoreCatalogMeta(context, it) }
        // 1) LX 搜索缓存/目录元信息（部分平台搜索项自带 coverUrl）
        lxItem?.coverUrl?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        // 2) 执行 LX 标准 pic 动作；脚本未声明/返回失败时继续走原生封面接口。
        lxItem?.let { item ->
            runCatching { LxRuntime.resolvePic(context, item) }.getOrNull()
                ?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        }
        // 3) 网易云歌曲详情封面：只在平台为网易云或旧映射（无平台信息）时使用 songId，避免把酷狗伪 ID 当网易云 ID。
        val platform = lxItem?.platform.orEmpty().lowercase()
        val neteaseId = when {
            platform in setOf("wy", "netease") -> lxItem?.sourceSongId?.takeIf { it.isNotBlank() }
                ?: lxItem?.songmid?.takeIf { it.isNotBlank() }
            lxItem == null -> songId?.toString()
            else -> null
        }
        if (!neteaseId.isNullOrBlank()) {
            runCatching {
                val json = get("/song/detail?ids=$neteaseId")
                json.optJSONArray("songs")?.optJSONObject(0)
                    ?.optJSONObject("al")?.optString("picUrl")
            }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        }
        // 4) 跨平台按「歌手|标题」补封面（酷狗/汽水等接口没有 Image 时尤其需要）。
        val title = lxItem?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val artist = lxItem?.artist?.takeIf { it.isNotBlank() } ?: fallbackArtist
        if (title.isNotBlank()) LocalCoverResolver.coverFor(context, title, artist) else null
    }


    /** 根据在线 URL 反查展示音源，供 Mini Player / 播放器状态展示。 */
    fun sourceLabelForUrl(context: Context, url: String): String {
        val songId = songIdForUrl(context, url) ?: return "本地"
        val item = restoreLxItem(context, songId) ?: restoreCatalogMeta(context, songId)
            ?: return "在线音源"
        return MusicPlaybackResolver.platformLabel(item.platform)
    }


    /** 排行榜（0=云音乐热歌榜 1=新歌榜 2=飙升榜 3=原创榜）；offset 用于榜单翻页。 */
    suspend fun toplist(idx: Int = 0, limit: Int = 20, offset: Int = 0): List<OnlineSong> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val safeLimit = limit.coerceIn(1, 100)
            val safeOffset = offset.coerceAtLeast(0)
            val json = get("/toplist/detail")
            val list = json.optJSONArray("list") ?: return@withContext emptyList()
            val ids = longArrayOf(19723756L, 3779629L, 3778678L, 2884035L)
            val targetId = if (idx in ids.indices) ids[idx] else ids[0]
            val target = (0 until list.length()).firstNotNullOfOrNull { i ->
                list.optJSONObject(i)?.takeIf { it.optLong("id") == targetId }
            } ?: return@withContext emptyList()
            val tracks = target.optJSONArray("tracks") ?: return@withContext emptyList()
            val end = minOf(safeOffset + safeLimit, tracks.length())
            if (safeOffset >= end) emptyList()
            else (safeOffset until end).mapNotNull { i ->
                val t = tracks.optJSONObject(i) ?: return@mapNotNull null
                OnlineSong(
                    id = t.optLong("id"),
                    title = t.optString("name", "未知"),
                    artist = t.optJSONArray("ar")?.let { arr ->
                        (0 until arr.length()).joinToString("/") { arr.optJSONObject(it)?.optString("name") ?: "" }
                    } ?: "",
                    album = t.optJSONObject("al")?.optString("name") ?: "",
                    durationMs = t.optLong("dt"),
                    coverUrl = normalizeMusicImageUrl(t.optJSONObject("al")?.optString("picUrl")),
                    songUrl = null,
                    platformTag = "网易云",
                    qualityTag = musicQualityTagForBr(t.optInt("br", t.optInt("bri", 0))),
                )
            }
        }.getOrDefault(emptyList())
    }

    /** 推荐歌单（歌单广场） */
    suspend fun personalizedPlaylists(limit: Int = 20): List<OnlinePlaylist> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val json = get("/personalized", mapOf("limit" to limit.toString()))
            val list = json.optJSONArray("result") ?: return@withContext emptyList()
            (0 until list.length()).mapNotNull { i ->
                parseOnlinePlaylist(list.optJSONObject(i) ?: return@mapNotNull null)
            }
        }.getOrDefault(emptyList())
    }

    /** 歌单详情（含歌曲列表） */
    suspend fun playlistDetail(id: Long, limit: Int = 50): List<OnlineSong> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            // 新版优先拿完整曲目；路由不存在/200 错误体时回退 /playlist/detail。
            val modern = runCatching {
                get("/playlist/track/all", mapOf(
                    "id" to id.toString(),
                    "limit" to limit.toString(),
                    "offset" to "0",
                ))
            }.getOrNull()
            val tracks = modern?.optJSONArray("songs")
                ?: runCatching {
                    get("/playlist/detail", mapOf("id" to id.toString()))
                }.getOrNull()?.let { json ->
                    json.optJSONObject("playlist")?.optJSONArray("tracks")
                        ?: json.optJSONObject("result")?.optJSONArray("tracks")
                }
                ?: return@withContext emptyList()
            (0 until minOf(limit, tracks.length())).mapNotNull { i ->
                parseSong(tracks.optJSONObject(i) ?: return@mapNotNull null)
            }
        }.getOrDefault(emptyList())
    }
    private fun formatMusicCount(value: Long): String = when {
        value >= 100_000_000L -> "%.1f 亿".format(java.util.Locale.ROOT, value / 100_000_000.0)
        value >= 10_000L -> "%.1f 万".format(java.util.Locale.ROOT, value / 10_000.0)
        else -> value.toString()
    }

    private fun parseSong(obj: JSONObject): OnlineSong? {
        val id = obj.optLong("id")
        if (id <= 0L) return null
        val artists = obj.optJSONArray("ar") ?: obj.optJSONArray("artists")
        val artist = artists?.let { arr -> (0 until arr.length()).joinToString("/") { arr.optJSONObject(it)?.optString("name").orEmpty() } }.orEmpty()
        val albumObj = obj.optJSONObject("al") ?: obj.optJSONObject("album")
        val br = obj.optInt("br", obj.optInt("bri", obj.optJSONObject("privilege")?.optInt("maxbr", 0) ?: 0))
        return OnlineSong(
            id = id,
            title = obj.optString("name", "未知歌曲"),
            artist = artist.ifBlank { "未知歌手" },
            album = albumObj?.optString("name").orEmpty(),
            durationMs = obj.optLong("dt", obj.optLong("duration", 0L)),
            coverUrl = normalizeMusicImageUrl(albumObj?.optString("picUrl")),
            songUrl = null,
            // 信息展示借鉴：网易云榜单/搜索源默认带平台标 + 统一音质标（列表可见）
            platformTag = "网易云",
            qualityTag = musicQualityTagForBr(br),
            albumId = albumObj?.optLong("id", 0L) ?: 0L,
            artistIds = if (artists == null) emptyList() else (0 until artists.length()).mapNotNull {
                artists.optJSONObject(it)?.optLong("id")?.takeIf { value -> value > 0L }
            },
            publishTime = obj.optLong("publishTime", 0L),
            popularity = obj.optInt("pop", obj.optInt("popularity", 0)),
            playCount = obj.optLong("playCount", obj.optLong("play_count", obj.optLong("listenCount", 0L))),
            fee = obj.optInt("fee", 0),
            mvId = obj.optLong("mv", 0L),
            alias = (obj.optJSONArray("alia") ?: obj.optJSONArray("tns"))?.let { array ->
                (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.joinToString(" / ")
            }.orEmpty(),
        )
    }

    /** 通用目录搜索解析。Album / Artist / Playlist 各自保留类型，不伪装成歌曲。 */
    fun parseSearchResults(json: JSONObject, type: MusicSearchType): List<OnlineSong> {
        val result = json.optJSONObject("result") ?: return emptyList()
        return when (type) {
            MusicSearchType.SONG -> parseSongs(result.optJSONArray("songs"), 40)
            MusicSearchType.ALBUM -> parseAlbumSearchResults(result.optJSONArray("albums"), 40)
            MusicSearchType.ARTIST -> parseArtistSearchResults(result.optJSONArray("artists"), 40)
            MusicSearchType.PLAYLIST -> parsePlaylistsAsSongs(result.optJSONArray("playlists"), 40)
        }
    }

    private fun parseAlbumSearchResults(array: JSONArray?, limit: Int): List<OnlineSong> {
        if (array == null) return emptyList()
        return (0 until minOf(limit, array.length())).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id")
            val title = item.optString("name").takeIf { it.isNotBlank() }
            if (id <= 0L || title == null) return@mapNotNull null
            val count = item.optInt("size")
            OnlineSong(
                id = id,
                title = title,
                artist = jsonArtistNames(item),
                album = "",
                durationMs = 0L,
                coverUrl = item.optString("picUrl").ifBlank { item.optString("blurPicUrl") },
                songUrl = null,
                platformTag = "专辑",
                resultType = MusicSearchType.ALBUM,
                detailText = listOfNotNull(count.takeIf { it > 0 }?.let { "$it 首曲目" }, item.optString("type").takeIf { it.isNotBlank() }).joinToString(" · "),
            )
        }
    }

    private fun parseArtistSearchResults(array: JSONArray?, limit: Int): List<OnlineSong> {
        if (array == null) return emptyList()
        return (0 until minOf(limit, array.length())).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id")
            val title = item.optString("name").takeIf { it.isNotBlank() }
            if (id <= 0L || title == null) return@mapNotNull null
            val detail = listOfNotNull(
                item.optInt("albumSize").takeIf { it > 0 }?.let { "$it 张专辑" },
                item.optInt("musicSize").takeIf { it > 0 }?.let { "$it 首作品" },
            ).joinToString(" · ")
            OnlineSong(
                id = id,
                title = title,
                artist = item.optJSONArray("alias")?.let { aliases ->
                    (0 until aliases.length()).map { aliases.optString(it) }.filter { it.isNotBlank() }.joinToString(" / ")
                }.orEmpty(),
                album = "",
                durationMs = 0L,
                coverUrl = item.optString("img1v1Url").ifBlank { item.optString("picUrl") },
                songUrl = null,
                platformTag = "歌手",
                resultType = MusicSearchType.ARTIST,
                detailText = detail,
            )
        }
    }

    private fun parseSongs(array: JSONArray?, limit: Int): List<OnlineSong> {
        if (array == null) return emptyList()
        return (0 until minOf(limit, array.length())).mapNotNull { i -> parseSong(array.optJSONObject(i) ?: return@mapNotNull null) }
    }

    private fun parsePlaylistsAsSongs(array: JSONArray?, limit: Int): List<OnlineSong> {
        if (array == null) return emptyList()
        return (0 until minOf(limit, array.length())).mapNotNull { i ->
            val p = array.optJSONObject(i) ?: return@mapNotNull null
            val id = p.optLong("id")
            if (id <= 0L) return@mapNotNull null
            OnlineSong(
                id = id,
                title = p.optString("name", "歌单"),
                artist = p.optJSONObject("creator")?.optString("nickname").orEmpty(),
                album = "",
                durationMs = 0L,
                coverUrl = p.optString("coverImgUrl").ifBlank { p.optString("picUrl") },
                songUrl = null,
                platformTag = "歌单",
                resultType = MusicSearchType.PLAYLIST,
                detailText = listOfNotNull(
                    p.optInt("trackCount").takeIf { it > 0 }?.let { "$it 首歌曲" },
                    p.optLong("playCount").takeIf { it > 0L }?.let { "播放 ${formatMusicCount(it)}" },
                ).joinToString(" · "),
            )
        }
    }


}

data class MusicLyricPayload(
    val lrc: String = "",
    val translation: String = "",
    val yrc: String = "",
    val roman: String = "",
)

/** 在线歌曲 */
private fun neteaseLevelForBr(br: Int): String = when {
    br >= 900_000 -> "lossless"
    br >= 320_000 -> "exhigh"
    br >= 192_000 -> "higher"
    else -> "standard"
}

private fun stableLxId(item: LxMusicResolver.LxSearchItem): Long {
    val raw = listOf(item.platform, item.hash.orEmpty(), item.songmid.orEmpty(), item.title, item.artist).joinToString("|")
    // 回退原始 hashCode 实现：保证新旧 APK 之间 id 一致（UUID 算法会导致旧收藏/历史/缓存 id 失配，
    // 使 restoreLxItem 查不到持久化项 → 歌词退化为按伪 id 请求 → 404 空歌词）
    return (raw.hashCode().toLong() and 0x7fffffffL) + 0x4000000000000000L
}
@Immutable
data class OnlineSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val coverUrl: String,
    val songUrl: String?,
    val qualityTag: String = "",      // 音质标：HQ / SQ / 母带 / FLAC 等
    val platformTag: String = "",     // 平台标：网易云 / QQ / 酷狗 / 酷我 / 咪咕
    val resultType: MusicSearchType = MusicSearchType.SONG,
    val detailText: String = "",
    // 以下字段只用于详情页/信息补全，列表行不强行塞满。
    val albumId: Long = 0L,
    val artistIds: List<Long> = emptyList(),
    val publishTime: Long = 0L,
    val popularity: Int = 0,
    val fee: Int = 0,
    val mvId: Long = 0L,
    val alias: String = "",
    // 真实播放量（平台接口提供时写入；未提供保持 0，由 popularity 热度值兜底排序）
    val playCount: Long = 0L,
)
/** 在线歌单 */
@Immutable
data class OnlinePlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String,
    val trackCount: Int,
    val playCount: Long,
    val description: String = "",
    val creatorName: String = "",
    val creatorAvatarUrl: String = "",
    val creatorId: Long = 0L,
    val tags: List<String> = emptyList(),
    val createTime: Long = 0L,
    val updateTime: Long = 0L,
    val subscribedCount: Long = 0L,
    val shareCount: Long = 0L,
    val commentCount: Long = 0L,
    val subscribed: Boolean = false,
    val official: Boolean = false,
    val highQuality: Boolean = false,
    val category: String = "",
)

/** 每日推荐：接口给的歌曲 + 推荐理由 + 日期。 */
@Immutable
data class MusicDailyRecommendation(
    val dateLabel: String,
    val songs: List<OnlineSong> = emptyList(),
    val reasons: Map<Long, String> = emptyMap(),
)

/** 歌单元数据 + 曲目，供歌单/榜单详情共用。 */
@Immutable
data class MusicPlaylistDetail(
    val playlist: OnlinePlaylist,
    val songs: List<OnlineSong>,
    val isChart: Boolean = false,
)
/** 官方排行榜信息（对齐 MobMusic：网易云 /api/toplist 榜单列表）。 */
@Immutable
data class NcmToplistInfo(
    val id: Long,
    val name: String,
    val description: String = "",
    val coverUrl: String = "",
    val playCount: Long = 0L,
    val subscribedCount: Long = 0L,
    val trackCount: Int = 0,
    val updateFrequency: String = "",
    val type: String = "",   // 非空 ToplistType 表示官方榜单；空值作为全球/特色榜单保留
    val copywriter: String = "",
    val creatorName: String = "",
    val updateTime: Long = 0L,
) {
    val isOfficialToplist: Boolean get() = type.isNotBlank()
}

@Immutable
data class MusicCatalogEntry(
    val id: Long,
    val type: MusicSearchType,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String = "",
    val detail: String = "",
)

@Immutable
data class MusicCatalogPage(
    val id: Long,
    val type: MusicSearchType,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String = "",
    val description: String = "",
    val metadata: String = "",
    val songs: List<OnlineSong> = emptyList(),
    val relatedAlbums: List<MusicCatalogEntry> = emptyList(),
    val relatedArtists: List<MusicCatalogEntry> = emptyList(),
)
@Immutable
data class MusicComment(
    val user: String,
    val likedCount: Int,
    val text: String,
)
@Immutable
data class MusicCommentSummary(
    val total: Int,
    val hotComments: List<MusicComment>,
)

/** LX 搜索项 → 兼容的 OnlineSong（携带伪 id 用于取链映射） */
fun LxMusicResolver.LxSearchItem.toOnlineSong(pseudoId: Long): OnlineSong =
    OnlineSong(
        id = pseudoId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        coverUrl = coverUrl,
        songUrl = null,
        // 平台标（借鉴 MobiMusic：每首歌显示来源平台徽标；聚合搜索 platform 可能是 kg/tx 多源合并）
        platformTag = platform.split('/').filter { it.isNotBlank() }.mapNotNull { single ->
            when (single) {
                "kg" -> "酷狗"
                "tx" -> "QQ"
                "wy" -> "网易云"
                "kw" -> "酷我"
                "mg" -> "咪咕"
                else -> null
            }
        }.joinToString("/"),
        // 音质标来自 LX 搜索结果的 qualityTypes；拿不到就留空，不在 UI 上伪造
        qualityTag = musicQualityTagForVariants(qualityTypes),
        popularity = popularity,
        playCount = playCount,
    )
