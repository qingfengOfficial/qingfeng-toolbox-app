/*
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * The 10-band virtual equalizer model (31 Hz - 16 kHz target frequencies, presets, preamp and
 * log-frequency interpolation onto the device's native bands) is adapted from MeloX-Android
 * (https://github.com/lladlam/MeloX-Android), file
 * android/app/src/main/kotlin/com/lladlam/melox/playback/MeloXEqualizerController.kt, which in
 * turn follows MeloX (https://github.com/youshen2/MeloX). Copyright remains with the respective
 * upstream authors/contributors. Settings storage and lifecycle are rewritten for the
 * Qingfeng Toolbox playback repository.
 */
package com.toolbox.allinone.media

import android.content.Context
import android.media.audiofx.Equalizer
import kotlin.math.ln

/** Persisted equalizer settings. Disk access is plain SharedPreferences, same as the other music prefs. */
object MusicEqualizerPreferences {
    private const val PREFS = "music_equalizer"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PRESET = "preset"
    private const val KEY_PREAMP = "preamp_db"
    private const val KEY_CUSTOM_PREFIX = "custom_band_"

    const val PRESET_FLAT = "Flat"
    const val PRESET_CUSTOM = "Custom"
    const val GAIN_LIMIT_DB = 12f

    /** Target frequencies of the 10 virtual bands, in Hz. */
    val TARGET_FREQUENCIES_HZ = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1_000f, 2_000f, 4_000f, 8_000f, 16_000f)
    val BAND_COUNT: Int get() = TARGET_FREQUENCIES_HZ.size

    /** Built-in presets (gains in dB for each of the 10 target bands). "Custom" is user editable. */
    val PRESETS: Map<String, FloatArray> = linkedMapOf(
        "Flat" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "Bass" to floatArrayOf(6f, 5f, 4f, 2f, 1f, 0f, -1f, -1f, 0f, 0f),
        "Vocal" to floatArrayOf(-2f, -1f, 0f, 1f, 3f, 4f, 4f, 2f, 0f, -1f),
        "Treble" to floatArrayOf(-2f, -2f, -1f, 0f, 0f, 1f, 2f, 4f, 5f, 6f),
        "Electronic" to floatArrayOf(5f, 4f, 2f, 0f, -1f, 1f, 2f, 3f, 4f, 5f),
        "Rock" to floatArrayOf(4f, 3f, 2f, 0f, -1f, 0f, 2f, 3f, 4f, 4f),
        "Classical" to floatArrayOf(3f, 2f, 1f, 0f, 0f, 0f, -1f, 1f, 2f, 3f),
        PRESET_CUSTOM to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    )

    private val PRESET_LABELS = mapOf(
        "Flat" to "平直",
        "Bass" to "低音增强",
        "Vocal" to "人声",
        "Treble" to "高音增强",
        "Electronic" to "电子",
        "Rock" to "摇滚",
        "Classical" to "古典",
        PRESET_CUSTOM to "自定义",
    )

    fun presetLabel(preset: String): String = PRESET_LABELS[preset] ?: preset

    fun bandLabel(index: Int): String {
        val hz = TARGET_FREQUENCIES_HZ.getOrNull(index) ?: return ""
        return if (hz >= 1_000f) "${(hz / 1_000f).toInt()}kHz" else "${hz.toInt()}Hz"
    }

    data class Settings(
        val enabled: Boolean,
        val preset: String,
        val preampDb: Float,
        val customGains: List<Float>,
    ) {
        /** Gains (dB) of the 10 virtual bands that are currently in effect. */
        fun effectiveGains(): List<Float> =
            if (preset == PRESET_CUSTOM) customGains else (PRESETS[preset] ?: PRESETS.getValue(PRESET_FLAT)).toList()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): Settings {
        val p = prefs(context)
        val rawPreset = p.getString(KEY_PRESET, PRESET_FLAT) ?: PRESET_FLAT
        return Settings(
            enabled = p.getBoolean(KEY_ENABLED, false),
            preset = if (PRESETS.containsKey(rawPreset)) rawPreset else PRESET_FLAT,
            preampDb = p.getFloat(KEY_PREAMP, 0f).coerceIn(-GAIN_LIMIT_DB, GAIN_LIMIT_DB),
            customGains = List(BAND_COUNT) { index ->
                p.getFloat(KEY_CUSTOM_PREFIX + index, 0f).coerceIn(-GAIN_LIMIT_DB, GAIN_LIMIT_DB)
            },
        )
    }

    fun save(context: Context, settings: Settings) {
        val editor = prefs(context).edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putString(KEY_PRESET, settings.preset)
            .putFloat(KEY_PREAMP, settings.preampDb.coerceIn(-GAIN_LIMIT_DB, GAIN_LIMIT_DB))
        settings.customGains.take(BAND_COUNT).forEachIndexed { index, gain ->
            editor.putFloat(KEY_CUSTOM_PREFIX + index, gain.coerceIn(-GAIN_LIMIT_DB, GAIN_LIMIT_DB))
        }
        editor.apply()
    }
}

/**
 * Owns the Android DSP effect attached to the active ExoPlayer audio session.
 *
 * The effect is only created while the equalizer is enabled, so users who never turn it on pay
 * nothing. Devices/outputs that refuse the system effect simply keep playing unprocessed audio.
 */
class MusicEqualizerController(context: Context) {
    private val appContext = context.applicationContext
    private var effect: Equalizer? = null
    private var sessionId = 0
    private var appliedSettings: MusicEqualizerPreferences.Settings? = null

    /** Called whenever ExoPlayer reports (or changes) its audio session id. */
    @Synchronized
    fun attach(newSessionId: Int) {
        if (newSessionId <= 0) return
        if (newSessionId != sessionId) {
            releaseEffect()
            sessionId = newSessionId
        }
        applyLocked(force = true)
    }

    /** Re-reads persisted settings and applies them to the live effect (creating/releasing it as needed). */
    @Synchronized
    fun applySettings(force: Boolean = false) = applyLocked(force)

    private fun applyLocked(force: Boolean) {
        val settings = MusicEqualizerPreferences.load(appContext)
        if (!settings.enabled) {
            releaseEffect()
            return
        }
        if (sessionId <= 0) return
        if (effect == null) {
            effect = runCatching { Equalizer(0, sessionId) }
                .onFailure { MusicLog.w("equalizer", "系统均衡器不可用: ${it.javaClass.simpleName}: ${it.message}") }
                .getOrNull() ?: return
            appliedSettings = null
        }
        if (!force && settings == appliedSettings) return
        val equalizer = effect ?: return
        runCatching {
            val gains = settings.effectiveGains()
            val range = equalizer.bandLevelRange
            repeat(equalizer.numberOfBands.toInt()) { index ->
                val centerHz = equalizer.getCenterFreq(index.toShort()).toFloat() / 1_000f
                val gain = interpolatedGain(centerHz, gains)
                val level = ((gain + settings.preampDb) * 100f).toInt()
                    .coerceIn(range[0].toInt(), range[1].toInt())
                equalizer.setBandLevel(index.toShort(), level.toShort())
            }
            equalizer.enabled = true
            appliedSettings = settings
        }.onFailure {
            MusicLog.w("equalizer", "更新均衡器失败，已释放效果器: ${it.javaClass.simpleName}: ${it.message}")
            releaseEffect()
        }
    }

    @Synchronized
    fun release() {
        releaseEffect()
        sessionId = 0
    }

    private fun releaseEffect() {
        runCatching { effect?.release() }
        effect = null
        appliedSettings = null
    }

    companion object {
        /** Log-frequency interpolation of the 10 virtual band gains at an arbitrary centre frequency. */
        internal fun interpolatedGain(centerHz: Float, gains: List<Float>): Float {
            val targets = MusicEqualizerPreferences.TARGET_FREQUENCIES_HZ
            if (gains.isEmpty()) return 0f
            if (centerHz <= targets.first()) return gains.first()
            if (centerHz >= targets.last()) return gains.getOrElse(targets.lastIndex) { gains.last() }
            val upper = targets.indexOfFirst { it >= centerHz }.coerceAtLeast(1)
            val lower = upper - 1
            val lowerLog = ln(targets[lower])
            val upperLog = ln(targets[upper])
            val fraction = ((ln(centerHz) - lowerLog) / (upperLog - lowerLog)).coerceIn(0f, 1f)
            val lowerGain = gains.getOrElse(lower) { 0f }
            val upperGain = gains.getOrElse(upper) { 0f }
            return lowerGain + (upperGain - lowerGain) * fraction
        }
    }
}

/**
 * Bridge between the playback repository (which owns the ExoPlayer audio session) and the UI sheet.
 * The repository registers its controller here; the sheet calls [reapply] after persisting changes.
 */
object MusicEqualizerHub {
    @Volatile
    var controller: MusicEqualizerController? = null

    fun reapply() {
        controller?.applySettings(force = true)
    }
}
