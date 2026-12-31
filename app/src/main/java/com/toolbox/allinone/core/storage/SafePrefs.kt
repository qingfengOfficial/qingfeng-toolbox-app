package com.toolbox.allinone.core.storage

import android.content.SharedPreferences

/**
 * 启动/主题/布局等关键路径的 SharedPreferences 安全读取。
 *
 * Android 的 SharedPreferences 在存量 key 类型被旧版本写坏时，直接调用
 * getString/getBoolean/getInt/getFloat/getStringSet 会抛 ClassCastException，
 * 而且往往发生在一进 Activity/Compose 组合阶段，表现为「点图标闪退」。
 * 这些扩展把类型异常降级为默认值，避免单个坏 key 拖垮整个启动路径。
 */
fun SharedPreferences.safeString(key: String, defaultValue: String? = null): String? =
    runCatching { getString(key, defaultValue) }.getOrNull() ?: defaultValue

fun SharedPreferences.safeStringSet(key: String, defaultValue: Set<String> = emptySet()): Set<String> =
    runCatching { getStringSet(key, defaultValue) }.getOrNull()?.toSet() ?: defaultValue

fun SharedPreferences.safeInt(key: String, defaultValue: Int = 0): Int =
    runCatching { getInt(key, defaultValue) }.getOrDefault(defaultValue)

fun SharedPreferences.safeBoolean(key: String, defaultValue: Boolean = false): Boolean =
    runCatching { getBoolean(key, defaultValue) }.getOrDefault(defaultValue)

fun SharedPreferences.safeFloat(key: String, defaultValue: Float = 0f): Float =
    runCatching { getFloat(key, defaultValue) }.getOrDefault(defaultValue)