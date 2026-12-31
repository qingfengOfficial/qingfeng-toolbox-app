package com.toolbox.allinone.media

import android.content.Context
import android.os.SystemClock
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * LX 运行时单例：持有 QuickJS 引擎池（每个启用的源一个引擎，并发取链选最快）。
 * 提供 isLxActive / engineFor / resolveUrl(All) / search(All) 便捷入口。
 */
object LxRuntime {

    data class SourceCompatibility(
        val sourceId: String,
        val name: String,
        val version: String,
        val status: String,
        val detail: String,
        val platformIds: List<String> = emptyList(),
        val actions: List<String> = emptyList(),
        val qualities: List<String> = emptyList(),
        val elapsedMs: Long = 0L,
    ) {
        val supportsMusicUrl: Boolean get() = actions.any { it.equals("musicUrl", ignoreCase = true) }
        val supportsLyrics: Boolean get() = actions.any { it.equals("lyric", ignoreCase = true) }
        val supportsCover: Boolean get() = actions.any { it.equals("pic", ignoreCase = true) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 【多源】引擎池：sourceId → 独立引擎实例（各自有 QuickJSContext + HandlerThread） */
    private val engines = ConcurrentHashMap<String, LxJsEngine>()

    /** 引擎池上限：每个 QuickJS 实例约 5-15MB，同时并发超过 3 个内存压力大 */
    const val MAX_ENGINES = 3

    /** 建引擎串行化：旧实现 check-then-act 无锁，并发取链+预热会建出多个引擎（只入 map 一个，其余 QuickJS/HandlerThread 永不释放）。 */
    private val engineCreateLock = Mutex()

    /** 指定文件源的内容快照：避免每首歌都 openInputStream 读一遍脚本文件；TTL 到期后重读，更新仍能较快生效。 */
    private data class ContentSnapshot(val content: String, val loadedAtElapsedMs: Long)
    private val contentSnapshots = ConcurrentHashMap<String, ContentSnapshot>()
    private const val CONTENT_TTL_MS = 10_000L

    @Volatile
    var lastError: String? = null
        private set

    /**
     * 主源（第一个启用的源；指定文件模式会实时读取文件内容）。
     * 导入模式（content 内嵌）直接返回；指定文件模式（fileUri 非空）从文件实时读，
     * 文件被更新/替换后自动生效。
     * 读取失败返回 null（文件被移走 / 授权失效）。
     */
    suspend fun activeSource(context: Context): LxJsSource? {
        val stored = MusicSourceStore.activeLxSource(context) ?: return null
        return loadSourceContentCached(context, stored)
    }

    /** 把源的脚本内容装载出来（指定文件模式实时读文件；失败返回 null） */
    private suspend fun loadSourceContent(context: Context, stored: LxJsSource): LxJsSource? {
        val uri = stored.fileUri
        if (uri.isNullOrBlank()) {
            // 导入模式：content 内嵌
            return stored.takeIf { it.content.isNotBlank() }
        }
        // 指定文件模式：实时读文件
        val text = MusicSourceStore.readLxFileContent(context, stored) ?: run {
            lastError = "无法读取音源文件（可能已被移动或授权失效），请重新指定 .js 文件"
            MusicLog.e("lx", lastError ?: "file read failed")
            return null
        }
        if (text.isBlank()) {
            lastError = "音源文件内容为空"
            MusicLog.e("lx", lastError ?: "empty file")
            return null
        }
        // 返回带最新内容的源（元信息仍用存储的，内容用实时读取的）
        return stored.copy(content = text)
    }

    /** 带短缓存的内容装载：同一首歌/同一批请求不再反复读整个脚本文件；TTL 内命中快照，到期自动重读。 */
    private suspend fun loadSourceContentCached(context: Context, stored: LxJsSource): LxJsSource? {
        if (stored.fileUri.isNullOrBlank()) {
            return stored.takeIf { it.content.isNotBlank() }
        }
        val now = SystemClock.elapsedRealtime()
        contentSnapshots[stored.id]?.let { snap ->
            val ageMs = now - snap.loadedAtElapsedMs
            if (ageMs >= 0L && ageMs <= CONTENT_TTL_MS) {
                return if (snap.content.isNotBlank()) stored.copy(content = snap.content) else null
            }
        }
        val loaded = loadSourceContent(context, stored) ?: return null
        contentSnapshots[stored.id] = ContentSnapshot(loaded.content, now)
        return loaded
    }

    /** 【多源】当前启用的全部 LX 源（内容已装载；跳过读取失败的源） */
    suspend fun activeSources(context: Context): List<LxJsSource> =
        MusicSourceStore.activeSources(context).mapNotNull { loadSourceContentCached(context, it) }

    /**
     * 是否处于 LX 模式（有任意启用源，且其内容非空或为指定文件模式）。
     * 同步快速判断：导入模式 content 非空，或指定文件模式 fileUri 非空。
     */
    fun isLxActive(context: Context): Boolean =
        MusicSourceStore.activeSources(context).any { src ->
            if (src.fileUri.isNullOrBlank()) src.content.isNotBlank() else true
        }

    /**
     * 【多源】取/建某源的引擎（惰性创建，MAX_ENGINES 上限控制）。
     * @return 引擎实例；超出上限或源无效返回 null
     */
    suspend fun engineFor(context: Context, source: LxJsSource): LxJsEngine? {
        // 源内容为空（指定文件读取失败等）不建引擎
        val loaded = loadSourceContentCached(context, source) ?: return null
        // 已有引擎：把当前脚本内容交给 init——指纹未变直接复用 lastSources；内容变了
        // （同 id 导入更新 / 指定文件被改写）由 init 内部 closeQuietly + 重建，实现“脚本更新自动生效”。
        // 旧实现这里直接 return 旧引擎，导致更新永远不生效，而 init 的指纹热重载是死代码。
        engines[source.id]?.let { existing ->
            val metas = existing.init(loaded.content)
            if (metas.isNotEmpty()) return existing
            // 重载失败：引擎已不可用，回收，下次调用可重建
            closeEngine(source.id)
            return null
        }
        return engineCreateLock.withLock {
            // 双重检查：等锁期间可能已被其它协程建好
            engines[source.id]?.let { existing ->
                val metas = existing.init(loaded.content)
                return@withLock if (metas.isNotEmpty()) existing else {
                    closeEngine(source.id)
                    null
                }
            }
            // 上限检查：超过 MAX_ENGINES 时不建新引擎（上层用主源降级）
            if (engines.size >= MAX_ENGINES) {
                MusicLog.i("lx", "引擎池已达上限 $MAX_ENGINES，跳过 source=${source.name}")
                return@withLock null
            }
            val engine = LxJsEngine()
            val metas = engine.init(loaded.content)
            if (metas.isEmpty()) {
                MusicLog.e("lx", "引擎初始化失败 name=${source.name} err=${engine.initError ?: "unknown"}")
                engine.close()
                return@withLock null
            }
            engines[source.id] = engine
            MusicLog.d("lx", "引擎池新增 source=${source.name} 当前=${engines.size}")
            engine
        }
    }

    /** 【多源】回收某源的引擎（删除/停用源时调用，释放 QuickJS 内存） */
    fun closeEngine(sourceId: String) {
        contentSnapshots.remove(sourceId)
        engines.remove(sourceId)?.let { e ->
            runCatching { e.close() }
            MusicLog.d("lx", "引擎池回收 sourceId=$sourceId 剩余=${engines.size}")
        }
    }

    /**
     * 确保主源引擎已加载当前脚本。返回源清单（空=失败）。
     * 兼容旧调用（保留 ensureEngine 名称）。
     */
    suspend fun ensureEngine(context: Context): List<LxJsEngine.LxSourceMeta> {
        val src = activeSource(context) ?: return emptyList()
        val engine = engineFor(context, src) ?: return emptyList()
        return engine.lastSources
    }

    /** 异步预热引擎（App 启动或源切换后调用，不阻塞；预热所有启用源，上限 MAX_ENGINES） */
    fun warmup(context: Context) {
        if (!isLxActive(context)) return
        scope.launch {
            MusicSourceStore.activeSources(context).take(MAX_ENGINES).forEach { src ->
                runCatching { engineFor(context, src) }
            }
        }
    }

    /**
     * 【多源】用当前启用的全部 LX 源并发搜索，去重合并。
     * @return null=未启用 LX 或所有源都返回 null（上层应回退原生搜索）；空列表=脚本源无结果
     */
    suspend fun searchAll(context: Context, keywords: String, limit: Int = 20): List<LxMusicResolver.LxSearchItem>? {
        val sources = MusicSourceStore.activeSources(context).take(MAX_ENGINES)
        if (sources.isEmpty()) return null

        val selectedPlatform = MusicSourceStore.searchPlatform(context)
        return coroutineScope {
            val deferreds = sources.map { src ->
                this.async {
                    runCatching {
                        val engine = engineFor(context, src) ?: return@runCatching emptyList<LxMusicResolver.LxSearchItem>()
                        val metas = engine.lastSources
                        if (metas.isEmpty()) return@runCatching emptyList<LxMusicResolver.LxSearchItem>()
                        // 源 id 跟随搜索平台选择（QQ → tx、酷我 → kw、酷狗 → kg、网易云 → wy）
                        val sourceId = sourceIdForSearchPlatform(selectedPlatform, metas) ?: return@runCatching emptyList()
                        LxMusicResolver.search(sourceId, keywords, limit)
                    }.getOrDefault(emptyList())
                }
            }
            val merged = mutableListOf<LxMusicResolver.LxSearchItem>()
            val seenIds = HashSet<String>()
            deferreds.forEach { d ->
                d.await().forEach { item ->
                    val key = "${item.title}|${item.artist}|${item.hash ?: ""}|${item.songmid ?: ""}"
                    if (seenIds.add(key)) merged.add(item)
                }
            }
            merged.ifEmpty { null }
        }
    }

    /**
     * 用当前主源搜索（兼容旧调用：单源搜索）。
     * 保持"尊重搜索平台选择"的语义。
     */
    suspend fun search(context: Context, keywords: String, limit: Int = 20): List<LxMusicResolver.LxSearchItem>? {
        val src = activeSource(context) ?: return null
        val engine = engineFor(context, src) ?: return emptyList()
        val metas = engine.lastSources
        if (metas.isEmpty()) return emptyList()

        // LX 开启后仍必须尊重"搜索源"选择：
        // QQ → tx、酷我 → kw、酷狗 → kg、网易云 → wy。
        // 若当前 JS 脚本不包含对应 source，则返回 null，让上层回退原生平台通道，
        // 避免"UI 显示 QQ，实际拿酷狗 hash，再交给 QQ/酷我脚本取链"的错链。
        val selectedPlatform = MusicSourceStore.searchPlatform(context)
        val sourceId = sourceIdForSearchPlatform(selectedPlatform, metas) ?: return null
        return LxMusicResolver.search(sourceId, keywords, limit)
    }

    private fun sourceIdForSearchPlatform(
        platform: MusicSourceStore.SearchPlatform,
        metas: List<LxJsEngine.LxSourceMeta>,
    ): String? {
        val preferred = when (platform) {
            MusicSourceStore.SearchPlatform.NETEASE -> listOf("wy", "netease")
            MusicSourceStore.SearchPlatform.QQ -> listOf("tx", "qq")
            MusicSourceStore.SearchPlatform.KUWO -> listOf("kw", "kuwo")
            MusicSourceStore.SearchPlatform.KUGOU -> listOf("kg", "kugou")
            MusicSourceStore.SearchPlatform.MIGU -> listOf("mg", "migu")
            // LX 脚本不是聚合搜索的实现；保留给平台原生通道处理。
            MusicSourceStore.SearchPlatform.AGGREGATE,
            MusicSourceStore.SearchPlatform.BILIBILI,
            MusicSourceStore.SearchPlatform.QISHUI -> return null
        }
        return preferred.firstOrNull { wanted -> metas.any { it.id.equals(wanted, ignoreCase = true) } }
    }

    data class ResolvedCandidate(
        val url: String,
        val sourceName: String,
        val platformId: String,
        val quality: String,
    )

    data class ResolvedActionCandidate(
        val value: String,
        val sourceName: String,
        val platformId: String,
    )

    /**
     * 按 LX User API 协议调用 lyric/pic 动作。多脚本逐个/并发尝试，保留来源标签，
     * 不把只声明 musicUrl 的脚本误认为支持歌词或封面。
     */
    suspend fun resolveActionAll(
        context: Context,
        item: LxMusicResolver.LxSearchItem,
        action: String,
    ): List<ResolvedActionCandidate> {
        if (action !in setOf("lyric", "pic")) return emptyList()
        val sources = MusicSourceStore.activeSources(context).take(MAX_ENGINES)
        if (sources.isEmpty()) {
            MusicLog.d("lx", "action=$action resolveActionAll skipped: no enabled sources")
            return emptyList()
        }
        return coroutineScope {
            val completed = Channel<ResolvedActionCandidate>(Channel.UNLIMITED)
            val jobs = sources.map { src ->
                launch {
                    val startedAt = SystemClock.elapsedRealtime()
                    val candidate = withTimeoutOrNull(6_500) {
                        try {
                            val engine = engineFor(context, src) ?: run {
                                MusicLog.d("lx", "action=$action source=${src.name} skip=engine_unavailable")
                                return@withTimeoutOrNull null
                            }
                            val metas = engine.lastSources
                            val itemPlatforms = item.platform.split('/').filter { it.isNotBlank() }
                            val sourceId = itemPlatforms.firstNotNullOfOrNull { matchingSourceId(it, metas) }
                                ?: metas.singleOrNull()?.id
                                ?: detectSourceId(src.content, metas)
                            val resolvedSourceId = sourceId ?: run {
                                MusicLog.d("lx", "action=$action source=${src.name} skip=source_id_unresolved")
                                return@withTimeoutOrNull null
                            }
                            val meta = metas.firstOrNull { it.id.equals(resolvedSourceId, ignoreCase = true) }
                                ?: run {
                                    MusicLog.d("lx", "action=$action source=${src.name} skip=source_meta_missing")
                                    return@withTimeoutOrNull null
                                }
                            if (!meta.supportsAction(action)) {
                                MusicLog.d("lx", "action=$action source=${src.name} sourceId=$resolvedSourceId skip=capability_missing")
                                return@withTimeoutOrNull null
                            }
                            val value = when (action) {
                                "lyric" -> LxMusicResolver.resolveLyric(engine, resolvedSourceId, item)
                                "pic" -> LxMusicResolver.resolvePic(engine, resolvedSourceId, item)
                                else -> null
                            }
                            value?.takeIf { it.isNotBlank() }?.let {
                                ResolvedActionCandidate(it, src.name, resolvedSourceId)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            MusicLog.w("lx", "action=$action source=${src.name} failed type=${error.javaClass.simpleName}")
                            null
                        }
                    }
                    val elapsed = SystemClock.elapsedRealtime() - startedAt
                    if (candidate != null) {
                        MusicLog.d("lx", "action=$action source=${src.name} result=success sourceId=${candidate.platformId} elapsed=${elapsed}ms")
                        completed.send(candidate)
                    } else {
                        MusicLog.d("lx", "action=$action source=${src.name} result=${if (elapsed >= 6_500L) "timeout" else "empty"} elapsed=${elapsed}ms")
                    }
                }
            }
            val closeWhenDone = launch {
                jobs.forEach { it.join() }
                completed.close()
            }
            val results = mutableListOf<ResolvedActionCandidate>()
            try {
                // 首个有效结果到达后只收集 160ms 的快速候选，取消慢源，避免歌词/封面被最慢脚本拖住。
                withTimeoutOrNull(6_800) {
                    val first = completed.receiveCatching().getOrNull()
                    if (first != null) {
                        results += first
                        delay(160)
                        while (true) {
                            val next = completed.tryReceive().getOrNull() ?: break
                            results += next
                        }
                    }
                }
            } finally {
                jobs.forEach { it.cancelAndJoin() }
                closeWhenDone.cancelAndJoin()
                completed.close()
            }
            val unique = results.distinctBy { it.value }
            MusicLog.d("lx", "action=$action resolveActionAll resultCount=${unique.size} sourceCount=${sources.size}")
            unique
        }
    }

    /** LX 脚本歌词结果映射到清风统一歌词模型。 */
    suspend fun resolveLyric(context: Context, item: LxMusicResolver.LxSearchItem): MusicLyricPayload? {
        for (candidate in resolveActionAll(context, item, "lyric")) {
            val payload = runCatching {
                val json = JSONObject(candidate.value)
                MusicLyricPayload(
                    lrc = json.optString("lyric"),
                    translation = json.optString("tlyric"),
                    roman = json.optString("rlyric"),
                    yrc = json.optString("lxlyric"),
                )
            }.getOrNull() ?: continue
            if (payload.lrc.isNotBlank() || payload.yrc.isNotBlank()) return payload
        }
        return null
    }

    /** LX 脚本封面优先返回有效 URL；上层仍可继续使用搜索缓存和平台详情作为回退。 */
    suspend fun resolvePic(context: Context, item: LxMusicResolver.LxSearchItem): String? =
        resolveActionAll(context, item, "pic").firstNotNullOfOrNull { candidate ->
            candidate.value.trim().takeIf { it.startsWith("https://") || it.startsWith("http://") }
        }

    /**
     * 多源取链采用“首个成功结果 + 短收集窗口”：首源返回后再收集 220ms 内完成的候选，
     * 之后取消慢源，不再让一条卡住的脚本拖慢整首歌。每个脚本按它声明的质量能力独立协商。
     */
    suspend fun resolveUrlAll(
        context: Context,
        item: LxMusicResolver.LxSearchItem,
        quality: String = "320k",
        traceId: String? = null,
        /** true=只允许脚本支持歌曲原平台（跨源酷狗 JS 回退）；false=AUTO/JS 允许脚本改用自身支持的平台。 */
        strictPlatform: Boolean = false,
    ): List<ResolvedCandidate> {
        val sources = MusicSourceStore.activeSources(context).take(MAX_ENGINES)
        if (sources.isEmpty()) {
            MusicLog.trace(traceId, "lx.sources", "empty", "no enabled source")
            return emptyList()
        }
        MusicLog.trace(traceId, "lx.sources", "loaded", "count=${sources.size}")

        return coroutineScope {
            val results = Channel<ResolvedCandidate>(Channel.UNLIMITED)
            val jobs = sources.map { src ->
                async {
                    val sourceStartedAt = SystemClock.elapsedRealtime()
                    val candidate = withTimeoutOrNull(8_000) candidateBlock@{
                        try {
                            val engine = engineFor(context, src) ?: run {
                                MusicLog.trace(traceId, "lx.source.skip", "engine_unavailable", "source=${src.name}")
                                return@candidateBlock null
                            }
                            val metas = engine.lastSources
                            if (metas.isEmpty()) {
                                MusicLog.trace(traceId, "lx.source.skip", "no_source_meta", "source=${src.name}")
                                return@candidateBlock null
                            }
                            val itemSource = item.platform.takeIf { it.isNotBlank() }
                            val sourceId = when {
                                itemSource != null -> matchingSourceId(itemSource, metas)
                                    ?: if (strictPlatform) null
                                    else (metas.singleOrNull()?.id ?: detectSourceId(src.content, metas))
                                metas.size == 1 -> metas.first().id
                                else -> detectSourceId(src.content, metas)
                            } ?: run {
                                MusicLog.trace(traceId, "lx.source.skip", "platform_unsupported", "source=${src.name} platform=${item.platform} metaCount=${metas.size}")
                                return@candidateBlock null
                            }
                            val sourceMeta = metas.firstOrNull { it.id.equals(sourceId, ignoreCase = true) }
                                ?: run {
                                    MusicLog.trace(traceId, "lx.source.skip", "source_id_missing", "source=${src.name} sourceId=$sourceId")
                                    return@candidateBlock null
                                }
                            if (!sourceMeta.supportsMusicUrl()) {
                                MusicLog.trace(traceId, "lx.source.skip", "music_url_unsupported", "source=${src.name} sourceId=$sourceId actions=${sourceMeta.actions.joinToString(",")}")
                                return@candidateBlock null
                            }
                            val sourceQuality = LxQualityPolicy.select(quality, sourceMeta.qualitys)
                            MusicLog.trace(traceId, "lx.source.start", "running", "source=${src.name} sourceId=$sourceId quality=$sourceQuality")
                            val actionStartedAt = SystemClock.elapsedRealtime()
                            val url = LxMusicResolver.resolveUrl(engine, sourceId, item, sourceQuality, traceId)
                            MusicLog.trace(traceId, "lx.source.end", if (url.isNullOrBlank()) "empty" else "success", "source=${src.name} sourceId=$sourceId quality=$sourceQuality elapsed=${SystemClock.elapsedRealtime() - actionStartedAt}ms")
                            if (url.isNullOrBlank()) {
                                MusicSourceScheduler.recordProbeFailure(context, sourceId, "lx_music_url_empty", traceId)
                                null
                            } else ResolvedCandidate(url.trim(), src.name, sourceId, sourceQuality)
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            if (item.platform.isNotBlank()) {
                                MusicSourceScheduler.recordProbeFailure(context, item.platform, "lx_${error.javaClass.simpleName}", traceId)
                            }
                            MusicLog.w("lx", "trace=${traceId ?: "-"} source=${src.name} 取链异常 type=${error.javaClass.simpleName}")
                            null
                        }
                    }
                    val sourceElapsed = SystemClock.elapsedRealtime() - sourceStartedAt
                    if (candidate != null) {
                        MusicLog.trace(traceId, "lx.source.result", "success", "source=${src.name} sourceId=${candidate.platformId} quality=${candidate.quality} elapsed=${sourceElapsed}ms")
                        results.trySend(candidate)
                    } else {
                        MusicLog.trace(traceId, "lx.source.result", if (sourceElapsed >= 8_000L) "timeout" else "no_candidate", "source=${src.name} elapsed=${sourceElapsed}ms")
                    }
                }
            }

            // 【截断根因·对照 LX】所有脚本都已失败/无结果时必须立刻结束等待：LX 的 getOnlineOtherSourceMusicUrl
            // 在某个源失败后马上切下一个源，不会空等。原先首次 receive 在全部脚本秒失败后仍阻塞满 8s，
            // 把共享预算白白烧光，后续原生/跨源/兜底层被“截断”。这里在全部 job 结束后关闭通道。
            val closer = launch {
                jobs.forEach { it.join() }
                results.close()
            }
            val collected = mutableListOf<ResolvedCandidate>()
            val first = withTimeoutOrNull(8_000) { results.receiveCatching().getOrNull() }
            if (first != null) {
                collected += first
                val collectUntil = SystemClock.elapsedRealtime() + 220L
                while (true) {
                    val remaining = collectUntil - SystemClock.elapsedRealtime()
                    if (remaining <= 0L) break
                    val next = withTimeoutOrNull(remaining) { results.receiveCatching().getOrNull() } ?: break
                    collected += next
                }
            }

            // resolveMusicUrl 对取消是可中断的（会取消 pump job 并清理 async result），及时回收慢脚本。
            closer.cancel()
            jobs.forEach { it.cancelAndJoin() }
            results.close()
            val uniqueCollected = collected.distinctBy { it.url }
            MusicLog.trace(traceId, "lx.sources.end", if (uniqueCollected.isEmpty()) "no_candidates" else "candidates", "raw=${collected.size} unique=${uniqueCollected.size}")
            uniqueCollected
        }
    }

    /**
     * 解析播放地址（兼容旧调用：主源取链）。
     */
    suspend fun resolveUrl(context: Context, item: LxMusicResolver.LxSearchItem, quality: String = "320k", traceId: String? = null): String? {
        val src = activeSource(context) ?: run { MusicLog.trace(traceId, "lx.primary", "no_active_source"); return null }
        val engine = engineFor(context, src) ?: run { MusicLog.trace(traceId, "lx.primary", "engine_unavailable", "source=${src.name}"); return null }
        val metas = engine.lastSources
        if (metas.isEmpty()) { MusicLog.trace(traceId, "lx.primary", "no_source_meta", "source=${src.name}"); return null }
        // 源 id 跟随歌曲实际平台（kg=酷狗 tx=QQ kw=酷我 wy=网易 mg=咪咕），
        // 若脚本不支持该平台则回退脚本默认源（避免 id 字段错配导致取链失败）
        val itemSource = item.platform.takeIf { it.isNotBlank() }
        val sourceId = when {
            itemSource != null -> matchingSourceId(itemSource, metas)
                ?: (metas.singleOrNull()?.id ?: detectSourceId(src.content, metas))
            metas.size == 1 -> metas.first().id
            else -> detectSourceId(src.content, metas)
        } ?: run {
            lastError = "当前 脚本音源不支持歌曲来源 ${item.platform}"
            MusicLog.e("lx", lastError ?: "source mismatch")
            return null
        }
        val sourceMeta = metas.firstOrNull { it.id.equals(sourceId, ignoreCase = true) }
        if (sourceMeta == null || !sourceMeta.supportsMusicUrl()) {
            lastError = "音源 ${sourceMeta?.name ?: sourceId} 未声明 musicUrl 播放能力"
            MusicLog.w("lx", lastError ?: "musicUrl capability missing")
            return null
        }
        val sourceQuality = LxQualityPolicy.select(quality, sourceMeta.qualitys)
        return LxMusicResolver.resolveUrl(engine, sourceId, item, sourceQuality, traceId)
    }

    /**
     * 对已启用 LX 脚本生成能力矩阵。只执行脚本初始化握手，不触发搜索、取链或外部 HTTP 请求。
     * 用于用户主动打开诊断页时定位脚本不可读、引擎上限、缺少 musicUrl 动作等问题。
     */
    suspend fun inspectCompatibility(context: Context): List<SourceCompatibility> {
        val configured = MusicSourceStore.activeSources(context)
        if (configured.isEmpty()) return emptyList()
        return configured.map { source ->
            val startedAt = SystemClock.elapsedRealtime()
            try {
                val loaded = loadSourceContent(context, source)
                if (loaded == null || loaded.content.isBlank()) {
                    SourceCompatibility(
                        sourceId = source.id, name = source.name, version = source.version,
                        status = "脚本不可读", detail = lastError ?: "文件内容为空",
                        elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                    )
                } else {
                    val engine = engineFor(context, loaded)
                    if (engine == null) {
                        val limited = engines.size >= MAX_ENGINES
                        SourceCompatibility(
                            sourceId = source.id, name = source.name, version = source.version,
                            status = if (limited) "引擎容量限制" else "引擎初始化失败",
                            detail = if (limited) "引擎池上限为 $MAX_ENGINES，当前已占用 ${engines.size}" else (lastError ?: "QuickJS 初始化未返回源清单"),
                            elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                        )
                    } else {
                        val metas = engine.lastSources
                        val musicMetas = metas.filter { it.type.equals("music", ignoreCase = true) }
                        val actions = musicMetas.flatMap { meta ->
                            if (meta.actions.isEmpty()) listOf("musicUrl") else meta.actions
                        }.distinct()
                        val hasMusicUrl = musicMetas.any { meta ->
                            meta.actions.isEmpty() || meta.actions.any { it.equals("musicUrl", ignoreCase = true) }
                        }
                        val qualities = musicMetas.filter { meta ->
                            meta.actions.isEmpty() || meta.actions.any { it.equals("musicUrl", ignoreCase = true) }
                        }.flatMap { it.qualitys }.distinct()
                        SourceCompatibility(
                            sourceId = source.id, name = source.name, version = source.version,
                            status = when {
                                metas.isEmpty() -> "握手无源清单"
                                musicMetas.isEmpty() -> "无音乐类型源"
                                !hasMusicUrl -> "不支持播放取链"
                                else -> "可参与播放"
                            },
                            detail = "声明源 ${metas.size} 个 · music ${musicMetas.size} 个",
                            platformIds = musicMetas.map { it.id }.distinct(),
                            actions = actions,
                            qualities = qualities,
                            elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                        )
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                SourceCompatibility(
                    sourceId = source.id, name = source.name, version = source.version,
                    status = "检查异常", detail = error.javaClass.simpleName,
                    elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                )
            }
        }
    }

    /** 可用的音质列表（取主源引擎） */
    fun availableQualities(context: Context): List<String> {
        val src = MusicSourceStore.activeLxSource(context) ?: return emptyList()
        val engine = engines[src.id] ?: return emptyList()
        return engine.lastSources.firstOrNull { it.supportsMusicUrl() }?.qualitys.orEmpty()
    }

    /** 平台别名映射：不同 API/脚本可能使用 kg/kugou、tx/qq 等不同 ID。 */
    private fun matchingSourceId(platform: String, metas: List<LxJsEngine.LxSourceMeta>): String? {
        val aliases = when (platform.lowercase()) {
            "kg", "kugou" -> listOf("kg", "kugou")
            "tx", "qq", "tencent" -> listOf("tx", "qq", "tencent")
            "kw", "kuwo" -> listOf("kw", "kuwo")
            "wy", "netease" -> listOf("wy", "netease")
            "mg", "migu" -> listOf("mg", "migu")
            else -> listOf(platform)
        }
        return aliases.firstNotNullOfOrNull { alias ->
            metas.firstOrNull { it.id.equals(alias, ignoreCase = true) }?.id
        }
    }

    /**
     * LX 握手可能同时公布 lyric/pic/musicUrl 能力；只把可取播放地址的 music 源交给播放器。
     * 空 actions 兼容旧版/非标准脚本元数据，非空列表则必须显式包含 musicUrl。
     */
    private fun LxJsEngine.LxSourceMeta.supportsAction(action: String): Boolean =
        type.equals("music", ignoreCase = true) &&
            if (actions.isEmpty()) action.equals("musicUrl", ignoreCase = true)
            else actions.any { it.equals(action, ignoreCase = true) }

    private fun LxJsEngine.LxSourceMeta.supportsMusicUrl(): Boolean = supportsAction("musicUrl")

    /**
     * 从脚本内容检测要用的源 id：
     * 优先匹配脚本上报的源清单；若脚本是单源脚本，用其唯一源。
     * 长青SVIP 脚本固定上报 kg/tx/wy/kw/mg 五源，默认用 kg（酷狗）。
     */
    private fun detectSourceId(script: String, metas: List<LxJsEngine.LxSourceMeta>): String {
        if (metas.size == 1) return metas[0].id
        // 脚本里如果有默认源字段（部分脚本暴露 defaultSource），优先
        val defaultMatch = Regex("""(?i)default[_ ]?source['"]?\s*[:=]\s*['"]([a-z]+)['"]""").find(script)
        if (defaultMatch != null) {
            val id = defaultMatch.groupValues[1]
            if (metas.any { it.id == id }) return id
        }
        return metas.firstOrNull()?.id ?: "kg"
    }
}