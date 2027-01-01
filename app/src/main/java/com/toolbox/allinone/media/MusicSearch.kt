package com.toolbox.allinone.media

import java.util.Locale

/** R107 本机曲库搜索命中的轻量快照（不持有 Android Uri，便于纯规则测试）。 */
data class MusicSearchLocalHit(
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
)

/**
 * R107 音乐搜索规则：本机曲库匹配、相关搜索词整理与「同时搜索全部平台」判断。
 * 全部为本地纯逻辑，不发起网络请求；在线搜索仍复用既有 MusicApiClient 链路。
 */
object MusicSearchRules {
    const val LOCAL_RESULT_LIMIT = 6
    const val RELATED_LIMIT = 8

    fun forQuery(keyword: String): String = MusicSearchText.FOR.format(keyword.trim())

    /**
     * 音乐搜索结果默认按播放量降序排序：有真实播放量的平台优先按 playCount 排，
     * 无播放量时按平台返回的热度/拥有量（popularity）降序兜底；分数相同保持平台原始顺序（稳定排序）。
     * 注意：排序只调整已有结果列表，不改变各平台搜索接口的返回条数与来源。
     */
    fun sortByPlayCount(songs: List<OnlineSong>): List<OnlineSong> =
        songs.sortedWith(
            compareByDescending<OnlineSong> { it.playCount.coerceAtLeast(0L) }
                .thenByDescending { it.popularity.coerceAtLeast(0) }
        )

    fun localSectionTitle(count: Int): String = "${MusicSearchText.LOCAL}（${count}）"

    /** 忽略大小写与空格/标点后的匹配文本。 */
    fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    private fun tokens(keyword: String): List<String> =
        keyword.trim().split(Regex("\\s+")).map(::normalize).filter { it.isNotEmpty() }

    /** 标题、歌手、专辑任一字段包含关键词的每个分词时视为命中。 */
    fun matchesLocal(hit: MusicSearchLocalHit, keyword: String): Boolean {
        val parts = tokens(keyword)
        if (parts.isEmpty()) return false
        val haystack = normalize(hit.title + hit.artist + hit.album)
        return parts.all { haystack.contains(it) }
    }

    /** 本地匹配排序：标题完全匹配 > 标题前缀 > 标题包含 > 其他字段命中；同档按标题升序。 */
    fun filterLocal(
        songs: List<MusicSearchLocalHit>,
        keyword: String,
        limit: Int = LOCAL_RESULT_LIMIT,
    ): List<MusicSearchLocalHit> {
        val parts = tokens(keyword)
        if (parts.isEmpty()) return emptyList()
        val joined = parts.joinToString("")
        return songs.asSequence()
            .filter { matchesLocal(it, keyword) }
            .sortedWith(
                compareBy<MusicSearchLocalHit> { hit ->
                    val title = normalize(hit.title)
                    when {
                        title == joined -> 0
                        title.startsWith(joined) -> 1
                        title.contains(joined) -> 2
                        else -> 3
                    }
                }.thenBy { it.title.lowercase(Locale.ROOT) }
            )
            .take(limit.coerceAtLeast(1))
            .toList()
    }

    /**
     * 相关搜索：只从历史与热搜中挑出与当前关键词互相包含的词，去掉重复与完全相同项。
     * 历史在前、热搜在后；没有相关词时返回空列表，不塞入无关热搜。
     */
    fun relatedQueries(
        keyword: String,
        history: List<String>,
        hotWords: List<String>,
        limit: Int = RELATED_LIMIT,
    ): List<String> {
        val query = keyword.trim()
        val queryKey = normalize(query)
        if (queryKey.isEmpty()) return emptyList()
        val seen = linkedSetOf<String>()
        val output = mutableListOf<String>()
        for (raw in history + hotWords) {
            val candidate = raw.trim()
            if (candidate.isEmpty()) continue
            val candidateKey = normalize(candidate)
            if (candidateKey.isEmpty() || candidateKey == queryKey) continue
            if (!seen.add(candidateKey)) continue
            if (candidateKey.contains(queryKey) || queryKey.contains(candidateKey)) {
                output += candidate
                if (output.size >= limit.coerceAtLeast(1)) break
            }
        }
        return output
    }

    /** 当前平台不是聚合搜索时，结果为空可提示「可以试试同时搜索全部平台」。 */
    fun shouldOfferAllSources(platform: MusicSourceStore.SearchPlatform): Boolean =
        platform != MusicSourceStore.SearchPlatform.AGGREGATE
}