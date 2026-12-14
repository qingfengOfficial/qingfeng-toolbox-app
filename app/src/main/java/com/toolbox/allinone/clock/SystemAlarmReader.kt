package com.toolbox.allinone.clock

import android.app.AlarmManager
import android.content.Context
import android.os.Build

object SystemAlarmReader {
    fun nextAlarm(context: Context): AlarmManager.AlarmClockInfo? = runCatching {
        context.getSystemService(AlarmManager::class.java)?.nextAlarmClock
    }.getOrNull()

    fun nextAlarmTime(context: Context): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return null
        return nextAlarm(context)?.triggerTime
    }
}
