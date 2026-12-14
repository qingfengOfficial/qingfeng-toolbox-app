package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray

/**
 * 在线音乐搜索历史（SharedPreferences + JSON 数组，无三方依赖）。
 * 最近 N 条，去重（新搜的顶到最前），支持删除单条 / 清空。
 */
object MusicSearchHistory {

    private const val PREFS = "music_search_history"
    private const val KEY_HISTORY = "history"
    private const val MAX_ITEMS = 20

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 读取搜索历史（最新的在前） */
    fun load(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    /** 记录一次搜索：去重、顶到最前、截断 MAX_ITEMS */
    fun record(context: Context, keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isBlank()) return
        val current = load(context).filter { it != trimmed }
        val updated = listOf(trimmed) + current
        save(context, updated.take(MAX_ITEMS))
    }

    /** 删除单条 */
    fun remove(context: Context, keyword: String) {
        save(context, load(context).filter { it != keyword })
    }

    /** 清空全部 */
    fun clear(context: Context) {
        save(context, emptyList())
    }

    private fun save(context: Context, list: List<String>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_HISTORY, arr.toString()).apply()
    }
}