package com.toolbox.allinone.weather

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 国内两条免 Key 公共天气接口：
 *  1. 综合天气：实时 + 48 小时逐小时 + 15 日逐日 + AQI + 生活指数。
 *  2. 天气预警：按经纬度返回官方预警列表（含中文标题、等级与发布时间）。
 * 只做字段映射；字段缺失时抛错或留空，不伪造。
 */
class PublicWeatherApi(private val getJson: (String) -> JSONObject) {
    @Volatile private var weatherCacheKey: String? = null
    @Volatile private var weatherCacheAt: Long = 0L
    @Volatile private var weatherRootCache: JSONObject? = null
    @Volatile private var alertCacheKey: String? = null
    @Volatile private var alertCacheAt: Long = 0L
    @Volatile private var alertRootCache: JSONObject? = null

    fun weatherUrl(city: CityInfo): String {
        val lon = String.format(Locale.US, "%.5f", city.lon)
        val lat = String.format(Locale.US, "%.5f", city.lat)
        return "https://wrapper.cyapi.cn/v2.7/Y2FpeXVuIGFuZHJpb2QgYXBp/$lon,$lat/weather" +
            "?span=16&alert=true&dailystart=-1&hourlysteps=48&dailysteps=15&lang=zh_CN&version=7.59.0"
    }

    fun alertUrl(city: CityInfo): String {
        val lat = String.format(Locale.US, "%.5f", city.lat)
        val lon = String.format(Locale.US, "%.5f", city.lon)
        return "https://starplucker.cyapi.cn/v3/alert/location?latitude=$lat&longitude=$lon"
    }

    @Synchronized
    fun weatherJson(city: CityInfo): JSONObject {
        require(city.lat.isFinite() && city.lon.isFinite() && (city.lat != 0.0 || city.lon != 0.0)) {
            "天气接口需要有效经纬度"
        }
        val key = String.format(Locale.US, "%.2f,%.2f", city.lat, city.lon)
        val now = System.currentTimeMillis()
        weatherRootCache?.let { cached ->
            if (weatherCacheKey == key && now - weatherCacheAt in 0 until 10L * 60L * 1000L) return cached
        }
        val root = getJson(weatherUrl(city))
        if (!root.optString("status").equals("ok", ignoreCase = true)) {
            throw IllegalStateException("天气接口返回异常状态：${root.optString("status", "未知")}")
        }
        val result = root.optJSONObject("result") ?: throw IllegalStateException("天气接口缺少 result 数据")
        if (result.optJSONObject("realtime") == null) {
            throw IllegalStateException("天气接口缺少 realtime 数据")
        }
        weatherCacheKey = key
        weatherCacheAt = now
        weatherRootCache = root
        return root
    }

    fun current(city: CityInfo): CurrentWeather {
        val root = weatherJson(city)
        val result = root.optJSONObject("result") ?: throw IllegalStateException("天气接口缺少 result 数据")
        val realtime = result.optJSONObject("realtime") ?: throw IllegalStateException("天气接口缺少 realtime 数据")
        val temp = realtime.num("temperature", Double.NaN)
        if (!temp.isFinite() || temp !in -100.0..80.0) {
            throw IllegalStateException("天气接口返回了无效气温")
        }
        val (condition, icon) = skycon(realtime.optString("skycon", ""))
        val wind = realtime.optJSONObject("wind")
        val windSpeed = wind?.num("speed", Double.NaN)?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val windDeg = wind?.num("direction", Double.NaN) ?: Double.NaN
        val uvIndex = realtime.optJSONObject("life_index")?.optJSONObject("ultraviolet")
            ?.optString("index", "")?.toIntOrNull() ?: 0
        val serverTime = root.optLong("server_time", 0L)
        return CurrentWeather(
            temp = temp.toInt(),
            feelsLike = realtime.num("apparent_temperature", temp).let { if (it.isFinite()) it.toInt() else temp.toInt() },
            condition = condition,
            icon = icon,
            humidity = (realtime.num("humidity", 0.0) * 100.0).toInt().coerceIn(0, 100),
            windDir = if (windDeg.isFinite()) WeatherService.degToDir(windDeg.toInt().mod(360)) else "",
            windSpeed = windSpeed,
            windScale = WeatherService.speedToScale(windSpeed),
            pressure = (realtime.num("pressure", 0.0) / 100.0).toInt(),
            visibility = realtime.num("visibility", 0.0).let { if (it.isFinite()) it else 0.0 },
            cloudCover = (realtime.num("cloudrate", 0.0) * 100.0).toInt().coerceIn(0, 100),
            dewPoint = realtime.num("dewpoint", temp).let { if (it.isFinite()) it.toInt() else 0 },
            uvIndex = uvIndex,
            observeTime = if (serverTime > 0L) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(serverTime * 1000L)) else "",
            isValid = true,
        )
    }

    fun hourly(city: CityInfo): List<HourlyForecast> {
        val result = weatherJson(city).optJSONObject("result") ?: return emptyList()
        val hourly = result.optJSONObject("hourly") ?: return emptyList()
        val temperatures = arrayObjects(hourly, "temperature")
        if (temperatures.isEmpty()) return emptyList()
        val skycons = arrayObjects(hourly, "skycon").associateBy { timeKey(it.optString("datetime", "")) }
        val precipitations = arrayObjects(hourly, "precipitation").associateBy { timeKey(it.optString("datetime", "")) }
        val winds = arrayObjects(hourly, "wind").associateBy { timeKey(it.optString("datetime", "")) }
        val humidities = arrayObjects(hourly, "humidity").associateBy { timeKey(it.optString("datetime", "")) }
        val pressures = arrayObjects(hourly, "pressure").associateBy { timeKey(it.optString("datetime", "")) }
        return temperatures.take(24).mapNotNull { item ->
            val key = timeKey(item.optString("datetime", ""))
            val temp = item.num("value", Double.NaN)
            if (!temp.isFinite()) return@mapNotNull null
            val sky = skycon(skycons[key]?.optString("value", "").orEmpty())
            val wind = winds[key]
            val speed = wind?.num("speed", Double.NaN)?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val deg = wind?.num("direction", Double.NaN) ?: Double.NaN
            HourlyForecast(
                hour = if (key.length >= 13) key.substring(11, 13) else "--",
                temp = temp.toInt(),
                condition = sky.first,
                icon = sky.second,
                pop = precipitations[key]?.optInt("probability", 0)?.coerceIn(0, 100) ?: 0,
                windDir = if (deg.isFinite()) WeatherService.degToDir(deg.toInt().mod(360)) else "",
                windSpeed = speed,
                humidity = ((humidities[key]?.num("value", Double.NaN) ?: Double.NaN).takeIf { it.isFinite() }?.times(100.0)?.toInt() ?: 0).coerceIn(0, 100),
                pressure = ((pressures[key]?.num("value", Double.NaN) ?: Double.NaN).takeIf { it.isFinite() }?.div(100.0)?.toInt() ?: 0),
                windScale = WeatherService.speedToScale(speed),
            )
        }
    }

    fun daily(city: CityInfo): List<DailyForecast> {
        val result = weatherJson(city).optJSONObject("result") ?: return emptyList()
        val daily = result.optJSONObject("daily") ?: return emptyList()
        val temperatures = arrayObjects(daily, "temperature")
        if (temperatures.isEmpty()) return emptyList()
        val dayIcons = arrayObjects(daily, "skycon_08h_20h").associateBy { dateKey(it.optString("date", "")) }
        val nightIcons = arrayObjects(daily, "skycon_20h_32h").associateBy { dateKey(it.optString("date", "")) }
        val fallbackIcons = arrayObjects(daily, "skycon").associateBy { dateKey(it.optString("date", "")) }
        val precipitations = arrayObjects(daily, "precipitation").associateBy { dateKey(it.optString("date", "")) }
        val winds = arrayObjects(daily, "wind_08h_20h").ifEmpty { arrayObjects(daily, "wind") }
            .associateBy { dateKey(it.optString("date", "")) }
        val humidities = arrayObjects(daily, "humidity").associateBy { dateKey(it.optString("date", "")) }
        val pressures = arrayObjects(daily, "pressure").associateBy { dateKey(it.optString("date", "")) }
        val uvSeries = daily.optJSONObject("life_index")?.optJSONArray("ultraviolet")
        val uvByDate = HashMap<String, Int>()
        if (uvSeries != null) {
            for (i in 0 until uvSeries.length()) {
                val item = uvSeries.optJSONObject(i) ?: continue
                uvByDate[dateKey(item.optString("date", ""))] = item.optString("index", "").toIntOrNull() ?: 0
            }
        }
        val weekLabels = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return temperatures.take(15).mapIndexedNotNull { index, item ->
            val date = dateKey(item.optString("date", ""))
            if (date.length < 10) return@mapIndexedNotNull null
            val max = item.num("max", Double.NaN)
            val min = item.num("min", Double.NaN)
            if (!max.isFinite() || !min.isFinite()) return@mapIndexedNotNull null
            val daySky = skycon(dayIcons[date]?.optString("value", "") ?: fallbackIcons[date]?.optString("value", "").orEmpty())
            val nightSky = skycon(nightIcons[date]?.optString("value", "") ?: fallbackIcons[date]?.optString("value", "").orEmpty())
            val wind = winds[date]?.optJSONObject("avg")
            val speed = wind?.num("speed", Double.NaN)?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val deg = wind?.num("direction", Double.NaN) ?: Double.NaN
            val calendar = Calendar.getInstance().apply {
                runCatching { time = dateFormat.parse(date) ?: time }
            }
            val week = when (index) {
                0 -> "今天"; 1 -> "明天"; 2 -> "后天"
                else -> weekLabels[calendar.get(Calendar.DAY_OF_WEEK) - 1]
            }
            DailyForecast(
                date = date,
                weekDay = week,
                iconDay = daySky.second,
                iconNight = nightSky.second,
                conditionDay = daySky.first,
                conditionNight = nightSky.first,
                tempMax = max.toInt(),
                tempMin = min.toInt(),
                pop = precipitations[date]?.optInt("probability", 0)?.coerceIn(0, 100) ?: 0,
                windDir = if (deg.isFinite()) WeatherService.degToDir(deg.toInt().mod(360)) else "",
                windScaleDay = WeatherService.speedToScale(speed),
                windScaleNight = WeatherService.speedToScale(speed),
                uvIndex = uvByDate[date] ?: 0,
                humidity = ((humidities[date]?.num("avg", Double.NaN) ?: Double.NaN).takeIf { it.isFinite() }?.times(100.0)?.toInt() ?: 0).coerceIn(0, 100),
                pressure = ((pressures[date]?.num("avg", Double.NaN) ?: Double.NaN).takeIf { it.isFinite() }?.div(100.0)?.toInt() ?: 0),
            )
        }
    }

    fun airQuality(city: CityInfo): AirQuality {
        val realtime = resultOf(city).optJSONObject("realtime") ?: throw IllegalStateException("天气接口缺少 realtime 数据")
        val air = realtime.optJSONObject("air_quality") ?: throw IllegalStateException("天气接口缺少空气质量数据")
        val aqi = air.optJSONObject("aqi")?.optInt("chn", -1) ?: -1
        if (aqi < 0) throw IllegalStateException("天气接口空气质量缺少有效 AQI")
        val category = air.optJSONObject("description")?.optString("chn", "").orEmpty().trim().ifBlank { categoryForAqi(aqi) }
        return AirQuality(
            aqi = aqi,
            level = levelForAqi(aqi),
            category = category,
            pm25 = air.num("pm25", 0.0),
            pm10 = air.num("pm10", 0.0),
            o3 = air.num("o3", 0.0),
            no2 = air.num("no2", 0.0),
            so2 = air.num("so2", 0.0),
            co = air.num("co", 0.0),
            description = "国内 AQI（中国标准）",
        )
    }

    fun lifeIndices(city: CityInfo): List<LifeIndex> {
        val life = resultOf(city).optJSONObject("daily")?.optJSONObject("life_index") ?: return emptyList()
        val mapping = listOf(
            "ultraviolet" to "防晒",
            "dressing" to "穿衣",
            "carWashing" to "洗车",
            "comfort" to "舒适度",
            "coldRisk" to "感冒",
        )
        return mapping.mapNotNull { (key, name) ->
            val first = life.optJSONArray(key)?.optJSONObject(0) ?: return@mapNotNull null
            val desc = first.optString("desc", "").trim()
            if (desc.isBlank()) return@mapNotNull null
            LifeIndex(
                name = name,
                category = desc,
                level = first.optString("index", "0").toIntOrNull() ?: 0,
                description = desc,
            )
        }
    }

    fun alerts(city: CityInfo): List<WeatherAlert> {
        val root = alertJson(city)
        // 该公共接口在没有生效预警时会省略 alerts 字段（只返回 admins 行政区信息）；
        // 有预警时才附带 alerts 数组。因此缺少 alerts 但存在 admins 视为“当前无预警”。
        val arr = root.optJSONArray("alerts") ?: JSONArray()
        val parsed = (0 until arr.length()).mapNotNull { index ->
            val alert = arr.optJSONObject(index) ?: return@mapNotNull null
            val dataArr = alert.optJSONArray("data")
            val data = pickChineseAlertData(dataArr) ?: return@mapNotNull null
            val title = data.optString("title", "").trim().ifBlank { data.optString("text", "").take(40) }
            val content = data.optString("text", "").trim().ifBlank { title }
            if (title.isBlank()) return@mapNotNull null
            val rawLevel = data.optString("level", "").trim().lowercase()
            val level = when {
                rawLevel == "red" || rawLevel == "红色" || title.contains("红色") -> "红色"
                rawLevel == "orange" || rawLevel == "橙色" || title.contains("橙色") -> "橙色"
                rawLevel == "yellow" || rawLevel == "黄色" || title.contains("黄色") -> "黄色"
                rawLevel == "blue" || rawLevel == "蓝色" || title.contains("蓝色") -> "蓝色"
                else -> ""
            }
            val severity = when (level) { "红色" -> 4; "橙色" -> 3; "黄色" -> 2; "蓝色" -> 1; else -> 0 }
            val epoch = alert.optLong("publish_time", 0L)
            val pubTime = if (epoch > 0L) SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(epoch * 1000L)) else ""
            WeatherAlert(
                title = title,
                level = level,
                type = alertTypeOf(title, data.optString("name", "")),
                content = content,
                pubTime = pubTime,
                severity = severity,
            )
        }
        // 同一预警可能在多级发布渠道重复出现：按标题去重，高等级（红/橙/黄/蓝）优先展示
        return parsed.distinctBy { it.title }.sortedByDescending { it.severity }
    }

    @Synchronized
    private fun alertJson(city: CityInfo): JSONObject {
        require(city.lat.isFinite() && city.lon.isFinite() && (city.lat != 0.0 || city.lon != 0.0)) {
            "天气预警接口需要有效经纬度"
        }
        val key = String.format(Locale.US, "%.2f,%.2f", city.lat, city.lon)
        val now = System.currentTimeMillis()
        alertRootCache?.let { cached ->
            if (alertCacheKey == key && now - alertCacheAt in 0 until 10L * 60L * 1000L) return cached
        }
        val root = getJson(alertUrl(city))
        // 正常无预警响应只含 admins；alerts 缺失但 admins 存在是有效响应。
        // 两者都不存在才按异常响应处理，避免把无预警误报成“接口缺少 alerts 数组”。
        if (root.optJSONArray("alerts") == null && root.optJSONArray("admins") == null) {
            throw IllegalStateException("天气预警接口返回格式异常：缺少 alerts 数组")
        }
        alertCacheKey = key
        alertCacheAt = now
        alertRootCache = root
        return root
    }

    private fun resultOf(city: CityInfo): JSONObject =
        weatherJson(city).optJSONObject("result") ?: throw IllegalStateException("天气接口缺少 result 数据")

    private fun arrayObjects(obj: JSONObject, key: String): List<JSONObject> {
        val arr = obj.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    private fun timeKey(datetime: String): String = datetime.take(13)

    private fun dateKey(date: String): String = date.take(10)

    private fun pickChineseAlertData(arr: JSONArray?): JSONObject? {
        if (arr == null || arr.length() == 0) return null
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (item.optString("language_code", "").lowercase().startsWith("zh")) return item
        }
        return arr.optJSONObject(0)
    }

    private fun alertTypeOf(title: String, fallback: String): String {
        val kinds = listOf(
            "暴雨", "暴雪", "寒潮", "大风", "沙尘暴", "高温", "干旱", "雷电", "冰雹", "霜冻",
            "大雾", "霾", "道路结冰", "雷雨大风", "台风", "地质灾害", "森林火险", "空气重污染",
        )
        return kinds.firstOrNull { title.contains(it) } ?: fallback
    }

    private fun categoryForAqi(aqi: Int): String = when {
        aqi <= 50 -> "优"
        aqi <= 100 -> "良"
        aqi <= 150 -> "轻度污染"
        aqi <= 200 -> "中度污染"
        aqi <= 300 -> "重度污染"
        else -> "严重污染"
    }

    private fun levelForAqi(aqi: Int): String = when {
        aqi <= 50 -> "一级"
        aqi <= 100 -> "二级"
        aqi <= 150 -> "三级"
        aqi <= 200 -> "四级"
        aqi <= 300 -> "五级"
        else -> "六级"
    }

    companion object {
        /** 天气现象编码 → 应用内天气文案与图标码。 */
        fun skycon(raw: String): Pair<String, Int> = when (raw.trim().uppercase()) {
            "CLEAR_DAY" -> "晴" to 0
            "CLEAR_NIGHT" -> "晴夜" to 150
            "PARTLY_CLOUDY_DAY" -> "多云" to 2
            "PARTLY_CLOUDY_NIGHT" -> "多云" to 151
            "CLOUDY" -> "阴" to 3
            "LIGHT_HAZE" -> "轻度雾霾" to 45
            "MODERATE_HAZE" -> "中度雾霾" to 45
            "HEAVY_HAZE" -> "重度雾霾" to 45
            "LIGHT_RAIN" -> "小雨" to 61
            "MODERATE_RAIN" -> "中雨" to 63
            "HEAVY_RAIN" -> "大雨" to 65
            "STORM_RAIN" -> "暴雨" to 82
            "FOG" -> "雾" to 45
            "LIGHT_SNOW" -> "小雪" to 71
            "MODERATE_SNOW" -> "中雪" to 73
            "HEAVY_SNOW" -> "大雪" to 75
            "STORM_SNOW" -> "暴雪" to 75
            "DUST" -> "浮尘" to 45
            "SAND" -> "沙尘" to 45
            "WIND" -> "大风" to 3
            else -> "未知" to 2
        }
    }
}

/** org.json 的 optDouble 在此 Android 版本返回 Double?，统一回落为非空值。 */
private fun JSONObject.num(key: String, fallback: Double): Double = optDouble(key, fallback) ?: fallback
