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

    var useFahrenheit by mutableStateOf(false)
        private set

    /** 进入天气页时从持久化恢复（幂等，可重复调用） */
    fun init(context: Context) {
        useFahrenheit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_FAHRENHEIT, false)
    }

    fun toggle(context: Context) {
        useFahrenheit = !useFahrenheit
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_FAHRENHEIT, useFahrenheit).apply()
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
