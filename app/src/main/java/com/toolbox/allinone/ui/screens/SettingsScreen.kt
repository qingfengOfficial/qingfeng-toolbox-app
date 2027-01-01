package com.toolbox.allinone.ui.screens

import kotlinx.coroutines.delay



import android.app.Activity
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.ui.AnnouncementSheet
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SdStorage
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
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.ThemePalettePicker
import com.toolbox.allinone.ui.theme.themePrefs
import com.toolbox.allinone.ui.theme.ThemeKeys
import com.toolbox.allinone.ui.theme.ThemePresets
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme
import com.toolbox.allinone.ui.theme.QfIconButton
import com.toolbox.allinone.ui.theme.qfClickable
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.customizableBottomTabs
import com.toolbox.allinone.ui.theme.colorToHex
import com.toolbox.allinone.ui.theme.parseHexColor
import com.toolbox.allinone.ui.theme.qfStylePreview
import com.toolbox.allinone.ui.theme.QfShapes26
import com.toolbox.allinone.ui.theme.QfShape
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.widget.WidgetRefresh
import com.toolbox.allinone.security.SecureVaultStore
import com.toolbox.allinone.weather.WeatherProviderSettingsStore
import com.toolbox.allinone.weather.WeatherUnits
import com.toolbox.allinone.data.settings.SettingsImportPlan
import com.toolbox.allinone.data.settings.SettingsTransfer
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.feel.QfNotificationBellToggle
import com.toolbox.allinone.feel.QfStaggeredText
import com.toolbox.allinone.feel.feelEnter
import com.toolbox.allinone.feel.feelClickRipple
import com.toolbox.allinone.feel.HoldToConfirmButton
import com.toolbox.allinone.feel.QfCopyButtonStyle
import com.toolbox.allinone.feel.QfCopyConfirmButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.feel.QfSlideToConfirmButton
import com.toolbox.allinone.feel.QfSubmitButton
import com.toolbox.allinone.feel.qfScrollProgressLine
import com.toolbox.allinone.ui.theme.QfButtonDefaults
import ui.feice.mochi.basic.MochiSwitch as MochiSwitchControl
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.material3.MochiMaterialTheme
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import com.toolbox.allinone.ui.theme.QfRadioButton as RadioButton
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider


private const val AUTHOR_NAME = "清风南辞"

private enum class SettingsPage(val title: String, val subtitle: String) {
    ROOT("", ""),
    APPEARANCE("主题与外观", "主题风格、配色、圆角、动效与底部导航"),
    WEATHER("天气设置", "位置、单位与数据源"),
    INFRARED("红外遥控", "设备能力、发送反馈与码库"),
    CLEANUP("清理与重置", "可释放空间或恢复初始状态的敏感操作"),
    SYSTEM("诊断与工具", "运行环境、日志、接口与设备工具"),
    ABOUT("关于与作者", "版本信息、项目资料与作者主页"),
}
private const val AUTHOR_COOLAPK_URL = "https://www.coolapk.com/u/39332281"
private const val COOLAPK_PACKAGE = "com.coolapk.market"
private const val AUTHOR_GITHUB_URL = "https://github.com/qingfengOfficial"
// b23.tv/oHaJda2 跳转后的稳定个人主页地址（2027-01-01 解析：302 → space.bilibili.com/2052730929）。
private const val AUTHOR_BILIBILI_URL = "https://space.bilibili.com/2052730929"
private const val QQ_GROUP_NUMBER = "1142359954"
// QQ 群资料卡 scheme；仅唤起手机 QQ，未安装时由 joinQqGroup 兜底复制群号。
private const val QQ_GROUP_JOIN_URL = "mqqapi://card/show_pslcard?src_type=internal&version=1&uin=1142359954&card_type=group&source=qrcode"
private const val QQ_PACKAGE = "com.tencent.mobileqq"
private const val PROJECT_GITHUB_URL = "https://github.com/qingfengOfficial/qingfeng-toolbox-app"
private const val PROJECT_ISSUES_URL = "https://github.com/qingfengOfficial/qingfeng-toolbox-app/issues"
private fun openGitHub(context: Context) {
    val uri = Uri.parse(AUTHOR_GITHUB_URL)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        .onFailure { /* 无浏览器时忽略 */ }
}

private fun openBilibili(context: Context) {
    val uri = Uri.parse(AUTHOR_BILIBILI_URL)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        .onFailure { /* 无浏览器时忽略 */ }
}

private fun joinQqGroup(context: Context) {
    val qqIntent = Intent(Intent.ACTION_VIEW, Uri.parse(QQ_GROUP_JOIN_URL)).apply { setPackage(QQ_PACKAGE) }
    runCatching { context.startActivity(qqIntent) }
        .onFailure {
            // 未安装 QQ 或系统拦截群卡片 scheme 时，兜底复制群号供用户手动搜索加入。
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            val copied = clipboard?.let { cm ->
                runCatching { cm.setPrimaryClip(android.content.ClipData.newPlainText("QQ 讨论群", QQ_GROUP_NUMBER)) }.isSuccess
            } ?: false
            android.widget.Toast.makeText(
                context,
                if (copied) "群号 $QQ_GROUP_NUMBER 已复制，请打开 QQ 搜索加入" else "QQ 讨论群：$QQ_GROUP_NUMBER",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
}

private fun openProjectPage(context: Context) {
    val uri = Uri.parse(PROJECT_GITHUB_URL)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        .onFailure { /* 无浏览器时忽略 */ }
}

private fun openProjectIssues(context: Context) {
    val uri = Uri.parse(PROJECT_ISSUES_URL)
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
    onOpenMochiGallery: () -> Unit = {},
    onOpenBackupRestore: () -> Unit = {},
    onOpenOpenSource: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenNetworkDiagnostics: () -> Unit = {},
    onOpenDeviceInfo: () -> Unit = {},
    onOpenDataCenter: () -> Unit = {},
    onOpenInfrared: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    val activity = context as? Activity

    val weatherUnitPrefs = remember { context.getSharedPreferences("weather_units", Context.MODE_PRIVATE) }
    var tempUnit by remember { mutableStateOf(if (weatherUnitPrefs.getBoolean("use_fahrenheit", false)) "fahrenheit" else "celsius") }
    var windUnit by remember { mutableStateOf(if (weatherUnitPrefs.getString("wind_unit", "kmh") == "ms") "ms" else "kmh") }
    var choiceDialog by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<SettingsImportPlan?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var memoCount by remember { mutableStateOf(0) }
    var clearBusy by remember { mutableStateOf(false) }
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
    var apiKeyError by remember { mutableStateOf<String?>(null) }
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
    // 合并后的「软件更新」面板：GitHub 检查 + 应用内下载安装 + 本机安装包次级入口
    var showSoftwareUpdate by remember { mutableStateOf(false) }
    var currentPage by remember { mutableStateOf(SettingsPage.ROOT) }
    var notificationHistory by remember { mutableStateOf(prefs.getBoolean("notification_history", true)) }
    BackHandler(enabled = currentPage != SettingsPage.ROOT) { currentPage = SettingsPage.ROOT }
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

    fun saveSponsorQr() {
        widgetScope.launch {
            val result = withContext(Dispatchers.IO) {
                var savedUri: android.net.Uri? = null
                runCatching {
                    val bitmap = android.graphics.BitmapFactory.decodeResource(
                        context.resources, com.toolbox.allinone.R.drawable.sponsor_reward_qr
                    ) ?: error("无法读取赞赏码图片")
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, "qingfeng_sponsor_qr_${System.currentTimeMillis()}.png")
                        put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/png")
                        put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/清风工具箱/photos")
                        put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("无法创建图片条目")
                    savedUri = uri
                    val wrote = context.contentResolver.openOutputStream(uri)?.use { out ->
                        check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) { "PNG 编码失败" }
                        true
                    } ?: false
                    check(wrote) { "无法写入图片" }
                    val publish = android.content.ContentValues().apply { put(android.provider.MediaStore.Downloads.IS_PENDING, 0) }
                    context.contentResolver.update(uri, publish, null, null)
                    bitmap.recycle()
                }.onFailure {
                    savedUri?.let { uri -> runCatching { context.contentResolver.delete(uri, null, null) } }
                }
            }
            android.widget.Toast.makeText(
                context,
                result.fold({ "赞赏码已保存到 清风工具箱/photos" }, { "保存失败：${it.message ?: "未知错误"}" }),
                android.widget.Toast.LENGTH_LONG
            ).show()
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

    fun toast(text: String) {
        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        widgetScope.launch {
            runCatching {
                val count = withContext(Dispatchers.IO) {
                    val obj = SettingsTransfer.export(prefs, currentVersion)
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(obj.toString(2)) }
                        ?: error("无法创建输出文件")
                    obj.optJSONObject("settings")?.length() ?: 0
                }
                message = "已导出 $count 项设置（不含密钥与个人内容）"
            }.onFailure { message = "导出失败：${it.message ?: "未知错误"}" }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        widgetScope.launch {
            runCatching {
                val plan = withContext(Dispatchers.IO) {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("无法读取文件")
                    SettingsTransfer.parse(text)
                }
                pendingImport = plan
            }.onFailure { message = "导入失败：${it.message ?: "格式错误"}" }
        }
    }

    val settingsListState = rememberLazyListState()
    // R130：设置页主列表接入组件库主题桥，分组卡片、设置行与开关统一改用官方组件。
    MochiMaterialTheme(useMochiControls = true) {
    LazyColumn(
        state = settingsListState,
        // SettingsScreen 无 Scaffold：edge-to-edge 下顶部直接顶到状态栏，
        // 底部悬浮胶囊导航占 ~92dp → 顶部避状态栏 + bottom=110dp
        modifier = Modifier.fillMaxSize().statusBarsPadding().qfScrollProgressLine(settingsListState),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp)) {
        if (currentPage != SettingsPage.ROOT) {
            item { SettingsSubpageHeader(currentPage) { currentPage = SettingsPage.ROOT } }
        }
        if (currentPage == SettingsPage.ROOT) {
            item {
                FeatureHero(
                    title = "设置与主题",
                    subtitle = "常用与外观、交互与提醒、工具与权限、数据与安全、系统与关于，五个分组快速直达。",
                    icon = Icons.Default.Settings,
                    eyebrow = "个性化中心",
                    accent = MaterialTheme.colorScheme.primary
                )
            }
            item { SettingsSection("常用与外观", "主题、配色、显示模式与主题工作室") }
            item {
                SettingsCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp)
                    ) { ThemePreviewCard(style = themeStyle) }
                    SettingsDivider()
                    SettingsItem("主题风格", when (themeStyle) { "glass" -> "液态玻璃"; "ios" -> "iOS 风格"; "voyage" -> "暖纸主题"; "google" -> "清朗风格"; else -> "类原生风格" }, Icons.Default.Layers) { themeDialog = true }
                    SettingsDivider()
                    SettingsItem("显示模式", when (darkMode) { "on" -> "深色模式"; "off" -> "浅色模式"; else -> "跟随系统" }, Icons.Default.DarkMode) { choiceDialog = "display_mode" }
                    SettingsDivider()
                    SettingsItem("配色方案", when (colorSource) {
                        "custom" -> "自定义色 ${customHex.uppercase()}"
                        "preset" -> "预设 · ${ThemePresets.firstOrNull { it.id == accentId }?.name ?: "清风青"}"
                        else -> "系统动态取色"
                    }, Icons.Default.Palette) { themeDialog = true }
                    SettingsDivider()
                    SettingsItem("主题工作室", "独立制作并实时预览整套主题", Icons.Default.AutoAwesome) { onOpenThemeStudio() }
                    SettingsDivider()
                    SettingsItem("更多外观设置", "动态取色、AMOLED、圆角、转场动画、底部导航与模块", Icons.Default.Tune) { currentPage = SettingsPage.APPEARANCE }
                }
            }
        }
        if (currentPage == SettingsPage.APPEARANCE) {
        item { SettingsSection("主题与外观", "主题风格、深浅色、色彩、动效与底部导航") }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("主题预览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    ThemePreviewCard(style = themeStyle)
                    Spacer(Modifier.height(12.dp))
                    SettingsItem("主题风格", when (themeStyle) { "glass" -> "液态玻璃"; "ios" -> "iOS 风格"; "voyage" -> "暖纸主题"; "google" -> "清朗风格"; else -> "类原生风格" }, Icons.Default.Layers) { themeDialog = true }
                    SettingsDivider()
                    SettingsItem("显示模式", when (darkMode) { "on" -> "深色模式"; "off" -> "浅色模式"; else -> "跟随系统" }, Icons.Default.DarkMode) { choiceDialog = "display_mode" }
                    SettingsDivider()
                    SettingsItem("自定义主题", when (colorSource) {
                        "custom" -> "自定义色 ${customHex.uppercase()}"
                        "preset" -> "预设 · ${ThemePresets.firstOrNull { it.id == accentId }?.name ?: "清风青"}"
                        else -> "系统动态取色"
                    }, Icons.Default.Palette) { themeDialog = true }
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
                    SettingsItem("主题工作室", "独立制作并实时预览整套主题", Icons.Default.AutoAwesome) { onOpenThemeStudio() }
                    SettingsDivider()
                    SettingsItem("底部导航样式", when (themePrefs(context).getString(ThemeKeys.NAV_STYLE, "glass_capsule")) {
                        "capsule" -> "胶囊型 · 弹性选中动画"
                        "glass" -> "液态玻璃胶囊"
                        "glass_capsule" -> "液态玻璃胶囊"
                        else -> "原生导航栏"
                    }, Icons.Default.ViewAgenda) { choiceDialog = "nav_style" }
                    SettingsDivider()
                    SettingsItem("自定义导航模块", "选择 3～5 个常驻模块，可把文件/备忘录/计算器等加入底栏", Icons.Default.Tune) { navCustomizeDialog = true }
                    SettingsDivider()
                    SettingsItem("设计规范预览", "集中查看颜色、圆角、按钮、卡片与组件状态", Icons.Default.Palette) { onOpenDesignPreview() }
                    SettingsDivider()
                    SettingsItem("设计组件图册", "查看官方组件库的列表、按钮、滑块、弹窗、外观与图标演示", Icons.Default.AutoAwesome) { onOpenMochiGallery() }
                }
            }
        }
        }

        if (currentPage == SettingsPage.ROOT) {
        item { SettingsSection("通知与交互", "触觉反馈、状态通知与自动化提醒") }
        item {
            SettingsCard {
                SettingsNotificationBellRow("通知开关", "天气预警、计时器、测速结果等状态通知", Icons.Default.Notifications, showNotif) { showNotif = it; save("show_notif", it) }
                SettingsDivider()
                SettingsSwitch("通知历史", "仅记录清风工具箱自己的通知，不读取第三方应用", Icons.Default.History, notificationHistory) { notificationHistory = it; save("notification_history", it) }
                SettingsDivider()
                SettingsItem("自动化中心", "按时间触发通知，并可跳转到指定功能", Icons.Default.AutoMode) { onOpenAutomation() }
                SettingsDivider()
                SettingsItem("通知聚合中心", "查看工具箱内部通知、任务完成和提醒历史", Icons.Default.Notifications) { onOpenNotifications() }
                SettingsDivider()
                SettingsSwitch("触觉反馈", "按钮与卡片点击时提供轻触感", Icons.Default.Vibration, hapticFeedback) { hapticFeedback = it; save("haptic", it) }
            }
        }
        }

        if (currentPage == SettingsPage.ROOT) {
            item { SettingsSection("工具与权限", "天气、红外、密钥与权限管理") }
            item {
                SettingsCard {
                    SettingsItem("天气设置", "温度单位：${if (tempUnit == "celsius") "摄氏度" else "华氏度"} · 风速：${if (windUnit == "kmh") "km/h" else "m/s"} · 数据源与刷新", Icons.Default.Thermostat) { currentPage = SettingsPage.WEATHER }
                    SettingsDivider()
                    SettingsItem("红外遥控", "发射反馈、连发间隔、码日志与码库设置", Icons.Default.SettingsRemote) { currentPage = SettingsPage.INFRARED }
                    SettingsDivider()
                    SettingsItem("密钥保管箱", "本地加密保存天气 API Key、服务密钥和个人凭据", Icons.Default.VpnKey) { onOpenSecretVault() }
                    SettingsDivider()
                    SettingsItem("全局权限管理", "集中查看天气、闹钟、计步等权限状态", Icons.Default.Security) { onOpenPermissions() }
                }
            }
        }

        if (currentPage == SettingsPage.WEATHER) {
        item { SettingsSection("天气", "位置、单位与数据源") }
        item {
            SettingsCard {
                SettingsItem("温度单位", "当前: ${if (tempUnit == "celsius") "摄氏 °C" else "华氏 °F"} · 点击选择", Icons.Default.Thermostat) { choiceDialog = "temp_unit" }
                SettingsDivider()
                SettingsItem("风速单位", "当前: ${if (windUnit == "kmh") "km/h" else "m/s"} · 天气页同步生效", Icons.Default.Air) { choiceDialog = "wind_unit" }
                SettingsDivider()
                SettingsSwitch("自动刷新天气", "仅首次打开或超过 60 分钟未更新时自动获取，其余情况请下拉刷新", Icons.Default.Refresh, autoRefresh) { autoRefresh = it; save("auto_refresh", it) }
                SettingsDivider()
                SettingsItem(
                    "和风天气独立 API Key",
                    if (apiKey.isBlank()) "未配置；也可在天气主页选择免 Key 的 Open-Meteo"
                    else "已加密保存 · 尾号 ${apiKey.takeLast(4)}（与自定义接口密钥分开）",
                    Icons.Default.Key
                ) { apiKeyDialog = true }
            }
        }
        }

        if (currentPage == SettingsPage.INFRARED) {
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
        }

        if (currentPage == SettingsPage.ROOT) {
        item { SettingsSection("数据与安全", "本机数据统计、设置迁移、完整备份与清理") }
        item {
            SettingsCard {
                SettingsItem("应用数据备份与恢复", "备忘、闹钟（恢复后默认关闭）、计步、城市、生活记录、书架和收藏；不含文件本体与密钥", Icons.Default.Backup) { onOpenBackupRestore() }
                SettingsDivider()
                SettingsItem("导出设置", "仅导出主题、导航、单位与开关等安全设置；不含密钥、备忘录和个人内容", Icons.Default.FileUpload) { exportLauncher.launch(SettingsTransfer.FILE_NAME) }
                SettingsDivider()
                SettingsItem("导入设置", "从 JSON 文件恢复设置，导入前逐项校验并确认；兼容旧版导出文件", Icons.Default.FileDownload) { importLauncher.launch(arrayOf("application/json", "text/*")) }
                SettingsDivider()
                SettingsItem("数据中心", "本机统计、趋势、操作记录与导出入口", Icons.Default.Assessment) { onOpenDataCenter() }
                SettingsDivider()
                SettingsItem("清理与重置", "清除天气缓存、删除全部备忘录与恢复默认设置", Icons.Default.DeleteSweep) { currentPage = SettingsPage.CLEANUP }
            }
        }
        }

        if (currentPage == SettingsPage.CLEANUP) {
        item { SettingsSection("清理与重置", "可释放空间或恢复初始状态的敏感操作") }
        item {
            SettingsCard {
                SettingsItem("清除天气缓存", "清除天气数据与全国天气地图缓存，保留 API Key 与已保存城市", Icons.Default.DeleteSweep) { clearDialog = "weather" }
                SettingsDivider()
                SettingsItem("清除备忘录", "删除全部本地备忘录（含回收站），删除后无法恢复", Icons.Default.DeleteForever) {
                    widgetScope.launch {
                        val count = withContext(Dispatchers.IO) {
                            runCatching {
                                val memo = AppContainer.from(context).memo
                                memo.loadActive().size + memo.trash().size
                            }.getOrDefault(0)
                        }
                        if (count <= 0) {
                            toast("没有可清除的备忘录")
                        } else {
                            memoCount = count
                            clearDialog = "memo"
                        }
                    }
                }
                SettingsDivider()
                SettingsItem("恢复默认设置", "重置主题、导航、动效、单位、开关与工具布局；保留密钥和个人数据", Icons.Default.Restore) { showResetDialog = true }
            }
        }
        }

        if (currentPage == SettingsPage.SYSTEM) {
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
                    val copied = clipboard?.let { cm ->
                        runCatching { cm.setPrimaryClip(android.content.ClipData.newPlainText("清风工具箱运行环境", text)) }.isSuccess
                    } ?: false
                    android.widget.Toast.makeText(context, if (copied) "运行环境已复制" else "无法访问剪贴板", android.widget.Toast.LENGTH_SHORT).show()
                    copied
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
                SettingsItem("网络诊断", "Ping、DNS、TCP 端口探测、延迟结果与 IP 子网计算", Icons.Default.Language) { onOpenNetworkDiagnostics() }
                SettingsDivider()
                SettingsItem("设备与系统信息", "CPU、内存、存储、屏幕、相机与传感器详情", Icons.Default.PhoneAndroid) { onOpenDeviceInfo() }

            }
        }
        }

        if (currentPage == SettingsPage.ROOT) {
            item { SettingsSection("系统与关于", "诊断工具、版本公告、开源信息与关于") }
            item {
                SettingsCard {
                    SettingsItem("诊断与工具", "运行环境、日志控制台、网络诊断与设备信息", Icons.Default.Build) { currentPage = SettingsPage.SYSTEM }
                    SettingsDivider()
                    SettingsItem("关于与作者", "版本 v$currentVersion · 产品介绍、项目资料与作者主页", Icons.Default.Info) { currentPage = SettingsPage.ABOUT }
                    SettingsDivider()
                    SettingsItem("源码参考与使用", "上游项目、许可证与移植范围", Icons.Default.Code) { onOpenOpenSource() }
                    SettingsDivider()
                    SettingsItem("版本公告", "v$currentVersion · 全量公告历史", Icons.Default.Campaign) { showAnnouncement = true }
                    SettingsDivider()
                    SettingsItem(
                        "软件更新",
                        "从 GitHub Releases 检查并应用内下载安装；下载前弹窗显示各加速地址延迟并自动选最低延迟",
                        Icons.Default.SystemUpdate,
                    ) { showSoftwareUpdate = true }
                }
            }
        }

        if (currentPage == SettingsPage.ABOUT) {
        item { SettingsSection("关于清风工具箱", "产品介绍、版本信息与项目资料") }
        item {
            // 统一使用设计系统卡片表面，避免原生 ElevatedCard 在液态玻璃主题下与毛玻璃外壳叠成双层卡片。
            QfSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(shape = QfShape.xLarge, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f), shadowElevation = 2.dp) {
                            Image(
                                painter = painterResource(id = com.toolbox.allinone.R.drawable.ic_app_mark),
                                contentDescription = "清风工具箱图标",
                                modifier = Modifier.size(78.dp).padding(6.dp).clip(QfShape.medium),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            QfStaggeredText(
                                text = "清风工具箱",
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = QfShape.capsule, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)) {
                                    Text(
                                        "v$currentVersion · $currentVersionCode",
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                                Surface(shape = QfShape.capsule, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                                    Text(
                                        buildType,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text("本地优先的一站式 Android 工具应用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        "清风工具箱把日常工具、文件管理、阅读、音乐、视频、天气和生活辅助功能整合在一个应用中。常用数据优先保存在本机；需要联网的服务由对应功能按需访问。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AboutMetricTile(label = "当前版本", value = "v$currentVersion", modifier = Modifier.weight(1f))
                        AboutMetricTile(label = "开源许可", value = "AGPL-3.0", modifier = Modifier.weight(1f))
                        AboutMetricTile(label = "系统要求", value = "Android 10+", modifier = Modifier.weight(1f))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilledTonalButton(
                            onClick = { showSoftwareUpdate = true },
                            modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.shape),
                            shape = QfButtonDefaults.shape,
                            elevation = null,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "软件更新",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        OutlinedButton(
                            onClick = { showAnnouncement = true },
                            modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                            shape = QfButtonDefaults.outlinedShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Campaign, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "版本公告",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }

        item { SettingsSection("功能组成", "一个应用覆盖日常工具、阅读、音乐与视频") }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AboutFeatureLine("文件与传输", "万能文件打开、预览、格式转换、清风快传和云枢局域网共享")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    AboutFeatureLine("阅读与媒体", "本地/在线阅读、书源管理、独立音乐播放器和视频中心")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    AboutFeatureLine("日常工具", "天气、时钟、日历、计算、文本、健康与设备工具")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    AboutFeatureLine("个性化", "原生、iOS、液态玻璃主题，独立壁纸层与桌面小组件")
                }
            }
        }

        item { SettingsSection("应用信息", "版本、构建、开源许可与更新通道") }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    AboutGroupHeader("版本与构建")
                    AboutInfoLine("应用包名", "com.toolbox.allinone")
                    AboutInfoLine("版本号", "$currentVersion（$currentVersionCode）· $buildType")
                    AboutInfoLine("系统要求", "Android 10（API 29）及以上")
                    AboutInfoLine("设备架构", deviceAbis)
                    AboutInfoLine("技术架构", "Kotlin · Jetpack Compose · MVVM · Room · WorkManager")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 7.dp))
                    AboutGroupHeader("开源与更新")
                    AboutInfoLine("项目许可", "AGPL-3.0；第三方组件遵循各自许可")
                    AboutInfoLine("开源参考", "上游项目、许可证与移植范围", onClick = onOpenOpenSource)
                    AboutInfoLine("更新通道", "GitHub Releases 检查 · 应用内下载校验安装 · 下载前自动选最低延迟线路")
                    AboutInfoLine("加速下载", "${com.toolbox.allinone.update.Updater.ACCEL_MIRRORS.size} 条公开 GitHub 加速线路 + 官方直连 · 并发探活按最快排序 · 缓存 10 分钟")
                    AboutInfoLine("项目仓库", "github.com/qingfengOfficial/qingfeng-toolbox-app", onClick = { openProjectPage(context) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 7.dp))
                    AboutGroupHeader("数据与隐私")
                    AboutInfoLine("数据原则", "本地优先；不接入统计 SDK，联网按需")
                    OutlinedButton(
                        onClick = onOpenOpenSource,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                        shape = QfButtonDefaults.outlinedShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.Code, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "源码参考与使用",
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }

        item { SettingsSection("作者", "作者资料与项目主页") }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Image(
                            painter = painterResource(id = com.toolbox.allinone.R.drawable.author_avatar),
                            contentDescription = "作者头像",
                            modifier = Modifier.size(68.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(AUTHOR_NAME, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Surface(shape = QfShape.capsule, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)) {
                                Text(
                                    "清风工具箱项目作者",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text("欢迎通过 GitHub Issues 反馈问题与建议。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    FilledTonalButton(
                        onClick = { openProjectIssues(context) },
                        modifier = Modifier.fillMaxWidth().feelClickRipple(shape = QfButtonDefaults.shape),
                        shape = QfButtonDefaults.shape,
                        elevation = null,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "反馈与建议",
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        OutlinedButton(
                            onClick = { openAuthorPage(context) },
                            modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                            shape = QfButtonDefaults.outlinedShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Person, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("作者主页", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { openGitHub(context) },
                            modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                            shape = QfButtonDefaults.outlinedShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Code, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("GitHub 主页", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        OutlinedButton(
                            onClick = { openBilibili(context) },
                            modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                            shape = QfButtonDefaults.outlinedShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.OndemandVideo, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("哔哩哔哩主页", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { joinQqGroup(context) },
                            modifier = Modifier.weight(1f).feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                            shape = QfButtonDefaults.outlinedShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.Group, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("QQ 讨论群", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)
                        }
                    }
                    Text(
                        "QQ 讨论群号：$QQ_GROUP_NUMBER",
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { SettingsSection("赞助支持", "微信扫码赞赏，感谢你的支持") }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(id = com.toolbox.allinone.R.drawable.sponsor_reward_qr),
                        contentDescription = "微信赞赏码",
                        modifier = Modifier
                            .size(220.dp)
                            .clip(QfShape.large)
                            .background(Color.White),
                    )
                    Text(
                        "微信扫码赞赏，感谢你的支持",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "赞赏完全自愿，金额随意",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { saveSponsorQr() },
                        modifier = Modifier.fillMaxWidth().feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                        shape = QfButtonDefaults.outlinedShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("保存赞赏码", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp)
                    }
                }
            }
        }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    }

    if (showSoftwareUpdate) {
        com.toolbox.allinone.update.SoftwareUpdateDialog(onDismiss = { showSoftwareUpdate = false })
    }

    if (navCustomizeDialog) {
        AlertDialog(
            onDismissRequest = { navCustomizeDialog = false },
            title = { Text("自定义底部导航（最多 5 项）") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "已选 ${navItems.size}/5 · 至少保留 3 项，点整行即可切换",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (navItems.size in 3..5) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(customizableBottomTabs, key = { it.route }) { item ->
                            val selected = item.route in navItems
                            val canToggle = selected || navItems.size < 5
                            ListItem(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = canToggle) {
                                        navItems = if (selected) navItems - item.route else navItems + item.route
                                    }
                                    .feelClickRipple(shape = RoundedCornerShape(14.dp), enabled = canToggle),
                                headlineContent = { Text(item.title) },
                                leadingContent = { Icon(item.icon, contentDescription = null) },
                                trailingContent = {
                                    Checkbox(
                                        checked = selected,
                                        enabled = canToggle,
                                        onCheckedChange = null,
                                    )
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape),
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
            dismissButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = { navCustomizeDialog = false }) { Text("取消") } }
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
                            ThemeStyleCard("iOS 风格", "ios", themeStyle, modifier = Modifier.weight(1f)) {
                                themeStyle = "ios"; save(ThemeKeys.STYLE, "ios"); refreshWidget(); recreate(); themeDialog = false
                            }
                            ThemeStyleCard("暖纸主题", "voyage", themeStyle, modifier = Modifier.weight(1f)) {
                                themeStyle = "voyage"; save(ThemeKeys.STYLE, "voyage"); refreshWidget(); recreate(); themeDialog = false
                            }
                        }
                        ThemeStyleCard("清朗风格", "google", themeStyle, modifier = Modifier.fillMaxWidth()) {
                            themeStyle = "google"; save(ThemeKeys.STYLE, "google"); refreshWidget(); recreate(); themeDialog = false
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("配色方案", style = MaterialTheme.typography.labelLarge)
                    ThemePalettePicker(
                        selectedId = accentId,
                        presetSelected = colorSource == "preset",
                        onSelect = { preset ->
                            accentId = preset.id; colorSource = "preset"; dynamicColor = false
                            save(ThemeKeys.ACCENT, accentId); save(ThemeKeys.COLOR_SOURCE, colorSource); save(ThemeKeys.DYNAMIC_COLOR, false); refreshWidget(); recreate()
                            themeDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { themeDialog = false; customColorDialog = true },
                        modifier = Modifier.fillMaxWidth().feelClickRipple(shape = QfButtonDefaults.outlinedShape),
                        shape = QfButtonDefaults.outlinedShape,
                    ) {
                        Icon(Icons.Default.Tune, null); Spacer(Modifier.width(8.dp)); Text("输入自定义 HEX 颜色")
                    }
                    Text("例如 #00A6B7。主题会自动生成浅色、深色、容器和强调色。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = { themeDialog = false }) { Text("完成") } }
        )
    }

    if (customColorDialog) {
        var editingHex by remember { mutableStateOf(customHex) }
        AlertDialog(
            onDismissRequest = { customColorDialog = false },
            title = { Text("自定义主题色") },
            text = {
                Column {
                    MochiTextField(
                        value = editingHex,
                        onValueChange = { editingHex = it },
                        placeholder = "HEX 颜色",
                        singleLine = true,
                    )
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
                TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), enabled = parseHexColor(editingHex) != null, onClick = {
                    val parsed = parseHexColor(editingHex) ?: return@TextButton
                    customHex = colorToHex(parsed); colorSource = "custom"; dynamicColor = false
                    save(ThemeKeys.CUSTOM_HEX, customHex); save(ThemeKeys.COLOR_SOURCE, "custom"); save(ThemeKeys.DYNAMIC_COLOR, false); refreshWidget()
                    customColorDialog = false; recreate()
                }) { Text("应用") }
            },
            dismissButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = { customColorDialog = false }) { Text("取消") } }
        )
    }

    if (apiKeyDialog) {
        AlertDialog(onDismissRequest = { apiKeyDialog = false }, title = { Text("和风天气 API Key") }, text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MochiTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "API Key",
                    singleLine = true,
                )
                apiKeyError?.let { errorText ->
                    Text(
                        text = errorText,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                    )
                }
                QfSubmitButton(
                    label = "保存",
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    onSubmit = {
                        val value = apiKey.trim()
                        val saved = withContext(Dispatchers.IO) {
                            runCatching {
                                if (value.isBlank()) {
                                    SecureVaultStore.remove(context, WeatherProviderSettingsStore.KEY_QWEATHER)
                                } else {
                                    SecureVaultStore.put(context, WeatherProviderSettingsStore.KEY_QWEATHER, value)
                                }
                            }.isSuccess
                        }
                        if (saved) {
                            if (value.isBlank()) {
                                apiKey = ""
                                message = "和风天气 Key 已移除"
                            } else {
                                apiKey = value
                                message = "和风天气 Key 已独立加密保存"
                            }
                        }
                        saved
                    },
                    onStart = { apiKeyError = null },
                    onSettled = { ok ->
                        if (!ok) apiKeyError = "保存失败，请重试"
                    },
                    onSuccessFinished = { apiKeyDialog = false },
                )
            }
        }, confirmButton = {}, dismissButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = { apiKeyDialog = false }) { Text("取消") } })
    }

    clearDialog?.let { type ->
        val isMemo = type == "memo"
        val weatherBytes = remember(clearDialog) {
            val wc = context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)
            val wm = context.getSharedPreferences("weather_map_cache", Context.MODE_PRIVATE)
            (wc.all.values.sumOf { it.toString().toByteArray().size.toLong() }) +
                (wm.all.values.sumOf { it.toString().toByteArray().size.toLong() })
        }
        val title = if (isMemo) "清除全部备忘录？" else "清除天气缓存？"
        val detail = if (isMemo) {
            "将删除 $memoCount 条备忘录（包含回收站），删除后无法恢复；不会影响其他工具数据。"
        } else {
            val sizeText = if (weatherBytes > 0) android.text.format.Formatter.formatShortFileSize(context, weatherBytes) else "0 B"
            "将清除天气数据缓存与全国天气地图缓存（约 $sizeText），下次打开天气页会重新联网获取；API Key 与已保存城市会保留。"
        }
        AlertDialog(
            onDismissRequest = { if (!clearBusy) clearDialog = null },
            title = { Text(title) },
            text = { Text(detail) },
            confirmButton = {
                if (isMemo) {
                    HoldToConfirmButton(
                        label = if (clearBusy) "清除中…" else "长按清除备忘录",
                        enabled = !clearBusy,
                    ) {
                        if (!clearBusy) {
                            clearBusy = true
                            widgetScope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) { AppContainer.from(context).memo.clearAll() }
                                }.onSuccess {
                                    prefs.edit().putString("memo_items", "[]").putBoolean("memo_seeded", true).apply()
                                    message = "已清除 $memoCount 条备忘录"
                                }.onFailure {
                                    message = "清除失败：${it.message ?: "未知错误"}"
                                }
                                clearBusy = false
                                clearDialog = null
                            }
                        }
                    }
                } else {
                    TextButton(
                        modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape),
                        enabled = !clearBusy,
                        onClick = {
                            context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE).edit().clear().apply()
                            context.getSharedPreferences("weather_map_cache", Context.MODE_PRIVATE).edit().clear().apply()
                            prefs.edit().remove("weather_cache").apply()
                            clearDialog = null
                            message = "已清除天气缓存"
                        }
                    ) { Text("确定清除") }
                }
            },
            dismissButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), enabled = !clearBusy, onClick = { clearDialog = null }) { Text("取消") } }
        )
    }

    pendingImport?.let { plan ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("导入设置？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("将导入 ${plan.values.size} 项设置，涉及：${plan.groups}。")
                    if (plan.sourceAppVersion.isNotBlank()) {
                        Text("来源版本：v${plan.sourceAppVersion}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    plan.warnings.forEach { warning ->
                        Text("· $warning", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "导入只覆盖主题、导航、单位、天气开关、红外与工具布局等偏好；不会修改 API Key、备忘录、书架、城市与文件数据。导入后会刷新界面。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = {
                    val editor = prefs.edit()
                    val applied = SettingsTransfer.applyTo(editor, plan.values)
                    editor.apply()
                    plan.values["temp_unit"]?.let { WeatherUnits.setFahrenheit(context, it == "fahrenheit") }
                    plan.values["wind_unit"]?.let { WeatherUnits.setWindUnit(context, it.toString()) }
                    pendingImport = null
                    refreshWidget()
                    toast("已导入 $applied 项设置" + if (plan.skippedCount > 0) "，忽略 ${plan.skippedCount} 项" else "")
                    recreate()
                }) { Text("确认导入") }
            },
            dismissButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = { pendingImport = null }) { Text("取消") } }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("恢复默认设置？") },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("将重置主题与外观、底部导航、动效、天气单位、通知与触觉开关、红外设置和工具布局。不会删除备忘录、闹钟、城市、书架、API Key 或其他个人数据。")
                    QfSlideToConfirmButton(
                        label = "向右滑动恢复默认",
                        modifier = Modifier.fillMaxWidth(),
                        onConfirm = {
                            val removed = SettingsTransfer.resetDefaults(prefs)
                            WeatherUnits.setFahrenheit(context, false)
                            WeatherUnits.setWindUnit(context, "kmh")
                            showResetDialog = false
                            refreshWidget()
                            toast("已恢复默认设置（重置 $removed 项）")
                            recreate()
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = { showResetDialog = false }) { Text("取消") } }
        )
    }

    when (choiceDialog) {
        "temp_unit" -> SettingsChoiceDialog(
            title = "温度单位",
            subtitle = "只影响显示，天气数据与缓存仍按摄氏度保存",
            selected = tempUnit,
            options = listOf(
                SettingsChoiceOption("celsius", "摄氏 °C", "中国常用温标，0°C 为冰点"),
                SettingsChoiceOption("fahrenheit", "华氏 °F", "部分地区常用温标，32°F 为冰点"),
            ),
            onSelect = { value ->
                tempUnit = value
                save("temp_unit", value)
                WeatherUnits.setFahrenheit(context, value == "fahrenheit")
                choiceDialog = null
                message = "温度单位已切换为 ${if (value == "fahrenheit") "华氏 °F" else "摄氏 °C"}"
            },
            onDismiss = { choiceDialog = null },
        )
        "wind_unit" -> SettingsChoiceDialog(
            title = "风速单位",
            subtitle = "天气页风向风力卡片会立即使用所选单位",
            selected = windUnit,
            options = listOf(
                SettingsChoiceOption("kmh", "km/h", "千米每小时，默认单位"),
                SettingsChoiceOption("ms", "m/s", "米每秒，自动按 3.6 换算"),
            ),
            onSelect = { value ->
                windUnit = value
                save("wind_unit", value)
                WeatherUnits.setWindUnit(context, value)
                choiceDialog = null
                message = "风速单位已切换为 ${if (value == "ms") "m/s" else "km/h"}"
            },
            onDismiss = { choiceDialog = null },
        )
        "display_mode" -> SettingsChoiceDialog(
            title = "显示模式",
            subtitle = "跟随系统会根据系统深浅色自动切换",
            selected = darkMode,
            options = listOf(
                SettingsChoiceOption("system", "跟随系统", "根据系统设置自动切换浅色与深色"),
                SettingsChoiceOption("off", "浅色模式", "始终使用浅色背景与深色文字"),
                SettingsChoiceOption("on", "深色模式", "始终使用深色背景与浅色文字"),
            ),
            onSelect = { value ->
                darkMode = value
                save(ThemeKeys.MODE, value)
                choiceDialog = null
                refreshWidget()
                toast("显示模式已更新")
                recreate()
            },
            onDismiss = { choiceDialog = null },
        )
        "nav_style" -> {
            val storedNav = themePrefs(context).getString(ThemeKeys.NAV_STYLE, "glass_capsule") ?: "glass_capsule"
            SettingsChoiceDialog(
                title = "底部导航样式",
                subtitle = "切换后立即重建界面生效",
                selected = if (storedNav == "glass") "glass_capsule" else storedNav,
                options = listOf(
                    SettingsChoiceOption("native", "原生导航栏", "跟随系统底部导航条与 Material 指示器"),
                    SettingsChoiceOption("capsule", "胶囊型", "弹性选中动画与胶囊指示块，无背景模糊"),
                    SettingsChoiceOption("glass_capsule", "液态玻璃胶囊", "真实背景模糊、镜面高光与渐变折射边"),
                ),
                onSelect = { value ->
                    save(ThemeKeys.NAV_STYLE, value)
                    choiceDialog = null
                    toast("底部导航样式已更新")
                    recreate()
                },
                onDismiss = { choiceDialog = null },
            )
        }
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
        // 底部悬浮胶囊导航占 ~92dp，Snackbar 需上移，避免被导航条遮住。
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Snackbar(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 100.dp)) { Text(text) }
        }
    }
}

private data class SettingsChoiceOption(
    val value: String,
    val title: String,
    val subtitle: String = "",
)

@Composable
private fun SettingsChoiceDialog(
    title: String,
    subtitle: String,
    options: List<SettingsChoiceOption>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                options.forEach { option ->
                    val isSelected = option.value == selected
                    Surface(
                        modifier = Modifier.fillMaxWidth()
                            .qfClickable { onSelect(option.value) }
                            .feelClickRipple(shape = RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(option.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (option.subtitle.isNotBlank()) {
                                    Text(option.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.feelClickRipple(shape = QfButtonDefaults.textShape), onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ThemePreviewCard(style: String) {
    val title = when (style) {
        "glass" -> "液态玻璃主题"
        "ios" -> "iOS 风格"
        "voyage" -> "暖纸主题"
        "google" -> "Google Material 3"
        else -> "清风主题"
    }
    val subtitle = when (style) {
        "glass" -> "中性玻璃浮层 · 实色分组卡 · 28dp 连续圆角"
        "ios" -> "分组列表 · 系统色板 · 26dp 连续圆角 · 无描边白卡"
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
private fun SettingsSubpageHeader(page: SettingsPage, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QfIconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = "返回设置")
        }
        Column(modifier = Modifier.weight(1f).padding(start = 2.dp, end = 12.dp)) {
            Text(page.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (page.subtitle.isNotBlank()) {
                Text(page.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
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
    // 多行值（更新通道/技术架构）时标签与首行对齐，避免标签悬在段落中间。
    Row(
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.qfClickable { onClick() } else Modifier).padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            modifier = Modifier.width(82.dp).padding(top = 1.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp, start = 4.dp).size(15.dp),
            )
        }
    }
}

@Composable
private fun AboutMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(QfShape.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun AboutGroupHeader(title: String) {
    // 与应用内分组标题同语言：主题主色字阶，不再使用独立的竖条标记。
    Text(
        title,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
        style = MochiTheme.textStyles.navTitle,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun DebugEnvironmentCard(
    version: String,
    versionCode: Long,
    buildType: String,
    deviceSummary: String,
    abis: String,
    onCopy: () -> Boolean,
) {
    QfSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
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
            QfCopyConfirmButton(
                text = "复制环境信息",
                onCopy = onCopy,
                copiedText = "环境信息已复制",
                modifier = Modifier.fillMaxWidth(),
                style = QfCopyButtonStyle.Outlined,
            )
        }
    }
}

@Composable
fun SettingsSection(title: String, subtitle: String? = null) {
    // R130：分组标题改用组件库分组小标题字阶，副标题使用脚注字阶。
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp).feelEnter()) {
        Text(
            title,
            style = MochiTheme.textStyles.navTitle,
            color = MaterialTheme.colorScheme.primary,
        )
        subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(
                it,
                style = MochiTheme.textStyles.footnote,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, start = 2.dp)
            )
        }
    }
}

@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    // R130：设置分组卡片改用组件库 MochiListCard（连续圆角、分组底色、内建行分隔容器）。
    MochiListCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(vertical = 2.dp), content = content)
    }
}

@Composable
private fun SettingsLeadingIcon(icon: ImageVector) {
    val grouped = LocalThemeStyle.current == ThemeStyle.IOS || LocalThemeStyle.current == ThemeStyle.GLASS
    Surface(
        modifier = Modifier.size(36.dp),
        shape = if (grouped) QfShapes26.small else RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun SettingsItem(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    // R130：设置行改用组件库 MochiListRow（标题/副标题字阶、行尾箭头与按压缩放统一）。
    MochiListRow(
        title = title,
        subtitle = subtitle.takeIf { it.isNotBlank() },
        onClick = onClick,
        leading = { SettingsLeadingIcon(icon) },
        chevron = true,
    )
}

@Composable
fun SettingsSwitch(title: String, subtitle: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    // R130：设置开关改用组件库 MochiSwitch（弹簧滑块、触感与主题配色统一）。
    MochiListRow(
        title = title,
        subtitle = subtitle.takeIf { it.isNotBlank() },
        leading = { SettingsLeadingIcon(icon) },
        trailing = {
            MochiSwitchControl(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        },
    )
}

@Composable
private fun SettingsNotificationBellRow(title: String, subtitle: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    // FeelCurve notification-bell：通知开关开启时铃铛摇摆、提示波扩散，关闭时红点收起。
    MochiListRow(
        title = title,
        subtitle = subtitle.takeIf { it.isNotBlank() },
        leading = { SettingsLeadingIcon(icon) },
        trailing = {
            QfNotificationBellToggle(
                checked = checked,
                onCheckedChange = onCheckedChange,
                contentDescription = title,
            )
        },
    )
}

@Composable
fun SettingsDivider() {
    val grouped = LocalThemeStyle.current == ThemeStyle.IOS || LocalThemeStyle.current == ThemeStyle.GLASS
    HorizontalDivider(
        // 文本起点 16 + 图标 36 + 间距 12 = 64dp；与 iOS/玻璃分组列表规整对齐。
        modifier = Modifier.padding(start = if (grouped) 64.dp else 62.dp, end = if (grouped) 16.dp else 14.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (grouped) 0.55f else 0.45f)
    )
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
                    ThemeStyleCard("iOS 风格", "ios", "google", Modifier.weight(1f)) {}
                    ThemeStyleCard("暖纸主题", "voyage", "google", Modifier.weight(1f)) {}
                }
                ThemeStyleCard("清朗风格", "google", "google", Modifier.fillMaxWidth()) {}
            }
        }
    }
}
