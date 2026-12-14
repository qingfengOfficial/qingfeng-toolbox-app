package com.toolbox.allinone.ui.screens

import kotlinx.coroutines.delay



import android.app.Activity
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.ui.AnnouncementSheet
import com.toolbox.allinone.update.UpdateAvailableDialog
import com.toolbox.allinone.update.UpdateCheckResult
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.themePrefs
import com.toolbox.allinone.ui.theme.ThemeKeys
import com.toolbox.allinone.ui.theme.ThemePresets
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme
import com.toolbox.allinone.ui.customizableBottomTabs
import com.toolbox.allinone.ui.theme.colorToHex
import com.toolbox.allinone.ui.theme.parseHexColor
import com.toolbox.allinone.ui.theme.qfStylePreview
import com.toolbox.allinone.widget.WidgetRefresh
import com.toolbox.allinone.security.SecureVaultStore
import com.toolbox.allinone.weather.WeatherProviderSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch

private const val AUTHOR_NAME = "清风南辞"
private const val AUTHOR_COOLAPK_URL = "https://www.coolapk.com/u/39332281"
private const val COOLAPK_PACKAGE = "com.coolapk.market"
private const val AUTHOR_GITHUB_URL = "https://github.com/qingfengOfficial"
private const val PROJECT_GITHUB_URL = "https://github.com/qingfengOfficial/qingfeng-kit"
private fun openGitHub(context: Context) {
    val uri = Uri.parse(AUTHOR_GITHUB_URL)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        .onFailure { /* 无浏览器时忽略 */ }
}

private fun openProjectPage(context: Context) {
    val uri = Uri.parse(PROJECT_GITHUB_URL)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        .onFailure { /* 无浏览器时忽略 */ }
}

private fun openAuthorPage(context: Context) {
    val uri = Uri.parse(AUTHOR_COOLAPK_URL)
    val appIntent = Intent(Intent.ACTION_VIEW, uri).apply { setPackage(COOLAPK_PACKAGE) }
    runCatching { context.startActivity(appIntent) }
        .onFailure {
            // 没有安装酷安或没有浏览器时，第二跳也必须兜底，不能把 ActivityNotFoundException 抛给用户。
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenThemeStudio: () -> Unit = {},
    onOpenLogs: () -> Unit = {},
    onOpenLogConsole: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    onOpenSecretVault: () -> Unit = {},
    onOpenAutomation: () -> Unit = {},
    onOpenDesignPreview: () -> Unit = {},
    onOpenBackupRestore: () -> Unit = {},
    onOpenOpenSource: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenApiDebugger: () -> Unit = {},
    onOpenNetworkDiagnostics: () -> Unit = {},
    onOpenDeviceInfo: () -> Unit = {},
    onOpenDataCenter: () -> Unit = {},
    onOpenInfrared: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    val activity = context as? Activity

    var tempUnit by remember { mutableStateOf(prefs.getString("temp_unit", "celsius") ?: "celsius") }
    var windUnit by remember { mutableStateOf(prefs.getString("wind_unit", "kmh") ?: "kmh") }
    var autoRefresh by remember { mutableStateOf(prefs.getBoolean("auto_refresh", true)) }
    var showNotif by remember { mutableStateOf(prefs.getBoolean("show_notif", true)) }
    var hapticFeedback by remember { mutableStateOf(prefs.getBoolean("haptic", true)) }
    var motionEnabled by remember { mutableStateOf(prefs.getBoolean(ThemeKeys.MOTION_ENABLED, true)) }
    var dynamicColor by remember { mutableStateOf(prefs.getBoolean(ThemeKeys.DYNAMIC_COLOR, true)) }
    var darkMode by remember { mutableStateOf(prefs.getString(ThemeKeys.MODE, "system") ?: "system") }
    var colorSource by remember { mutableStateOf(prefs.getString(ThemeKeys.COLOR_SOURCE, "dynamic") ?: "dynamic") }
    var accentId by remember { mutableStateOf(prefs.getString(ThemeKeys.ACCENT, "cyan") ?: "cyan") }
    var customHex by remember { mutableStateOf(prefs.getString(ThemeKeys.CUSTOM_HEX, "#00A6B7") ?: "#00A6B7") }
    var amoled by remember { mutableStateOf(prefs.getBoolean(ThemeKeys.AMOLED, false)) }
    var shapeStyle by remember { mutableStateOf(prefs.getString(ThemeKeys.SHAPE, "standard") ?: "standard") }
    var themeStyle by remember { mutableStateOf(prefs.getString(ThemeKeys.STYLE, "native") ?: "native") }
    var themeDialog by remember { mutableStateOf(false) }
    var customColorDialog by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf(WeatherProviderSettingsStore.load(context).qweatherKey) }
    var apiKeyDialog by remember { mutableStateOf(false) }
    var irVibration by remember { mutableStateOf(prefs.getBoolean("ir_vibration", true)) }
    var irRepeatDelay by remember { mutableIntStateOf(prefs.getInt("ir_repeat_delay", 120)) }
    var irLogEnabled by remember { mutableStateOf(prefs.getBoolean("ir_log_enabled", true)) }
    var irAutoUpdate by remember { mutableStateOf(prefs.getBoolean("ir_auto_update", false)) }
    var clearDialog by remember { mutableStateOf<String?>(null) }
    var navCustomizeDialog by remember { mutableStateOf(false) }
    var navItems by remember {
        mutableStateOf(
            com.toolbox.allinone.ui.configuredBottomTabs(prefs).map { it.route }.toSet()
        )
    }
    var message by remember { mutableStateOf<String?>(null) }
    var showAnnouncement by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<com.toolbox.allinone.update.UpdateInfo?>(null) }
    var notificationHistory by remember { mutableStateOf(prefs.getBoolean("notification_history", true)) }
    val packageInfo = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    }
    val currentVersion = remember { packageInfo?.versionName ?: "未知" }
    val currentVersionCode = remember { packageInfo?.longVersionCode ?: 0L }
    val buildType = remember {
        if ((context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) "debug" else "release"
    }
    val deviceAbis = remember { android.os.Build.SUPPORTED_ABIS.joinToString(" / ") }
    val deviceSummary = remember {
        "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
    }
    val widgetScope = rememberCoroutineScope()

    fun refreshWidget() {
        widgetScope.launch(Dispatchers.Default) {
            runCatching { WidgetRefresh.all(context) }
        }
    }

    fun save(key: String, value: Any) {
        prefs.edit().apply {
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
                is String -> putString(key, value)
                else -> putString(key, value.toString())
            }
            apply()
        }
    }

    fun recreate() { activity?.recreate() }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        widgetScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val obj = JSONObject()
                    prefs.all.forEach { (key, value) ->
                        when (value) {
                            is Boolean -> obj.put(key, value)
                            is String -> obj.put(key, value)
                            is Int -> obj.put(key, value)
                            is Long -> obj.put(key, value)
                            is Float -> obj.put(key, value)
                        }
                    }
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(obj.toString(2)) }
                        ?: error("无法创建输出文件")
                }
                message = "设置已导出"
            }.onFailure { message = "导出失败：${it.message ?: "未知错误"}" }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        widgetScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("无法读取文件")
                    val obj = JSONObject(text)
                    val editor = prefs.edit()
                    obj.keys().forEach { key ->
                        when (val v = obj.get(key)) {
                            is Boolean -> editor.putBoolean(key, v)
                            is String -> editor.putString(key, v)
                            is Int -> editor.putInt(key, v)
                            is Long -> editor.putLong(key, v)
                            is Double -> editor.putFloat(key, v.toFloat())
                        }
                    }
                    editor.apply()
                }
                message = "设置已导入，正在刷新界面"
                recreate()
            }.onFailure { message = "导入失败：${it.message ?: "格式错误"}" }
        }
    }

    LazyColumn(
        // SettingsScreen 无 Scaffold：edge-to-edge 下顶部直接顶到状态栏，
        // 底部悬浮胶囊导航占 ~92dp → 顶部避状态栏 + bottom=110dp
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp)) {
        item {
            FeatureHero(
                title = "设置与主题",
                subtitle = "从外观、导航到诊断能力，一处管理清风工具箱的全部体验。",
                icon = Icons.Default.Settings,
                eyebrow = "个性化中心",
                accent = MaterialTheme.colorScheme.primary
            )
        }
        item { SettingsSection("天气", "位置、单位与数据源") }
        item {
            SettingsCard {
                SettingsItem("温度单位", "当前: ${if (tempUnit == "celsius") "摄氏 °C" else "华氏 °F"}", Icons.Default.Thermostat) {
                    tempUnit = if (tempUnit == "celsius") "fahrenheit" else "celsius"; save("temp_unit", tempUnit)
                }
                SettingsDivider()
                SettingsItem("风速单位", "当前: ${if (windUnit == "kmh") "km/h" else "m/s"}", Icons.Default.Air) {
                    windUnit = if (windUnit == "kmh") "ms" else "kmh"; save("wind_unit", windUnit)
                }
                SettingsDivider()
                SettingsSwitch("自动刷新天气", "仅首次打开或超过 60 分钟未更新时自动获取，其余情况请下拉刷新", Icons.Default.Refresh, autoRefresh) { autoRefresh = it; save("auto_refresh", it) }
                SettingsDivider()
                SettingsItem("和风天气独立 API Key", if (apiKey.isBlank()) "未配置；也可在天气主页选择免 Key 的 Open-Meteo" else "已加密保存（与自定义接口密钥分开）", Icons.Default.Key) { apiKeyDialog = true }
            }
        }

        item { SettingsSection("红外遥控", "设备能力、发送反馈与码库") }
        item {
            SettingsCard {
                SettingsSwitch("红外发射震动", "发送红外指令时提供触觉反馈", Icons.Default.Vibration, irVibration) { irVibration = it; save("ir_vibration", it) }
                SettingsDivider()
                SettingsItem("长按连发间隔", "当前 ${irRepeatDelay}ms", Icons.Default.Repeat) {
                    irRepeatDelay = when (irRepeatDelay) { 80 -> 120; 120 -> 200; 200 -> 300; else -> 80 }
                    save("ir_repeat_delay", irRepeatDelay)
                }
                SettingsDivider()
                SettingsSwitch("红外码日志", "记录发射时间、载波和脉冲数量用于诊断", Icons.Default.BugReport, irLogEnabled) { irLogEnabled = it; save("ir_log_enabled", it) }
                SettingsDivider()
                SettingsSwitch("在线码库自动更新", "仅在有可用在线码库缓存时生效", Icons.Default.CloudDownload, irAutoUpdate) { irAutoUpdate = it; save("ir_auto_update", it) }
                SettingsDivider()
                SettingsItem("红外遥控模块", "设备检测、遥控器库、学习、导入导出", Icons.Default.SettingsRemote) { onOpenInfrared() }
            }
        }

        item { SettingsSection("安全与凭据", "密钥、权限与敏感数据") }
        item {
            SettingsCard {
                SettingsItem("密钥保管箱", "本地加密保存天气 API Key、服务密钥和个人凭据", Icons.Default.VpnKey) { onOpenSecretVault() }
                SettingsDivider()
                SettingsItem("全局权限管理", "集中查看天气、闹钟、计步等权限状态", Icons.Default.Security) { onOpenPermissions() }
            }
        }

        item { SettingsSection("自动化与通知", "定时动作、内部通知与提醒历史") }
        item {
            SettingsCard {
                SettingsItem("自动化中心", "按时间触发通知，并可跳转到指定功能", Icons.Default.AutoMode) { onOpenAutomation() }
                SettingsDivider()
                SettingsItem("通知聚合中心", "查看工具箱内部通知、任务完成和提醒历史", Icons.Default.Notifications) { onOpenNotifications() }
            }
        }

        item { SettingsSection("调试与诊断", "运行环境、日志、接口与设备工具") }
        item {
            DebugEnvironmentCard(
                version = currentVersion,
                versionCode = currentVersionCode,
                buildType = buildType,
                deviceSummary = deviceSummary,
                abis = deviceAbis,
                onCopy = {
                    val text = buildString {
                        appendLine("清风工具箱 v$currentVersion ($currentVersionCode) · $buildType")
                        appendLine(deviceSummary)
                        appendLine("ABI: $deviceAbis")
                        append("主题: ${themeStyle} · 动效: ${if (motionEnabled) "开" else "关"}")
                    }
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("清风工具箱运行环境", text))
                    android.widget.Toast.makeText(context, if (clipboard != null) "运行环境已复制" else "无法访问剪贴板", android.widget.Toast.LENGTH_SHORT).show()
                },
            )
        }
        item {
            SettingsCard {
                SettingsItem("诊断中心", "系统状态、权限、网络与最近异常一页汇总", Icons.Default.Build) { onOpenDiagnostics() }
                SettingsDivider()
                SettingsItem("日志控制台（catlog）", "实时查看 logcat、应用日志、崩溃现场与设备信息，可一键导出", Icons.Default.Terminal) { onOpenLogConsole() }
                SettingsDivider()
                SettingsItem("错误与诊断日志", "按日期查看已落盘的运行日志", Icons.Default.BugReport) { onOpenLogs() }
                SettingsDivider()
                SettingsItem("网络诊断", "Ping、DNS、TCP 端口探测与延迟结果", Icons.Default.Language) { onOpenNetworkDiagnostics() }
                SettingsDivider()
                SettingsItem("API 调试器", "构造 GET/POST 请求，查看响应头、状态码与耗时", Icons.Default.Code) { onOpenApiDebugger() }
                SettingsDivider()
                SettingsItem("设备与系统信息", "CPU、内存、存储、屏幕、相机与传感器详情", Icons.Default.PhoneAndroid) { onOpenDeviceInfo() }

            }
        }

        item { SettingsSection("主题与外观", "深浅色、液态玻璃、导航与壁纸") }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("主题预览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    ThemePreviewCard(style = themeStyle)
                    Spacer(Modifier.height(12.dp))
                    SettingsItem("主题风格", when (themeStyle) { "glass" -> "液态玻璃"; "ios" -> "iOS 风格"; "voyage" -> "暖纸主题"; "google" -> "Google 风格"; else -> "类原生风格" }, Icons.Default.Layers) { themeDialog = true }
                    SettingsDivider()
                    SettingsItem("主题工作室", "独立制作并实时预览整套主题", Icons.Default.AutoAwesome) { onOpenThemeStudio() }
                    SettingsDivider()
                    SettingsItem("自定义导航模块", "选择 3～5 个常驻模块，可把文件/备忘录/计算器等加入底栏", Icons.Default.Tune) { navCustomizeDialog = true }
                    SettingsDivider()
                    SettingsItem("底部导航样式", when (themePrefs(context).getString(ThemeKeys.NAV_STYLE, "glass_capsule")) {
                        "capsule" -> "胶囊型 · 弹性选中动画"
                        "glass" -> "液态玻璃胶囊"
                        "glass_capsule" -> "液态玻璃胶囊"
                        else -> "原生导航栏"
                    }, Icons.Default.ViewAgenda) {
                        val currentNav = themePrefs(context).getString(ThemeKeys.NAV_STYLE, "glass_capsule") ?: "native"
                        val nextNav = when (currentNav) { "native" -> "glass_capsule"; "glass_capsule", "glass" -> "capsule"; else -> "native" }
                        save(ThemeKeys.NAV_STYLE, nextNav)
                        recreate()
                    }
                    SettingsDivider()
                    SettingsItem("自定义主题", when (colorSource) {
                        "custom" -> "自定义色 ${customHex.uppercase()}"
                        "preset" -> "预设 · ${ThemePresets.firstOrNull { it.id == accentId }?.name ?: "清风青"}"
                        else -> "系统动态取色"
                    }, Icons.Default.Palette) { themeDialog = true }
                    SettingsDivider()
                    SettingsItem("显示模式", when (darkMode) { "on" -> "深色模式"; "off" -> "浅色模式"; else -> "跟随系统" }, Icons.Default.DarkMode) {
                        darkMode = when (darkMode) { "system" -> "on"; "on" -> "off"; else -> "system" }; save(ThemeKeys.MODE, darkMode); refreshWidget(); recreate()
                    }
                    SettingsDivider()
                    SettingsSwitch("系统动态取色", "Android 12+ 跟随系统壁纸配色", Icons.Default.Wallpaper, dynamicColor && colorSource == "dynamic") {
                        dynamicColor = it
                        colorSource = if (it) "dynamic" else "preset"
                        save(ThemeKeys.DYNAMIC_COLOR, it); save(ThemeKeys.COLOR_SOURCE, colorSource); refreshWidget(); recreate()
                    }
                    SettingsDivider()
                    SettingsSwitch("纯黑 AMOLED", "深色模式使用真正黑色背景，减少 OLED 发光区域", Icons.Default.Contrast, amoled) {
                        amoled = it; save(ThemeKeys.AMOLED, it); refreshWidget(); recreate()
                    }
                    SettingsDivider()
                    SettingsItem("控件圆角", when (shapeStyle) { "rounded" -> "柔和大圆角"; "square" -> "简洁小圆角"; else -> "标准圆角" }, Icons.Default.CropSquare) {
                        shapeStyle = when (shapeStyle) { "standard" -> "rounded"; "rounded" -> "square"; else -> "standard" }; save(ThemeKeys.SHAPE, shapeStyle); refreshWidget(); recreate()
                    }
                    SettingsDivider()
                    SettingsSwitch("页面转场动画", "类原生轻量淡入与滑动；关闭后直接切页并停止持续循环动效", Icons.Default.AutoAwesome, motionEnabled) {
                        motionEnabled = it
                        save(ThemeKeys.MOTION_ENABLED, it)
                    }
                    SettingsDivider()
                    SettingsItem("设计规范预览", "集中查看颜色、圆角、按钮、卡片与组件状态", Icons.Default.Palette) { onOpenDesignPreview() }
                }
            }
        }

        item { SettingsSection("通用", "通知、触觉和日常体验") }
        item {
            SettingsCard {
                SettingsSwitch("通知开关", "天气预警、计时器、测速结果等状态通知", Icons.Default.Notifications, showNotif) { showNotif = it; save("show_notif", it) }
                SettingsDivider()
                SettingsSwitch("通知历史", "仅记录清风工具箱自己的通知，不读取第三方应用", Icons.Default.History, notificationHistory) { notificationHistory = it; save("notification_history", it) }
                SettingsDivider()
                SettingsSwitch("触觉反馈", "按钮点击振动", Icons.Default.Vibration, hapticFeedback) { hapticFeedback = it; save("haptic", it) }
            }
        }

        item { SettingsSection("数据与存储", "缓存、备忘录和设置迁移") }
        item {
            SettingsCard {
                SettingsItem("数据中心", "本机统计、趋势、操作记录与导出入口", Icons.Default.Assessment) { onOpenDataCenter() }
                SettingsDivider()
                SettingsItem("清除天气缓存", "删除本地天气配置缓存，不影响 API Key", Icons.Default.DeleteSweep) { clearDialog = "weather" }
                SettingsDivider()
                SettingsItem("清除备忘录", "删除全部本地备忘录", Icons.Default.DeleteForever) { clearDialog = "memo" }
                SettingsDivider()
                SettingsItem("导出设置", "保存为 JSON 文件（包含主题配置）", Icons.Default.FileUpload) { exportLauncher.launch("qingfeng-toolbox-settings.json") }
                SettingsDivider()
                SettingsItem("导入设置", "从 JSON 文件恢复配置", Icons.Default.FileDownload) { importLauncher.launch(arrayOf("application/json", "text/*")) }
                SettingsDivider()
                SettingsItem("应用数据备份与恢复", "备忘、闹钟（恢复后默认关闭）、计步、城市、生活记录、书架和收藏；不含文件本体与密钥", Icons.Default.Backup) { onOpenBackupRestore() }
            }
        }

        item { SettingsSection("公告与更新", "版本说明和更新检查") }
        item {
            SettingsCard {
                SettingsItem("版本公告", "v$currentVersion · 全量公告历史", Icons.Default.Campaign) {
                    showAnnouncement = true
                }
            }
        }

        item { SettingsSection("关于清风工具箱", "产品介绍、版本信息与项目资料") }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = RoundedCornerShape(24.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(shape = RoundedCornerShape(21.dp), color = MaterialTheme.colorScheme.surfaceVariant, shadowElevation = 2.dp) {
                            Image(
                                painter = painterResource(id = com.toolbox.allinone.R.drawable.ic_app_mark),
                                contentDescription = "清风工具箱图标",
                                modifier = Modifier.size(76.dp).padding(5.dp).clip(RoundedCornerShape(17.dp)),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("清风工具箱", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("v$currentVersion · versionCode $currentVersionCode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text("本地优先的一站式 Android 工具应用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("产品介绍", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "清风工具箱把日常工具、文件管理、阅读、音乐、视频、天气和生活辅助功能整合在一个应用中。常用数据优先保存在本机；需要联网的服务由对应功能按需访问。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("功能组成", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        AboutFeatureLine("文件与传输", "万能文件打开、预览、格式转换、清风快传和云枢局域网共享")
                        AboutFeatureLine("阅读与媒体", "本地/在线阅读、书源管理、独立音乐播放器和视频中心")
                        AboutFeatureLine("日常工具", "天气、时钟、日历、计算、文本、健康与设备工具")
                        AboutFeatureLine("个性化", "原生、iOS、液态玻璃主题，独立壁纸层与桌面小组件")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("应用信息", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        AboutInfoLine("应用包名", "com.toolbox.allinone")
                        AboutInfoLine("版本号", "$currentVersion（$currentVersionCode）· $buildType")
                        AboutInfoLine("系统要求", "Android 10（API 29）及以上")
                        AboutInfoLine("设备架构", deviceAbis)
                        AboutInfoLine("技术架构", "Kotlin · Jetpack Compose · MVVM · Room · WorkManager")
                        AboutInfoLine("项目许可", "AGPL-3.0；第三方组件遵循各自许可")
                        AboutInfoLine("开源参考", "上游项目、许可证与移植范围", onClick = onOpenOpenSource)
                        AboutInfoLine("更新通道", "GitHub Releases；启动时自动检查")
                        AboutInfoLine("数据原则", "本地优先；不接入统计 SDK，联网按需")
                        AboutInfoLine("项目仓库", "github.com/qingfengOfficial/qingfeng-kit", onClick = { openProjectPage(context) })
                    }
                    OutlinedButton(onClick = onOpenOpenSource, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Code, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("源码参考与使用")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showAnnouncement = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Campaign, null); Spacer(Modifier.width(6.dp)); Text("版本公告")
                        }
                        Button(
                            enabled = !checkingUpdate,
                            onClick = {
                                if (!checkingUpdate) {
                                    checkingUpdate = true
                                    widgetScope.launch {
                                        val result = com.toolbox.allinone.update.Updater.checkDetailed(currentVersion)
                                        checkingUpdate = false
                                        when (result) {
                                            is UpdateCheckResult.Available -> updateInfo = result.info
                                            is UpdateCheckResult.UpToDate -> message = if (result.installedIsNewerThanPublished) {
                                                "本机 v${result.installedVersion} 高于仓库公开版本 v${result.latestVersion}；仓库尚未发布当前版本。"
                                            } else "当前已是最新版本 v${result.installedVersion}"
                                            is UpdateCheckResult.Failed -> message = "检查更新失败：${result.reason}"
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            if (checkingUpdate) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.SystemUpdate, null)
                            Spacer(Modifier.width(6.dp)); Text(if (checkingUpdate) "检查中" else "检查更新")
                        }
                    }
                }
            }
        }

        item { SettingsSection("作者", "作者资料与项目主页") }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Image(
                            painter = painterResource(id = com.toolbox.allinone.R.drawable.author_avatar),
                            contentDescription = "作者头像",
                            modifier = Modifier.size(72.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(AUTHOR_NAME, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("清风工具箱项目作者", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("欢迎通过项目主页反馈问题与建议。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        OutlinedButton(onClick = { openAuthorPage(context) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Person, null); Spacer(Modifier.width(6.dp)); Text("作者主页")
                        }
                        OutlinedButton(onClick = { openGitHub(context) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Code, null); Spacer(Modifier.width(6.dp)); Text("GitHub 主页")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    updateInfo?.let { info ->
        UpdateAvailableDialog(
            info = info,
            currentVersion = currentVersion,
            onDismiss = { updateInfo = null },
        )
    }

    if (navCustomizeDialog) {
        AlertDialog(
            onDismissRequest = { navCustomizeDialog = false },
            title = { Text("自定义底部导航（最多 5 项）") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(customizableBottomTabs, key = { it.route }) { item ->
                        val selected = item.route in navItems
                        ListItem(
                            headlineContent = { Text(item.title) },
                            leadingContent = { Icon(item.icon, contentDescription = null) },
                            trailingContent = {
                                Checkbox(
                                    checked = selected,
                                    enabled = selected || navItems.size < 5,
                                    onCheckedChange = { checked ->
                                        navItems = if (checked) navItems + item.route else navItems - item.route
                                    }
                                )
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = navItems.size in 3..5,
                    onClick = {
                        val ordered = customizableBottomTabs.map { it.route }.filter { it in navItems }
                        prefs.edit().putString(ThemeKeys.NAV_ITEMS, ordered.joinToString(",")).apply()
                        navCustomizeDialog = false
                        message = "底部导航已更新"
                        recreate()
                    }
                ) { Text("应用") }
            },
            dismissButton = { TextButton(onClick = { navCustomizeDialog = false }) { Text("取消") } }
        )
    }

    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            title = { Text("自定义主题") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("主题风格", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ThemeStyleCard("原生风格", "native", themeStyle, modifier = Modifier.weight(1f)) {
                                themeStyle = "native"; save(ThemeKeys.STYLE, "native"); refreshWidget(); recreate(); themeDialog = false
                            }
                            ThemeStyleCard("液态玻璃", "glass", themeStyle, modifier = Modifier.weight(1f)) {
                                themeStyle = "glass"; save(ThemeKeys.STYLE, "glass"); refreshWidget(); recreate(); themeDialog = false
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ThemeStyleCard("iOS", "ios", themeStyle, modifier = Modifier.weight(1f)) {
                                themeStyle = "ios"; save(ThemeKeys.STYLE, "ios"); refreshWidget(); recreate(); themeDialog = false
                            }
                            ThemeStyleCard("暖纸主题", "voyage", themeStyle, modifier = Modifier.weight(1f)) {
                                themeStyle = "voyage"; save(ThemeKeys.STYLE, "voyage"); refreshWidget(); recreate(); themeDialog = false
                            }
                        }
                        ThemeStyleCard("Google 风格", "google", themeStyle, modifier = Modifier.fillMaxWidth()) {
                            themeStyle = "google"; save(ThemeKeys.STYLE, "google"); refreshWidget(); recreate(); themeDialog = false
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("配色方案", style = MaterialTheme.typography.labelLarge)
                    ThemePresets.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { preset ->
                                ThemeSwatch(
                                    color = preset.color,
                                    label = preset.name,
                                    selected = colorSource == "preset" && accentId == preset.id,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    accentId = preset.id; colorSource = "preset"; dynamicColor = false
                                    save(ThemeKeys.ACCENT, accentId); save(ThemeKeys.COLOR_SOURCE, colorSource); save(ThemeKeys.DYNAMIC_COLOR, false); refreshWidget(); recreate()
                                    themeDialog = false
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = { themeDialog = false; customColorDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Tune, null); Spacer(Modifier.width(8.dp)); Text("输入自定义 HEX 颜色")
                    }
                    Text("例如 #00A6B7。主题会自动生成浅色、深色、容器和强调色。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { themeDialog = false }) { Text("完成") } }
        )
    }

    if (customColorDialog) {
        var editingHex by remember { mutableStateOf(customHex) }
        AlertDialog(
            onDismissRequest = { customColorDialog = false },
            title = { Text("自定义主题色") },
            text = {
                Column {
                    OutlinedTextField(value = editingHex, onValueChange = { editingHex = it }, label = { Text("HEX 颜色") }, singleLine = true)
                    Spacer(Modifier.height(12.dp))
                    parseHexColor(editingHex)?.let { preview ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).background(preview, CircleShape))
                            Spacer(Modifier.width(10.dp))
                            Text(colorToHex(preview), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = parseHexColor(editingHex) != null, onClick = {
                    val parsed = parseHexColor(editingHex) ?: return@TextButton
                    customHex = colorToHex(parsed); colorSource = "custom"; dynamicColor = false
                    save(ThemeKeys.CUSTOM_HEX, customHex); save(ThemeKeys.COLOR_SOURCE, "custom"); save(ThemeKeys.DYNAMIC_COLOR, false); refreshWidget()
                    customColorDialog = false; recreate()
                }) { Text("应用") }
            },
            dismissButton = { TextButton(onClick = { customColorDialog = false }) { Text("取消") } }
        )
    }

    if (apiKeyDialog) {
        AlertDialog(onDismissRequest = { apiKeyDialog = false }, title = { Text("和风天气 API Key") }, text = {
            OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key") }, singleLine = true)
        }, confirmButton = { TextButton(onClick = {
                val value = apiKey.trim()
                if (value.isBlank()) SecureVaultStore.remove(context, WeatherProviderSettingsStore.KEY_QWEATHER)
                else SecureVaultStore.put(context, WeatherProviderSettingsStore.KEY_QWEATHER, value)
                apiKeyDialog = false; message = "和风天气 Key 已独立加密保存"
            }) { Text("保存") } }, dismissButton = { TextButton(onClick = { apiKeyDialog = false }) { Text("取消") } })
    }

    clearDialog?.let { type ->
        val title = if (type == "memo") "清除全部备忘录？" else "清除天气缓存？"
        AlertDialog(onDismissRequest = { clearDialog = null }, title = { Text(title) }, text = { Text(if (type == "memo") "删除后无法恢复。" else "会删除天气相关缓存配置，API Key 将保留。") }, confirmButton = {
            TextButton(onClick = { if (type == "memo") prefs.edit().putString("memo_items", "[]").apply() else prefs.edit().remove("weather_cache").apply(); clearDialog = null; message = "已清除" }) { Text("确定") }
        }, dismissButton = { TextButton(onClick = { clearDialog = null }) { Text("取消") } })
    }

    if (showAnnouncement) {
        AnnouncementSheet(
            prefs = prefs,
            onDismiss = {
                AppVersion.markLatestAnnouncementSeen(prefs)
                showAnnouncement = false
            },
        )
    }
    message?.let { text ->
        LaunchedEffect(text) { delay(1800); message = null }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { Snackbar(modifier = Modifier.padding(16.dp)) { Text(text) } }
    }
}

@Composable
private fun ThemePreviewCard(style: String) {
    val title = when (style) {
        "glass" -> "液态玻璃主题"
        "voyage" -> "暖纸主题"
        "google" -> "Google Material 3"
        else -> "清风主题"
    }
    val subtitle = when (style) {
        "glass" -> "半透明层叠 · 高光边缘 · 柔和动态过渡"
        "voyage" -> "米纸底 · 陶土红 · 衬线标题 · 纸卡列表"
        "google" -> "动态取色 · 色调表面 · 胶囊按钮 · 16dp 卡片"
        else -> "主色、容器、按钮、导航栏统一联动"
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(8.dp).size(18.dp)) }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
            Text("预览", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ThemeStyleCard(
    title: String,
    style: String,
    selectedStyle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val selected = style == selectedStyle
    val preview = qfStylePreview(style)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = preview.shape,
        color = preview.backdrop,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else preview.border
        ),
        shadowElevation = preview.shadow
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .background(preview.backdrop, preview.shape)
            ) {
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 10.dp),
                    color = preview.surface,
                    shape = preview.shape,
                    border = BorderStroke(1.dp, preview.border),
                    // 内层只是材质样片，不要再叠第二层阴影：半透明主题下会
                    // 透出一圈灰黑重影，看起来像卡片脏了。
                    shadowElevation = 0.dp
                ) {
                    Text(
                        title,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = preview.fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(preview.accent, CircleShape))
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(preview.shapeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selected) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ThemeSwatch(color: Color, label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(38.dp).background(color, CircleShape).border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape)) {
            if (selected) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(18.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun AboutFeatureLine(label: String, detail: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f), modifier = Modifier.padding(top = 5.dp).size(7.dp)) {}
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AboutInfoLine(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.width(78.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        if (onClick != null) Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun DebugEnvironmentCard(
    version: String,
    versionCode: Long,
    buildType: String,
    deviceSummary: String,
    abis: String,
    onCopy: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("运行环境", fontWeight = FontWeight.SemiBold)
                    Text("调试工具只读取本机信息，不上传数据", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                ) {
                    Text(
                        buildType,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Text("清风工具箱 v$version · versionCode $versionCode", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(deviceSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Text("ABI  $abis", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            OutlinedButton(onClick = onCopy, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)) {
                Icon(Icons.Default.ContentCopy, null, Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("复制环境信息", maxLines = 1)
            }
        }
    }
}

@Composable
fun SettingsSection(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 1.dp)) { Column(modifier = Modifier.padding(vertical = 1.dp), content = content) }
}

@Composable
fun SettingsItem(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun SettingsSwitch(title: String, subtitle: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
}


@Preview(name = "主题风格卡 · Google", widthDp = 390, heightDp = 780, showBackground = true)
@Composable
internal fun GoogleThemeCardsPreview() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePreviewCard(style = "google")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeStyleCard("原生风格", "native", "google", Modifier.weight(1f)) {}
                    ThemeStyleCard("液态玻璃", "glass", "google", Modifier.weight(1f)) {}
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeStyleCard("iOS", "ios", "google", Modifier.weight(1f)) {}
                    ThemeStyleCard("暖纸主题", "voyage", "google", Modifier.weight(1f)) {}
                }
                ThemeStyleCard("Google 风格", "google", "google", Modifier.fillMaxWidth()) {}
            }
        }
    }
}
