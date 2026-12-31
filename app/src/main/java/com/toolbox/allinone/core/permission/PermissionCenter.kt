package com.toolbox.allinone.core.permission

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** Central capability/permission definitions. UI never hard-codes permission policy. */
object PermissionCenter {
    enum class Module(val title: String) {
        WEATHER("天气定位"),
        ALARM("闹钟提醒"),
        STEPS("计步传感器"),
        CAMERA("相机扫码 / 放大镜"),
        MICROPHONE("麦克风分贝 / 听歌识曲"),
        AUDIO_LIBRARY("本地音乐扫描"),
        ALL_FILES("文件管理全盘访问"),
        INSTALL_APPS("应用内更新安装")
    }

    data class Requirement(
        val module: Module,
        val title: String,
        val reason: String,
        val runtimePermissions: List<String> = emptyList(),
        val anyRuntimePermission: Boolean = false,
        val needsExactAlarm: Boolean = false,
        val needsFullScreenIntent: Boolean = false,
        val needsAllFilesAccess: Boolean = false,
        val needsInstallUnknownApps: Boolean = false,
    ) {
        val needsSpecialSettings: Boolean
            get() = needsExactAlarm || needsFullScreenIntent || needsAllFilesAccess || needsInstallUnknownApps
    }

    private const val PREFS = "permission_requests"
    private const val FULL_SCREEN_INTENT_SETTINGS = "android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT"

    /**
     * 纯函数版本策略：运行时权限列表随 Android 版本变化。
     * Android 13+ 用 READ_MEDIA_AUDIO，Android 10–12 用 READ_EXTERNAL_STORAGE；
     * Android 13+ 才需要 POST_NOTIFICATIONS。
     */
    fun runtimePermissionsFor(module: Module, sdkInt: Int): List<String> = when (module) {
        Module.WEATHER -> listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        Module.ALARM -> if (sdkInt >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
        Module.STEPS -> if (sdkInt >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()
        Module.CAMERA -> listOf(Manifest.permission.CAMERA)
        Module.MICROPHONE -> listOf(Manifest.permission.RECORD_AUDIO)
        Module.AUDIO_LIBRARY -> if (sdkInt >= 33) {
            listOf(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        // Android 10（API 29）仍走旧版共享存储模型：需要读写外部存储运行时权限；
        // Android 11+（API 30+）改为「所有文件访问」特殊权限，没有运行时权限。
        Module.ALL_FILES -> if (sdkInt < Build.VERSION_CODES.R) {
            listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            )
        } else {
            emptyList()
        }
        Module.INSTALL_APPS -> emptyList()
    }

    fun requiresExactAlarm(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.S
    fun requiresFullScreenIntent(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    fun requiresAllFilesAccess(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.R
    fun requiresInstallUnknownApps(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.O

    fun requirement(module: Module, sdkInt: Int = Build.VERSION.SDK_INT): Requirement {
        val sdk = sdkInt
        val runtime = runtimePermissionsFor(module, sdk)
        return when (module) {
            Module.WEATHER -> Requirement(
                module,
                "天气需要定位权限",
                if (sdk >= Build.VERSION_CODES.S) "用于获取你所在城市的天气和定位天气。Android 12+ 可只授予大致位置；拒绝后仍可手动选择城市。"
                else "用于获取你所在城市的天气和定位天气。可以拒绝后手动选择城市；Android 11 及以下需要精确位置才能自动定位。",
                runtime,
                // Android 12+ 可选择“大致位置”（仅 COARSE）；Android 11 及以下请求精确位置时系统会同时授予 COARSE。
                anyRuntimePermission = sdk >= Build.VERSION_CODES.S,
            )
            Module.ALARM -> Requirement(
                module,
                "闹钟需要系统提醒权限",
                "通知权限用于显示闹钟提醒；Android 12+ 的精确闹钟保证准时响铃；Android 14+ 的全屏提醒用于锁屏弹出闹钟页。拒绝后仍可手动保存闹钟，但提醒可能延迟或不弹全屏。",
                runtime,
                needsExactAlarm = requiresExactAlarm(sdk),
                needsFullScreenIntent = requiresFullScreenIntent(sdk),
            )
            Module.STEPS -> Requirement(
                module,
                "计步需要身体活动权限",
                "用于读取系统计步传感器并持续记录步数。不会读取与计步无关的个人内容。",
                runtime,
            )
            Module.CAMERA -> Requirement(
                module,
                "扫码 / 放大镜需要相机权限",
                "用于相机实时取景、扫码、放大镜与冻结画面；相册识码走系统照片选择器，不需要相机权限。",
                runtime,
            )
            Module.MICROPHONE -> Requirement(
                module,
                "分贝仪 / 听歌识曲需要麦克风权限",
                "分贝仪只读取实时振幅，听歌识曲只在本机计算 6 秒声学指纹并上传指纹（不上传原始录音）。",
                runtime,
            )
            Module.AUDIO_LIBRARY -> Requirement(
                module,
                "本地音乐需要音频读取权限",
                if (sdk >= 33) "Android 13+ 使用 READ_MEDIA_AUDIO 读取系统音乐库；不会访问图片、视频或文档。"
                else "Android 10–12 使用 READ_EXTERNAL_STORAGE 读取系统音乐库（MediaStore）。",
                runtime,
            )
            Module.ALL_FILES -> Requirement(
                module,
                if (sdk >= Build.VERSION_CODES.R) "文件管理需要「所有文件访问」" else "文件管理需要存储读写权限",
                if (sdk >= Build.VERSION_CODES.R) {
                    "Android 11+ 若要免去逐个目录授权、直接浏览全盘（/Android/data 除外），需要到系统设置开启「所有文件访问」。不开启也可以用下面的 SAF 方式逐个选择文件夹。"
                } else {
                    "Android 10 仍使用旧版共享存储：需要允许读取/写入外部存储，文件管理才能直接浏览和修改公共目录。不授权也可以逐个选择文件夹（SAF）。"
                },
                runtime,
                needsAllFilesAccess = requiresAllFilesAccess(sdk),
            )
            Module.INSTALL_APPS -> Requirement(
                module,
                "应用内更新需要「安装未知应用」",
                "下载新版 APK 后需要允许本应用安装未知应用，系统才会弹出安装确认页。",
                needsInstallUnknownApps = requiresInstallUnknownApps(sdk),
            )
        }
    }

    fun allRequirements(sdkInt: Int = Build.VERSION.SDK_INT): List<Requirement> =
        Module.entries.map { requirement(it, sdkInt) }

    // ── 运行时权限状态 ──────────────────────────────────────────────

    fun isRuntimeGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun missingRuntimePermissions(context: Context, requirement: Requirement): List<String> =
        requirement.runtimePermissions.filter { !isRuntimeGranted(context, it) }

    fun isAnyRuntimeGranted(context: Context, requirement: Requirement): Boolean =
        requirement.runtimePermissions.any { isRuntimeGranted(context, it) }

    fun runtimeSatisfied(context: Context, requirement: Requirement): Boolean =
        if (requirement.runtimePermissions.isEmpty()) {
            true
        } else if (requirement.anyRuntimePermission) {
            isAnyRuntimeGranted(context, requirement)
        } else {
            missingRuntimePermissions(context, requirement).isEmpty()
        }

    // ── 特殊系统权限 ────────────────────────────────────────────────

    fun exactAlarmAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(AlarmManager::class.java) ?: return false
        return manager.canScheduleExactAlarms()
    }

    fun fullScreenIntentAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching { manager.canUseFullScreenIntent() }.getOrDefault(false)
    }

    /**
     * 按 Android 版本判断“全盘文件访问”是否已具备：
     * - Android 11+（API 30+）：检查 MANAGE_EXTERNAL_STORAGE / isExternalStorageManager；
     * - Android 10（API 29）：检查 READ/WRITE_EXTERNAL_STORAGE 运行时权限（配合 Manifest requestLegacyExternalStorage）。
     */
    fun allFilesAccessAllowed(context: Context): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
        else -> isRuntimeGranted(context, Manifest.permission.READ_EXTERNAL_STORAGE) &&
            isRuntimeGranted(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    fun installUnknownAppsAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun specialSatisfied(context: Context, requirement: Requirement): Boolean {
        if (requirement.needsExactAlarm && !exactAlarmAllowed(context)) return false
        if (requirement.needsFullScreenIntent && !fullScreenIntentAllowed(context)) return false
        if (requirement.needsAllFilesAccess && !allFilesAccessAllowed(context)) return false
        if (requirement.needsInstallUnknownApps && !installUnknownAppsAllowed(context)) return false
        return true
    }

    fun isSatisfied(context: Context, requirement: Requirement): Boolean =
        runtimeSatisfied(context, requirement) && specialSatisfied(context, requirement)

    // ── 授权请求记录与永久拒绝判定 ──────────────────────────────────

    fun markPermissionRequested(context: Context, permission: String) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(permission, true).apply()
    }

    fun wasPermissionRequested(context: Context, permission: String): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(permission, false)

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    /** 仅在已请求过一次后才有意义：false 且请求过 = 系统不再弹框（永久拒绝/被策略禁用）。 */
    fun shouldShowRationale(context: Context, permission: String): Boolean {
        val activity = findActivity(context) ?: return true
        return runCatching { ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) }.getOrDefault(true)
    }

    fun isPermanentlyDenied(context: Context, permission: String): Boolean =
        !isRuntimeGranted(context, permission) &&
            wasPermissionRequested(context, permission) &&
            !shouldShowRationale(context, permission)

    // ── 通知权限（Android 13+ 才需要运行时授权） ───────────────────

    fun notificationsAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || isRuntimeGranted(context, Manifest.permission.POST_NOTIFICATIONS)

    /** Android 13+ 精确跳转到本应用通知设置；低版本或跳转失败回退应用详情。 */
    fun openNotificationSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 33) {
            val opened = runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }.isSuccess
            if (opened) return
        }
        openAppSettings(context)
    }

    /**
     * 永久拒绝后的设置入口：通知权限优先跳到通知设置页（Android 13+），
     * 其余权限跳应用详情；精确闹钟/全屏提醒/所有文件/安装未知应用由各自专用入口处理。
     */
    fun openPermissionSettings(context: Context, missingPermissions: List<String>) {
        val onlyNotification = missingPermissions.isNotEmpty() &&
            missingPermissions.all { it == Manifest.permission.POST_NOTIFICATIONS }
        if (onlyNotification && Build.VERSION.SDK_INT >= 33) {
            openNotificationSettings(context)
        } else {
            openAppSettings(context)
        }
    }

    // ── 跳转系统设置页（带失败回退） ────────────────────────────────

    fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val opened = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.isSuccess
        if (!opened) openAppSettings(context)
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val opened = runCatching {
            context.startActivity(
                Intent(FULL_SCREEN_INTENT_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.isSuccess
        if (!opened) openAppSettings(context)
    }

    fun openAllFilesSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val opened = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.isSuccess
        if (!opened) {
            val fallback = runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
            if (!fallback) openAppSettings(context)
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val opened = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.isSuccess
        if (!opened) openAppSettings(context)
    }
}