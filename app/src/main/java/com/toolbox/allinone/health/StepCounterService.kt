package com.toolbox.allinone.health

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.toolbox.allinone.R
import com.toolbox.allinone.widget.WidgetRefresh
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.data.db.StepRecordEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StepCounterService : Service(), SensorEventListener {
    private val prefs by lazy { getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    // 【P2-10】SimpleDateFormat 缓存（原实现在传感器回调里每次新建，步频 1-2Hz 时反复分配）
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private var sensorManager: SensorManager? = null
    private var sensor: Sensor? = null
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var lastPublishedSteps = -1
    private var lastPersistedSteps = -1
    private var lastPersistAt = 0L
    private var lastWidgetRefreshSteps = -1
    private var lastWidgetRefreshAt = 0L
    // 【P2-10】SP 写节流：≥800ms 才写一次 prefs（传感器事件远快于 UI 需要）
    private var lastPrefsWriteAt = 0L
    @Volatile private var resetBaselineOnNextSensorEvent = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification("正在记录今日步数"))
        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) {
            prefs.edit().putBoolean("step_service_enabled", false).apply()
            stopSelf()
            return
        }
        val registered = runCatching {
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI) == true
        }.getOrDefault(false)
        if (!registered) {
            prefs.edit().putBoolean("step_service_enabled", false).apply()
            stopSelf()
        } else {
            prefs.edit().putBoolean("step_service_enabled", true).apply()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RESET_TODAY) resetBaselineOnNextSensorEvent = true
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        val raw = event.values.firstOrNull()?.toLong() ?: return
        val date = dateFormat.format(Date())
        val savedDate = prefs.getString(KEY_DATE, null)
        var baseline = prefs.getLong(KEY_BASELINE, -1L)
        if (resetBaselineOnNextSensorEvent) {
            resetBaselineOnNextSensorEvent = false
            baseline = raw
            prefs.edit()
                .putString(KEY_DATE, date)
                .putLong(KEY_BASELINE, baseline)
                .putInt("step_count", 0)
                .putFloat("step_calories", 0f)
                .putFloat("step_distance_km", 0f)
                .putInt("step_active_minutes", 0)
                .apply()
            lastPublishedSteps = 0
            lastPersistedSteps = 0
            lastWidgetRefreshSteps = 0
            WidgetRefresh.saveSteps(this, 0, prefs.getInt("step_goal", 8000).coerceAtLeast(1))
            serviceScope.launch {
                runCatching {
                    AppDatabase.get(this@StepCounterService).stepDao().upsert(
                        StepRecordEntity(dateKey = date, steps = 0, distanceKm = 0.0, calories = 0.0, activeMinutes = 0)
                    )
                }
            }
            return
        }
        if (savedDate != date || baseline < 0L || raw < baseline) {
            baseline = raw
            prefs.edit().putString(KEY_DATE, date).putLong(KEY_BASELINE, baseline).putInt("step_count", 0).apply()
        }
        val steps = (raw - baseline).coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val target = prefs.getInt("step_goal", 8000).coerceAtLeast(1)
        // 【P2-10】SP 写节流：≥800ms 才合并写一次（原实现每次事件 2 次 apply）
        val now = System.currentTimeMillis()
        if (now - lastPrefsWriteAt >= 800L) {
            lastPrefsWriteAt = now
            prefs.edit()
                .putBoolean("step_service_enabled", true)
                .putInt("step_count", steps)
                .putFloat("step_calories", steps * 0.04f)
                .putFloat("step_distance_km", steps * 0.0007f)
                .putInt("step_active_minutes", steps / 100)
                .apply()
            // 桌面小组件不需要跟随每个步数事件重绘。数据仍按上述节流写入，
            // 但只有步数累计变化达到 50 步、距离上次刷新 15 秒，或刚好完成目标时才触发 AppWidget。
            val reachedGoal = steps >= target && lastWidgetRefreshSteps in 0 until target
            val stepCountReset = lastWidgetRefreshSteps >= 0 && steps < lastWidgetRefreshSteps
            val enoughDelta = lastWidgetRefreshSteps < 0 || steps - lastWidgetRefreshSteps >= 50
            val refreshIntervalElapsed = now - lastWidgetRefreshAt >= 15_000L
            if (reachedGoal || stepCountReset || enoughDelta || refreshIntervalElapsed) {
                lastWidgetRefreshSteps = steps
                lastWidgetRefreshAt = now
                WidgetRefresh.saveSteps(this, steps, target)
            }
        }
        if (steps != lastPersistedSteps && (now - lastPersistAt >= 5_000L || lastPersistedSteps < 0)) {
            lastPersistedSteps = steps
            lastPersistAt = now
            serviceScope.launch {
                runCatching {
                    AppDatabase.get(this@StepCounterService).stepDao().upsert(
                        StepRecordEntity(
                            dateKey = date, steps = steps, distanceKm = steps * 0.0007,
                            calories = steps * 0.04, activeMinutes = steps / 100
                        )
                    )
                }
            }
        }
        if (steps != lastPublishedSteps) {
            lastPublishedSteps = steps
            val manager = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager
            manager?.notify(NOTIFICATION_ID, notification("$steps / $target 步"))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onDestroy() {
        sensorManager?.unregisterListener(this)
        prefs.edit().putBoolean("step_service_enabled", false).apply()
        serviceScope.cancel()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(text: String): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("清风计步")
        .setContentText(text)
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .build()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(android.app.NotificationChannel(CHANNEL_ID, "计步服务", android.app.NotificationManager.IMPORTANCE_LOW))
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "qingfeng_steps"
        private const val NOTIFICATION_ID = 7201
        private const val KEY_DATE = "step_sensor_date"
        private const val KEY_BASELINE = "step_sensor_baseline"
        private const val ACTION_RESET_TODAY = "com.toolbox.allinone.health.RESET_TODAY"
        fun start(context: Context) {
            val prefs = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
            prefs.edit().putBoolean("step_service_enabled", true).apply()
            val intent = Intent(context, StepCounterService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
            }.onFailure { prefs.edit().putBoolean("step_service_enabled", false).apply() }
        }
        fun stop(context: Context) {
            context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE).edit().putBoolean("step_service_enabled", false).apply()
            context.stopService(Intent(context, StepCounterService::class.java))
        }
        fun resetToday(context: Context) {
            val prefs = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
            val enabled = prefs.getBoolean("step_service_enabled", false)
            if (enabled) {
                val intent = Intent(context, StepCounterService::class.java).setAction(ACTION_RESET_TODAY)
                runCatching {
                    if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
                }.onFailure {
                    prefs.edit().putInt("step_count", 0).putFloat("step_calories", 0f)
                        .putFloat("step_distance_km", 0f).putInt("step_active_minutes", 0)
                        .remove(KEY_BASELINE).remove(KEY_DATE).apply()
                }
            } else {
                prefs.edit().putInt("step_count", 0).putFloat("step_calories", 0f)
                    .putFloat("step_distance_km", 0f).putInt("step_active_minutes", 0)
                    .remove(KEY_BASELINE).remove(KEY_DATE).apply()
            }
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                runCatching {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    AppDatabase.get(context.applicationContext).stepDao().upsert(
                        StepRecordEntity(dateKey = date, steps = 0, distanceKm = 0.0, calories = 0.0, activeMinutes = 0)
                    )
                }
            }
        }
    }
}
