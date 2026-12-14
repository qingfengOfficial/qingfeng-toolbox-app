package com.toolbox.allinone.automation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class AutomationRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): List<AutomationRule> = runCatching {
        val array = JSONArray(prefs.getString(KEY_RULES, "[]") ?: "[]")
        buildList {
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { add(fromJson(it).normalized()) }
            }
        }.sortedWith(compareBy<AutomationRule> { it.hour }.thenBy { it.minute }.thenBy { it.id })
    }.getOrDefault(emptyList())

    fun save(rule: AutomationRule): AutomationRule {
        val normalized = rule.normalized()
        val current = load().filterNot { it.id == normalized.id } + normalized
        persist(current)
        return normalized
    }

    fun delete(id: Long) {
        persist(load().filterNot { it.id == id })
    }

    fun setEnabled(id: Long, enabled: Boolean): AutomationRule? {
        val updated = load().firstOrNull { it.id == id }?.copy(enabled = enabled)
        if (updated != null) save(updated)
        return updated
    }

    fun markRun(id: Long, at: Long = System.currentTimeMillis()): AutomationRule? {
        val updated = load().firstOrNull { it.id == id }?.copy(lastRunAt = at)
        if (updated != null) save(updated)
        return updated
    }

    fun newId(): Long {
        val uuid = UUID.randomUUID()
        return uuid.mostSignificantBits xor uuid.leastSignificantBits
    }

    private fun persist(items: List<AutomationRule>) {
        val array = JSONArray()
        items.distinctBy { it.id }.take(MAX_RULES).forEach { array.put(toJson(it)) }
        prefs.edit().putString(KEY_RULES, array.toString()).apply()
    }

    private fun toJson(rule: AutomationRule): JSONObject = JSONObject().apply {
        put("id", rule.id)
        put("name", rule.name)
        put("enabled", rule.enabled)
        put("hour", rule.hour)
        put("minute", rule.minute)
        put("days", JSONArray(rule.repeatDays.sorted()))
        put("action", rule.action.name)
        put("message", rule.message)
        put("route", rule.route)
        put("lastRunAt", rule.lastRunAt)
    }

    private fun fromJson(o: JSONObject): AutomationRule {
        val days = o.optJSONArray("days")?.let { arr ->
            buildSet {
                for (i in 0 until arr.length()) add(arr.optInt(i).takeIf { it in 1..7 } ?: 0)
            }.filter { it in 1..7 }.toSet()
        } ?: emptySet()
        val action = runCatching { AutomationAction.valueOf(o.optString("action", AutomationAction.Notify.name)) }
            .getOrDefault(AutomationAction.Notify)
        return AutomationRule(
            id = o.optLong("id", System.nanoTime()),
            name = o.optString("name", "未命名规则"),
            enabled = o.optBoolean("enabled", true),
            hour = o.optInt("hour", 9),
            minute = o.optInt("minute", 0),
            repeatDays = days,
            action = action,
            message = o.optString("message", "清风工具箱提醒"),
            route = AutomationRoutes.normalize(o.optString("route", "")),
            lastRunAt = o.optLong("lastRunAt", 0L)
        )
    }

    companion object {
        private const val PREFS = "qf_automation"
        private const val KEY_RULES = "rules"
        private const val MAX_RULES = 100
    }
}
