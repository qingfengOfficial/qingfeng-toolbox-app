package com.toolbox.allinone.media

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/** R97：后台播放系统状态查询与设置页跳转（不新增权限，不直接拉起电池优化豁免弹窗）。 */
object MusicBackgroundController {
    fun readState(context: Context): MusicBackgroundState {
        val app = context.applicationContext
        val notificationManager = runCatching {
            app.getSystemService(NotificationManager::class.java)
        }.getOrNull()
        val notificationsEnabled = runCatching {
            notificationManager?.areNotificationsEnabled() ?: true
        }.getOrDefault(true)
        val channelEnabled = runCatching {
            val channel = notificationManager?.getNotificationChannel(MusicPlaybackService.CHANNEL_ID)
            channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
        }.getOrDefault(true)
        val ignoringBattery = runCatching {
            app.getSystemService(PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(app.packageName) ?: false
        }.getOrDefault(false)
        val restricted = runCatching {
            app.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted ?: false
        }.getOrDefault(false)
        return MusicBackgroundState(
            notificationsEnabled = notificationsEnabled,
            channelEnabled = channelEnabled,
            ignoringBatteryOptimizations = ignoringBattery,
            backgroundRestricted = restricted,
        )
    }

    fun openAppDetails(context: Context): Boolean = launch(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
    )

    fun openNotificationSettings(context: Context): Boolean = launch(
        context,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    fun openChannelSettings(context: Context): Boolean = launch(
        context,
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, MusicPlaybackService.CHANNEL_ID),
    )

    fun openBatteryOptimizationSettings(context: Context): Boolean = launch(
        context,
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )

    /** 自启动无统一系统入口：优先尝试应用详情页，由用户在各厂商的权限/自启动入口中开启。 */
    fun openAutostartSettings(context: Context): Boolean = openAppDetails(context)

    private fun launch(context: Context, intent: Intent): Boolean = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
