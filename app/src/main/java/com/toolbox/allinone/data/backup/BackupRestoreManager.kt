package com.toolbox.allinone.data.backup

import android.content.Context
import androidx.room.withTransaction
import android.net.Uri
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.data.db.AlarmEntity
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.data.db.CityEntity
import com.toolbox.allinone.data.db.LifeToolRecordEntity
import com.toolbox.allinone.data.db.NoteEntity
import com.toolbox.allinone.data.db.StepRecordEntity
import com.toolbox.allinone.media.VideoCenterStore
import com.toolbox.allinone.media.sanitizeVideoUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** Local-first backup for user content and non-secret preferences. Authentication material is never exported. */
object BackupRestoreManager {
    private const val FORMAT = "qingfeng-toolbox-backup"
    private const val VERSION = 1
    private const val MAX_IMPORT_BYTES = 20 * 1024 * 1024
    private val secretKeyPattern = Regex("(?i)(api.?key|token|cookie|password|passwd|secret|credential|authorization|headers?|private.?key|server.?key|access.?key)")
    private val secretValuePattern = Regex("(?i)(bearer\\s+[A-Za-z0-9._~-]{12,}|authorization\\s*[:=]|cookie\\s*[:=]|[?&](api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|password|token|signature|sig)=)")

    data class RestoreSummary(
        val notes: Int,
        val alarms: Int,
        val lifeRecords: Int,
        val stepRecords: Int,
        val cities: Int,
        val preferenceFiles: Int,
        val conflictsKeptLocal: Int = 0,
        val migratedFromVersion: Int = VERSION,
    )

    suspend fun exportTo(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val serialized = buildExportBytes(app)
        val output = app.contentResolver.openOutputStream(uri, "wt") ?: error("无法创建备份文件")
        output.use { it.write(serialized) }
    }

    /** R66：返回与导出一致的 UTF-8 JSON 字节，供 WebDAV 云备份直接上传，不经过临时文件。 */
    suspend fun exportBytes(context: Context): ByteArray = withContext(Dispatchers.IO) {
        buildExportBytes(context.applicationContext)
    }

    private suspend fun buildExportBytes(app: Context): ByteArray {
        val db = AppDatabase.get(app)
        val prefs = JSONObject()
        prefs.put("toolbox_prefs", exportPreferences(app, "toolbox_prefs", null))
        prefs.put("music_favorites", JSONObject().put("favorites_json", exportSafeMusicFavorites(app)))
        prefs.put("reader_library_v2", JSONObject().put("books_json", exportSafeReaderShelf(app)))
        // Export only user media state. Source credentials, rollback snapshots, and server keys are deliberately omitted.
        prefs.put("qf_video_center_v1", exportPreferences(app, "qf_video_center_v1", setOf("video_poster_density")).apply {
            // Remote video items are sanitized; signed/authenticated URLs and local content URIs are deliberately excluded.
            put("video_favorites", exportSafeVideoItems(app, "video_favorites"))
            put("video_recents", exportSafeVideoItems(app, "video_recents"))
            // Export only sanitized public source/server configuration. Per-server keys and request headers stay in SecureVault.
            put("video_sources", VideoCenterStore.exportSources(VideoCenterStore.sources(app)))
            put("video_servers", VideoCenterStore.exportServers(VideoCenterStore.servers(app)))
        })
        // This preference file is exclusively local user-created playlists and their URI entries.
        prefs.put("local_playlists", exportSafeLocalPlaylists(app))

        val notes = JSONArray()
        (db.noteDao().getActive() + db.noteDao().getTrash()).distinctBy { it.id }.take(5000).forEach { notes.put(noteToJson(it)) }
        val alarms = JSONArray()
        db.alarmDao().getAll().take(1000).forEach { alarms.put(alarmToJson(it)) }
        val lifeRecords = JSONArray()
        db.lifeToolRecordDao().all().take(5000).forEach { lifeRecords.put(lifeRecordToJson(it)) }
        val steps = JSONArray()
        db.stepDao().recent(730).forEach { steps.put(stepToJson(it)) }
        val cities = JSONArray()
        db.cityDao().getAll().take(500).forEach { cities.put(cityToJson(it)) }

        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("appVersion", AppVersion.NAME)
            .put("securityNote", "SecureVault credentials, API keys, cookies, tokens and authorization headers are excluded.")
            .put("preferences", prefs)
            .put("notes", notes)
            .put("alarms", alarms)
            .put("lifeToolRecords", lifeRecords)
            .put("stepRecords", steps)
            .put("cities", cities)

        val serialized = root.toString(2).toByteArray(Charsets.UTF_8)
        require(serialized.size <= MAX_IMPORT_BYTES) { "备份数据超过 20 MB 限制，请先减少超大记录后再导出" }
        return serialized
    }

    suspend fun restoreFrom(context: Context, uri: Uri): RestoreSummary = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val input = app.contentResolver.openInputStream(uri) ?: error("无法读取备份文件")
        val raw = input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_IMPORT_BYTES) { "备份文件超过 20 MB 安全限制" }
                output.write(buffer, 0, count)
            }
            output.toString(Charsets.UTF_8.name())
        }
        restoreFromRaw(app, raw)
    }

    /** R66：从 WebDAV 下载得到的字节直接恢复；仍走同一套格式校验、合并与冲突保护。 */
    suspend fun restoreFromBytes(context: Context, bytes: ByteArray): RestoreSummary = withContext(Dispatchers.IO) {
        require(bytes.size <= MAX_IMPORT_BYTES) { "备份文件超过 20 MB 安全限制" }
        restoreFromRaw(context.applicationContext, bytes.toString(Charsets.UTF_8))
    }

    private suspend fun restoreFromRaw(app: Context, raw: String): RestoreSummary {
        val root = runCatching { JSONObject(raw) }.getOrElse { error("备份文件不是有效 JSON") }
        require(root.optString("format") == FORMAT) { "这不是清风工具箱的数据备份文件" }
        val version = root.optInt("version", -1)
        require(version in 1..VERSION) { "备份版本 $version 不受当前版本支持" }

        // Parse and validate every collection before mutating any local data. This avoids partial restores
        // caused by a malformed later section, and leaves room for explicit migrations from older formats.
        val noteArray = root.optJSONArray("notes") ?: JSONArray()
        val alarmArray = root.optJSONArray("alarms") ?: JSONArray()
        val lifeArray = root.optJSONArray("lifeToolRecords") ?: JSONArray()
        val stepArray = root.optJSONArray("stepRecords") ?: JSONArray()
        val cityArray = root.optJSONArray("cities") ?: JSONArray()
        require(noteArray.length() <= 5000) { "备忘记录数量超出限制" }
        require(alarmArray.length() <= 1000) { "闹钟记录数量超出限制" }
        require(lifeArray.length() <= 5000) { "生活工具记录数量超出限制" }
        require(stepArray.length() <= 730) { "计步记录数量超出限制" }
        require(cityArray.length() <= 500) { "城市记录数量超出限制" }
        val notes = (0 until noteArray.length()).mapNotNull { noteArray.optJSONObject(it)?.let(::noteFromJson) }.distinctBy { it.id }
        val importedAlarms = (0 until alarmArray.length()).mapNotNull { alarmArray.optJSONObject(it)?.let(::alarmFromJson) }
        val importedLifeRecords = (0 until lifeArray.length()).mapNotNull { lifeArray.optJSONObject(it)?.let(::lifeRecordFromJson) }.distinctBy { it.id }
        val importedSteps = (0 until stepArray.length()).mapNotNull { stepArray.optJSONObject(it)?.let(::stepFromJson) }.distinctBy { it.dateKey }
        val importedCities = (0 until cityArray.length()).mapNotNull { cityArray.optJSONObject(it)?.let(::cityFromJson) }.distinctBy { it.adcode }

        val preferences = root.optJSONObject("preferences") ?: JSONObject()
        val safePreferenceImports = mutableListOf<Triple<String, JSONObject, Set<String>?>>()
        val prefKeys = preferences.keys()
        while (prefKeys.hasNext()) {
            val fileName = prefKeys.next()
            val entries = preferences.optJSONObject(fileName) ?: continue
            val allow = when (fileName) {
                "toolbox_prefs" -> null
                "music_favorites" -> setOf("favorites_json")
                "reader_library_v2" -> setOf("books_json")
                "qf_video_center_v1" -> setOf("video_favorites", "video_recents", "video_poster_density", "video_sources", "video_servers")
                "local_playlists" -> null
                else -> continue
            }
            safePreferenceImports += Triple(fileName, sanitizeImportedPreferences(app, fileName, entries), allow)
        }

        val db = AppDatabase.get(app)
        var notesToWrite = 0
        var lifeToWrite = 0
        var stepsToWrite = 0
        var citiesToWrite = 0
        var conflictsKeptLocal = 0
        var alarmsToWrite: List<AlarmEntity> = emptyList()
        db.withTransaction {
            val currentNotes = (db.noteDao().getActive() + db.noteDao().getTrash()).associateBy { it.id }
            val mergedNotes = notes.filter { incoming ->
                val local = currentNotes[incoming.id]
                when {
                    local == null -> true
                    incoming.modifiedAt > local.modifiedAt -> true
                    else -> { conflictsKeptLocal++; false }
                }
            }
            notesToWrite = mergedNotes.size
            if (mergedNotes.isNotEmpty()) db.noteDao().upsertAll(mergedNotes)

            // Keep local alarms intact. Imported alarms are deduplicated by schedule and assigned fresh IDs,
            // always disabled so restoring a backup cannot unexpectedly trigger a notification/alarm.
            val currentAlarms = db.alarmDao().getAll()
            val signatures = currentAlarms.map { "${it.hour}:${it.minute}:${it.label}:${it.repeatDays}" }.toMutableSet()
            val usedAlarmIds = currentAlarms.map { it.id }.toMutableSet()
            var nextAlarmId = System.currentTimeMillis().coerceAtLeast(1L)
            alarmsToWrite = importedAlarms.filter { signatures.add("${it.hour}:${it.minute}:${it.label}:${it.repeatDays}") }
                .map { imported ->
                    while (nextAlarmId in usedAlarmIds || nextAlarmId <= 0L) nextAlarmId++
                    val safeId = nextAlarmId++
                    usedAlarmIds.add(safeId)
                    imported.copy(id = safeId, enabled = false)
                }
            if (alarmsToWrite.isNotEmpty()) db.alarmDao().upsertAll(alarmsToWrite)

            val currentLife = db.lifeToolRecordDao().all().associateBy { it.id }
            val mergedLife = importedLifeRecords.filter { incoming ->
                val local = currentLife[incoming.id]
                when {
                    local == null -> true
                    incoming.updatedAt > local.updatedAt -> true
                    else -> { conflictsKeptLocal++; false }
                }
            }
            lifeToWrite = mergedLife.size
            mergedLife.forEach { db.lifeToolRecordDao().upsert(it) }

            val currentSteps = db.stepDao().recent(730).associateBy { it.dateKey }
            val mergedSteps = importedSteps.mapNotNull { incoming ->
                val local = currentSteps[incoming.dateKey]
                when {
                    local == null -> incoming
                    incoming.steps > local.steps -> incoming
                    else -> { conflictsKeptLocal++; null }
                }
            }
            stepsToWrite = mergedSteps.size
            mergedSteps.forEach { db.stepDao().upsert(it) }

            val currentCities = db.cityDao().getAll().associateBy { it.adcode }
            val mergedCities = importedCities.filter { it.adcode !in currentCities }
            conflictsKeptLocal += importedCities.size - mergedCities.size
            citiesToWrite = mergedCities.size
            if (mergedCities.isNotEmpty()) db.cityDao().upsertAll(mergedCities)
        }

        // SharedPreferences cannot join the Room transaction; all entries are sanitized and staged above,
        // then committed only after the database transaction succeeds.
        safePreferenceImports.forEach { (name, entries, allow) -> importPreferences(app, name, entries, allow) }
        return RestoreSummary(
            notes = notesToWrite,
            alarms = alarmsToWrite.size,
            lifeRecords = lifeToWrite,
            stepRecords = stepsToWrite,
            cities = citiesToWrite,
            preferenceFiles = safePreferenceImports.size,
            conflictsKeptLocal = conflictsKeptLocal,
            migratedFromVersion = version,
        )
    }

    private fun exportSafeMusicFavorites(context: Context): String {
        val raw = context.getSharedPreferences("music_favorites", Context.MODE_PRIVATE).getString("favorites_json", "[]").orEmpty()
        return sanitizeMusicFavoritesJson(raw)
    }

    private fun sanitizeMusicFavoritesJson(raw: String): String {
        val source = runCatching { JSONArray(raw) }.getOrElse { return "[]" }
        val safe = JSONArray()
        for (index in 0 until minOf(source.length(), 2000)) {
            val item = source.optJSONObject(index) ?: continue
            // Whitelist the stable favorite model; playback URLs and arbitrary fields are never restored.
            val id = item.optLong("id", -1L)
            val title = item.optString("title").take(500)
            if (id < 0L || title.isBlank()) continue
            safe.put(JSONObject()
                .put("id", id)
                .put("title", title)
                .put("artist", item.optString("artist").take(500))
                .put("album", item.optString("album").take(500))
                .put("durationMs", item.optLong("durationMs").coerceIn(0L, 86_400_000L))
                .put("coverUrl", safePublicUrl(item.optString("coverUrl").trim()))
                .put("qualityTag", item.optString("qualityTag").take(100))
                .put("platformTag", item.optString("platformTag").take(100)))
        }
        return safe.toString()
    }

    private fun exportSafeReaderShelf(context: Context): String {
        val raw = context.getSharedPreferences("reader_library_v2", Context.MODE_PRIVATE).getString("books_json", "[]").orEmpty()
        return sanitizeReaderShelfJson(raw)
    }

    private fun sanitizeReaderShelfJson(raw: String): String {
        val source = runCatching { JSONArray(raw) }.getOrElse { return "[]" }
        val safe = JSONArray()
        for (index in 0 until minOf(source.length(), 500)) {
            val item = source.optJSONObject(index) ?: continue
            val uri = item.optString("uri").trim()
            // Keep shelf metadata and reading progress, but do not export local grants or signed book URLs.
            item.put("uri", safePublicUrl(uri))
            item.put("coverUrl", safePublicUrl(item.optString("coverUrl").trim()))
            val keys = item.keys().asSequence().toList()
            keys.filter { secretKeyPattern.containsMatchIn(it) }.forEach { key -> item.remove(key) }
            safe.put(item)
        }
        return safe.toString()
    }

    private fun safePublicUrl(value: String): String =
        if (value.isBlank() || value.contains('?') || value.contains('#')) "" else sanitizeVideoUrl(value)

    private fun exportSafeLocalPlaylists(context: Context): JSONObject {
        val source = context.getSharedPreferences("local_playlists", Context.MODE_PRIVATE).all
        val safe = JSONObject()
        source.entries.filter { it.key.startsWith("playlist_") }.take(500).forEach { (key, value) ->
            if (value is String && !secretKeyPattern.containsMatchIn(key)) {
                safe.put(key, sanitizeLocalPlaylistValue(value))
            }
        }
        return safe
    }

    private fun sanitizeLocalPlaylistValue(raw: String): String = runCatching {
        val playlist = JSONObject(raw)
        val sourceSongs = playlist.optJSONArray("songs") ?: JSONArray()
        val songs = JSONArray()
        for (index in 0 until minOf(sourceSongs.length(), 5000)) {
            val uri = sourceSongs.optString(index).trim()
            val safeUri = safePublicUrl(uri)
            // content:// and file:// grants are device-specific and intentionally not transferable.
            if (safeUri.isNotBlank()) songs.put(safeUri)
        }
        playlist.put("name", playlist.optString("name", "未命名歌单").take(200))
        playlist.put("songs", songs)
        playlist.put("createdAt", playlist.optLong("createdAt").coerceAtLeast(0L))
        playlist.toString()
    }.getOrElse { "{\"name\":\"已恢复歌单\",\"createdAt\":0,\"songs\":[]}" }

    private fun sanitizeImportedPreferences(context: Context, name: String, entries: JSONObject): JSONObject {
        val safe = JSONObject(entries.toString())
        when (name) {
            "music_favorites" -> safe.put("favorites_json", sanitizeMusicFavoritesJson(safe.optString("favorites_json", "[]")))
            "reader_library_v2" -> safe.put("books_json", sanitizeReaderShelfJson(safe.optString("books_json", "[]")))
            "local_playlists" -> {
                val sanitized = JSONObject()
                val keys = safe.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = safe.opt(key)
                    if (key.startsWith("playlist_") && value is String && !secretKeyPattern.containsMatchIn(key)) {
                        sanitized.put(key, sanitizeLocalPlaylistValue(value))
                    }
                }
                return sanitized
            }
            "qf_video_center_v1" -> {
                val sourceJson = safe.optString("video_sources", "[]")
                val sources = VideoCenterStore.parseSources(context, sourceJson, loadSecureHeaders = false)
                safe.put("video_sources", VideoCenterStore.exportSources(sources))
                val serverJson = safe.optString("video_servers", "[]")
                safe.put("video_servers", VideoCenterStore.exportServers(VideoCenterStore.parseServers(serverJson)))
                safe.put("video_favorites", sanitizeVideoItemsJson(safe.optString("video_favorites", "[]")))
                safe.put("video_recents", sanitizeVideoItemsJson(safe.optString("video_recents", "[]")))
            }
        }
        val keys = safe.keys().asSequence().toList()
        keys.filter { secretKeyPattern.containsMatchIn(it) }.forEach { key -> safe.remove(key) }
        return safe
    }

    private fun sanitizeVideoItemsJson(raw: String): String {
        val source = runCatching { JSONArray(raw) }.getOrElse { return "[]" }
        val sanitized = JSONArray()
        for (index in 0 until minOf(source.length(), 500)) {
            val item = source.optJSONObject(index) ?: continue
            val originalUrl = item.optString("url").trim()
            val safeUrl = safePublicUrl(originalUrl)
            if (safeUrl.isBlank()) continue
            item.put("url", safeUrl)
            item.put("cover", safePublicUrl(item.optString("cover").trim()))
            val keys = item.keys().asSequence().toList()
            keys.filter { secretKeyPattern.containsMatchIn(it) }.forEach { key -> item.remove(key) }
            sanitized.put(item)
        }
        return sanitized.toString()
    }

    private fun exportSafeVideoItems(context: Context, key: String): String {
        val raw = context.getSharedPreferences("qf_video_center_v1", Context.MODE_PRIVATE).getString(key, "[]").orEmpty()
        val source = runCatching { JSONArray(raw) }.getOrElse { return "[]" }
        val sanitized = JSONArray()
        for (index in 0 until minOf(source.length(), 500)) {
            val item = source.optJSONObject(index) ?: continue
            val originalUrl = item.optString("url").trim()
            val safeUrl = sanitizeVideoUrl(originalUrl)
            // Query-bearing URLs can be signed/authenticated; local URI grants are not portable.
            if (safeUrl.isBlank() || originalUrl.contains('?') || originalUrl.contains('#')) continue
            item.put("url", safeUrl)
            val coverUrl = item.optString("cover")
            item.put("cover", if (coverUrl.isBlank()) "" else sanitizeVideoUrl(coverUrl))
            sanitized.put(item)
        }
        return sanitized.toString()
    }

    private fun exportPreferences(context: Context, name: String, allowKeys: Set<String>?): JSONObject {
        val source = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
        val out = JSONObject()
        source.forEach { (key, value) ->
            if (allowKeys != null && key !in allowKeys) return@forEach
            if (secretKeyPattern.containsMatchIn(key)) return@forEach
            runCatching {
                when (value) {
                    is String -> if (!secretValuePattern.containsMatchIn(value)) out.put(key, value) else Unit
                    is Boolean, is Int, is Long, is Float, is Double -> out.put(key, value)
                    is Set<*> -> out.put(key, JSONArray().apply { value.filterIsInstance<String>().filterNot { secretValuePattern.containsMatchIn(it) }.take(5000).forEach { item -> put(item) } })
                    else -> Unit
                }
            }
        }
        return out
    }

    private fun importPreferences(context: Context, name: String, entries: JSONObject, allowKeys: Set<String>?) {
        val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
        val keys = entries.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if ((allowKeys != null && key !in allowKeys) || secretKeyPattern.containsMatchIn(key)) continue
            when (val value = entries.opt(key)) {
                is Boolean -> editor.putBoolean(key, value)
                is String -> if (!secretValuePattern.containsMatchIn(value)) editor.putString(key, value.take(2_000_000))
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Double -> editor.putFloat(key, value.toFloat())
                is JSONArray -> editor.putStringSet(key, (0 until value.length()).mapNotNull { value.optString(it).takeIf { item -> item.isNotBlank() } }.toSet())
                else -> Unit
            }
        }
        editor.apply()
    }

    private fun noteToJson(item: NoteEntity) = JSONObject()
        .put("id", item.id).put("title", item.title).put("content", item.content).put("category", item.category)
        .put("color", item.color).put("pinned", item.pinned).put("createdAt", item.createdAt).put("modifiedAt", item.modifiedAt)
        .put("deletedAt", item.deletedAt ?: JSONObject.NULL).put("checklistJson", item.checklistJson).put("tags", item.tags).put("isMarkdown", item.isMarkdown)

    private fun noteFromJson(o: JSONObject): NoteEntity? {
        val id = o.optLong("id", 0L)
        if (id <= 0L) return null
        val deleted = o.opt("deletedAt")?.takeUnless { it == JSONObject.NULL }?.let { (it as? Number)?.toLong() }
        return NoteEntity(id = id, title = o.optString("title").take(1000), content = o.optString("content").take(1_000_000),
            category = o.optString("category", "默认").take(100), color = o.optInt("color"), pinned = o.optBoolean("pinned"),
            createdAt = o.optLong("createdAt"), modifiedAt = o.optLong("modifiedAt"), deletedAt = deleted,
            checklistJson = o.optString("checklistJson", "[]").take(500_000), tags = o.optString("tags").take(500), isMarkdown = o.optBoolean("isMarkdown"))
    }

    private fun alarmToJson(a: AlarmEntity) = JSONObject().put("id", a.id).put("hour", a.hour).put("minute", a.minute)
        .put("label", a.label).put("enabled", a.enabled).put("repeatDays", a.repeatDays).put("vibrate", a.vibrate)
        .put("ringtone", a.ringtone).put("snoozeMinutes", a.snoozeMinutes)

    private fun alarmFromJson(o: JSONObject): AlarmEntity? {
        val id = o.optLong("id", 0L)
        if (id <= 0L) return null
        return AlarmEntity(id = id, hour = o.optInt("hour").coerceIn(0, 23), minute = o.optInt("minute").coerceIn(0, 59),
            label = o.optString("label").take(200), enabled = o.optBoolean("enabled"),
            repeatDays = o.optString("repeatDays").split(',').mapNotNull { it.toIntOrNull()?.takeIf { day -> day in 1..7 } }.distinct().joinToString(","),
            vibrate = o.optBoolean("vibrate", true), ringtone = o.optString("ringtone", "默认").take(100), snoozeMinutes = o.optInt("snoozeMinutes", 5).coerceIn(1, 60))
    }

    private fun lifeRecordToJson(r: LifeToolRecordEntity) = JSONObject().put("id", r.id).put("toolId", r.toolId).put("title", r.title)
        .put("payload", r.payload).put("createdAt", r.createdAt).put("updatedAt", r.updatedAt)
        .put("reminderAt", r.reminderAt ?: JSONObject.NULL).put("favorite", r.favorite).put("lockedUntil", r.lockedUntil ?: JSONObject.NULL)

    private fun lifeRecordFromJson(o: JSONObject): LifeToolRecordEntity? {
        val id = o.optString("id").take(160)
        val toolId = o.optString("toolId").take(100)
        if (id.isBlank() || toolId.isBlank()) return null
        val reminder = o.opt("reminderAt")?.takeUnless { it == JSONObject.NULL }?.let { (it as? Number)?.toLong() }
        val locked = o.opt("lockedUntil")?.takeUnless { it == JSONObject.NULL }?.let { (it as? Number)?.toLong() }
        return LifeToolRecordEntity(id, toolId, o.optString("title").take(1000), o.optString("payload").take(1_000_000),
            o.optLong("createdAt"), o.optLong("updatedAt"), reminder, o.optBoolean("favorite"), locked)
    }

    private fun stepToJson(r: StepRecordEntity) = JSONObject().put("dateKey", r.dateKey).put("steps", r.steps)
        .put("distanceKm", r.distanceKm).put("calories", r.calories).put("activeMinutes", r.activeMinutes)

    private fun stepFromJson(o: JSONObject): StepRecordEntity? {
        val key = o.optString("dateKey").take(32)
        if (key.isBlank()) return null
        return StepRecordEntity(key, o.optInt("steps").coerceAtLeast(0), o.optDouble("distanceKm").coerceAtLeast(0.0),
            o.optDouble("calories").coerceAtLeast(0.0), o.optInt("activeMinutes").coerceAtLeast(0))
    }

    private fun cityToJson(c: CityEntity) = JSONObject().put("adcode", c.adcode).put("name", c.name).put("province", c.province)
        .put("latitude", c.latitude).put("longitude", c.longitude).put("isLocation", c.isLocation).put("sortOrder", c.sortOrder).put("favorite", c.favorite)

    private fun cityFromJson(o: JSONObject): CityEntity? {
        val adcode = o.optString("adcode").take(32)
        val name = o.optString("name").take(100)
        if (adcode.isBlank() || name.isBlank()) return null
        val lat = o.optDouble("latitude", Double.NaN)
        val lon = o.optDouble("longitude", Double.NaN)
        if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return CityEntity(adcode, name, o.optString("province").take(100), lat, lon, o.optBoolean("isLocation"), o.optInt("sortOrder"), o.optBoolean("favorite", true))
    }
}
