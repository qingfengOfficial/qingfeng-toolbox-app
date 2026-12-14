package com.toolbox.allinone.health

import android.content.Context

/**
 * 睡眠与 BMI 的轻量本地存储。
 * 这些数据只用于个人记录，不参与诊断，也不上传。
 */
object HealthMetricsStore {
    private const val PREFS = "toolbox_prefs"
    private const val KEY_SLEEP_MINUTES = "health_sleep_minutes"
    private const val KEY_HEIGHT_CM = "health_height_cm"
    private const val KEY_WEIGHT_KG = "health_weight_kg"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun sleepMinutes(context: Context): Int =
        prefs(context).getInt(KEY_SLEEP_MINUTES, 8 * 60).coerceIn(0, 24 * 60)

    fun saveSleepMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_SLEEP_MINUTES, minutes.coerceIn(0, 24 * 60)).apply()
    }

    fun heightCm(context: Context): Float =
        prefs(context).getFloat(KEY_HEIGHT_CM, 170f).coerceIn(80f, 250f)

    fun weightKg(context: Context): Float =
        prefs(context).getFloat(KEY_WEIGHT_KG, 60f).coerceIn(20f, 300f)

    fun saveBody(context: Context, heightCm: Float?, weightKg: Float?) {
        val editor = prefs(context).edit()
        if (heightCm != null && heightCm in 80f..250f) editor.putFloat(KEY_HEIGHT_CM, heightCm)
        if (weightKg != null && weightKg in 20f..300f) editor.putFloat(KEY_WEIGHT_KG, weightKg)
        editor.apply()
    }
}
