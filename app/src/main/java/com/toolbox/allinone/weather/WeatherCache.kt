package com.toolbox.allinone.weather

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 天气完整数据本地缓存
 *
 * 解决“每次进天气页都是空数据/空白”的问题：
 * 刷新成功后把完整 WeatherData 序列化到 SharedPreferences，
 * 下次进页面先读缓存立即显示（再后台刷新），网络失败/离线时也有上次数据可看。
 */
object WeatherCache {
    private const val PREFS = "weather_cache"
    private const val KEY_DATA = "weather_data"
    private const val KEY_CITY = "weather_city"
    private const val KEY_TIME = "weather_cache_time"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 保存完整天气数据（同步调用，数据量小，毫秒级） */
    fun save(context: Context, data: WeatherData) {
        saveInternal(context, data)
    }

    /** suspend 版本：包 IO 调度，避免主线程 JSON 序列化/SP 写（评审 P1-6） */
    suspend fun saveAsync(context: Context, data: WeatherData) = withContext(Dispatchers.IO) {
        saveInternal(context, data)
    }

    private fun saveInternal(context: Context, data: WeatherData) {
        val obj = JSONObject()
        obj.put("city", cityToJson(data.city))
        obj.put("current", currentToJson(data.current))
        obj.put("hourly", JSONArray().apply { data.hourly.forEach { put(hourlyToJson(it)) } })
        obj.put("daily", JSONArray().apply { data.daily.forEach { put(dailyToJson(it)) } })
        obj.put("alerts", JSONArray().apply { data.alerts.forEach { put(alertToJson(it)) } })
        obj.put("alertsAvailable", data.alertsAvailable)
        obj.put("diagnostics", JSONObject().apply {
            put("sourceLabel", data.diagnostics.sourceLabel)
            put("fallbackUsed", data.diagnostics.fallbackUsed)
            put("degradedSections", JSONArray().apply { data.diagnostics.degradedSections.forEach { put(it) } })
            put("unavailableSections", JSONArray().apply { data.diagnostics.unavailableSections.forEach { put(it) } })
            put("checkedAt", data.diagnostics.checkedAt)
            put("safeMessage", data.diagnostics.safeMessage)
        })
        obj.put("air", data.airQuality?.let { airToJson(it) } ?: JSONObject.NULL)
        obj.put("indices", JSONArray().apply { data.indices.forEach { put(indexToJson(it)) } })
        prefs(context).edit()
            .putString(KEY_DATA, obj.toString())
            .putLong(KEY_TIME, System.currentTimeMillis())
            .apply()
    }

    /** 读取缓存，无缓存返回 null */
    fun load(context: Context): WeatherData? = loadInternal(context)

    /** suspend 版本：包 IO 调度，避免主线程 JSON 解析（评审 P1-6） */
    suspend fun loadAsync(context: Context): WeatherData? = withContext(Dispatchers.IO) {
        loadInternal(context)
    }

    private fun loadInternal(context: Context): WeatherData? {
        val raw = prefs(context).getString(KEY_DATA, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            WeatherData(
                city = cityFromJson(obj.optJSONObject("city")),
                current = currentFromJson(obj.optJSONObject("current")),
                hourly = (obj.optJSONArray("hourly")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i -> hourlyFromJson(arr.optJSONObject(i)) }
                } ?: emptyList()),
                daily = (obj.optJSONArray("daily")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i -> dailyFromJson(arr.optJSONObject(i)) }
                } ?: emptyList()),
                alerts = (obj.optJSONArray("alerts")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i -> alertFromJson(arr.optJSONObject(i)) }
                } ?: emptyList()),
                alertsAvailable = obj.optBoolean("alertsAvailable", false),
                diagnostics = obj.optJSONObject("diagnostics")?.let { diagnostic ->
                    WeatherDiagnostics(
                        sourceLabel = diagnostic.optString("sourceLabel", ""),
                        fallbackUsed = diagnostic.optBoolean("fallbackUsed", false),
                        degradedSections = diagnostic.optJSONArray("degradedSections")?.let { values ->
                            (0 until values.length()).map { values.optString(it) }.filter { it.isNotBlank() }
                        } ?: emptyList(),
                        unavailableSections = diagnostic.optJSONArray("unavailableSections")?.let { values ->
                            (0 until values.length()).map { values.optString(it) }.filter { it.isNotBlank() }
                        } ?: emptyList(),
                        checkedAt = diagnostic.optLong("checkedAt", 0L),
                        safeMessage = diagnostic.optString("safeMessage", ""),
                    )
                } ?: WeatherDiagnostics(),
                airQuality = obj.optJSONObject("air")?.let { airFromJson(it) },
                indices = (obj.optJSONArray("indices")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i -> indexFromJson(arr.optJSONObject(i)) }
                } ?: emptyList())
            )
        } catch (_: Exception) {
            null
        }
    }

    /** 缓存时间戳（用于判断新旧） */
    fun cacheTime(context: Context): Long = prefs(context).getLong(KEY_TIME, 0L)

    // ===== 序列化 =====
    private fun cityToJson(c: CityInfo) = JSONObject().apply {
        put("name", c.name); put("province", c.province); put("adcode", c.adcode)
        put("lat", c.lat); put("lon", c.lon); put("district", c.district)
        put("town", c.town); put("isLocation", c.isLocation)
    }
    private fun cityFromJson(o: JSONObject?) = if (o == null) CityInfo() else CityInfo(
        name = o.optString("name", ""), province = o.optString("province", ""),
        adcode = o.optString("adcode", ""), lat = o.optDouble("lat", 0.0),
        lon = o.optDouble("lon", 0.0), district = o.optString("district", ""),
        town = o.optString("town", ""), isLocation = o.optBoolean("isLocation", false)
    )

    private fun currentToJson(c: CurrentWeather) = JSONObject().apply {
        put("temp", c.temp); put("feelsLike", c.feelsLike); put("condition", c.condition)
        put("icon", c.icon); put("humidity", c.humidity); put("windDir", c.windDir)
        put("windSpeed", c.windSpeed); put("windScale", c.windScale); put("pressure", c.pressure)
        put("visibility", c.visibility); put("cloudCover", c.cloudCover); put("dewPoint", c.dewPoint)
        put("uvIndex", c.uvIndex); put("sunrise", c.sunrise); put("sunset", c.sunset)
        put("observeTime", c.observeTime); put("isValid", c.isValid)
    }
    private fun currentFromJson(o: JSONObject?) = if (o == null) CurrentWeather() else CurrentWeather(
        temp = o.optInt("temp"), feelsLike = o.optInt("feelsLike"), condition = o.optString("condition", "天气待同步"),
        icon = o.optInt("icon"), humidity = o.optInt("humidity"), windDir = o.optString("windDir", ""),
        windSpeed = o.optDouble("windSpeed"), windScale = o.optString("windScale", ""),
        pressure = o.optInt("pressure"), visibility = o.optDouble("visibility"),
        cloudCover = o.optInt("cloudCover"), dewPoint = o.optInt("dewPoint"), uvIndex = o.optInt("uvIndex"),
        sunrise = o.optString("sunrise", ""), sunset = o.optString("sunset", ""),
        observeTime = o.optString("observeTime"),
        isValid = o.optBoolean("isValid", o.optString("observeTime").isNotBlank() && o.optString("condition").isNotBlank())
    )

    private fun hourlyToJson(h: HourlyForecast) = JSONObject().apply {
        put("hour", h.hour); put("temp", h.temp); put("condition", h.condition); put("icon", h.icon)
        put("pop", h.pop); put("windDir", h.windDir); put("windSpeed", h.windSpeed)
        put("humidity", h.humidity); put("pressure", h.pressure); put("windScale", h.windScale)
    }
    private fun hourlyFromJson(o: JSONObject?) = if (o == null) null else HourlyForecast(
        hour = o.optString("hour", "00"), temp = o.optInt("temp"), condition = o.optString("condition", "未知"),
        icon = o.optInt("icon"), pop = o.optInt("pop"), windDir = o.optString("windDir"),
        windSpeed = o.optDouble("windSpeed"), humidity = o.optInt("humidity"),
        pressure = o.optInt("pressure"), windScale = o.optString("windScale")
    )

    private fun dailyToJson(d: DailyForecast) = JSONObject().apply {
        put("date", d.date); put("weekDay", d.weekDay); put("iconDay", d.iconDay); put("iconNight", d.iconNight)
        put("conditionDay", d.conditionDay); put("conditionNight", d.conditionNight)
        put("tempMax", d.tempMax); put("tempMin", d.tempMin); put("pop", d.pop); put("windDir", d.windDir)
        put("windScaleDay", d.windScaleDay); put("windScaleNight", d.windScaleNight)
        put("sunrise", d.sunrise); put("sunset", d.sunset); put("uvIndex", d.uvIndex)
        put("humidity", d.humidity); put("pressure", d.pressure)
    }
    private fun dailyFromJson(o: JSONObject?) = if (o == null) null else DailyForecast(
        date = o.optString("date"), weekDay = o.optString("weekDay"), iconDay = o.optInt("iconDay"),
        iconNight = o.optInt("iconNight"), conditionDay = o.optString("conditionDay"),
        conditionNight = o.optString("conditionNight"), tempMax = o.optInt("tempMax"),
        tempMin = o.optInt("tempMin"), pop = o.optInt("pop"), windDir = o.optString("windDir"),
        windScaleDay = o.optString("windScaleDay"), windScaleNight = o.optString("windScaleNight"),
        sunrise = o.optString("sunrise"), sunset = o.optString("sunset"), uvIndex = o.optInt("uvIndex"),
        humidity = o.optInt("humidity"), pressure = o.optInt("pressure")
    )

    private fun alertToJson(a: WeatherAlert) = JSONObject().apply {
        put("title", a.title); put("level", a.level); put("type", a.type); put("content", a.content)
        put("pubTime", a.pubTime); put("startTime", a.startTime); put("endTime", a.endTime); put("severity", a.severity)
    }
    private fun alertFromJson(o: JSONObject?) = if (o == null) null else WeatherAlert(
        title = o.optString("title"), level = o.optString("level"), type = o.optString("type"),
        content = o.optString("content"), pubTime = o.optString("pubTime"),
        startTime = o.optString("startTime"), endTime = o.optString("endTime"), severity = o.optInt("severity")
    )

    private fun airToJson(a: AirQuality) = JSONObject().apply {
        put("aqi", a.aqi); put("level", a.level); put("category", a.category)
        put("pm25", a.pm25); put("pm10", a.pm10); put("o3", a.o3); put("no2", a.no2)
        put("so2", a.so2); put("co", a.co); put("primaryPollutant", a.primaryPollutant)
        put("description", a.description)
    }
    private fun airFromJson(o: JSONObject?) = if (o == null) null else AirQuality(
        aqi = o.optInt("aqi"), level = o.optString("level", "未知"), category = o.optString("category", "未知"),
        pm25 = o.optDouble("pm25"), pm10 = o.optDouble("pm10"), o3 = o.optDouble("o3"),
        no2 = o.optDouble("no2"), so2 = o.optDouble("so2"), co = o.optDouble("co"),
        primaryPollutant = o.optString("primaryPollutant"), description = o.optString("description")
    )

    private fun indexToJson(i: LifeIndex) = JSONObject().apply {
        put("name", i.name); put("category", i.category); put("level", i.level)
        put("description", i.description); put("icon", i.icon)
    }
    private fun indexFromJson(o: JSONObject?) = if (o == null) null else LifeIndex(
        name = o.optString("name"), category = o.optString("category"), level = o.optInt("level"),
        description = o.optString("description"), icon = o.optString("icon")
    )
}