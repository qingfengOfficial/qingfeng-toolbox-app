package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * R105 不感兴趣原因与反馈管理（music_dislike_* + music_feedback_*）。
 *
 * 自有 Kotlin/SharedPreferences 实现：记录歌曲/歌手不感兴趣原因、到期时间，支持撤销与到期自动恢复；
 * 与每日推荐本地偏好同步，不联网、不接入参考在线接口。
 */
enum class MusicDislikeReason { TRACK, ARTIST, WRONG, QUALITY, TIRED }

enum class MusicFeedbackType { TRACK, ARTIST }

data class MusicFeedbackRecord(
    val type: MusicFeedbackType,
    val key: String,
    val label: String,
    val reason: MusicDislikeReason,
    val createdAt: Long,
    val untilAt: Long,
)

data class DislikeTarget(
    val type: MusicFeedbackType,
    val key: String,
    val label: String,
    val artist: String = "",
)

data class DislikeOption(
    val reason: MusicDislikeReason,
    val label: String,
)

data class FeedbackReconcileResult(
    val prefs: DailyPreferences,
    val records: List<MusicFeedbackRecord>,
    val changed: Boolean,
)

object MusicDislikeRules {
    const val DAY_MS = 24L * 60L * 60L * 1000L

    fun optionsFor(target: DislikeTarget): List<DislikeOption> {
        return if (target.type == MusicFeedbackType.ARTIST) {
            listOf(
                DislikeOption(
                    reason = MusicDislikeReason.ARTIST,
                    label = reasonLabel(MusicDislikeReason.ARTIST, target.artist.ifBlank { target.label }),
                )
            )
        } else {
            listOf(
                DislikeOption(MusicDislikeReason.TRACK, MusicDislikeText.REASON_TRACK),
                DislikeOption(MusicDislikeReason.WRONG, MusicDislikeText.REASON_WRONG),
                DislikeOption(MusicDislikeReason.QUALITY, MusicDislikeText.REASON_QUALITY),
                DislikeOption(MusicDislikeReason.TIRED, MusicDislikeText.REASON_TIRED),
                DislikeOption(MusicDislikeReason.ARTIST, MusicDislikeText.REASON_ARTIST),
            )
        }
    }

    fun reasonLabel(reason: MusicDislikeReason, artist: String = ""): String = when (reason) {
        MusicDislikeReason.TRACK -> MusicDislikeText.REASON_TRACK
        MusicDislikeReason.ARTIST -> if (artist.isBlank()) {
            MusicDislikeText.REASON_ARTIST
        } else {
            String.format(Locale.ROOT, MusicDislikeText.REASON_ARTIST_NAMED, artist.trim())
        }
        MusicDislikeReason.WRONG -> MusicDislikeText.REASON_WRONG
        MusicDislikeReason.QUALITY -> MusicDislikeText.REASON_QUALITY
        MusicDislikeReason.TIRED -> MusicDislikeText.REASON_TIRED
    }

    fun durationDays(reason: MusicDislikeReason, type: MusicFeedbackType): Int = when {
        type == MusicFeedbackType.ARTIST -> 90
        reason == MusicDislikeReason.ARTIST -> 90
        reason == MusicDislikeReason.QUALITY -> 30
        reason == MusicDislikeReason.TIRED -> 30
        else -> 7
    }

    fun newRecord(
        type: MusicFeedbackType,
        key: String,
        label: String,
        reason: MusicDislikeReason,
        nowMs: Long = System.currentTimeMillis(),
    ): MusicFeedbackRecord {
        val days = durationDays(reason, type)
        return MusicFeedbackRecord(
            type = type,
            key = key.trim(),
            label = label.trim(),
            reason = reason,
            createdAt = nowMs,
            untilAt = nowMs + days * DAY_MS,
        ).sanitized()
    }

    fun untilLabel(record: MusicFeedbackRecord, formatter: (Long) -> String = ::defaultUntilFormat): String {
        if (record.untilAt <= 0L) return ""
        return String.format(Locale.ROOT, MusicFeedbackText.UNTIL, formatter(record.untilAt))
    }

    fun defaultUntilFormat(timeMs: Long): String =
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timeMs))

    fun typeLabel(type: MusicFeedbackType): String = when (type) {
        MusicFeedbackType.TRACK -> MusicFeedbackText.TRACKS
        MusicFeedbackType.ARTIST -> MusicFeedbackText.ARTISTS
    }

    fun activeRecords(records: List<MusicFeedbackRecord>, nowMs: Long = System.currentTimeMillis()): List<MusicFeedbackRecord> =
        records.filter { it.untilAt > nowMs }

    /** 到期记录从每日推荐屏蔽集合中移除；没有记录的历史屏蔽项保持不变。 */
    fun reconcile(prefs: DailyPreferences, records: List<MusicFeedbackRecord>, nowMs: Long): FeedbackReconcileResult {
        val active = records.filter { it.untilAt > nowMs }.map { it.sanitized() }
        val expired = records.filter { it.untilAt <= nowMs }
        var nextPrefs = prefs
        expired.forEach { record ->
            nextPrefs = when (record.type) {
                MusicFeedbackType.TRACK -> nextPrefs.copy(blockedTracks = nextPrefs.blockedTracks - record.key)
                MusicFeedbackType.ARTIST -> nextPrefs.copy(
                    blockedArtists = nextPrefs.blockedArtists.filterNot { normalizeDailyName(it) == normalizeDailyName(record.label) }.toSet()
                )
            }
        }
        val safePrefs = nextPrefs.sanitized()
        return FeedbackReconcileResult(
            prefs = safePrefs,
            records = active,
            changed = active.size != records.size || safePrefs != prefs.sanitized(),
        )
    }
}

fun MusicFeedbackRecord.sanitized(): MusicFeedbackRecord = copy(
    key = key.trim(),
    label = label.trim(),
    createdAt = createdAt.coerceAtLeast(0L),
    untilAt = untilAt.coerceAtLeast(0L),
)

object MusicFeedbackStore {
    const val PREFS = "qf_music_feedback"
    const val KEY = "records_json"

    fun load(context: Context): List<MusicFeedbackRecord> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return decode(raw).map { it.sanitized() }
    }

    fun save(context: Context, records: List<MusicFeedbackRecord>): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, encode(records.map { it.sanitized() }))
            .commit()
    }

    fun clear(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY)
            .commit()
    }

    internal fun encode(records: List<MusicFeedbackRecord>): String {
        val array = JSONArray()
        records.forEach { record ->
            array.put(JSONObject().apply {
                put("type", record.type.name)
                put("key", record.key)
                put("label", record.label)
                put("reason", record.reason.name)
                put("createdAt", record.createdAt)
                put("untilAt", record.untilAt)
            })
        }
        return array.toString()
    }

    internal fun decode(raw: String?): List<MusicFeedbackRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val type = runCatching { MusicFeedbackType.valueOf(item.optString("type", "TRACK")) }.getOrNull() ?: continue
                    val reason = runCatching { MusicDislikeReason.valueOf(item.optString("reason", "TRACK")) }
                        .getOrDefault(MusicDislikeReason.TRACK)
                    val key = item.optString("key", "").trim()
                    val label = item.optString("label", "").trim()
                    if (key.isBlank() || label.isBlank()) continue
                    add(
                        MusicFeedbackRecord(
                            type = type,
                            key = key,
                            label = label,
                            reason = reason,
                            createdAt = item.optLong("createdAt", 0L),
                            untilAt = item.optLong("untilAt", 0L),
                        ).sanitized()
                    )
                }
            }.distinctBy { it.type to it.key }.take(300)
        }.getOrDefault(emptyList())
    }
}

/** 反馈写入/撤销时同步每日推荐屏蔽集合与口味偏好，避免多处状态不一致。 */
object MusicFeedbackController {
    fun add(context: Context, record: MusicFeedbackRecord): Boolean {
        val safe = record.sanitized()
        if (safe.key.isBlank() || safe.label.isBlank()) return false
        val existing = MusicFeedbackStore.load(context)
        val nextRecords = existing.filterNot { it.type == safe.type && sameKey(it.key, safe.key) } + safe
        if (!MusicFeedbackStore.save(context, nextRecords)) return false
        var prefs = MusicDailyStore.load(context)
        prefs = when (safe.type) {
            MusicFeedbackType.TRACK -> prefs.copy(blockedTracks = prefs.blockedTracks + safe.key)
            MusicFeedbackType.ARTIST -> prefs.copy(
                blockedArtists = prefs.blockedArtists + safe.label,
                likedArtists = prefs.likedArtists.filterNot { normalizeDailyName(it) == normalizeDailyName(safe.label) }.toSet(),
            )
        }
        if (!MusicDailyStore.save(context, prefs.sanitized())) return false
        if (safe.type == MusicFeedbackType.ARTIST) {
            val taste = MusicTasteStore.load(context)
            val nextTaste = taste.copy(
                likedArtists = taste.likedArtists.filterNot { normalizeDailyName(it) == normalizeDailyName(safe.label) }.toSet()
            ).sanitized()
            MusicTasteStore.save(context, nextTaste)
        }
        return true
    }

    fun undo(context: Context, record: MusicFeedbackRecord): Boolean {
        val existing = MusicFeedbackStore.load(context)
        val remaining = existing.filterNot { it.type == record.type && sameKey(it.key, record.key) }
        if (!MusicFeedbackStore.save(context, remaining)) return false
        val prefs = MusicDailyStore.load(context)
        val nextPrefs = when (record.type) {
            MusicFeedbackType.TRACK -> prefs.copy(blockedTracks = prefs.blockedTracks - record.key)
            MusicFeedbackType.ARTIST -> prefs.copy(
                blockedArtists = prefs.blockedArtists.filterNot { normalizeDailyName(it) == normalizeDailyName(record.label) }.toSet()
            )
        }
        return MusicDailyStore.save(context, nextPrefs.sanitized())
    }

    fun reconcile(context: Context, prefs: DailyPreferences, nowMs: Long = System.currentTimeMillis()): FeedbackReconcileResult {
        val records = MusicFeedbackStore.load(context)
        val result = MusicDislikeRules.reconcile(prefs, records, nowMs)
        if (result.changed) {
            MusicDailyStore.save(context, result.prefs)
            MusicFeedbackStore.save(context, result.records)
        }
        return result
    }

    private fun sameKey(a: String, b: String): Boolean =
        a.trim() == b.trim() || normalizeDailyName(a) == normalizeDailyName(b)
}