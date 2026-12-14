package com.toolbox.allinone.domain

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 最近操作记录 — 记录用户在工具箱内执行的操作（清理、转换、连接等），
 * 支持查看详情、再次执行、分享、删除。
 */
data class RecentOperation(
    val id: String,
    val timestamp: Long,
    val toolName: String,
    val action: String,
    val detail: String,
    val route: String? = null,
    val iconRoute: String? = null
)

object RecentOperationManager {
    private const val PREFS = "toolbox_prefs"
    private const val KEY = "recent_operations"
    private const val MAX_ENTRIES = 50
    private const val DUPLICATE_WINDOW_MS = 1_200L
    private val df = SimpleDateFormat("HH:mm", Locale.getDefault())

    fun record(context: Context, toolName: String, action: String, detail: String, route: String? = null) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = readAll(context).toMutableList()
        val now = System.currentTimeMillis()
        val latest = list.firstOrNull()
        if (latest != null && latest.route == route && latest.action == action && now - latest.timestamp < DUPLICATE_WINDOW_MS) {
            return
        }
        list.add(0, RecentOperation(
            id = UUID.randomUUID().toString(),
            timestamp = now,
            toolName = toolName,
            action = action,
            detail = detail,
            route = route
        ))
        prefs.edit().putString(KEY, serialize(list.take(MAX_ENTRIES))).apply()
    }

    fun readAll(context: Context): List<RecentOperation> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching { deserialize(raw) }.getOrDefault(emptyList())
    }

    fun remove(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = readAll(context).filterNot { it.id == id }
        prefs.edit().putString(KEY, serialize(list)).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }

    fun formatTime(timestamp: Long): String = df.format(Date(timestamp))

    private fun serialize(list: List<RecentOperation>): String {
        val arr = JSONArray()
        list.forEach { op ->
            arr.put(JSONObject().apply {
                put("id", op.id)
                put("ts", op.timestamp)
                put("tool", op.toolName)
                put("action", op.action)
                put("detail", op.detail)
                op.route?.let { put("route", it) }
            })
        }
        return arr.toString()
    }

    private fun deserialize(raw: String): List<RecentOperation> {
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            RecentOperation(
                id = o.optString("id"),
                timestamp = o.optLong("ts"),
                toolName = o.optString("tool"),
                action = o.optString("action"),
                detail = o.optString("detail"),
                route = o.optString("route").ifBlank { null }
            )
        }
    }
}