package com.toolbox.allinone.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** 原生 AppWidget 刷新入口，不再依赖 Glance updateAll。 */
object WidgetRefresh {
    private const val MUSIC_REFRESH_KEY = "music_widget_last_refresh_at"
    private const val MUSIC_REFRESH_INTERVAL_MS = 30_000L
    private val musicRefreshLock = Any()

    private val receivers = listOf(
        OverviewWidgetReceiver::class.java,
        WeatherWidgetReceiver::class.java,
        CalculatorWidgetReceiver::class.java,
        HealthWidgetReceiver::class.java,
        ToolsWidgetReceiver::class.java,
        FileWidgetReceiver::class.java,
        ClockWidgetReceiver::class.java,
        MemoWidgetReceiver::class.java,
        StepWidgetReceiver::class.java,
        InfraredWidgetReceiver::class.java,
        ConvertWidgetReceiver::class.java,
        BatteryWidgetReceiver::class.java,
        ExerciseWidgetReceiver::class.java,
        TemperatureWidgetReceiver::class.java,
        DocumentWidgetReceiver::class.java,
        FileTransferWidgetReceiver::class.java,
        MusicWidgetReceiver::class.java
    )

    suspend fun all(context: Context) {
        receivers.forEach { updateReceiver(context, it) }
    }

    fun update(context: Context, appWidgetId: Int) {
        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) ?: return
        sendUpdate(context, info.provider, intArrayOf(appWidgetId))
    }

    /** Refresh the music card after playback state changes, capped to one update per 30 seconds. */
    fun musicIfDue(context: Context) {
        val prefs = context.getSharedPreferences("toolbox_widget_state", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val shouldRefresh = synchronized(musicRefreshLock) {
            val last = prefs.getLong(MUSIC_REFRESH_KEY, 0L)
            if (now - last < MUSIC_REFRESH_INTERVAL_MS) false
            else {
                prefs.edit().putLong(MUSIC_REFRESH_KEY, now).apply()
                true
            }
        }
        if (shouldRefresh) updateReceiver(context, MusicWidgetReceiver::class.java)
    }

    /** Force a final repaint after a newly fetched album cover reaches the local cover cache. */
    fun music(context: Context) = updateReceiver(context, MusicWidgetReceiver::class.java)

    fun saveWeather(
        context: Context,
        temp: Int,
        condition: String,
        icon: String,
        city: String,
        humidity: Int = 0,
        windSpeed: Float = 0f
    ) {
        context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE)
            .edit()
            .putInt("current_temp", temp)
            .putString("current_condition", condition)
            .putString("current_icon", icon)
            .putString("current_weather_city", city)
            .putInt("current_humidity", humidity)
            .putFloat("current_wind", windSpeed)
            .putBoolean("current_is_valid", true)
            .putLong("last_refresh_at", System.currentTimeMillis())
            .apply()
        updateReceiver(context, WeatherWidgetReceiver::class.java)
        updateReceiver(context, TemperatureWidgetReceiver::class.java)
        updateReceiver(context, OverviewWidgetReceiver::class.java)
    }

    fun saveSteps(context: Context, current: Int, target: Int = 8000) {
        context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
            .edit()
            .putInt("step_count", current)
            .putInt("step_goal", target)
            .apply()
        updateReceiver(context, StepWidgetReceiver::class.java)
        updateReceiver(context, ExerciseWidgetReceiver::class.java)
        updateReceiver(context, HealthWidgetReceiver::class.java)
        updateReceiver(context, OverviewWidgetReceiver::class.java)
    }

    private fun updateReceiver(context: Context, receiver: Class<*>) {
        val component = ComponentName(context, receiver)
        val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(component)
        if (ids.isNotEmpty()) sendUpdate(context, component, ids)
    }

    private fun sendUpdate(context: Context, component: ComponentName, ids: IntArray) {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
            setComponent(component)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        context.sendBroadcast(intent)
    }
}
