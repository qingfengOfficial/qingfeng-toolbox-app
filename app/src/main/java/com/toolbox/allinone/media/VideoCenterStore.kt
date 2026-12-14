package com.toolbox.allinone.media

import android.content.Context
import com.toolbox.allinone.security.SecureVaultStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistence/repository boundary for the video center.
 * Kept separate from Compose rendering so JSON parsing, migration, and progress writes can
 * be maintained and tested independently of the cinema UI.
 */
internal object VideoCenterStore {
    data class SourceStatus(
        val sourceId: String,
        val ok: Boolean,
        val message: String = "",
        val checkedAt: Long = 0L,
        val itemCount: Int = 0,
        val latencyMs: Int = 0,
        val failureStreak: Int = 0,
        val cooldownUntil: Long = 0L,
    )

    private const val PREFS = "qf_video_center_v1"
    private const val SOURCES = "video_sources"
    private const val RECENTS = "video_recents"
    private const val LOCAL_LIBRARY = "video_local_library"
    private const val LOCAL_LIBRARY_MIGRATED = "video_local_library_migrated"
    private const val FAVORITES = "video_favorites"
    private const val SERVERS = "video_servers"
    private const val SOURCE_STATUS = "video_source_status"
    private const val IMPORT_ROLLBACK = "video_import_rollback"
    private const val POSTER_DENSITY = "video_poster_density"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun posterDensity(context: Context): String = normalizePosterDensity(prefs(context).getString(POSTER_DENSITY, "标准").orEmpty())

    fun setPosterDensity(context: Context, density: String) {
        prefs(context).edit().putString(POSTER_DENSITY, normalizePosterDensity(density)).apply()
    }

    fun sources(context: Context): List<VideoApiSource> {
        val raw = prefs(context).getString(SOURCES, "[]").orEmpty()
        val parsed = parseSources(context, raw)
        val containsLegacyHeaders = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).any { index ->
                val item = array.optJSONObject(index)
                val header = item?.optString("headersJson", "{}").orEmpty()
                header.isNotBlank() && header != "{}"
            }
        }.getOrDefault(false)
        val containsLegacyEndpoints = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).any { index ->
                val item = array.optJSONObject(index)
                val endpoint = item?.optString("endpoint").orEmpty()
                endpoint.isNotBlank() && endpoint != sanitizeVideoUrl(endpoint)
            }
        }.getOrDefault(false)
        if (containsLegacyHeaders || containsLegacyEndpoints) saveSources(context, parsed)
        return parsed
    }

    fun parseSources(context: Context, raw: String, loadSecureHeaders: Boolean = true): List<VideoApiSource> {
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    val legacyHeaders = item.optString("headersJson", "{}")
                    if (loadSecureHeaders && legacyHeaders.isNotBlank() && legacyHeaders != "{}") {
                        // Migrate legacy plaintext request headers into AndroidKeyStore-backed encrypted storage.
                        runCatching { SecureVaultStore.put(context, "video_source_headers_$id", legacyHeaders) }
                    }
                    val secureHeaders = if (loadSecureHeaders) SecureVaultStore.get(context, "video_source_headers_$id") else null
                    val rawEndpoint = item.optString("endpoint")
                    val secureEndpoint = if (loadSecureHeaders) SecureVaultStore.get(context, "video_source_endpoint_$id") else null
                    if (loadSecureHeaders && secureEndpoint.isNullOrBlank() && rawEndpoint.isNotBlank()) {
                        runCatching { SecureVaultStore.put(context, "video_source_endpoint_$id", rawEndpoint) }
                    }
                    add(
                        VideoApiSource(
                            id = id,
                            name = item.optString("name"),
                            kind = item.optString("kind", "JSON").uppercase(),
                            endpoint = if (loadSecureHeaders) secureEndpoint?.takeIf { it.isNotBlank() } ?: rawEndpoint else rawEndpoint,
                            method = item.optString("method", "GET").uppercase(),
                            listPath = item.optString("listPath", "data.list"),
                            titlePath = item.optString("titlePath", "title"),
                            urlPath = item.optString("urlPath", "url"),
                            coverPath = item.optString("coverPath", "cover"),
                            descriptionPath = item.optString("descriptionPath", "description"),
                            keywordParam = item.optString("keywordParam", "q"),
                            pageParam = item.optString("pageParam", "page"),
                            headersJson = secureHeaders ?: legacyHeaders.ifBlank { "{}" },
                            postBodyTemplate = item.optString("postBodyTemplate", "{\"keyword\": {keywordJson}, \"page\": {page}}"),
                            htmlItemSelector = item.optString("htmlItemSelector", ""),
                            htmlTitleSelector = item.optString("htmlTitleSelector", "a"),
                            htmlLinkSelector = item.optString("htmlLinkSelector", "a"),
                            htmlCoverSelector = item.optString("htmlCoverSelector", "img"),
                            htmlDescriptionSelector = item.optString("htmlDescriptionSelector", ""),
                            htmlEpisodeSelector = item.optString("htmlEpisodeSelector", ""),
                        )
                    )
                }
            }.filter {
                it.id.length <= 128 && it.name.isNotBlank() && it.name.length <= 120 &&
                    isHttpUrl(it.endpoint) && it.endpoint.length <= 2048 &&
                    (it.kind == "JSON" || it.kind == "CMS" || it.kind == "HTML") &&
                    (it.method == "GET" || it.method == "POST") &&
                    (it.kind == "CMS" || it.kind == "HTML" || (
                        it.listPath.length <= 200 && it.titlePath.isNotBlank() && it.titlePath.length <= 200 &&
                        it.urlPath.isNotBlank() && it.urlPath.length <= 200 &&
                        it.coverPath.length <= 200 && it.descriptionPath.length <= 200 &&
                        it.keywordParam.length <= 100 && it.pageParam.length <= 100
                    )) &&
                    (it.kind != "HTML" || (
                        it.htmlItemSelector.isNotBlank() && it.htmlItemSelector.length <= 300 &&
                        it.htmlTitleSelector.isNotBlank() && it.htmlTitleSelector.length <= 300 &&
                        it.htmlLinkSelector.length <= 300 && it.htmlCoverSelector.length <= 300 &&
                        it.htmlDescriptionSelector.length <= 300 && it.htmlEpisodeSelector.length <= 300
                    )) &&
                    it.headersJson.length <= 8192 && it.postBodyTemplate.length <= 4096
            }.take(30)
        }.getOrDefault(emptyList())
    }

    fun saveSources(context: Context, sources: List<VideoApiSource>) {
        val array = JSONArray()
        sources.take(30).forEach { source ->
            runCatching { SecureVaultStore.put(context, "video_source_headers_${source.id}", source.headersJson.ifBlank { "{}" }) }
            runCatching { SecureVaultStore.put(context, "video_source_endpoint_${source.id}", source.endpoint) }
            array.put(
                JSONObject()
                    .put("id", source.id)
                    .put("name", source.name)
                    .put("kind", source.kind)
                    .put("endpoint", sanitizeVideoUrl(source.endpoint))
                    .put("method", source.method)
                    .put("listPath", source.listPath)
                    .put("titlePath", source.titlePath)
                    .put("urlPath", source.urlPath)
                    .put("coverPath", source.coverPath)
                    .put("descriptionPath", source.descriptionPath)
                    .put("keywordParam", source.keywordParam)
                    .put("pageParam", source.pageParam)
                    .put("headersJson", "{}")
                    .put("postBodyTemplate", source.postBodyTemplate)
                    .put("htmlItemSelector", source.htmlItemSelector)
                    .put("htmlTitleSelector", source.htmlTitleSelector)
                    .put("htmlLinkSelector", source.htmlLinkSelector)
                    .put("htmlCoverSelector", source.htmlCoverSelector)
                    .put("htmlDescriptionSelector", source.htmlDescriptionSelector)
                    .put("htmlEpisodeSelector", source.htmlEpisodeSelector)
            )
        }
        prefs(context).edit().putString(SOURCES, array.toString()).apply()
    }

    fun exportSources(sources: List<VideoApiSource>): String {
        val array = JSONArray()
        sources.take(30).forEach { source ->
            array.put(JSONObject()
                .put("id", source.id).put("name", source.name).put("kind", source.kind).put("endpoint", sanitizeVideoUrl(source.endpoint))
                .put("method", source.method).put("listPath", source.listPath).put("titlePath", source.titlePath)
                .put("urlPath", source.urlPath).put("coverPath", source.coverPath)
                .put("descriptionPath", source.descriptionPath).put("keywordParam", source.keywordParam)
                .put("pageParam", source.pageParam).put("headersJson", "{}")
                .put("postBodyTemplate", sanitizeVideoPostBodyTemplate(source.postBodyTemplate))
                .put("htmlItemSelector", source.htmlItemSelector)
                .put("htmlTitleSelector", source.htmlTitleSelector)
                .put("htmlLinkSelector", source.htmlLinkSelector)
                .put("htmlCoverSelector", source.htmlCoverSelector)
                .put("htmlDescriptionSelector", source.htmlDescriptionSelector)
                .put("htmlEpisodeSelector", source.htmlEpisodeSelector))
        }
        return array.toString()
    }

    fun saveImportRollback(context: Context, sources: List<VideoApiSource>, servers: List<VideoServerProfile>) {
        val sourceRaw = exportSources(sources)
        val serverRaw = exportServers(servers)
        sources.forEach { source ->
            runCatching { SecureVaultStore.put(context, "video_import_rollback_headers_${source.id}", source.headersJson.ifBlank { "{}" }) }
            runCatching { SecureVaultStore.put(context, "video_import_rollback_endpoint_${source.id}", source.endpoint) }
        }
        servers.forEach { server ->
            val token = SecureVaultStore.get(context, "video_server_key_${server.id}").orEmpty()
            runCatching { SecureVaultStore.put(context, "video_import_rollback_server_key_${server.id}", token) }
        }
        val snapshot = JSONObject().put("sources", JSONArray(sourceRaw)).put("servers", JSONArray(serverRaw)).toString()
        prefs(context).edit().putString(IMPORT_ROLLBACK, snapshot).apply()
    }

    fun rollbackSources(context: Context): List<VideoApiSource>? {
        val raw = prefs(context).getString(IMPORT_ROLLBACK, null) ?: return null
        val sourceRaw = runCatching { JSONObject(raw).optJSONArray("sources")?.toString() }.getOrNull() ?: return null
        return parseSources(context, sourceRaw, loadSecureHeaders = false).map { source ->
            source.copy(
                endpoint = SecureVaultStore.get(context, "video_import_rollback_endpoint_${source.id}") ?: source.endpoint,
                headersJson = SecureVaultStore.get(context, "video_import_rollback_headers_${source.id}") ?: "{}",
            )
        }
    }

    fun rollbackServers(context: Context): List<VideoServerProfile>? {
        val raw = prefs(context).getString(IMPORT_ROLLBACK, null) ?: return null
        val serverRaw = runCatching { JSONObject(raw).optJSONArray("servers")?.toString() }.getOrNull() ?: return null
        return parseServers(serverRaw)
    }

    fun hasRollback(context: Context): Boolean = !prefs(context).getString(IMPORT_ROLLBACK, null).isNullOrBlank()

    fun servers(context: Context): List<VideoServerProfile> = parseServers(prefs(context).getString(SERVERS, "[]").orEmpty())

    fun parseServers(raw: String): List<VideoServerProfile> = runCatching {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val name = item.optString("name")
                // Imported configs may contain credentials in URL query parameters. Keep only the safe base URL.
                val base = sanitizeVideoUrl(item.optString("baseUrl").trim()).trimEnd('/')
                if (id.isNotBlank() && id.length <= 128 && name.isNotBlank() && name.length <= 120 && base.length <= 2048 && isHttpUrl(base)) {
                    add(VideoServerProfile(id = id, name = name, kind = item.optString("kind", "Jellyfin"), baseUrl = base))
                }
            }
        }.take(20)
    }.getOrDefault(emptyList())

    fun exportServers(servers: List<VideoServerProfile>): String {
        val array = JSONArray()
        servers.take(20).forEach { server ->
            array.put(JSONObject().put("id", server.id).put("name", server.name).put("kind", server.kind).put("baseUrl", sanitizeVideoUrl(server.baseUrl).trimEnd('/')))
        }
        return array.toString()
    }

    fun saveServers(context: Context, servers: List<VideoServerProfile>) {
        prefs(context).edit().putString(SERVERS, exportServers(servers)).apply()
    }

    fun sourceStatuses(context: Context): List<SourceStatus> = runCatching {
        val array = JSONArray(prefs(context).getString(SOURCE_STATUS, "[]").orEmpty())
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val sourceId = item.optString("sourceId").trim()
                if (sourceId.isBlank()) continue
                add(
                    SourceStatus(
                        sourceId = sourceId.take(128),
                        ok = item.optBoolean("ok", false),
                        message = item.optString("message").take(240),
                        checkedAt = item.optLong("checkedAt", 0L).coerceAtLeast(0L),
                        itemCount = item.optInt("itemCount", 0).coerceIn(0, 10_000),
                        latencyMs = item.optInt("latencyMs", 0).coerceIn(0, 120_000),
                        failureStreak = item.optInt("failureStreak", 0).coerceIn(0, 999),
                        cooldownUntil = item.optLong("cooldownUntil", 0L).coerceAtLeast(0L),
                    )
                )
            }
        }.distinctBy { it.sourceId }.take(60)
    }.getOrDefault(emptyList())

    fun saveSourceStatus(context: Context, status: SourceStatus): List<SourceStatus> {
        val updated = (listOf(status) + sourceStatuses(context).filterNot { it.sourceId == status.sourceId }).take(60)
        val array = JSONArray()
        updated.forEach { item ->
            array.put(JSONObject()
                .put("sourceId", item.sourceId)
                .put("ok", item.ok)
                .put("message", item.message.take(240))
                .put("checkedAt", item.checkedAt.coerceAtLeast(0L))
                .put("itemCount", item.itemCount.coerceIn(0, 10_000))
                .put("latencyMs", item.latencyMs.coerceIn(0, 120_000))
                .put("failureStreak", item.failureStreak.coerceIn(0, 999))
                .put("cooldownUntil", item.cooldownUntil.coerceAtLeast(0L)))
        }
        prefs(context).edit().putString(SOURCE_STATUS, array.toString()).apply()
        return updated
    }

    fun removeSourceStatus(context: Context, sourceId: String): List<SourceStatus> {
        val updated = sourceStatuses(context).filterNot { it.sourceId == sourceId }
        val array = JSONArray()
        updated.forEach { item ->
            array.put(JSONObject().put("sourceId", item.sourceId).put("ok", item.ok)
                .put("message", item.message).put("checkedAt", item.checkedAt).put("itemCount", item.itemCount))
        }
        prefs(context).edit().putString(SOURCE_STATUS, array.toString()).apply()
        return updated
    }

    fun recent(context: Context): List<VideoEntry> {
        val raw = prefs(context).getString(RECENTS, "[]").orEmpty()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val url = item.optString("url")
                    val title = item.optString("title")
                    if (url.isNotBlank() && title.isNotBlank()) {
                        add(VideoEntry(id = item.optString("id", url), title = title, url = url, cover = item.optString("cover"), description = item.optString("description"), local = item.optBoolean("local"), sourceId = item.optString("sourceId"), sourceLabel = item.optString("sourceLabel"), positionMs = item.optLong("positionMs", 0L).coerceAtLeast(0L), durationMs = item.optLong("durationMs", 0L).coerceAtLeast(0L)))
                    }
                }
            }.take(20)
        }.getOrDefault(emptyList())
    }

    /** Persistent local-media library is deliberately independent of the 20-item recent list. */
    fun localLibrary(context: Context): List<VideoEntry> {
        val p = prefs(context)
        if (!p.getBoolean(LOCAL_LIBRARY_MIGRATED, false)) {
            // One-time migration of older versions, so previously opened local videos do not vanish.
            val legacy = recent(context).filter { it.local }
            if (legacy.isNotEmpty()) writeLocalLibrary(context, legacy)
            p.edit().putBoolean(LOCAL_LIBRARY_MIGRATED, true).apply()
        }
        return runCatching {
            val array = JSONArray(p.getString(LOCAL_LIBRARY, "[]").orEmpty())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val uri = item.optString("url").trim()
                    val title = item.optString("title").trim()
                    if (uri.startsWith("content:") && title.isNotBlank()) {
                        add(VideoEntry(
                            id = item.optString("id", uri), title = title, url = uri,
                            cover = item.optString("cover"), description = item.optString("description"),
                            local = true, sourceId = "local", sourceLabel = item.optString("sourceLabel", "本地文件"),
                            positionMs = item.optLong("positionMs", 0L).coerceAtLeast(0L),
                            durationMs = item.optLong("durationMs", 0L).coerceAtLeast(0L),
                        ))
                    }
                }
            }.distinctBy { it.url }.take(500)
        }.getOrDefault(emptyList())
    }

    fun addLocalMedia(context: Context, entry: VideoEntry): List<VideoEntry> {
        require(entry.local && entry.url.startsWith("content:")) { "本地媒体必须使用系统授权的 content URI" }
        val updated = (listOf(entry.copy(sourceId = "local", sourceLabel = entry.sourceLabel.ifBlank { "本地文件" })) + localLibrary(context).filterNot { it.url == entry.url })
            .distinctBy { it.url }.take(500)
        writeLocalLibrary(context, updated)
        return updated
    }

    fun removeLocalMedia(context: Context, uri: String): List<VideoEntry> {
        val updated = localLibrary(context).filterNot { it.url == uri }
        writeLocalLibrary(context, updated)
        return updated
    }

    private fun writeLocalLibrary(context: Context, entries: List<VideoEntry>) {
        val array = JSONArray()
        entries.take(500).forEach { item ->
            if (!item.url.startsWith("content:")) return@forEach
            array.put(JSONObject()
                .put("id", item.id).put("title", item.title).put("url", item.url)
                .put("cover", item.cover).put("description", item.description)
                .put("local", true).put("sourceId", "local").put("sourceLabel", item.sourceLabel.ifBlank { "本地文件" })
                .put("positionMs", item.positionMs.coerceAtLeast(0L)).put("durationMs", item.durationMs.coerceAtLeast(0L)))
        }
        prefs(context).edit().putString(LOCAL_LIBRARY, array.toString()).apply()
    }

    fun remember(context: Context, entry: VideoEntry) {
        val existing = recent(context).filterNot { it.url == entry.url }
        val updated = (listOf(entry) + existing).take(20)
        val array = JSONArray()
        updated.forEach { video ->
            array.put(
                JSONObject()
                    .put("id", video.id)
                    .put("title", video.title)
                    .put("url", video.url)
                    .put("cover", video.cover)
                    .put("description", video.description)
                    .put("local", video.local)
                    .put("sourceId", video.sourceId)
                    .put("sourceLabel", video.sourceLabel)
                    .put("positionMs", video.positionMs.coerceAtLeast(0L))
                    .put("durationMs", video.durationMs.coerceAtLeast(0L))
            )
        }
        prefs(context).edit().putString(RECENTS, array.toString()).apply()
    }

    fun updateProgress(context: Context, entry: VideoEntry) {
        val updated = entry.copy(positionMs = entry.positionMs.coerceAtLeast(0L), durationMs = entry.durationMs.coerceAtLeast(0L))
        val list = (listOf(updated) + recent(context).filterNot { it.url == updated.url }).take(20)
        val array = JSONArray()
        list.forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title).put("url", item.url)
                .put("cover", item.cover).put("description", item.description).put("local", item.local)
                .put("sourceId", item.sourceId).put("sourceLabel", item.sourceLabel)
                .put("positionMs", item.positionMs).put("durationMs", item.durationMs))
        }
        prefs(context).edit().putString(RECENTS, array.toString()).apply()

        // Local-library cards are a separate durable collection from recent history. Keep
        // their progress in sync as well, otherwise reopening a local video from the library
        // can seek to an older position than reopening it from Recent.
        if (updated.local && updated.url.startsWith("content:")) {
            val library = localLibrary(context)
            if (library.any { it.url == updated.url }) {
                writeLocalLibrary(
                    context,
                    library.map { saved ->
                        if (saved.url == updated.url) saved.copy(
                            positionMs = updated.positionMs,
                            durationMs = updated.durationMs,
                        ) else saved
                    },
                )
            }
        }
    }

    fun favorites(context: Context): List<VideoEntry> {
        val raw = prefs(context).getString(FAVORITES, "[]").orEmpty()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val url = item.optString("url")
                    val title = item.optString("title")
                    if (url.isNotBlank() && title.isNotBlank()) {
                        add(VideoEntry(
                            id = item.optString("id", url),
                            title = title,
                            url = url,
                            cover = item.optString("cover"),
                            description = item.optString("description"),
                            local = item.optBoolean("local"),
                            sourceId = item.optString("sourceId"),
                            sourceLabel = item.optString("sourceLabel"),
                            positionMs = item.optLong("positionMs", 0L).coerceAtLeast(0L),
                            durationMs = item.optLong("durationMs", 0L).coerceAtLeast(0L),
                        ))
                    }
                }
            }.take(100)
        }.getOrDefault(emptyList())
    }

    fun toggleFavorite(context: Context, entry: VideoEntry): List<VideoEntry> {
        val existing = favorites(context)
        val updated = if (existing.any { it.url == entry.url }) {
            existing.filterNot { it.url == entry.url }
        } else {
            (listOf(entry) + existing).take(100)
        }
        val array = JSONArray()
        updated.forEach { item ->
            array.put(JSONObject()
                .put("id", item.id).put("title", item.title).put("url", item.url)
                .put("cover", item.cover).put("description", item.description).put("local", item.local)
                .put("sourceId", item.sourceId).put("sourceLabel", item.sourceLabel)
                .put("positionMs", item.positionMs.coerceAtLeast(0L)).put("durationMs", item.durationMs.coerceAtLeast(0L)))
        }
        prefs(context).edit().putString(FAVORITES, array.toString()).apply()
        return updated
    }

    fun clearRecent(context: Context) = prefs(context).edit().remove(RECENTS).apply()
}

