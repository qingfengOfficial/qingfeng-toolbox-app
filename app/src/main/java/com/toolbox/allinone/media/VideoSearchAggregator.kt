package com.toolbox.allinone.media

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import java.util.Locale

internal data class VideoSourceSearchResult(
    val source: VideoApiSource,
    val entries: List<VideoEntry>,
    val latencyMs: Long,
    val error: String? = null,
) {
    val ok: Boolean get() = error == null
}

/**
 * Fan-out search across the user's own configured sources. Each source has an independent
 * timeout and failure boundary, so one broken host cannot blank the whole result page.
 * The caller still owns persistence and Compose state.
 */
internal suspend fun searchVideoSources(
    sources: List<VideoApiSource>,
    keyword: String,
    page: Int,
): List<VideoSourceSearchResult> = supervisorScope {
    val safeSources = sources.take(30)
    val permits = Semaphore(12)
    safeSources.map { source ->
        async(Dispatchers.IO) {
            permits.withPermit {
                val startedNs = System.nanoTime()
                val result = runCatching {
                    withTimeout(10_000L) {
                        fetchVideoEntries(source, keyword.trim(), page.coerceIn(1, 1_000))
                    }
                }
                val latencyMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L)
                result.fold(
                    onSuccess = { entries ->
                        VideoSourceSearchResult(source = source, entries = entries, latencyMs = latencyMs)
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        VideoSourceSearchResult(
                            source = source,
                            entries = emptyList(),
                            latencyMs = latencyMs,
                            error = error.message.orEmpty().ifBlank { "请求失败" }.take(160),
                        )
                    },
                )
            }
        }
    }.awaitAll()
}

/**
 * Merge the same title across sources into one shelf card while retaining line/episode data
 * from the richest result. Source labels are joined so the user can see that alternatives exist.
 * Different years are never merged so remakes stay separate.
 */
internal fun mergeVideoSearchEntries(entries: List<VideoEntry>, keyword: String = ""): List<VideoEntry> {
    if (entries.isEmpty()) return emptyList()
    val buckets = LinkedHashMap<String, MutableList<VideoEntry>>()
    entries.forEach { entry ->
        val key = buildString {
            append(normalizeVideoTitle(entry.cmsSeriesTitle.ifBlank { entry.title }))
            append('|')
            append(entry.year.trim())
        }
        buckets.getOrPut(key) { mutableListOf() }.add(entry)
    }
    val merged = buckets.values.map { group ->
        val best = group.maxByOrNull { item -> item.cmsLines.sumOf { it.episodes.size } } ?: group.first()
        val labels = group.map { it.sourceLabel.ifBlank { it.sourceId } }
            .filter { it.isNotBlank() }
            .distinct()
        // 参考 4k聚合.py 的「详情跨源补线」：同一部片的线路合并去重，真 4K 优先，
        // 播放时仍按选集 URL 直连原源，不需要重新派发。
        val allLines = group.flatMap { it.cmsLines }
        val mergedLines = mergeVideoLines(allLines)
        best.copy(
            sourceLabel = labels.joinToString(" / ").take(180),
            sourceCount = labels.size.coerceAtLeast(1),
            description = best.description,
            cmsLines = mergedLines.ifEmpty { best.cmsLines },
            cmsLineName = mergedLines.firstOrNull()?.name ?: best.cmsLineName,
        )
    }
    if (keyword.isBlank()) return merged
    // 搜索结果相关性分层：原名一字不差 > 只差季数/标点 > 前缀 > 包含。
    // 同档内保持原顺序（源顺序），不把同名条目打散。
    return merged
        .mapIndexed { index, entry -> Triple(index, videoSearchRelevance(entry.title, keyword), entry) }
        .sortedWith(compareByDescending<Triple<Int, Int, VideoEntry>> { it.second }.thenBy { it.first })
        .map { it.third }
}

/** 相关度 4..0：4 完全一致；3 去掉季数/标点后一致；2 前缀；1 包含；0 其余。 */
internal fun videoSearchRelevance(title: String, keyword: String): Int {
    val q = normalizeVideoTitle(keyword)
    if (q.isBlank()) return 0
    val rawTitle = title.lowercase(Locale.ROOT).trim()
    val rawQuery = keyword.lowercase(Locale.ROOT).trim()
    val n = normalizeVideoTitle(title)
    if (rawTitle == rawQuery || n == q) return 4
    val stripped = normalizeVideoTitle(
        title.replace(Regex("第[一二三四五六七八九十0-9]+季|season\\s*\\d+|全\\d+集", RegexOption.IGNORE_CASE), "")
    )
    val qStripped = normalizeVideoTitle(
        keyword.replace(Regex("第[一二三四五六七八九十0-9]+季|season\\s*\\d+|全\\d+集", RegexOption.IGNORE_CASE), "")
    )
    if (stripped.isNotBlank() && stripped == qStripped) return 3
    if (n.startsWith(q) || (qStripped.isNotBlank() && stripped.startsWith(qStripped))) return 2
    if (n.contains(q)) return 1
    return 0
}

private fun normalizeVideoTitle(value: String): String =
    value.lowercase(Locale.ROOT)
        .replace(Regex("[\\s\\p{Punct}·：:（）()《》【】\\[\\]]+"), "")
        .take(160)
