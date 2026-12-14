package com.toolbox.allinone.widget

import android.content.Context

/** 小组件数据存储抽象。当前复用项目已有 SharedPreferences，避免引入第二套持久化框架。 */
class WidgetDataStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("toolbox_widget_state", Context.MODE_PRIVATE)

    fun putInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    fun putLong(key: String, value: Long) = prefs.edit().putLong(key, value).apply()
    fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()
    fun getInt(key: String, default: Int = 0): Int = prefs.getInt(key, default)
    fun getLong(key: String, default: Long = 0L): Long = prefs.getLong(key, default)
    fun getString(key: String, default: String = ""): String = prefs.getString(key, default) ?: default
}
