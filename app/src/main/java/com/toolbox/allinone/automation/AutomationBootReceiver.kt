package com.toolbox.allinone.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.toolbox.allinone.core.AppLogger

class AutomationBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching {
            AutomationScheduler.scheduleAll(context, AutomationRepository(context).load())
            AppLogger.i(context, "Automation", "boot rescheduled")
        }.onFailure { AppLogger.e(context, "Automation", "boot reschedule failed", it) }
    }
}
