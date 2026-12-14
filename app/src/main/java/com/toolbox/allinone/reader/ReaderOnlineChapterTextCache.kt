package com.toolbox.allinone.reader

import android.util.LruCache

/**
 * 在线书源正文的进程内小缓存。磁盘缓存仍在 [ReaderBookSourceRepository]；
 * 这里只负责“退出章节再进来”时不重新读盘/解压，最多保留 8 章。
 *
 * 参考 Voyage 阅读器的 texts HashMap：章节正文与排版结果分开缓存，
 * 正文缓存失效不影响分页缓存；两者都以章节为粒度。
 */
object ReaderOnlineChapterTextCache {
    private const val MAX_CHAPTERS = 8
    private val cache = LruCache<String, String>(MAX_CHAPTERS)

    fun key(sourceId: String, chapterUrl: String): String = "$sourceId|$chapterUrl"

    fun get(sourceId: String, chapterUrl: String): String? =
        cache.get(key(sourceId, chapterUrl))?.takeIf { it.isNotBlank() }

    fun put(sourceId: String, chapterUrl: String, body: String) {
        if (body.isNotBlank()) cache.put(key(sourceId, chapterUrl), body)
    }

    fun clear() = cache.evictAll()
}
