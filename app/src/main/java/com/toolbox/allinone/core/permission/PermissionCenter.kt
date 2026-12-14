package com.toolbox.allinone.core.permission

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Central capability/permission definitions. UI never hard-codes permission policy. */
object PermissionCenter {
    enum class Module { WEATHER, ALARM, STEPS }

    data class Requirement(
        val module: Module,
        val title: String,
        val reason: String,
        val runtimePermissions: List<String> = emptyList(),
        val anyRuntimePermission: Boolean = false,
        val needsExactAlarm: Boolean = false
    )

    fun requirement(module: Module): Requirement = when (module) {
        Module.WEATHER -> Requirement(
            module,
            "天气需要定位权限",
            "用于获取你所在城市的天气和定位天气。你也可以拒绝后手动选择城市。",
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            anyRuntimePermission = true
        )
        Module.ALARM -> Requirement(
            module,
            "闹钟需要系统权限",
            "通知权限用于提醒你，精确闹钟权限用于尽可能准时地触发闹钟。",
            if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList(),
            needsExactAlarm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        )
        Module.STEPS -> Requirement(
            module,
            "计步需要身体活动权限",
            "用于读取系统计步传感器并持续记录步数。不会读取与计步无关的个人内容。",
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()
        )
    }

    fun missingRuntimePermissions(context: Context, requirement: Requirement): List<String> =
        requirement.runtimePermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

    fun exactAlarmAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(AlarmManager::class.java) ?: return false
        return manager.canScheduleExactAlarms()
    }

    fun isSatisfied(context: Context, requirement: Requirement): Boolean {
        val runtimeOk = if (requirement.anyRuntimePermission) {
            requirement.runtimePermissions.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        } else {
            missingRuntimePermissions(context, requirement).isEmpty()
        }
        return runtimeOk && (!requirement.needsExactAlarm || exactAlarmAllowed(context))
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        runCatching { context.startActivity(intent) }
    }
}
