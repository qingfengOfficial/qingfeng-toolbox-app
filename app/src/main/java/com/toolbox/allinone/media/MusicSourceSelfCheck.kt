package com.toolbox.allinone.media

import android.content.Context
import android.os.SystemClock

/**
 * R112：音源自检。
 *
 * 「装了音源到底能不能播」以前只能靠放一首歌碰运气——诊断页只做握手（不搜歌、不取链），
 * 测速面板又要求「先播放一首歌」。这里用一个固定样例关键词真跑一遍链路：
 *
 *   脚本握手 → 平台搜索（拿真实歌曲 id）→ 调 musicUrl → Range 探测可播性 → 判定成功/失败原因
 *
 * 只读公网搜索与脚本自身的取链接口，不注入任何 Cookie / 会员凭据；把结果落到自己的偏好里，
 * 卡片上直接显示「上次自检：QQ 取链成功 1.2s」或具体失败原因（含加密地址被拒）。
 */
data class SelfCheckOutcome(
    val sourceId: String,
    val name: String,
    val ok: Boolean,
    val headline: String,
    val detail: String,
    val platformId: String = "",
    val urlHost: String = "",
    /** 整次探测耗时（含搜索）。 */
    val elapsedMs: Long = 0L,
    /**
     * R117：只算「调 musicUrl 取链」这一段。矩阵用它给同平台源排序——
     * 用整次耗时排序会被「搜索快慢」污染（搜索走原生接口，与脚本无关）。
     */
    val resolveMs: Long = 0L,
    val checkedAt: Long = System.currentTimeMillis(),
) {
    /** 卡片上的一行摘要。 */
    fun oneLine(): String = (if (ok) "上次自检：" else "上次自检未通过：") + headline + "（" + detail + "）"
}

object MusicSourceSelfCheck {

    /** 样例关键词：优先 QQ 取链，够大众、几乎不会无版权。 */
    const val KEYWORD: String = "晴天"
    /** 自检音质：取最低档，减少上游因会员/无损鉴权直接失败。 */
    const val QUALITY: String = "128k"

    private val PREFERRED = listOf("tx", "qq", "kw", "kuwo", "kg", "kugou", "wy", "netease", "mg", "migu")

    /** R116：矩阵的列。显示顺序固定，避免不同源声明顺序不同导致每次排版跳动。 */
    val PLATFORM_LABELS: List<String> = listOf("QQ", "酷我", "酷狗", "网易云", "咪咕")

    /** 同一平台在不同脚本里写法不同（tx / qq），矩阵按标签归一，否则 QQ 会被拆成两列。 */
    private fun aliasesOf(platformLabel: String): List<String> = when (platformLabel) {
        "QQ" -> listOf("tx", "qq")
        "酷我" -> listOf("kw", "kuwo")
        "酷狗" -> listOf("kg", "kugou")
        "网易云" -> listOf("wy", "netease")
        "咪咕" -> listOf("mg", "migu")
        else -> listOf(platformLabel)
    }

    private fun label(id: String): String = when (id.lowercase()) {
        "tx", "qq" -> "QQ"
        "kw", "kuwo" -> "酷我"
        "kg", "kugou" -> "酷狗"
        "wy", "netease" -> "网易云"
        "mg", "migu" -> "咪咕"
        else -> id
    }

    private fun hostOf(url: String): String = runCatching {
        java.net.URI(url).host ?: ""
    }.getOrDefault("")

    /**
     * 取链后必须再走一次真实 HTTP Range 探测：脚本返回 200 形态的字符串不代表手机能访问，
     * 可能是 403/404、被限流、或返回 HTML 错误页。只有探测通过才记「取链成功」。
     */
    private suspend fun probeUrl(url: String): MusicUrlProbe.ProbeResult =
        MusicUrlProbe.probeWithLengthDetailed(url, targetBytes = 4 * 1024, timeoutMs = 2_500L)

    private fun probeFailureText(result: MusicUrlProbe.ProbeResult): String = when (result.failureReason) {
        "http_auth" -> "探测被拒（HTTP ${result.statusCode}，可能需要会员/签名失效）"
        "http_missing" -> "探测 404（链接已失效）"
        "http_rate_limited" -> "探测被限流（HTTP 429）"
        "http_server" -> "探测失败（服务器 ${result.statusCode}）"
        "timeout", "sample_timeout" -> "探测超时"
        "dns" -> "探测失败（域名解析失败）"
        "tls" -> "探测失败（TLS 握手失败）"
        "connect" -> "探测失败（无法连接）"
        "non_media_response" -> "探测失败（返回网页/JSON 而非音频）"
        "empty_body" -> "探测失败（响应为空）"
        "invalid_url" -> "返回的不是 HTTP 地址"
        else -> "探测失败（${result.failureReason.ifBlank { "HTTP ${result.statusCode}" }}）"
    }

    private fun probeSummary(result: MusicUrlProbe.ProbeResult): String = buildString {
        append("HTTP ${result.statusCode}")
        if (result.contentType.isNotBlank() && result.contentType != "unknown") append(" · ${result.contentType}")
        if (result.contentLength > 0L) append(" · ${result.contentLength / 1024}KB")
        append(" · 探测 ${result.latencyMs}ms")
    }

    private fun fail(source: LxJsSource, headline: String, detail: String, startedAt: Long): SelfCheckOutcome =
        SelfCheckOutcome(
            sourceId = source.id,
            name = source.name,
            ok = false,
            headline = headline,
            detail = detail,
            elapsedMs = SystemClock.elapsedRealtime() - startedAt,
        )

    /**
     * 跑一次自检。失败不抛异常，按「为什么不行」分类返回，便于卡片直接显示。
     * @param keyword 允许换样例曲；默认 [KEYWORD]。
     */
    suspend fun run(context: Context, source: LxJsSource, keyword: String = KEYWORD): SelfCheckOutcome {
        val startedAt = SystemClock.elapsedRealtime()
        val engine = runCatching { LxRuntime.engineFor(context, source) }.getOrNull()
            ?: return fail(source, "脚本未能加载", "引擎创建失败：脚本可能不可读、被停用或超出并发上限", startedAt)
        val metas = engine.lastSources
        if (metas.isEmpty()) {
            return fail(source, "脚本没有声明音源", "握手成功但源清单为空，脚本开头可能没调用 lx.send(...)", startedAt)
        }

        val tried = mutableListOf<String>()
        for (platformId in PREFERRED) {
            val meta = metas.firstOrNull { it.id.equals(platformId, ignoreCase = true) } ?: continue
            if (meta.actions.none { it.equals("musicUrl", ignoreCase = true) }) {
                tried += label(meta.id) + "：脚本未声明 musicUrl"
                continue
            }
            val items = runCatching { LxMusicResolver.search(meta.id, keyword, 5) }.getOrDefault(emptyList())
            if (items.isEmpty()) {
                tried += label(meta.id) + "：搜不到「" + keyword + "」"
                continue
            }
            val item = items.first()
            val quality = LxQualityPolicy.select(QUALITY, meta.qualitys)
            val callStarted = SystemClock.elapsedRealtime()
            val url = runCatching {
                LxMusicResolver.resolveUrl(engine, meta.id, item, quality, null)
            }.getOrNull()
            val cost = SystemClock.elapsedRealtime() - callStarted
            if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                val probe = probeUrl(url)
                if (probe.playable) {
                    return SelfCheckOutcome(
                        sourceId = source.id,
                        name = source.name,
                        ok = true,
                        headline = label(meta.id) + " 取链成功 " + cost + "ms · 探测 " + probe.latencyMs + "ms",
                        detail = item.title + " — " + item.artist + " · " + quality + " · " + hostOf(url) + " · " + probeSummary(probe),
                        platformId = meta.id,
                        urlHost = hostOf(url),
                        elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                        resolveMs = cost + probe.latencyMs,
                    )
                }
                tried += label(meta.id) + "：取链返回但" + probeFailureText(probe)
                continue
            }
            val why = when (engine.lastActionOutcome(meta.id, "musicUrl")) {
                "encrypted_unsupported" -> "返回加密地址（QMCv2），本应用不解密"
                "timeout" -> "脚本 10s 内没有回结果"
                "empty" -> "脚本返回空"
                "invalid_result" -> "返回内容不是可播地址"
                else -> "取链失败（后端可能失效或该曲目无版权）"
            }
            tried += label(meta.id) + "：" + why
        }

        return fail(
            source,
            if (tried.isEmpty()) "脚本里没有可用的平台源" else "没有取到可播地址",
            tried.take(4).joinToString("；").ifBlank { "脚本未声明 QQ/酷我/酷狗/网易云/咪咕 中任何一个源" },
            startedAt,
        )
    }

    // ---- 结果持久化：卡片上显示「上次自检」，重启后仍在 ----
    private const val PREFS = "music_self_check"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 记一条自检日志（走既有 LX 日志环形缓冲，可在诊断面板翻到）。 */
    fun log(context: Context, outcome: SelfCheckOutcome) {
        runCatching {
            MusicLxStore.appendLog(
                context,
                if (outcome.ok) MusicLxText.LOGS_ALL else MusicLxText.LOGS_ERROR,
                "自检",
                outcome.oneLine(),
            )
        }
    }

    /** 保存并写日志。 */
    fun record(context: Context, outcome: SelfCheckOutcome) {
        runCatching {
            prefs(context).edit().putString(outcome.sourceId, outcome.oneLine()).apply()
        }
        log(context, outcome)
    }

    /** 上次自检摘要；没跑过返回 null。 */
    fun lastLine(context: Context, sourceId: String): String? =
        runCatching { prefs(context).getString(sourceId, null) }.getOrNull()

    /**
     * 把一批自检结果压成一句话：通过几个、各自平台与耗时；未通过给出首要原因。
     * 只统计本次真正跑过的源，不做"整体可用"这种夸大结论。
     */
    fun summarize(outcomes: List<SelfCheckOutcome>): String {
        if (outcomes.isEmpty()) return "没有可自检的音源（先获取或导入一个）"
        val ok = outcomes.filter { it.ok }
        val bad = outcomes.filterNot { it.ok }
        val okText = ok.joinToString("、") { it.name + " " + it.headline.replace(" 取链成功", "") }
        val badText = bad.joinToString("、") { it.name + "：" + it.detail.take(40) }
        return buildString {
            append(outcomes.size)
            append(" 个源：")
            append(ok.size)
            append(" 通过")
            if (okText.isNotBlank()) { append("（"); append(okText); append("）") }
            if (bad.isNotEmpty()) {
                append("；")
                append(bad.size)
                append(" 未通过（")
                append(badText)
                append("）")
            }
        }
    }

    /** 批量自检（云端音源「全部自检」用）。 */
    suspend fun runAll(context: Context, sources: List<LxJsSource>): List<SelfCheckOutcome> =
        sources.map { runCatching { run(context, it) }.getOrElse { e ->
            SelfCheckOutcome(it.id, it.name, false, "自检异常", e.message ?: e.javaClass.simpleName)
        } }

    // ---- R116：平台矩阵 ----
    //
    // 「全部自检」每源只跑到第一个成功的平台就停，回答的是「这个源能不能播」；
    // 但用户真正关心的是「QQ 到底几个源能用」。矩阵把每源 × 每平台都真跑一次，
    // 代价是请求量从「源数」涨到「源数 × 平台数」，所以单独一个按钮、串行、只对已安装源。

    /**
     * 矩阵探测：对每个源的每个平台真跑一次「搜索 → 取链」。
     *
     * @param onProgress 逐条进度回调（「星澜 · QQ（2/15）」），面板用来显示还在跑哪一格。
     */
    suspend fun runMatrix(
        context: Context,
        sources: List<LxJsSource>,
        keyword: String = KEYWORD,
        /**
         * R119：只测指定平台（默认全部）。失效重学只针对「撤销偏好」的那个平台，
         * 不必为一行平台把整张矩阵（源数 × 5）再跑一遍。
         * 放在 onProgress 之前：让 onProgress 保持末位，调用方可以写成尾随 lambda。
         */
        platforms: List<String> = PLATFORM_LABELS,
        onProgress: (String) -> Unit = {},
    ): List<SelfCheckOutcome> {
        val out = mutableListOf<SelfCheckOutcome>()
        var done = 0
        val total = sources.size * platforms.size
        for (source in sources) {
            val startedAt = SystemClock.elapsedRealtime()
            val engine = runCatching { LxRuntime.engineFor(context, source) }.getOrNull()
            val metas = engine?.lastSources ?: emptyList()
            for (platformLabel in platforms) {
                done++
                onProgress(source.name + " · " + platformLabel + "（" + done + "/" + total + "）")
                out += if (engine == null) {
                    SelfCheckOutcome(
                        sourceId = source.id,
                        name = source.name,
                        ok = false,
                        headline = platformLabel + " 未探测",
                        detail = "脚本未能加载，整源跳过",
                        platformId = platformLabel,
                    )
                } else {
                    probePlatform(engine, metas, source, platformLabel, keyword, startedAt)
                }
            }
        }
        return out
    }

    /** 单源单平台探测；失败原因与「全部自检」保持同一套分类，避免两处口径漂移。 */
    private suspend fun probePlatform(
        engine: LxJsEngine,
        metas: List<LxJsEngine.LxSourceMeta>,
        source: LxJsSource,
        platformLabel: String,
        keyword: String,
        startedAt: Long,
    ): SelfCheckOutcome {
        val meta = metas.firstOrNull { m -> aliasesOf(platformLabel).any { it.equals(m.id, ignoreCase = true) } }
            ?: return SelfCheckOutcome(
                sourceId = source.id,
                name = source.name,
                ok = false,
                headline = platformLabel + " 脚本未声明",
                detail = "lx.send 里没有这个源，属覆盖范围问题而非失效",
                platformId = platformLabel,
            )
        if (meta.actions.none { it.equals("musicUrl", ignoreCase = true) }) {
            return SelfCheckOutcome(
                sourceId = source.id,
                name = source.name,
                ok = false,
                headline = platformLabel + " 未声明 musicUrl",
                detail = "脚本为这个源没实现取链动作",
                platformId = meta.id,
            )
        }
        val items = runCatching { LxMusicResolver.search(meta.id, keyword, 5) }.getOrDefault(emptyList())
        if (items.isEmpty()) {
            return SelfCheckOutcome(
                sourceId = source.id,
                name = source.name,
                ok = false,
                headline = platformLabel + " 搜不到「" + keyword + "」",
                detail = "搜索无结果（关键词无版权或后端已变更）",
                platformId = meta.id,
                elapsedMs = SystemClock.elapsedRealtime() - startedAt,
            )
        }
        val item = items.first()
        val quality = LxQualityPolicy.select(QUALITY, meta.qualitys)
        val callStarted = SystemClock.elapsedRealtime()
        val url = runCatching { LxMusicResolver.resolveUrl(engine, meta.id, item, quality, null) }.getOrNull()
        val cost = SystemClock.elapsedRealtime() - callStarted
        if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
            val probe = probeUrl(url)
            if (probe.playable) {
                return SelfCheckOutcome(
                    sourceId = source.id,
                    name = source.name,
                    ok = true,
                    headline = platformLabel + " 取链成功 " + cost + "ms · 探测 " + probe.latencyMs + "ms",
                    detail = item.title + " — " + item.artist + " · " + quality + " · " + hostOf(url) + " · " + probeSummary(probe),
                    platformId = meta.id,
                    urlHost = hostOf(url),
                    elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                    resolveMs = cost + probe.latencyMs,
                )
            }
            return SelfCheckOutcome(
                sourceId = source.id,
                name = source.name,
                ok = false,
                headline = platformLabel + " 取链返回但探测失败",
                detail = probeFailureText(probe) + "；" + hostOf(url),
                platformId = meta.id,
                urlHost = hostOf(url),
                elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                resolveMs = cost + probe.latencyMs,
            )
        }
        val why = when (engine.lastActionOutcome(meta.id, "musicUrl")) {
            "encrypted_unsupported" -> "返回加密地址（QMCv2），本应用不解密"
            "timeout" -> "脚本 10s 内没有回结果"
            "empty" -> "脚本返回空"
            "invalid_result" -> "返回内容不是可播地址"
            else -> "取链失败（后端可能失效或该曲目无版权）"
        }
        return SelfCheckOutcome(
            sourceId = source.id,
            name = source.name,
            ok = false,
            headline = platformLabel + " 取链失败",
            detail = why,
            platformId = meta.id,
            elapsedMs = SystemClock.elapsedRealtime() - startedAt,
        )
    }

    /**
     * 把矩阵结果压成「每平台一行」：
     * `QQ 2/3（星澜 1180ms、墨澜 5320ms；宇宙 未声明）`。
     *
     * 分母只算**声明了这个平台**的源：没声明的源不算它「失败」，单独记在括号尾部，
     * 否则「3 源 × 5 平台」会让人误以为多出来的失败都是故障。
     */
    fun summarizeByPlatform(outcomes: List<SelfCheckOutcome>): List<String> {
        if (outcomes.isEmpty()) return listOf("没有可探测的音源（先获取或导入一个）")
        return PLATFORM_LABELS.mapNotNull { platformLabel ->
            val rows = outcomes.filter { label(it.platformId) == platformLabel }
            if (rows.isEmpty()) return@mapNotNull null
            val declared = rows.filterNot { it.headline.contains("脚本未声明") }
            val undeclared = rows.filter { it.headline.contains("脚本未声明") }
            val ok = declared.filter { it.ok }
            val detail = declared.joinToString("、") { row ->
                row.name + " " + if (row.ok) row.headline.substringAfter("取链成功 ", "成功").trim() else shortReason(row)
            }
            buildString {
                append(platformLabel)
                append(" ")
                append(ok.size)
                append("/")
                append(declared.size)
                if (detail.isNotBlank()) { append("（"); append(detail); append("）") }
                if (undeclared.isNotEmpty()) {
                    append("；未声明：")
                    append(undeclared.joinToString("、") { it.name })
                }
            }
        }
    }

    /** 失败原因压到一行能放下的长度：卡片上写不下整句「后端可能失效或该曲目无版权」。 */
    private fun shortReason(row: SelfCheckOutcome): String {
        val text = when {
            row.headline.contains("搜不到") -> "搜不到"
            row.headline.contains("未声明 musicUrl") -> "未实现取链"
            row.headline.contains("未探测") -> "未探测"
            else -> row.detail
        }
        return text.take(14)
    }

    // ---- R117：每平台首选源（矩阵 → 调度偏好） ----
    //
    // 播放侧 `MusicSourceScheduler.plan` 的平台健康度是按**平台**记的（label 由 "QQ · 星澜聚合音源 · JS"
    // 解析出 "QQ"），所以同一平台的几个脚本在调度里完全等价，最终只能按到达顺序（`thenBy { it.index }`）。
    // 矩阵恰好能给出「同平台谁最快」，于是把结论落成偏好，供调度器在同平台内排序。

    /** 一个平台的推荐结论。[sourceName] 为空表示该平台没有任何可用源。 */
    data class PlatformPick(
        val platformLabel: String,
        val sourceId: String = "",
        val sourceName: String = "",
        val costMs: Long = 0L,
        val okSources: Int = 0,
        val declaredSources: Int = 0,
    ) {
        val hasPick: Boolean get() = sourceName.isNotBlank()
    }

    /**
     * 从矩阵结果里逐平台挑首选源：只考虑「声明了该平台且取链成功」的源，
     * 按 [SelfCheckOutcome.resolveMs] 升序（0 视为未测到，用整次耗时兜底），同分保持原顺序。
     */
    fun picks(outcomes: List<SelfCheckOutcome>): List<PlatformPick> =
        PLATFORM_LABELS.mapNotNull { platformLabel ->
            val rows = outcomes.filter { label(it.platformId) == platformLabel }
            if (rows.isEmpty()) return@mapNotNull null
            val declared = rows.filterNot { it.headline.contains("脚本未声明") }
            val ok = declared.filter { it.ok }
            val best = ok.minWithOrNull(
                compareBy<SelfCheckOutcome> { if (it.resolveMs > 0L) it.resolveMs else it.elapsedMs }
                    .thenBy { it.elapsedMs },
            )
            PlatformPick(
                platformLabel = platformLabel,
                sourceId = best?.sourceId.orEmpty(),
                sourceName = best?.name.orEmpty(),
                costMs = best?.let { if (it.resolveMs > 0L) it.resolveMs else it.elapsedMs } ?: 0L,
                okSources = ok.size,
                declaredSources = declared.size,
            )
        }

    /** 首选源的一行行文案：`QQ → 星澜聚合音源（1.2s）` / `酷狗 → 无可用源（3 个都未通过）`。 */
    fun summarizePicks(picks: List<PlatformPick>): List<String> {
        if (picks.isEmpty()) return listOf("没有可推荐的平台（先跑一次平台矩阵）")
        return picks.map { pick ->
            if (pick.hasPick) {
                pick.platformLabel + " → " + pick.sourceName + "（" + seconds(pick.costMs) + "，" +
                    pick.okSources + "/" + pick.declaredSources + " 可用）"
            } else {
                pick.platformLabel + " → 无可用源（" + pick.declaredSources + " 个都未通过）"
            }
        }
    }

    private fun seconds(ms: Long): String =
        if (ms <= 0L) "未计时" else if (ms < 1000L) ms.toString() + "ms" else String.format("%.1fs", ms / 1000.0)

    /** 矩阵的一行总述，写进日志用。 */
    fun summarizeMatrix(outcomes: List<SelfCheckOutcome>, sources: Int): String =
        "平台矩阵（" + sources + " 源 × " + PLATFORM_LABELS.size + " 平台）：" +
            summarizeByPlatform(outcomes).joinToString("；")
}
