package com.toolbox.allinone.weather

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/**
 * 温度单位偏好（°C / °F）。
 * 设计约束：数据层（API/缓存/模型）一律保持摄氏度不动，只在【显示层】换算——
 * 避免单位污染数据层导致缓存串值、区间条/曲线缩放出错。
 * 状态用 Compose mutableStateOf：切换后所有温度显示立即重组，无需 recreate。
 */
object WeatherUnits {
    private const val PREFS = "weather_units"
    private const val KEY_FAHRENHEIT = "use_fahrenheit"
    private const val KEY_WIND_UNIT = "wind_unit"

    var useFahrenheit by mutableStateOf(false)
        private set

    /** 风速显示单位：kmh（默认，数据层单位）/ ms（米每秒，仅显示层换算）。 */
    var windUnit by mutableStateOf("kmh")
        private set

    /** 进入天气页或设置页时从持久化恢复（幂等，可重复调用） */
    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var changed = false
        if (prefs.contains(KEY_FAHRENHEIT)) {
            useFahrenheit = prefs.getBoolean(KEY_FAHRENHEIT, false)
        } else {
            // 兼容旧版：设置页曾把 temp_unit 写在 toolbox_prefs 但天气页从未读取，首次升级时迁移一次。
            val legacy = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
                .getString("temp_unit", null)
            useFahrenheit = legacy == "fahrenheit"
            if (legacy != null) {
                editor.putBoolean(KEY_FAHRENHEIT, useFahrenheit)
                changed = true
            }
        }
        if (prefs.contains(KEY_WIND_UNIT)) {
            windUnit = if (prefs.getString(KEY_WIND_UNIT, "kmh") == "ms") "ms" else "kmh"
        } else {
            val legacyWind = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
                .getString("wind_unit", null)
            windUnit = if (legacyWind == "ms") "ms" else "kmh"
            if (legacyWind != null) {
                editor.putString(KEY_WIND_UNIT, windUnit)
                changed = true
            }
        }
        if (changed) editor.apply()
    }

    fun setFahrenheit(context: Context, enabled: Boolean) {
        useFahrenheit = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_FAHRENHEIT, enabled).apply()
    }

    fun setWindUnit(context: Context, unit: String) {
        val normalized = if (unit == "ms") "ms" else "kmh"
        windUnit = normalized
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_WIND_UNIT, normalized).apply()
    }

    fun toggle(context: Context) = setFahrenheit(context, !useFahrenheit)

    /** 把数据层的 km/h 换算为当前显示单位；数据无效返回空串，由调用方决定隐藏。 */
    fun windSpeedLabel(kmh: Double): String {
        if (!kmh.isFinite() || kmh < 0.0) return ""
        return if (windUnit == "ms") {
            String.format(java.util.Locale.ROOT, "%.1f m/s", kmh / 3.6)
        } else {
            "${kmh.roundToInt()} km/h"
        }
    }

    /** 单位标记（C/F），给切换按钮显示 */
    fun unitMark(): String = if (useFahrenheit) "F" else "C"

    /** 单位全称（°C/°F），给设置/说明文案 */
    fun unitLabel(): String = if (useFahrenheit) "°F" else "°C"

    /** 摄氏度 → 显示数值（华氏四舍五入到整数度） */
    fun value(c: Int): Int =
        if (useFahrenheit) (c * 9f / 5f + 32f).roundToInt() else c

    /** 摄氏度 → 显示字符串（含度数符） */
    fun temp(c: Int): String = "${value(c)}°"
}
