package com.toolbox.allinone.media

import java.util.Locale

/**
 * 播放列表（多播放队列）文案与纯模型逻辑。
 * 仅包含本机队列配置的文本、边界与纯函数，不访问网络/存储。
 */
object MusicQueuesText {
    const val ALL = "全部播放列表"
    const val CREATED = "已新建「%1\$s」"
    const val DEFAULT = "默认播放列表"
    const val DELETE = "删除播放列表"
    const val DELETE_ACTIVE = "此列表正在使用，删除后将切换到下一个播放列表。"
    const val DELETE_TITLE = "删除「%1\$s」？"
    const val DELETED = "播放列表已删除"
    const val FULL = "最多 %1\$d 个播放列表"
    const val IN_USE = "正在使用"
    const val LAST = "至少保留一个播放列表"
    const val MANAGE = "管理"
    const val NAME = "播放列表名称"
    const val NEW = "新建"
    const val NEW_BLANK = "新建空白列表"
    const val NEW_COPY = "复制当前列表"
    const val NUMBERED = "播放列表 %1\$d"
    const val PLAY_NEW = "在新播放列表中播放"
    const val RENAME = "重命名"
    const val SWITCH = "切换到此列表"
    const val SWITCHED = "已切换到「%1\$s」"
    const val TITLE = "播放列表"

    // 清风自有补充文案（不属于 1.1.5 的 music_queues_* 键）
    const val RENAMED = "已重命名"
    const val DONE = "完成"
    const val CANCEL = "取消"
    const val SAVE = "保存"
    const val CLOSE = "关闭"
    const val DELETE_INACTIVE = "删除后不可恢复。"
    const val EMPTY_QUEUE = "当前列表为空"

    fun created(name: String): String = String.format(Locale.ROOT, CREATED, name)
    fun deleteTitle(name: String): String = String.format(Locale.ROOT, DELETE_TITLE, name)
    fun full(max: Int): String = String.format(Locale.ROOT, FULL, max)
    fun numbered(number: Int): String = String.format(Locale.ROOT, NUMBERED, number)
    fun switched(name: String): String = String.format(Locale.ROOT, SWITCHED, name)
}

data class MusicQueueProfile(
    val id: String,
    val name: String,
    val songs: List<QueueSong> = emptyList(),
    val currentIndex: Int = 0,
    val updatedAt: Long = 0L,
)

data class MusicQueuesState(
    val activeId: String = MusicQueues.DEFAULT_ID,
    val queues: List<MusicQueueProfile> = emptyList(),
) {
    val active: MusicQueueProfile?
        get() = queues.firstOrNull { it.id == activeId }

    fun queue(id: String): MusicQueueProfile? = queues.firstOrNull { it.id == id }
}

/**
 * 播放列表纯逻辑：默认列表、上限 10 个、至少保留 1 个、复制/新建/重命名/删除/切换，
 * 以及把播放器当前队列同步进当前使用的列表。所有函数都先经过 [sanitize]。
 */
object MusicQueues {
    const val DEFAULT_ID = "default"
    const val MAX_QUEUES = 10

    fun defaultState(
        initialSongs: List<QueueSong> = emptyList(),
        initialIndex: Int = 0,
        now: Long = 0L,
    ): MusicQueuesState {
        val songs = initialSongs.filter { it.uri.isNotBlank() }
        val index = if (songs.isEmpty()) 0 else initialIndex.coerceIn(0, songs.lastIndex)
        return MusicQueuesState(
            activeId = DEFAULT_ID,
            queues = listOf(
                MusicQueueProfile(
                    id = DEFAULT_ID,
                    name = MusicQueuesText.DEFAULT,
                    songs = songs,
                    currentIndex = index,
                    updatedAt = now,
                )
            ),
        )
    }

    fun sanitize(state: MusicQueuesState): MusicQueuesState {
        val seen = HashSet<String>()
        val cleaned = state.queues.asSequence()
            .filter { it.id.isNotBlank() && seen.add(it.id) }
            .take(MAX_QUEUES)
            .mapIndexed { index, profile ->
                val songs = profile.songs.filter { it.uri.isNotBlank() }
                val safeIndex = if (songs.isEmpty()) 0 else profile.currentIndex.coerceIn(0, songs.lastIndex)
                val safeName = profile.name.trim().ifBlank {
                    if (profile.id == DEFAULT_ID) MusicQueuesText.DEFAULT else MusicQueuesText.numbered(index + 1)
                }
                profile.copy(name = safeName, songs = songs, currentIndex = safeIndex)
            }
            .toList()
        val queues = cleaned.ifEmpty {
            listOf(
                MusicQueueProfile(
                    id = DEFAULT_ID,
                    name = MusicQueuesText.DEFAULT,
                    songs = emptyList(),
                    currentIndex = 0,
                    updatedAt = 0L,
                )
            )
        }
        val activeId = queues.firstOrNull { it.id == state.activeId }?.id ?: queues.first().id
        return MusicQueuesState(activeId = activeId, queues = queues)
    }

    /** 自动编号：从「列表数量 + 1」起找第一个未被占用的「播放列表 N」。 */
    fun nextQueueNumber(queues: List<MusicQueueProfile>): Int {
        val names = queues.map { it.name }.toSet()
        var candidate = queues.size + 1
        while (MusicQueuesText.numbered(candidate) in names) candidate++
        return candidate
    }

    fun addBlank(
        state: MusicQueuesState,
        id: String,
        now: Long = 0L,
        activate: Boolean = true,
    ): MusicQueuesState {
        val base = sanitize(state)
        if (id.isBlank() || base.queues.size >= MAX_QUEUES || base.queue(id) != null) return base
        val name = MusicQueuesText.numbered(nextQueueNumber(base.queues))
        val profile = MusicQueueProfile(id = id, name = name, songs = emptyList(), currentIndex = 0, updatedAt = now)
        val queues = base.queues + profile
        return MusicQueuesState(activeId = if (activate) id else base.activeId, queues = queues)
    }

    fun addCopy(
        state: MusicQueuesState,
        sourceId: String,
        id: String,
        now: Long = 0L,
        activate: Boolean = false,
    ): MusicQueuesState {
        val base = sanitize(state)
        if (id.isBlank() || base.queues.size >= MAX_QUEUES || base.queue(id) != null) return base
        val source = base.queue(sourceId) ?: return base
        val safeIndex = if (source.songs.isEmpty()) 0 else source.currentIndex.coerceIn(0, source.songs.lastIndex)
        val copy = source.copy(
            id = id,
            name = MusicQueuesText.numbered(nextQueueNumber(base.queues)),
            songs = source.songs.toList(),
            currentIndex = safeIndex,
            updatedAt = now,
        )
        val queues = base.queues + copy
        return MusicQueuesState(activeId = if (activate) id else base.activeId, queues = queues)
    }

    fun rename(state: MusicQueuesState, id: String, name: String, now: Long = 0L): MusicQueuesState {
        val base = sanitize(state)
        val trimmed = name.trim()
        if (trimmed.isEmpty() || base.queue(id) == null) return base
        val queues = base.queues.map {
            if (it.id == id) it.copy(name = trimmed, updatedAt = now) else it
        }
        return base.copy(queues = queues)
    }

    fun switchTo(state: MusicQueuesState, id: String): MusicQueuesState {
        val base = sanitize(state)
        if (base.queue(id) == null || base.activeId == id) return base
        return base.copy(activeId = id)
    }

    /** 删除列表；删除的是当前列表时按原位置顺延到下一个列表（末尾删除后回到第一个）。 */
    fun delete(state: MusicQueuesState, id: String): MusicQueuesState {
        val base = sanitize(state)
        if (base.queues.size <= 1) return base
        val index = base.queues.indexOfFirst { it.id == id }
        if (index < 0) return base
        val remaining = base.queues.filterNot { it.id == id }
        val activeId = if (base.activeId == id) remaining[index % remaining.size].id else base.activeId
        return MusicQueuesState(activeId = activeId, queues = remaining)
    }

    /** 把播放器正在播放的队列同步到当前列表；空队列不覆盖已保存列表。 */
    fun syncActive(state: MusicQueuesState, songs: List<QueueSong>, index: Int): MusicQueuesState {
        val base = sanitize(state)
        val active = base.active ?: return base
        val safeSongs = songs.filter { it.uri.isNotBlank() }
        if (safeSongs.isEmpty()) return base
        val safeIndex = index.coerceIn(0, safeSongs.lastIndex)
        if (active.songs == safeSongs && active.currentIndex == safeIndex) return base
        val queues = base.queues.map {
            if (it.id == active.id) it.copy(songs = safeSongs, currentIndex = safeIndex) else it
        }
        return base.copy(queues = queues)
    }
}