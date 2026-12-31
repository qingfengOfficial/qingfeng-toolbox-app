package com.toolbox.allinone.media.onlinecinema

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** Last-watched episode and position for one film; persisted so library cards survive restarts. */
data class CinemaWatchProgress(
    val filmId: String,
    val filmIdentifier: String,
    val title: String,
    val sourceKind: String = "cms",
    val lineIndex: Int = 0,
    val lineName: String = "",
    val episodeIndex: Int = 0,
    val episodeNumber: Int = 1,
    val episodeTitle: String = "",
    val episodeLabel: String = "",
    val episodeCount: Int = 1,
    val episodeUrl: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = 0L,
    /** Episode numbers already finished (≥95%), merged across saves so the drawer can mark 已看. */
    val watchedEpisodeNumbers: List<Int> = emptyList(),
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isCompleted: Boolean
        get() = durationMs > 0L && positionMs >= durationMs * 95L / 100L

    val progressPercent: Int
        get() = if (isCompleted) 100 else (progressFraction * 100f).roundToInt().coerceIn(0, 99)

    val displayEpisodeLabel: String
        get() = episodeLabel.trim().ifBlank {
            if (episodeCount > 1) "第${episodeNumber.coerceAtLeast(1)}集" else "正片"
        }

    val badgeLabel: String
        get() = when {
            episodeCount > 1 -> if (isCompleted && episodeIndex >= episodeCount - 1) "已看完" else "看到 ${displayEpisodeLabel}"
            isCompleted -> "已看完"
            progressPercent > 0 -> "已看 ${progressPercent}%"
            else -> "正片"
        }
}

/** Recently opened IPTV channel; survives restarts and powers the live history cards. */
data class CinemaLiveHistory(
    val channelId: String,
    val name: String,
    val url: String,
    val backupUrls: List<String> = emptyList(),
    val group: String = "",
    val logo: String = "",
    val tvgId: String = "",
    val watchedAt: Long = 0L,
)

/** Resolved position of the watched episode inside a film's current (possibly refreshed) line tree. */
data class CinemaWatchTarget(
    val lineIndex: Int,
    val episodeIndex: Int,
)

/** Finds the watch record for [film], matching by identifier first and title/source as a fallback. */
fun watchForFilm(film: CinemaFilm, watchByFilm: Map<String, CinemaWatchProgress>): CinemaWatchProgress? {
    if (watchByFilm.isEmpty()) return null
    watchByFilm[film.identifier]?.let { return it }
    return watchByFilm.values.firstOrNull { it.filmIdentifier == film.identifier }
        ?: watchByFilm.values.firstOrNull { it.title == film.title && it.sourceKind == film.sourceKind }
}

/**
 * Maps a saved watch record onto the film's latest line tree: same episode URL first, then same
 * line name + episode number, then the saved line/episode indices clamped to the current tree.
 */
fun resolveWatchTarget(film: CinemaFilm, watch: CinemaWatchProgress?): CinemaWatchTarget? {
    if (watch == null || !film.isCmsSource) return null
    val lines = film.cmsDisplayLines
    if (lines.isEmpty()) return null
    for (lineIndex in lines.indices) {
        val episodes = lines[lineIndex].episodes
        for (episodeIndex in episodes.indices) {
            if (episodes[episodeIndex].url == watch.episodeUrl) return CinemaWatchTarget(lineIndex, episodeIndex)
        }
    }
    val lineCandidates = buildList {
        val byName = lines.indexOfFirst { it.name == watch.lineName }
        if (byName >= 0) add(byName)
        val saved = watch.lineIndex.coerceIn(0, lines.lastIndex)
        if (saved !in this) add(saved)
    }
    for (lineIndex in lineCandidates) {
        val episodes = lines[lineIndex].episodes
        val byNumber = episodes.indexOfFirst { it.index == watch.episodeNumber }
        if (byNumber >= 0) return CinemaWatchTarget(lineIndex, byNumber)
    }
    val savedLine = watch.lineIndex.coerceIn(0, lines.lastIndex)
    val episodes = lines[savedLine].episodes
    if (episodes.isEmpty()) return null
    return CinemaWatchTarget(savedLine, watch.episodeIndex.coerceIn(0, episodes.lastIndex))
}

/** Watched films present in [films], newest first, deduped by identifier (max 6 for the rail). */
fun continueWatchingFilms(
    films: List<CinemaFilm>,
    watchByFilm: Map<String, CinemaWatchProgress>,
): List<CinemaFilm> {
    if (films.isEmpty() || watchByFilm.isEmpty()) return emptyList()
    val seen = mutableSetOf<String>()
    return films.mapNotNull { film ->
        if (film.sourceKind == "live") null else watchForFilm(film, watchByFilm)?.let { watch -> film to watch }
    }
        .filter { (film, _) -> seen.add(film.identifier) }
        .sortedByDescending { it.second.updatedAt }
        .map { it.first }
        .take(6)
}

/**
 * Cross-channel continue-watching list: uses the live library object when the film is currently
 * loaded, otherwise the persisted film snapshot so the default archive channel can show CMS and
 * public-domain watch progress even before/without loading that interface.
 */
fun continueWatchingAll(
    watchByFilm: Map<String, CinemaWatchProgress>,
    snapshots: Map<String, CinemaFilm> = emptyMap(),
    preferredFilms: List<CinemaFilm> = emptyList(),
): List<CinemaFilm> {
    if (watchByFilm.isEmpty()) return emptyList()
    val preferred = preferredFilms.associateBy { it.identifier }
    val seen = mutableSetOf<String>()
    return watchByFilm.values
        .asSequence()
        .filter { it.sourceKind != "live" && it.filmIdentifier.isNotBlank() }
        .sortedByDescending { it.updatedAt }
        .mapNotNull { watch ->
            if (!seen.add(watch.filmIdentifier)) return@mapNotNull null
            preferred[watch.filmIdentifier]
                ?: snapshots[watch.filmIdentifier]
                ?: watchToFilmSnapshot(watch)
        }
        .take(6)
        .toList()
}

/** Rebuilds a minimal playable [CinemaFilm] from a watch record when no full snapshot exists (old v54 data). */
fun watchToFilmSnapshot(watch: CinemaWatchProgress): CinemaFilm? {
    if (watch.sourceKind == "live") return null
    val identifier = watch.filmIdentifier.trim()
    val title = watch.title.trim()
    if (identifier.isBlank() || title.isBlank()) return null
    val playUrl = watch.episodeUrl.trim().takeIf(OnlineCinemaRepository::isHttpUrl)
    if (watch.sourceKind != "cms") {
        return CinemaFilm(
            id = watch.filmId.trim().ifBlank { "archive:$identifier" },
            identifier = identifier,
            title = title,
            sourceKind = watch.sourceKind.trim().ifBlank { "archive" },
            playUrls = listOfNotNull(playUrl),
        )
    }
    if (playUrl == null) return null
    val fallbackEpisode = CinemaCmsEpisode(
        index = watch.episodeNumber.coerceAtLeast(1),
        title = watch.episodeLabel.trim().take(80).ifBlank { "正片" },
        url = playUrl,
    )
    return CinemaFilm(
        id = watch.filmId.trim().ifBlank { identifier },
        identifier = identifier,
        title = title,
        sourceKind = "cms",
        playUrls = listOf(playUrl),
        cmsLines = listOf(
            CinemaCmsLine(
                name = watch.lineName.trim().take(24).ifBlank { "线路 1" },
                episodes = listOf(fallbackEpisode),
            )
        ),
    )
}

/** Persistent watch history, film snapshots and live-channel history stored on this device only. */
class CinemaWatchStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<CinemaWatchProgress> = runCatching {
        val array = JSONArray(prefs.getString(KEY_PROGRESS, "[]") ?: "[]")
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                sanitize(readItem(item))?.let { add(it) }
            }
        }.sortedByDescending { it.updatedAt }.take(MAX_PROGRESS)
    }.getOrDefault(emptyList())

    fun byFilm(): Map<String, CinemaWatchProgress> = all().associateBy { it.filmIdentifier }

    fun find(filmIdentifier: String): CinemaWatchProgress? =
        all().firstOrNull { it.filmIdentifier == filmIdentifier }

    @Synchronized
    fun save(progress: CinemaWatchProgress) {
        val clean = sanitize(progress) ?: return
        val current = all()
        val existing = current.firstOrNull { it.filmIdentifier == clean.filmIdentifier }
        val mergedWatched = (
            existing?.watchedEpisodeNumbers.orEmpty() +
                clean.watchedEpisodeNumbers +
                if (clean.isCompleted) listOf(clean.episodeNumber) else emptyList()
            )
            .filter { it > 0 }
            .distinct()
            .sorted()
            .takeLast(MAX_WATCHED_EPISODES)
        val merged = clean.copy(watchedEpisodeNumbers = mergedWatched)
        persistProgress(listOf(merged) + current.filterNot { it.filmIdentifier == clean.filmIdentifier })
    }

    /** Removes one film's progress record and its cached film snapshot. */
    @Synchronized
    fun remove(filmIdentifier: String) {
        val key = filmIdentifier.trim()
        if (key.isBlank()) return
        persistProgress(all().filterNot { it.filmIdentifier == key })
        persistSnapshots(readSnapshots().filterNot { it.identifier == key })
    }

    /** Clears all film/CMS/public watch progress and cached film snapshots; live history is separate. */
    @Synchronized
    fun clearWatchHistory() {
        prefs.edit().remove(KEY_PROGRESS).remove(KEY_SNAPSHOTS).apply()
    }

    /** Saves a compact film snapshot so continue-watching works outside the film's own channel. */
    @Synchronized
    fun rememberFilm(film: CinemaFilm) {
        val clean = sanitizeFilm(film) ?: return
        val current = readSnapshots().filterNot { it.identifier == clean.identifier }
        persistSnapshots(listOf(clean) + current)
    }

    @Synchronized
    fun snapshots(): Map<String, CinemaFilm> = readSnapshots().associateBy { it.identifier }

    @Synchronized
    fun liveHistory(): List<CinemaLiveHistory> = runCatching {
        val array = JSONArray(prefs.getString(KEY_LIVE, "[]") ?: "[]")
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                sanitizeLive(readLive(item))?.let { add(it) }
            }
        }.sortedByDescending { it.watchedAt }.take(MAX_LIVE)
    }.getOrDefault(emptyList())

    @Synchronized
    fun recordLive(channel: IptvChannel) {
        val clean = sanitizeLive(
            CinemaLiveHistory(
                channelId = channel.id.trim().take(120),
                name = channel.name.trim().take(120),
                url = channel.url.trim().take(2048),
                backupUrls = channel.backupUrls.map { it.trim() }.filter(OnlineCinemaRepository::isHttpUrl).distinct().take(5),
                group = channel.group.trim().take(60),
                logo = channel.logo.trim().take(2048),
                tvgId = channel.tvgId.trim().take(120),
                watchedAt = System.currentTimeMillis(),
            )
        ) ?: return
        persistLive(listOf(clean) + liveHistory().filterNot { it.channelId == clean.channelId })
    }

    @Synchronized
    fun removeLive(channelId: String) {
        val key = channelId.trim()
        if (key.isBlank()) return
        persistLive(liveHistory().filterNot { it.channelId == key })
    }

    @Synchronized
    fun clearLiveHistory() {
        prefs.edit().remove(KEY_LIVE).apply()
    }

    private fun persistProgress(items: List<CinemaWatchProgress>) {
        val array = JSONArray()
        items.take(MAX_PROGRESS).forEach { item ->
            val watched = JSONArray()
            item.watchedEpisodeNumbers.take(MAX_WATCHED_EPISODES).forEach { watched.put(it) }
            array.put(
                JSONObject()
                    .put("filmId", item.filmId)
                    .put("filmIdentifier", item.filmIdentifier)
                    .put("title", item.title)
                    .put("sourceKind", item.sourceKind)
                    .put("lineIndex", item.lineIndex)
                    .put("lineName", item.lineName)
                    .put("episodeIndex", item.episodeIndex)
                    .put("episodeNumber", item.episodeNumber)
                    .put("episodeTitle", item.episodeTitle)
                    .put("episodeLabel", item.episodeLabel)
                    .put("episodeCount", item.episodeCount)
                    .put("episodeUrl", item.episodeUrl)
                    .put("positionMs", item.positionMs)
                    .put("durationMs", item.durationMs)
                    .put("updatedAt", item.updatedAt)
                    .put("watchedEpisodeNumbers", watched)
            )
        }
        prefs.edit().putString(KEY_PROGRESS, array.toString()).apply()
    }

    private fun persistLive(items: List<CinemaLiveHistory>) {
        val array = JSONArray()
        items.take(MAX_LIVE).forEach { item ->
            array.put(
                JSONObject()
                    .put("channelId", item.channelId)
                    .put("name", item.name)
                    .put("url", item.url)
                    .put("backupUrls", JSONArray(item.backupUrls.take(5)))
                    .put("group", item.group)
                    .put("logo", item.logo)
                    .put("tvgId", item.tvgId)
                    .put("watchedAt", item.watchedAt)
            )
        }
        prefs.edit().putString(KEY_LIVE, array.toString()).apply()
    }

    private fun readSnapshots(): List<CinemaFilm> = runCatching {
        val array = JSONArray(prefs.getString(KEY_SNAPSHOTS, "[]") ?: "[]")
        buildList {
            for (index in 0 until minOf(array.length(), MAX_SNAPSHOTS)) {
                val item = array.optJSONObject(index) ?: continue
                readFilmSnapshot(item)?.let { add(it) }
            }
        }
    }.getOrDefault(emptyList())

    private fun persistSnapshots(films: List<CinemaFilm>) {
        val array = JSONArray()
        var budget = MAX_SNAPSHOT_CHARS
        films.take(MAX_SNAPSHOTS).forEach { film ->
            val json = filmSnapshotJson(film) ?: return@forEach
            val size = json.toString().length
            if (array.length() > 0 && size > budget) return@forEach
            array.put(json)
            budget -= size
        }
        prefs.edit().putString(KEY_SNAPSHOTS, array.toString()).apply()
    }

    private fun readItem(item: JSONObject): CinemaWatchProgress {
        val watchedArray = item.optJSONArray("watchedEpisodeNumbers") ?: JSONArray()
        val watched = buildList {
            for (index in 0 until minOf(watchedArray.length(), MAX_WATCHED_EPISODES)) {
                val number = watchedArray.optInt(index, 0)
                if (number > 0) add(number)
            }
        }
        return CinemaWatchProgress(
            filmId = item.optString("filmId"),
            filmIdentifier = item.optString("filmIdentifier"),
            title = item.optString("title"),
            sourceKind = item.optString("sourceKind", "cms"),
            lineIndex = item.optInt("lineIndex", 0),
            lineName = item.optString("lineName"),
            episodeIndex = item.optInt("episodeIndex", 0),
            episodeNumber = item.optInt("episodeNumber", 1),
            episodeTitle = item.optString("episodeTitle"),
            episodeLabel = item.optString("episodeLabel"),
            episodeCount = item.optInt("episodeCount", 1),
            episodeUrl = item.optString("episodeUrl"),
            positionMs = item.optLong("positionMs", 0L),
            durationMs = item.optLong("durationMs", 0L),
            updatedAt = item.optLong("updatedAt", 0L),
            watchedEpisodeNumbers = watched,
        )
    }

    private fun readLive(item: JSONObject): CinemaLiveHistory {
        val backups = item.optJSONArray("backupUrls") ?: JSONArray()
        return CinemaLiveHistory(
            channelId = item.optString("channelId"),
            name = item.optString("name"),
            url = item.optString("url"),
            backupUrls = buildList {
                for (index in 0 until minOf(backups.length(), 5)) {
                    val url = backups.optString(index).trim()
                    if (OnlineCinemaRepository.isHttpUrl(url)) add(url.take(2048))
                }
            },
            group = item.optString("group"),
            logo = item.optString("logo"),
            tvgId = item.optString("tvgId"),
            watchedAt = item.optLong("watchedAt", 0L),
        )
    }

    private fun sanitize(input: CinemaWatchProgress): CinemaWatchProgress? {
        val identifier = input.filmIdentifier.trim().take(200)
        val title = input.title.trim().take(180)
        val url = input.episodeUrl.trim().take(2048)
        if (identifier.isBlank() || title.isBlank() || !OnlineCinemaRepository.isHttpUrl(url)) return null
        return input.copy(
            filmId = input.filmId.trim().take(200),
            filmIdentifier = identifier,
            title = title,
            sourceKind = input.sourceKind.trim().take(16).ifBlank { "cms" },
            lineIndex = input.lineIndex.coerceAtLeast(0),
            lineName = input.lineName.trim().take(24),
            episodeIndex = input.episodeIndex.coerceAtLeast(0),
            episodeNumber = input.episodeNumber.coerceAtLeast(1),
            episodeTitle = input.episodeTitle.trim().take(80),
            episodeLabel = input.episodeLabel.trim().take(24),
            episodeCount = input.episodeCount.coerceAtLeast(0),
            episodeUrl = url,
            positionMs = input.positionMs.coerceAtLeast(0L),
            durationMs = input.durationMs.coerceAtLeast(0L),
            updatedAt = input.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
            watchedEpisodeNumbers = input.watchedEpisodeNumbers
                .filter { it > 0 }
                .distinct()
                .sorted()
                .takeLast(MAX_WATCHED_EPISODES),
        )
    }

    private fun sanitizeLive(input: CinemaLiveHistory): CinemaLiveHistory? {
        val id = input.channelId.trim().take(120)
        val name = input.name.trim().take(120)
        val url = input.url.trim().take(2048)
        if (id.isBlank() || name.isBlank() || !OnlineCinemaRepository.isHttpUrl(url)) return null
        return input.copy(
            channelId = id,
            name = name,
            url = url,
            backupUrls = input.backupUrls.map { it.trim() }.filter(OnlineCinemaRepository::isHttpUrl).distinct().take(5).map { it.take(2048) },
            group = input.group.trim().take(60),
            logo = input.logo.trim().takeIf(OnlineCinemaRepository::isHttpUrl).orEmpty().take(2048),
            tvgId = input.tvgId.trim().take(120),
            watchedAt = input.watchedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )
    }

    private fun sanitizeFilm(film: CinemaFilm): CinemaFilm? {
        val identifier = film.identifier.trim().take(200)
        val title = film.title.trim().take(180)
        if (identifier.isBlank() || title.isBlank()) return null
        val kind = film.sourceKind.trim().take(16).ifBlank { "archive" }
        if (kind != "cms" && kind != "archive") return null
        val playUrls = film.playUrls.map { it.trim() }.filter(OnlineCinemaRepository::isHttpUrl).distinct().take(6).map { it.take(2048) }
        val lines = film.cmsLines.take(6).mapIndexedNotNull { lineIndex, line ->
            val episodes = line.episodes.mapIndexedNotNull { episodeIndex, episode ->
                val url = episode.url.trim()
                if (!OnlineCinemaRepository.isHttpUrl(url)) return@mapIndexedNotNull null
                CinemaCmsEpisode(
                    index = episode.index.coerceAtLeast(1),
                    title = episode.title.trim().take(80).ifBlank { "第${episodeIndex + 1}集" },
                    url = url.take(2048),
                )
            }.take(MAX_SNAPSHOT_EPISODES)
            if (episodes.isEmpty()) null else CinemaCmsLine(
                name = line.name.trim().take(24).ifBlank { "线路 ${lineIndex + 1}" },
                episodes = episodes,
            )
        }
        if (kind == "cms" && lines.isEmpty() && playUrls.isEmpty()) return null
        return CinemaFilm(
            id = film.id.trim().take(200).ifBlank { identifier },
            identifier = identifier,
            title = title,
            description = film.description.trim().take(1400),
            year = film.year.trim().take(4),
            poster = film.poster.trim().take(2048),
            licenseUrl = film.licenseUrl.trim().take(2048),
            provider = film.provider.trim().take(80).ifBlank { if (kind == "cms") "内置·CMS" else "Internet Archive" },
            sourceKind = kind,
            playUrls = playUrls,
            cmsLines = lines,
        )
    }

    private fun filmSnapshotJson(film: CinemaFilm): JSONObject? {
        val clean = sanitizeFilm(film) ?: return null
        val lines = JSONArray()
        clean.cmsLines.forEach { line ->
            val episodes = JSONArray()
            line.episodes.forEach { episode ->
                episodes.put(
                    JSONObject()
                        .put("index", episode.index)
                        .put("title", episode.title)
                        .put("url", episode.url)
                )
            }
            lines.put(JSONObject().put("name", line.name).put("episodes", episodes))
        }
        return JSONObject()
            .put("id", clean.id)
            .put("identifier", clean.identifier)
            .put("title", clean.title)
            .put("description", clean.description)
            .put("year", clean.year)
            .put("poster", clean.poster)
            .put("licenseUrl", clean.licenseUrl)
            .put("provider", clean.provider)
            .put("sourceKind", clean.sourceKind)
            .put("playUrls", JSONArray(clean.playUrls))
            .put("cmsLines", lines)
    }

    private fun readFilmSnapshot(item: JSONObject): CinemaFilm? {
        val lines = item.optJSONArray("cmsLines") ?: JSONArray()
        val cmsLines = buildList {
            for (lineIndex in 0 until minOf(lines.length(), 6)) {
                val line = lines.optJSONObject(lineIndex) ?: continue
                val rawEpisodes = line.optJSONArray("episodes") ?: continue
                val episodes = buildList {
                    for (episodeIndex in 0 until minOf(rawEpisodes.length(), MAX_SNAPSHOT_EPISODES)) {
                        val episode = rawEpisodes.optJSONObject(episodeIndex) ?: continue
                        val url = episode.optString("url").trim()
                        if (!OnlineCinemaRepository.isHttpUrl(url)) continue
                        add(
                            CinemaCmsEpisode(
                                index = episode.optInt("index", episodeIndex + 1).coerceAtLeast(1),
                                title = episode.optString("title").trim().take(80).ifBlank { "第${episodeIndex + 1}集" },
                                url = url.take(2048),
                            )
                        )
                    }
                }
                if (episodes.isNotEmpty()) {
                    add(
                        CinemaCmsLine(
                            name = line.optString("name").trim().take(24).ifBlank { "线路 ${lineIndex + 1}" },
                            episodes = episodes,
                        )
                    )
                }
            }
        }
        val playUrlsArray = item.optJSONArray("playUrls") ?: JSONArray()
        val playUrls = buildList {
            for (index in 0 until minOf(playUrlsArray.length(), 6)) {
                val url = playUrlsArray.optString(index).trim()
                if (OnlineCinemaRepository.isHttpUrl(url)) add(url.take(2048))
            }
        }
        return sanitizeFilm(
            CinemaFilm(
                id = item.optString("id"),
                identifier = item.optString("identifier"),
                title = item.optString("title"),
                description = item.optString("description"),
                year = item.optString("year"),
                poster = item.optString("poster"),
                licenseUrl = item.optString("licenseUrl"),
                provider = item.optString("provider"),
                sourceKind = item.optString("sourceKind", "archive"),
                playUrls = playUrls,
                cmsLines = cmsLines,
            )
        )
    }

    private companion object {
        const val PREFS = "qf_cinema_watch_v1"
        const val KEY_PROGRESS = "film_progress"
        const val KEY_SNAPSHOTS = "film_snapshots"
        const val KEY_LIVE = "live_history"
        const val MAX_PROGRESS = 120
        const val MAX_WATCHED_EPISODES = 500
        const val MAX_SNAPSHOTS = 40
        const val MAX_SNAPSHOT_EPISODES = 500
        const val MAX_SNAPSHOT_CHARS = 700_000
        const val MAX_LIVE = 12
    }
}
