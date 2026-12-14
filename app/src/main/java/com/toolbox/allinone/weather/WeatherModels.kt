package com.toolbox.allinone.weather

/**
 * 中国天气数据模型（参考 MIUI 天气 / 华为天气设计）
 */

data class WeatherData(
    val city: CityInfo = CityInfo(),
    val current: CurrentWeather = CurrentWeather(),
    val hourly: List<HourlyForecast> = emptyList(),
    val daily: List<DailyForecast> = emptyList(),
    val alerts: List<WeatherAlert> = emptyList(),
    /** True only when the latest alert request completed successfully, even if no warnings exist. */
    val alertsAvailable: Boolean = false,
    val airQuality: AirQuality? = null,
    val indices: List<LifeIndex> = emptyList(),
    val precipitation: Precipitation? = null,
    /** Actual source/degradation information for the last successful load. */
    val diagnostics: WeatherDiagnostics = WeatherDiagnostics(),
)

data class WeatherDiagnostics(
    val sourceLabel: String = "",
    val fallbackUsed: Boolean = false,
    val degradedSections: List<String> = emptyList(),
    val unavailableSections: List<String> = emptyList(),
    val checkedAt: Long = 0L,
    val safeMessage: String = "",
)

data class WeatherConnectionTestResult(
    val success: Boolean,
    val sourceLabel: String,
    val httpStatus: Int? = null,
    val elapsedMs: Long = 0L,
    val fallbackUsed: Boolean = false,
    val message: String,
)

data class CityInfo(
    val name: String = "",
    val province: String = "",
    val adcode: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val district: String = "",
    val town: String = "",
    val isLocation: Boolean = false
) {
    fun displayName(): String = listOf(province, name, district, town)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" · ")
}

data class CurrentWeather(
    val temp: Int = 0, val feelsLike: Int = 0,
    val condition: String = "天气待同步", val icon: Int = 0,
    val humidity: Int = 0, val windDir: String = "",
    val windSpeed: Double = 0.0, val windScale: String = "",
    val pressure: Int = 0, val visibility: Double = 0.0,
    val cloudCover: Int = 0, val dewPoint: Int = 0,
    val uvIndex: Int = 0, val sunrise: String = "",
    val sunset: String = "", val observeTime: String = "",
    /** False means this model is only an empty/loading placeholder, not a weather observation. */
    val isValid: Boolean = false,
)

data class HourlyForecast(
    val hour: String = "00", val temp: Int = 0,
    val condition: String = "未知", val icon: Int = 0,
    val pop: Int = 0, val windDir: String = "",
    val windSpeed: Double = 0.0, val humidity: Int = 0,
    val pressure: Int = 0, val windScale: String = ""
)

data class DailyForecast(
    val date: String = "", val weekDay: String = "",
    val iconDay: Int = 0, val iconNight: Int = 0,
    val conditionDay: String = "", val conditionNight: String = "",
    val tempMax: Int = 0, val tempMin: Int = 0,
    val pop: Int = 0, val windDir: String = "",
    val windScaleDay: String = "", val windScaleNight: String = "",
    val sunrise: String = "", val sunset: String = "",
    val uvIndex: Int = 0, val humidity: Int = 0, val pressure: Int = 0
)

data class WeatherAlert(
    val title: String = "", val level: String = "",
    val type: String = "", val content: String = "",
    val pubTime: String = "", val startTime: String = "",
    val endTime: String = "", val severity: Int = 0
)

data class AirQuality(
    val aqi: Int = 0, val level: String = "未知",
    val category: String = "未知", val pm25: Double = 0.0,
    val pm10: Double = 0.0, val o3: Double = 0.0,
    val no2: Double = 0.0, val so2: Double = 0.0,
    val co: Double = 0.0, val primaryPollutant: String = "",
    val description: String = ""
)

data class LifeIndex(
    val name: String = "", val category: String = "",
    val level: Int = 0, val description: String = "",
    val icon: String = ""
)

data class Precipitation(
    val summary: String = "",
    val minutely: List<Intensity> = emptyList()
)

data class Intensity(val time: String = "", val value: Double = 0.0)

data class TyphoonData(
    val name: String = "", val nameCn: String = "",
    val number: String = "", val intensity: String = "",
    val level: Int = 0, val centerLat: Double = 0.0,
    val centerLon: Double = 0.0, val maxWind: Double = 0.0,
    val maxWindScale: String = "", val pressure: Int = 0,
    val moveDir: String = "", val moveSpeed: Double = 0.0,
    val radius7: Double = 0.0, val radius10: Double = 0.0,
    val forecastTrack: List<TyphoonPoint> = emptyList(),
    val pastTrack: List<TyphoonPoint> = emptyList(),
    val pubTime: String = ""
)

data class TyphoonPoint(
    val lat: Double = 0.0, val lon: Double = 0.0,
    val time: String = "", val maxWind: Double = 0.0,
    val pressure: Int = 0, val intensity: String = "",
    val type: String = "forecast"
)
