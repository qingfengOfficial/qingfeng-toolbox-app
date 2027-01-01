package com.toolbox.allinone.weather

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** 全国天气地图上的一个省级观测点（省会 / 首府 / 特区）。 */
data class WeatherMapPoint(
    val province: String,
    val city: String,
    val lat: Double,
    val lon: Double,
    val temp: Double = Double.NaN,
    val precipitation: Double = Double.NaN,
    val weatherCode: Int = -1,
    val cloudCover: Int = -1,
    val windSpeed: Double = Double.NaN,
    val windDirection: Double = Double.NaN,
    val humidity: Int = -1,
    val aqi: Int = -1,
    /** 体感温度（°C）。 */
    val feelsLike: Double = Double.NaN,
    /** 海平面气压（hPa）。 */
    val pressure: Double = Double.NaN,
    /** 阵风风速（km/h）。 */
    val windGust: Double = Double.NaN,
    /** 露点温度（°C）。 */
    val dewPoint: Double = Double.NaN,
    /** 今日最高 / 最低气温（°C）。 */
    val tempMax: Double = Double.NaN,
    val tempMin: Double = Double.NaN,
    /** 今日紫外线指数最大值。 */
    val uvIndexMax: Double = Double.NaN,
    /** 今日最大降水概率（%）。 */
    val precipProbabilityMax: Int = -1,
    val sunrise: String = "",
    val sunset: String = "",
    /** 空气质量细项。 */
    val pm25: Double = Double.NaN,
    val pm10: Double = Double.NaN,
    val ozone: Double = Double.NaN,
    val no2: Double = Double.NaN,
    val so2: Double = Double.NaN,
    val co: Double = Double.NaN,
    val europeanAqi: Int = -1,
    /** 能见度（km，Open-Meteo hourly visibility 换算）。 */
    val visibilityKm: Double = Double.NaN,
    /** 当前小时降雨 / 阵雨 / 降雪（mm）。 */
    val rain: Double = Double.NaN,
    val showers: Double = Double.NaN,
    val snowfall: Double = Double.NaN,
    /** 本站气压（hPa）。 */
    val surfacePressure: Double = Double.NaN,
    /** 是否为白天（1 白天 / 0 夜间，-1 未知）。 */
    val isDay: Int = -1,
) {
    val hasWeather: Boolean get() = temp.isFinite()
    val hasAqi: Boolean get() = aqi >= 0
    val hasDetails: Boolean
        get() = feelsLike.isFinite() || pressure.isFinite() || windGust.isFinite() ||
            dewPoint.isFinite() || tempMax.isFinite() || uvIndexMax.isFinite() ||
            pm25.isFinite() || ozone.isFinite()
}

/**
 * 全国规则网格上的一个气象场采样点（Open-Meteo 多坐标批量获取）。
 * 用于全屏地图程序化绘制：气压等压线（marching squares）、云图纹理与动态风场。
 * 缺测字段保持 NaN / -1。
 */
data class WeatherFieldPoint(
    val lat: Double,
    val lon: Double,
    val pressure: Double = Double.NaN,
    val cloudCover: Int = -1,
    val windSpeed: Double = Double.NaN,
    val windDirection: Double = Double.NaN,
    val temp: Double = Double.NaN,
    val precipitation: Double = Double.NaN,
    val humidity: Int = -1,
)

data class WeatherMapSnapshot(
    val updatedAt: Long,
    val points: List<WeatherMapPoint>,
    val aqiAvailable: Boolean = true,
    val fromCache: Boolean = false,
    /** 全国规则网格（约 10×14）气象场，用于等压线 / 云图 / 风场；旧缓存可为空。 */
    val fieldPoints: List<WeatherFieldPoint> = emptyList(),
)

/**
 * 全国天气地图数据源：一次请求批量取 34 个省级点位的实时天气（Open-Meteo 多坐标），
 * 再批量取同一批点位的 US AQI（失败只影响空气质量图层）。结果落盘 30 分钟，离线回退缓存。
 */
object WeatherMapService {
    const val MAX_AGE_MS = 30 * 60 * 1000L
    private const val PREFS = "weather_map_cache"
    private const val KEY_CACHE = "snapshot_json"

    internal data class MapCity(val province: String, val city: String, val lat: Double, val lon: Double)

    /** 省名与 china_map.json 的省份名一一对应；城市取省会 / 首府 / 特区。 */
    internal val cities: List<MapCity> = listOf(
        MapCity("北京", "北京", 39.9042, 116.4074),
        MapCity("天津", "天津", 39.3434, 117.3616),
        MapCity("河北", "石家庄", 38.0428, 114.5149),
        MapCity("山西", "太原", 37.8706, 112.5489),
        MapCity("内蒙古", "呼和浩特", 40.8426, 111.7492),
        MapCity("辽宁", "沈阳", 41.8057, 123.4315),
        MapCity("吉林", "长春", 43.8171, 125.3235),
        MapCity("黑龙江", "哈尔滨", 45.8038, 126.5349),
        MapCity("上海", "上海", 31.2304, 121.4737),
        MapCity("江苏", "南京", 32.0603, 118.7969),
        MapCity("浙江", "杭州", 30.2741, 120.1551),
        MapCity("安徽", "合肥", 31.8206, 117.2272),
        MapCity("福建", "福州", 26.0745, 119.2965),
        MapCity("江西", "南昌", 28.6829, 115.8582),
        MapCity("山东", "济南", 36.6758, 117.0009),
        MapCity("河南", "郑州", 34.7466, 113.6253),
        MapCity("湖北", "武汉", 30.5931, 114.3054),
        MapCity("湖南", "长沙", 28.2282, 112.9388),
        MapCity("广东", "广州", 23.1291, 113.2644),
        MapCity("广西", "南宁", 22.8170, 108.3665),
        MapCity("海南", "海口", 20.0311, 110.3312),
        MapCity("重庆", "重庆", 29.5630, 106.5516),
        MapCity("四川", "成都", 30.5723, 104.0665),
        MapCity("贵州", "贵阳", 26.6470, 106.6302),
        MapCity("云南", "昆明", 24.8801, 102.8329),
        MapCity("西藏", "拉萨", 29.6456, 91.1409),
        MapCity("陕西", "西安", 34.3416, 108.9398),
        MapCity("甘肃", "兰州", 36.0611, 103.8343),
        MapCity("青海", "西宁", 36.6171, 101.7782),
        MapCity("宁夏", "银川", 38.4872, 106.2309),
        MapCity("新疆", "乌鲁木齐", 43.8256, 87.6168),
        MapCity("台湾", "台北", 25.0330, 121.5654),
        MapCity("香港", "香港", 22.3193, 114.1694),
        MapCity("澳门", "澳门", 22.1987, 113.5439),
    )

    @Volatile private var memory: WeatherMapSnapshot? = null

    fun peek(context: Context): WeatherMapSnapshot? {
        memory?.let { return it }
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CACHE, null) ?: return null
        val decoded = runCatching { decode(raw) }.getOrNull() ?: return null
        val withCacheFlag = decoded.copy(fromCache = true)
        memory = withCacheFlag
        return withCacheFlag
    }

    suspend fun load(context: Context, force: Boolean = false): Result<WeatherMapSnapshot> = withContext(Dispatchers.IO) {
        val cached = peek(context)
        val age = if (cached != null) System.currentTimeMillis() - cached.updatedAt else Long.MAX_VALUE
        if (!force && cached != null && age in 0 until MAX_AGE_MS) {
            return@withContext Result.success(cached)
        }
        runCatching { fetch() }.fold(
            onSuccess = { fresh ->
                memory = fresh
                runCatching { save(context, fresh) }
                Result.success(fresh)
            },
            onFailure = { error ->
                if (cached != null) Result.success(cached.copy(fromCache = true)) else Result.failure(error)
            }
        )
    }

    /** 把地图点位还原为可传给天气页刷新的 CityInfo。 */
    fun cityInfoFor(context: Context, province: String): CityInfo? {
        val point = peek(context)?.points?.firstOrNull { it.province == province }
            ?: cities.firstOrNull { it.province == province }?.let {
                WeatherMapPoint(it.province, it.city, it.lat, it.lon)
            } ?: return null
        val adcode = ChinaCities.allCities.firstOrNull { it.name == point.city && it.province == point.province }?.adcode
            ?: ChinaCities.allCities.firstOrNull { it.name == point.city }?.adcode.orEmpty()
        return CityInfo(
            name = point.city,
            province = point.province,
            adcode = adcode,
            lat = point.lat,
            lon = point.lon,
        )
    }

    private suspend fun fetch(): WeatherMapSnapshot = coroutineScope {
        // 网格气象场与 34 城实时天气并行请求，缩短地图首次加载时间；网格失败不影响城市点位，绘制时会用城市点位反距离插值兜底。
        val fieldDeferred = async(Dispatchers.IO) {
            runCatching { fetchFieldPoints() }.getOrNull().orEmpty()
        }
        val lats = cities.joinToString(",") { String.format(Locale.US, "%.4f", it.lat) }
        val lons = cities.joinToString(",") { String.format(Locale.US, "%.4f", it.lon) }
        val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lats&longitude=$lons" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,rain,showers,snowfall," +
            "weather_code,cloud_cover,pressure_msl,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m,is_day" +
            "&hourly=visibility" +
            "&daily=temperature_2m_max,temperature_2m_min,uv_index_max,precipitation_probability_max,sunrise,sunset" +
            "&forecast_days=1&timezone=Asia%2FShanghai"
        val weatherArr = fetchArray(weatherUrl)
        if (weatherArr.length() < cities.size) {
            throw IllegalStateException("全国天气地图返回点位数不足（${weatherArr.length()}/${cities.size}）")
        }
        val airByIndex: Map<Int, AirDetails> = runCatching {
            val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lats&longitude=$lons" +
                "&current=us_aqi,european_aqi,pm2_5,pm10,ozone,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide" +
                "&timezone=Asia%2FShanghai"
            val aqiArr = fetchArray(aqiUrl)
            cities.indices.associateWith { index ->
                val cur = aqiArr.optJSONObject(index)?.optJSONObject("current")
                AirDetails(
                    aqi = finiteNonNegative(cur?.optDouble("us_aqi", Double.NaN))?.toInt() ?: -1,
                    europeanAqi = finiteNonNegative(cur?.optDouble("european_aqi", Double.NaN))?.toInt() ?: -1,
                    pm25 = finiteNonNegative(cur?.optDouble("pm2_5", Double.NaN)) ?: Double.NaN,
                    pm10 = finiteNonNegative(cur?.optDouble("pm10", Double.NaN)) ?: Double.NaN,
                    ozone = finiteNonNegative(cur?.optDouble("ozone", Double.NaN)) ?: Double.NaN,
                    no2 = finiteNonNegative(cur?.optDouble("nitrogen_dioxide", Double.NaN)) ?: Double.NaN,
                    so2 = finiteNonNegative(cur?.optDouble("sulphur_dioxide", Double.NaN)) ?: Double.NaN,
                    co = finiteNonNegative(cur?.optDouble("carbon_monoxide", Double.NaN)) ?: Double.NaN,
                )
            }
        }.getOrElse { emptyMap() }

        val points = cities.mapIndexed { index, city ->
            val root = weatherArr.optJSONObject(index)
            val current = root?.optJSONObject("current")
                ?: throw IllegalStateException("全国天气地图缺少 ${city.province} 的实时数据")
            val temp = current.optDouble("temperature_2m", Double.NaN)
            if (!temp.isFinite() || temp !in -100.0..80.0) {
                throw IllegalStateException("全国天气地图的 ${city.province} 气温无效")
            }
            val humidity = current.optInt("relative_humidity_2m", -1)
            val daily = root.optJSONObject("daily")
            fun dailyDouble(key: String, dayIndex: Int = 0): Double =
                daily?.optJSONArray(key)?.optDouble(dayIndex, Double.NaN)?.takeIf { it.isFinite() } ?: Double.NaN
            fun dailyString(key: String, dayIndex: Int = 0): String =
                daily?.optJSONArray(key)?.optString(dayIndex, "").orEmpty().trim()
            val apparent = current.optDouble("apparent_temperature", Double.NaN).takeIf { it.isFinite() && it in -100.0..80.0 }
                ?: Double.NaN
            val pressure = current.optDouble("pressure_msl", Double.NaN).takeIf { it.isFinite() && it in 400.0..1200.0 }
                ?: Double.NaN
            val gust = finiteNonNegative(current.optDouble("wind_gusts_10m", Double.NaN)) ?: Double.NaN
            val air = airByIndex[index] ?: AirDetails()
            val precipProb = finiteNonNegative(daily?.optJSONArray("precipitation_probability_max")?.optDouble(0, Double.NaN))
                ?.toInt()?.coerceIn(0, 100) ?: -1
            // 能见度是 hourly 变量：按 current.time 的小时对齐取当前小时值（米 → km）。
            val currentHour = current.optString("time", "").substringAfter('T', "").take(2).toIntOrNull()?.coerceIn(0, 23) ?: 0
            val visibilityHourly = root.optJSONObject("hourly")?.optJSONArray("visibility")
            val visibilityMeters = visibilityHourly?.optDouble(currentHour, Double.NaN)?.takeIf { it.isFinite() && it >= 0.0 }
            WeatherMapPoint(
                province = city.province,
                city = city.city,
                lat = city.lat,
                lon = city.lon,
                temp = temp,
                precipitation = current.optDouble("precipitation", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                weatherCode = current.optInt("weather_code", -1),
                cloudCover = current.optInt("cloud_cover", -1),
                windSpeed = current.optDouble("wind_speed_10m", Double.NaN).takeIf { it.isFinite() && it >= 0.0 } ?: Double.NaN,
                windDirection = current.optDouble("wind_direction_10m", Double.NaN),
                humidity = humidity,
                aqi = air.aqi,
                feelsLike = apparent,
                pressure = pressure,
                windGust = gust,
                dewPoint = if (temp.isFinite() && humidity in 1..100) dewPointMagnus(temp, humidity) else Double.NaN,
                tempMax = dailyDouble("temperature_2m_max"),
                tempMin = dailyDouble("temperature_2m_min"),
                uvIndexMax = dailyDouble("uv_index_max"),
                precipProbabilityMax = precipProb,
                sunrise = dailyString("sunrise"),
                sunset = dailyString("sunset"),
                pm25 = air.pm25,
                pm10 = air.pm10,
                ozone = air.ozone,
                no2 = air.no2,
                so2 = air.so2,
                co = air.co,
                europeanAqi = air.europeanAqi,
                visibilityKm = visibilityMeters?.let { it / 1000.0 } ?: Double.NaN,
                rain = finiteNonNegative(current.optDouble("rain", Double.NaN)) ?: Double.NaN,
                showers = finiteNonNegative(current.optDouble("showers", Double.NaN)) ?: Double.NaN,
                snowfall = finiteNonNegative(current.optDouble("snowfall", Double.NaN)) ?: Double.NaN,
                surfacePressure = current.optDouble("surface_pressure", Double.NaN)
                    .takeIf { it.isFinite() && it in 300.0..1200.0 } ?: Double.NaN,
                isDay = current.optInt("is_day", -1),
            )
        }
        WeatherMapSnapshot(
            updatedAt = System.currentTimeMillis(),
            points = points,
            aqiAvailable = points.any { it.hasAqi },
            fieldPoints = fieldDeferred.await(),
        )
    }

    private data class FieldSpec(val rows: Int, val cols: Int)

    private val FIELD_SPECS = listOf(FieldSpec(10, 14), FieldSpec(8, 11))
    private const val FIELD_LAT_MIN = 18.0
    private const val FIELD_LAT_MAX = 54.0
    private const val FIELD_LON_MIN = 73.0
    private const val FIELD_LON_MAX = 135.0

    /** 请求覆盖中国的规则网格（经度 73–135°E，纬度 18–54°N），10×14 为主、8×11 为降级重试；绘制时再双线性加密平滑。 */
    private fun fetchFieldPoints(): List<WeatherFieldPoint> {
        var lastError: Throwable? = null
        for (spec in FIELD_SPECS) {
            try {
                val coords = ArrayList<Pair<Double, Double>>(spec.rows * spec.cols)
                for (row in 0 until spec.rows) {
                    val lat = FIELD_LAT_MIN + (FIELD_LAT_MAX - FIELD_LAT_MIN) * row / (spec.rows - 1)
                    for (col in 0 until spec.cols) {
                        val lon = FIELD_LON_MIN + (FIELD_LON_MAX - FIELD_LON_MIN) * col / (spec.cols - 1)
                        coords += lat to lon
                    }
                }
                val lats = coords.joinToString(",") { String.format(Locale.US, "%.3f", it.first) }
                val lons = coords.joinToString(",") { String.format(Locale.US, "%.3f", it.second) }
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lats&longitude=$lons" +
                    "&current=pressure_msl,cloud_cover,wind_speed_10m,wind_direction_10m,temperature_2m,precipitation,relative_humidity_2m" +
                    "&timezone=Asia%2FShanghai"
                val arr = fetchArray(url, readTimeoutMs = 20_000)
                if (arr.length() < coords.size) {
                    throw IllegalStateException("网格天气点位不足（${arr.length()}/${coords.size}）")
                }
                val result = ArrayList<WeatherFieldPoint>(coords.size)
                for (index in coords.indices) {
                    val cur = arr.optJSONObject(index)?.optJSONObject("current") ?: continue
                    val (lat, lon) = coords[index]
                    val pressure = cur.optDouble("pressure_msl", Double.NaN)
                        .takeIf { it.isFinite() && it in 400.0..1200.0 } ?: Double.NaN
                    val windSpeed = cur.optDouble("wind_speed_10m", Double.NaN)
                        .takeIf { it.isFinite() && it in 0.0..300.0 } ?: Double.NaN
                    val windDirection = cur.optDouble("wind_direction_10m", Double.NaN)
                        .takeIf { it.isFinite() } ?: Double.NaN
                    val temp = cur.optDouble("temperature_2m", Double.NaN)
                        .takeIf { it.isFinite() && it in -100.0..80.0 } ?: Double.NaN
                    val precip = cur.optDouble("precipitation", Double.NaN)
                        .takeIf { it.isFinite() && it >= 0.0 } ?: Double.NaN
                    val cloud = cur.optInt("cloud_cover", -1).coerceIn(-1, 100)
                    val humidity = cur.optInt("relative_humidity_2m", -1).coerceIn(-1, 100)
                    if (!pressure.isFinite() && cloud < 0 && !windSpeed.isFinite()) continue
                    result += WeatherFieldPoint(
                        lat = lat,
                        lon = lon,
                        pressure = pressure,
                        cloudCover = cloud,
                        windSpeed = windSpeed,
                        windDirection = windDirection,
                        temp = temp,
                        precipitation = precip,
                        humidity = humidity,
                    )
                }
                if (result.size < coords.size / 2) {
                    throw IllegalStateException("网格天气有效点位不足（${result.size}/${coords.size}）")
                }
                return result
            } catch (error: Throwable) {
                lastError = error
            }
        }
        throw lastError ?: IllegalStateException("网格天气获取失败")
    }

    private data class AirDetails(
        val aqi: Int = -1,
        val europeanAqi: Int = -1,
        val pm25: Double = Double.NaN,
        val pm10: Double = Double.NaN,
        val ozone: Double = Double.NaN,
        val no2: Double = Double.NaN,
        val so2: Double = Double.NaN,
        val co: Double = Double.NaN,
    )

    private fun finiteNonNegative(value: Double?): Double? =
        value?.takeIf { it.isFinite() && it >= 0.0 }

    /** Magnus 公式估算露点（°C），湿度过低或数据异常时返回 NaN。 */
    internal fun dewPointMagnus(tempC: Double, humidityPct: Int): Double {
        if (!tempC.isFinite() || humidityPct !in 1..100) return Double.NaN
        val rh = humidityPct / 100.0
        val a = 17.62
        val b = 243.12
        val gamma = kotlin.math.ln(rh) + (a * tempC) / (b + tempC)
        return (b * gamma) / (a - gamma)
    }

    private fun fetchArray(url: String, readTimeoutMs: Int = 12_000): JSONArray {
        val conn = (URL(url).openConnection() as? HttpURLConnection ?: throw IllegalStateException("无法创建连接")).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = readTimeoutMs
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "QingfengToolbox/${com.toolbox.allinone.core.AppVersion.NAME} (https://github.com/qingfengOfficial/qingfeng-kit)")
        }
        return try {
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("全国天气地图 HTTP $code")
            if (body.isBlank()) throw IllegalStateException("全国天气地图返回为空")
            val trimmed = body.trim()
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray().put(JSONObject(trimmed))
        } finally {
            conn.disconnect()
        }
    }

    private fun save(context: Context, snapshot: WeatherMapSnapshot) {
        val json = encode(snapshot)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_CACHE, json).apply()
    }

    internal fun encode(snapshot: WeatherMapSnapshot): String = JSONObject().apply {
        put("updatedAt", snapshot.updatedAt)
        put("aqiAvailable", snapshot.aqiAvailable)
        put("points", JSONArray().apply {
            snapshot.points.forEach { p ->
                put(JSONObject().apply {
                    fun finite(value: Double): Any = if (value.isFinite()) value else JSONObject.NULL
                    put("province", p.province); put("city", p.city); put("lat", p.lat); put("lon", p.lon)
                    put("temp", finite(p.temp)); put("precipitation", finite(p.precipitation)); put("weatherCode", p.weatherCode)
                    put("cloudCover", p.cloudCover); put("windSpeed", finite(p.windSpeed)); put("windDirection", finite(p.windDirection))
                    put("humidity", p.humidity); put("aqi", p.aqi)
                    put("feelsLike", finite(p.feelsLike)); put("pressure", finite(p.pressure))
                    put("windGust", finite(p.windGust)); put("dewPoint", finite(p.dewPoint))
                    put("tempMax", finite(p.tempMax)); put("tempMin", finite(p.tempMin))
                    put("uvIndexMax", finite(p.uvIndexMax)); put("precipProbabilityMax", p.precipProbabilityMax)
                    put("sunrise", p.sunrise); put("sunset", p.sunset)
                    put("pm25", finite(p.pm25)); put("pm10", finite(p.pm10)); put("ozone", finite(p.ozone))
                    put("no2", finite(p.no2)); put("so2", finite(p.so2)); put("co", finite(p.co))
                    put("europeanAqi", p.europeanAqi)
                    put("visibilityKm", finite(p.visibilityKm)); put("rain", finite(p.rain))
                    put("showers", finite(p.showers)); put("snowfall", finite(p.snowfall))
                    put("surfacePressure", finite(p.surfacePressure)); put("isDay", p.isDay)
                })
            }
        })
        put("fieldPoints", JSONArray().apply {
            snapshot.fieldPoints.forEach { f ->
                put(JSONArray().apply {
                    fun finite(value: Double): Any = if (value.isFinite()) value else JSONObject.NULL
                    put(f.lat); put(f.lon); put(finite(f.pressure)); put(f.cloudCover)
                    put(finite(f.windSpeed)); put(finite(f.windDirection))
                    put(finite(f.temp)); put(finite(f.precipitation)); put(f.humidity)
                })
            }
        })
    }.toString()

    internal fun decode(raw: String): WeatherMapSnapshot {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("points") ?: throw IllegalStateException("缓存缺少 points")
        val points = (0 until arr.length()).mapNotNull { index ->
            val o = arr.optJSONObject(index) ?: return@mapNotNull null
            val province = o.optString("province", "")
            val city = o.optString("city", "")
            if (province.isBlank() || city.isBlank()) return@mapNotNull null
            WeatherMapPoint(
                province = province,
                city = city,
                lat = o.optDouble("lat", 0.0),
                lon = o.optDouble("lon", 0.0),
                temp = o.optDouble("temp", Double.NaN),
                precipitation = o.optDouble("precipitation", Double.NaN),
                weatherCode = o.optInt("weatherCode", -1),
                cloudCover = o.optInt("cloudCover", -1),
                windSpeed = o.optDouble("windSpeed", Double.NaN),
                windDirection = o.optDouble("windDirection", Double.NaN),
                humidity = o.optInt("humidity", -1),
                aqi = o.optInt("aqi", -1),
                feelsLike = o.optDouble("feelsLike", Double.NaN),
                pressure = o.optDouble("pressure", Double.NaN),
                windGust = o.optDouble("windGust", Double.NaN),
                dewPoint = o.optDouble("dewPoint", Double.NaN),
                tempMax = o.optDouble("tempMax", Double.NaN),
                tempMin = o.optDouble("tempMin", Double.NaN),
                uvIndexMax = o.optDouble("uvIndexMax", Double.NaN),
                precipProbabilityMax = o.optInt("precipProbabilityMax", -1),
                sunrise = o.optString("sunrise", ""),
                sunset = o.optString("sunset", ""),
                pm25 = o.optDouble("pm25", Double.NaN),
                pm10 = o.optDouble("pm10", Double.NaN),
                ozone = o.optDouble("ozone", Double.NaN),
                no2 = o.optDouble("no2", Double.NaN),
                so2 = o.optDouble("so2", Double.NaN),
                co = o.optDouble("co", Double.NaN),
                europeanAqi = o.optInt("europeanAqi", -1),
                visibilityKm = o.optDouble("visibilityKm", Double.NaN),
                rain = o.optDouble("rain", Double.NaN),
                showers = o.optDouble("showers", Double.NaN),
                snowfall = o.optDouble("snowfall", Double.NaN),
                surfacePressure = o.optDouble("surfacePressure", Double.NaN),
                isDay = o.optInt("isDay", -1),
            )
        }
        if (points.isEmpty()) throw IllegalStateException("缓存没有地图点位")
        val fieldArr = root.optJSONArray("fieldPoints")
        val fieldPoints = if (fieldArr == null) emptyList() else (0 until fieldArr.length()).mapNotNull { index ->
            val item = fieldArr.optJSONArray(index) ?: return@mapNotNull null
            val lat = item.optDouble(0, Double.NaN)
            val lon = item.optDouble(1, Double.NaN)
            if (!lat.isFinite() || !lon.isFinite()) return@mapNotNull null
            WeatherFieldPoint(
                lat = lat,
                lon = lon,
                pressure = item.optDouble(2, Double.NaN),
                cloudCover = item.optInt(3, -1),
                windSpeed = item.optDouble(4, Double.NaN),
                windDirection = item.optDouble(5, Double.NaN),
                temp = item.optDouble(6, Double.NaN),
                precipitation = item.optDouble(7, Double.NaN),
                humidity = item.optInt(8, -1),
            )
        }
        return WeatherMapSnapshot(
            updatedAt = root.optLong("updatedAt", 0L),
            points = points,
            aqiAvailable = root.optBoolean("aqiAvailable", points.any { it.hasAqi }),
            fieldPoints = fieldPoints,
        )
    }
}