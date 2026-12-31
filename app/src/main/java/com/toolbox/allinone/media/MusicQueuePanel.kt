package com.toolbox.allinone.media

import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 播放队列面板文案与纯逻辑。
 *
 * 文案语义对齐参考应用 1.1.5 的 music_queue_* 字符串组；
 * 本文件不依赖 Android / Compose，便于静态核对与单元测试镜像。
 */
object MusicQueueText {
    const val CLEAR = "清空队列"
    const val DIVIDER = "拖动调整队列宽度"
    const val EMPTY = "播放队列为空"
    const val FILL_FAILED = "歌单其余歌曲载入失败"
    const val FILTER = "在队列中查找"
    const val FULL = "播放队列已满"
    const val LIMIT = "播放队列上限"
    const val LIMIT_UNLIMITED = "不限"
    const val LOCATE = "定位到当前播放"
    const val NEXT = "接下来播放"
    const val NOW = "正在播放"
    const val OTHERS = "队列中的其他歌曲"
    const val PLAYED = "已播放"
    const val REMOVE = "移出队列"
    const val REORDER = "拖动排序"
    const val SAVE = "全部收藏"
    const val SAVE_PLAYLIST = "存为歌单"

    // 自有补充文案（不在参考字符串组内）
    const val TITLE = "播放队列"
    const val NO_MATCH = "没有匹配的歌曲"
    const val CANCEL = "取消"
    const val CLOSE = "关闭"
    const val FAVORITE_FAILED = "收藏失败，请重试"
    const val PLAYLIST_NAME_REQUIRED = "请输入歌单名称"
    const val PLAYLIST_NAME_DUPLICATE = "已有同名歌单，请修改名称"
    const val CLEAR_CONFIRM_TITLE = "清空播放队列？"
    const val CLEAR_CONFIRM_TEXT = "将停止当前播放，并清除队列及已保存的续播位置。"
    const val EMPTY_HINT = "在音乐库点「播放全部」或搜索页直接播放可建立队列"

    fun limitReached(limit: Int): String =
        String.format(Locale.ROOT, "播放队列已达上限 %1\$d 首", limit)

    fun favorited(count: Int): String =
        String.format(Locale.ROOT, "已收藏 %1\$d 首", count)

    fun label(bucket: QueueBucket): String = when (bucket) {
        QueueBucket.PLAYED -> PLAYED
        QueueBucket.NOW -> NOW
        QueueBucket.NEXT -> NEXT
        QueueBucket.OTHERS -> OTHERS
    }
}

/** 队列分组：已播放 / 正在播放 / 接下来播放（紧邻下一首）/ 队列中的其他歌曲。 */
enum class QueueBucket {
    PLAYED,
    NOW,
    NEXT,
    OTHERS,
}

/** 带原始队列下标的展示项，用于在分组/筛选后仍能精确选中、排序或移除。 */
data class QueueEntry(
    val index: Int,
    val song: QueueSong,
    val bucket: QueueBucket,
)

data class QueueGroups(
    val played: List<QueueEntry>,
    val now: List<QueueEntry>,
    val next: List<QueueEntry>,
    val others: List<QueueEntry>,
) {
    fun flatten(): List<QueueEntry> = played + now + next + others

    fun total(): Int = played.size + now.size + next.size + others.size
}

data class LimitedQueue(
    val queue: List<QueueSong>,
    val startIndex: Int,
    val dropped: Int,
)

/** 播放队列面板纯规则：分组、查找、上限裁剪与宽度限制。 */
object MusicQueueRules {
    /** 0 表示不限；其余为可选队列上限。 */
    val ALLOWED_LIMITS: List<Int> = listOf(0, 50, 100, 200, 500)

    const val PANEL_HANDLE_WIDTH_DP = 18
    const val MIN_PANEL_WIDTH_DP = 340
    const val DEFAULT_PANEL_WIDTH_DP = 360

    fun normalizeLimit(value: Int): Int =
        if (value in ALLOWED_LIMITS) value else 0

    /** 当前队列还能追加多少首；不限时返回 null。 */
    fun appendCapacity(currentSize: Int, limit: Int): Int? {
        val safeLimit = normalizeLimit(limit)
        if (safeLimit == 0) return null
        return (safeLimit - currentSize.coerceAtLeast(0)).coerceAtLeast(0)
    }

    /** 是否允许把上限设为该值：新上限不能小于当前队列长度（避免在播放中静默裁掉曲目）。 */
    fun canSelectLimit(limit: Int, currentSize: Int): Boolean {
        val safeLimit = normalizeLimit(limit)
        return safeLimit == 0 || currentSize.coerceAtLeast(0) <= safeLimit
    }

    /**
     * 按上限裁剪将要建立的队列，保留当前起始曲目：
     * 起始曲在窗口内尽量居中；若起始曲靠后则取以它结尾的窗口，避免当前歌曲被裁掉。
     */
    fun limitQueue(queue: List<QueueSong>, startIndex: Int, limit: Int): LimitedQueue {
        if (queue.isEmpty()) return LimitedQueue(emptyList(), 0, 0)
        val safeStart = startIndex.coerceIn(0, queue.lastIndex)
        val safeLimit = normalizeLimit(limit)
        if (safeLimit == 0 || queue.size <= safeLimit) {
            return LimitedQueue(queue, safeStart, 0)
        }
        val windowStart = if (safeStart < safeLimit) {
            0
        } else {
            (safeStart - safeLimit + 1).coerceAtMost(queue.size - safeLimit)
        }
        val slice = queue.subList(windowStart, windowStart + safeLimit).toList()
        val newStart = (safeStart - windowStart).coerceIn(0, slice.lastIndex)
        return LimitedQueue(slice, newStart, queue.size - slice.size)
    }

    fun matches(song: QueueSong, query: String): Boolean {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return true
        val haystack = listOf(song.title, song.artist, song.album)
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        return haystack.contains(needle)
    }

    fun entries(queue: List<QueueSong>, currentIndex: Int, query: String): QueueGroups {
        val validCurrent = currentIndex in queue.indices
        val played = mutableListOf<QueueEntry>()
        val now = mutableListOf<QueueEntry>()
        val next = mutableListOf<QueueEntry>()
        val others = mutableListOf<QueueEntry>()
        queue.forEachIndexed { index, song ->
            if (!matches(song, query)) return@forEachIndexed
            when {
                !validCurrent -> others.add(QueueEntry(index, song, QueueBucket.OTHERS))
                index < currentIndex -> played.add(QueueEntry(index, song, QueueBucket.PLAYED))
                index == currentIndex -> now.add(QueueEntry(index, song, QueueBucket.NOW))
                index == currentIndex + 1 -> next.add(QueueEntry(index, song, QueueBucket.NEXT))
                else -> others.add(QueueEntry(index, song, QueueBucket.OTHERS))
            }
        }
        return QueueGroups(played, now, next, others)
    }

    /** 在展示列表中定位当前播放曲目所在行；当前曲不在队列中时返回 -1。 */
    fun locateRow(queue: List<QueueSong>, currentIndex: Int, query: String = ""): Int {
        if (currentIndex !in queue.indices) return -1
        return entries(queue, currentIndex, query).flatten()
            .indexOfFirst { it.index == currentIndex }
    }

    fun clampPanelWidth(requestedDp: Int, screenWidthDp: Int): Int {
        val maxWidth = (screenWidthDp - PANEL_HANDLE_WIDTH_DP).coerceAtLeast(240)
        val minWidth = minOf(MIN_PANEL_WIDTH_DP, maxWidth)
        return requestedDp.coerceIn(minWidth, maxWidth)
    }

    fun defaultPanelWidthDp(screenWidthDp: Int): Int =
        clampPanelWidth(DEFAULT_PANEL_WIDTH_DP, screenWidthDp)
}

/** 在线歌单后台补链的失败状态：仅在仍有候选歌曲、但整轮没有成功解析出任何链接时置位。 */
object MusicQueueFillStatus {
    private val _failed = MutableStateFlow(false)
    val failed: StateFlow<Boolean> = _failed

    fun reset() {
        _failed.value = false
    }

    fun finish(attempted: Boolean, resolvedAny: Boolean) {
        _failed.value = attempted && !resolvedAny
    }
}