package com.toolbox.allinone.weather

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 收藏城市：多城市快速切换（英雄区下方 chips 一触切换）。
 * JSON prefs 持久化，上限 8 个；同名城市视为同一城市。
 */
object SavedCities {
    private const val PREFS = "weather_saved_cities"
    private const val KEY = "cities"
    private const val MAX = 8

    data class Saved(
        val name: String,
        val lat: Double,
        val lon: Double,
        val adcode: String = "",
        val province: String = "",
    ) {
        fun toCityInfo(): CityInfo = CityInfo(
            name = name,
            province = province,
            adcode = adcode,
            lat = lat,
            lon = lon,
        )
    }

    fun list(context: Context): List<Saved> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Saved(
                    name = o.optString("name"),
                    lat = o.optDouble("lat"),
                    lon = o.optDouble("lon"),
                    adcode = o.optString("adcode"),
                    province = o.optString("province"),
                )
            }.filter { it.name.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    /** 收藏城市；已存在 / 无坐标 / 满员返回 false（不写入） */
    fun add(context: Context, city: CityInfo): Boolean {
        if (city.name.isBlank() || (city.lat == 0.0 && city.lon == 0.0)) return false
        val all = list(context)
        if (all.any { it.name == city.name }) return false
        if (all.size >= MAX) return false
        save(context, all + Saved(city.name, city.lat, city.lon, city.adcode, city.province))
        return true
    }

    fun remove(context: Context, name: String) {
        save(context, list(context).filter { it.name != name })
    }

    fun contains(context: Context, name: String): Boolean =
        list(context).any { it.name == name }

    private fun save(context: Context, cities: List<Saved>) {
        val arr = JSONArray()
        cities.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("name", s.name)
                    put("lat", s.lat)
                    put("lon", s.lon)
                    put("adcode", s.adcode)
                    put("province", s.province)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }
}
