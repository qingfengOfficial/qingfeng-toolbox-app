package com.toolbox.allinone.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.app.PendingIntent
import android.content.Intent
import com.toolbox.allinone.clock.AlarmAlertActivity
import com.toolbox.allinone.MainActivity
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.toolbox.allinone.R
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.ThemeKeys
import com.toolbox.allinone.ui.theme.ThemePresets
import com.toolbox.allinone.ui.theme.parseHexColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object StatusNotifier {
    enum class Feature { WEATHER, ALARM, CALCULATOR, CALENDAR, MEMO, HEALTH, DEVICE, FILE, CONVERT, CLEAN, SPEED, NOISE, COMPASS, QR, IR, MUSIC, TOOLS, AUTOMATION }

    private fun featureIcon(feature: Feature): Int = when (feature) {
        Feature.WEATHER -> R.drawable.ic_notify_weather
        Feature.ALARM -> R.drawable.ic_notify_alarm
        Feature.CALCULATOR -> R.drawable.ic_notify_calculator
        Feature.CALENDAR -> R.drawable.ic_notify_calendar
        Feature.MEMO -> R.drawable.ic_notify_memo
        Feature.HEALTH -> R.drawable.ic_notify_health
        Feature.DEVICE -> R.drawable.ic_notify_device
        Feature.FILE -> R.drawable.ic_notify_file
        Feature.CONVERT -> R.drawable.ic_notify_convert
        Feature.CLEAN -> R.drawable.ic_notify_clean
        Feature.SPEED -> R.drawable.ic_notify_speed
        Feature.COMPASS -> R.drawable.ic_notify_compass
        Feature.QR -> R.drawable.ic_notify_qr
        Feature.IR -> R.drawable.ic_notify_ir
        Feature.MUSIC -> R.drawable.ic_notify_music
        Feature.NOISE -> R.drawable.ic_notify_speed
        Feature.TOOLS -> R.drawable.ic_notify_tools
        Feature.AUTOMATION -> R.drawable.ic_notify_automation
    }

    private const val CHANNEL_ID = "qingfeng_status"
    private const val CHANNEL_NAME = "工具状态"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "清风工具箱内部状态通知"
            })
        }
    }

    private fun record(context: Context, title: String, message: String, feature: Feature?, route: String) {
        val prefs = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("notification_history", true)) return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { AppContainer.from(context).notifications.insert(title, message, feature?.name.orEmpty(), route) }
        }
    }

    fun showAlarm(context: Context, alarmId: Long, title: String, message: String) {
        record(context, title, message, Feature.ALARM, "clock")
        if (!context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE).getBoolean("show_notif", true)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ensureChannel(context)
        val fullScreen = Intent(context, AlarmAlertActivity::class.java).apply { putExtra("alarm_id", alarmId) }
        val requestCode = (alarmId xor (alarmId ushr 32)).toInt()
        val pi = PendingIntent.getActivity(context, requestCode, fullScreen, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val canUseFullScreen = Build.VERSION.SDK_INT < 34 ||
            runCatching { notificationManager?.canUseFullScreenIntent() == true }.getOrDefault(false)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(featureIcon(Feature.ALARM))
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pi)
        if (canUseFullScreen) builder.setFullScreenIntent(pi, true)
        val notification = builder.build()
        notificationManager?.notify(requestCode, notification)
    }

    fun show(context: Context, title: String, message: String, id: Int = 7101) = show(context, title, message, id, null, "")

    fun show(context: Context, title: String, message: String, id: Int, feature: Feature?, route: String = "") {
        record(context, title, message, feature, route)
        if (!context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE).getBoolean("show_notif", true)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ensureChannel(context)
        val prefs = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        val source = prefs.getString(ThemeKeys.COLOR_SOURCE, "dynamic") ?: "dynamic"
        val preset = prefs.getString(ThemeKeys.ACCENT, "cyan") ?: "cyan"
        val custom = prefs.getString(ThemeKeys.CUSTOM_HEX, "#00A6B7") ?: "#00A6B7"
        val accent = when (source) {
            "custom" -> parseHexColor(custom) ?: ThemePresets.first().color
            "preset" -> ThemePresets.firstOrNull { it.id == preset }?.color ?: ThemePresets.first().color
            else -> ThemePresets.first().color
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(feature?.let(::featureIcon) ?: R.drawable.ic_notification)
            .setColor(android.graphics.Color.argb(255, (accent.red * 255).toInt(), (accent.green * 255).toInt(), (accent.blue * 255).toInt()))
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        if (route.isNotBlank()) {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("com.toolbox.allinone.widget.ROUTE", route)
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setContentIntent(contentIntent)
        }
        val notification = builder.build()
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.notify(id, notification)
    }
}
