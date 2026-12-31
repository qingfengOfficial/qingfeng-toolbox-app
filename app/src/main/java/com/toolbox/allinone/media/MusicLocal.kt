package com.toolbox.allinone.media

/** R99：本机音乐库（music_local_*）纯模型。文案在 [MusicLocalText]，本文件只放规则与数据类。 */
enum class MusicLocalTab(val label: String) {
    SONGS(MusicLocalText.TAB_SONGS),
    ARTISTS(MusicLocalText.TAB_ARTISTS),
    ALBUMS(MusicLocalText.TAB_ALBUMS),
    FOLDERS(MusicLocalText.TAB_FOLDERS),
}

enum class MusicLocalSort(val label: String) {
    ADDED(MusicLocalText.SORT_ADDED),
    TITLE(MusicLocalText.TAB_SONGS),
    ARTIST(MusicLocalText.TAB_ARTISTS),
    ALBUM(MusicLocalText.SORT_ALBUM),
    DURATION(MusicLocalText.INFO_DURATION),
}

data class MusicLocalSettings(
    val autoScan: Boolean = true,
    val scanMediaStore: Boolean = true,
    val minDurationSec: Int = 30,
    val hiddenFolders: List<String> = emptyList(),
    val lastScanAt: Long = 0L,
    val lastScanCount: Int = 0,
    val enrichMatched: Int = 0,
    val enrichMissing: Int = 0,
    val overwriteExisting: Boolean = false,
    val writeTagsAfter: Boolean = false,
)

data class MusicLocalTrackInfo(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val format: String = "",
    val genre: String = "",
    val year: String = "",
    val trackNo: String = "",
    val relativePath: String = "",
    val origin: String = MusicLocalText.ORIGIN_MEDIA,
    val hasLyrics: Boolean = false,
    val lyricsSource: String = "",
    val coverPath: String = "",
    val matchScore: Int = 0,
    val titleReliable: Boolean = true,
    val artistReliable: Boolean = true,
    val albumReliable: Boolean = true,
)

object MusicLocalRules {
    const val MIN_DURATION_OPTIONS = "0,15,30,60"
    const val SCAN_STEP_PAUSE_MS = 80L
    private val LOSSLESS = setOf("flac", "wav", "ape", "alac", "aiff", "dsf", "dff")
    private val AUDIO_EXTS = setOf("mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "ape", "alac", "aiff")
    private val TAG_WRITABLE = setOf("mp3", "flac", "m4a")
    private val CREDIT_WORDS = listOf("作词", "作曲", "编曲", "制作", "lyricist", "composer", "producer")

    fun durationText(durationMs: Long): String {
        val totalSec = (durationMs.coerceAtLeast(0L) + 500L) / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return when {
            hours > 0L -> MusicLocalText.DURATION_HOURS
                .replace("%1\$d", hours.toString())
                .replace("%2\$d", minutes.toString())
            minutes > 0L -> MusicLocalText.DURATION_MINUTES.replace("%1\$d", (minutes + if (seconds >= 30L) 1L else 0L).toString())
            else -> MusicLocalText.SECONDS.replace("%1\$d", seconds.toString())
        }
    }

    fun formatOf(path: String): String =
        path.substringAfterLast('.', "").lowercase().takeIf { it.isNotBlank() } ?: "unknown"

    fun isLossless(format: String): Boolean = format.lowercase() in LOSSLESS

    fun isAudioFile(name: String): Boolean = formatOf(name) in AUDIO_EXTS

    fun canWriteTags(format: String): Boolean = format.lowercase() in TAG_WRITABLE

    fun minDurationOptions(): List<Int> = MIN_DURATION_OPTIONS.split(',').mapNotNull { it.toIntOrNull() }

    fun minDurationLabel(sec: Int): String = when {
        sec <= 0 -> MusicLocalText.MIN_NONE
        sec < 60 -> MusicLocalText.SECONDS.replace("%1\$d", sec.toString())
        else -> MusicLocalText.DURATION_MINUTES.replace("%1\$d", (sec / 60).toString())
    }

    fun normalizeFolder(path: String): String {
        val clean = path.trim().replace('\\', '/').trim('/')
        return if (clean.isBlank()) "" else "$clean/"
    }

    fun isFolderHidden(relativePath: String, hiddenFolders: List<String>): Boolean {
        val path = relativePath.trim().replace('\\', '/')
        if (path.isEmpty()) return false
        return hiddenFolders.any { folder ->
            val f = normalizeFolder(folder)
            f.isNotBlank() && (path == f.trimEnd('/') || path.startsWith(f))
        }
    }

    fun filterTracks(
        tracks: List<MusicLocalTrackInfo>,
        settings: MusicLocalSettings,
        query: String = "",
        sort: MusicLocalSort = MusicLocalSort.ADDED,
    ): List<MusicLocalTrackInfo> {
        val needle = query.trim().lowercase()
        val minMs = settings.minDurationSec.coerceAtLeast(0) * 1000L
        val filtered = tracks.filter { track ->
            track.durationMs >= minMs &&
                !isFolderHidden(track.relativePath, settings.hiddenFolders) &&
                (needle.isEmpty() || listOf(
                    track.title, track.artist, track.album, track.relativePath,
                ).any { it.lowercase().contains(needle) })
        }
        return when (sort) {
            MusicLocalSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
            MusicLocalSort.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
            MusicLocalSort.ALBUM -> filtered.sortedBy { it.album.lowercase() }
            MusicLocalSort.DURATION -> filtered.sortedByDescending { it.durationMs }
            MusicLocalSort.ADDED -> filtered
        }
    }

    fun losslessCount(tracks: List<MusicLocalTrackInfo>): Int =
        tracks.count { isLossless(formatOf(it.relativePath.ifBlank { it.title })) }

    fun completenessScore(track: MusicLocalTrackInfo): Int {
        var score = 0
        if (track.title.isNotBlank() && track.title != MusicLocalText.UNKNOWN_ARTIST) score += 25
        if (track.artist.isNotBlank() && track.artist != MusicLocalText.UNKNOWN_ARTIST) score += 25
        if (track.album.isNotBlank() && track.album != MusicLocalText.UNKNOWN_ALBUM) score += 20
        if (track.coverPath.isNotBlank() || track.matchScore > 0) score += 15
        if (track.hasLyrics) score += 10
        if (track.year.isNotBlank()) score += 5
        return score.coerceIn(0, 100)
    }

    fun needsEnrich(track: MusicLocalTrackInfo): Boolean =
        completenessScore(track) < 80 || !track.titleReliable || !track.artistReliable || !track.albumReliable

    fun enrichStateText(matched: Int, missing: Int, scanned: Boolean = true): String {
        if (!scanned && matched == 0 && missing == 0) return MusicLocalText.ENRICH
        return MusicLocalText.ENRICH_RESULT
            .replace("%1\$d", matched.toString())
            .replace("%2\$d", missing.toString())
    }

    fun enrichingText(done: Int, total: Int): String = MusicLocalText.ENRICHING
        .replace("%1\$d", done.coerceAtLeast(0).toString())
        .replace("%2\$d", total.coerceAtLeast(0).toString())

    fun scannedText(done: Int, total: Int): String = MusicLocalText.SCANNING
        .replace("%1\$d", done.coerceAtLeast(0).toString())
        .replace("%2\$d", total.coerceAtLeast(0).toString())

    fun scanningCoversText(done: Int, total: Int): String = MusicLocalText.SCANNING_COVERS
        .replace("%1\$d", done.coerceAtLeast(0).toString())
        .replace("%2\$d", total.coerceAtLeast(0).toString())

    fun importedText(count: Int): String = MusicLocalText.IMPORTED.replace("%1\$d", count.coerceAtLeast(0).toString())

    fun enrichCountText(count: Int): String = MusicLocalText.ENRICH_COUNT.replace("%1\$d", count.coerceAtLeast(0).toString())

    fun tagsWrittenText(count: Int): String = if (count <= 0) MusicLocalText.TAGS_NONE else MusicLocalText.TAGS_WRITTEN.replace("%1\$d", count.toString())

    fun lastScanText(lastScanAt: Long, count: Int, formatter: (Long) -> String): String? {
        if (lastScanAt <= 0L) return null
        return MusicLocalText.LAST_SCAN
            .replace("%1\$s", formatter(lastScanAt))
            .replace("%2\$d", count.coerceAtLeast(0).toString())
    }

    fun lyricsLabel(track: MusicLocalTrackInfo): String = when {
        !track.hasLyrics -> MusicLocalText.LYRICS_NONE
        track.lyricsSource.isNotBlank() -> track.lyricsSource
        else -> MusicLocalText.LYRICS_EMBEDDED
    }

    fun isCreditLine(text: String): Boolean = CREDIT_WORDS.any { text.lowercase().contains(it) }

    fun clearOnlineMeta(track: MusicLocalTrackInfo): MusicLocalTrackInfo =
        track.copy(album = "", coverPath = "", matchScore = 0, hasLyrics = false, lyricsSource = "")

    fun overwriteDecision(localValue: String, onlineValue: String, overwrite: Boolean): String {
        if (localValue.isNotBlank() && !overwrite) return localValue
        return onlineValue.ifBlank { localValue }
    }
}
