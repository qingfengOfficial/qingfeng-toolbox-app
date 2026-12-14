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
    val permits = Semaphore(4)
    safeSources.map { source ->
        async(Dispatchers.IO) {
            permits.withPermit {
                val startedNs = System.nanoTime()
                val result = runCatching {
                    withTimeout(12_000L) {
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
internal fun mergeVideoSearchEntries(entries: List<VideoEntry>): List<VideoEntry> {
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
    return buckets.values.map { group ->
        val best = group.maxByOrNull { item -> item.cmsLines.sumOf { it.episodes.size } } ?: group.first()
        val labels = group.map { it.sourceLabel.ifBlank { it.sourceId } }
            .filter { it.isNotBlank() }
            .distinct()
        best.copy(
            sourceLabel = labels.joinToString(" / ").take(180),
            sourceCount = labels.size.coerceAtLeast(1),
            description = best.description,
        )
    }
}

private fun normalizeVideoTitle(value: String): String =
    value.lowercase(Locale.ROOT)
        .replace(Regex("[\\s\\p{Punct}·：:（）()《》【】\\[\\]]+"), "")
        .take(160)
