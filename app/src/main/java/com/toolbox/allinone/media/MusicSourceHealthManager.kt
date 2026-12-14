package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 轻量级音源健康统计：用于长期自适应，而不是固定写死某个平台永远优先。 */
object MusicSourceHealthManager {
    private const val PREFS = "music_source_health_v1"
    private const val KEY = "stats"

    data class Stats(
        val source: String,
        val success: Int = 0,
        val failure: Int = 0,
        val consecutiveFailures: Int = 0,
        val avgLatencyMs: Long = 0L,
        val lastSuccessAt: Long = 0L,
        val lastFailureAt: Long = 0L,
        val lastFailureReason: String = "",
    )

    fun recordSuccess(context: Context, source: String, latencyMs: Long) {
        update(context, source) { old ->
            val sample = latencyMs.coerceIn(0L, 120_000L)
            // EWMA：最近的网络质量变化更快反映到排序中，且不会因长期历史样本过多而失去响应。
            val avg = if (old.success <= 0) sample
            else ((old.avgLatencyMs * 7L) + sample) / 8L
            old.copy(
                success = (old.success.coerceAtLeast(0) + 1).coerceAtMost(100_000),
                consecutiveFailures = 0,
                avgLatencyMs = avg,
                lastSuccessAt = System.currentTimeMillis(),
            )
        }
    }

    fun recordFailure(context: Context, source: String, reason: String = "resolve_failed") {
        update(context, source) { old ->
            old.copy(
                failure = (old.failure.coerceAtLeast(0) + 1).coerceAtMost(100_000),
                consecutiveFailures = (old.consecutiveFailures + 1).coerceAtMost(100),
                lastFailureAt = System.currentTimeMillis(),
                lastFailureReason = MusicLogSanitizer.sanitize(reason).take(64),
            )
        }
    }

    /** 综合分越低越优：成功率优先，延迟次之，近期连续失败强惩罚。 */
    fun score(stats: Stats): Long {
        val sampleCount = stats.success.coerceAtLeast(0) + stats.failure.coerceAtLeast(0)
        // 未采样来源给中性惩罚，避免“未知源 score=0”永远压过已验证的健康来源。
        if (sampleCount == 0) return 1_200L
        val total = sampleCount.coerceAtLeast(1)
        val failureRate = stats.failure.coerceAtLeast(0) * 100L / total
        val latency = stats.avgLatencyMs.coerceAtMost(9_999L)
        val recentFailurePenalty = when {
            stats.consecutiveFailures >= 4 -> 4_000L
            stats.consecutiveFailures >= 2 -> 1_500L
            stats.lastFailureAt > stats.lastSuccessAt -> 600L
            else -> 0L
        }
        return failureRate * 300L + latency + recentFailurePenalty
    }

    @Deprecated("Use MusicSourceScheduler.plan() so song memory, user preference and circuit state are ranked together")
    fun rank(context: Context, sources: List<String>): List<String> {
        // 一次 read 成 Map 再排序：旧实现在比较器里每个 key 都 load()（prefs 读 + JSON 解析），O(n log n) 次
        val stats = read(context)
        return sources.distinct().sortedWith(
            compareBy<String> { circuitPenalty(stats[it] ?: Stats(source = it)) }
                .thenBy { score(stats[it] ?: Stats(source = it)) }
        )
    }

    /** 最近连续失败的源临时降级，但不是永久拉黑；重新成功后自然回到正常排序。 */
    fun isCoolingDown(stats: Stats, now: Long = System.currentTimeMillis()): Boolean =
        stats.lastFailureAt > stats.lastSuccessAt &&
            stats.consecutiveFailures >= 2 &&
            (now - stats.lastFailureAt).coerceAtLeast(0L) < cooldownMs(stats.consecutiveFailures)

    private fun circuitPenalty(stats: Stats): Long =
        if (isCoolingDown(stats)) 10_000L + stats.consecutiveFailures * 500L else 0L

    private fun cooldownMs(consecutiveFailures: Int): Long = when {
        consecutiveFailures >= 5 -> 5 * 60_000L
        consecutiveFailures >= 4 -> 2 * 60_000L
        else -> 30_000L
    }

    /** 一次读取多个候选的健康快照，调度器不在 comparator 中反复解析 SharedPreferences。 */
    fun snapshot(context: Context, sources: Collection<String>): Map<String, Stats> {
        val stored = read(context)
        return sources.distinct().associateWith { label -> stored[label] ?: Stats(source = label) }
    }

    fun cooldownRemainingMs(stats: Stats, now: Long = System.currentTimeMillis()): Long {
        if (!isCoolingDown(stats, now)) return 0L
        return (cooldownMs(stats.consecutiveFailures) - (now - stats.lastFailureAt)).coerceAtLeast(0L)
    }

    fun load(context: Context, source: String): Stats {
        val all = read(context)
        return all[source] ?: Stats(source = source)
    }

    fun summary(context: Context): List<Stats> = read(context).values.sortedBy { score(it) }

    /** 更新统计（read-modify-write 加锁串行化，防多协程并发丢更新——审查 P2 项） */
    @Synchronized
    private fun update(context: Context, source: String, transform: (Stats) -> Stats) {
        val normalized = source.ifBlank { "未知音源" }
        val all = read(context).toMutableMap()
        all[normalized] = transform(all[normalized] ?: Stats(normalized))
        val arr = JSONArray()
        // 只保留 32 个源，但按“最近活跃”淘汰：旧实现按插入序 take(32) 会砍掉最新加入的源，
        // 导致新音源的成败永远记不上、健康排序对新源失真。
        val keep = if (all.size <= 32) all.values.toList()
        else all.values.sortedByDescending { maxOf(it.lastSuccessAt, it.lastFailureAt) }.take(32)
        keep.forEach { s ->
            arr.put(JSONObject().apply {
                put("source", s.source)
                put("success", s.success)
                put("failure", s.failure)
                put("consecutiveFailures", s.consecutiveFailures)
                put("avgLatencyMs", s.avgLatencyMs)
                put("lastSuccessAt", s.lastSuccessAt)
                put("lastFailureAt", s.lastFailureAt)
                put("lastFailureReason", s.lastFailureReason)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    private fun read(context: Context): Map<String, Stats> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val source = o.optString("source")
                    if (source.isBlank()) continue
                    put(
                        source,
                        Stats(
                            source = source,
                            success = o.optInt("success"),
                            failure = o.optInt("failure"),
                            consecutiveFailures = o.optInt("consecutiveFailures", 0),
                            avgLatencyMs = o.optLong("avgLatencyMs"),
                            lastSuccessAt = o.optLong("lastSuccessAt"),
                            lastFailureAt = o.optLong("lastFailureAt"),
                            lastFailureReason = o.optString("lastFailureReason", ""),
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }
}
