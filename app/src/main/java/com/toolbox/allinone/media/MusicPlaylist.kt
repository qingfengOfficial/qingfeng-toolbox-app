package com.toolbox.allinone.media

import java.util.Locale

/**
 * 歌单管理文案与纯逻辑。
 *
 * 文案语义对齐参考应用 1.1.5 的 music_playlist_* 字符串组；
 * 本文件不依赖 Android / Compose，便于静态核对与单元测试镜像。
 */
object MusicPlaylistText {
    const val ADD_ALL_TO = "全部添加到歌单"
    const val ADD_FAILED = "添加到歌单失败，请重试"
    const val ADD_INVALID = "所选歌曲信息不完整，无法加入歌单"
    const val ADD_MISSING = "歌单不存在或已被删除"
    const val ADD_NONE = "所选歌曲已在歌单中"
    const val ADD_NOTHING = "未选择歌曲"
    const val ADD_SONGS = "添加歌曲"
    const val ADD_TO = "添加到歌单"
    const val CONTAINS_ALL = "已添加"
    const val COPY = "另存为自建歌单"
    const val COVER = "封面"
    const val COVER_AUTO = "跟随歌曲"
    const val CREATE = "新建歌单"
    const val CREATE_WITH_SELECTION = "以所选歌曲创建"
    const val CUSTOM = "自建歌单"
    const val CUSTOM_NONE = "暂无自建歌单"
    const val CUSTOM_ORDER = "自定义顺序"
    const val DESCRIPTION = "简介（选填）"
    const val DISCARD = "放弃"
    const val DISCARD_TITLE = "保存更改？"
    const val EDIT = "编辑歌单"
    const val MANAGE = "整理歌曲"
    const val NAME = "歌单名称"
    const val PICK = "选择歌单"
    const val PICK_SONGS = "勾选要加入的歌曲"
    const val PRESENT = "已在歌单"
    const val REMOVE = "从歌单移除"
    const val SAVE = "保存"
    const val SAVED = "歌单已保存"
    const val SORT_REVERSE = "倒序"
    const val SOURCE_EMPTY = "此处暂无歌曲"
    const val SOURCE_LOCAL = "本地歌曲"
    const val SOURCE_PENDING = "选中的歌曲"

    fun added(count: Int, name: String): String =
        String.format(Locale.ROOT, "已添加 %1\$d 首到「%2\$s」", count, name)

    fun created(name: String): String =
        String.format(Locale.ROOT, "已创建「%1\$s」", name)

    fun defaultName(number: Int): String =
        String.format(Locale.ROOT, "歌单 %1\$d", number)

    fun removed(count: Int): String =
        String.format(Locale.ROOT, "已移除 %1\$d 首", count)
}

/** 歌单编辑草稿：用于新建/编辑弹层的未保存状态。 */
data class MusicPlaylistDraft(
    val playlistId: String? = null,
    val name: String = "",
    val description: String = "",
    val coverUri: String = "",
    val songUris: List<String> = emptyList(),
)

enum class PlaylistAddStatus {
    ADDED,
    NONE_SELECTED,
    ALL_PRESENT,
    INVALID,
    MISSING,
    FAILED,
}

data class PlaylistAddOutcome(
    val status: PlaylistAddStatus,
    val addedCount: Int = 0,
    val message: String = "",
)

/** 歌单管理纯规则：命名、草稿脏检查、歌曲去重增删、排序与复制。 */
object MusicPlaylistRules {
    private const val MAX_DEFAULT_NAME_SCAN = 9_999

    fun isUsableSongUri(uri: String): Boolean {
        val trimmed = uri.trim()
        if (trimmed.isEmpty()) return false
        return trimmed.startsWith("content://") ||
            trimmed.startsWith("file://") ||
            trimmed.startsWith("http://") ||
            trimmed.startsWith("https://")
    }

    fun sanitizeIncoming(incoming: Collection<String>): List<String> =
        incoming.asSequence()
            .map { it.trim() }
            .filter { isUsableSongUri(it) }
            .distinct()
            .toList()

    fun defaultName(existingNames: Collection<String>): String {
        val taken = existingNames.map { it.trim() }.toSet()
        for (n in 1..MAX_DEFAULT_NAME_SCAN) {
            val candidate = MusicPlaylistText.defaultName(n)
            if (candidate !in taken) return candidate
        }
        return MusicPlaylistText.defaultName(MAX_DEFAULT_NAME_SCAN + 1)
    }

    fun draftOf(playlist: LocalPlaylist): MusicPlaylistDraft = MusicPlaylistDraft(
        playlistId = playlist.id,
        name = playlist.name,
        description = playlist.description,
        coverUri = playlist.coverUri,
        songUris = playlist.songUris,
    )

    fun normalizedName(input: String, fallback: String = ""): String {
        val trimmed = input.trim()
        if (trimmed.isNotEmpty()) return trimmed
        return fallback.trim()
    }

    fun isEditDirty(playlist: LocalPlaylist, draft: MusicPlaylistDraft): Boolean {
        val nextName = normalizedName(draft.name, playlist.name)
        return nextName != playlist.name ||
            draft.description.trim() != playlist.description.trim() ||
            draft.coverUri.trim() != playlist.coverUri.trim()
    }

    fun isCreateDirty(initialName: String, draft: MusicPlaylistDraft): Boolean =
        normalizedName(draft.name) != normalizedName(initialName) ||
            draft.description.isNotBlank() ||
            draft.coverUri.isNotBlank()

    fun addSongs(existing: List<String>, incoming: Collection<String>): Pair<List<String>, Int> {
        val merged = existing.toMutableList()
        var added = 0
        sanitizeIncoming(incoming).forEach { uri ->
            if (uri !in merged) {
                merged.add(uri)
                added += 1
            }
        }
        return merged.toList() to added
    }

    fun removeSongs(existing: List<String>, removing: Collection<String>): Pair<List<String>, Int> {
        val targets = removing.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val kept = existing.filterNot { it in targets }
        return kept to (existing.size - kept.size)
    }

    fun reorder(list: List<String>, from: Int, to: Int): List<String> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        val mutable = list.toMutableList()
        val moved = mutable.removeAt(from)
        mutable.add(to, moved)
        return mutable
    }

    fun reverse(list: List<String>): List<String> = list.reversed()

    fun resolveAddOutcome(
        targetExists: Boolean,
        targetName: String,
        selected: Collection<String>,
        existing: List<String>,
    ): PlaylistAddOutcome {
        if (selected.isEmpty()) {
            return PlaylistAddOutcome(PlaylistAddStatus.NONE_SELECTED, message = MusicPlaylistText.ADD_NOTHING)
        }
        if (!targetExists) {
            return PlaylistAddOutcome(PlaylistAddStatus.MISSING, message = MusicPlaylistText.ADD_MISSING)
        }
        val valid = sanitizeIncoming(selected)
        if (valid.isEmpty()) {
            return PlaylistAddOutcome(PlaylistAddStatus.INVALID, message = MusicPlaylistText.ADD_INVALID)
        }
        val (_, added) = addSongs(existing, valid)
        if (added == 0) {
            return PlaylistAddOutcome(PlaylistAddStatus.ALL_PRESENT, message = MusicPlaylistText.ADD_NONE)
        }
        return PlaylistAddOutcome(
            status = PlaylistAddStatus.ADDED,
            addedCount = added,
            message = MusicPlaylistText.added(added, targetName.trim().ifBlank { MusicPlaylistText.CUSTOM }),
        )
    }

    fun failedOutcome(): PlaylistAddOutcome =
        PlaylistAddOutcome(PlaylistAddStatus.FAILED, message = MusicPlaylistText.ADD_FAILED)
}