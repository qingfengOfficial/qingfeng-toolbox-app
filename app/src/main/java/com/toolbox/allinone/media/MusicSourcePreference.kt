package com.toolbox.allinone.media

import android.content.Context

/**
 * R117：把「平台矩阵」学到的结论落成播放侧的同平台排序偏好。
 *
 * 为什么需要：`MusicSourceScheduler.plan` 的健康度是按**平台**记的——JS 候选的 source 是
 * `"QQ · 星澜聚合音源 · JS"` 这样的复合串，`platformLabel()` 会把它解析成 `"QQ"`，
 * 于是同一平台的几个脚本在调度里完全等价，只能靠 `thenBy { it.index }`（到达顺序）决胜负。
 * 谁先回谁赢，跟「谁更靠谱」无关。
 *
 * 矩阵能给出「同平台谁最快、谁根本不行」，这里把它存成：
 *   `pref_QQ = 星澜聚合音源`
 * 调度器在**同平台内**读它排序（跨平台不参与，见 [MusicSourceScheduler.plan] 的排序链注释）。
 *
 * 只存首选一名，不存完整排序：矩阵一次只跑一个样例曲，「第一名」比「第三名」可信得多。
 */
object MusicSourcePreference {

    private const val PREFS = "music_source_pref"
    private const val KEY_PREFIX = "pref_"
    /** 记录写入时刻，便于面板显示「这条偏好是什么时候学的」。 */
    private const val KEY_LEARNED_AT = "learned_at"
    /** R118：超过这个时长视为过期——上游脚本会改、线路会劣化，一周前的相对快慢不可信。 */
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
    /** R118：首选脚本连续失败到这个次数就撤销该平台偏好。 */
    const val FAILURE_THRESHOLD = 2
    private const val KEY_MISS_PREFIX = "miss_"
    private const val KEY_EXPIRED_PREFIX = "expired_"
    /** R119：撤销后留下「这个平台需要重学」的标记，供面板一键重学；播放侧绝不自作主张发请求。 */
    private const val KEY_RELEARN_PREFIX = "relearn_"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 从矩阵结论写入偏好：只写「有首选」的平台，无可用源的平台清掉旧偏好（别拿过期结论排序）。 */
    fun record(context: Context, picks: List<MusicSourceSelfCheck.PlatformPick>): Int {
        if (picks.isEmpty()) return 0
        val editor = prefs(context).edit()
        var written = 0
        picks.forEach { pick ->
            val key = KEY_PREFIX + pick.platformLabel
            if (pick.hasPick) {
                editor.putString(key, pick.sourceName)
                written++
            } else {
                editor.remove(key)
            }
            // R119：新结论取代旧的失效说明与待重学标记
            editor.remove(KEY_RELEARN_PREFIX + pick.platformLabel)
            editor.remove(KEY_EXPIRED_PREFIX + pick.platformLabel)
        }
        editor.putLong(KEY_LEARNED_AT, System.currentTimeMillis())
        editor.apply()
        return written
    }

    /** 该平台的首选脚本名；没学过**或已过期**返回 null（过期即当作没学，回到到达顺序）。 */
    fun best(context: Context, platformLabel: String): String? =
        rawBest(context, platformLabel).takeIf { !isStale(context) }

    /** 不看时效的原始值：面板要能区分「没学过」和「学过但过期了」。 */
    fun rawBest(context: Context, platformLabel: String): String? =
        runCatching { prefs(context).getString(KEY_PREFIX + platformLabel, null) }.getOrNull()

    /** 学到的结论是否已超期（[MAX_AGE_MS]）。 */
    fun isStale(context: Context): Boolean {
        val learnedAt = runCatching { prefs(context).getLong(KEY_LEARNED_AT, 0L) }.getOrDefault(0L)
        if (learnedAt <= 0L) return false
        return System.currentTimeMillis() - learnedAt > MAX_AGE_MS
    }

    /**
     * R118：首选脚本连续失败，自动撤销该平台偏好。
     *
     * 为什么不靠「重跑矩阵」修：矩阵是一次快照，运行时会劣化（上游改脚本、线路抽风）。
     * 播放侧每次探测失败都在这里留下痕迹，首选脚本连续失败 [FAILURE_THRESHOLD] 次就说明这条结论已经过期，
     * 撤销它、回到到达顺序，比继续每首都先试一个坏源强。
     *
     * 只对**该平台首选**生效：非首选脚本失败不写任何状态（不然等于给每个脚本都记一本账）。
     *
     * @return true 表示本次调用刚把偏好撤销掉。
     */
    fun noteFailure(context: Context, sourceLabel: String, reason: String = ""): Boolean {
        val script = scriptNameOf(sourceLabel) ?: return false
        val platform = MusicPlaybackResolver.platformLabel(sourceLabel)
        val current = rawBest(context, platform) ?: return false
        if (current != script) return false
        val key = KEY_MISS_PREFIX + platform + "_" + script
        val prefs = prefs(context)
        val misses = prefs.getInt(key, 0) + 1
        val editor = prefs.edit()
        if (misses < FAILURE_THRESHOLD) {
            editor.putInt(key, misses)
            editor.apply()
            return false
        }
        editor.remove(KEY_PREFIX + platform)
        editor.remove(key)
        editor.putString(KEY_EXPIRED_PREFIX + platform, script + "@" + System.currentTimeMillis() +
            (if (reason.isNotBlank()) " · " + reason.take(40) else ""))
        editor.putLong(KEY_RELEARN_PREFIX + platform, System.currentTimeMillis())
        editor.apply()
        return true
    }

    /** 首选脚本探测成功：把连续失败清零（一次成功不再算「连续」）。 */
    fun noteSuccess(context: Context, sourceLabel: String) {
        val script = scriptNameOf(sourceLabel) ?: return
        val platform = MusicPlaybackResolver.platformLabel(sourceLabel)
        if (rawBest(context, platform) != script) return
        val key = KEY_MISS_PREFIX + platform + "_" + script
        val prefs = prefs(context)
        if (prefs.getInt(key, 0) == 0) return
        prefs.edit().remove(key).apply()
    }

    /** R119：待重学的平台（撤销过、还没重学）。播放侧不发请求，只由面板显式触发。 */
    fun pendingRelearn(context: Context): List<String> =
        MusicSourceSelfCheck.PLATFORM_LABELS.filter { platform ->
            runCatching { prefs(context).getLong(KEY_RELEARN_PREFIX + platform, 0L) }.getOrDefault(0L) > 0L
        }

    /** 某个平台重学完成：清掉待重学标记与失效说明（结论已被新数据取代）。 */
    fun clearRelearn(context: Context, platformLabel: String) {
        prefs(context).edit()
            .remove(KEY_RELEARN_PREFIX + platformLabel)
            .remove(KEY_EXPIRED_PREFIX + platformLabel)
            .apply()
    }

    /** 因连续失败被撤销的平台：「QQ → 星澜聚合音源（2 次失败 · lx_music_url_empty）」；没有返回空列表。 */
    fun expiredNotes(context: Context): List<String> =
        MusicSourceSelfCheck.PLATFORM_LABELS.mapNotNull { platform ->
            val raw = runCatching { prefs(context).getString(KEY_EXPIRED_PREFIX + platform, null) }.getOrNull()
                ?: return@mapNotNull null
            val head = raw.substringBefore("@")
            val tail = raw.substringAfter("@", "").substringAfter(" · ", "")
            platform + " → " + head + "（连续 " + FAILURE_THRESHOLD + " 次失败" +
                (if (tail.isNotBlank()) " · " + tail else "") + "）"
        }

    /**
     * 调度排序键：0 = 该平台首选脚本，1 = 其它。
     *
     * 刻意只压一位不压到底：平台健康度、熔断冷却仍排在它前面（见调度器的排序链），
     * 否则「首选脚本正在冷却」时会被硬拉到最前，白白浪费一轮探测。
     */
    fun rankOf(context: Context, sourceLabel: String, scriptName: String?): Int {
        val name = scriptName?.takeIf { it.isNotBlank() } ?: return 1
        // sourceLabel 可能是平台 id（"tx"）也可能是候选的复合串（"QQ · 星澜聚合音源 · JS"），
        // platformLabel 两种都认，所以统一走它。
        val platform = MusicPlaybackResolver.platformLabel(sourceLabel)
        if (platform != "QQ" && platform != "酷我" && platform != "酷狗" && platform != "网易云" && platform != "咪咕") return 1
        return if (best(context, platform) == name) 0 else 1
    }

    /**
     * 从候选的复合 source 串里切出脚本名：`"QQ · 星澜聚合音源 · JS"` → `"星澜聚合音源"`。
     * 原生/跨源候选（`"QQ · 原生"`、`"酷狗"` 等）切不出三段，返回 null，不参与同平台偏好。
     */
    fun scriptNameOf(source: String): String? {
        val parts = source.split("·").map { it.trim() }
        if (parts.size < 2) return null
        val name = parts[1]
        return name.takeIf { it.isNotBlank() && it != "JS" && it != "原生" }
    }

    /** 面板一行摘要；没学过返回 null。 */
    fun summary(context: Context): String? {
        val learnedAt = runCatching { prefs(context).getLong(KEY_LEARNED_AT, 0L) }.getOrDefault(0L)
        val stale = isStale(context)
        val best = MusicSourceSelfCheck.PLATFORM_LABELS.mapNotNull { label ->
            rawBest(context, label)?.let { label + " " + it + if (stale) "（已过期）" else "" }
        }
        if (best.isEmpty()) return null
        val stamp = if (learnedAt > 0L) {
            java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(learnedAt))
        } else ""
        return "首选源：" + best.joinToString(" · ") + if (stamp.isNotBlank()) "（学于 " + stamp + "）" else ""
    }

    /** 清空：用户手动改主意、或想回到「按到达顺序」。连带清掉失败计数与失效记录。 */
    fun clear(context: Context) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        prefs.all.keys.filter {
            it.startsWith(KEY_PREFIX) || it.startsWith(KEY_MISS_PREFIX) ||
                it.startsWith(KEY_EXPIRED_PREFIX) || it.startsWith(KEY_RELEARN_PREFIX)
        }.forEach { editor.remove(it) }
        MusicSourceSelfCheck.PLATFORM_LABELS.forEach { editor.remove(KEY_PREFIX + it) }
        editor.remove(KEY_LEARNED_AT)
        editor.apply()
    }
}
