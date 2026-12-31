package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** 解析后的播放信息：url + 该线路要求的请求头（User-Agent/Referer 等）。 */
internal data class ResolvedVideoPlayback(
    val url: String,
    val headersJson: String = "{}",
)

/**
 * R157：云端影视源 Python 运行时桥。
 *
 * 负责把活动云端脚本（TVBox Spider）交给 Chaquopy 里的 kishuto_runner 模块，
 * 并在 Kotlin 数据模型（VideoEntry / VideoCmsLine / VideoCmsEpisode）之间转换。
 * 脚本只从云端下载，运行时只读本机缓存文件；没有任何内置的源实现。
 */
internal object KishutoVideoRuntime {
    private val lock = Mutex()
    private var python: Python? = null
    private var runner: PyObject? = null
    private var loadedId: String? = null
    private var loadedHash: String? = null

    @Volatile private var lastError: String? = null

    fun invalidate() {
        loadedId = null
        loadedHash = null
    }

    fun lastError(): String? = lastError

    private fun ensurePython(context: Context): PyObject {
        val app = context.applicationContext
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(app))
        }
        python = Python.getInstance()
        runner = python!!.getModule("kishuto_runner")
        return runner!!
    }

    private fun callJson(module: PyObject, method: String, vararg args: Any?): JSONObject {
        val raw = module.callAttr(method, *args).toString()
        return runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalStateException("影视运行时返回无法解析：${it.message}")
        }
    }

    /** 指定云端脚本 id（为空时回退主源）；多源安装时各源脚本独立加载，互不覆盖。 */
    private suspend fun ensureLoaded(context: Context, cloudId: String? = null): PyObject = withContext(Dispatchers.IO) {
        lock.withLock {
            val wantedId = cloudId?.trim()?.takeIf { it.isNotBlank() } ?: VideoCloudSources.activeId(context)
            val active = wantedId.takeIf { it.isNotBlank() }?.let { VideoCloudSources.installedCloud(context, it) }
                ?: VideoCloudSources.activeMeta(context)
                ?: throw IllegalStateException("还没有云端影视源；请先在「接口管理 → 云端影视源」获取一个脚本")
            val text = VideoCloudSources.scriptText(context, active.id)
                ?: throw IllegalStateException("云端影视源脚本文件不存在，请重新获取")
            val hash = VideoCloudSources.sha256Hex(text)
            if (loadedId == active.id && loadedHash == hash) {
                return@withLock runner ?: throw IllegalStateException("Python 运行时尚未初始化")
            }
            val module = ensurePython(context)
            val loaded = callJson(module, "load", active.id, text)
            if (!loaded.optBoolean("ok", false)) {
                val err = loaded.optString("error").ifBlank { loaded.optString("trace").take(200) }
                lastError = err
                throw IllegalStateException("云端影视源脚本加载失败：$err")
            }
            loadedId = active.id
            loadedHash = hash
            lastError = null
            module
        }
    }

    private suspend fun ensureLoadedForSource(context: Context, source: VideoApiSource?): PyObject =
        ensureLoaded(context, VideoCloudSources.cloudIdFromSource(source))

    suspend fun search(context: Context, source: VideoApiSource, keyword: String, page: Int): List<VideoEntry> =
        withContext(Dispatchers.IO) {
            val key = keyword.trim()
            if (key.isBlank()) return@withContext emptyList()
            val module = ensureLoadedForSource(context, source)
            lock.withLock {
                val root = callJson(module, "search", key, page.coerceIn(1, 100))
                val error = root.optString("_error")
                if (error.isNotBlank()) throw IllegalStateException("云端影视源搜索失败：$error")
                val list = root.optJSONArray("list") ?: return@withContext emptyList()
                val out = ArrayList<VideoEntry>(list.length())
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    val vodId = item.optString("vod_id").trim()
                    val name = cleanVideoText(item.optString("vod_name"))
                    if (vodId.isBlank() || name.isBlank()) continue
                    val cover = normalizeVideoImage(item.optString("vod_pic"))
                    val remarks = cleanVideoText(item.optString("vod_remarks"))
                    val detailDeferred = Uri.Builder()
                        .scheme("kishuto").authority("detail")
                        .appendQueryParameter("vid", vodId)
                        .build().toString()
                    out.add(
                        VideoEntry(
                            id = "kishuto:${source.id}:$vodId",
                            title = name.take(160),
                            url = detailDeferred,
                            cover = cover,
                            description = remarks.take(300),
                            sourceId = source.id,
                            sourceLabel = source.name,
                            cmsVodId = vodId,
                            remarks = remarks.take(80),
                            sourceCount = 1,
                        )
                    )
                }
                out
            }
        }

    suspend fun detail(context: Context, source: VideoApiSource, entry: VideoEntry): VideoEntry =
        withContext(Dispatchers.IO) {
            val vodId = entry.cmsVodId.ifBlank { entry.id.substringAfterLast(':') }
            if (vodId.isBlank()) throw IllegalStateException("缺少影片编号")
            val module = ensureLoadedForSource(context, source)
            lock.withLock {
                val root = callJson(module, "detail", vodId)
                val error = root.optString("_error")
                if (error.isNotBlank()) throw IllegalStateException("云端影视源详情失败：$error")
                val arr = root.optJSONArray("list") ?: throw IllegalStateException("云端影视源没有返回详情")
                val info = arr.optJSONObject(0) ?: throw IllegalStateException("云端影视源详情为空")
                val title = cleanVideoText(info.optString("vod_name")).ifBlank { entry.title }
                val cloudId = VideoCloudSources.cloudIdFromSource(source).orEmpty()
                val rawLines = parsePlayLines(info.optString("vod_play_from"), info.optString("vod_play_url"), cloudId)
                // 学习音乐取链健康排序：成功过的线路排前，连续失败的线路进入冷却沉底。
                val lines = VideoLineHealth.rank(context, rawLines)
                val firstUrl = lines.firstOrNull()?.episodes?.firstOrNull()?.url
                if (firstUrl.isNullOrBlank()) {
                    throw IllegalStateException("这部片暂时没有可用线路（9 个源都没返回可播放地址）")
                }
                entry.copy(
                    title = title.take(160),
                    url = firstUrl,
                    cover = normalizeVideoImage(info.optString("vod_pic")).ifBlank { entry.cover },
                    description = cleanVideoText(info.optString("vod_content")).take(900),
                    cmsLines = lines,
                    cmsSeriesTitle = title.take(160),
                    cmsLineName = lines.firstOrNull()?.name.orEmpty(),
                    year = cleanVideoText(info.optString("vod_year")).take(8),
                    area = cleanVideoText(info.optString("vod_area")).take(30),
                    remarks = cleanVideoText(info.optString("vod_remarks")).take(80),
                    category = cleanVideoText(info.optString("type_name")).take(60),
                    actor = cleanVideoText(info.optString("vod_actor")).take(200),
                    director = cleanVideoText(info.optString("vod_director")).take(80),
                    sourceLabel = source.name,
                )
            }
        }

    suspend fun resolvePlayback(context: Context, rawUrl: String): ResolvedVideoPlayback =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(rawUrl)
            val flag = uri.getQueryParameter("f").orEmpty()
            val playId = uri.getQueryParameter("i").orEmpty()
            if (playId.isBlank()) throw IllegalStateException("缺少播放编号")
            // 延迟地址携带 s=<云端源id>，多源共存时按地址里的源加载脚本；旧地址没有 s 时回退主源。
            val cloudId = uri.getQueryParameter("s")?.takeIf { it.isNotBlank() }
            val module = try {
                ensureLoaded(context, cloudId)
            } catch (error: Exception) {
                VideoLineHealth.recordFailure(context, flag)
                throw error
            }
            val resolved = lock.withLock {
                val root = try {
                    callJson(module, "player", flag, playId)
                } catch (error: Exception) {
                    VideoLineHealth.recordFailure(context, flag)
                    throw error
                }
                val error = root.optString("_error")
                if (error.isNotBlank()) {
                    VideoLineHealth.recordFailure(context, flag)
                    throw IllegalStateException("云端影视源解析失败：$error")
                }
                val url = root.optString("url").trim()
                if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                    VideoLineHealth.recordFailure(context, flag)
                    val parse = root.optString("parse")
                    throw IllegalStateException(
                        if (parse == "1") "这条线路需要网页解析，当前客户端不支持该解析方式；请换一条线路"
                        else "这条线路没有返回可播放直链；请换一条线路或稍后重试"
                    )
                }
                ResolvedVideoPlayback(
                    url = url,
                    headersJson = normalizeResponseHeaders(root.optJSONObject("header")),
                )
            }
            // 所有取链统一加探测：拿到直链后先 Range 预检（带线路要求的 UA/Referer），
            // 403/404/网页错误页/超时都判为线路失败，让上层自动换下一条线路。
            val probe = LinkProbe.probe(
                url = resolved.url,
                headersJson = resolved.headersJson,
                targetBytes = 4 * 1024,
                timeoutMs = 4_500L,
                expectHls = resolved.url.substringBefore('#').substringBefore('?').endsWith(".m3u8", true),
            )
            if (!probe.ok) {
                VideoLineHealth.recordFailure(context, flag, "probe_${probe.failureReason}")
                throw IllegalStateException("线路返回的播放地址无法访问（${LinkProbe.failureLabel(probe)}），请换一条线路")
            }
            VideoLineHealth.recordSuccess(context, flag)
            resolved
        }

    private fun parsePlayLines(playFromRaw: String, playUrlRaw: String, cloudId: String = ""): List<VideoCmsLine> {
        val froms = playFromRaw.split("$$$")
        val groups = playUrlRaw.split("$$$").map { it.trim() }.filter { it.isNotBlank() }.take(12)
        val out = mutableListOf<VideoCmsLine>()
        for ((lineIndex, group) in groups.withIndex()) {
            val flag = froms.getOrNull(lineIndex)?.trim().orEmpty()
            val episodes = mutableListOf<VideoCmsEpisode>()
            val segments = group.split(Regex("[#\\r\\n]+"))
            for (seg in segments) {
                val part = seg.trim()
                if (part.isBlank()) continue
                val dollar = part.indexOf('$')
                val label: String
                val token: String
                if (dollar > 0) {
                    label = cleanVideoText(part.substring(0, dollar)).ifBlank { "第${episodes.size + 1}集" }
                    token = part.substring(dollar + 1).trim()
                } else {
                    label = "第${episodes.size + 1}集"
                    token = part
                }
                if (token.isBlank()) continue
                episodes.add(
                    VideoCmsEpisode(
                        index = episodes.size + 1,
                        title = label.take(80),
                        url = VideoCloudSources.playUrl(flag, token, cloudId),
                    )
                )
                if (episodes.size >= 500) break
            }
            if (episodes.isNotEmpty()) {
                out.add(
                    VideoCmsLine(
                        name = cleanVideoText(flag).ifBlank { "线路 ${lineIndex + 1}" }.take(40),
                        episodes = episodes,
                    )
                )
            }
        }
        return out
    }

    private fun normalizeResponseHeaders(header: JSONObject?): String {
        if (header == null) return "{}"
        val allowed = setOf("user-agent", "referer", "origin")
        val out = JSONObject()
        val keys = header.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key.lowercase() !in allowed) continue
            val value = header.optString(key).replace("\r", "").replace("\n", "").trim()
            if (value.isNotBlank() && value.length <= 1024) out.put(key, value)
        }
        return out.toString()
    }

    private fun normalizeVideoImage(raw: String): String {
        val value = raw.trim()
        return when {
            value.startsWith("//") -> "https:$value"
            value.startsWith("http://") -> value.replaceFirst("http://", "https://")
            value.startsWith("https://") -> value
            else -> ""
        }.take(2048)
    }

    private fun cleanVideoText(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
}
