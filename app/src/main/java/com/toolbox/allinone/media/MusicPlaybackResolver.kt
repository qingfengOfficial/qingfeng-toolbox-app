package com.toolbox.allinone.media
import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException

/** 多音源播放地址策略：优先当前 LX 源，随后按歌曲信息做跨平台匹配回退。 */
object MusicPlaybackResolver {
    data class Result(
        val url: String,
        val source: String,
        val quality: String,
    )

    private data class UrlCandidate(val url: String, val source: String, val quality: String)
    private data class SearchBatch(
        val kuwo: List<LxMusicResolver.LxSearchItem>,
        val qq: List<LxMusicResolver.LxSearchItem>,
        val kugou: List<LxMusicResolver.LxSearchItem>,
        val netease: List<OnlineSong>,
    )

    /** 回退链总预算（外层 resolveUrlAnySource 总闸 AUTO 12s / 指定 9s）：JS 多源/原生/跨源/JS 兜底共享。 */
    private const val LAYER_BUDGET_MS = 8_000L
    /** 每批探测窗口略大于单个 URL 探针的 2.5s 超时，保证后续批次仍有预算。 */
    private const val PROBE_BATCH_WINDOW_MS = 2_700L

    /**
     * 探测竞速专用进程级 scope：不挂在调用方协程下。
     * 若用 coroutineScope/withContext 的子协程，返回前会等所有子协程收尾，而取消无法打断
     * 阻塞式 HttpURLConnection → “谁先完成谁用”退化成“等最慢的探测回来”，慢源拖住整层。
     * 独立 scope 下结果走 CompletableDeferred，调用方首达即返，残余探测自行超时收尾。
     */
    private val probeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun resolve(
        context: Context,
        songId: Long,
        item: LxMusicResolver.LxSearchItem?,
        br: Int,
        preferredSource: String = MusicPlaybackPreferences.AUTO,
        budgetMs: Long = LAYER_BUDGET_MS,
        traceId: String? = null,
    ): Result? = withContext(Dispatchers.IO) {
        val quality = when {
            br >= 900_000 -> "flac"
            br >= 320_000 -> "320k"
            br >= 192_000 -> "192k"
            else -> "128k"
        }

        // 【时间预算】整条回退链共享一个截止时刻：由调用方传入全量预算，
        // 避免内层固定 8s 与外层总闸不匹配导致第二轮被截断。
        val deadlineAt = SystemClock.elapsedRealtime() + budgetMs
        fun remainingMs(): Long = deadlineAt - SystemClock.elapsedRealtime()
        // 【分层时间片】任何一层最多占用剩余预算的 share（且不低于 minMs），不再让第一层吃光预算饿死后续层。
        fun sliceMs(share: Float, minMs: Long): Long {
            val left = remainingMs()
            return minOf(left, maxOf((left * share).toLong(), minMs))
        }
        // 预算耗尽而“从未被探测”的候选：最后手段放行（对照 LX：取到链接不预检直接交给播放器）。
        val unprobed = mutableListOf<UrlCandidate>()
        // 【试听自动切换·2026-10-07 用户要求】检测到试听片段 → 直接弃用该候选，自动继续探测其它音源找完整版。
        // 四层回退（JS多源/原生/跨源/JS兜底）全部跑完仍无完整版 → 返回 null（调用方整体失败/换源）。
        // 注：probeWithLength 已修复 Range 头（Content-Length=整曲长度），isTrialFragment 判定准确，不再误杀 JS 源。
        suspend fun probeCandidates(candidates: List<UrlCandidate>): Result? {
            val unique = candidates
                .map { it.copy(url = it.url.trim()) }
                .filter { it.url.startsWith("http://") || it.url.startsWith("https://") }
                .distinctBy { it.url }
            if (unique.isEmpty()) return null

            val plan = MusicSourceScheduler.plan(
                context = context,
                songId = songId,
                candidates = unique,
                sourceOf = { it.source },
                preferredSource = preferredSource,
                traceId = traceId,
            )
            val ranked = plan.candidates
            // 竞速数是【并发上限】而不是总尝试数：候选按健康排序分批补位，
            // 前 N 个并发探测失败后继续下一批——旧实现 ranked.take(N) 会把其余候选整体丢弃，
            // 导致手动指定音源/省流模式下第一候选是坏源时整层弃权（“回退”名存实亡）。
            val raceLimit = if (preferredSource == MusicPlaybackPreferences.AUTO) plan.maxConcurrentProbes else 1
            var cursor = 0
            // 【完整版优先】完整版命中立即返回；试听版直接弃用（自动继续找其它完整版），
            // 本函数只返回完整版或 null——调用方拿到 null 继续下一层找完整版，全部层无完整版则整体失败。
            while (cursor < ranked.size) {
                val left = remainingMs()
                if (left <= 0) {
                    MusicLog.d("play", "probeCandidates 预算耗尽，${ranked.size - cursor} 个候选未试")
                    unprobed += ranked.subList(cursor, ranked.size)
                    break
                }
                val batch = ranked.subList(cursor, minOf(cursor + raceLimit, ranked.size))
                cursor += batch.size
                // 每一批使用独立结果槽；已取消批次的迟到回调不能污染下一批。
                val fullWinner = CompletableDeferred<Result?>()
                MusicLog.trace(traceId, "probe.batch.start", "running", "count=${batch.size} offset=${cursor - batch.size} remaining=${ranked.size - cursor}")
                // 【完整版优先·2026-10-06 用户要求】并发探测所有候选：
                // - 完整版（Content-Length 与码率×时长相符）→ 立即 complete 本批 fullWinner
                // - 试听版（Content-Length 明显偏小）→ 直接弃用该候选，继续测其它候选找完整版
                //   全部候选探测完仍无完整版，本批返回 null → 调用方继续下一层找完整版（不降级试听）。
                val jobs = batch.map { candidate ->
                    probeScope.launch {
                        // 小样本真实带宽测速：只取 32KB，避免为“选最快”额外消耗大量流量。
                        val probe = try {
                            MusicUrlProbe.probeWithLengthDetailed(candidate.url, targetBytes = 32 * 1024)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            MusicSourceScheduler.recordProbeFailure(context, candidate.source, "probe_${error.javaClass.simpleName}", traceId)
                            MusicLog.trace(traceId, "probe.candidate", "exception", "source=${candidate.source} type=${error.javaClass.simpleName}")
                            return@launch
                        }
                        val contentLength = probe.contentLength
                        MusicLog.trace(
                            traceId,
                            "probe.candidate",
                            if (probe.playable) "http_ok" else "unplayable",
                            "source=${candidate.source} host=${probe.host} quality=${candidate.quality} http=${probe.statusCode} type=${probe.contentType} bytes=${probe.bytesRead} length=$contentLength latency=${probe.latencyMs}ms failure=${probe.failureReason.ifBlank { "-" }}"
                        )
                        if (probe.playable) {
                            val duration = item?.durationMs ?: 0L
                            if (MusicUrlProbe.isTrialFragment(contentLength, duration, trialReferenceBr(candidate.quality, br))) {
                                MusicSourceScheduler.recordProbeFailure(context, candidate.source, "trial_fragment", traceId)
                                MusicLog.d("play", "候选疑似试听片段，弃用继续找完整版 source=${candidate.source} dur=${duration}ms cl=$contentLength br=$br")
                            } else {
                                MusicSourceScheduler.recordProbeSuccess(context, candidate.source, probe.latencyMs, traceId)
                                fullWinner.complete(Result(candidate.url, candidate.source, candidate.quality))
                                MusicLog.trace(traceId, "probe.winner", "selected", "source=${candidate.source} host=${probe.host} quality=${candidate.quality}")
                            }
                        } else {
                            MusicSourceScheduler.recordProbeFailure(
                                context,
                                candidate.source,
                                probe.failureReason.ifBlank { "probe_unplayable" },
                                traceId,
                            )
                        }
                    }
                }
                // 每批只等待一个有限窗口，不能把整个剩余预算交给第一批。
                // 旧写法 withTimeoutOrNull(left) 会让首批坏源独占全部预算，cursor 虽然推进，
                // 后续候选却永远没有机会启动。窗口略大于 MusicUrlProbe 的 2.5s 探针超时，
                // 一批失败后继续尝试下一批；总截止时间仍由 deadlineAt 统一约束。
                val batchWaitMs = minOf(left, PROBE_BATCH_WINDOW_MS)
                val full = try {
                    withTimeoutOrNull(batchWaitMs) { fullWinner.await() }
                } finally {
                    // probeScope is intentionally detached from the caller so the first usable
                    // source can win without waiting for blocked HTTP probes. That also means
                    // caller cancellation must explicitly stop every probe from this batch.
                    jobs.forEach { it.cancel() }
                }
                if (full != null) return full
                MusicLog.trace(traceId, "probe.batch.end", "no_winner", "tested=${batch.size}")
            }
            // 本批无完整版 → 返回 null，调用方继续下一层找完整版（试听版已弃用，不降级使用）
            return null
        }

        MusicLog.trace(traceId, "resolver.start", "running", "quality=$quality itemPlatform=${item?.platform ?: "none"} budget=${budgetMs}ms")
        val wantJs = preferredSource == MusicPlaybackPreferences.AUTO || preferredSource == MusicPlaybackPreferences.JS

        // ① 【多源】所有启用 JS 源并发取链 → probeCandidates 并发探测 → 谁先可播用谁（选最快）。
        // 全部失败后继续走原生链（不在此阻塞等待）。
        if (wantJs && item != null && LxRuntime.isLxActive(context) && remainingMs() > 0) {
            val multi = withTimeoutOrNull(sliceMs(0.5f, 8_500L)) {
                runCatchingCancellable { LxRuntime.resolveUrlAll(context, item, quality, traceId) }.getOrDefault(emptyList())
            } ?: emptyList()
            MusicLog.trace(traceId, "resolver.js", if (multi.isEmpty()) "empty" else "candidates", "count=${multi.size}")
            if (multi.isNotEmpty()) {
                probeCandidates(multi.map { candidate ->
                    UrlCandidate(candidate.url, "${platformLabel(candidate.platformId)} · ${candidate.sourceName} · JS", candidate.quality)
                })?.let { return@withContext it }
            } else {
                // 兼容单源场景：退化为主源取链（旧行为）
                val lx = if (remainingMs() > 0) withTimeoutOrNull(sliceMs(0.4f, 6_000L)) {
                    runCatchingCancellable { LxRuntime.resolveUrl(context, item, quality, traceId) }.getOrNull()
                } else null
                if (!lx.isNullOrBlank()) {
                    probeCandidates(listOf(UrlCandidate(lx, "${platformLabel(item.platform)} · JS", quality)))?.let { return@withContext it }
                }
            }
        }

        // ② 已知平台 ID 的原生取链，优先于跨源搜索。
        val nativeCandidates = mutableListOf<UrlCandidate>()
        if (item != null && remainingMs() > 0) withTimeoutOrNull(sliceMs(0.3f, 4_000L)) {
            val wantKuwo = preferredSource == MusicPlaybackPreferences.AUTO || preferredSource == MusicPlaybackPreferences.KUWO
            val wantQq = preferredSource == MusicPlaybackPreferences.AUTO || preferredSource == MusicPlaybackPreferences.QQ
            val wantNetease = preferredSource == MusicPlaybackPreferences.AUTO || preferredSource == MusicPlaybackPreferences.NETEASE
            if (wantKuwo && item.platform.equals("kw", true) && !item.hash.isNullOrBlank() && item.hash.all(Char::isDigit)) {
                runCatchingCancellable { LxMusicResolver.kuwoPlayUrl(item.hash, "mp3") }
                    .getOrNull()?.let { nativeCandidates += UrlCandidate(it, "酷我 · 原生", quality) }
            }
            if (wantQq && item.platform.equals("tx", true) && !item.songmid.isNullOrBlank()) {
                runCatchingCancellable { LxMusicResolver.qqPlayUrl(item.songmid, quality) }
                    .getOrNull()?.let { nativeCandidates += UrlCandidate(it, "QQ · 原生", quality) }
            }
            if (wantNetease && item.platform.equals("wy", true) && !item.songmid.isNullOrBlank() && item.songmid.all(Char::isDigit)) {
                runCatchingCancellable { NcmDirectClient.songUrlGet(item.songmid.toLong(), br) }
                    .getOrNull()?.let { nativeCandidates += UrlCandidate(it, "网易云 · 原生", quality) }
            }
        }
        MusicLog.trace(traceId, "resolver.native", if (nativeCandidates.isEmpty()) "empty" else "candidates", "count=${nativeCandidates.size}")
        if (remainingMs() > 0) {
            probeCandidates(nativeCandidates)?.let { return@withContext it }
        } else unprobed += nativeCandidates

        // ③ 原生链失败后再做跨源同曲匹配；搜索阶段并行，避免酷我/网易云依次等待。
        val fallbackCandidates = mutableListOf<UrlCandidate>()
        if (item != null && item.title.isNotBlank() && remainingMs() > 0) withTimeoutOrNull(sliceMs(0.6f, 6_000L)) {
            val query = listOf(item.title, item.artist).filter { it.isNotBlank() }.joinToString(" ")
            val needKuwo = preferredSource == MusicPlaybackPreferences.AUTO || preferredSource == MusicPlaybackPreferences.KUWO
            val needNetease = preferredSource == MusicPlaybackPreferences.AUTO || preferredSource == MusicPlaybackPreferences.NETEASE
            val needQq = preferredSource == MusicPlaybackPreferences.AUTO || preferredSource == MusicPlaybackPreferences.QQ
            val needKugou = preferredSource == MusicPlaybackPreferences.AUTO

            // 对照 LX Music Mobile 的多平台并行搜索：启动所有候选平台后统一收集，避免串行等待最慢平台。
            // 【单平台时限】最慢的平台只会超时变空，不再拖住其它已返回平台（原 await 全部 = 等最慢者）。
            val searchCapMs = minOf(remainingMs(), 5_000L)
            val searches = coroutineScope {
                val kwTask = async {
                    if (needKuwo) withTimeoutOrNull(searchCapMs) {
                        runCatchingCancellable { LxMusicResolver.searchKuwoPublic(query, 5) }.getOrDefault(emptyList())
                    } ?: emptyList()
                    else emptyList()
                }
                val qqTask = async {
                    if (needQq) withTimeoutOrNull(searchCapMs) {
                        runCatchingCancellable { LxMusicResolver.search("qq", query, 5) }.getOrDefault(emptyList())
                    } ?: emptyList()
                    else emptyList()
                }
                val kgTask = async {
                    if (needKugou) withTimeoutOrNull(searchCapMs) {
                        runCatchingCancellable { LxMusicResolver.search("kugou", query, 5) }.getOrDefault(emptyList())
                    } ?: emptyList()
                    else emptyList()
                }
                val ncmTask = async {
                    if (needNetease) withTimeoutOrNull(searchCapMs) {
                        runCatchingCancellable { NcmDirectClient.searchGet(query, 5) }.getOrDefault(emptyList())
                    } ?: emptyList()
                    else emptyList()
                }
                SearchBatch(kwTask.await(), qqTask.await(), kgTask.await(), ncmTask.await())
            }

            val bestKw = chooseBest(item, searches.kuwo)
            val bestQq = chooseBest(item, searches.qq)
            val bestKg = chooseBest(item, searches.kugou)
            val bestNcm = LxMusicMatching.bestSimilarityMatch(
                item,
                searches.netease.map { it.toLxSearchItem() },
                minScore = 0.72,
            )?.let { matched ->
                searches.netease.firstOrNull { it.id.toString() == matched.songmid }
            }

            // 跨平台取 URL 也并行执行：某个平台的签名/网络慢，不得挡住其它已经匹配好的候选。
            val urlCapMs = minOf(remainingMs(), 7_000L)
            val resolvedBatches = coroutineScope {
                val tasks = mutableListOf<Deferred<List<UrlCandidate>>>()
                if (bestKw != null && bestKw.hash?.all(Char::isDigit) == true) {
                    tasks += async {
                        withTimeoutOrNull(urlCapMs) {
                            runCatchingCancellable { LxMusicResolver.kuwoPlayUrl(bestKw.hash, "mp3") }
                                .getOrNull()?.let { listOf(UrlCandidate(it, "酷我 · 同曲回退", quality)) }
                                .orEmpty()
                        } ?: emptyList<UrlCandidate>()
                    }
                }
                if (bestQq != null && !bestQq.songmid.isNullOrBlank()) {
                    tasks += async {
                        withTimeoutOrNull(urlCapMs) {
                            runCatchingCancellable { LxMusicResolver.qqPlayUrl(bestQq.songmid, quality) }
                                .getOrNull()?.let { listOf(UrlCandidate(it, "QQ · 同曲回退", quality)) }
                                .orEmpty()
                        } ?: emptyList<UrlCandidate>()
                    }
                }
                if (bestNcm != null) {
                    tasks += async {
                        withTimeoutOrNull(urlCapMs) {
                            runCatchingCancellable { NcmDirectClient.songUrlGet(bestNcm.id, br) }
                                .getOrNull()?.let { listOf(UrlCandidate(it, "网易云 · 同曲回退", quality)) }
                                .orEmpty()
                        } ?: emptyList<UrlCandidate>()
                    }
                }
                if (bestKg != null && !bestKg.hash.isNullOrBlank() && LxRuntime.isLxActive(context)) {
                    tasks += async {
                        withTimeoutOrNull(urlCapMs) {
                            runCatchingCancellable {
                                LxRuntime.resolveUrlAll(context, bestKg.copy(platform = "kg"), quality)
                            }.getOrDefault(emptyList()).map { candidate ->
                                UrlCandidate(
                                    candidate.url,
                                    "${platformLabel(candidate.platformId)} · ${candidate.sourceName} · 酷狗同曲JS回退",
                                    candidate.quality,
                                )
                            }
                        } ?: emptyList<UrlCandidate>()
                    }
                }
                tasks.awaitAll().flatten()
            }
            fallbackCandidates += resolvedBatches
        }
        MusicLog.trace(traceId, "resolver.cross_source", if (fallbackCandidates.isEmpty()) "empty" else "candidates", "count=${fallbackCandidates.size}")
        if (remainingMs() > 0) {
            probeCandidates(fallbackCandidates)?.let { return@withContext it }
        } else unprobed += fallbackCandidates

        // ④ 原生与跨源都失败时，允许所有 JS 源再以"无平台约束"并发试一次，兼容单源脚本。
        // 【放开 JS 兜底】之前要求 wantJs（仅自动/JS 模式）——手动切到某个平台失败时 JS 兜底被关死，
        // 表现就是"切音源没反应"。JS 兜底不抢指定源的优先级（①层仍只有 AUTO/JS 才优先 JS），
        // 只在指定源取链全军覆没时兜底，保证切源一定有结果。
        if (item != null && LxRuntime.isLxActive(context) && remainingMs() > 0) {
            val multiFallback = withTimeoutOrNull(sliceMs(1.0f, 8_500L)) {
                runCatchingCancellable { LxRuntime.resolveUrlAll(context, item.copy(platform = ""), quality, traceId) }.getOrDefault(emptyList())
            } ?: emptyList()
            if (multiFallback.isNotEmpty()) {
                probeCandidates(multiFallback.map { candidate ->
                    UrlCandidate(candidate.url, "${platformLabel(candidate.platformId)} · ${candidate.sourceName} · JS兜底", candidate.quality)
                })?.let { return@withContext it }
            } else {
                val lxFallback = if (remainingMs() > 0) withTimeoutOrNull(remainingMs()) {
                    runCatchingCancellable {
                        LxRuntime.resolveUrl(context, item.copy(platform = ""), quality, traceId)
                    }.getOrNull()
                } else null
                if (!lxFallback.isNullOrBlank()) {
                    probeCandidates(listOf(UrlCandidate(lxFallback, "${platformLabel(item.platform)} · JS兜底", quality)))?.let { return@withContext it }
                }
            }
        }
        // 【试听自动切换·2026-10-07】四层回退（JS多源/原生/跨源/JS兜底）全部跑完仍无完整版 → 返回 null
        // （不降级使用试听版；调用方拿 null 按整体失败处理/换源）
        // 例外：预算耗尽导致“从未被探测”的候选不是试听也不是坏链，放行首个交给播放器（失败仍由在线恢复接手）。
        unprobed.firstOrNull()?.let { c ->
            MusicLog.w("play", "trace=${traceId ?: "-"} 回退链预算耗尽仍有 ${unprobed.size} 个候选未探测，放行首个 source=${c.source}")
            return@withContext Result(c.url, c.source, c.quality)
        }
        MusicLog.trace(traceId, "resolver.end", "not_found", "remaining=${remainingMs()}ms")
        return@withContext null
    }

    /**
     * 试听判定参考码率：以候选【实际音质】为准，而不是用户请求码率。
     * 旧写法拿请求码率估整曲体积，请求 无损/320k 而源只给 128k 时，完整曲目也会被判成“试听”弃用，
     * 候选全部落选 → 整条链路“截断”。无损整曲远大于 320k，按 320k 作保守下限；未知音质按最低 128k 估。
     */
    private fun trialReferenceBr(candidateQuality: String, requestedBr: Int): Int {
        val q = candidateQuality.trim().lowercase()
        val actual = when {
            q.startsWith("flac") || q == "lossless" || q == "hires" || q == "wav" || q == "ape" -> 320_000
            q == "320k" || q == "exhigh" -> 320_000
            q == "192k" || q == "higher" -> 192_000
            q == "128k" || q == "standard" -> 128_000
            else -> 128_000
        }
        return if (requestedBr > 0) minOf(actual, requestedBr) else actual
    }

    private fun chooseBest(target: LxMusicResolver.LxSearchItem, list: List<LxMusicResolver.LxSearchItem>): LxMusicResolver.LxSearchItem? =
        LxMusicMatching.bestSimilarityMatch(target, list, minScore = 0.72)

    private fun OnlineSong.toLxSearchItem(): LxMusicResolver.LxSearchItem = LxMusicResolver.LxSearchItem(
        title = title,
        artist = artist,
        album = album,
        songmid = id.toString(),
        durationMs = durationMs,
        coverUrl = coverUrl,
        platform = "wy",
    )
    /** 匹配相似度（同包歌词匹配也复用；≤55 判定为同曲）。 */
    fun scoreDistance(
        titleA: String,
        artistA: String,
        durationA: Long,
        titleB: String,
        artistB: String,
        durationB: Long,
    ): Int {
        val a = normalizeTitle(titleA)
        val b = normalizeTitle(titleB)
        // 【相近歌名识别】三档渐进：
        //  - 完全相等 → 0（含版本后缀/feat 剥离后相等，如「晴天」vs「晴天吉他版」）
        //  - 互相包含且被包含方 ≥3 字符 → 10（如「Love Story」vs「Love Story (Taylor's Version)」）
        //  - 公共子序列相似度 ≥0.65 → 15（如「晴天」vs「晴天吉他版」若后缀未被剥净）
        //  - 其余 → 80 拒绝（防短歌名误匹配：被包含方 <3 字符时 contains 不可信，
        //    「晴天」vs「晴天娃娃」相似度仅 0.5 → 80 拒绝，不再像旧代码误判为同一首）
        val titlePenalty = when {
            a.isEmpty() || b.isEmpty() -> 80
            a == b -> 0
            (a.contains(b) || b.contains(a)) && minOf(a.length, b.length) >= 3 -> 10
            titleSimilarity(a, b) >= 0.65f -> 15
            else -> 80
        }
        val artistPenalty = when {
            artistA.isBlank() || artistB.isBlank() -> 20
            normalize(artistA).split('/', '&', ',', '、').any { normalize(artistB).contains(it) } -> 0
            normalize(artistB).contains(normalize(artistA)) || normalize(artistA).contains(normalize(artistB)) -> 5
            else -> 35
        }
        val durationPenalty = if (durationA > 0L && durationB > 0L) {
            (kotlin.math.abs(durationA - durationB) / 1_000L).coerceAtMost(60L).toInt()
        } else 10
        return titlePenalty + artistPenalty + durationPenalty
    }

    /** 歌名专用清洗：合作标签 + 副标题分隔符 + 常见版本后缀，让「晴天」vs「晴天吉他版/晴天(钢琴版)」归于相等的歌名主体。 */
    private fun normalizeTitle(value: String): String {
        // 先去合作标签及其后内容：那不是歌名主体（「晴天 feat. 某某」→「晴天」）
        var v = Regex("\\s*(feat\\.|featuring|ft\\.?)\\s+.*$", RegexOption.IGNORE_CASE).replace(value, "")
        // 副标题分隔符当空格，交给 normalize 统一去空格
        v = v.replace(Regex("[·•.]+"), " ")
        // 先 normalize：括号等内容已转空格并去除，版本后缀才落到字符串结尾
        v = normalize(v)
        // 版本后缀剥到歌名主体（此时「晴天(钢琴版)」已变「晴天钢琴版」）→「晴天」
        v = Regex("(?i)\\s*[-—:：]?\\s*(吉他版|钢琴版|提琴版|伴奏|纯音乐|翻唱|现场|演唱会|Live版|DJ版|Remix|Cover|Acoustic|Instrumental|KTV|和声伴奏|消音)\\.?\\s*$").replace(v, "")
        return v
    }

    /** 字符级 LCS 归一化相似度 0..1（中文歌名按字符算，比英文分词更贴合）。 */
    private fun titleSimilarity(a: String, b: String): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                dp[i][j] = if (a[i - 1] == b[j - 1]) dp[i - 1][j - 1] + 1
                else maxOf(dp[i - 1][j], dp[i][j - 1])
            }
        }
        val lcs = dp[a.length][b.length]
        return lcs.toFloat() / maxOf(a.length, b.length)
    }

    private fun normalize(value: String): String = value.lowercase()
        .replace(Regex("[\\[\\]【】()（）{}]"), " ")
        .replace(Regex("\\s+"), "")
        .replace("official", "")
        .replace("live", "")
        .trim()

    fun platformLabel(platform: String): String {
        val value = platform.lowercase()
        return when {
            value.contains("酷狗") || value == "kg" -> "酷狗"
            value.contains("qq") || value.contains("tx") -> "QQ"
            value.contains("酷我") || value.contains("kuwo") || value == "kw" -> "酷我"
            value.contains("网易") || value.contains("netease") || value == "wy" -> "网易云"
            value.contains("咪咕") || value == "mg" -> "咪咕"
            value.contains("js") || value.contains("lx") -> "JS"
            else -> "在线音源"
        }
    }

    /** runCatching without swallowing structured-concurrency cancellation. */
    private suspend fun <T> runCatchingCancellable(block: suspend () -> T): kotlin.Result<T> = try {
        kotlin.Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        kotlin.Result.failure(error)
    }

}
