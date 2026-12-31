package com.toolbox.allinone.clock

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.data.repository.AlarmRepository
import com.toolbox.allinone.media.MusicReminderStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val supportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
        if (intent.action !in supportedActions) return
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                AlarmScheduler.rescheduleAll(context, AlarmRepository(context).load())
                MusicReminderStore.rescheduleAfterBoot(context)
                AppLogger.i(context, "Alarm", "alarms rescheduled after ${intent.action}")
            } catch (e: Exception) {
                AppLogger.e(context, "Alarm", "boot reschedule failed", e)
            } finally {
                pending.finish()
                scope.cancel()
            }
        }
    }
}
