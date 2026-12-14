package com.toolbox.allinone.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.notify.StatusNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.toolbox.allinone.action.AUTOMATION") return
        val id = intent.getLongExtra(AutomationScheduler.EXTRA_ID, Long.MIN_VALUE)
        if (id == Long.MIN_VALUE) return
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val repository = AutomationRepository(context)
                val rule = repository.load().firstOrNull { it.id == id }
                if (rule == null || !rule.enabled) return@launch
                repository.markRun(id)
                val route = if (rule.action == AutomationAction.NotifyAndOpen) rule.route else ""
                StatusNotifier.show(
                    context = context,
                    title = "自动化 · ${rule.name}",
                    message = rule.message,
                    id = automationNotificationId(id),
                    feature = StatusNotifier.Feature.AUTOMATION,
                    route = route
                )
                if (rule.repeatDays.isEmpty()) {
                    repository.setEnabled(id, false)
                    AutomationScheduler.cancel(context, id)
                } else {
                    AutomationScheduler.schedule(context, rule)
                }
                AppLogger.i(context, "Automation", "executed id=$id action=${rule.action.name}")
            } catch (t: Throwable) {
                AppLogger.e(context, "Automation", "receiver failed id=$id", t)
            } finally {
                pending.finish()
                scope.cancel()
            }
        }
    }

    private fun automationNotificationId(id: Long): Int = 930000 + ((id xor (id ushr 32)).toInt() and 0x7fff)
}
