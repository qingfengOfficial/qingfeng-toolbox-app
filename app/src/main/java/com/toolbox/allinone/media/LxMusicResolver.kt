package com.toolbox.allinone.media

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CompletableDeferred

/**
 * LX 音源解析器：当用户勾选启用某个 LX 自定义音源脚本时，
 * 搜索走真实平台接口（酷狗/QQ），拿到 hash/songmid 后
 * 交给 QuickJS 引擎调用脚本的 apis[source].musicUrl() 获取播放地址。
 *
 * 链路（已实测）：
 *   酷狗 song_search_v2 → FileHash/HQFileHash
 *   QQ smartbox_new    → mid (songmid)
 *   → LxJsEngine.resolveMusicUrl(sourceId, {hash|songmid}, quality)
 */
object LxMusicResolver {

    /** LX 脚本源 id → 平台搜索类型 */
    private val sourcePlatform = mapOf(
        "kg" to Platform.KUGOU,
        "kugou" to Platform.KUGOU,
        "kw" to Platform.KUWO,
        "kuwo" to Platform.KUWO,
        "tx" to Platform.QQ,
        "qq" to Platform.QQ,
        "wy" to Platform.NETEASE,
        "netease" to Platform.NETEASE,
        "mg" to Platform.MIGU,
        "migu" to Platform.MIGU,
    )

    private enum class Platform { KUGOU, KUWO, QQ, NETEASE, MIGU }

    data class LxQualityVariant(
        val type: String,
        val size: String = "",
        val hash: String = "",
    )

    data class LxSearchItem(
        val title: String,
        val artist: String,
        val album: String,
        val hash: String? = null,      // 酷狗
        val songmid: String? = null,   // QQ
        val durationMs: Long = 0L,
        val coverUrl: String = "",
        val platform: String = "",     // kg/tx/wy/kw/mg（来源平台，供音质/平台标展示）
        val albumId: String = "",
        val strMediaMid: String = "",  // QQ media mid（旧版脚本参数）
        val albumMid: String = "",     // QQ album mid
        val copyrightId: String = "",  // 咪咕版权 ID
        val lrcUrl: String = "",
        val mrcUrl: String = "",
        val trcUrl: String = "",
        val sourceSongId: String = "", // 平台原始数字 ID / songId
        val qualityTypes: List<LxQualityVariant> = emptyList(),
    )

    /**
     * 用真实平台搜索接口搜索，返回带原生 id 的结果列表。
     */
    suspend fun search(sourceId: String, keywords: String, limit: Int = 20): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            val platform = sourcePlatform[sourceId] ?: return@withContext emptyList()
            runCatching {
                when (platform) {
                    Platform.KUGOU -> searchKugou(keywords, limit)
                    Platform.KUWO -> searchKuwo(keywords, limit)
                    Platform.QQ -> searchQq(keywords, limit)
                    Platform.NETEASE -> searchNetease(keywords, limit)
                    Platform.MIGU -> searchMigu(keywords, limit)
                }
            }.getOrDefault(emptyList())
        }

    /**
     * 按平台搜索（供搜索源切换复用）：返回 OnlineSong 兼容结果。
     * @param platformKey "kugou" / "qq" / "netease" / "aggregate" / "kuwo" / "bilibili" / "qishui"
     */
    suspend fun searchByPlatform(
        platformKey: String,
        keywords: String,
        limit: Int = 20,
    ): List<LxSearchItem> = withContext(Dispatchers.IO) {
        runCatching {
            when (platformKey) {
                "kugou" -> searchKugou(keywords, limit)
                "qq" -> searchQq(keywords, limit)
                "kuwo" -> searchKuwo(keywords, limit)
                "migu", "mg" -> searchMigu(keywords, limit)
                // 【真聚合+竞速首达】网易云/QQ/酷狗/酷我四平台并发搜索：
                //  - 任一平台先返回非空 → 等 300ms 缓冲窗口让快的同伴赶上 → 立即收（不再等最慢平台）
                //  - 4s 总闸兜底，超时返回已收集的（防某平台卡死拖住整体）
                //  - 同一首歌（title+artist 归一化相等）合并去重，封面/时长/专辑缺的补齐，platform 合并非空 id 优先
                "aggregate" -> {
                    // 每个平台 async：返回 (平台标签, 结果列表)；成功且非空时立即通知 winner
                    val winner = CompletableDeferred<Unit>()
                    val results = java.util.concurrent.ConcurrentHashMap<String, List<LxSearchItem>>()
                    val jobs = listOf(
                        "netease" to async {
                            val r = runCatching { searchNetease(keywords, limit) }.getOrDefault(emptyList())
                            results["netease"] = r
                            if (r.isNotEmpty()) winner.complete(Unit)
                        },
                        "kugou" to async {
                            val r = runCatching { searchKugou(keywords, limit) }.getOrDefault(emptyList())
                            results["kugou"] = r
                            if (r.isNotEmpty()) winner.complete(Unit)
                        },
                        "qq" to async {
                            val r = runCatching { searchQq(keywords, limit) }.getOrDefault(emptyList())
                            results["qq"] = r
                            if (r.isNotEmpty()) winner.complete(Unit)
                        },
                        "kuwo" to async {
                            val r = runCatching { searchKuwo(keywords, limit) }.getOrDefault(emptyList())
                            results["kuwo"] = r
                            if (r.isNotEmpty()) winner.complete(Unit)
                        },
                        "migu" to async {
                            val r = runCatching { searchMigu(keywords, limit) }.getOrDefault(emptyList())
                            results["migu"] = r
                            if (r.isNotEmpty()) winner.complete(Unit)
                        },
                    )
                    // 总闸：4s 或 winner 触发（任一平台先出结果）+ 300ms 缓冲等快的同伴
                    val firstWin = withTimeoutOrNull(4_000) { winner.await() }
                    // 首达后给 300ms 窗口收集其它已完成的平台（不等慢平台）
                    if (firstWin != null) delay(300)
                    // 全败快速退出：所有平台都完成且全空 → 立即返回空，不白等
                    if (results.values.all { it.isEmpty() }) {
                        jobs.forEach { it.second.cancel() }
                        return@runCatching emptyList<LxSearchItem>()
                    }
                    // 合并：按平台耗时升序（有记录的平台按完成先后自然有序），aggregateKey 去重 + 信息互补
                    val mergedMap = LinkedHashMap<String, LxSearchItem>()
                    listOf("netease", "kugou", "qq", "kuwo", "migu").forEach { plat ->
                        results[plat].orEmpty().forEach { item ->
                            val key = aggregateKey(item)
                            val exist = mergedMap[key]
                            if (exist == null) {
                                mergedMap[key] = item
                            } else {
                                // 信息互补：album/duration/coverUrl 空白或 0 的用其它平台补齐；platform 合并；id 非空优先
                                mergedMap[key] = exist.copy(
                                    album = exist.album.ifBlank { item.album },
                                    durationMs = if (exist.durationMs > 0L) exist.durationMs else item.durationMs,
                                    coverUrl = exist.coverUrl.ifBlank { item.coverUrl },
                                    platform = mergePlatform(exist.platform, item.platform),
                                    hash = exist.hash ?: item.hash,
                                    songmid = exist.songmid ?: item.songmid,
                                )
                            }
                        }
                    }
                    // 取消未完成的协程（避免泄漏）
                    jobs.forEach { it.second.cancel() }
                    mergedMap.values.toList()
                }
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    /** 聚合搜索的合并键：归一的 歌名|歌手（跨平台同一首歌归并到一条）。 */
    private fun aggregateKey(item: LxSearchItem): String {
        val t = item.title.trim().lowercase()
            .replace(Regex("\\s+"), "")
            .replace(Regex("[·•.]+"), "")
            .replace(Regex("(?i)\\s*(吉他版|钢琴版|伴奏|翻唱|现场|Live|DJ版|Remix|Cover|Acoustic|Instrumental)\\.?\\s*$"), "")
        val a = item.artist.trim().lowercase()
            .replace(Regex("\\s+"), "")
            .split('/', '&', ',', '、').firstOrNull()?.trim().orEmpty()
        return "$t|$a"
    }

    /** 聚合平台标签合并：kg/tx/kw 合并成 kg/tx（去重保序）。 */
    private fun mergePlatform(a: String, b: String): String {
        val parts = (a + "/" + b).split('/').filter { it.isNotBlank() }.distinct()
        return parts.joinToString("/")
    }

    /**
     * 转换为 LX Mobile 2.x 的旧版 MusicInfo 参数形态。保留 source/songmid/hash/albumId、
     * quality 列表和封面等脚本常读字段；额外 ID 别名仅作兼容，不改变原始平台标识。
     */
    fun toLxMusicInfo(item: LxSearchItem): JSONObject {
        val platform = item.platform.substringBefore('/').lowercase().let { raw ->
            when (raw) {
                "kugou" -> "kg"
                "qq", "tencent" -> "tx"
                "kuwo" -> "kw"
                "netease" -> "wy"
                "migu" -> "mg"
                else -> raw
            }
        }
        val primaryId = item.songmid?.takeIf { it.isNotBlank() }
            ?: item.sourceSongId.takeIf { it.isNotBlank() }
            ?: item.hash.orEmpty()
        // 与 LX Mobile toOldMusicInfo 的真实结构一致：types 是对象数组，_types 是按音质索引的元数据表。
        // 不虚构源未提供的音质/文件大小；没有平台细节时保留空数组/对象，由脚本按请求音质自行取链。
        val types = JSONArray()
        val qualityMap = JSONObject()
        item.qualityTypes.distinctBy { it.type }.forEach { variant ->
            if (variant.type.isBlank()) return@forEach
            val meta = JSONObject()
            if (variant.size.isNotBlank()) meta.put("size", variant.size)
            if (variant.hash.isNotBlank()) meta.put("hash", variant.hash)
            types.put(JSONObject().apply {
                put("type", variant.type)
                if (variant.size.isNotBlank()) put("size", variant.size)
                if (variant.hash.isNotBlank()) put("hash", variant.hash)
            })
            qualityMap.put(variant.type, meta)
        }
        return JSONObject().apply {
            put("name", item.title)
            put("singer", item.artist)
            put("artist", item.artist)
            put("source", platform)
            put("songmid", item.songmid ?: item.sourceSongId)
            put("interval", (item.durationMs.coerceAtLeast(0L) / 1_000L))
            put("albumName", item.album)
            put("img", item.coverUrl)
            put("typeUrl", JSONObject())
            put("albumId", item.albumId)
            put("types", types)
            put("_types", qualityMap)
            if (platform == "kg" && !item.hash.isNullOrBlank()) put("hash", item.hash)
            if (item.strMediaMid.isNotBlank()) put("strMediaMid", item.strMediaMid)
            if (item.albumMid.isNotBlank()) put("albumMid", item.albumMid)
            if (item.copyrightId.isNotBlank()) put("copyrightId", item.copyrightId)
            if (item.lrcUrl.isNotBlank()) put("lrcUrl", item.lrcUrl)
            if (item.mrcUrl.isNotBlank()) put("mrcUrl", item.mrcUrl)
            if (item.trcUrl.isNotBlank()) put("trcUrl", item.trcUrl)
            put("songId", item.sourceSongId)
            put("id", item.sourceSongId.ifBlank { item.hash.orEmpty() })
            put("rid", primaryId)
            put("musicId", primaryId)
            put("duration", (item.durationMs.coerceAtLeast(0L) / 1_000L).toString())
            put("coverUrl", item.coverUrl)
        }
    }

    /** 调用 LX 脚本 musicUrl(song, quality)。 */
    suspend fun resolveUrl(engine: LxJsEngine, sourceId: String, item: LxSearchItem, quality: String, traceId: String? = null): String? {
        if (item.title.isBlank() || (item.hash.isNullOrBlank() && item.songmid.isNullOrBlank())) return null
        return engine.invokeSourceAction(sourceId, "musicUrl", toLxMusicInfo(item), quality, traceId)
    }

    /** 调用 LX 脚本 lyric(song)，返回结构化歌词 JSON；不支持动作时由 Runtime 回退其他脚本/平台。 */
    suspend fun resolveLyric(engine: LxJsEngine, sourceId: String, item: LxSearchItem): String? =
        engine.invokeSourceAction(sourceId, "lyric", toLxMusicInfo(item), "music")

    /** 调用 LX 脚本 pic(song)，只接受 HTTP(S) 图片 URL。 */
    suspend fun resolvePic(engine: LxJsEngine, sourceId: String, item: LxSearchItem): String? =
        engine.invokeSourceAction(sourceId, "pic", toLxMusicInfo(item), "music")

    /**
     * QQ 官方取链：GetVkeyServer 拿真实播放地址（purl）。
     * 实测 GetCdnDispatch.keepalivefile 是保活测试文件（与歌曲无关，所有歌返回同一 C400004TsFuW2mZbRR，
     * 且返回 {} 不可播）——已弃用。GetVkeyServer 返回真实 filename+purl；
     * 若 VIP 受限（result=104003）返回 null，由上层回退其它音源。
     */
    suspend fun qqPlayUrl(songmid: String, quality: String = "128k"): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val guid = java.util.UUID.randomUUID().toString().replace("-", "").take(32)
                val req = JSONObject().apply {
                    put("req", JSONObject().apply {
                        put("module", "vkey.GetVkeyServer")
                        put("method", "CgiGetVkey")
                        put("param", JSONObject().apply {
                            put("guid", guid)
                            put("songmid", JSONArray().put(songmid))
                            put("songtype", JSONArray().put(0))
                            put("uin", "0")
                            put("loginflag", 1)
                            put("platform", "20")
                        })
                    })
                }
                val url = "https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=" +
                    java.net.URLEncoder.encode(req.toString(), "UTF-8")
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://y.qq.com/")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                // keep-alive 复用，不 disconnect
                val data = JSONObject(text).optJSONObject("req")?.optJSONObject("data")
                    ?: return@runCatching null
                val info = data.optJSONArray("midurlinfo")?.optJSONObject(0) ?: return@runCatching null
                val purl = info.optString("purl").ifBlank { return@runCatching null }
                val sip = data.optJSONArray("sip")?.optString(0) ?: return@runCatching null
                // sip 末尾已带 /，purl 是相对路径（如 C400xxx.m4a?vkey=...）
                sip.trimEnd('/') + "/" + purl
            }.getOrNull()
        }

    /**
     * 酷我取链：antiserver 转链（实测返回真实 mp3 直链，替代失效节点）。
     */
    suspend fun kuwoPlayUrl(musicId: String, quality: String = "mp3"): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://antiserver.kuwo.cn/anti.s?type=convert_url&rid=$musicId&format=$quality&response=url"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                text.trim().takeIf { it.startsWith("http") }
            }.getOrNull()
        }

    /** 兼容旧调用点的非 LX 直链入口；具体回退由 MusicPlaybackResolver 统一调度。 */
    /** 兼容旧调用点的直链入口：不再访问已废弃的第三方转链节点。 */
    suspend fun directUrl(item: LxSearchItem, quality: String = "128k"): String? = when {
        item.platform.equals("kw", true) && !item.hash.isNullOrBlank() && item.hash.all(Char::isDigit) ->
            runCatching { kuwoPlayUrl(item.hash, "mp3") }.getOrNull()
        item.platform.equals("tx", true) && !item.songmid.isNullOrBlank() ->
            runCatching { qqPlayUrl(item.songmid, quality) }.getOrNull()
        item.platform.equals("wy", true) && !item.songmid.isNullOrBlank() && item.songmid.all(Char::isDigit) ->
            runCatching { NcmDirectClient.songUrlGet(item.songmid.toLong(), qualityBr(quality)) }.getOrNull()
        else -> null
    }

    private fun qualityBr(quality: String): Int = when (quality) {
        "flac" -> 999_000
        "320k" -> 320_000
        "192k" -> 192_000
        else -> 128_000
    }


    private suspend fun searchKugou(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://songsearch.kugou.com/song_search_v2?keyword=" +
                    URLEncoder.encode(keywords, "UTF-8") +
                    "&page=1&pagesize=$limit&clientver=20000&platform=WebFilter&filter=2&iscorrection=1&privilege_filter=0"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://www.kugou.com/")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                // keep-alive 复用，不 disconnect
                val data = JSONObject(text).optJSONObject("data") ?: return@runCatching emptyList()
                val lists = data.optJSONArray("lists") ?: return@runCatching emptyList()
                (0 until lists.length()).mapNotNull { i ->
                    val s = lists.optJSONObject(i) ?: return@mapNotNull null
                    LxSearchItem(
                        title = s.optString("SongName"),
                        artist = s.optString("SingerName"),
                        album = s.optString("AlbumName"),
                        hash = s.optString("FileHash").ifBlank { s.optString("HQFileHash") },
                        songmid = s.optString("Audioid").takeIf { it.isNotBlank() },
                        durationMs = (s.optDouble("Duration") * 1000).toLong(),
                        // 酷狗 Image 字段是 imge.kugou.com 模板（含 {size} 占位），
                        // 实测替换成 400 即返回真实封面图（HTTP 200, image/jpeg）；https 化防明文。
                        coverUrl = s.optString("Image").takeIf { it.isNotBlank() }
                            ?.replace("{size}", "400")
                            ?.let { if (it.startsWith("http://")) "https://" + it.removePrefix("http://") else it }
                            .orEmpty(),
                        platform = "kg",
                        albumId = s.optString("AlbumID"),
                        sourceSongId = s.optString("Audioid"),
                        qualityTypes = listOf(
                            LxQualityVariant("128k", s.optString("FileSize"), s.optString("FileHash")),
                            LxQualityVariant("320k", s.optString("HQFileSize"), s.optString("HQFileHash")),
                            LxQualityVariant("flac", s.optString("SQFileSize"), s.optString("SQFileHash")),
                            LxQualityVariant("flac24bit", s.optString("ResFileSize"), s.optString("ResFileHash")),
                        ).filter { it.hash.isNotBlank() || (it.size.isNotBlank() && it.size != "0") },
                    )
                }
            }.getOrDefault(emptyList())
        }

    /**
     * 酷我搜索（借鉴 MobiMusic search.kuwo.cn/r.s，实测可用，含音质/大小字段）。
     */
    /**
     * 酷我搜索公开入口（供取链兜底用：QQ/酷狗歌曲同名搜酷我）。
     */
    suspend fun searchKuwoPublic(keywords: String, limit: Int = 3): List<LxSearchItem> =
        searchKuwo(keywords, limit)
    private suspend fun searchKuwo(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://search.kuwo.cn/r.s?client=kt&all=" +
                    URLEncoder.encode(keywords, "UTF-8") +
                    "&pn=0&rn=$limit&vipver=1&ft=music&encoding=utf8"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                // 响应是类 XML/键值格式，用正则抽字段
                fun field(name: String): String {
                    val m = Regex("""(?m)^$name=(.*)$""").find(text) ?: return ""
                    return m.groupValues[1].trim().removePrefix("\"").removeSuffix("\"")
                }
                // 一个歌曲块从 AACxx_PID 开始（酷我 musicId；无 MUSIC_ID 字段）
                val ids = Regex("""(?m)^AAC\d+_PID=(\d+)""").findAll(text).toList().map { it.groupValues[1] }
                if (ids.isEmpty()) return@runCatching emptyList()
                val artists = Regex("""(?m)^AARTIST=(.*)$""").findAll(text).toList()
                val names = Regex("""(?m)^SONGNAME=(.*)$""").findAll(text).toList()
                val albums = Regex("""(?m)^ALBUM=(.*)$""").findAll(text).toList()
                val albumsId = Regex("""(?m)^ALBUMID=(\d+)""").findAll(text).toList()
                // 酷我封面：搜索块里有 hts_MVPIC（https 直连实测可用，HTTP 200 image/jpeg）
                // 与 IMG（http 版，https 直改失败）二选一，优先 hts_MVPIC
                val covers = Regex("""(?m)^hts_MVPIC=(.*)$""").findAll(text).toList()
                    .ifEmpty { Regex("""(?m)^IMG=(.*)$""").findAll(text).toList() }
                (0 until minOf(limit, ids.size)).mapNotNull { i ->
                    fun valAt(list: List<MatchResult>): String =
                        if (i < list.size) list[i].groupValues[1].trim().removePrefix("\"").removeSuffix("\"") else ""
                    val id = ids[i]
                    LxSearchItem(
                        title = valAt(names),
                        artist = valAt(artists),
                        album = valAt(albums),
                        songmid = id,
                        hash = id, // 清风原生酷我直链回退内部使用；对 LX 旧 MusicInfo 不暴露为 hash
                        durationMs = 0L,
                        coverUrl = valAt(covers),
                        platform = "kw",
                        albumId = valAt(albumsId),
                        sourceSongId = id,
                    )
                }
            }.getOrDefault(emptyList())
        }

/**
     * QQ 发现页热歌榜（fcg_v8_toplist_cp，实测可用，含 songmid/albummid 完整字段）。
     */
    suspend fun discoverQq(limit: Int = 20): List<LxSearchItem> = discoverQqToplist(26, limit)

    /** QQ 官方榜单：26 热歌、27 新歌、62 飙升、52 原创；offset 对应 song_begin。 */
    suspend fun discoverQqToplist(topId: Int, limit: Int = 30, offset: Int = 0): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTopId = topId.takeIf { it in setOf(26, 27, 62, 52, 4) } ?: 26
                val safeLimit = limit.coerceIn(1, 100)
                val safeOffset = offset.coerceAtLeast(0)
                val url = "https://c.y.qq.com/v8/fcg-bin/fcg_v8_toplist_cp.fcg?format=json&topid=$safeTopId&type=top&song_begin=$safeOffset&song_num=$safeLimit"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://y.qq.com/")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val songlist = JSONObject(text).optJSONArray("songlist") ?: return@runCatching emptyList()
                (0 until songlist.length()).mapNotNull { i ->
                    val s = songlist.optJSONObject(i)?.optJSONObject("data") ?: return@mapNotNull null
                    val mid = s.optString("songmid")
                    LxSearchItem(
                        title = s.optString("songname"),
                        artist = s.optJSONArray("singer")?.let { arr ->
                            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }
                                .joinToString("/")
                        } ?: "",
                        album = s.optString("albumname"),
                        songmid = mid.takeIf { it.isNotBlank() },
                        durationMs = s.optLong("interval") * 1000L,
                        coverUrl = s.optString("albummid").takeIf { it.isNotBlank() }
                            ?.let { "https://y.gtimg.cn/music/photo_new/T002R300x300M000${it}.jpg" } ?: "",
                        platform = "tx",
                        albumId = s.optString("albumid"),
                        strMediaMid = s.optString("strMediaMid"),
                        albumMid = s.optString("albummid"),
                        sourceSongId = s.optString("songid").takeIf { it.isNotBlank() } ?: mid,
                    )
                }
            }.getOrDefault(emptyList())
        }
    /**
     * 获取指定平台的分类榜单。QQ 使用官方榜单 ID；酷狗/酷我优先走榜单接口，
     * 接口不可用时回退到平台自己的分类搜索，避免把其他平台的歌曲伪装成本平台榜单。
     * category: 1 热歌，2 新歌，4 飙升，5 原创。
     */
    suspend fun discoverRanking(
        platformKey: String,
        category: Int,
        limit: Int = 30,
        offset: Int = 0,
    ): List<LxSearchItem> {
        val safeLimit = limit.coerceIn(1, 100)
        val safeOffset = offset.coerceAtLeast(0)
        val keyword = when (category) {
            2 -> "新歌榜"
            4 -> "飙升榜"
            5 -> "原创榜"
            else -> "热歌榜"
        }
        val fetchLimit = (safeOffset + safeLimit).coerceAtMost(100)
        return when (platformKey.lowercase()) {
            "qq", "tx" -> discoverQqToplist(when (category) { 2 -> 27; 4 -> 62; 5 -> 52; else -> 26 }, safeLimit, safeOffset)
            "kuwo", "kw" -> discoverKuwoRanking(category, safeLimit, safeOffset)
                .ifEmpty { searchKuwo(keyword, fetchLimit).drop(safeOffset) }
            "kugou", "kg" -> discoverKugouRanking(category, safeLimit, safeOffset)
                .ifEmpty { searchKugou(keyword, fetchLimit).drop(safeOffset) }
            "migu", "mg" -> searchMigu(keyword, safeLimit, safeOffset)
            else -> emptyList()
        }
    }

    private suspend fun discoverKuwoRanking(category: Int, limit: Int, offset: Int): List<LxSearchItem> = withContext(Dispatchers.IO) {
        runCatching {
            val safeLimit = limit.coerceIn(1, 100)
            val safeOffset = offset.coerceAtLeast(0)
            val bangId = when (category) { 2 -> 17; 4 -> 16; 5 -> 284; else -> 93 }
            val page = safeOffset / safeLimit + 1
            val pageOffset = safeOffset % safeLimit
            val url = "https://www.kuwo.cn/api/www/bang/bang/musicList?bangId=$bangId&pn=$page&rn=$safeLimit"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 6_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            conn.setRequestProperty("Referer", "https://www.kuwo.cn/")
            val root = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val list = root.optJSONObject("data")?.optJSONArray("musicList") ?: return@runCatching emptyList()
            val end = minOf(pageOffset + safeLimit, list.length())
            if (pageOffset >= end) emptyList()
            else (pageOffset until end).mapNotNull { i ->
                val o = list.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("rid").ifBlank { o.optString("musicrid") }.removePrefix("MUSIC_")
                val title = o.optString("name").ifBlank { o.optString("songName") }
                if (id.isBlank() || title.isBlank()) return@mapNotNull null
                LxSearchItem(title = title, artist = o.optString("artist").ifBlank { o.optString("artistName") },
                    album = o.optString("album").ifBlank { o.optString("albumName") }, hash = id,
                    durationMs = o.optLong("duration") * 1000L,
                    coverUrl = o.optString("pic").ifBlank { o.optString("pic120") }.replace("http://", "https://"), platform = "kw")
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun discoverKugouRanking(category: Int, limit: Int, offset: Int): List<LxSearchItem> = withContext(Dispatchers.IO) {
        runCatching {
            val safeLimit = limit.coerceIn(1, 100)
            val safeOffset = offset.coerceAtLeast(0)
            val rankId = when (category) { 2 -> 23784; 4 -> 6666; 5 -> 24971; else -> 8888 }
            val page = safeOffset / safeLimit + 1
            val pageOffset = safeOffset % safeLimit
            val url = "https://mobilecdn.kugou.com/api/v3/rank/song?rankid=$rankId&page=$page&pagesize=$safeLimit"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 6_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            val root = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val list = root.optJSONObject("data")?.optJSONArray("info") ?: return@runCatching emptyList()
            val end = minOf(pageOffset + safeLimit, list.length())
            if (pageOffset >= end) emptyList()
            else (pageOffset until end).mapNotNull { i ->
                val o = list.optJSONObject(i) ?: return@mapNotNull null
                val hash = o.optString("hash").ifBlank { o.optString("FileHash") }
                val filename = o.optString("filename").ifBlank { o.optString("songname") }
                if (hash.isBlank() || filename.isBlank()) return@mapNotNull null
                val split = filename.split(" - ", limit = 2)
                LxSearchItem(title = split.lastOrNull().orEmpty().ifBlank { filename },
                    artist = o.optString("singername").ifBlank { split.firstOrNull().orEmpty() },
                    album = o.optString("album_name"), hash = hash, durationMs = o.optLong("duration") * 1000L,
                    coverUrl = o.optString("imgurl").replace("{size}", "400").replace("http://", "https://"), platform = "kg")
            }
        }.getOrDefault(emptyList())
    }

    /**
     * QQ 热搜词：smartbox_new 接口返回联想词（实测可用）。
     */
    suspend fun hotKeywordsQq(limit: Int = 8): List<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?format=json&key=%E7%83%AD%E6%AD%8C"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val data = JSONObject(text).optJSONObject("data") ?: return@runCatching emptyList()
                val song = data.optJSONObject("song")?.optJSONArray("itemlist") ?: return@runCatching emptyList()
                (0 until song.length()).mapNotNull { i ->
                    song.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }
                }.take(limit)
            }.getOrDefault(emptyList())
        }

    /**
     * 酷我热搜词：搜索"热歌"类目取歌名当热搜（实测可用）。
     */
    suspend fun hotKeywordsKuwo(limit: Int = 8): List<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val kw = searchKuwo("热歌", limit)
                kw.mapNotNull { it.title.takeIf { t -> t.isNotBlank() } }
            }.getOrDefault(emptyList())
        }

    /**
     * 酷狗热搜词：用酷狗搜索"热歌"取歌名；不借用网易云热搜。
     */
    suspend fun hotKeywordsKugou(limit: Int = 8): List<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                searchKugou("热歌", limit).mapNotNull { it.title.takeIf { t -> t.isNotBlank() } }
            }.getOrDefault(emptyList())
        }

    /** 咪咕热搜词：用咪咕搜索"热歌"取歌名；不借用网易云热搜。 */
    suspend fun hotKeywordsMigu(limit: Int = 8): List<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                searchMigu("热歌", limit).mapNotNull { it.title.takeIf { t -> t.isNotBlank() } }
            }.getOrDefault(emptyList())
        }

    /**
     * 酷我发现页：搜"热歌"类目当榜单（实测稳定可用，不再依赖网易云）。
     */
    suspend fun discoverKuwo(limit: Int = 20): List<LxSearchItem> =
        searchByPlatform("kuwo", "热歌", limit)

    /**
     * 酷我歌词：songinfoandlrc 接口（含歌词）。
     */
    suspend fun kuwoLyric(musicId: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://m.kuwo.cn/newh5/singles/songinfoandlrc?musicId=$musicId"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 7_000
            conn.readTimeout = 9_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(text)
            val lrc = obj.optString("lrclist").takeIf { it.isNotBlank() }
                ?: obj.optString("lrc").takeIf { it.isNotBlank() }
            if (lrc != null && lrc.isNotBlank()) lrc else null
        }.getOrNull()
    }

    /** 网易云搜索：供 LX wy/netease 源提供与脚本 sourceId 对齐的原生歌曲 ID。 */
    private suspend fun searchNetease(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                NcmDirectClient.searchGet(keywords, limit).map { song ->
                    LxSearchItem(
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        // 网易云脚本通常读取 id / rid；resolveUrl 会把该值同时写入多种别名。
                        songmid = song.id.toString(),
                        durationMs = song.durationMs,
                        coverUrl = song.coverUrl,
                        platform = "wy",
                    )
                }
            }.getOrDefault(emptyList())
        }

    /**
     * 咪咕搜索：Voyage 在线音乐同源曲库接口（微信小程序通道 search_all.do）。
     * Voyage 的咪咕取链在 libvoyagemusic.so + 授权票据内完成，公开 HTTP 的
     * listen-url 目前返回 201007/870001，不能在本项目直接复刻；这里只把咪咕
     * 作为“搜索/目录”平台接入，播放由 MusicPlaybackResolver 用同曲跨平台匹配兜底，
     * 实际音源会在播放器 source 标注，不伪装成咪咕直链。
     */
    private suspend fun searchMigu(keywords: String, limit: Int, offset: Int = 0): List<LxSearchItem> {
        val safeLimit = limit.coerceIn(1, 100)
        val safeOffset = offset.coerceAtLeast(0)
        // search_all.do 单页最多返回 20 条，多取必须翻页；否则“音乐列表划一下就没了”。
        // offset 在已收集结果上截取，保证榜单翻页不重复。
        val fetchLimit = (safeOffset + safeLimit).coerceAtMost(100)
        val pageCount = ((fetchLimit + 19) / 20).coerceAtMost(5)
        val collected = LinkedHashMap<String, LxSearchItem>()
        for (page in 1..pageCount) {
            val batch = searchMiguPage(keywords, page, 20)
            batch.forEach { item ->
                val key = item.copyrightId.ifBlank { item.songmid.orEmpty() }
                    .ifBlank { "${item.title}|${item.artist}" }
                collected.putIfAbsent(key, item)
            }
            if (batch.size < 20 || collected.size >= fetchLimit) break
        }
        return collected.values.drop(safeOffset).take(safeLimit)
    }

    private suspend fun searchMiguPage(keywords: String, page: Int, pageSize: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val switch = URLEncoder.encode(
                    """{"song":1,"album":0,"singer":0,"tagSong":1,"mvSong":0,"bestShow":1}""",
                    "UTF-8",
                )
                val url = "https://c.musicapp.migu.cn/v1.0/content/search_all.do" +
                    "?text=" + URLEncoder.encode(keywords, "UTF-8") +
                    "&pageNo=$page&pageSize=" + pageSize.coerceIn(1, 20) +
                    "&isCopyright=1&sort=1&searchSwitch=" + switch
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (iPhone; CPU iPhone OS 15_6_1 like Mac OS X) AppleWebKit/605.1.15 " +
                        "(KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.31(0x18001f2f) NetType/WIFI Language/zh_CN",
                )
                conn.setRequestProperty("Referer", "https://servicewechat.com/")
                conn.setRequestProperty("channel", "0140210")
                conn.setRequestProperty("Accept", "application/json")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val result = JSONObject(text).optJSONObject("songResultData")
                    ?.optJSONArray("result") ?: return@runCatching emptyList()
                (0 until result.length()).mapNotNull { i ->
                    val s = result.optJSONObject(i) ?: return@mapNotNull null
                    val copyrightId = s.optString("copyrightId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val singers = s.optJSONArray("singers")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }
                            .filter { it.isNotBlank() }.joinToString("/")
                    }.orEmpty()
                    val album = s.optJSONArray("albums")?.optJSONObject(0)?.optString("name").orEmpty()
                    val cover = s.optJSONArray("imgItems")?.let { arr ->
                        val images = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("img") }
                        images.lastOrNull { it.isNotBlank() } ?: images.firstOrNull { it.isNotBlank() }
                    }.orEmpty()
                    val quality = s.optJSONArray("rateFormats")?.let { arr ->
                        (0 until arr.length()).mapNotNull { idx ->
                            val f = arr.optJSONObject(idx) ?: return@mapNotNull null
                            val type = when (f.optString("formatType").uppercase()) {
                                "LQ" -> "128k"
                                "PQ", "HQ" -> "320k"
                                "SQ" -> "flac"
                                "ZQ", "ZQ24", "ZQ32" -> "flac24bit"
                                else -> ""
                            }
                            val size = f.optString("size")
                            if (type.isBlank() || size.isBlank()) null
                            else LxQualityVariant(type, size)
                        }.distinctBy { it.type }
                    }.orEmpty()
                    LxSearchItem(
                        title = s.optString("name"),
                        artist = singers,
                        album = album,
                        songmid = copyrightId,
                        durationMs = 0L,
                        coverUrl = cover,
                        platform = "mg",
                        albumId = s.optJSONArray("albums")?.optJSONObject(0)?.optString("id").orEmpty(),
                        copyrightId = copyrightId,
                        lrcUrl = s.optString("lyricUrl"),
                        sourceSongId = copyrightId,
                        qualityTypes = quality,
                    )
                }
            }.getOrDefault(emptyList())
        }

    private suspend fun searchQq(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                // musicu.fcg 搜索：返回完整歌曲信息（含 interval 时长），替换 smartbox（无时长）
                val req = JSONObject().apply {
                    put("req", JSONObject().apply {
                        put("module", "music.search.SearchCgiService")
                        put("method", "DoSearchForQQMusicDesktop")
                        put("param", JSONObject().apply {
                            put("num_per_page", limit)
                            put("page_num", 1)
                            put("query", keywords)
                            put("search_type", 0)
                        })
                    })
                }
                val url = "https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=" +
                    java.net.URLEncoder.encode(req.toString(), "UTF-8")
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://y.qq.com")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                // keep-alive 复用，不 disconnect
                val data = JSONObject(text).optJSONObject("req")?.optJSONObject("data")?.optJSONObject("body")
                    ?: return@runCatching emptyList()
                val songs = data.optJSONObject("song")?.optJSONArray("list") ?: return@runCatching emptyList()
                (0 until songs.length()).mapNotNull { i ->
                    val s = songs.optJSONObject(i) ?: return@mapNotNull null
                    val mid = s.optString("mid")
                    val albumInfo = s.optJSONObject("album") ?: JSONObject()
                    val fileInfo = s.optJSONObject("file") ?: JSONObject()
                    val qualityVariants = listOf(
                        "128k" to "size_128mp3",
                        "320k" to "size_320mp3",
                        "flac" to "size_flac",
                        "flac24bit" to "size_hires",
                    ).mapNotNull { (type, field) ->
                        val size = fileInfo.optString(field)
                        size.takeIf { it.isNotBlank() && it != "0" && it != "null" }
                            ?.let { LxQualityVariant(type, it) }
                    }
                    val album = albumInfo.optString("name")
                    LxSearchItem(
                        title = s.optString("name"),
                        artist = s.optJSONArray("singer")?.let { arr ->
                            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }
                                .joinToString("/")
                        } ?: "",
                        album = album,
                        songmid = mid.takeIf { it.isNotBlank() },
                        durationMs = s.optLong("interval") * 1000L,
                        coverUrl = s.optJSONObject("album")?.optString("mid")?.takeIf { it.isNotBlank() }
                            ?.let { "https://y.gtimg.cn/music/photo_new/T002R300x300M000${it}.jpg" } ?: "",
                        platform = "tx",
                        albumId = albumInfo.optString("mid"),
                        strMediaMid = fileInfo.optString("media_mid").ifBlank { s.optString("strMediaMid") },
                        albumMid = albumInfo.optString("mid"),
                        sourceSongId = s.optString("id").takeIf { it.isNotBlank() } ?: mid,
                        qualityTypes = qualityVariants,
                    )
                }
            }.getOrDefault(emptyList())
        }

    /**
     * 按平台查结构化歌词（LX 歌曲补歌词用）：
     * - 酷狗 hash → krcs 两步（search 拿 accesskey → download 拿 KRC，失败再拿 Base64 LRC）
     * - QQ songmid → musicu.fcg `GetPlayLyricInfo` 拿 QRC（失败再走旧 LRC 接口）
     *
     * QRC/KRC 都保留原始密文，交给 LyricCodec/parseAny 解码；这里只负责网络与字段。
     */
    suspend fun lyricDetailed(item: LxSearchItem): MusicLyricPayload? = withContext(Dispatchers.IO) {
        runCatching {
            when {
                !item.hash.isNullOrBlank() -> lyricKugouDetailed(item.hash)
                !item.songmid.isNullOrBlank() -> lyricQqDetailed(item)
                else -> null
            }
        }.getOrNull()
    }

    /** 兼容旧调用：返回能直接交给解析器的文本（优先逐字 KRC/QRC）。 */
    suspend fun lyric(item: LxSearchItem): String? {
        val payload = lyricDetailed(item) ?: return null
        return payload.yrc.ifBlank { payload.lrc }.ifBlank { null }
    }

    private suspend fun lyricKugouDetailed(hash: String): MusicLyricPayload? = withContext(Dispatchers.IO) {
        runCatching {
            // ① 按 hash 搜歌词元信息（拿 id + accesskey）
            val searchUrl = "https://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword=&hash=$hash"
            val c1 = URL(searchUrl).openConnection() as HttpURLConnection
            c1.connectTimeout = 7_000
            c1.readTimeout = 9_000
            c1.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            c1.setRequestProperty("Referer", "https://www.kugou.com/")
            val searchText = c1.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            // keep-alive 复用
            val candidates = JSONObject(searchText).optJSONArray("candidates") ?: return@runCatching null
            val first = candidates.optJSONObject(0) ?: return@runCatching null
            val id = first.optString("id")
            val accesskey = first.optString("accesskey")
            if (id.isBlank() || accesskey.isBlank()) return@runCatching null

            // ② 先拿 KRC（逐字）；失败/空再拿 LRC（Base64 文本）
            val krc = requestKugouLyric(id, accesskey, "krc")
            if (!krc.isNullOrBlank()) {
                // 部分老接口会把 LRC 再包一层 Base64；先检查解出来是不是 LRC，避免把 LRC 当 KRC。
                val lrcPreview = decodeKugouLrc(krc)
                if (lrcPreview.trimStart().startsWith("[")) {
                    return@runCatching MusicLyricPayload(lrc = lrcPreview)
                }
                return@runCatching MusicLyricPayload(yrc = krc)
            }
            val lrcRaw = requestKugouLyric(id, accesskey, "lrc") ?: return@runCatching null
            MusicLyricPayload(lrc = decodeKugouLrc(lrcRaw))
        }.getOrNull()
    }

    private fun requestKugouLyric(id: String, accesskey: String, fmt: String): String? {
        val url = "https://krcs.kugou.com/download?ver=1&client=mobi&id=$id&accesskey=$accesskey&fmt=$fmt&charset=utf8"
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 7_000
        conn.readTimeout = 9_000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
        conn.setRequestProperty("Referer", "https://www.kugou.com/")
        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        // keep-alive 复用
        val json = JSONObject(text)
        val content = json.optJSONObject("data")?.optString("content")
            ?: json.optString("content")
        return content?.takeIf { it.isNotBlank() }
    }

    /** 酷狗 `fmt=lrc` 返回的是 Base64(LRC 文本)，不是明文 LRC。 */
    private fun decodeKugouLrc(raw: String): String {
        val text = raw.trim()
        if (text.startsWith("[")) return text
        return runCatching {
            String(Base64.getDecoder().decode(text), Charsets.UTF_8)
        }.getOrDefault(text)
    }

    private suspend fun lyricQqDetailed(item: LxSearchItem): MusicLyricPayload? = withContext(Dispatchers.IO) {
        runCatching {
            val songmid = item.songmid.orEmpty()
            if (songmid.isBlank()) return@runCatching null
            val songId = item.sourceSongId.toLongOrNull() ?: 0L
            val root = JSONObject()
            root.put("comm", JSONObject().apply {
                put("ct", 24)
                put("cv", 0)
                put("format", "json")
                put("inCharset", "utf-8")
                put("outCharset", "utf-8")
                put("notice", 0)
                put("platform", "yqq.json")
                put("needNewCode", 1)
                put("uin", "0")
            })
            root.put("req_1", JSONObject().apply {
                put("module", "music.musichallSong.PlayLyricInfo")
                put("method", "GetPlayLyricInfo")
                put("param", JSONObject().apply {
                    put("songMID", songmid)
                    put("songID", songId)
                    put("qrc", 1)
                    put("trans", 1)
                    put("roma", 1)
                    put("lrc_t", 0)
                    put("qrc_t", 0)
                    put("trans_t", 0)
                    put("roma_t", 0)
                })
            })
            val conn = URL("https://u.y.qq.com/cgi-bin/musicu.fcg").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 7_000
            conn.readTimeout = 9_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            conn.setRequestProperty("Referer", "https://y.qq.com/")
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(root.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) return@runCatching null
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            // keep-alive 复用，不 disconnect
            val req = JSONObject(text).optJSONObject("req_1") ?: return@runCatching null
            if (req.optInt("code", -1) != 0) return@runCatching null
            val data = req.optJSONObject("data") ?: return@runCatching null
            // crypt=1 是 QQ 新版 EncV2 歌词，当前没有公开稳定的密钥；退回旧 LRC 接口。
            if (data.optInt("crypt", 0) != 0) {
                return@runCatching lyricQqLrc(songmid)
            }
            val raw = qqText(data, "lyric").ifBlank { qqText(data, "qrc") }
            if (raw.isBlank()) return@runCatching null
            val trans = decodeMaybeBase64Lrc(qqText(data, "trans"))
            val roma = decodeMaybeBase64Lrc(qqText(data, "roma"))
            // crypt=0 时 lyric 是十六进制 QRC；老接口也可能回普通 LRC 或 Base64 LRC。
            val normalized = decodeMaybeBase64Lrc(raw)
            if (normalized.trimStart().startsWith("[")) {
                return@runCatching MusicLyricPayload(lrc = normalized, translation = trans, roman = roma)
            }
            MusicLyricPayload(yrc = raw, translation = trans, roman = roma)
        }.getOrNull() ?: runCatching { lyricQqLrc(item.songmid.orEmpty()) }.getOrNull()
    }

    private fun qqText(data: JSONObject, key: String): String {
        val value = data.opt(key)
        return when (value) {
            is String -> value.takeIf { it.isNotBlank() && it != "0" }.orEmpty()
            else -> ""
        }
    }

    private fun decodeMaybeBase64Lrc(value: String): String {
        val text = value.trim()
        if (text.isBlank() || text.startsWith("[")) return text
        return runCatching {
            String(Base64.getDecoder().decode(text), Charsets.UTF_8)
        }.getOrNull()?.takeIf { it.trimStart().startsWith("[") } ?: text
    }

    /** 旧版 QQ 接口兜底：返回明文 LRC。 */
    private suspend fun lyricQqLrc(songmid: String): MusicLyricPayload? = withContext(Dispatchers.IO) {
        runCatching {
            if (songmid.isBlank()) return@runCatching null
            val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=$songmid&format=json&nobase64=1"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 7_000
            conn.readTimeout = 9_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            conn.setRequestProperty("Referer", "https://y.qq.com")
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            // keep-alive 复用，不 disconnect
            val lrc = JSONObject(text).optString("lyric")
            lrc.takeIf { it.isNotBlank() }?.let { MusicLyricPayload(lrc = it) }
        }.getOrNull()
    }
}