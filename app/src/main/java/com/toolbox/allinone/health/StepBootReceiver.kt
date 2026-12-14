package com.toolbox.allinone.health

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class StepBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val enabled = context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE).getBoolean("step_service_enabled", false)
        if (enabled) runCatching { StepCounterService.start(context) }
    }
}
