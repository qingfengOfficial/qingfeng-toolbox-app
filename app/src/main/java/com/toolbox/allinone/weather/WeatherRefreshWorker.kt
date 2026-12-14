package com.toolbox.allinone.weather

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.toolbox.allinone.widget.WidgetRefresh
import java.util.concurrent.TimeUnit

/** 每小时刷新一次天气缓存；网络不可用时保留上次成功数据并由 WorkManager 重试。 */
class WeatherRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runCatching {
        val appPrefs = applicationContext.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        if (!appPrefs.getBoolean("auto_refresh", true)) return Result.success()
        val prefs = applicationContext.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE)
        val city = CityInfo(
            name = prefs.getString("city_name", "") ?: "",
            province = prefs.getString("city_province", "") ?: "",
            adcode = prefs.getString("city_adcode", "") ?: "",
            lat = prefs.getString("city_lat", "")?.toDoubleOrNull() ?: 0.0,
            lon = prefs.getString("city_lon", "")?.toDoubleOrNull() ?: 0.0,
            district = prefs.getString("city_district", "") ?: "",
            town = prefs.getString("city_town", "") ?: "",
            isLocation = prefs.getBoolean("city_location", false),
        )
        if (city.name.isBlank() && (city.lat == 0.0 || city.lon == 0.0)) return Result.success()
        val apiSettings = WeatherProviderSettingsStore.load(applicationContext)
        val service = WeatherService(
            apiSettings.activeKey,
            apiSettings.provider,
            apiSettings.customUrl,
            apiSettings.customKeyParam,
            apiSettings.customKeyHeader,
            apiSettings.qweatherHost,
        )
        val data = service.loadAll(city)
        WeatherCache.saveAsync(applicationContext, data)
        prefs.edit().putLong("last_refresh_at", System.currentTimeMillis()).apply()
        WidgetRefresh.saveWeather(
            context = applicationContext,
            temp = data.current.temp,
            condition = data.current.condition,
            icon = weatherIconKey(data.current.icon),
            city = city.displayName().ifBlank { "当前位置" },
            humidity = data.current.humidity,
            windSpeed = data.current.windSpeed.toFloat(),
        )
        Result.success()
    }.getOrElse { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
        Result.retry()
    }

    private fun weatherIconKey(icon: Int): String = when (icon) {
        0, 100 -> "sunny"
        150 -> "moon"
        1, 101, 151, 2, 102, 103, 152, 153 -> "partly_cloudy"
        3, 104, 154 -> "cloudy"
        45, 48, 500, 501, 502, 503, 504, 509, 510, 511, 512, 513, 514, 515 -> "fog"
        51, 53, 55, 300, 301, 305, 306, 307, 308, 309, 310, 311, 312, 61, 63, 65, 80, 81, 82, 302, 303, 304 -> "rain"
        66, 67, 71, 73, 75, 77, 85, 86, 400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 456, 457 -> "snow"
        95, 96, 99 -> "storm"
        else -> "partly_cloudy"
    }

    companion object {
        private const val UNIQUE_NAME = "qingfeng_weather_hourly_refresh"
        fun schedule(context: Context) {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val request = PeriodicWorkRequestBuilder<WeatherRefreshWorker>(1, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
