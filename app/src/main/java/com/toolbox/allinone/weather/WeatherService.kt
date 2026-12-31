package com.toolbox.allinone.weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Multi-provider weather service.
 * QWeather supplies China-focused extras; Open-Meteo is the keyless fallback;
 * MET Norway adds a keyless global model (sun/UV/day details supplemented by Open-Meteo);
 * Visual Crossing and WeatherAPI.com have dedicated parsers and isolated credentials.
 * Unsupported AQI / alerts / lifestyle data is reported as unavailable, never fabricated.
 */
private data class WeatherAlertFetchResult(
    val alerts: List<WeatherAlert>,
    val available: Boolean,
)

private data class MetNoPoint(
    val epochSeconds: Long,
    val time: java.time.ZonedDateTime,
    val temp: Double,
    val humidity: Int,
    val windSpeed: Double,
    val windDirection: Double,
    val pressure: Double,
    val cloudCover: Int,
    val dewPoint: Double,
    val symbol: String,
    val precipitation: Double,
)

class WeatherService(
    private var apiKeyValue: String = "",
    private var provider: String = "caiyun",
    private var customUrl: String = "",
    private var customKeyParam: String = "key",
    private var customKeyHeader: String = "",
    private var qweatherHost: String = ""
) {
    private val qweatherBase: String
        get() {
            val host = qweatherHost.trim().removePrefix("https://").removePrefix("http://").trimEnd('/')
            return if (host.matches(Regex("[A-Za-z0-9.-]+")) && host.endsWith(".qweatherapi.com")) {
                "https://$host"
            } else {
                "https://devapi.qweather.com"
            }
        }

    /** 国内免 Key 公共天气 + 天气预警接口。 */
    private val publicWeatherApi by lazy {
        PublicWeatherApi { url ->
            getJson(url, userAgent = "QingfengToolbox/${com.toolbox.allinone.core.AppVersion.NAME} (https://github.com/qingfengOfficial/qingfeng-kit)")
        }
    }

    @Volatile private var visualCrossingCacheKey: String? = null
    @Volatile private var visualCrossingCacheAt: Long = 0L
    @Volatile private var visualCrossingCache: JSONObject? = null
    @Volatile private var weatherApiCacheKey: String? = null
    @Volatile private var weatherApiCacheAt: Long = 0L
    @Volatile private var weatherApiCache: JSONObject? = null
    @Volatile private var metNoCacheKey: String? = null
    @Volatile private var metNoCacheAt: Long = 0L
    @Volatile private var metNoCache: JSONObject? = null
    @Volatile private var lastHttpStatus: Int? = null
    @Volatile private var primaryHttpStatus: Int? = null
    @Volatile private var fallbackUsed: Boolean = false
    private val diagnosticLock = Any()
    private val degradedSections = linkedMapOf<String, String>()

    private fun resetDiagnostics() {
        synchronized(diagnosticLock) { degradedSections.clear() }
        fallbackUsed = false
        lastHttpStatus = null
        primaryHttpStatus = null
    }

    private fun safeDiagnostic(message: String?): String {
        var value = message.orEmpty().trim()
        if (apiKeyValue.isNotBlank()) value = value.replace(apiKeyValue, "[已隐藏]")
        value = value.replace(Regex("(?i)(key|token|appid|authorization)=?[^&\\s]+"), "\$1=[已隐藏]")
        value = value.replace(Regex("https?://\\S+"), "天气服务请求")
        return value.take(120).ifBlank { "请求失败" }
    }

    private fun markDegraded(section: String, error: Throwable? = null) {
        synchronized(diagnosticLock) {
            degradedSections[section] = safeDiagnostic(error?.message)
        }
    }

    private fun markFallback(section: String, error: Throwable? = null) {
        fallbackUsed = true
        markDegraded(section, error)
    }

    private fun createDiagnostics(): WeatherDiagnostics {
        val failures = synchronized(diagnosticLock) { degradedSections.toMap() }
        val qweatherCredentials = provider in setOf("auto", "qweather") && apiKeyValue.isNotBlank()
        val unavailable = if (qweatherCredentials || provider == "caiyun") emptyList()
        else listOf("官方天气预警", "生活指数")
        val source = when (provider) {
            "openmeteo" -> "Open-Meteo"
            "metno" -> "MET Norway + Open-Meteo（逐日/AQI）"
            "visualcrossing" -> "Visual Crossing"
            "weatherapi" -> "WeatherAPI.com"
            "caiyun" -> "国内天气接口"
            "custom" -> "自定义接口 + Open-Meteo 预报"
            "auto" -> if (apiKeyValue.isBlank()) "Open-Meteo（自动免 Key）" else if (fallbackUsed) "和风天气 / Open-Meteo 备用" else "和风天气（自动模式）"
            else -> if (fallbackUsed) "和风天气 / Open-Meteo 备用" else "和风天气"
        }
        return WeatherDiagnostics(
            sourceLabel = source,
            fallbackUsed = fallbackUsed,
            degradedSections = failures.keys.toList(),
            unavailableSections = unavailable,
            checkedAt = System.currentTimeMillis(),
            safeMessage = failures.values.firstOrNull().orEmpty(),
        )
    }

    suspend fun testConnection(city: CityInfo): WeatherConnectionTestResult {
        resetDiagnostics()
        val started = System.currentTimeMillis()
        return try {
            require(city.lat.isFinite() && city.lon.isFinite() && (city.lat != 0.0 || city.lon != 0.0)) {
                "请先选择或定位一个有效城市，再测试数据源"
            }
            val current = getCurrentWeather(city)
            if (!current.isValid) throw IllegalStateException("服务返回成功，但没有有效的实时天气数据")
            val diagnostic = createDiagnostics()
            val message = when {
                diagnostic.fallbackUsed -> "主数据源请求未成功，已由 Open-Meteo 备用源取得有效天气；请检查主服务凭据或额度。"
                lastHttpStatus == null -> "接口返回有效数据（本地服务缓存命中或未提供 HTTP 状态）"
                else -> "实时天气接口响应正常"
            }
            WeatherConnectionTestResult(
                success = true,
                sourceLabel = diagnostic.sourceLabel,
                httpStatus = if (diagnostic.fallbackUsed) primaryHttpStatus else lastHttpStatus,
                elapsedMs = System.currentTimeMillis() - started,
                fallbackUsed = diagnostic.fallbackUsed,
                message = message,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            WeatherConnectionTestResult(
                success = false,
                sourceLabel = createDiagnostics().sourceLabel,
                httpStatus = lastHttpStatus,
                elapsedMs = System.currentTimeMillis() - started,
                fallbackUsed = fallbackUsed,
                message = safeDiagnostic(error.message),
            )
        }
    }

    val apiKey: String
        get() = apiKeyValue

    fun setApiKey(key: String) { apiKeyValue = key.trim() }
    fun configureProvider(name: String, url: String = "", keyParam: String = "key", keyHeader: String = "", host: String = "") {
        provider = name.trim().lowercase()
        customUrl = url.trim()
        customKeyParam = keyParam.trim().ifBlank { "key" }
        customKeyHeader = keyHeader.trim()
        qweatherHost = host.trim()
    }

    suspend fun loadAll(city: CityInfo): WeatherData {
        resetDiagnostics()
        return try {
        kotlinx.coroutines.coroutineScope {
            val current = async { getCurrentWeather(city) }
            val hourly = async { getHourlyForecast(city) }
            val daily = async { getDailyForecast(city) }
            val alerts = async { getWeatherAlertsDetailed(city) }
            val air = async { getAirQuality(city) }
            val indices = async { getLifeIndices(city) }
            val currentValue = current.await()
            val hourlyValue = hourly.await()
            val dailyValue = daily.await()
            val alertsValue = alerts.await()
            val airValue = air.await()
            val indicesValue = indices.await()
            if (!currentValue.isValid && hourlyValue.isEmpty() && dailyValue.isEmpty() && alertsValue.alerts.isEmpty() && airValue == null && indicesValue.isEmpty()) {
                throw IllegalStateException("天气数据获取失败，请检查网络或 API 配置")
            }
            WeatherData(
                city = city, current = currentValue, hourly = hourlyValue, daily = dailyValue,
                alerts = alertsValue.alerts, alertsAvailable = alertsValue.available,
                airQuality = airValue, indices = indicesValue, diagnostics = createDiagnostics(),
            )
        }
        } catch (e: Exception) {
            throw e
        }
    }

    suspend fun getCurrentWeather(city: CityInfo): CurrentWeather = withContext(Dispatchers.IO) {
        if (provider == "caiyun") return@withContext publicWeatherApi.current(city)
        if (provider == "metno") {
            return@withContext fetchCurrentFromMetNo(city)
        }
        if (provider == "openmeteo" || (provider == "auto" && apiKeyValue.isBlank())) {
            return@withContext fetchCurrentFromOpenMeteo(city)
        }
        if (provider == "visualcrossing") {
            return@withContext parseVisualCrossingCurrent(getVisualCrossingJson(city))
        }
        if (provider == "weatherapi") {
            return@withContext parseWeatherApiCurrent(getWeatherApiJson(city))
        }
        var primaryFailure: Exception? = null
        try {
            if (provider == "custom") {
                require(customUrl.isNotBlank()) { "请先配置自定义天气 HTTPS 地址" }
                return@withContext parseCurrent(getJson(buildCustomUrl(city), includeCustomAuth = true))
            }
            val url = "${qweatherBase}/v7/weather/now?location=${city.lon},${city.lat}&key=$apiKeyValue"
            val json = getJson(url)
            if (json.optString("code") != "200") {
                throw IllegalStateException("和风天气返回异常状态：${json.optString("code", "未知")}")
            }
            return@withContext parseCurrent(json)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            primaryFailure = error
            primaryHttpStatus = lastHttpStatus
            markFallback("实时天气", error)
        }

        try {
            fetchCurrentFromOpenMeteo(city)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (fallbackFailure: Exception) {
            val failure = IllegalStateException("实时天气获取失败：主服务和备用服务均不可用，请检查网络/API 配置", fallbackFailure)
            markDegraded("实时天气", fallbackFailure)
            primaryFailure?.let { failure.addSuppressed(it) }
            throw failure
        }
    }

    suspend fun getHourlyForecast(city: CityInfo): List<HourlyForecast> = withContext(Dispatchers.IO) {
        if (provider == "caiyun") return@withContext publicWeatherApi.hourly(city)
        if (provider == "metno") return@withContext fetchHourlyFromMetNo(city)
        if (provider == "openmeteo" || provider == "custom" || (provider == "auto" && apiKeyValue.isBlank())) return@withContext fetchHourlyFromOpenMeteo(city)
        if (provider == "visualcrossing") return@withContext parseVisualCrossingHourly(getVisualCrossingJson(city))
        if (provider == "weatherapi") return@withContext parseWeatherApiHourly(getWeatherApiJson(city))
        try {
            val url = "${qweatherBase}/v7/weather/24h?location=${city.lon},${city.lat}&key=$apiKeyValue"
            val json = getJson(url)
            if (json.optString("code") != "200") {
                throw IllegalStateException("和风天气逐小时接口返回异常状态：${json.optString("code", "未知")}")
            }
            run {
                val arr = json.optJSONArray("hourly") ?: throw IllegalStateException("和风天气逐小时响应缺少 hourly 数据")
                (0 until arr.length()).map { i ->
                    val h = arr.optJSONObject(i) ?: return@map null
                    val fxTime = h.optString("fxTime", "")
                    HourlyForecast(
                        hour = if (fxTime.length >= 13) fxTime.substring(11, 13) else "00",
                        temp = h.optInt("temp", 0),
                        condition = h.optString("text", "未知"),
                        icon = h.optInt("icon", 0),
                        pop = h.optInt("pop", 0),
                        windDir = h.optString("windDir", ""),
                        windSpeed = h.optDouble("windSpeed", 0.0),
                        humidity = h.optInt("humidity", 0),
                        pressure = h.optInt("pressure", 0)
                    )
                }.filterNotNull()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            markFallback("逐小时预报", e)
            try {
                fetchHourlyFromOpenMeteo(city)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (fallbackError: Exception) {
                markDegraded("逐小时预报", fallbackError)
                emptyList()
            }
        }
    }

    suspend fun getDailyForecast(city: CityInfo): List<DailyForecast> = withContext(Dispatchers.IO) {
        if (provider == "caiyun") return@withContext publicWeatherApi.daily(city)
        if (provider == "metno") return@withContext fetchDailyFromMetNo(city)
        if (provider == "openmeteo" || provider == "custom" || (provider == "auto" && apiKeyValue.isBlank())) return@withContext fetchDailyFromOpenMeteo(city)
        if (provider == "visualcrossing") return@withContext parseVisualCrossingDaily(getVisualCrossingJson(city))
        if (provider == "weatherapi") return@withContext parseWeatherApiDaily(getWeatherApiJson(city))
        try {
            val url = "${qweatherBase}/v7/weather/7d?location=${city.lon},${city.lat}&key=$apiKeyValue"
            val json = getJson(url)
            if (json.optString("code") != "200") {
                throw IllegalStateException("和风天气逐日接口返回异常状态：${json.optString("code", "未知")}")
            }
            run {
                val arr = json.optJSONArray("daily") ?: throw IllegalStateException("和风天气逐日响应缺少 daily 数据")
                (0 until arr.length()).map { i ->
                    val d = arr.optJSONObject(i) ?: return@map null
                    val wd = arrayOf("周日","周一","周二","周三","周四","周五","周六")
                    val cal = java.util.Calendar.getInstance()
                    cal.add(java.util.Calendar.DAY_OF_MONTH, i)
                    DailyForecast(
                        date = d.optString("fxDate", ""),
                        weekDay = if (i < 3) arrayOf("今天","明天","后天")[i] else wd[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1],
                        iconDay = d.optInt("iconDay", 0),
                        iconNight = d.optInt("iconNight", 0),
                        conditionDay = d.optString("textDay", ""),
                        conditionNight = d.optString("textNight", ""),
                        tempMax = d.optInt("tempMax", 0),
                        tempMin = d.optInt("tempMin", 0),
                        pop = d.optInt("pop", 0),
                        windDir = d.optString("windDirDay", ""),
                        windScaleDay = d.optString("windScaleDay", ""),
                        windScaleNight = d.optString("windScaleNight", ""),
                        sunrise = d.optString("sunrise", ""),
                        sunset = d.optString("sunset", ""),
                        uvIndex = d.optInt("uvIndex", 0),
                        humidity = d.optInt("humidity", 0),
                        pressure = d.optInt("pressure", 0)
                    )
                }.filterNotNull()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            markFallback("逐日预报", e)
            try {
                fetchDailyFromOpenMeteo(city)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (fallbackError: Exception) {
                markDegraded("逐日预报", fallbackError)
                emptyList()
            }
        }
    }

    suspend fun getAirQuality(city: CityInfo): AirQuality? = withContext(Dispatchers.IO) {
        if (provider == "caiyun") {
            return@withContext try {
                publicWeatherApi.airQuality(city)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                markDegraded("空气质量", error)
                null
            }
        }
        if (provider in setOf("auto", "qweather") && apiKeyValue.isNotBlank()) {
            try {
                val url = "${qweatherBase}/v7/air/now?location=${city.lon},${city.lat}&key=$apiKeyValue"
                val json = getJson(url)
                if (json.optString("code") != "200") {
                    throw IllegalStateException("和风天气空气质量接口返回异常状态：${json.optString("code", "未知")}")
                }
                val now = json.optJSONObject("now") ?: throw IllegalStateException("空气质量响应缺少 now 数据")
                val aqi = now.optInt("aqi", -1)
                val level = now.optString("level", "").trim()
                val category = now.optString("category", "").trim()
                // Do not turn a malformed/partial response into a reassuring "优" result.
                if (aqi < 0 || level.isBlank() || category.isBlank()) throw IllegalStateException("空气质量响应缺少有效 AQI、等级或类别")
                return@withContext AirQuality(
                    aqi = aqi,
                    level = level,
                    category = category,
                    pm25 = now.optDouble("pm2p5", 0.0),
                    pm10 = now.optDouble("pm10", 0.0),
                    o3 = now.optDouble("o3", 0.0),
                    no2 = now.optDouble("no2", 0.0),
                    so2 = now.optDouble("so2", 0.0),
                    co = now.optDouble("co", 0.0),
                    primaryPollutant = now.optString("primary", ""),
                    description = "和风天气 AQI",
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                markDegraded("空气质量", error)
            }
        }
        // Keyless providers use Open-Meteo's air-quality endpoint. This is a US EPA AQI,
        // not the Chinese AQI used by QWeather, so the model records the source explicitly.
        try {
            fetchOpenMeteoAirQuality(city)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            markDegraded("空气质量", error)
            null
        }
    }

    /** Compatibility list API; use [getWeatherAlertsDetailed] when success vs. no-alerts matters. */
    suspend fun getWeatherAlerts(city: CityInfo): List<WeatherAlert> = getWeatherAlertsDetailed(city).alerts

    private suspend fun getWeatherAlertsDetailed(city: CityInfo): WeatherAlertFetchResult = withContext(Dispatchers.IO) {
        if (provider == "caiyun") {
            return@withContext try {
                WeatherAlertFetchResult(publicWeatherApi.alerts(city), available = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                markDegraded("官方天气预警", error)
                WeatherAlertFetchResult(emptyList(), available = false)
            }
        }
        if (provider !in setOf("auto", "qweather") || apiKeyValue.isBlank()) {
            return@withContext WeatherAlertFetchResult(emptyList(), available = false)
        }
        try {
            val url = "${qweatherBase}/v7/warning/now?location=${city.lon},${city.lat}&key=$apiKeyValue"
            val json = getJson(url)
            if (json.optString("code") != "200") {
                markDegraded("官方天气预警", IllegalStateException("和风天气预警接口返回异常状态：${json.optString("code", "未知")}"))
                return@withContext WeatherAlertFetchResult(emptyList(), available = false)
            }
            // A missing warning array is an incomplete response; an actual empty array means no warnings.
            val arr = json.optJSONArray("warning") ?: run {
                markDegraded("官方天气预警", IllegalStateException("预警响应缺少 warning 数组"))
                return@withContext WeatherAlertFetchResult(emptyList(), available = false)
            }
            val parsed = (0 until arr.length()).mapNotNull { i ->
                val warning = arr.optJSONObject(i) ?: return@mapNotNull null
                val levelText = warning.optString("severity", "未知")
                val severity = when (levelText) {
                    "红色" -> 4; "橙色" -> 3; "黄色" -> 2; "蓝色" -> 1
                    else -> 0
                }
                WeatherAlert(
                    title = warning.optString("title", ""),
                    level = levelText,
                    type = warning.optString("typeName", ""),
                    content = warning.optString("text", ""),
                    pubTime = warning.optString("pubTime", ""),
                    startTime = warning.optString("startTime", ""),
                    endTime = warning.optString("endTime", ""),
                    severity = severity,
                )
            }
            WeatherAlertFetchResult(parsed, available = true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            markDegraded("官方天气预警", error)
            WeatherAlertFetchResult(emptyList(), available = false)
        }
    }

    suspend fun getLifeIndices(city: CityInfo): List<LifeIndex> = withContext(Dispatchers.IO) {
        if (provider == "caiyun") {
            return@withContext try {
                publicWeatherApi.lifeIndices(city)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                markDegraded("生活指数", error)
                emptyList()
            }
        }
        if (provider !in setOf("auto", "qweather") || apiKeyValue.isBlank()) return@withContext emptyList()
        try {
            val url = "${qweatherBase}/v7/indices/1d?type=1,2,3,4,5,6,7,8&location=${city.lon},${city.lat}&key=$apiKeyValue"
            val json = getJson(url)
            if (json.optString("code") != "200") {
                throw IllegalStateException("和风天气生活指数接口返回异常状态：${json.optString("code", "未知")}")
            }
            val arr = json.optJSONArray("daily") ?: throw IllegalStateException("生活指数响应缺少 daily 数据")
            (0 until arr.length()).map { i ->
                    val idx = arr.optJSONObject(i) ?: return@map null
                    LifeIndex(
                        name = idx.optString("name", ""),
                        category = idx.optString("category", ""),
                        level = idx.optInt("level", 0),
                        description = idx.optString("text", "")
                    )
                }.filterNotNull()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            markDegraded("生活指数", error)
            emptyList()
        }
    }

    /** 搜索城市 */
    suspend fun searchCity(query: String): List<CityInfo> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            if (provider == "openmeteo" || provider == "metno" || provider == "visualcrossing" || provider == "caiyun" || provider == "custom" || (provider == "auto" && apiKeyValue.isBlank())) {
                return@withContext searchCityOpenMeteo(encoded)
            }
            if (provider == "weatherapi") return@withContext searchCityWeatherApi(encoded)
            val url = "${qweatherBase}/v2/city/lookup?location=$encoded&key=$apiKeyValue&number=20"
            val json = getJson(url)
            if (json.optString("code") == "200") {
                val arr = json.optJSONArray("location") ?: return@withContext emptyList()
                (0 until arr.length()).map { i ->
                    val c = arr.optJSONObject(i) ?: return@map null
                    CityInfo(
                        name = c.optString("name", ""),
                        province = c.optString("admin1", ""),
                        adcode = c.optString("id", ""),
                        lat = c.optDouble("lat", 0.0),
                        lon = c.optDouble("lon", 0.0),
                        district = c.optString("adm2", "")
                    )
                }.filterNotNull()
            } else emptyList()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (provider == "auto") runCatching { searchCityOpenMeteo(URLEncoder.encode(query.trim(), "UTF-8")) }.getOrDefault(emptyList())
            else emptyList()
        }
    }

    private fun searchCityOpenMeteo(encodedQuery: String): List<CityInfo> {
        val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=20&language=zh&format=json"
        val geo = getJson(geoUrl)
        val results = geo.optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { i ->
            val item = results.optJSONObject(i) ?: return@mapNotNull null
            val lat = item.optDouble("latitude", Double.NaN)
            val lon = item.optDouble("longitude", Double.NaN)
            val name = item.optString("name", "").trim()
            if (!lat.isFinite() || !lon.isFinite() || name.isBlank()) return@mapNotNull null
            CityInfo(
                name = name,
                province = item.optString("admin1", item.optString("country", "")),
                adcode = item.optString("id", ""),
                lat = lat,
                lon = lon,
                district = item.optString("admin2", "")
            )
        }
    }

    /** WeatherAPI.com forecast.json supplies current conditions and up to three forecast days. */
    @Synchronized
    private fun getWeatherApiJson(city: CityInfo): JSONObject {
        require(apiKeyValue.isNotBlank()) { "请先配置 WeatherAPI.com API Key" }
        val location = String.format(java.util.Locale.US, "%.5f,%.5f", city.lat, city.lon)
        val cacheKey = "$location:${apiKeyValue.hashCode()}"
        val cached = weatherApiCache
        val age = System.currentTimeMillis() - weatherApiCacheAt
        if (cached != null && weatherApiCacheKey == cacheKey && age in 0 until 15L * 60L * 1000L) return cached

        val encodedKey = URLEncoder.encode(apiKeyValue, "UTF-8")
        val url = "https://api.weatherapi.com/v1/forecast.json?key=$encodedKey&q=$location&days=3&aqi=no&alerts=no&lang=zh"
        val result = getJson(url)
        if (result.optJSONObject("current") == null || result.optJSONObject("forecast") == null) {
            throw IllegalStateException("WeatherAPI.com 响应缺少 current 或 forecast 数据")
        }
        weatherApiCacheKey = cacheKey
        weatherApiCacheAt = System.currentTimeMillis()
        weatherApiCache = result
        return result
    }

    private fun searchCityWeatherApi(encodedQuery: String): List<CityInfo> {
        require(apiKeyValue.isNotBlank()) { "请先配置 WeatherAPI.com API Key" }
        val key = URLEncoder.encode(apiKeyValue, "UTF-8")
        val json = getJsonArray("https://api.weatherapi.com/v1/search.json?key=$key&q=$encodedQuery&lang=zh")
        return (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val lat = item.optDouble("lat", Double.NaN)
            val lon = item.optDouble("lon", Double.NaN)
            val name = item.optString("name", "").trim()
            if (!lat.isFinite() || !lon.isFinite() || name.isBlank()) return@mapNotNull null
            CityInfo(
                name = name,
                province = item.optString("region", item.optString("country", "")),
                adcode = item.optString("id", ""),
                lat = lat,
                lon = lon,
                district = item.optString("country", ""),
            )
        }
    }

    private fun parseWeatherApiCurrent(root: JSONObject): CurrentWeather {
        val current = root.optJSONObject("current") ?: throw IllegalStateException("WeatherAPI.com 缺少 current")
        val condition = current.optJSONObject("condition") ?: JSONObject()
        val temp = current.optDouble("temp_c", Double.NaN)
        if (!temp.isFinite() || temp !in -100.0..80.0) throw IllegalStateException("WeatherAPI.com 返回了无效气温")
        val day = current.optInt("is_day", 1) == 1
        val forecastDay = root.optJSONObject("forecast")?.optJSONArray("forecastday")?.optJSONObject(0)
        val astro = forecastDay?.optJSONObject("astro")
        val windDegrees = current.optDouble("wind_degree", Double.NaN)
        return CurrentWeather(
            temp = temp.toInt(),
            feelsLike = current.optDouble("feelslike_c", temp).toInt(),
            condition = weatherApiCondition(condition.optInt("code", -1), condition.optString("text", "")),
            icon = weatherApiIcon(condition.optInt("code", -1), day),
            humidity = current.optInt("humidity", 0).coerceIn(0, 100),
            windDir = if (windDegrees.isFinite()) degToDir(windDegrees.toInt().mod(360)) else current.optString("wind_dir", ""),
            windSpeed = current.optDouble("wind_kph", 0.0).coerceAtLeast(0.0),
            windScale = speedToScale(current.optDouble("wind_kph", 0.0).coerceAtLeast(0.0)),
            pressure = current.optDouble("pressure_mb", 0.0).toInt(),
            visibility = current.optDouble("vis_km", 0.0),
            cloudCover = current.optInt("cloud", 0).coerceIn(0, 100),
            dewPoint = current.optDouble("dewpoint_c", temp).toInt(),
            uvIndex = current.optDouble("uv", 0.0).toInt(),
            sunrise = astro?.optString("sunrise", "")?.take(5).orEmpty(),
            sunset = astro?.optString("sunset", "")?.take(5).orEmpty(),
            observeTime = current.optString("last_updated", ""),
            isValid = true,
        )
    }

    private fun parseWeatherApiHourly(root: JSONObject): List<HourlyForecast> {
        val currentEpoch = root.optJSONObject("current")?.optLong("last_updated_epoch", 0L) ?: 0L
        val days = root.optJSONObject("forecast")?.optJSONArray("forecastday") ?: return emptyList()
        val values = ArrayList<HourlyForecast>(24)
        for (dayIndex in 0 until days.length()) {
            val hours = days.optJSONObject(dayIndex)?.optJSONArray("hour") ?: continue
            for (hourIndex in 0 until hours.length()) {
                val hour = hours.optJSONObject(hourIndex) ?: continue
                val epoch = hour.optLong("time_epoch", 0L)
                if (currentEpoch > 0L && epoch > 0L && epoch < currentEpoch) continue
                val condition = hour.optJSONObject("condition") ?: JSONObject()
                val code = condition.optInt("code", -1)
                val degrees = hour.optDouble("wind_degree", Double.NaN)
                values += HourlyForecast(
                    hour = hour.optString("time", "").takeLast(5).ifBlank { "--:--" },
                    temp = hour.optDouble("temp_c", 0.0).toInt(),
                    condition = weatherApiCondition(code, condition.optString("text", "")),
                    icon = weatherApiIcon(code, hour.optInt("is_day", 1) == 1),
                    pop = hour.optInt("chance_of_rain", 0).coerceIn(0, 100),
                    windDir = if (degrees.isFinite()) degToDir(degrees.toInt().mod(360)) else hour.optString("wind_dir", ""),
                    windSpeed = hour.optDouble("wind_kph", 0.0).coerceAtLeast(0.0),
                    humidity = hour.optInt("humidity", 0).coerceIn(0, 100),
                    pressure = hour.optDouble("pressure_mb", 0.0).toInt(),
                )
            }
        }
        return values.take(24)
    }

    private fun parseWeatherApiDaily(root: JSONObject): List<DailyForecast> {
        val days = root.optJSONObject("forecast")?.optJSONArray("forecastday") ?: return emptyList()
        val labels = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        return (0 until minOf(3, days.length())).mapNotNull { index ->
            val dayItem = days.optJSONObject(index) ?: return@mapNotNull null
            val day = dayItem.optJSONObject("day") ?: JSONObject()
            val condition = day.optJSONObject("condition") ?: JSONObject()
            val astro = dayItem.optJSONObject("astro") ?: JSONObject()
            val date = dayItem.optString("date", "")
            val calendar = java.util.Calendar.getInstance().apply {
                runCatching { time = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(date) ?: time }
            }
            val code = condition.optInt("code", -1)
            val iconCode = weatherApiIcon(code, true)
            val wind = day.optDouble("maxwind_kph", 0.0).coerceAtLeast(0.0)
            DailyForecast(
                date = date,
                weekDay = when (index) { 0 -> "今天"; 1 -> "明天"; 2 -> "后天"; else -> labels[calendar.get(java.util.Calendar.DAY_OF_WEEK) - 1] },
                iconDay = iconCode,
                iconNight = weatherApiIcon(code, false),
                conditionDay = weatherApiCondition(code, condition.optString("text", "")),
                conditionNight = weatherApiCondition(code, condition.optString("text", "")),
                tempMax = day.optDouble("maxtemp_c", 0.0).toInt(),
                tempMin = day.optDouble("mintemp_c", 0.0).toInt(),
                pop = day.optInt("daily_chance_of_rain", 0).coerceIn(0, 100),
                windDir = day.optString("maxwind_dir", ""),
                windScaleDay = speedToScale(wind),
                windScaleNight = speedToScale(wind),
                sunrise = astro.optString("sunrise", "").take(5),
                sunset = astro.optString("sunset", "").take(5),
                uvIndex = day.optDouble("uv", 0.0).toInt(),
                humidity = day.optDouble("avghumidity", 0.0).toInt(),
                pressure = 0,
            )
        }
    }

    private fun weatherApiIcon(code: Int, isDay: Boolean): Int = when (code) {
        1000 -> if (isDay) 0 else 150
        1003 -> if (isDay) 1 else 151
        1006, 1009 -> 3
        1030, 1135, 1147 -> 45
        1069, 1072, 1168, 1171, 1204, 1207, 1249, 1252 -> 66
        1066, 1114, 1117, 1210, 1213, 1216, 1219, 1222, 1225, 1255, 1258 -> 71
        1087, 1273, 1276, 1279, 1282 -> 95
        1063, 1150, 1153, 1180, 1183, 1186, 1189, 1192, 1195, 1198, 1201, 1240, 1243, 1246 -> 61
        1237, 1261, 1264 -> 66
        else -> 2
    }

    private fun weatherApiCondition(code: Int, raw: String): String {
        val text = raw.trim()
        if (text.isNotBlank() && text.any { it.code in 0x4E00..0x9FFF }) return text
        return when (weatherApiIcon(code, true)) {
            0 -> "晴"
            150 -> "晴夜"
            1 -> "多云"
            3 -> "阴"
            45 -> "雾"
            66 -> "雨夹雪"
            71 -> "雪"
            95 -> "雷雨"
            61 -> "降雨"
            else -> text.ifBlank { "天气状况未知" }
        }
    }

    /** Visual Crossing's no-key endpoint is IP-fair-use limited; share one cached response across parallel loaders. */
    @Synchronized
    private fun getVisualCrossingJson(city: CityInfo): JSONObject {
        val location = String.format(java.util.Locale.US, "%.4f,%.4f", city.lat, city.lon)
        val cacheKey = location
        val cached = visualCrossingCache
        val age = System.currentTimeMillis() - visualCrossingCacheAt
        if (cached != null && visualCrossingCacheKey == cacheKey && age in 0 until 15L * 60L * 1000L) return cached

        val url = "https://weather.visualcrossing.com/VisualCrossingWebServices/rest/services/timeline/$location?unitGroup=metric&include=current,hours,days&contentType=json"
        val result = getJson(url)
        if (result.optJSONObject("currentConditions") == null && result.optJSONArray("days") == null) {
            throw IllegalStateException("Visual Crossing 响应缺少当前天气和预报数据")
        }
        visualCrossingCacheKey = cacheKey
        visualCrossingCacheAt = System.currentTimeMillis()
        visualCrossingCache = result
        return result
    }

    private fun parseVisualCrossingCurrent(root: JSONObject): CurrentWeather {
        val now = root.optJSONObject("currentConditions") ?: throw IllegalStateException("Visual Crossing 缺少 currentConditions")
        val temp = now.optDouble("temp", Double.NaN)
        if (!temp.isFinite() || temp !in -100.0..80.0) throw IllegalStateException("Visual Crossing 返回了无效气温")
        val iconName = now.optString("icon", "")
        val windDegrees = now.optDouble("winddir", Double.NaN)
        val windSpeed = now.optDouble("windspeed", 0.0).coerceAtLeast(0.0)
        return CurrentWeather(
            temp = temp.toInt(),
            feelsLike = now.optDouble("feelslike", temp).toInt(),
            condition = visualCrossingCondition(iconName, now.optString("conditions", "")),
            icon = visualCrossingIconCode(iconName),
            humidity = now.optDouble("humidity", 0.0).toInt().coerceIn(0, 100),
            windDir = if (windDegrees.isFinite()) degToDir(windDegrees.toInt().mod(360)) else "",
            windSpeed = windSpeed,
            windScale = speedToScale(windSpeed),
            pressure = now.optDouble("pressure", 0.0).toInt(),
            visibility = now.optDouble("visibility", 0.0),
            cloudCover = now.optDouble("cloudcover", 0.0).toInt().coerceIn(0, 100),
            dewPoint = now.optDouble("dew", temp).toInt(),
            uvIndex = now.optDouble("uvindex", 0.0).toInt(),
            sunrise = now.optString("sunrise", "").take(5),
            sunset = now.optString("sunset", "").take(5),
            observeTime = now.optString("datetime", ""),
            isValid = true,
        )
    }

    private fun parseVisualCrossingHourly(root: JSONObject): List<HourlyForecast> {
        val days = root.optJSONArray("days") ?: return emptyList()
        val allHours = ArrayList<HourlyForecast>(48)
        for (dayIndex in 0 until days.length()) {
            val hours = days.optJSONObject(dayIndex)?.optJSONArray("hours") ?: continue
            for (hourIndex in 0 until hours.length()) {
                val hour = hours.optJSONObject(hourIndex) ?: continue
                val time = hour.optString("datetime", "")
                val iconName = hour.optString("icon", "")
                allHours += HourlyForecast(
                    hour = time.take(5).ifBlank { "--:--" },
                    temp = hour.optDouble("temp", 0.0).toInt(),
                    condition = visualCrossingCondition(iconName, hour.optString("conditions", "")),
                    icon = visualCrossingIconCode(iconName),
                    pop = hour.optDouble("precipprob", 0.0).toInt().coerceIn(0, 100),
                    windDir = hour.optDouble("winddir", Double.NaN).takeIf { it.isFinite() }?.let { degToDir(it.toInt().mod(360)) }.orEmpty(),
                    windSpeed = hour.optDouble("windspeed", 0.0).coerceAtLeast(0.0),
                    humidity = hour.optDouble("humidity", 0.0).toInt().coerceIn(0, 100),
                    pressure = hour.optDouble("pressure", 0.0).toInt(),
                )
            }
        }
        return allHours.take(24)
    }

    private fun parseVisualCrossingDaily(root: JSONObject): List<DailyForecast> {
        val days = root.optJSONArray("days") ?: return emptyList()
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val labels = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        return (0 until minOf(15, days.length())).mapNotNull { index ->
            val day = days.optJSONObject(index) ?: return@mapNotNull null
            val date = day.optString("datetime", "")
            val iconName = day.optString("icon", "")
            val calendar = java.util.Calendar.getInstance().apply {
                runCatching { time = today.parse(date) ?: time }
            }
            val week = when (index) { 0 -> "今天"; 1 -> "明天"; 2 -> "后天"; else -> labels[calendar.get(java.util.Calendar.DAY_OF_WEEK) - 1] }
            val iconCode = visualCrossingIconCode(iconName)
            val wind = day.optDouble("windspeed", 0.0).coerceAtLeast(0.0)
            DailyForecast(
                date = date,
                weekDay = week,
                iconDay = iconCode,
                iconNight = iconCode,
                conditionDay = visualCrossingCondition(iconName, day.optString("conditions", "")),
                conditionNight = visualCrossingCondition(iconName, day.optString("conditions", "")),
                tempMax = day.optDouble("tempmax", 0.0).toInt(),
                tempMin = day.optDouble("tempmin", 0.0).toInt(),
                pop = day.optDouble("precipprob", 0.0).toInt().coerceIn(0, 100),
                windDir = day.optDouble("winddir", Double.NaN).takeIf { it.isFinite() }?.let { degToDir(it.toInt().mod(360)) }.orEmpty(),
                windScaleDay = speedToScale(wind),
                windScaleNight = speedToScale(wind),
                sunrise = day.optString("sunrise", "").take(5),
                sunset = day.optString("sunset", "").take(5),
                uvIndex = day.optDouble("uvindex", 0.0).toInt(),
                humidity = day.optDouble("humidity", 0.0).toInt(),
                pressure = day.optDouble("pressure", 0.0).toInt(),
            )
        }
    }

    private fun visualCrossingIconCode(icon: String): Int = when (icon.lowercase()) {
        "clear-day" -> 0
        "clear-night" -> 150
        "partly-cloudy-day" -> 1
        "partly-cloudy-night" -> 151
        "cloudy" -> 3
        "fog" -> 45
        "rain" -> 61
        "showers-day", "showers-night" -> 80
        "snow" -> 71
        "sleet" -> 66
        "thunder-rain", "thunder-showers-day", "thunder-showers-night" -> 95
        "wind" -> 3
        else -> 2
    }

    private fun visualCrossingCondition(icon: String, raw: String): String = when (icon.lowercase()) {
        "clear-day" -> "晴"
        "clear-night" -> "晴夜"
        "partly-cloudy-day", "partly-cloudy-night" -> "多云"
        "cloudy" -> "阴"
        "fog" -> "雾"
        "rain" -> "雨"
        "showers-day", "showers-night" -> "阵雨"
        "snow" -> "雪"
        "sleet" -> "雨夹雪"
        "thunder-rain", "thunder-showers-day", "thunder-showers-night" -> "雷雨"
        "wind" -> "大风"
        else -> raw.ifBlank { "未知" }
    }

    private fun buildCustomUrl(city: CityInfo): String {
        require(customUrl.startsWith("https://", ignoreCase = true)) {
            "自定义天气接口必须使用 HTTPS，避免 API Key 在网络中明文传输"
        }
        var u = customUrl
            .replace("{lat}", city.lat.toString())
            .replace("{lon}", city.lon.toString())
            .replace("{city}", URLEncoder.encode(city.name, "UTF-8"))
            .replace("{key}", URLEncoder.encode(apiKeyValue, "UTF-8"))
        if (customKeyHeader.isBlank() && !u.contains("{key}") && apiKeyValue.isNotBlank()) {
            val sep = if (u.contains("?")) "&" else "?"
            u += "$sep${URLEncoder.encode(customKeyParam, "UTF-8")}=${URLEncoder.encode(apiKeyValue, "UTF-8")}"
        }
        // 如果用户选择请求头认证，URL 中仍可能误留 {key} 占位符；避免把占位符直接发给服务器。
        if (customKeyHeader.isNotBlank()) u = u.replace("{key}", "")
        return u
    }

    private fun parseCurrent(json: JSONObject): CurrentWeather {
        val now = json.optJSONObject("now") ?: json.optJSONObject("current") ?: json
        val tempValue = sequenceOf("temp", "temperature", "temperature_2m")
            .map { key -> now.optDouble(key, Double.NaN) }
            .firstOrNull { value -> value.isFinite() && value in -100.0..80.0 }
            ?: throw IllegalStateException("天气响应缺少有效气温字段")
        val condition = sequenceOf("text", "condition", "weather")
            .map { key -> now.optString(key, "").trim() }
            .firstOrNull { value -> value.isNotBlank() }
            ?: throw IllegalStateException("天气响应缺少天气状况字段")
        val rawWindSpeed = sequenceOf("windSpeed", "wind_speed", "wind_speed_10m")
            .map { key -> now.optDouble(key, Double.NaN) }
            .firstOrNull { value -> value.isFinite() && value >= 0.0 }
        val windSpeed = rawWindSpeed ?: 0.0
        val observeTime = sequenceOf("obsTime", "time")
            .map { key -> now.optString(key, "").trim() }
            .firstOrNull { value -> value.isNotBlank() }
            .orEmpty()
        return CurrentWeather(
            temp = tempValue.toInt(),
            feelsLike = now.optInt("feelsLike", now.optDouble("feels_like", now.optDouble("apparent_temperature", tempValue)).toInt()),
            condition = condition,
            icon = now.optInt("icon", now.optInt("weather_code", 0)),
            humidity = now.optInt("humidity", now.optInt("relative_humidity_2m", 0)),
            windDir = now.optString("windDir", now.optString("wind_direction", "")).trim(),
            windSpeed = windSpeed,
            windScale = now.optString("windScale", "").trim().ifBlank { rawWindSpeed?.let { speedToScale(it) }.orEmpty() },
            pressure = now.optInt("pressure", now.optDouble("pressure_msl", 0.0).toInt()),
            visibility = now.optDouble("vis", now.optDouble("visibility", 0.0)),
            cloudCover = now.optInt("cloud", now.optInt("cloud_cover", 0)),
            dewPoint = now.optInt("dew", now.optDouble("dew_point_2m", 0.0).toInt()),
            observeTime = observeTime,
            isValid = true,
        )
    }

    private fun getJsonArray(url: String): JSONArray {
        val conn = (URL(url).openConnection() as? HttpURLConnection ?: throw Exception("无法创建连接")).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            useCaches = false
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            lastHttpStatus = code
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(body).optJSONObject("error")?.optString("message", "").orEmpty() }.getOrDefault("")
                throw IllegalStateException(detail.ifBlank { "天气服务 HTTP $code" })
            }
            if (body.isBlank()) throw IllegalStateException("天气服务返回为空")
            JSONArray(body)
        } finally { conn.disconnect() }
    }

    private fun getJson(url: String, includeCustomAuth: Boolean = false, userAgent: String? = null): JSONObject {
        val conn = (URL(url).openConnection() as? HttpURLConnection ?: throw Exception("无法创建连接")).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10000
            useCaches = false
            setRequestProperty("Accept", "application/json")
            if (userAgent != null) setRequestProperty("User-Agent", userAgent)
            // Credentials are attached only to the explicitly designated custom endpoint.
            // Custom-provider fallback requests (Open-Meteo geocoding/hourly/daily) stay anonymous.
            if (includeCustomAuth && provider == "custom" && customKeyHeader.isNotBlank() && apiKeyValue.isNotBlank()) {
                require(customKeyHeader.matches(Regex("[A-Za-z0-9-]{1,64}"))) { "自定义认证请求头名称无效" }
                setRequestProperty(customKeyHeader, apiKeyValue)
            }
        }
        return try {
            val code = conn.responseCode
            lastHttpStatus = code
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("天气服务 HTTP $code")
            if (body.isBlank()) throw IllegalStateException("天气服务返回为空")
            JSONObject(body)
        } finally { conn.disconnect() }
    }

    // ===== Open-Meteo Fallback =====

    private suspend fun fetchCurrentFromOpenMeteo(city: CityInfo): CurrentWeather {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,wind_direction_10m,pressure_msl,cloud_cover&daily=sunrise,sunset&timezone=auto"
        val json = getJson(url)
        val c = json.optJSONObject("current") ?: throw IllegalStateException("Open-Meteo 响应缺少 current 数据")
        val temperature = c.optDouble("temperature_2m", Double.NaN)
        val weatherCodeValue = c.optDouble("weather_code", Double.NaN)
        if (!temperature.isFinite() || temperature !in -100.0..80.0 || !weatherCodeValue.isFinite()) {
            throw IllegalStateException("Open-Meteo 响应缺少有效温度或天气编码")
        }
        val d = json.optJSONObject("daily")
        val code = weatherCodeValue.toInt()
        val cond = weatherCodeMap[code] ?: "未知"
        val rawWindDirection = c.optDouble("wind_direction_10m", Double.NaN)
        val windDir = if (rawWindDirection.isFinite()) degToDir(((rawWindDirection.toInt() % 360) + 360) % 360) else ""
        val rawWindSpeed = c.optDouble("wind_speed_10m", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
        val sunriseArr = d?.optJSONArray("sunrise")
        val sunsetArr = d?.optJSONArray("sunset")
        val sunriseStr = sunriseArr?.optString(0, "") ?: ""
        val sunsetStr = sunsetArr?.optString(0, "") ?: ""
        return CurrentWeather(
            temp = temperature.toInt(),
            feelsLike = c.optDouble("apparent_temperature", temperature).let { if (it.isFinite()) it.toInt() else temperature.toInt() },
            condition = cond,
            icon = code,
            humidity = c.optInt("relative_humidity_2m", 0),
            windDir = windDir,
            windSpeed = rawWindSpeed ?: 0.0,
            windScale = rawWindSpeed?.let { speedToScale(it) }.orEmpty(),
            pressure = c.optDouble("pressure_msl", 0.0).toInt(),
            cloudCover = c.optInt("cloud_cover", 0),
            observeTime = c.optString("time", ""),
            isValid = true,
            sunrise = if (sunriseStr.length >= 16) sunriseStr.substring(11, 16) else "",
            sunset = if (sunsetStr.length >= 16) sunsetStr.substring(11, 16) else ""
        )
    }

    private suspend fun fetchHourlyFromOpenMeteo(city: CityInfo): List<HourlyForecast> {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}&hourly=temperature_2m,precipitation_probability,weather_code,wind_speed_10m,relative_humidity_2m,pressure_msl&timezone=auto&forecast_days=1"
        val json = getJson(url)
        val h = json.optJSONObject("hourly") ?: return emptyList()
        val times = h.optJSONArray("time") ?: return emptyList()
        val temps = h.optJSONArray("temperature_2m") ?: return emptyList()
        val codes = h.optJSONArray("weather_code") ?: return emptyList()
        val pops = h.optJSONArray("precipitation_probability") ?: return emptyList()
        val winds = h.optJSONArray("wind_speed_10m") ?: return emptyList()
        val hums = h.optJSONArray("relative_humidity_2m") ?: return emptyList()
        val press = h.optJSONArray("pressure_msl") ?: return emptyList()
        return (0 until minOf(24, times.length())).map { i ->
            val code = codes.optInt(i, 0)
            val cond = weatherCodeMap[code] ?: "未知"
            val timeStr = times.optString(i, "")
            HourlyForecast(
                hour = if (timeStr.length >= 13) timeStr.substring(11, 13) else "00",
                temp = temps.optDouble(i, 0.0).toInt(),
                condition = cond,
                icon = code,
                pop = pops.optInt(i, 0),
                windDir = "",
                windSpeed = winds.optDouble(i, 0.0),
                humidity = hums.optInt(i, 0),
                pressure = press.optDouble(i, 0.0).toInt()
            )
        }
    }

    private suspend fun fetchDailyFromOpenMeteo(city: CityInfo): List<DailyForecast> {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,uv_index_max&timezone=auto&forecast_days=15"
        val json = getJson(url)
        val d = json.optJSONObject("daily") ?: return emptyList()
        val times = d.optJSONArray("time") ?: return emptyList()
        val codes = d.optJSONArray("weather_code") ?: return emptyList()
        val maxs = d.optJSONArray("temperature_2m_max") ?: return emptyList()
        val mins = d.optJSONArray("temperature_2m_min") ?: return emptyList()
        val pops = d.optJSONArray("precipitation_probability_max") ?: return emptyList()
        val sunrises = d.optJSONArray("sunrise") ?: return emptyList()
        val sunsets = d.optJSONArray("sunset") ?: return emptyList()
        val uvs = d.optJSONArray("uv_index_max") ?: return emptyList()
        val wd = arrayOf("周日","周一","周二","周三","周四","周五","周六")
        return (0 until minOf(15, times.length())).map { i ->
            val code = codes.optInt(i, 0)
            val cond = weatherCodeMap[code] ?: "未知"
            val cal = java.util.Calendar.getInstance()
            cal.add(java.util.Calendar.DAY_OF_MONTH, i)
            val sunriseStr = sunrises.optString(i, "")
            val sunsetStr = sunsets.optString(i, "")
            DailyForecast(
                date = times.optString(i, ""),
                weekDay = if (i < 3) arrayOf("今天","明天","后天")[i] else wd[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1],
                iconDay = code,
                iconNight = code,
                conditionDay = cond,
                conditionNight = cond,
                tempMax = maxs.optDouble(i, 0.0).toInt(),
                tempMin = mins.optDouble(i, 0.0).toInt(),
                pop = pops.optInt(i, 0),
                sunrise = if (sunriseStr.length >= 16) sunriseStr.substring(11, 16) else "06:00",
                sunset = if (sunsetStr.length >= 16) sunsetStr.substring(11, 16) else "18:00",
                uvIndex = uvs.optDouble(i, 0.0).toInt()
            )
        }
    }

    // ===== MET Norway (keyless global model) =====

    @Synchronized
    private fun getMetNoJson(city: CityInfo): JSONObject {
        require(city.lat.isFinite() && city.lon.isFinite() && (city.lat != 0.0 || city.lon != 0.0)) {
            "MET Norway 需要有效经纬度"
        }
        val lat = String.format(java.util.Locale.US, "%.4f", city.lat)
        val lon = String.format(java.util.Locale.US, "%.4f", city.lon)
        val cacheKey = "$lat,$lon"
        val cached = metNoCache
        val age = System.currentTimeMillis() - metNoCacheAt
        if (cached != null && metNoCacheKey == cacheKey && age in 0 until 15L * 60L * 1000L) return cached

        val url = "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=$lat&lon=$lon"
        val json = getJson(
            url,
            userAgent = "QingfengToolbox/${com.toolbox.allinone.core.AppVersion.NAME} (https://github.com/qingfengOfficial/qingfeng-kit)",
        )
        if (json.optJSONObject("properties")?.optJSONArray("timeseries") == null) {
            throw IllegalStateException("MET Norway 响应缺少 timeseries 数据")
        }
        metNoCacheKey = cacheKey
        metNoCacheAt = System.currentTimeMillis()
        metNoCache = json
        return json
    }

    private fun metNoPoints(root: JSONObject): List<MetNoPoint> {
        val series = root.optJSONObject("properties")?.optJSONArray("timeseries") ?: return emptyList()
        return (0 until series.length()).mapNotNull { index ->
            val item = series.optJSONObject(index) ?: return@mapNotNull null
            val timeText = item.optString("time", "")
            val time = runCatching { java.time.ZonedDateTime.parse(timeText) }.getOrNull() ?: return@mapNotNull null
            val data = item.optJSONObject("data") ?: return@mapNotNull null
            val details = data.optJSONObject("instant")?.optJSONObject("details") ?: return@mapNotNull null
            val temp = details.optDouble("air_temperature", Double.NaN)
            if (!temp.isFinite()) return@mapNotNull null
            val next1 = data.optJSONObject("next_1_hours")
            val next6 = data.optJSONObject("next_6_hours")
            val next12 = data.optJSONObject("next_12_hours")
            val symbol = next1?.optJSONObject("summary")?.optString("symbol_code", "")
                ?.takeIf { it.isNotBlank() }
                ?: next6?.optJSONObject("summary")?.optString("symbol_code", "")?.takeIf { it.isNotBlank() }
                ?: next12?.optJSONObject("summary")?.optString("symbol_code", "").orEmpty()
            val precipitation = next1?.optJSONObject("details")?.optDouble("precipitation_amount", Double.NaN)
                ?.takeIf { it.isFinite() && it >= 0.0 }
                ?: next6?.optJSONObject("details")?.optDouble("precipitation_amount", 0.0)?.div(6.0)
                ?: 0.0
            MetNoPoint(
                epochSeconds = time.toEpochSecond(),
                time = time,
                temp = temp,
                humidity = details.optDouble("relative_humidity", 0.0).toInt().coerceIn(0, 100),
                windSpeed = details.optDouble("wind_speed", 0.0).coerceAtLeast(0.0),
                windDirection = details.optDouble("wind_from_direction", Double.NaN),
                pressure = details.optDouble("air_pressure_at_sea_level", 0.0),
                cloudCover = details.optDouble("cloud_area_fraction", 0.0).toInt().coerceIn(0, 100),
                dewPoint = details.optDouble("dew_point_temperature", Double.NaN),
                symbol = symbol,
                precipitation = precipitation.coerceAtLeast(0.0),
            )
        }
    }

    private fun metNoCondition(symbol: String): Pair<String, Int> {
        val code = symbol.lowercase()
        return when {
            code.startsWith("clearsky") -> "晴" to 0
            code.startsWith("fair") -> "大部晴" to 1
            code.startsWith("partlycloudy") -> "多云" to 2
            code.startsWith("cloudy") -> "阴" to 3
            code.startsWith("fog") -> "雾" to 45
            code.contains("heavyrainandthunder") -> "强雷暴" to 99
            code.contains("rainandthunder") -> "雷阵雨" to 96
            code.contains("heavysnowshowers") -> "大阵雪" to 86
            code.contains("lightsnowshowers") -> "小阵雪" to 85
            code.contains("snowshowers") -> "阵雪" to 85
            code.contains("heavyrainshowers") -> "暴雨" to 82
            code.contains("lightrainshowers") -> "小阵雨" to 80
            code.contains("rainshowers") -> "强阵雨" to 81
            code.contains("heavysnow") -> "大雪" to 75
            code.contains("lightsnow") -> "小雪" to 71
            code.contains("snow") -> "中雪" to 73
            code.contains("sleet") -> "冻雨" to 66
            code.contains("heavyrain") -> "大雨" to 65
            code.contains("lightrain") -> "小雨" to 61
            code.contains("rain") -> "中雨" to 63
            else -> "未知" to 2
        }
    }

    private fun fetchCurrentFromMetNo(city: CityInfo): CurrentWeather {
        val points = metNoPoints(getMetNoJson(city))
        if (points.isEmpty()) throw IllegalStateException("MET Norway 没有返回有效时次")
        val now = System.currentTimeMillis() / 1000L
        val point = points.minByOrNull { kotlin.math.abs(it.epochSeconds - now) } ?: points.first()
        val (condition, icon) = metNoCondition(point.symbol)
        val windDir = if (point.windDirection.isFinite()) degToDir(point.windDirection.toInt().mod(360)) else ""
        return CurrentWeather(
            temp = point.temp.toInt(),
            feelsLike = point.temp.toInt(),
            condition = condition,
            icon = icon,
            humidity = point.humidity,
            windDir = windDir,
            windSpeed = point.windSpeed,
            windScale = speedToScale(point.windSpeed),
            pressure = point.pressure.toInt(),
            visibility = 0.0,
            cloudCover = point.cloudCover,
            dewPoint = if (point.dewPoint.isFinite()) point.dewPoint.toInt() else 0,
            observeTime = point.time.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
            isValid = true,
        )
    }

    private suspend fun fetchHourlyFromMetNo(city: CityInfo): List<HourlyForecast> {
        val points = metNoPoints(getMetNoJson(city))
        val now = System.currentTimeMillis() / 1000L
        return points
            .filter { it.epochSeconds >= now - 3600L }
            .take(24)
            .map { point ->
                val (condition, icon) = metNoCondition(point.symbol)
                HourlyForecast(
                    hour = point.time.format(java.time.format.DateTimeFormatter.ofPattern("HH")),
                    temp = point.temp.toInt(),
                    condition = condition,
                    icon = icon,
                    pop = 0,
                    windDir = if (point.windDirection.isFinite()) degToDir(point.windDirection.toInt().mod(360)) else "",
                    windSpeed = point.windSpeed,
                    humidity = point.humidity,
                    pressure = point.pressure.toInt(),
                    windScale = speedToScale(point.windSpeed),
                )
            }
    }

    private suspend fun fetchDailyFromMetNo(city: CityInfo): List<DailyForecast> {
        val points = metNoPoints(getMetNoJson(city))
        if (points.isEmpty()) return emptyList()
        val zone = java.time.ZoneId.systemDefault()
        val byDay = points.groupBy { it.time.withZoneSameInstant(zone).toLocalDate() }.toSortedMap()
        val week = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val metDays = byDay.entries.take(7).mapIndexed { index, entry ->
            val dayPoints = entry.value
            val max = dayPoints.maxOf { it.temp }
            val min = dayPoints.minOf { it.temp }
            val representative = dayPoints.firstOrNull { it.time.withZoneSameInstant(zone).hour in 12..15 }
                ?: dayPoints[dayPoints.size / 2]
            val (condition, icon) = metNoCondition(representative.symbol)
            val (nightCondition, nightIcon) = metNoCondition(
                dayPoints.lastOrNull { it.time.withZoneSameInstant(zone).hour >= 20 }?.symbol
                    ?: representative.symbol,
            )
            DailyForecast(
                date = entry.key.toString(),
                weekDay = when (index) { 0 -> "今天"; 1 -> "明天"; 2 -> "后天"; else -> week[entry.key.dayOfWeek.value - 1] },
                iconDay = icon,
                iconNight = nightIcon,
                conditionDay = condition,
                conditionNight = nightCondition,
                tempMax = max.toInt(),
                tempMin = min.toInt(),
                pop = 0,
                windDir = if (representative.windDirection.isFinite()) degToDir(representative.windDirection.toInt().mod(360)) else "",
                windScaleDay = speedToScale(representative.windSpeed),
                windScaleNight = speedToScale(representative.windSpeed),
                humidity = dayPoints.map { it.humidity }.average().toInt(),
                pressure = dayPoints.map { it.pressure }.average().toInt(),
            )
        }
        // MET compact has no astronomy/UV fields; supplement those display-only fields from
        // Open-Meteo's daily endpoint rather than inventing sun times.
        val astro = runCatching { fetchDailyFromOpenMeteo(city) }.getOrDefault(emptyList())
        return metDays.mapIndexed { index, day ->
            val extra = astro.getOrNull(index)
            if (extra == null) day else day.copy(
                sunrise = extra.sunrise,
                sunset = extra.sunset,
                uvIndex = extra.uvIndex,
            )
        }
    }

    // ===== Open-Meteo air quality (keyless fallback) =====
    private suspend fun fetchOpenMeteoAirQuality(city: CityInfo): AirQuality {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${city.lat}&longitude=${city.lon}" +
            "&current=us_aqi,pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone&timezone=auto"
        val current = getJson(url).optJSONObject("current")
            ?: throw IllegalStateException("Open-Meteo 空气质量响应缺少 current 数据")
        val aqiValue = current.optDouble("us_aqi", Double.NaN)
        if (!aqiValue.isFinite() || aqiValue < 0) {
            throw IllegalStateException("Open-Meteo 空气质量响应缺少有效 AQI")
        }
        val aqi = aqiValue.toInt()
        val category = when {
            aqi <= 50 -> "优"
            aqi <= 100 -> "良"
            aqi <= 150 -> "轻度污染"
            aqi <= 200 -> "中度污染"
            aqi <= 300 -> "重度污染"
            else -> "严重污染"
        }
        val level = when {
            aqi <= 50 -> "一级"
            aqi <= 100 -> "二级"
            aqi <= 150 -> "三级"
            aqi <= 200 -> "四级"
            aqi <= 300 -> "五级"
            else -> "六级"
        }
        return AirQuality(
            aqi = aqi,
            level = level,
            category = category,
            pm25 = current.optDouble("pm2_5", 0.0),
            pm10 = current.optDouble("pm10", 0.0),
            o3 = current.optDouble("ozone", 0.0),
            no2 = current.optDouble("nitrogen_dioxide", 0.0),
            so2 = current.optDouble("sulphur_dioxide", 0.0),
            co = current.optDouble("carbon_monoxide", 0.0),
            description = "Open-Meteo US AQI",
        )
    }

    companion object {
        private val weatherCodeMap = mapOf(
            0 to "晴", 1 to "大部晴", 2 to "多云", 3 to "阴天",
            45 to "雾", 48 to "冻雾", 51 to "毛毛雨", 53 to "毛毛雨", 55 to "毛毛雨",
            61 to "小雨", 63 to "中雨", 65 to "大雨", 66 to "冻雨", 67 to "冻雨",
            71 to "小雪", 73 to "中雪", 75 to "大雪", 77 to "米雪",
            80 to "阵雨", 81 to "强阵雨", 82 to "暴雨",
            85 to "小阵雪", 86 to "大阵雪",
            95 to "雷暴", 96 to "雷阵雨", 99 to "强雷暴"
        )

        fun degToDir(deg: Int): String {
            val dirs = arrayOf("北风","东北风","东风","东南风","南风","西南风","西风","西北风")
            return dirs[Math.round(deg / 45f) % 8]
        }

        fun speedToScale(speed: Double): String = when {
            speed < 1 -> "0级"
            speed < 6 -> "1-2级"
            speed < 12 -> "3级"
            speed < 20 -> "4级"
            speed < 29 -> "5级"
            speed < 39 -> "6级"
            speed < 50 -> "7级"
            speed < 62 -> "8级"
            speed < 75 -> "9级"
            speed < 89 -> "10级"
            speed < 103 -> "11级"
            else -> "12级+"
        }
    }
}
