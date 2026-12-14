package com.toolbox.allinone.health

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.toolbox.allinone.MainActivity
import com.toolbox.allinone.R

/** 每两小时检查一次饮水开关并提醒；关闭开关后由 WaterIntakeStore.cancel 取消。 */
class WaterReminderWorker(
    context: Context,
    params: WorkerParameters,
) : Worker(context, params) {

    override fun doWork(): Result {
        val context = applicationContext
        val state = WaterIntakeStore.load(context)
        if (!state.reminderEnabled) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val manager = context.getSystemService(NotificationManager::class.java) ?: return Result.success()
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "饮水提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "按设定间隔提醒喝水"
                }
            )
        }
        val remaining = (state.goal - state.cups).coerceAtLeast(0)
        val text = if (remaining == 0) "今天的目标已完成，保持水分补充。" else "今天还差 $remaining 杯，起来喝口水吧。"
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("喝水时间")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "water_reminder"
        private const val NOTIFICATION_ID = 4301
    }
}
