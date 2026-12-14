package com.toolbox.allinone.core.feature

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Feature metadata is kept separate from screen implementation so new modules
 * can be registered without scattering labels/icons/routes across the UI layer.
 */
data class FeatureModule(
    val id: String,
    val route: String,
    val title: String,
    val icon: ImageVector,
    val bottomTab: Boolean = false,
    /** Public mature open-source project used as an implementation/UI reference. */
    val referenceProject: String = "AndroidX / Material 3",
    /** Architecture pattern extracted from the reference without copying copyleft source. */
    val architecturePattern: String = "Compose + state holder + repository",
)

object FeatureRegistry {
    val home = FeatureModule("home", "home", "首页", Icons.Default.Home, true, "android/nowinandroid", "feature-first + UDF")
    val weather = FeatureModule("weather", "weather", "天气", Icons.Default.Cloud, true, "daniel-waiguru/WeatherApp", "Clean Architecture + MVVM + offline-first")
    val clock = FeatureModule("clock", "clock", "时钟", Icons.Default.AccessTime, true, "rbouaf/material-clock", "time source + alarms + timer state")
    val tools = FeatureModule("tools", "tools", "工具", Icons.Default.Build, true, "Android Jetpack samples", "feature catalogue + shared design system")
    val infrared = FeatureModule("infrared", "infrared", "红外", Icons.Default.SettingsRemote, false, "Flipper-IRDB", "local repository + hardware transmitter")
    val statistics = FeatureModule("statistics", "statistics", "统计", Icons.Default.Analytics, true, "AndroidX / Compose samples", "state flow + chart domain model")
    val favorites = FeatureModule("favorites", "favorites", "收藏", Icons.Default.Favorite, true, "Now in Android", "repository-backed user state")
    val settings = FeatureModule("settings", "settings", "我的", Icons.Default.Person, true, "Now in Android", "DataStore-style preference state")

    val calendar = FeatureModule("calendar", "calendar", "日历", Icons.Default.CalendarMonth, false, "HRG-OFFICIAL/Android-Calendar", "Compose + Room + Clean Architecture")
    val calculator = FeatureModule("calculator", "tool_calc", "计算器", Icons.Default.Calculate, false, "Inheritance-Michael/Compose-Calculator-ViewModel", "UDF/MVI + ViewModel")
    val fileTools = FeatureModule("file_tools", "file_tools", "文件工具", Icons.Default.FolderOpen, false, "SimpleFileViewer + MT-style information architecture", "URI router + task queue + SAF")
    val memo = FeatureModule("memo", "tool_memo", "备忘录", Icons.Default.Note, false, "gsantner/markor", "offline-first markdown/text workflow")
    val health = FeatureModule("health", "tool_health", "健康", Icons.Default.Favorite, false, "AndroidX Activity Recognition patterns", "permission-aware state holder")
    val device = FeatureModule("device", "tool_device", "设备", Icons.Default.PhoneAndroid, false, "Koooki3/DeviceInsightPro", "local system data + section cards")
    val compass = FeatureModule("compass", "compass", "指南针", Icons.Default.Explore, false, "CompassMB/MBCompass", "sensor fusion + lifecycle")
    val themeStudio = FeatureModule("theme_studio", "theme_studio", "主题工坊", Icons.Default.Palette, false, "chrisbanes/haze + Material 3", "theme tokens + appearance state")
    val notifications = FeatureModule("notification_center", "notification_center", "通知", Icons.Default.Notifications, false, "Now in Android", "local notification archive + state")
    val permissions = FeatureModule("permission_center", "permission_center", "权限", Icons.Default.Security, false, "AndroidX permission patterns", "permission capability matrix")
    val secretVault = FeatureModule("secret_vault", "secret_vault", "密钥保管箱", Icons.Default.VpnKey, false, "Android Keystore patterns", "encrypted local store")
    val timer = FeatureModule("timer", "tool_timer", "计时器", Icons.Default.Timer, false, "rbouaf/material-clock", "elapsed time state + notification")
    val converter = FeatureModule("converter", "tool_converter", "格式转换", Icons.Default.SwapHoriz, false, "FFmpegKit maintained + Android PdfRenderer", "background task queue")
    val qrCode = FeatureModule("qr_code", "tool_qrcode", "二维码", Icons.Default.QrCode2, false, "nuekkis/Android-QR-Code-Reader + compose-qr-code", "CameraX + ML Kit + ZXing")
    val magnifier = FeatureModule("magnifier", "tool_magnifier", "放大镜", Icons.Default.ZoomIn, false, "google/jetpack-camera-app", "CameraX lifecycle + Compose")
    val speed = FeatureModule("speed", "tool_speed", "测速", Icons.Default.Speed, false, "andrejsstepanovs/speedometer", "GPS lifecycle + high-contrast HUD")

    /** Stable ordering for the main shell. */
    val bottom = listOf(home, tools, FeatureModule("records", "records", "记录", Icons.Default.History, true), settings)
    /** Complete module registry used by tooling/audits; routes remain owned by Navigation.kt. */
    val all = listOf(
        home, weather, clock, calendar, tools, statistics, favorites, infrared, calculator, fileTools, memo, health,
        device, compass, timer, converter, qrCode, magnifier, speed, themeStudio, notifications, permissions, secretVault, settings
    )
}
