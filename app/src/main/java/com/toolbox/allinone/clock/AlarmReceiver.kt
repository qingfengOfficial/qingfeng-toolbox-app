package com.toolbox.allinone.clock
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.data.repository.AlarmRepository
import com.toolbox.allinone.notify.StatusNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("alarm_id", -1L)
        if (id <= 0L) return
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val alarm = AlarmRepository(context).load().firstOrNull { it.id == id } ?: return@launch
                val snooze = intent.getBooleanExtra("snooze", false)
                if (!snooze && !alarm.enabled) return@launch
                AlarmRepository(context).record(id, if (snooze) "snooze_triggered" else "triggered")
                StatusNotifier.showAlarm(context, id, "闹钟提醒", alarm.label.ifBlank { alarm.timeText })
                if (alarm.repeatDays.isNotEmpty()) AlarmScheduler.schedule(context, alarm)
            } catch (e: Exception) {
                AppLogger.e(context, "Alarm", "receiver failed id=$id", e)
            } finally {
                pending.finish()
                scope.cancel()
            }
        }
    }
}
