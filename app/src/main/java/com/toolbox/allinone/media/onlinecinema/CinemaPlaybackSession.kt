package com.toolbox.allinone.media.onlinecinema

/**
 * One playable episode selection inside the cinema player: the primary URL for the chosen
 * line/episode plus same-episode fallback URLs from the other CMS lines (max 5).
 */
data class CinemaPlayerSource(
    val urls: List<String>,
    val lineLabels: List<String>,
    val activeLineIndex: Int,
    val episodeIndex: Int,
)

/**
 * In-memory playback catalogue passed from the film detail sheet to the player. Keeping the tree
 * here avoids stuffing up to 6 × 500 episode URLs into a navigation route; if the process dies
 * the player simply falls back to the flat URL payload and hides the episode drawer.
 */
data class CinemaPlaybackSession(
    val filmId: String,
    val filmTitle: String,
    val lines: List<CinemaCmsLine>,
    val activeLineIndex: Int,
    val episodeIndex: Int,
    val filmIdentifier: String = filmId,
    val resumePositionMs: Long = 0L,
) {
    val activeLine: CinemaCmsLine?
        get() = lines.getOrNull(activeLineIndex.coerceIn(0, (lines.size - 1).coerceAtLeast(0)))

    val activeEpisode: CinemaCmsEpisode?
        get() = activeLine?.episodes?.getOrNull(episodeIndex.coerceIn(0, (activeLine?.episodes?.lastIndex ?: 0).coerceAtLeast(0)))

    val canPick: Boolean
        get() = lines.size > 1 || lines.any { it.episodes.size > 1 }

    fun sourceFor(lineIndex: Int = activeLineIndex, episodeIndex: Int = this.episodeIndex): CinemaPlayerSource? =
        buildCinemaPlayerSource(lines, lineIndex, episodeIndex)
}

fun buildCinemaPlaybackSession(
    filmId: String,
    filmTitle: String,
    lines: List<CinemaCmsLine>,
    activeLineIndex: Int,
    episodeIndex: Int,
    filmIdentifier: String = filmId,
    resumePositionMs: Long = 0L,
): CinemaPlaybackSession? {
    val indexedLines = lines.take(6).mapIndexedNotNull { lineIndex, line ->
        val episodes = line.episodes
            .filter { OnlineCinemaRepository.isHttpUrl(it.url) }
            .take(500)
        if (episodes.isEmpty()) null else lineIndex to CinemaCmsLine(
            name = line.name.ifBlank { "线路 ${lineIndex + 1}" }.take(24),
            episodes = episodes,
        )
    }
    if (indexedLines.isEmpty()) return null
    // Keep the caller's line identity even if an earlier line was dropped for having no valid URL.
    val activePair = indexedLines.firstOrNull { it.first == activeLineIndex } ?: indexedLines.first()
    val resolvedLineIndex = indexedLines.indexOfFirst { it.first == activePair.first }
    val resolvedEpisodeIndex = episodeIndex.coerceIn(0, activePair.second.episodes.lastIndex)
    val cleanLines = indexedLines.map { it.second }
    return CinemaPlaybackSession(
        filmId = filmId,
        filmTitle = filmTitle,
        lines = cleanLines,
        activeLineIndex = resolvedLineIndex,
        episodeIndex = resolvedEpisodeIndex,
        filmIdentifier = filmIdentifier.ifBlank { filmId },
        resumePositionMs = resumePositionMs.coerceAtLeast(0L),
    )
}

/**
 * Builds the player URL list for one episode: chosen line first, then the other lines' same
 * episode (match by CMS episode index first, then by position), filtered to http/https, deduped
 * and capped at [OnlineCinemaRepository.MAX_CHANNEL_LINES].
 */
fun buildCinemaPlayerSource(
    lines: List<CinemaCmsLine>,
    lineIndex: Int,
    episodeIndex: Int,
): CinemaPlayerSource? {
    val usableLines = lines.take(6).mapIndexedNotNull { index, line ->
        val episodes = line.episodes.filter { OnlineCinemaRepository.isHttpUrl(it.url) }.take(500)
        if (episodes.isEmpty()) null else index to CinemaCmsLine(
            name = line.name.ifBlank { "线路 ${index + 1}" }.take(24),
            episodes = episodes,
        )
    }
    if (usableLines.isEmpty()) return null
    val activePair = usableLines.firstOrNull { it.first == lineIndex } ?:
        usableLines.firstOrNull { it.first == lineIndex.coerceIn(0, 5) } ?: usableLines.first()
    val activeLine = activePair.second
    val activePosition = episodeIndex.coerceIn(0, activeLine.episodes.lastIndex)
    val target = activeLine.episodes[activePosition]
    val urls = mutableListOf<String>()
    val labels = mutableListOf<String>()
    fun add(url: String?, label: String) {
        val clean = url?.takeIf(OnlineCinemaRepository::isHttpUrl) ?: return
        if (urls.size >= OnlineCinemaRepository.MAX_CHANNEL_LINES || urls.contains(clean)) return
        urls += clean
        labels += label.ifBlank { "线路 ${urls.size}" }
    }
    add(target.url, activeLine.name)
    usableLines.forEach { (originalIndex, line) ->
        if (originalIndex == activePair.first) return@forEach
        val sameEpisode = line.episodes.firstOrNull { it.index == target.index }?.url
            ?: line.episodes.getOrNull(activePosition)?.url
        add(sameEpisode, line.name.ifBlank { "线路 ${originalIndex + 1}" })
    }
    if (urls.isEmpty()) return null
    return CinemaPlayerSource(
        urls = urls,
        lineLabels = labels,
        activeLineIndex = activeLineIndexFor(usableLines, activePair.first),
        episodeIndex = activePosition,
    )
}

private fun activeLineIndexFor(usableLines: List<Pair<Int, CinemaCmsLine>>, originalIndex: Int): Int =
    usableLines.indexOfFirst { it.first == originalIndex }.takeIf { it >= 0 } ?: 0

/** Short label shared by the drawer grid: 正片 for a single-episode film, otherwise 第N集 or short title. */
fun cinemaEpisodeShortLabel(episode: CinemaCmsEpisode, position: Int, episodeCount: Int): String {
    val title = episode.title.trim()
    if (episodeCount <= 1) return "正片"
    if (title.isNotBlank() && title != "正片" && title.length <= 6) return title
    val number = episode.index.takeIf { it > 0 } ?: (position + 1)
    return "第${number}集"
}

/** Player title: film name plus episode label, omitting 正片 so single-episode titles stay clean. */
fun cinemaPlayerTitleFor(filmTitle: String, episode: CinemaCmsEpisode?, position: Int, episodeCount: Int): String {
    if (episode == null) return filmTitle
    val label = cinemaEpisodeShortLabel(episode, position, episodeCount)
    return if (label.isNotBlank() && label != "正片") "$filmTitle · $label" else filmTitle
}

/** Bounded in-memory registry of playback catalogues, keyed by a short opaque token. */
object CinemaPlaybackSessionStore {
    private const val MAX_SESSIONS = 12
    private val sessions = LinkedHashMap<String, CinemaPlaybackSession>()
    private var sequence = 0

    @Synchronized
    fun put(session: CinemaPlaybackSession): String {
        sequence += 1
        val key = "c$sequence"
        sessions[key] = session
        while (sessions.size > MAX_SESSIONS) {
            val oldest = sessions.keys.firstOrNull() ?: break
            sessions.remove(oldest)
        }
        return key
    }

    @Synchronized
    fun get(key: String): CinemaPlaybackSession? = sessions[key]?.takeIf { key.isNotBlank() }
}