package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.toolbox.allinone.domain.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 音源/接口主动体检。
 *
 * 和 MusicDiagnostics 的只读快照不同：这里会主动打一次轻量请求，确认“接口还活着、返回结构还认、
 * 当前播放地址还能取到音频”，用于区分“本地状态正常”与“上游接口已经挂了”。
 * 不展示完整签名 URL，只展示主机、状态码、延迟和结果数量。
 */
object MusicApiDiagnostics {
    enum class Status { OK, FAIL, SKIP }

    data class Probe(
        val group: String,
        val name: String,
        val status: Status,
        val latencyMs: Long,
        val detail: String,
    )

    suspend fun run(context: Context, media: MediaRepository): List<Probe> = withContext(Dispatchers.IO) {
        coroutineScope {
            val jobs = listOf(
                async {
                    probe("接口", "默认代理 /cloudsearch") {
                        val json = MusicApiClient.get(
                            "/cloudsearch",
                            mapOf("keywords" to "周杰伦", "type" to "1", "limit" to "1"),
                        )
                        val songs = json.optJSONObject("result")?.optJSONArray("songs")
                            ?: error("响应缺少 result.songs")
                        "${songs.length()} 条 · ${hostOf(MusicApiClient.activeBase())}"
                    }
                },
                async {
                    probe("接口", "网易云直连 /cloudsearch") {
                        val count = NcmDirectClient.searchCloudGet("周杰伦", 1).size
                        if (count <= 0) error("返回 0 条，可能被限流")
                        "$count 条 · music.163.com"
                    }
                },
                async {
                    probe("平台", "QQ 搜索") {
                        val count = LxMusicResolver.searchByPlatform("qq", "周杰伦", 1).size
                        if (count <= 0) error("返回 0 条")
                        "$count 条 · u.y.qq.com"
                    }
                },
                async {
                    probe("平台", "酷狗 搜索") {
                        val count = LxMusicResolver.searchByPlatform("kugou", "周杰伦", 1).size
                        if (count <= 0) error("返回 0 条")
                        "$count 条 · songsearch.kugou.com"
                    }
                },
                async {
                    probe("平台", "酷我 搜索") {
                        val count = LxMusicResolver.searchByPlatform("kuwo", "周杰伦", 1).size
                        if (count <= 0) error("返回 0 条")
                        "$count 条 · search.kuwo.cn"
                    }
                },
                async {
                    val state = media.state.value
                    val url = state.uri?.toString().orEmpty()
                    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                        Probe("播放", "当前播放地址", Status.SKIP, 0L, "当前不是在线播放")
                    } else {
                        probe("播放", "当前播放地址") {
                            val result = MusicUrlProbe.probeWithLengthDetailed(url, targetBytes = 1024, timeoutMs = 3_000L)
                            if (!result.playable) {
                                error("HTTP ${result.statusCode} · ${result.failureReason.ifBlank { "不可播放" }}")
                            }
                            "HTTP ${result.statusCode} · ${result.contentType.ifBlank { "未知类型" }} · ${result.latencyMs}ms · ${result.host}"
                        }
                    }
                },
                async {
                    val active = MusicSourceStore.activeSources(context)
                    if (!LxRuntime.isLxActive(context)) {
                        Probe("脚本", "脚本音源", Status.SKIP, 0L, "未启用自定义脚本")
                    } else {
                        Probe("脚本", "脚本音源", Status.OK, 0L, "${active.size} 个启用源 · ${active.take(3).joinToString { it.name }}")
                    }
                },
            )
            jobs.awaitAll()
        }
    }

    private suspend fun probe(group: String, name: String, block: suspend () -> String): Probe {
        val startedAt = SystemClock.elapsedRealtime()
        return try {
            val detail = withTimeoutOrNull(12_000L) { block() }
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            if (detail == null) {
                Probe(group, name, Status.FAIL, elapsed, "超时 12s")
            } else {
                Probe(group, name, Status.OK, elapsed, detail)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            Probe(
                group = group,
                name = name,
                status = Status.FAIL,
                latencyMs = SystemClock.elapsedRealtime() - startedAt,
                detail = t.message?.take(120).orEmpty().ifBlank { t.javaClass.simpleName },
            )
        }
    }

    private fun hostOf(url: String): String =
        runCatching { Uri.parse(url).host }.getOrNull().orEmpty().ifBlank { url }
}
