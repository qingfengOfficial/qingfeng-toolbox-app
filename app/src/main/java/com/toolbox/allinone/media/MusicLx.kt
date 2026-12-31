package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** R101：自定义音源（music_lx_*）纯模型：优选模式、音质矩阵、协议日志与加密格式识别。 */
data class MusicLxSettings(
    val mode: String = MusicLxRules.MODE_AUTO,
    val excludedPoolIds: List<String> = emptyList(),
    val lastCheckAt: Long = 0L,
    val lastCheckFingerprint: String = "",
    val lastProbeAt: Long = 0L,
    val lastProbeFastest: String = "",
    val logCapacity: Int = MusicLxRules.LOG_CAPACITY,
)

data class MusicLxLogEntry(
    val at: Long,
    val level: String,
    val source: String,
    val message: String,
)

data class MusicLxQualityCell(
    val platformId: String,
    val platformLabel: String,
    val forQuality: String,
    val status: String,
    val detail: String = "",
)

data class MusicLxSourceCheck(
    val sourceId: String,
    val name: String,
    val version: String,
    val status: String,
    val detail: String,
    val platforms: List<String>,
    val qualities: List<String>,
    val elapsedMs: Long,
    val canPlay: Boolean,
    val cells: List<MusicLxQualityCell>,
)

object MusicLxRules {
    const val MODE_AUTO = "auto"
    const val MODE_MANUAL = "manual"
    const val LOG_CAPACITY = 200
    private val SEALED_FORMATS = mapOf(
        "mflac" to "mflac", "mflac0" to "mflac", "mgg" to "mgg", "mgg1" to "mgg",
        "qmc0" to "qmc", "qmcflac" to "qmc", "qmcogg" to "qmc", "tkm" to "tkm", "xm" to "xm",
    )
    private val PLATFORM_LABELS = mapOf(
        "kw" to "酷我", "kg" to "酷狗", "tx" to "QQ", "wy" to "网易云", "mg" to "咪咕",
    )

    fun modeLabel(mode: String): String = if (mode == MODE_MANUAL) MusicLxText.MODE_MANUAL else MusicLxText.MODE_AUTO

    fun modeHint(mode: String): String = if (mode == MODE_MANUAL) MusicLxText.MODE_MANUAL_HINT else MusicLxText.MODE_AUTO_HINT

    fun normalizeMode(mode: String): String = if (mode == MODE_MANUAL) MODE_MANUAL else MODE_AUTO

    fun platformLabel(id: String): String =
        PLATFORM_LABELS[id.lowercase()] ?: id.takeIf { it.isNotBlank() } ?: "—"

    fun isSupportedImportUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)
    }

    fun sealedFormat(pathOrName: String): String? =
        SEALED_FORMATS[pathOrName.substringAfterLast('.', "").lowercase()]

    fun isSealedFile(pathOrName: String): Boolean = sealedFormat(pathOrName) != null

    fun sealedDisplay(pathOrName: String): String = sealedFormat(pathOrName) ?: ""

    fun poolSources(all: List<LxJsSource>, settings: MusicLxSettings, activeId: String? = null): List<LxJsSource> {
        val excluded = settings.excludedPoolIds.toSet()
        val enabled = all.filter { it.enabled && it.id !in excluded }
        return if (settings.mode == MODE_MANUAL) {
            enabled.sortedByDescending { it.id == activeId }
        } else enabled
    }

    fun canJoinPool(source: LxJsSource, settings: MusicLxSettings): Boolean =
        source.enabled && source.id !in settings.excludedPoolIds.toSet()

    fun autoSummary(poolCount: Int, total: Int): String =
        MusicLxText.AUTO_SUMMARY.replace("%1\$d", poolCount.toString()).replace("%2\$d", total.toString())

    fun entrySummary(hasActive: Boolean, poolCount: Int, mode: String): String = when {
        !hasActive || poolCount <= 0 -> MusicLxText.ENTRY_OFF
        mode == MODE_AUTO -> MusicLxText.ENTRY_AUTO.replace("%1\$d", poolCount.toString())
        else -> MusicLxText.MODE_MANUAL + " · " + poolCount
    }

    fun fingerprint(sources: List<LxJsSource>): String =
        sources.sortedBy { it.id }.joinToString("|") { "${it.id}:${it.version}:${it.content.length}:${it.fileUri.orEmpty()}" }

    fun isCheckOutdated(settings: MusicLxSettings, sources: List<LxJsSource>): Boolean =
        settings.lastCheckAt > 0L && settings.lastCheckFingerprint != fingerprint(sources)

    fun detailOk(elapsedMs: Long, firstByteMs: Long = 0L): String = MusicLxText.CHECK_DETAIL_OK
        .replace("%1\$d", elapsedMs.coerceAtLeast(0L).toString())
        .replace("%2\$d", firstByteMs.coerceAtLeast(0L).toString())

    fun detailFailed(elapsedMs: Long, reason: String): String = MusicLxText.CHECK_DETAIL_FAILED
        .replace("%1\$d", elapsedMs.coerceAtLeast(0L).toString())
        .replace("%2\$s", reason.ifBlank { MusicLxText.CHECK_FAILED })

    fun detailFile(file: String, extra: String): String = MusicLxText.CHECK_DETAIL_FILE
        .replace("%1\$s", file.ifBlank { "—" })
        .replace("%2\$s", extra.ifBlank { "—" })

    fun formatTime(ms: Long): String =
        java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))

    fun neverCheckedText(sources: List<LxJsSource>): String = when {
        sources.isEmpty() -> MusicLxText.EMPTY_TITLE
        else -> MusicLxText.CHECK_NEVER
    }

    fun noPlatformText(at: Long): String =
        MusicLxText.CHECK_NO_PLATFORM.replace("%1\$s", if (at > 0L) formatTime(at) else MusicLxText.CHECK_NEVER)

    fun startFailedText(reason: String, at: Long): String = MusicLxText.CHECK_START_FAILED
        .replace("%1\$s", reason.ifBlank { MusicLxText.CHECK_FAILED })
        .replace("%2\$s", if (at > 0L) formatTime(at) else MusicLxText.CHECK_NEVER)

    fun checkSummary(passed: Int, total: Int, at: Long): String = MusicLxText.CHECK_SUMMARY
        .replace("%1\$d", passed.coerceAtLeast(0).toString())
        .replace("%2\$d", total.coerceAtLeast(0).toString())
        .replace("%3\$s", if (at > 0L) formatTime(at) else MusicLxText.CHECK_NEVER)

    fun checkRunning(done: Int, total: Int): String = MusicLxText.CHECK_RUNNING
        .replace("%1\$d", done.coerceAtLeast(0).toString())
        .replace("%2\$d", total.coerceAtLeast(0).toString())

    fun platformSummary(qualities: List<String>): String =
        if (qualities.isEmpty()) MusicLxText.CHECK_NEVER else MusicLxText.PLATFORM_SUMMARY
            .replace("%1\$s", qualities.last()).replace("%2\$d", qualities.size.toString())

    fun platformNames(platforms: List<String>): String = MusicLxText.PLATFORM_NAMES
        .replace("%1\$s", platforms.joinToString(MusicLxText.PLATFORM_SEPARATOR) { platformLabel(it) })

    fun platformCountText(count: Int): String =
        MusicLxText.PLATFORM_SOURCES.replace("%1\$d", count.coerceAtLeast(0).toString())

    /**
     * 把一次真实握手检查映射成音质矩阵。只改写脚本初始化握手状态，
     * 不发起搜索/取链网络请求，所以各音质格保持「待测」，不伪造通过结果。
     */
    fun toSourceCheck(compat: LxRuntime.SourceCompatibility): MusicLxSourceCheck {
        val canPlay = compat.status == "可参与播放" && compat.supportsMusicUrl
        val cells = if (!canPlay) {
            compat.platformIds.flatMap { platform ->
                compat.qualities.map { quality ->
                    MusicLxQualityCell(platform, platformLabel(platform), quality, MusicLxText.CHECK_FAILED, compat.detail)
                }
            }
        } else {
            compat.platformIds.flatMap { platform ->
                compat.qualities.map { quality ->
                    MusicLxQualityCell(platform, platformLabel(platform), quality, MusicLxText.CHECK_PENDING, compat.detail)
                }
            }
        }
        return MusicLxSourceCheck(
            sourceId = compat.sourceId,
            name = compat.name,
            version = compat.version,
            status = compat.status,
            detail = compat.detail,
            platforms = compat.platformIds,
            qualities = compat.qualities,
            elapsedMs = compat.elapsedMs,
            canPlay = canPlay,
            cells = cells,
        )
    }

    fun matrixRows(checks: List<MusicLxSourceCheck>): List<MusicLxQualityCell> =
        checks.flatMap { it.cells }

    fun failedChecks(checks: List<MusicLxSourceCheck>): List<MusicLxSourceCheck> =
        checks.filter { !it.canPlay }

    fun statsText(success: Int, failure: Int, avgLatencyMs: Long): String =
        MusicLxText.SCORE_SUMMARY
            .replace("%1\$d", avgLatencyMs.coerceAtLeast(0L).toString())
            .replace("%2\$d", success.coerceAtLeast(0).toString())
            .replace("%3\$d", failure.coerceAtLeast(0).toString())

    fun successRateText(good: Int, bad: Int, avgLatencyMs: Long): String {
        val total = good.coerceAtLeast(0) + bad.coerceAtLeast(0)
        val rate = if (total == 0) 0 else (good.coerceAtLeast(0) * 100 / total)
        return MusicLxText.SCRIPT_STATS
            .replace("%1\$d", avgLatencyMs.coerceAtLeast(0L).toString())
            .replace("%2\$d", rate.toString())
    }

    fun probeLastText(at: Long, fastest: String): String = if (at <= 0L) {
        MusicLxText.PROBE_NEVER
    } else MusicLxText.PROBE_LAST.replace("%1\$s", formatTime(at)) +
        if (fastest.isNotBlank()) " · " + MusicLxText.FASTEST_CHIP.replace("%1\$s", fastest) else ""

    fun probeFastestSummary(fastest: String, latencyMs: Long): String =
        MusicLxText.FASTEST_SUMMARY.replace("%1\$s", fastest).replace("%2\$d", latencyMs.coerceAtLeast(0L).toString())

    fun sanitizeLogMessage(message: String): String =
        message.replace(Regex("(?i)(token|key|cookie|authorization)=([^&\\s]+)"), "$1=***")
            .replace(Regex("(?i)(https?://[^\\s?]+)\\?[^\\s]+"), "$1?***")
            .trim()
            .take(240)

    fun appendLog(current: List<MusicLxLogEntry>, entry: MusicLxLogEntry, capacity: Int = LOG_CAPACITY): List<MusicLxLogEntry> {
        val safe = entry.copy(message = sanitizeLogMessage(entry.message), source = entry.source.take(32))
        val next = current + safe
        val limit = capacity.coerceIn(20, 500)
        return if (next.size > limit) next.takeLast(limit) else next
    }

    fun filterLogs(logs: List<MusicLxLogEntry>, level: String?, query: String = ""): List<MusicLxLogEntry> {
        val q = query.trim().lowercase()
        return logs.filter { entry ->
            (level == null || level.isBlank() || entry.level == level) &&
                (q.isEmpty() || entry.source.lowercase().contains(q) || entry.message.lowercase().contains(q))
        }
    }

    fun logSummary(logs: List<MusicLxLogEntry>): String = MusicLxText.LOGS_SUMMARY
        .replace("%1\$d", logs.size.toString())
        .replace("%2\$d", logs.count { it.level == MusicLxText.LOGS_ERROR }.toString())

    fun logLevels(): List<String> = listOf(MusicLxText.LOGS_ALL, MusicLxText.LOGS_ERROR, MusicLxText.LOGS_WARN)

    fun logLine(entry: MusicLxLogEntry, formatTime: (Long) -> String = { MusicLxRules.formatTime(it) }): String =
        "${formatTime(entry.at)} [${entry.level}] ${entry.source}: ${entry.message}"

    fun deleteConfirm(name: String): String = MusicLxText.DELETE_CONFIRM.replace("%1\$s", name)

    fun importedText(name: String): String = MusicLxText.IMPORTED.replace("%1\$s", name)

    fun importFailedText(reason: String): String = MusicLxText.IMPORT_FAILED.replace("%1\$s", reason)

    fun updateAvailableText(name: String): String = MusicLxText.UPDATE_AVAILABLE.replace("%1\$s", name)

    fun updatedText(version: String): String = MusicLxText.UPDATED.replace("%1\$s", version)

    fun updateFailedText(reason: String): String = MusicLxText.UPDATE_FAILED.replace("%1\$s", reason)

    fun latencyChip(source: String, latencyMs: Long): String =
        MusicLxText.CHIP_LATENCY.replace("%1\$s", source).replace("%2\$d", latencyMs.coerceAtLeast(0L).toString())

    fun scoreSummary(stats: MusicSourceHealthManager.Stats): String =
        statsText(stats.success, stats.failure, stats.avgLatencyMs)

    fun statsSummaryLine(stats: MusicSourceHealthManager.Stats): String =
        successRateText(stats.success, stats.failure, stats.avgLatencyMs)

    fun isBenched(stats: MusicSourceHealthManager.Stats): Boolean = stats.consecutiveFailures >= 3

    fun scoreStatus(stats: MusicSourceHealthManager.Stats): String? = when {
        isBenched(stats) -> MusicLxText.SCORE_BENCHED
        stats.failure > 0 -> MusicLxText.SCORE_FAILED.replace("%1\$d", stats.failure.toString())
        else -> null
    }

    fun maxPoolSize(): Int = LxRuntime.MAX_ENGINES

    fun canEnableMore(enabledCount: Int): Boolean = enabledCount < maxPoolSize()
}

/** R101 持久化：qf_music_lx（模式、优选排除、日志、检测/测速时间）。 */
object MusicLxStore {
    private const val PREFS = "qf_music_lx"
    private const val KEY_JSON = "settings"
    private const val KEY_LOGS = "logs"

    fun load(context: Context): MusicLxSettings {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        return runCatching {
            if (raw.isNullOrBlank()) MusicLxSettings() else {
                val o = JSONObject(raw)
                val excluded = o.optJSONArray("excludedPoolIds")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
                }.orEmpty()
                MusicLxSettings(
                    mode = MusicLxRules.normalizeMode(o.optString("mode", MusicLxRules.MODE_AUTO)),
                    excludedPoolIds = excluded.distinct(),
                    lastCheckAt = o.optLong("lastCheckAt", 0L),
                    lastCheckFingerprint = o.optString("lastCheckFingerprint", ""),
                    lastProbeAt = o.optLong("lastProbeAt", 0L),
                    lastProbeFastest = o.optString("lastProbeFastest", ""),
                    logCapacity = o.optInt("logCapacity", MusicLxRules.LOG_CAPACITY).coerceIn(20, 500),
                )
            }
        }.getOrDefault(MusicLxSettings())
    }

    fun save(context: Context, settings: MusicLxSettings): MusicLxSettings {
        val safe = settings.copy(
            mode = MusicLxRules.normalizeMode(settings.mode),
            excludedPoolIds = settings.excludedPoolIds.filter { it.isNotBlank() }.distinct().take(32),
            logCapacity = settings.logCapacity.coerceIn(20, 500),
        )
        val json = JSONObject().apply {
            put("mode", safe.mode)
            put("excludedPoolIds", JSONArray().apply { safe.excludedPoolIds.forEach { put(it) } })
            put("lastCheckAt", safe.lastCheckAt)
            put("lastCheckFingerprint", safe.lastCheckFingerprint)
            put("lastProbeAt", safe.lastProbeAt)
            put("lastProbeFastest", safe.lastProbeFastest)
            put("logCapacity", safe.logCapacity)
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_JSON, json.toString()).apply()
        return safe
    }

    fun logs(context: Context): List<MusicLxLogEntry> {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LOGS, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                MusicLxLogEntry(
                    at = o.optLong("at", 0L),
                    level = o.optString("level", MusicLxText.LOGS_ALL),
                    source = o.optString("source", ""),
                    message = o.optString("message", ""),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveLogs(context: Context, logs: List<MusicLxLogEntry>, capacity: Int): List<MusicLxLogEntry> {
        val cap = capacity.coerceIn(20, 500)
        val safe = logs.takeLast(cap)
        val arr = JSONArray()
        safe.forEach { e ->
            arr.put(JSONObject().apply {
                put("at", e.at)
                put("level", e.level)
                put("source", e.source)
                put("message", e.message)
            })
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LOGS, arr.toString()).apply()
        return safe
    }

    fun appendLog(context: Context, level: String, source: String, message: String): List<MusicLxLogEntry> {
        val settings = load(context)
        val next = MusicLxRules.appendLog(
            logs(context),
            MusicLxLogEntry(System.currentTimeMillis(), level, source, message),
            settings.logCapacity,
        )
        return saveLogs(context, next, settings.logCapacity)
    }

    fun clearLogs(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_LOGS).apply()
    }

    fun togglePool(context: Context, sourceId: String): MusicLxSettings {
        val current = load(context)
        val nextExcluded = if (sourceId in current.excludedPoolIds) {
            current.excludedPoolIds - sourceId
        } else current.excludedPoolIds + sourceId
        return save(context, current.copy(excludedPoolIds = nextExcluded))
    }

    fun markChecked(context: Context, sources: List<LxJsSource>): MusicLxSettings =
        save(context, load(context).copy(
            lastCheckAt = System.currentTimeMillis(),
            lastCheckFingerprint = MusicLxRules.fingerprint(sources),
        ))

    fun markProbe(context: Context, fastest: String): MusicLxSettings =
        save(context, load(context).copy(lastProbeAt = System.currentTimeMillis(), lastProbeFastest = fastest))
}

/** R101 控制器：只调用既有 LX 运行时握手（不触发搜索/取链网络），并写协议日志。 */
object MusicLxController {
    const val DIR = "lx"

    suspend fun inspect(context: Context): List<MusicLxSourceCheck> {
        val sources = MusicSourceStore.activeSources(context)
        val checks = runCatching { LxRuntime.inspectCompatibility(context).map(MusicLxRules::toSourceCheck) }
            .getOrElse { error ->
                MusicLxStore.appendLog(context, MusicLxText.LOGS_ERROR, "检测", error.message ?: error.javaClass.simpleName)
                emptyList()
            }
        checks.forEach { check ->
            val level = if (check.canPlay) MusicLxText.LOGS_ALL else MusicLxText.LOGS_ERROR
            MusicLxStore.appendLog(
                context, level, check.name,
                "${check.status} · ${check.detail} · ${check.elapsedMs}ms",
            )
        }
        MusicLxStore.markChecked(context, sources)
        return checks
    }

    fun logImport(context: Context, source: LxJsSource, ok: Boolean, message: String) {
        MusicLxStore.appendLog(
            context,
            if (ok) MusicLxText.LOGS_ALL else MusicLxText.LOGS_ERROR,
            source.name.ifBlank { "导入" },
            if (ok) MusicLxRules.importedText(source.name) else MusicLxRules.importFailedText(message),
        )
    }

    fun logProbeEmpty(context: Context) {
        MusicLxStore.appendLog(context, MusicLxText.LOGS_WARN, "测速", MusicLxText.PROBE_EMPTY)
    }

    fun healthStats(context: Context): List<MusicSourceHealthManager.Stats> =
        runCatching { MusicSourceHealthManager.summary(context) }.getOrDefault(emptyList())

    fun logSummary(context: Context): String = MusicLxRules.logSummary(MusicLxStore.logs(context))
}
