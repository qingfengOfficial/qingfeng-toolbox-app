package com.toolbox.allinone.media

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.security.MessageDigest
import java.util.TreeMap
import java.util.UUID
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
        val miguContentId: String = "", // 咪咕单曲详情 ID（resourceinfo.do 的 resourceId）
        val lrcUrl: String = "",
        val mrcUrl: String = "",
        val trcUrl: String = "",
        val sourceSongId: String = "", // 平台原始数字 ID / songId
        val qualityTypes: List<LxQualityVariant> = emptyList(),
        val playCount: Long = 0L,      // 平台真实播放量（仅有接口返回时非 0）
        val popularity: Int = 0,       // 平台热度/拥有量，播放量缺失时作为排序兜底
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
                                    playCount = maxOf(exist.playCount, item.playCount),
                                    popularity = maxOf(exist.popularity, item.popularity),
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

    /** QQ 取链结果：url 为空时 failure 带具体失败阶段/原因，供播放日志定位。 */
    data class QqPlaybackResult(
        val url: String? = null,
        val quality: String = "",
        val failure: String = "",
    )

    /** 从 QQ 返回的 filename / purl 前缀推断实际文件档位；识别不了返回 null，由调用方回退请求档位。 */
    private fun qqQualityFromFile(purl: String, apiFilename: String): String? {
        val names = listOf(apiFilename, purl.substringBefore('?').substringAfterLast('/'))
        for (raw in names) {
            val base = raw.substringBefore('?').substringAfterLast('/').uppercase(java.util.Locale.ROOT)
            if (base.isBlank()) continue
            when {
                base.startsWith("F000") || base.endsWith(".FLAC") -> return "flac"
                base.startsWith("M800") || base.startsWith("O800") -> return "320k"
                base.startsWith("O600") || base.startsWith("C600") -> return "192k"
                base.startsWith("M500") || base.startsWith("C400") -> return "128k"
            }
        }
        return null
    }

    /**
     * QQ 官方取链：GetVkeyServer 拿真实播放地址（purl）。
     * 已登录 QQ 音乐账号时携带 Cookie + 真实 uin 并声明 filename，会员曲目按账号权益返回 purl；
     * 账号链路失败（或未登录）自动回退游客请求。游客/VIP 受限（result=104003）返回 null，由上层回退其它音源。
     * 详细版额外返回实际档位与失败原因，避免上层把请求档位当实际音质展示。
     */
    suspend fun qqPlayUrlDetailed(songmid: String, quality: String = "128k", accountCookie: String? = null): QqPlaybackResult =
        withContext(Dispatchers.IO) {
            suspend fun request(cookie: String?, withFilename: Boolean): QqPlaybackResult {
                return try {
                val guid = java.util.UUID.randomUUID().toString().replace("-", "").take(32)
                val cookieUin = cookie?.let { raw ->
                    Regex("(?:^|;\\s*)(?:uin|wxuin)=([^;]+)", RegexOption.IGNORE_CASE)
                        .find(raw)?.groupValues?.getOrNull(1)
                }?.filter(Char::isDigit)?.takeIf { it.isNotBlank() }
                val req = JSONObject().apply {
                    put("req", JSONObject().apply {
                        put("module", "vkey.GetVkeyServer")
                        put("method", "CgiGetVkey")
                        put("param", JSONObject().apply {
                            put("guid", guid)
                            put("songmid", JSONArray().put(songmid))
                            put("songtype", JSONArray().put(0))
                            put("uin", cookieUin ?: "0")
                            put("loginflag", 1)
                            put("platform", "20")
                            if (withFilename) {
                                val prefix = when {
                                    quality.equals("flac", ignoreCase = true) -> "F000"
                                    quality.equals("320k", ignoreCase = true) -> "M800"
                                    else -> "M500"
                                }
                                val suffix = if (prefix == "F000") "flac" else "mp3"
                                put("filename", JSONArray().put("$prefix$songmid$songmid.$suffix"))
                            }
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
                if (!cookie.isNullOrBlank()) conn.setRequestProperty("Cookie", cookie)
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                // keep-alive 复用，不 disconnect
                val reqObj = JSONObject(text).optJSONObject("req")
                val reqCode = reqObj?.optInt("code", 0) ?: 0
                val data = reqObj?.optJSONObject("data")
                    ?: return QqPlaybackResult(failure = "no_data code=$reqCode")
                val info = data.optJSONArray("midurlinfo")?.optJSONObject(0)
                    ?: return QqPlaybackResult(failure = "no_midurlinfo code=$reqCode")
                val purl = info.optString("purl")
                if (purl.isBlank()) {
                    val resultCode = info.optInt("result", 0)
                    val errType = info.optString("errtype").take(48)
                    return QqPlaybackResult(failure = "purl_empty result=$resultCode errtype=$errType")
                }
                val sip = data.optJSONArray("sip")?.optString(0).orEmpty()
                if (sip.isBlank()) return QqPlaybackResult(failure = "sip_empty")
                // sip 末尾已带 /，purl 是相对路径（如 C400xxx.m4a?vkey=...）
                val actualQuality = qqQualityFromFile(purl, info.optString("filename")) ?: quality
                QqPlaybackResult(url = sip.trimEnd('/') + "/" + purl, quality = actualQuality)
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                QqPlaybackResult(failure = "${error.javaClass.simpleName}: ${error.message.orEmpty().take(120)}")
            }
            }

            val cookie = accountCookie?.trim()?.takeIf { it.isNotBlank() }
            val failures = mutableListOf<String>()
            if (cookie != null) {
                val account = request(cookie, withFilename = true)
                if (account.url != null) return@withContext account
                failures += "account:${account.failure}"
                // 账号请求失败时继续尝试游客，但记录账号失败原因。
            }
            // 游客默认不声明 filename 拿默认档；只有明确请求 320k/无损时才先试目标 filename，
            // 避免 AUTO/高品档每次都多发一次注定拿不到高码率的请求。
            val tryTargetedGuest = quality.equals("flac", ignoreCase = true) || quality.equals("320k", ignoreCase = true)
            if (tryTargetedGuest) {
                val targeted = request(null, withFilename = true)
                if (targeted.url != null) return@withContext targeted
                failures += "guest_filename:${targeted.failure}"
            }
            val guest = request(null, withFilename = false)
            if (guest.url != null) return@withContext guest
            failures += "guest:${guest.failure}"
            QqPlaybackResult(failure = failures.joinToString(" | ").take(260))
        }

    suspend fun qqPlayUrl(songmid: String, quality: String = "128k", accountCookie: String? = null): String? =
        qqPlayUrlDetailed(songmid, quality, accountCookie).url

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
            val primary = runCatching { searchKugouLegacy(keywords, limit) }.getOrDefault(emptyList())
            if (primary.isNotEmpty()) return@withContext primary
            // 旧 song_search_v2 失效/被限流时走 complexsearch.kugou.com 备用通道（带签名，实测匿名可用）。
            runCatching { searchKugouComplex(keywords, limit) }.getOrDefault(emptyList())
        }

    private suspend fun searchKugouLegacy(keywords: String, limit: Int): List<LxSearchItem> =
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
                        playCount = s.optLong("PlayCount", s.optLong("play_count", 0L)),
                        popularity = s.optInt("OwnerCount", s.optInt("HeatLevel", 0)),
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
     * 酷狗 complexsearch 备用通道（v2/search/song，移动端 UA + x-router 头）。
     * 签名：MD5(secret + 按 key 升序拼接 k=v + secret)，实测匿名返回 data.lists 与旧接口同构字段。
     */
    private suspend fun searchKugouComplex(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeLimit = limit.coerceIn(1, 50)
                val now = System.currentTimeMillis().toString()
                val params = TreeMap<String, String>()
                params["appid"] = "1014"
                params["clientver"] = "2000"
                params["clienttime"] = now
                params["mid"] = UUID.randomUUID().toString().replace("-", "").uppercase()
                params["uuid"] = UUID.randomUUID().toString().replace("-", "").uppercase()
                params["dfid"] = "-"
                params["keyword"] = keywords
                params["page"] = "1"
                params["pagesize"] = safeLimit.toString()
                params["srcappid"] = "2919"
                params["bitrate"] = "0"
                params["isfuzzy"] = "0"
                params["inputtype"] = "0"
                params["platform"] = "WebFilter"
                params["userid"] = "0"
                params["iscorrection"] = "1"
                params["privilege_filter"] = "0"
                params["filter"] = "10"
                params["token"] = ""
                params["album_id"] = "0"
                params["album_audio_id"] = "0"
                params["hash"] = ""
                params["req_time"] = now
                val raw = KUGOU_WEB_SALT + params.entries.joinToString("") { "${it.key}=${it.value}" } + KUGOU_WEB_SALT
                params["signature"] = md5Hex(raw)
                val query = params.entries.joinToString("&") {
                    URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
                }
                val conn = URL("https://complexsearch.kugou.com/v2/search/song?$query").openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Android14-1070-11070-201-0-SearchSong-wifi")
                conn.setRequestProperty("x-router", "complexsearch.kugou.com")
                conn.setRequestProperty("Referer", "https://m.kugou.com/")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(text)
                if (json.optInt("error_code", -1) != 0) return@runCatching emptyList()
                val lists = json.optJSONObject("data")?.optJSONArray("lists") ?: return@runCatching emptyList()
                (0 until lists.length()).mapNotNull { i ->
                    val s = lists.optJSONObject(i) ?: return@mapNotNull null
                    val image = s.optString("Image").takeIf { it.isNotBlank() }
                        ?.replace("{size}", "400")
                        ?.let { if (it.startsWith("http://")) "https://" + it.removePrefix("http://") else it }
                        .orEmpty()
                    LxSearchItem(
                        title = s.optString("SongName"),
                        artist = s.optString("SingerName").ifBlank {
                            s.optJSONArray("Singers")?.let { arr ->
                                (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }
                                    .filter { it.isNotBlank() }.joinToString("/")
                            }.orEmpty()
                        },
                        album = s.optString("AlbumName"),
                        hash = s.optString("FileHash").ifBlank { s.optString("HQFileHash") },
                        songmid = s.optString("Audioid").takeIf { it.isNotBlank() },
                        durationMs = (s.optDouble("Duration", 0.0) * 1000).toLong(),
                        coverUrl = image,
                        platform = "kg",
                        albumId = s.optString("AlbumID"),
                        sourceSongId = s.optString("Audioid"),
                        playCount = s.optLong("PlayCount", s.optLong("play_count", 0L)),
                        popularity = s.optInt("OwnerCount", s.optInt("HeatLevel", 0)),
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
                // 一个歌曲块从 AACxx_PID 开始（酷我转码文件 id）；但歌词/详情等新接口要的是
                // MUSICRID=MUSIC_<baseId>（音乐本体 id）。2026-12 实测 AAC_PID 传给新版
                // openapi getlyric 返回空 lrclist，MUSICRID 能拿到完整逐行歌词，且
                // antiserver 用 baseId 仍返回真实 mp3（Range 206），所以统一以 MUSICRID 为准。
                val blockIds = Regex("""(?m)^AAC\d+_PID=(\d+)""").findAll(text).toList().map { it.groupValues[1] }
                val baseIds = Regex("""(?m)^MUSICRID=MUSIC_(\d+)""").findAll(text).toList().map { it.groupValues[1] }
                val alignedBase = baseIds.takeIf { it.size == blockIds.size }
                val ids = blockIds.indices.map { i -> alignedBase?.getOrNull(i) ?: blockIds[i] }
                if (ids.isEmpty()) return@runCatching emptyList()
                val artists = Regex("""(?m)^AARTIST=(.*)$""").findAll(text).toList()
                val names = Regex("""(?m)^SONGNAME=(.*)$""").findAll(text).toList()
                val albums = Regex("""(?m)^ALBUM=(.*)$""").findAll(text).toList()
                val albumsId = Regex("""(?m)^ALBUMID=(\d+)""").findAll(text).toList()
                // 酷我封面：搜索块里有 hts_MVPIC（https 直连实测可用，HTTP 200 image/jpeg）
                // 与 IMG（http 版，https 直改失败）二选一，优先 hts_MVPIC
                val covers = Regex("""(?m)^hts_MVPIC=(.*)$""").findAll(text).toList()
                    .ifEmpty { Regex("""(?m)^IMG=(.*)$""").findAll(text).toList() }
                // 酷我搜索响应每个歌曲块自带 PLAYCNT（真实播放量），与其它字段按块顺序对齐。
                val playCounts = Regex("""(?m)^PLAYCNT=(\d+)""").findAll(text).toList()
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
                        playCount = valAt(playCounts).toLongOrNull() ?: 0L,
                    )
                }
            }.getOrDefault(emptyList())
        }

/**
     * QQ 发现页热歌榜（fcg_v8_toplist_cp，实测可用，含 songmid/albummid 完整字段）。
     */
    suspend fun discoverQq(limit: Int = 20): List<LxSearchItem> = discoverQqToplist(26, limit)

    /**
     * QQ 官方榜单：26 热歌、27 新歌、62 飙升、52 原创。
     * 优先走 musicu `musicToplist.ToplistInfoServer/GetDetail`（匿名实测可用，songInfoList 字段完整，
     * 支持 offset/num），失败或为空时回退旧 `fcg_v8_toplist_cp.fcg`，避免单接口抖动导致榜单空白。
     */
    suspend fun discoverQqToplist(topId: Int, limit: Int = 30, offset: Int = 0): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            val safeTopId = topId.takeIf { it in setOf(26, 27, 62, 52, 4) } ?: 26
            val safeLimit = limit.coerceIn(1, 100)
            val safeOffset = offset.coerceAtLeast(0)
            val fresh = runCatching { discoverQqToplistV2(safeTopId, safeLimit, safeOffset) }.getOrDefault(emptyList())
            if (fresh.isNotEmpty()) return@withContext fresh
            runCatching {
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
                            ?.let { qqCover(it) } ?: "",
                        platform = "tx",
                        albumId = s.optString("albumid"),
                        strMediaMid = s.optString("strMediaMid"),
                        albumMid = s.optString("albummid"),
                        sourceSongId = s.optString("songid").takeIf { it.isNotBlank() } ?: mid,
                    )
                }
            }.getOrDefault(emptyList())
        }

    /** QQ 榜单新版：musicToplist.ToplistInfoServer/GetDetail（songInfoList 与 CgiGetTrackInfo 同构）。 */
    private fun discoverQqToplistV2(topId: Int, limit: Int, offset: Int): List<LxSearchItem> {
        val param = JSONObject().apply {
            put("topId", topId)
            put("offset", offset)
            put("num", limit)
        }
        val r0 = qqMusicuReq0("musicToplist.ToplistInfoServer", "GetDetail", param) ?: return emptyList()
        val list = r0.optJSONObject("data")?.optJSONArray("songInfoList") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i -> parseQqSongInfo(list.optJSONObject(i)) }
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
                .ifEmpty { searchQq(keyword, fetchLimit).drop(safeOffset) }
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
            // 2026-12 实测旧 www.kuwo.cn/api/www/bang 接口缺少有效 CSRF 返回
            // "The request is illegal!"；移动端 kbangserver 的榜单接口仍稳定可用。
            // id：16 热歌榜、17 新歌榜、93 飙升榜、284 热评榜（原创榜缺失时用热评榜兜底）。
            val bangId = when (category) { 2 -> 17; 4 -> 93; 5 -> 284; else -> 16 }
            val page = safeOffset / safeLimit
            val pageOffset = safeOffset % safeLimit
            val url = "http://kbangserver.kuwo.cn/ksong.s?from=pc&fmt=json&pn=$page&rn=$safeLimit" +
                "&type=bang&data=content&id=$bangId&show_copyright_off=0&pcmp4=1&vipver=1"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 6_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            val root = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            val list = root.optJSONArray("musiclist") ?: return@runCatching emptyList()
            val end = minOf(pageOffset + safeLimit, list.length())
            if (pageOffset >= end) emptyList()
            else (pageOffset until end).mapNotNull { i ->
                val o = list.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { o.optString("rid") }.removePrefix("MUSIC_")
                val title = o.optString("name").ifBlank { o.optString("songname") }
                if (id.isBlank() || title.isBlank()) return@mapNotNull null
                val durationSeconds = o.optString("duration").toLongOrNull() ?: o.optLong("duration")
                LxSearchItem(
                    title = title,
                    artist = o.optString("artist").ifBlank { o.optString("artistname") },
                    album = o.optString("album"),
                    hash = id,
                    songmid = o.optString("songmid").takeIf { it.isNotBlank() },
                    durationMs = (durationSeconds * 1000L).coerceAtLeast(0L),
                    coverUrl = o.optString("pic").ifBlank { o.optString("albumcover") }.replace("http://", "https://"),
                    platform = "kw",
                    sourceSongId = id,
                )
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun discoverKugouRanking(category: Int, limit: Int, offset: Int): List<LxSearchItem> = withContext(Dispatchers.IO) {
        runCatching {
            val safeLimit = limit.coerceIn(1, 100)
            val safeOffset = offset.coerceAtLeast(0)
            val rankId = when (category) { 2 -> 23784; 4 -> 6666; 5 -> 24971; else -> 8888 }
            // mobilecdn 的 HTTPS 入口会直接断连，HTTP 入口（清单允许明文）返回正常 JSON。
            val page = safeOffset / safeLimit + 1
            val pageOffset = safeOffset % safeLimit
            val url = "http://mobilecdn.kugou.com/api/v3/rank/song?rankid=$rankId&page=$page&pagesize=$safeLimit"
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
                val artist = o.optString("singername").ifBlank { split.firstOrNull().orEmpty() }
                val title = split.lastOrNull().orEmpty().ifBlank { filename }
                LxSearchItem(title = title, artist = artist,
                    album = o.optString("album_name"), hash = hash, durationMs = o.optLong("duration") * 1000L,
                    coverUrl = o.optString("imgurl").replace("{size}", "400").replace("http://", "https://"), platform = "kg")
            }
        }.getOrDefault(emptyList())
    }

    /**
     * QQ 热搜词：
     * ① musicu `tencent_musicsoso_hotkey.HotkeyService/GetHotkeyForQQMusicMobile`（2026-12 实测可用，
     *    返回当前热搜词/活动，比旧接口更新）；
     * ② 旧 gethotkey 接口；
     * ③ smartbox 联想词兜底。
     */
    suspend fun hotKeywordsQq(limit: Int = 8): List<String> =
        withContext(Dispatchers.IO) {
            val mobile = runCatching {
                val req = JSONObject().apply {
                    put("comm", JSONObject().apply {
                        put("ct", 24); put("cv", 0); put("format", "json")
                        put("inCharset", "utf-8"); put("outCharset", "utf-8")
                        put("notice", 0); put("platform", "yqq.json")
                        put("needNewCode", 1); put("uin", "0")
                    })
                    put("req_1", JSONObject().apply {
                        put("module", "tencent_musicsoso_hotkey.HotkeyService")
                        put("method", "GetHotkeyForQQMusicMobile")
                        put("param", JSONObject().apply { put("hotkey_type", 0); put("query_type", 0) })
                    })
                }
                val conn = URL("https://u.y.qq.com/cgi-bin/musicu.fcg").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://y.qq.com/")
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(req.toString().toByteArray(Charsets.UTF_8)) }
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONObject(text).optJSONObject("req_1")?.optJSONObject("data")
                    ?.optJSONArray("vec_hotkey") ?: return@runCatching emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    o.optString("query").trim().ifBlank { o.optString("title").trim() }
                        .takeIf { it.isNotBlank() }
                }.distinct().take(limit)
            }.getOrDefault(emptyList())
            if (mobile.isNotEmpty()) return@withContext mobile
            val hot = runCatching {
                val url = "https://c.y.qq.com/splcloud/fcgi-bin/gethotkey.fcg?format=json"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://y.qq.com/")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONObject(text).optJSONObject("data")?.optJSONArray("hotkey")
                    ?: return@runCatching emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.optString("k")?.trim()?.takeIf { it.isNotBlank() }
                }.take(limit)
            }.getOrDefault(emptyList())
            if (hot.isNotEmpty()) return@withContext hot
            runCatching {
                val url = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?format=json&key=%E7%83%AD%E6%AD%8C"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val song = JSONObject(text).optJSONObject("data")?.optJSONObject("song")?.optJSONArray("itemlist")
                    ?: return@runCatching emptyList()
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
     * 酷我歌词（2026-12 实测）：
     * - 主通道：官网 H5 正在用的 `www.kuwo.cn/openapi/v1/www/lyric/getlyric?musicId=<MUSICRID>`，
     *   返回 data.lrclist=[{time:"秒.毫秒", lineLyric:"..."}]，需转成 LRC 文本；
     * - 旧通道 `m.kuwo.cn/newh5/singles/songinfoandlrc` 已 301 失效，仅作兼容兜底；
     * - 注意 musicId 要传 MUSICRID 的数字部分，传 AAC_PID 会返回空 lrclist。
     */
    suspend fun kuwoLyric(musicId: String): String? = withContext(Dispatchers.IO) {
        val rawId = musicId.trim().removePrefix("MUSIC_").removePrefix("MP3_")
        if (rawId.isBlank() || !rawId.all(Char::isDigit)) return@withContext null
        runCatching {
            val url = "https://www.kuwo.cn/openapi/v1/www/lyric/getlyric?musicId=$rawId"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 7_000
            conn.readTimeout = 9_000
            conn.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36",
            )
            conn.setRequestProperty("Referer", "https://www.kuwo.cn/")
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(text)
            val data = root.optJSONObject("data")
            kuwoLrcFromAny(data ?: root)
        }.getOrNull() ?: runCatching {
            // 旧接口兜底：即使主通道异常，保留一条兼容路径（部分老 id 仍可能有响应）。
            val url = "https://m.kuwo.cn/newh5/singles/songinfoandlrc?musicId=$rawId"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 5_000
            conn.readTimeout = 6_000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(text)
            kuwoLrcFromAny(root.optJSONObject("data") ?: root)
        }.getOrNull()
    }

    /** 兼容酷我多种歌词结构：lrclist 数组（{time,lineLyric}）或 lrc 字符串。 */
    private fun kuwoLrcFromAny(obj: JSONObject): String? {
        val lrcList = obj.optJSONArray("lrclist")
        if (lrcList != null && lrcList.length() > 0) {
            val sb = StringBuilder()
            for (i in 0 until lrcList.length()) {
                val line = lrcList.optJSONObject(i) ?: continue
                val lyric = line.optString("lineLyric").ifBlank { line.optString("line") }
                if (lyric.isBlank()) continue
                val sec = line.optString("time").toDoubleOrNull() ?: line.optDouble("time", -1.0)
                if (sec < 0) { sb.append(lyric).append('\n'); continue }
                val totalCs = (sec * 100.0 + 0.5).toLong()
                val min = totalCs / 6000
                val s = (totalCs % 6000) / 100
                val cs = totalCs % 100
                sb.append(String.format("[%02d:%02d.%02d]%s\n", min, s, cs, lyric))
            }
            val out = sb.toString().trim()
            if (out.isNotBlank()) return out
        }
        val plain = obj.optString("lrc").ifBlank { obj.optString("lyric") }
        return plain.takeIf { it.isNotBlank() }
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
                        playCount = song.playCount,
                        popularity = song.popularity,
                    )
                }
            }.getOrDefault(emptyList())
        }

    /**
     * 咪咕搜索：暖纸 在线音乐同源曲库接口（微信小程序通道 search_all.do）。
     * 暖纸的咪咕取链在私有 native 库 + 授权票据内完成，公开 HTTP 的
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
        val selected = collected.values.drop(safeOffset).take(safeLimit)
        return enrichMiguPlayCounts(selected)
    }

    /**
     * 咪咕单曲详情补全真实播放量：search_all.do 列表不直接带播放量，
     * 但 resourceinfo.do?resourceType=2 的 opNumItem.playNum 是平台真实累计播放量（实测 7.1 亿等），
     * keepNum 是收藏量可作为热度兜底。每个单曲需一次详情请求，按 8 路并发、失败保留原结果。
     */
    private suspend fun enrichMiguPlayCounts(items: List<LxSearchItem>): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext items
            items.chunked(8).flatMap { chunk ->
                val jobs = chunk.map { item ->
                    async {
                        val resourceId = item.miguContentId.ifBlank { item.copyrightId }
                        if (resourceId.isBlank()) return@async item
                        val op = runCatching { fetchMiguOpNumItem(resourceId) }.getOrNull()
                            ?: return@async item
                        val playNum = maxOf(
                            op.optLong("playNum", 0L),
                            op.optString("playNum").toLongOrNull() ?: 0L,
                        )
                        val keepNum = maxOf(
                            op.optLong("keepNum", 0L),
                            op.optString("keepNum").toLongOrNull() ?: 0L,
                        )
                        item.copy(
                            playCount = maxOf(item.playCount, playNum),
                            popularity = maxOf(
                                item.popularity,
                                keepNum.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
                            ),
                        )
                    }
                }
                jobs.map { it.await() }
            }
        }

    private fun fetchMiguOpNumItem(resourceId: String): JSONObject? {
        val url = "https://app.c.nf.migu.cn/MIGUM2.0/v1.0/content/resourceinfo.do" +
            "?needSimple=00&resourceType=2&resourceId=" + URLEncoder.encode(resourceId, "UTF-8")
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 5_000
        conn.readTimeout = 6_000
        conn.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 15_6_1 like Mac OS X) AppleWebKit/605.1.15 " +
                "(KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.31(0x18001f2f) NetType/WIFI Language/zh_CN",
        )
        conn.setRequestProperty("Referer", "https://music.migu.cn/")
        conn.setRequestProperty("Accept", "application/json")
        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val resource = JSONObject(text).optJSONArray("resource") ?: return null
        if (resource.length() == 0) return null
        return resource.optJSONObject(0)?.optJSONObject("opNumItem")
    }

    private suspend fun searchMiguPage(keywords: String, page: Int, pageSize: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            val primary = runCatching {
                requestMiguSearchPage(
                    baseUrl = "https://c.musicapp.migu.cn/v1.0/content/search_all.do",
                    keywords = keywords,
                    page = page,
                    pageSize = pageSize,
                    appStyle = false,
                )
            }.getOrDefault(emptyList())
            if (primary.isNotEmpty()) return@withContext primary
            // 备用通道：旧版 MIGUM2.0 域名 + 客户端式 UA/channel/uid（实测匿名返回与小程序通道同构）。
            runCatching {
                requestMiguSearchPage(
                    baseUrl = "https://app.c.nf.migu.cn/MIGUM2.0/v1.0/content/search_all.do",
                    keywords = keywords,
                    page = page,
                    pageSize = pageSize,
                    appStyle = true,
                )
            }.getOrDefault(emptyList())
        }

    private fun requestMiguSearchPage(
        baseUrl: String,
        keywords: String,
        page: Int,
        pageSize: Int,
        appStyle: Boolean,
    ): List<LxSearchItem> {
                val switch = URLEncoder.encode(
                    """{"song":1,"album":0,"singer":0,"tagSong":1,"mvSong":0,"bestShow":1}""",
                    "UTF-8",
                )
                var url = baseUrl +
                    "?text=" + URLEncoder.encode(keywords, "UTF-8") +
                    "&pageNo=$page&pageSize=" + pageSize.coerceIn(1, 20) +
                    "&isCopyright=1&sort=1&searchSwitch=" + switch
                if (appStyle) url += "&channel=0146921&uid=794762570"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                if (appStyle) {
                    conn.setRequestProperty("User-Agent", "A_music_3.6.1")
                    conn.setRequestProperty("Referer", "https://music.migu.cn/")
                    conn.setRequestProperty("channel", "0146921")
                } else {
                    conn.setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (iPhone; CPU iPhone OS 15_6_1 like Mac OS X) AppleWebKit/605.1.15 " +
                            "(KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.31(0x18001f2f) NetType/WIFI Language/zh_CN",
                    )
                    conn.setRequestProperty("Referer", "https://servicewechat.com/")
                    conn.setRequestProperty("channel", "0140210")
                }
                conn.setRequestProperty("Accept", "application/json")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val result = JSONObject(text).optJSONObject("songResultData")
                    ?.optJSONArray("result") ?: return emptyList()
                return (0 until result.length()).mapNotNull { i ->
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
                        miguContentId = s.optString("contentId").ifBlank { s.optString("id") },
                        lrcUrl = s.optString("lyricUrl"),
                        sourceSongId = copyrightId,
                        qualityTypes = quality,
                        playCount = s.optLong("playCount", s.optLong("play_count", 0L)),
                        popularity = s.optInt("popularity", 0),
                    )
                }
    }

    private suspend fun searchQq(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            val direct = runCatching {
                // musicu.fcg 搜索：返回完整歌曲信息（含 interval 时长）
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
                        playCount = s.optLong("play_count", s.optLong("playCount", s.optLong("listen_num", 0L))),
                        popularity = s.optInt("popularity", 0),
                    )
                }
            }.getOrDefault(emptyList())
            // 匿名环境实测 musicu 搜索接口常被风控返回 2001/空列表（QQ 返回 code 0 但 sum=0）。
            // ① 先用 shc.y.qq.com 搜索通道（2026-12 实测匿名可用，1 页可取 20~30 条真实 QQ 歌曲，
            //    带 songmid/songid/albummid/大小/时长，可翻页找更多）；
            // ② 仍为空再退回 smartbox_new 联想接口（约 4 条），保证选择 QQ 时始终是 QQ 真实结果。
            if (direct.isNotEmpty()) return@withContext enrichQqFavCounts(direct)
            val shc = runCatching { searchQqShc(keywords, limit) }.getOrDefault(emptyList())
            if (shc.isNotEmpty()) return@withContext enrichQqFavCounts(shc)
            enrichQqFavCounts(searchQqSmartbox(keywords, limit))
        }

    /**
     * QQ 搜索列表不返回播放量，但平台有真实歌曲收藏热度接口：
     * music.musicasset.SongFavRead / GetSongFansNumberById（匿名可用，单次批量 v_songid）。
     * m_numbers 为收藏数（>=1000001 会封顶），m_show 给“5700w+”这类展示值，取两者较大值作为热度排序兜底。
     */
    private fun enrichQqFavCounts(items: List<LxSearchItem>): List<LxSearchItem> {
        if (items.isEmpty()) return items
        val ids = items.mapNotNull { it.sourceSongId.toLongOrNull()?.takeIf { id -> id > 0L } }
            .distinct()
            .take(100)
        if (ids.isEmpty()) return items
        val param = JSONObject().apply {
            put("v_songid", JSONArray().apply { ids.forEach { put(it) } })
            put("uin", "0")
        }
        val r0 = qqMusicuReq0("music.musicasset.SongFavRead", "GetSongFansNumberById", param) ?: return items
        val data = r0.optJSONObject("data") ?: return items
        val numbers = data.optJSONObject("m_numbers")
        val shows = data.optJSONObject("m_show")
        val heatById = HashMap<Long, Int>()
        ids.forEach { id ->
            val key = id.toString()
            val number = maxOf(
                numbers?.optLong(key, 0L) ?: 0L,
                numbers?.optString(key)?.toLongOrNull() ?: 0L,
            )
            val show = parseQqFavShow(shows?.optString(key).orEmpty())
            val heat = maxOf(number, show)
            if (heat > 0L) heatById[id] = heat.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        if (heatById.isEmpty()) return items
        return items.map { item ->
            val heat = item.sourceSongId.toLongOrNull()?.let { heatById[it] }
            if (heat != null && heat > item.popularity) item.copy(popularity = heat) else item
        }
    }

    private fun parseQqFavShow(raw: String): Long {
        val text = raw.trim().removeSuffix("+").trim()
        if (text.isEmpty()) return 0L
        val unit = when {
            text.endsWith("亿") -> 100_000_000.0
            text.endsWith("w", ignoreCase = true) || text.endsWith("万") -> 10_000.0
            else -> 1.0
        }
        val number = text.trimEnd('亿', 'w', 'W', '万').trim().toDoubleOrNull() ?: return 0L
        if (number <= 0.0) return 0L
        return (number * unit).toLong().coerceAtLeast(0L)
    }

    /**
     * QQ 搜索匿名备用通道：shc.y.qq.com/soso/fcgi-bin/search_for_qq_cp（PC 搜索旧通道）。
     * 实测 anonymous 可用，返回 data.song.list（含 songmid、songid、albummid、size128/320/flac、interval），
     * 与 musicu 搜索字段不同但足以驱动 QQ 原生取链和 QQ 歌词接口。
     */
    private suspend fun searchQqShc(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pageSize = limit.coerceIn(1, 50)
                val url = "https://shc.y.qq.com/soso/fcgi-bin/search_for_qq_cp?format=json&w=" +
                    URLEncoder.encode(keywords, "UTF-8") + "&p=1&n=$pageSize&cr=1&new_json=1"
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://y.qq.com/")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val songs = JSONObject(text).optJSONObject("data")
                    ?.optJSONObject("song")?.optJSONArray("list")
                    ?: return@runCatching emptyList()
                (0 until songs.length()).mapNotNull { i ->
                    val s = songs.optJSONObject(i) ?: return@mapNotNull null
                    val mid = s.optString("songmid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val albumMid = s.optString("albummid")
                    fun sizeOf(field: String): String =
                        s.optString(field).takeIf { it.isNotBlank() && it != "0" && it != "null" }.orEmpty()
                    val qualityVariants = listOf(
                        "128k" to sizeOf("size128"),
                        "320k" to sizeOf("size320"),
                        "flac" to sizeOf("sizeflac"),
                    ).mapNotNull { (type, size) ->
                        size.takeIf { it.isNotBlank() }?.let { LxQualityVariant(type, it) }
                    }
                    LxSearchItem(
                        title = s.optString("songname"),
                        artist = s.optJSONArray("singer")?.let { arr ->
                            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }
                                .filter { it.isNotBlank() }.joinToString("/")
                        }.orEmpty(),
                        album = s.optString("albumname"),
                        songmid = mid,
                        durationMs = s.optLong("interval") * 1000L,
                        coverUrl = albumMid.takeIf { it.isNotBlank() }
                            ?.let { "https://y.gtimg.cn/music/photo_new/T002R300x300M000${it}.jpg" }.orEmpty(),
                        platform = "tx",
                        albumId = s.optString("albumid"),
                        albumMid = albumMid,
                        sourceSongId = s.optString("songid").takeIf { it.isNotBlank() } ?: mid,
                        qualityTypes = qualityVariants,
                        playCount = s.optLong("play_count", s.optLong("playCount", s.optLong("listen_num", 0L))),
                        popularity = s.optInt("popularity", 0),
                    )
                }
            }.getOrDefault(emptyList())
        }

    /** QQ 搜索匿名兜底：smartbox_new 联想接口，返回真实 QQ songmid（最多约 4 条）。 */
    private suspend fun searchQqSmartbox(keywords: String, limit: Int): List<LxSearchItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?format=json&key=" +
                    URLEncoder.encode(keywords, "UTF-8")
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 7_000
                conn.readTimeout = 9_000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                conn.setRequestProperty("Referer", "https://y.qq.com/")
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val list = JSONObject(text).optJSONObject("data")
                    ?.optJSONObject("song")?.optJSONArray("itemlist")
                    ?: return@runCatching emptyList()
                val basic = (0 until minOf(list.length(), limit)).mapNotNull { i ->
                    val o = list.optJSONObject(i) ?: return@mapNotNull null
                    val mid = o.optString("mid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val title = o.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    LxSearchItem(
                        title = title,
                        artist = o.optString("singer"),
                        album = "",
                        songmid = mid,
                        durationMs = 0L,
                        coverUrl = "",
                        platform = "tx",
                        sourceSongId = o.optString("id").ifBlank { mid },
                    )
                }
                // smartbox 只有歌名/歌手/songmid；用 CgiGetTrackInfo 补齐专辑、时长、封面与音质大小。
                basic.map { item ->
                    val mid = item.songmid.orEmpty()
                    if (mid.isBlank()) item
                    else withTimeoutOrNull(3_500) { qqTrackInfo(mid) } ?: item
                }
            }.getOrDefault(emptyList())
        }

    /**
     * 按平台查结构化歌词（LX 歌曲补歌词用）：
     * - 酷我 MUSICRID → 官网 openapi getlyric 转 LRC（修复旧接口 301 失效）
     * - 酷狗 hash → krcs 两步（search 拿 accesskey → download 拿 KRC，失败再拿 Base64 LRC）
     * - QQ songmid → musicu.fcg `GetPlayLyricInfo` 拿 QRC（失败再走旧 LRC 接口）
     *
     * 先按 platform 分派，避免酷我条目同时带 hash/songmid 时被误送进酷狗/QQ 歌词通道。
     * QRC/KRC 都保留原始密文，交给 LyricCodec/parseAny 解码；这里只负责网络与字段。
     */
    suspend fun lyricDetailed(item: LxSearchItem): MusicLyricPayload? = withContext(Dispatchers.IO) {
        runCatching {
            val rawPlatform = item.platform.substringBefore('/').lowercase()
            when {
                rawPlatform == "kw" || rawPlatform == "kuwo" -> {
                    val kwId = item.songmid?.takeIf { it.isNotBlank() }
                        ?: item.sourceSongId.takeIf { it.isNotBlank() }
                        ?: item.hash.orEmpty()
                    kuwoLyric(kwId)?.takeIf { it.isNotBlank() }?.let { MusicLyricPayload(lrc = it) }
                }
                rawPlatform == "tx" || rawPlatform == "qq" -> {
                    if (!item.songmid.isNullOrBlank()) lyricQqDetailed(item) else null
                }
                rawPlatform == "kg" || rawPlatform == "kugou" -> {
                    if (!item.hash.isNullOrBlank()) lyricKugouDetailed(item.hash) else null
                }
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

    // ==================== QQ 公开 musicu 模块（2026-12-29 实测匿名可用） ====================

    data class QqSinger(
        val id: Long,
        val mid: String,
        val name: String,
        val coverUrl: String = "",
        val area: String = "",
    )

    data class QqAlbum(
        val id: Long,
        val mid: String,
        val name: String,
        val singerName: String = "",
        val publishDate: String = "",
        val totalNum: Int = 0,
        val albumType: String = "",
        val coverUrl: String = "",
    )

    private const val KUGOU_WEB_SALT = "NVPh5oo715z5DIWAeQlhMDsWXXQV4hwt"

    private fun md5Hex(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }

    private fun qqCover(albumMid: String, size: Int = 300): String =
        if (albumMid.isBlank()) "" else "https://y.gtimg.cn/music/photo_new/T002R${size}x${size}M000${albumMid}.jpg"

    private fun qqSingerCover(singerMid: String, size: Int = 500): String =
        if (singerMid.isBlank()) "" else "https://y.gtimg.cn/music/photo_new/T001R${size}x${size}M000${singerMid}.jpg"

    /** QQ musicu.fcg 通用 POST；仅当 req_0.code==0 时返回 req_0。 */
    private fun qqMusicuReq0(module: String, method: String, param: JSONObject): JSONObject? = runCatching {
        val body = JSONObject().apply {
            put("comm", JSONObject().apply {
                put("ct", 24)
                put("cv", 0)
                put("format", "json")
                put("uin", 0)
            })
            put("req_0", JSONObject().apply {
                put("module", module)
                put("method", method)
                put("param", param)
            })
        }
        val conn = URL("https://u.y.qq.com/cgi-bin/musicu.fcg?format=json").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 7_000
        conn.readTimeout = 9_000
        conn.doOutput = true
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
        conn.setRequestProperty("Referer", "https://y.qq.com/")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val r0 = JSONObject(text).optJSONObject("req_0") ?: return@runCatching null
        r0.takeIf { it.optInt("code", -1) == 0 }
    }.getOrNull()

    /** 解析 QQ songInfo / track 对象（CgiGetTrackInfo、榜单、歌手歌曲、专辑歌曲字段同构）。 */
    private fun parseQqSongInfo(track: JSONObject?): LxSearchItem? {
        if (track == null) return null
        val mid = track.optString("mid").takeIf { it.isNotBlank() } ?: return null
        val albumObj = track.optJSONObject("album")
        val albumMid = albumObj?.optString("mid").orEmpty()
        val fileObj = track.optJSONObject("file")
        fun sizeOf(field: String): String =
            fileObj?.optLong(field, 0L)?.takeIf { it > 0L }?.toString().orEmpty()
        val quality = listOf(
            "128k" to sizeOf("size_128mp3"),
            "320k" to sizeOf("size_320mp3"),
            "flac" to sizeOf("size_flac"),
            "flac24bit" to sizeOf("size_hires"),
        ).mapNotNull { (type, size) ->
            size.takeIf { it.isNotBlank() }?.let { LxQualityVariant(type, it) }
        }
        return LxSearchItem(
            title = track.optString("name").ifBlank { track.optString("title") },
            artist = track.optJSONArray("singer")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }
                    .filter { it.isNotBlank() }.joinToString("/")
            }.orEmpty(),
            album = albumObj?.optString("name").orEmpty(),
            songmid = mid,
            durationMs = track.optLong("interval", 0L) * 1000L,
            coverUrl = qqCover(albumMid),
            platform = "tx",
            albumId = albumObj?.optString("id").orEmpty(),
            strMediaMid = fileObj?.optString("media_mid").orEmpty(),
            albumMid = albumMid,
            sourceSongId = track.optString("id").takeIf { it.isNotBlank() && it != "0" } ?: mid,
            qualityTypes = quality,
            playCount = track.optLong("play_count", track.optLong("playCount", track.optLong("listen_num", 0L))),
            popularity = track.optInt("popularity", 0),
        )
    }

    private fun parseQqSongList(array: JSONArray?): List<LxSearchItem> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            parseQqSongInfo(o.optJSONObject("songInfo") ?: o)
        }
    }

    /** QQ 单曲详情：music.trackInfo.UniformRuleCtrl/CgiGetTrackInfo（types=0，单 mid 生效）。 */
    suspend fun qqTrackInfo(songmid: String): LxSearchItem? = withContext(Dispatchers.IO) {
        if (songmid.isBlank()) return@withContext null
        val param = JSONObject().apply {
            put("mids", JSONArray().put(songmid))
            put("types", JSONArray().put(0))
        }
        val r0 = qqMusicuReq0("music.trackInfo.UniformRuleCtrl", "CgiGetTrackInfo", param) ?: return@withContext null
        val tracks = r0.optJSONObject("data")?.optJSONArray("tracks") ?: return@withContext null
        (0 until tracks.length()).firstNotNullOfOrNull { parseQqSongInfo(tracks.optJSONObject(it)) }
    }

    /** QQ 歌手列表：music.musichallSinger.SingerList/GetSingerListIndex（匿名可用，带 singer_id/singer_mid/封面）。 */
    suspend fun qqSingerList(
        page: Int = 1,
        limit: Int = 50,
        area: Int = -100,
        sex: Int = -100,
        genre: Int = -100,
        index: Int = -100,
    ): List<QqSinger> = withContext(Dispatchers.IO) {
        val param = JSONObject().apply {
            put("area", area)
            put("sex", sex)
            put("genre", genre)
            put("index", index)
            put("page", page.coerceAtLeast(1))
            put("num", limit.coerceIn(1, 100))
        }
        val r0 = qqMusicuReq0("music.musichallSinger.SingerList", "GetSingerListIndex", param) ?: return@withContext emptyList()
        val list = r0.optJSONObject("data")?.optJSONArray("singerlist") ?: return@withContext emptyList()
        (0 until list.length()).mapNotNull { i ->
            val s = list.optJSONObject(i) ?: return@mapNotNull null
            val mid = s.optString("singer_mid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val id = s.optLong("singer_id", 0L).takeIf { it > 0L } ?: return@mapNotNull null
            val pic = s.optString("singer_pic").takeIf { it.isNotBlank() }
                ?.let { if (it.startsWith("http://")) "https://" + it.removePrefix("http://") else it }
                ?: qqSingerCover(mid)
            QqSinger(
                id = id,
                mid = mid,
                name = s.optString("singer_name"),
                coverUrl = pic,
                area = s.optString("country"),
            )
        }.take(limit.coerceIn(1, 100))
    }

    /** QQ 歌手歌曲：musichall.song_list_server/GetSingerSongList（匿名可用，songList[].songInfo）。 */
    suspend fun qqSingerSongs(singerMid: String, limit: Int = 100): List<LxSearchItem> = withContext(Dispatchers.IO) {
        if (singerMid.isBlank()) return@withContext emptyList()
        val out = ArrayList<LxSearchItem>()
        val safeLimit = limit.coerceIn(1, 100)
        var begin = 0
        while (out.size < safeLimit) {
            val pageSize = minOf(50, safeLimit - out.size)
            val param = JSONObject().apply {
                put("singerMid", singerMid)
                put("begin", begin)
                put("num", pageSize)
            }
            val r0 = qqMusicuReq0("musichall.song_list_server", "GetSingerSongList", param) ?: break
            val list = r0.optJSONObject("data")?.optJSONArray("songList") ?: break
            val batch = parseQqSongList(list)
            if (batch.isEmpty()) break
            out.addAll(batch)
            if (list.length() < pageSize) break
            begin += list.length()
        }
        out.distinctBy { it.songmid ?: "${it.title}|${it.artist}" }.take(safeLimit)
    }

    /** QQ 歌手专辑：music.musichallAlbum.AlbumListServer/GetAlbumList（匿名可用）。 */
    suspend fun qqSingerAlbums(singerMid: String, limit: Int = 50): List<QqAlbum> = withContext(Dispatchers.IO) {
        if (singerMid.isBlank()) return@withContext emptyList()
        val param = JSONObject().apply {
            put("singerMid", singerMid)
            put("begin", 0)
            put("num", limit.coerceIn(1, 100))
        }
        val r0 = qqMusicuReq0("music.musichallAlbum.AlbumListServer", "GetAlbumList", param) ?: return@withContext emptyList()
        val list = r0.optJSONObject("data")?.optJSONArray("albumList") ?: return@withContext emptyList()
        (0 until list.length()).mapNotNull { i ->
            val a = list.optJSONObject(i) ?: return@mapNotNull null
            val mid = a.optString("albumMid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val id = a.optLong("albumID", 0L).takeIf { it > 0L } ?: return@mapNotNull null
            QqAlbum(
                id = id,
                mid = mid,
                name = a.optString("albumName"),
                singerName = a.optString("singerName"),
                publishDate = a.optString("publishDate"),
                totalNum = a.optInt("totalNum", 0),
                albumType = a.optString("albumType"),
                coverUrl = qqCover(mid),
            )
        }
    }

    /** QQ 专辑歌曲：music.musichallAlbum.AlbumSongList/GetAlbumSongList（匿名可用）。 */
    suspend fun qqAlbumSongs(albumMid: String, limit: Int = 100): List<LxSearchItem> = withContext(Dispatchers.IO) {
        if (albumMid.isBlank()) return@withContext emptyList()
        val out = ArrayList<LxSearchItem>()
        val safeLimit = limit.coerceIn(1, 200)
        var begin = 0
        while (out.size < safeLimit) {
            val pageSize = minOf(100, safeLimit - out.size)
            val param = JSONObject().apply {
                put("albumMid", albumMid)
                put("begin", begin)
                put("num", pageSize)
            }
            val r0 = qqMusicuReq0("music.musichallAlbum.AlbumSongList", "GetAlbumSongList", param) ?: break
            val list = r0.optJSONObject("data")?.optJSONArray("songList") ?: break
            val batch = parseQqSongList(list)
            if (batch.isEmpty()) break
            out.addAll(batch)
            if (list.length() < pageSize) break
            begin += list.length()
        }
        out.distinctBy { it.songmid ?: "${it.title}|${it.artist}" }.take(safeLimit)
    }
}