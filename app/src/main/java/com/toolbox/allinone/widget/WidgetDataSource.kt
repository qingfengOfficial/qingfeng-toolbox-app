package com.toolbox.allinone.widget

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.domain.RecentOperationManager
import com.toolbox.allinone.filetools.FileViewerSupport
import com.toolbox.allinone.weather.WeatherCache
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import java.util.Calendar

/** 小组件共享数据模型。RemoteViews 与业务层之间只通过这些轻量 DTO 交换数据。 */
data class WidgetHourlyForecast(
    val hour: String,
    val temp: Int,
    val precipitationChance: Int
)

data class WidgetWeather(
    val temp: Int = 0,
    val feelsLike: Int = 0,
    val condition: String = "",
    val icon: String = "partly_cloudy",
    val city: String = "当前位置",
    val humidity: Int = 0,
    val windSpeed: Float = 0f,
    val sunrise: String = "",
    val sunset: String = "",
    val hourly: List<WidgetHourlyForecast> = emptyList(),
    val lastRefreshAt: Long = 0L,
    /** Explicit provenance flag shared by desktop renderers and in-app previews. */
    val available: Boolean = false
)

data class WidgetAlarm(
    val timeText: String = "",
    val label: String = "",
    val deltaMinutes: Int = 0
)

data class WidgetSteps(
    val current: Int = 0,
    val target: Int = 8000
)

data class WidgetBattery(
    val level: Int,
    val charging: Boolean
)

data class WidgetRecentTool(
    val name: String,
    val route: String
)

data class WidgetRecentFile(
    val name: String,
    val count: Int
)

data class WidgetInfrared(
    val supported: Boolean,
    val controllerCount: Int
)

data class WidgetTransfer(
    val summary: String,
    val count: Int,
    val successCount: Int
)

data class WidgetConversion(
    val sourceName: String,
    val targetExtension: String,
    val status: String,
    val progress: Int,
    val message: String
)

object WidgetDataSource {
    private const val WEATHER_STALE_AFTER_MS = 3L * 60L * 60L * 1000L
    private const val WEATHER_FUTURE_CLOCK_TOLERANCE_MS = 5L * 60L * 1000L

    /** Distinguish a fresh observation from a readable-but-old cache in both preview and launcher. */
    fun weatherStatus(weather: WidgetWeather, nowMs: Long = System.currentTimeMillis()): String = when {
        !weather.available -> "待同步"
        weather.lastRefreshAt <= 0L -> "缓存数据"
        weather.lastRefreshAt - nowMs > WEATHER_FUTURE_CLOCK_TOLERANCE_MS -> "时间异常"
        nowMs - weather.lastRefreshAt > WEATHER_STALE_AFTER_MS -> "数据较旧"
        else -> "实时"
    }

    fun loadWeather(context: Context): WidgetWeather {
        val prefs = context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE)
        val storedCondition = prefs.getString("current_condition", "") ?: ""
        val storedRefresh = prefs.getLong("last_refresh_at", 0L)
        val storedIsValid = prefs.getBoolean("current_is_valid", false)
        // The full cache carries hourly/sunrise details; the lightweight preferences remain the
        // fast source for the current observation written by WidgetRefresh.saveWeather().
        val cached = runCatching { WeatherCache.load(context) }.getOrNull()
        val cachedCurrent = cached?.current?.takeIf { it.isValid }
        val hourly = cached?.hourly.orEmpty()
        val localHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val firstFutureIndex = hourly.indexOfFirst { (it.hour.toIntOrNull() ?: -1) >= localHour }
            .let { if (it >= 0) it else 0 }
        val forecast = hourly.drop(firstFutureIndex).take(4).map {
            WidgetHourlyForecast(
                hour = it.hour.toIntOrNull()?.coerceIn(0, 23)?.let { value -> "%02d".format(value) } ?: it.hour.take(2),
                temp = it.temp,
                precipitationChance = it.pop.coerceIn(0, 100)
            )
        }
        val sunrise = cachedCurrent?.sunrise?.takeIf { it.isNotBlank() }
            ?: cached?.daily?.firstOrNull()?.sunrise.orEmpty()
        val sunset = cachedCurrent?.sunset?.takeIf { it.isNotBlank() }
            ?: cached?.daily?.firstOrNull()?.sunset.orEmpty()

        if (storedIsValid && storedRefresh > 0L) {
            val temp = prefs.getInt("current_temp", 0)
            return WidgetWeather(
                temp = temp,
                feelsLike = cachedCurrent?.feelsLike ?: temp,
                condition = storedCondition,
                icon = prefs.getString("current_icon", "partly_cloudy") ?: "partly_cloudy",
                city = prefs.getString("current_weather_city", prefs.getString("city_name", "当前位置")) ?: "当前位置",
                humidity = prefs.getInt("current_humidity", 0),
                windSpeed = prefs.getFloat("current_wind", 0f),
                sunrise = sunrise,
                sunset = sunset,
                hourly = forecast,
                lastRefreshAt = storedRefresh,
                available = true
            )
        }

        if (cachedCurrent != null) {
            return WidgetWeather(
                temp = cachedCurrent.temp,
                feelsLike = cachedCurrent.feelsLike,
                condition = cachedCurrent.condition,
                icon = cachedCurrent.icon.toWidgetWeatherIcon(cachedCurrent.condition),
                city = cached?.city?.displayName().orEmpty().ifBlank { "当前位置" },
                humidity = cachedCurrent.humidity,
                windSpeed = cachedCurrent.windSpeed.toFloat(),
                sunrise = sunrise,
                sunset = sunset,
                hourly = forecast,
                lastRefreshAt = WeatherCache.cacheTime(context),
                available = true
            )
        }

        return WidgetWeather()
    }

    private fun Int.toWidgetWeatherIcon(condition: String): String {
        val text = condition.lowercase()
        return when {
            text.contains("雷") -> "storm"
            text.contains("雨") -> "rain"
            text.contains("雪") -> "snow"
            text.contains("云") || text.contains("阴") || text.contains("雾") -> "cloudy"
            else -> "sunny"
        }
    }

    suspend fun loadNextAlarm(context: Context): WidgetAlarm? {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.nextAlarmClock?.let { info ->
                val cal = Calendar.getInstance().apply { timeInMillis = info.triggerTime }
                val h = cal.get(Calendar.HOUR_OF_DAY)
                val m = cal.get(Calendar.MINUTE)
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                val delta = ((h * 60 + m) - nowMin + 1440) % 1440
                return WidgetAlarm("%02d:%02d".format(h, m), "", delta)
            }
        } catch (_: Exception) {
        }

        try {
            val json = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
                .getString("alarms", null) ?: ""
            if (json.isNotBlank()) {
                val arr = JSONArray(json)
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                var nearest: WidgetAlarm? = null
                var nearestDelta = Int.MAX_VALUE
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    if (!obj.optBoolean("enabled", true)) continue
                    val h = obj.optInt("hour", 0)
                    val m = obj.optInt("minute", 0)
                    val delta = ((h * 60 + m) - nowMin + 1440) % 1440
                    if (delta < nearestDelta) {
                        nearestDelta = delta
                        nearest = WidgetAlarm(
                            timeText = "%02d:%02d".format(h, m),
                            label = obj.optString("label", ""),
                            deltaMinutes = delta
                        )
                    }
                }
                if (nearest != null) return nearest
            }
        } catch (_: Exception) {
        }

        return runCatching {
            AppContainer.from(context).alarm.load().firstOrNull { it.enabled }?.let { item ->
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                val rawDelta = ((item.hour * 60 + item.minute) - nowMin + 1440) % 1440
                WidgetAlarm(
                    timeText = "%02d:%02d".format(item.hour, item.minute),
                    label = item.label,
                    deltaMinutes = if (rawDelta == 0) 1440 else rawDelta
                )
            }
        }.getOrNull()
    }

    fun loadSteps(context: Context): WidgetSteps {
        val prefs = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        return WidgetSteps(
            current = prefs.getInt("step_count", 0),
            target = prefs.getInt("step_goal", 8000).coerceAtLeast(1)
        )
    }

    suspend fun loadMemoCount(context: Context): Int = runCatching {
        AppContainer.from(context).memo.loadActive().size
    }.getOrElse {
        runCatching {
            context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
                .getString("memo_items", null)?.let { JSONArray(it).length() } ?: 0
        }.getOrDefault(0)
    }


    fun loadRecentTools(context: Context, limit: Int = 3): List<WidgetRecentTool> {
        val recentRoutes = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
            .getString("recent_tools_order", "")
            .orEmpty()
            .split("|")
            .filter { it.isNotBlank() }
            .distinct()
            .take(limit.coerceAtLeast(1))
        val names = mapOf(
            "tool_calc" to "计算器",
            "tool_converter" to "单位换算",
            "tool_currency" to "汇率换算",
            "tool_text" to "文字工具",
            "file_tools" to "文件工具",
            "tool_qrcode" to "二维码",
            "tool_random" to "随机工具",
            "tool_password" to "密码生成",
            "tool_memo" to "备忘录",
            "statistics" to "数据统计",
            "calendar" to "日历",
            "tool_date" to "日期计算",
            "compass" to "指南针",
            "tool_level" to "水平仪",
            "tool_flash" to "手电筒",
            "tool_magnifier" to "放大镜",
            "tool_infrared" to "红外遥控",
            "tool_color" to "颜色工具",
            "tool_icons" to "图标库",
            "tool_device" to "设备信息",
            "tool_speed" to "网速测试",
            "tool_health" to "健康工具",
            "tool_index" to "工具索引",
            "automation" to "自动化",
            "life_tools" to "生活工具",
            "life_wish_capsule" to "愿望胶囊",
            "life_decision" to "现实权衡",
            "life_weekly_review" to "每周复盘",
            "life_growth_tree" to "成长树打卡",
            "life_timeline" to "人生时间轴"
        )
        return recentRoutes.map { route -> WidgetRecentTool(names[route] ?: route, route) }
    }

    fun loadRecentFiles(context: Context, limit: Int = 4): List<WidgetRecentFile> =
        runCatching {
            val files = FileViewerSupport.recent(context, limit.coerceIn(1, 8))
            files.map { (_, name) ->
                WidgetRecentFile(name = name.ifBlank { "未命名文件" }, count = files.size)
            }
        }.getOrDefault(emptyList())

    suspend fun loadInfrared(context: Context): WidgetInfrared = runCatching {
        val service = AppContainer.from(context).infrared
        val supported = service.transmitter.supported
        val count = if (supported) service.controllers("").size else 0
        WidgetInfrared(supported = supported, controllerCount = count)
    }.getOrDefault(WidgetInfrared(false, 0))

    fun isHealthPermissionGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun loadTransfer(context: Context): WidgetTransfer {
        return runCatching {
            val raw = context.getSharedPreferences("qf_file_share", Context.MODE_PRIVATE)
                .getString("history", "[]") ?: "[]"
            val array = JSONArray(raw)
            var success = 0
            var lastSummary = "等待发送"
            for (i in 0 until minOf(array.length(), 8)) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optBoolean("success")) success++
                if (i == 0) {
                    val name = obj.optString("name").ifBlank { "文件" }
                    val message = obj.optString("message").ifBlank { if (obj.optBoolean("success")) "已完成" else "处理失败" }
                    lastSummary = "$name · $message"
                }
            }
            WidgetTransfer(lastSummary, minOf(array.length(), 8), success)
        }.getOrDefault(WidgetTransfer("等待发送", 0, 0))
    }

    suspend fun loadLatestConversion(context: Context): WidgetConversion? = runCatching {
        AppContainer.from(context).conversionTasks.tasks.first().firstOrNull()?.let { task ->
            WidgetConversion(
                sourceName = task.sourceName.ifBlank { "文件" },
                targetExtension = task.targetExtension.ifBlank { "?" }.uppercase(),
                status = task.status,
                progress = task.progress.coerceIn(0, 100),
                message = task.message
            )
        }
    }.getOrNull()

    fun loadRecentOperationCount(context: Context, route: String): Int =
        RecentOperationManager.readAll(context).count { it.route == route }

    fun loadBattery(context: Context): WidgetBattery {
        val sticky = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        return WidgetBattery(
            level = level.coerceIn(0, 100),
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        )
    }
}
