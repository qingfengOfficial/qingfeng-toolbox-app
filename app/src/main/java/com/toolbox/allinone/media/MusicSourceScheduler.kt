package com.toolbox.allinone.media

import android.content.Context

/**
 * 在线音源统一调度器。
 * 负责把用户偏好、歌曲级成功来源记忆、源健康度、临时熔断和网络并发预算收敛为一个顺序。
 * 它只决定候选尝试次序，不负责取链/播放，避免调度逻辑渗入 UI、预取器和 Media3。
 */
object MusicSourceScheduler {
    data class Decision(
        val source: String,
        val normalizedSource: String,
        val score: Long,
        val coolingDown: Boolean,
        val cooldownRemainingMs: Long,
        val preferred: Boolean,
        val remembered: Boolean,
        /** R117：该候选的脚本是否是该平台的首选（来自平台矩阵），0=首选 1=其它/不参与。 */
        val scriptRank: Int = 1,
    )

    data class Plan<T>(
        val candidates: List<T>,
        val decisions: List<Decision>,
        val maxConcurrentProbes: Int,
    )

    fun <T> plan(
        context: Context,
        songId: Long,
        candidates: List<T>,
        sourceOf: (T) -> String,
        preferredSource: String = MusicPlaybackPreferences.AUTO,
        traceId: String? = null,
    ): Plan<T> {
        if (candidates.isEmpty()) return Plan(emptyList(), emptyList(), 1)

        val labels = candidates.map { MusicPlaybackResolver.platformLabel(sourceOf(it)) }
        val stats = MusicSourceHealthManager.snapshot(context, labels)
        val now = System.currentTimeMillis()
        val preference = preferredSource.takeUnless { it == MusicPlaybackPreferences.AUTO }
            ?.let(MusicPlaybackResolver::platformLabel)
        val remembered = if (preference == null) MusicToggleSourceMemory.get(context, songId) else null

        data class Indexed<T>(val index: Int, val item: T, val decision: Decision)
        val indexed = candidates.mapIndexed { index, candidate ->
            val rawSource = sourceOf(candidate)
            val label = MusicPlaybackResolver.platformLabel(rawSource)
            // R117：同平台内多个脚本在调度里原本完全等价（健康度按平台记），只能靠到达顺序。
            // 这里读「平台矩阵学到的该平台首选脚本」，把同平台的候选分开。
            val scriptRank = MusicSourcePreference.rankOf(context, rawSource, MusicSourcePreference.scriptNameOf(rawSource))
            val health = stats[label] ?: MusicSourceHealthManager.Stats(label)
            val cooling = MusicSourceHealthManager.isCoolingDown(health, now)
            val decision = Decision(
                source = rawSource,
                normalizedSource = label,
                score = MusicSourceHealthManager.score(health),
                coolingDown = cooling,
                cooldownRemainingMs = MusicSourceHealthManager.cooldownRemainingMs(health, now),
                preferred = preference != null && preference == label,
                remembered = remembered != null && remembered == label && !cooling,
                scriptRank = scriptRank,
            )
            Indexed(index, candidate, decision)
        }

        // 明确指定的源仍然先尝试，失败后自动回退；AUTO 则优先歌曲级成功记忆，再优先健康源。
        val sorted = indexed.sortedWith(
            compareByDescending<Indexed<T>> { it.decision.preferred }
                .thenByDescending { it.decision.remembered }
                .thenBy { it.decision.coolingDown }
                .thenBy { it.decision.score }
                // R117：只有同平台候选的 score 相同，这一位才会起作用；跨平台仍由平台健康度决定
                .thenBy { it.decision.scriptRank }
                .thenBy { it.index }
        )
        val maxConcurrent = MusicNetworkPolicy.maxRaceCandidates(context).coerceAtLeast(1)
        MusicLog.trace(
            traceId,
            "scheduler.plan",
            "ready",
            "song=$songId preferred=${preference ?: "AUTO"} remembered=${remembered ?: "none"} candidates=${candidates.size} concurrency=$maxConcurrent order=${sorted.joinToString(" > ") { picked ->
                    val script = MusicSourcePreference.scriptNameOf(picked.decision.source)
                    picked.decision.normalizedSource + (script?.let { "/" + it + if (picked.decision.scriptRank == 0) "(pref)" else "" } ?: "") +
                        if (picked.decision.coolingDown) "(cooldown:${picked.decision.cooldownRemainingMs}ms)" else ""
                }}"
        )
        return Plan(sorted.map { it.item }, sorted.map { it.decision }, maxConcurrent)
    }

    fun recordProbeSuccess(context: Context, source: String, latencyMs: Long, traceId: String? = null) {
        val label = MusicPlaybackResolver.platformLabel(source)
        MusicSourceHealthManager.recordSuccess(context, label, latencyMs)
        // R118：一次成功即把该首选脚本的连续失败清零（"连续"才作数）
        MusicSourcePreference.noteSuccess(context, source)
        MusicLog.trace(traceId, "scheduler.health", "success", "source=$label latency=${latencyMs}ms circuit=closed")
    }

    fun recordProbeFailure(context: Context, source: String, reason: String, traceId: String? = null) {
        val label = MusicPlaybackResolver.platformLabel(source)
        MusicSourceHealthManager.recordFailure(context, label, reason)
        // R118：脚本级信号——首选脚本连续失败到阈值就撤销该平台偏好（健康度仍按平台记，互不干扰）
        val prefRevoked = MusicSourcePreference.noteFailure(context, source, reason)
        if (prefRevoked) {
            MusicLog.trace(
                traceId,
                "scheduler.preference",
                "revoked",
                "platform=$label script=${MusicSourcePreference.scriptNameOf(source)} threshold=${MusicSourcePreference.FAILURE_THRESHOLD} reason=$reason → 回到到达顺序",
            )
        }
        val current = MusicSourceHealthManager.load(context, label)
        MusicLog.trace(
            traceId,
            "scheduler.health",
            if (current.consecutiveFailures >= 2) "cooldown" else "failure",
            "source=$label reason=$reason consecutive=${current.consecutiveFailures} cooldown=${MusicSourceHealthManager.cooldownRemainingMs(current)}ms"
        )
    }

    fun concurrencyLimit(context: Context): Int = MusicNetworkPolicy.maxRaceCandidates(context).coerceAtLeast(1)
}
