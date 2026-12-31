@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.media

import androidx.media3.common.C
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import java.util.TreeSet

/**
 * R93：带动态上限的 LRU 缓存驱逐器。
 *
 * 旧实现把 512 MB 固定写死在构造参数里；这里按同样的
 * 「写入前按最久未触碰优先驱逐」策略自行实现 CacheEvictor，但上限每次实时向
 * maxBytesProvider 读取，因此无需释放/重建 SimpleCache 即可让新上限在后续写入时生效。
 * 注意：回调均在 SimpleCache 的缓存锁内触发，内部 TreeSet 不再额外加锁，避免跨锁死锁。
 */
class DynamicMusicCacheEvictor(
    private val maxBytesProvider: (currentCacheBytes: Long) -> Long,
) : CacheEvictor {
    private val leastRecentlyUsed = TreeSet<CacheSpan> { a, b ->
        val delta = a.lastTouchTimestamp.compareTo(b.lastTouchTimestamp)
        if (delta != 0) delta else a.compareTo(b)
    }

    // 需要 SimpleCache 在读写触碰缓存片段时回调 onSpanTouched，才能维持 LRU 顺序。
    override fun requiresCacheSpanTouches(): Boolean = true

    override fun onCacheInitialized() = Unit

    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        if (length != C.LENGTH_UNSET.toLong()) {
            evictCache(cache, length)
        }
    }

    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        leastRecentlyUsed.add(span)
        evictCache(cache, 0L)
    }

    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        leastRecentlyUsed.remove(span)
    }

    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        leastRecentlyUsed.remove(oldSpan)
        leastRecentlyUsed.add(newSpan)
        evictCache(cache, 0L)
    }

    private fun evictCache(cache: Cache, requiredSpace: Long) {
        var currentSize = 0L
        for (span in leastRecentlyUsed) {
            if (span.length > 0L) currentSize += span.length
        }
        val maxBytes = maxBytesProvider(currentSize).coerceAtLeast(0L)
        while (currentSize + requiredSpace > maxBytes && leastRecentlyUsed.isNotEmpty()) {
            val span = leastRecentlyUsed.first()
            leastRecentlyUsed.remove(span)
            cache.removeSpan(span)
            if (span.length > 0L) currentSize -= span.length
        }
    }
}