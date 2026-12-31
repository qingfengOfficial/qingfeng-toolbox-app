package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONObject
import kotlin.math.abs

/** R100：音效与均衡器（music_sound_*）规则模型。EQ 预设会真实写入系统均衡器；压限/环绕等仅保存配置并如实标注边界。 */
data class MusicSoundPreset(
    val id: String,
    val label: String,
    val gains: List<Float>,
    val summary: String,
)

data class MusicSoundSettings(
    val enabled: Boolean = false,
    val presetId: String = "flat",
    val preampDb: Float = 0f,
    val compressorEnabled: Boolean = false,
    val compressorThresholdDb: Float = -18f,
    val compressorRatio: Float = 3f,
    val compressorKneeDb: Float = 6f,
    val compressorAttackMs: Int = 20,
    val compressorReleaseMs: Int = 180,
    val autoMakeup: Boolean = true,
    val limiterEnabled: Boolean = false,
    val limiterCeilingDb: Float = -1f,
    val surroundEnabled: Boolean = false,
    val surroundLevel: Int = 50,
    val balance: Float = 0f,
    val deviceProfileId: String = "speaker",
    val dynamicMode: String = "gentle",
    val parallelEnabled: Boolean = false,
    val parallelMix: Int = 30,
    val meterEnabled: Boolean = true,
)

data class MusicSoundDeviceProfile(val id: String, val label: String, val recommendedPresetId: String)

object MusicSoundRules {
    const val MIN_PREAMP_DB = -12f
    const val MAX_PREAMP_DB = 12f
    const val THRESHOLD_RANGE_DB = "-40,-18,0"
    const val RATIO_RANGE = "1,3,6"
    const val CEILING_RANGE_DB = "-3,-1,0"
    const val DEFAULT_PRESET_ID = "flat"

    /** 十个十段均衡预设，增益顺序与 [MusicEqualizerPreferences.TARGET_FREQUENCIES_HZ] 一致。 */
    val EQ_PRESETS: List<MusicSoundPreset> = listOf(
        MusicSoundPreset("flat", MusicSoundText.EFFECT_EQ_FLAT, listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("pop", MusicSoundText.EFFECT_EQ_POP, listOf(-1f, 1f, 2f, 3f, 2f, 1f, 0f, 1f, 2f, 2f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("rock", MusicSoundText.EFFECT_EQ_ROCK, listOf(4f, 3f, 2f, 0f, -1f, 0f, 2f, 3f, 4f, 4f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("classical", MusicSoundText.EFFECT_EQ_CLASSICAL, listOf(3f, 2f, 1f, 0f, 0f, 0f, -1f, 1f, 2f, 3f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("electronic", MusicSoundText.EFFECT_EQ_ELECTRONIC, listOf(5f, 4f, 2f, 0f, -1f, 1f, 2f, 3f, 4f, 5f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("jazz", MusicSoundText.EFFECT_EQ_JAZZ, listOf(3f, 2f, 1f, 2f, -1f, -1f, 0f, 1f, 2f, 3f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("soft", MusicSoundText.EFFECT_EQ_SOFT, listOf(-2f, -1f, 0f, 1f, 2f, 2f, 1f, 0f, -1f, -2f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("bass", MusicSoundText.EFFECT_EQ_BASS, listOf(6f, 5f, 4f, 2f, 1f, 0f, -1f, -1f, 0f, 0f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("treble", MusicSoundText.EFFECT_EQ_TREBLE, listOf(-2f, -2f, -1f, 0f, 0f, 1f, 2f, 4f, 5f, 6f), MusicSoundText.EFFECT_EQ_HINT),
        MusicSoundPreset("vocal", MusicSoundText.EFFECT_EQ_VOCAL, listOf(-2f, -1f, 0f, 1f, 3f, 4f, 4f, 2f, 0f, -1f), MusicSoundText.EFFECT_EQ_HINT),
    )

    val DEVICES: List<MusicSoundDeviceProfile> = listOf(
        MusicSoundDeviceProfile("speaker", MusicSoundText.EFFECT_SPEAKER, "flat"),
        MusicSoundDeviceProfile("headphone", MusicSoundText.EFFECT_HEADPHONE, "vocal"),
        MusicSoundDeviceProfile("car", MusicSoundText.EFFECT_CAR, "bass"),
    )

    val DYNAMIC_MODES: List<Pair<String, String>> = listOf(
        "gentle" to MusicSoundText.EFFECT_DYN_GENTLE,
        "loud" to MusicSoundText.EFFECT_DYN_LOUD,
        "night" to MusicSoundText.EFFECT_DYN_NIGHT,
        "vocal" to MusicSoundText.EFFECT_DYN_VOCAL,
        "parallel" to MusicSoundText.EFFECT_DYN_PARALLEL,
    )

    val BRAND_EFFECT_COUNT = 6
    val MODEL_EFFECT_COUNT = 12

    fun presetById(id: String): MusicSoundPreset =
        EQ_PRESETS.firstOrNull { it.id == id } ?: EQ_PRESETS.first()

    fun presetLabel(id: String): String = presetById(id).label

    fun devicesSummary(): String = MusicSoundText.EFFECT_DEVICES
    fun brandsSummary(): String = MusicSoundText.EFFECT_BRANDS.replace("%1\$d", BRAND_EFFECT_COUNT.toString())
    fun modelsSummary(): String = MusicSoundText.EFFECT_MODELS.replace("%1\$d", MODEL_EFFECT_COUNT.toString())

    fun autoMakeupText(settings: MusicSoundSettings): String = if (settings.autoMakeup) {
        MusicSoundText.EFFECT_AUTO_MAKEUP_VALUE.replace("%1\$s", String.format(java.util.Locale.US, "%+.1f dB", makeupDb(settings)))
    } else MusicSoundText.EFFECT_OFF

    fun makeupDb(settings: MusicSoundSettings): Float {
        if (!settings.compressorEnabled || !settings.autoMakeup) return 0f
        val over = (-settings.compressorThresholdDb).coerceAtLeast(0f)
        return (over * (1f - 1f / settings.compressorRatio.coerceAtLeast(1f))).coerceIn(0f, 12f)
    }

    /** 估算输出峰值：用于设置面板提示，不代表真实实时 DSP 电平。 */
    fun estimatedOutputPeakDb(settings: MusicSoundSettings, inputPeakDb: Float = 0f): Float {
        val shifted = inputPeakDb + settings.preampDb + makeupDb(settings)
        val compressed = if (!settings.compressorEnabled) shifted else {
            val threshold = settings.compressorThresholdDb
            if (shifted <= threshold) shifted else threshold + (shifted - threshold) / settings.compressorRatio.coerceAtLeast(1f)
        }
        val limited = if (settings.limiterEnabled) compressed.coerceAtMost(settings.limiterCeilingDb) else compressed
        return limited.coerceIn(-60f, 6f)
    }

    fun meterText(settings: MusicSoundSettings): String = when {
        !settings.meterEnabled -> MusicSoundText.EFFECT_METER_OFF
        !settings.compressorEnabled && !settings.limiterEnabled -> MusicSoundText.EFFECT_METER_IDLE
        else -> MusicSoundText.EFFECT_METER_LIVE
    }

    fun statusSummary(settings: MusicSoundSettings): String = when {
        !settings.enabled -> MusicSoundText.EFFECT_OFF
        settings.compressorEnabled || settings.limiterEnabled -> MusicSoundText.EFFECT_DYNAMICS
        else -> MusicSoundText.EFFECT_IN_USE
    }

    fun presetSummary(settings: MusicSoundSettings): String {
        val p = presetById(settings.presetId)
        return p.label + (if (settings.enabled) " · " + MusicSoundText.EFFECT_IN_USE else "")
    }

    fun matchPresetByGains(gains: List<Float>): MusicSoundPreset? =
        EQ_PRESETS.firstOrNull { preset -> preset.gains.size == gains.size && preset.gains.zip(gains).all { (a, b) -> abs(a - b) < 0.05f } }

    fun clampSettings(settings: MusicSoundSettings): MusicSoundSettings = settings.copy(
        presetId = presetById(settings.presetId).id,
        preampDb = settings.preampDb.coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB),
        compressorThresholdDb = settings.compressorThresholdDb.coerceIn(-40f, 0f),
        compressorRatio = settings.compressorRatio.coerceIn(1f, 20f),
        compressorKneeDb = settings.compressorKneeDb.coerceIn(0f, 24f),
        compressorAttackMs = settings.compressorAttackMs.coerceIn(0, 200),
        compressorReleaseMs = settings.compressorReleaseMs.coerceIn(10, 2000),
        limiterCeilingDb = settings.limiterCeilingDb.coerceIn(-12f, 0f),
        surroundLevel = settings.surroundLevel.coerceIn(0, 100),
        balance = settings.balance.coerceIn(-1f, 1f),
        deviceProfileId = DEVICES.firstOrNull { it.id == settings.deviceProfileId }?.id ?: "speaker",
        dynamicMode = DYNAMIC_MODES.firstOrNull { it.first == settings.dynamicMode }?.first ?: "gentle",
        parallelMix = settings.parallelMix.coerceIn(0, 100),
    )

    fun withPreset(settings: MusicSoundSettings, presetId: String): MusicSoundSettings =
        settings.copy(presetId = presetById(presetId).id, enabled = true)

    fun resetCustom(settings: MusicSoundSettings): MusicSoundSettings = MusicSoundSettings(
        deviceProfileId = settings.deviceProfileId,
        meterEnabled = settings.meterEnabled,
    )

    fun applyToEqualizerPreferences(settings: MusicSoundSettings): MusicEqualizerPreferences.Settings {
        val safe = clampSettings(settings)
        val preset = presetById(safe.presetId)
        val custom = List(MusicEqualizerPreferences.BAND_COUNT) { idx ->
            preset.gains.getOrElse(idx) { 0f }.coerceIn(-MusicEqualizerPreferences.GAIN_LIMIT_DB, MusicEqualizerPreferences.GAIN_LIMIT_DB)
        }
        return MusicEqualizerPreferences.Settings(
            enabled = safe.enabled,
            preset = MusicEqualizerPreferences.PRESET_CUSTOM,
            preampDb = safe.preampDb.coerceIn(-MusicEqualizerPreferences.GAIN_LIMIT_DB, MusicEqualizerPreferences.GAIN_LIMIT_DB),
            customGains = custom,
        )
    }

    fun fromEqualizerPreferences(prefs: MusicEqualizerPreferences.Settings, base: MusicSoundSettings = MusicSoundSettings()): MusicSoundSettings {
        val gains = prefs.effectiveGains()
        val matched = matchPresetByGains(gains)
        return clampSettings(base.copy(
            enabled = prefs.enabled,
            presetId = matched?.id ?: base.presetId,
            preampDb = prefs.preampDb,
        ))
    }
}

/** R100 持久化：qf_music_sound，仅本地偏好，不上传。 */
object MusicSoundStore {
    private const val PREFS = "qf_music_sound"
    private const val KEY_JSON = "settings"

    fun load(context: Context): MusicSoundSettings {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        val base = runCatching {
            if (raw.isNullOrBlank()) MusicSoundSettings() else {
                val o = JSONObject(raw)
                MusicSoundSettings(
                    enabled = o.optBoolean("enabled", false),
                    presetId = o.optString("presetId", MusicSoundRules.DEFAULT_PRESET_ID),
                    preampDb = o.optDouble("preampDb", 0.0).toFloat(),
                    compressorEnabled = o.optBoolean("compressorEnabled", false),
                    compressorThresholdDb = o.optDouble("compressorThresholdDb", -18.0).toFloat(),
                    compressorRatio = o.optDouble("compressorRatio", 3.0).toFloat(),
                    compressorKneeDb = o.optDouble("compressorKneeDb", 6.0).toFloat(),
                    compressorAttackMs = o.optInt("compressorAttackMs", 20),
                    compressorReleaseMs = o.optInt("compressorReleaseMs", 180),
                    autoMakeup = o.optBoolean("autoMakeup", true),
                    limiterEnabled = o.optBoolean("limiterEnabled", false),
                    limiterCeilingDb = o.optDouble("limiterCeilingDb", -1.0).toFloat(),
                    surroundEnabled = o.optBoolean("surroundEnabled", false),
                    surroundLevel = o.optInt("surroundLevel", 50),
                    balance = o.optDouble("balance", 0.0).toFloat(),
                    deviceProfileId = o.optString("deviceProfileId", "speaker"),
                    dynamicMode = o.optString("dynamicMode", "gentle"),
                    parallelEnabled = o.optBoolean("parallelEnabled", false),
                    parallelMix = o.optInt("parallelMix", 30),
                    meterEnabled = o.optBoolean("meterEnabled", true),
                )
            }
        }.getOrDefault(MusicSoundSettings())
        return MusicSoundRules.clampSettings(base)
    }

    fun save(context: Context, settings: MusicSoundSettings): MusicSoundSettings {
        val safe = MusicSoundRules.clampSettings(settings)
        val json = JSONObject().apply {
            put("enabled", safe.enabled)
            put("presetId", safe.presetId)
            put("preampDb", safe.preampDb.toDouble())
            put("compressorEnabled", safe.compressorEnabled)
            put("compressorThresholdDb", safe.compressorThresholdDb.toDouble())
            put("compressorRatio", safe.compressorRatio.toDouble())
            put("compressorKneeDb", safe.compressorKneeDb.toDouble())
            put("compressorAttackMs", safe.compressorAttackMs)
            put("compressorReleaseMs", safe.compressorReleaseMs)
            put("autoMakeup", safe.autoMakeup)
            put("limiterEnabled", safe.limiterEnabled)
            put("limiterCeilingDb", safe.limiterCeilingDb.toDouble())
            put("surroundEnabled", safe.surroundEnabled)
            put("surroundLevel", safe.surroundLevel)
            put("balance", safe.balance.toDouble())
            put("deviceProfileId", safe.deviceProfileId)
            put("dynamicMode", safe.dynamicMode)
            put("parallelEnabled", safe.parallelEnabled)
            put("parallelMix", safe.parallelMix)
            put("meterEnabled", safe.meterEnabled)
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_JSON, json.toString()).apply()
        return safe
    }
}

/** R100 控制器：把音效预设桥接到现有系统均衡器（真实生效）；压限/环绕无 DSP 引擎，只保存配置。 */
object MusicSoundController {
    fun load(context: Context): MusicSoundSettings {
        val saved = MusicSoundStore.load(context)
        val eq = runCatching { MusicEqualizerPreferences.load(context) }.getOrNull()
        return if (eq == null) saved else MusicSoundRules.fromEqualizerPreferences(eq, saved)
    }

    fun apply(context: Context, settings: MusicSoundSettings): MusicSoundSettings {
        val safe = MusicSoundStore.save(context, settings)
        val eq = MusicSoundRules.applyToEqualizerPreferences(safe)
        MusicEqualizerPreferences.save(context, eq)
        MusicEqualizerHub.reapply()
        return safe
    }

    /** 首次进入新面板时把旧均衡器的启用/预设状态同步成音效设置。 */
    fun importFromEqualizer(context: Context): MusicSoundSettings {
        val current = MusicSoundStore.load(context)
        val eq = runCatching { MusicEqualizerPreferences.load(context) }.getOrNull() ?: return current
        return MusicSoundStore.save(context, MusicSoundRules.fromEqualizerPreferences(eq, current))
    }
}
