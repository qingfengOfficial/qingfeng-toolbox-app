package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfStatePanel

import android.app.ActivityManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.params.StreamConfigurationMap
import android.media.MediaRecorder
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.content.ClipData
import android.content.ClipboardManager
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.telephony.TelephonyManager
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.Size
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeviceInfoItem(val label: String, val value: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var deviceItems by remember { mutableStateOf<List<DeviceInfoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    suspend fun refreshDeviceInfo() {
        loading = true
        runCatching { withContext(Dispatchers.IO) { getDeviceInfo(context) } }
            .onSuccess {
                deviceItems = it
                loadError = null
            }
            .onFailure {
                loadError = it.message?.takeIf(String::isNotBlank) ?: "系统未返回设备信息"
            }
        loading = false
    }
    // Collecting build props, CPU files, EGL and camera metadata is I/O; never run it on the main thread.
    // 设备信息不会每秒变化：只在进入页面读取一次，后续由工具栏刷新触发，避免后台轮询耗电。
    LaunchedEffect(context) { refreshDeviceInfo() }
    val exportDeviceInfo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            runCatching {
                val content = deviceItems.joinToString("\n") { "${it.label}：${it.value}" }
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                    ?: error("无法创建导出文件")
                Toast.makeText(context, "设备信息已导出", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "导出失败：${it.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("设备信息") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { scope.launch { refreshDeviceInfo() } }) {
                        Icon(Icons.Default.Refresh, "刷新设备信息")
                    }
                    IconButton(onClick = {
                        val value = deviceItems.joinToString("\n") { "${it.label}：${it.value}" }
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("清风设备信息", value))
                        Toast.makeText(context, if (clipboard != null) "设备信息已复制" else "无法访问剪贴板", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.ContentCopy, "复制设备信息")
                    }
                    IconButton(onClick = {
                        exportDeviceInfo.launch("清风设备信息_${System.currentTimeMillis()}.txt")
                    }) {
                        Icon(Icons.Default.SaveAlt, "导出设备信息")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (loading && deviceItems.isEmpty()) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text("正在读取设备与系统信息…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (loadError != null && deviceItems.isEmpty()) {
                item {
                    QfStatePanel(
                        title = "设备信息读取失败",
                        message = loadError ?: "无法读取系统能力",
                        icon = Icons.Default.PhoneAndroid,
                        error = true,
                        actionLabel = "重新读取",
                        onAction = { scope.launch { refreshDeviceInfo() } },
                    )
                }
            } else if (loadError != null) {
                item {
                    Text(
                        "部分信息可能不是最新：$loadError",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            // 设备概览
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.PhoneAndroid, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text(Build.MODEL, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(Build.BRAND, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Android ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }

            // 分组显示
            val groups = mapOf(
                "设备与系统" to listOf("品牌", "制造商", "型号", "设备代号", "产品", "主板", "硬件", "平台", "Android版本", "SDK版本", "安全补丁", "构建号", "ROM", "内核", "运行时长"),
                "芯片与图形" to listOf("SOC 厂商", "SOC 型号", "SOC 名称", "处理器", "CPU架构", "CPU可用核心数", "CPU 集群", "GPU 渲染器", "GPU 厂商", "OpenGL", "Vulkan"),
                "传感器与能力" to listOf("传感器数量", "主要传感器", "硬件能力"),
                "屏幕与相机" to listOf("屏幕尺寸", "屏幕密度", "屏幕分辨率", "当前刷新率", "支持刷新率", "HDR", "广色域", "摄像头数量", "摄像头参数"),
                "存储空间" to listOf("存储标称", "内部存储总量", "内部存储可用", "内部存储已用", "外部存储总量", "外部存储可用"),
                "内存状态" to listOf("内存标称", "总内存", "可用内存", "内存占用"),
                "网络与温控" to listOf("网络连接", "运营商", "温控状态"),
                "电池状态" to listOf("电池电量", "充电状态", "电池电流", "电池电压", "电池温度", "电池健康", "电池容量估算", "功率估算"),
            )

            groups.forEach { (group, keys) ->
                val groupItems = deviceItems.filter { it.label in keys }
                if (groupItems.isNotEmpty()) {
                    item {
                        Text(group, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    }
                    items(groupItems) { info ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth().animateContentSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(info.icon, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(info.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(info.value, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 其他未分组
            val groupedLabels = groups.values.flatten().toSet()
            val otherItems = deviceItems.filter { it.label !in groupedLabels }
            if (otherItems.isNotEmpty()) {
                item {
                    Text("其他", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                }
                items(otherItems) { info ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(info.icon, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(info.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(info.value, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getDeviceInfo(context: Context): List<DeviceInfoItem> {
    val items = mutableListOf<DeviceInfoItem>()
    fun add(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
        items += DeviceInfoItem(label, value.ifBlank { "不可用" }, icon)
    }

    val props = runCatching { readSystemProperties() }.getOrDefault(emptyMap())
    fun prop(key: String): String? = props[key]?.trim()?.takeIf { it.isNotEmpty() }
    val packageManager = context.packageManager

    add("制造商", Build.MANUFACTURER, Icons.Default.Business)
    add("型号", Build.MODEL, Icons.Default.PhoneAndroid)
    add("品牌", Build.BRAND, Icons.Default.Flag)
    add("设备代号", Build.DEVICE, Icons.Default.Memory)
    add("产品", Build.PRODUCT, Icons.Default.Memory)
    add("主板", Build.BOARD, Icons.Default.Memory)
    add("硬件", Build.HARDWARE, Icons.Default.Settings)
    add("平台", prop("ro.board.platform") ?: Build.HARDWARE, Icons.Default.DeveloperBoard)

    val socManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER else ""
    val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else ""
    add("SOC 厂商", socManufacturer.ifBlank { prop("ro.soc.manufacturer") ?: "系统未提供" }, Icons.Default.Memory)
    add("SOC 型号", socModel.ifBlank { prop("ro.soc.model") ?: "系统未提供" }, Icons.Default.DeveloperBoard)
    add("SOC 名称", prop("ro.soc.model") ?: socModel.ifBlank { Build.HARDWARE }, Icons.Default.DeveloperBoard)
    add("处理器", socModel.ifBlank { prop("ro.soc.model") ?: Build.HARDWARE }, Icons.Default.DeveloperBoard)
    add("CPU架构", Build.SUPPORTED_ABIS.joinToString("、"), Icons.Default.Code)
    val coreCount = readCpuCoreCount()
    add("CPU可用核心数", coreCount.toString(), Icons.Default.Memory)
    add("CPU 集群", readCpuClusters(coreCount), Icons.Default.Memory)

    val gpu = readGpuInfo()
    add("GPU 渲染器", gpu?.renderer ?: "系统未提供", Icons.Default.Memory)
    add("GPU 厂商", gpu?.vendor ?: "系统未提供", Icons.Default.Memory)
    add("OpenGL", gpu?.version ?: "系统未提供", Icons.Default.Code)
    add("Vulkan", readVulkanVersion(packageManager) ?: "系统未提供", Icons.Default.Code)

    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val sensors = sensorManager?.getSensorList(Sensor.TYPE_ALL).orEmpty()
    add("传感器数量", "${sensors.size} 个", Icons.Default.Sensors)
    add("主要传感器", sensors.take(10).joinToString("、") { it.name }.ifBlank { "无可用传感器" }, Icons.Default.DeviceHub)

    val featureMap = listOf(
        "android.hardware.camera.any" to "相机",
        "android.hardware.nfc" to "NFC",
        "android.hardware.bluetooth" to "蓝牙",
        "android.hardware.bluetooth_le" to "蓝牙 LE",
        "android.hardware.consumerir" to "红外",
        "android.hardware.fingerprint" to "指纹识别",
        "android.hardware.location.gps" to "GPS",
        "android.hardware.usb.host" to "USB Host",
        "android.hardware.wifi" to "Wi-Fi",
        "android.hardware.telephony" to "蜂窝网络",
        "android.hardware.vulkan.version" to "Vulkan",
        "android.hardware.opengles.aep" to "OpenGL ES AEP",
        "android.hardware.audio.low_latency" to "低延迟音频",
        "android.hardware.audio.pro" to "专业音频",
        "android.software.leanback" to "TV",
    )
    val capabilities = featureMap.mapNotNull { (feature, label) ->
        runCatching { packageManager.hasSystemFeature(feature) }.getOrDefault(false).takeIf { it }?.let { label }
    }
    add("硬件能力", capabilities.joinToString(" · ").ifBlank { "未检测到额外硬件特性" }, Icons.Default.SettingsInputComponent)

    add("Android版本", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", Icons.Default.Android)
    add("SDK版本", Build.VERSION.SDK_INT.toString(), Icons.Default.Info)
    add("安全补丁", Build.VERSION.SECURITY_PATCH.ifEmpty { "未知" }, Icons.Default.Security)
    add("构建号", Build.DISPLAY, Icons.Default.Build)
    add("ROM", readRomLabel(props) ?: Build.DISPLAY, Icons.Default.Android)
    add("内核", System.getProperty("os.version") ?: "系统未提供", Icons.Default.Terminal)
    add("运行时长", formatDuration(SystemClock.elapsedRealtime()), Icons.Default.Timelapse)

    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching { power?.currentThermalStatus }.getOrNull()
    } else null
    add("温控状态", thermalStatus?.let(::thermalStatusLabel) ?: "系统未提供", Icons.Default.Thermostat)

    val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val capabilitiesNow = connectivity?.activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
    val network = when {
        capabilitiesNow == null -> "未连接"
        capabilitiesNow.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        capabilitiesNow.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "移动网络"
        capabilitiesNow.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "以太网"
        capabilitiesNow.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        else -> "已连接（类型未知）"
    }
    add("网络连接", network, Icons.Default.Wifi)
    val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    add("运营商", telephony?.networkOperatorName?.takeIf { it.isNotBlank() } ?: "系统未提供", Icons.Default.SimCard)

    val activeLink = connectivity?.activeNetwork?.let { connectivity.getLinkProperties(it) }
    val localAddresses = activeLink?.linkAddresses
        ?.mapNotNull { it.address?.hostAddress }
        ?.filter { it.isNotBlank() && it != "0.0.0.0" }
        ?.distinct()
        .orEmpty()
    add("本机 IP", localAddresses.joinToString("  ·  ").ifBlank { "系统未提供" }, Icons.Default.Language)
    val dnsServers = activeLink?.dnsServers?.mapNotNull { it.hostAddress }?.distinct().orEmpty()
    add("DNS", dnsServers.joinToString("  ·  ").ifBlank { "系统未提供" }, Icons.Default.Dns)
    if (capabilitiesNow != null) {
        val down = capabilitiesNow.linkDownstreamBandwidthKbps
        val up = capabilitiesNow.linkUpstreamBandwidthKbps
        if (down > 0 || up > 0) {
            add("带宽估算", "下行 ${down / 1000} Mbps · 上行 ${up / 1000} Mbps", Icons.Default.Speed)
        }
    }
    val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val wifiInfo = runCatching { wifiManager?.connectionInfo }.getOrNull()
    if (wifiInfo != null) {
        val ssid = wifiInfo.ssid
            ?.removeSurrounding("\"")
            ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
            ?: "未授权或系统隐藏"
        add("Wi-Fi 名称", ssid, Icons.Default.Wifi)
        val level = when {
            wifiInfo.rssi >= -50 -> "4/4（很强）"
            wifiInfo.rssi >= -60 -> "3/4（良好）"
            wifiInfo.rssi >= -70 -> "2/4（一般）"
            wifiInfo.rssi >= -80 -> "1/4（较弱）"
            else -> "0/4（很弱）"
        }
        add("Wi-Fi 信号", "${wifiInfo.rssi} dBm · $level", Icons.Default.NetworkCheck)
        val frequency = wifiInfo.frequency
        val band = when {
            frequency in 2400..2500 -> "2.4 GHz"
            frequency in 4900..5900 -> "5 GHz"
            frequency in 5925..7125 -> "6 GHz"
            frequency > 0 -> "$frequency MHz"
            else -> "系统未提供"
        }
        add("Wi-Fi 频段", band, Icons.Default.Router)
        add(
            "Wi-Fi 链接速率",
            if (wifiInfo.linkSpeed > 0) "${wifiInfo.linkSpeed} Mbps" else "系统未提供",
            Icons.Default.Speed
        )
    }

    val metrics = context.resources.displayMetrics
    val diagonal = sqrt((metrics.widthPixels.toDouble() * metrics.widthPixels) + (metrics.heightPixels.toDouble() * metrics.heightPixels)) / metrics.densityDpi
    add("屏幕尺寸", String.format(Locale.US, "%.2f 英寸（估算）", diagonal), Icons.Default.PhoneAndroid)
    add("屏幕密度", "${metrics.densityDpi} dpi (${"%.2f".format(metrics.density)}x)", Icons.Default.PhoneAndroid)
    add("屏幕分辨率", "${metrics.widthPixels} × ${metrics.heightPixels}", Icons.Default.Screenshot)
    val display = runCatching {
        (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
    }.getOrNull()
    val refreshRates = display?.supportedModes?.map { it.refreshRate.toInt() }?.distinct()?.sorted()
    add("当前刷新率", display?.refreshRate?.let { "${it.roundToInt()} Hz" } ?: "系统未提供", Icons.Default.Speed)
    add("支持刷新率", refreshRates?.joinToString(" / ") { "$it Hz" } ?: "系统未提供", Icons.Default.Speed)
    add("HDR", readHdrTypes(display), Icons.Default.HdrOn)
    add("广色域", if (display?.isWideColorGamut == true) "支持" else "不支持/未知", Icons.Default.Palette)
    val cameras = readCameras(context)
    add("摄像头数量", "${cameras.size} 个", Icons.Default.CameraAlt)
    add("摄像头参数", summarizeCameras(cameras), Icons.Default.CameraAlt)

    try {
        val internalStat = StatFs(Environment.getDataDirectory().path)
        val internalTotal = internalStat.blockSizeLong * internalStat.blockCountLong
        val internalAvail = internalStat.blockSizeLong * internalStat.availableBlocksLong
        add("存储标称", marketingGb(internalTotal, listOf(8, 16, 32, 64, 128, 256, 512, 1024, 2048))?.let { "$it GB" } ?: "系统未标称", Icons.Default.Storage)
        add("内部存储总量", formatBytes(internalTotal), Icons.Default.Storage)
        add("内部存储可用", formatBytes(internalAvail), Icons.Default.Storage)
        add("内部存储已用", formatBytes((internalTotal - internalAvail).coerceAtLeast(0)), Icons.Default.Storage)

        if (Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
            val externalStat = StatFs(Environment.getExternalStorageDirectory().path)
            val externalTotal = externalStat.blockSizeLong * externalStat.blockCountLong
            val externalAvail = externalStat.blockSizeLong * externalStat.availableBlocksLong
            add("外部存储总量", formatBytes(externalTotal), Icons.Default.SdStorage)
            add("外部存储可用", formatBytes(externalAvail), Icons.Default.SdStorage)
        }
    } catch (_: Exception) {
        add("内部存储", "无法读取", Icons.Default.Storage)
    }

    try {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memory = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memory)
        if (memory.totalMem > 0L) {
            val used = (memory.totalMem - memory.availMem).coerceAtLeast(0L)
            add("内存标称", marketingGb(memory.totalMem, listOf(2, 3, 4, 6, 8, 12, 16, 18, 24, 32, 48, 64))?.let { "$it GB" } ?: "系统未标称", Icons.Default.Memory)
            add("总内存", formatBytes(memory.totalMem), Icons.Default.Memory)
            add("可用内存", formatBytes(memory.availMem), Icons.Default.Memory)
            add("内存占用", "${formatBytes(used)} · ${(used * 100 / memory.totalMem).coerceIn(0, 100)}%", Icons.Default.Memory)
        }
    } catch (_: Exception) { }

    try {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val capacity = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        add("电池电量", capacity.takeIf { it in 0..100 }?.let { "$it%" } ?: "系统未提供", Icons.Default.BatteryFull)
        val currentMicroAmps = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
        add("电池电流", if (currentMicroAmps != Int.MIN_VALUE && currentMicroAmps != 0) "${currentMicroAmps / 1000} mA（瞬时值）" else "设备未提供", Icons.Default.Bolt)
        val batteryIntent = context.registerReceiver(null, IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val statusText = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "充电中"
            BatteryManager.BATTERY_STATUS_FULL -> "已充满"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "放电中"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "未充电"
            else -> "未知"
        }
        add("充电状态", statusText, Icons.Default.BatteryChargingFull)
        val temperature = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        add("电池温度", if (temperature >= 0) "${temperature / 10.0} ℃" else "设备未提供", Icons.Default.Thermostat)
        val voltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        add("电池电压", if (voltage > 0) "${voltage} mV" else "设备未提供", Icons.Default.ElectricalServices)
        val health = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val healthText = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "良好"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "过热"
            BatteryManager.BATTERY_HEALTH_DEAD -> "异常"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "电压异常"
            BatteryManager.BATTERY_HEALTH_COLD -> "温度过低"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "系统报告故障"
            else -> "未知"
        }
        add("电池健康", healthText, Icons.Default.HealthAndSafety)
        val chargeCounter = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: Int.MIN_VALUE
        if (chargeCounter != Int.MIN_VALUE && chargeCounter > 0 && capacity in 1..100) {
            val estimatedMah = chargeCounter * 100L / capacity / 1000L
            if (estimatedMah in 500L..20000L) add("电池容量估算", "$estimatedMah mAh（由库仑计反推）", Icons.Default.BatteryFull)
        }
        if (currentMicroAmps != Int.MIN_VALUE && currentMicroAmps != 0 && voltage > 0) {
            val watts = abs(currentMicroAmps) / 1_000_000.0 * voltage / 1000.0
            if (watts > 0.0 && watts < 300.0) add("功率估算", String.format(Locale.US, "%.1f W", watts), Icons.Default.Bolt)
        }
    } catch (_: Exception) { }

    return items
}

private data class GpuInfo(val renderer: String, val vendor: String, val version: String)

private data class CameraBrief(
    val facing: String,
    val megapixels: Double?,
    val aperture: Float?,
    val focalLength: Float?,
    val maxVideo: String?,
)

private val SYSTEM_PROP_REGEX = Regex("^\\[(.+?)]: \\[(.*)]$")

/** Read all Android system properties once; one shell round-trip is much cheaper than dozens of getprop calls. */
private fun readSystemProperties(): Map<String, String> {
    return runCatching {
        val process = ProcessBuilder("/system/bin/getprop").redirectErrorStream(true).start()
        val result = linkedMapOf<String, String>()
        process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                SYSTEM_PROP_REGEX.matchEntire(line)?.destructured?.let { (key, value) -> result[key] = value }
            }
        }
        process.waitFor()
        result
    }.getOrDefault(emptyMap())
}

/** Best-effort ROM label matching the property keys used by Voyage's DeviceProbe. */
private fun readRomLabel(props: Map<String, String>): String? {
    fun p(key: String): String? = props[key]?.trim()?.takeIf { it.isNotEmpty() }
    p("ro.mi.os.version.name")?.let { return "HyperOS ${it.removePrefix("OS")}" }
    p("ro.miui.ui.version.name")?.let { return "MIUI $it" }
    p("hw_sc.build.platform.version")?.let { return "HarmonyOS $it" }
    p("ro.build.version.magic")?.let { return "MagicOS ${it.substringAfter('_', it)}" }
    p("ro.build.version.emui")?.let { return "EMUI ${it.substringAfter('_', it)}" }
    p("ro.build.version.realmeui")?.let { return "realme UI $it" }
    p("ro.build.version.opporom")?.let { return "ColorOS $it" }
    p("ro.vivo.os.version")?.let { return "${p("ro.vivo.os.name") ?: "OriginOS"} $it" }
    p("ro.build.version.oneui")?.let { return "One UI $it" }
    p("ro.build.flyme.version")?.let { return "Flyme $it" }
    p("ro.build.display.id")?.takeIf { it.contains("flyme", ignoreCase = true) }?.let { return "Flyme $it" }
    return null
}

private fun readCpuCoreCount(): Int {
    val possible = runCatching { File("/sys/devices/system/cpu/possible").readText().trim() }.getOrNull()
    if (!possible.isNullOrBlank()) {
        var count = 0
        possible.split(',').forEach { part ->
            val range = part.trim().split('-')
            val start = range.getOrNull(0)?.toIntOrNull() ?: return@forEach
            val end = range.getOrNull(1)?.toIntOrNull() ?: start
            if (end >= start) count += end - start + 1
        }
        if (count > 0) return count
    }
    return Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
}

private fun readCpuClusters(coreCount: Int): String {
    val groups = linkedMapOf<Long, Int>()
    for (index in 0 until coreCount.coerceAtMost(32)) {
        val base = "/sys/devices/system/cpu/cpu$index/cpufreq"
        val frequency = runCatching { File("$base/cpuinfo_max_freq").readText().trim().toLong() }.getOrNull()
            ?: runCatching { File("$base/scaling_max_freq").readText().trim().toLong() }.getOrNull()
            ?: continue
        groups[frequency] = (groups[frequency] ?: 0) + 1
    }
    if (groups.isEmpty()) return "系统未提供"
    return groups.entries.sortedBy { it.key }
        .joinToString(" + ") { (frequency, cores) -> "${cores}×${formatFrequency(frequency)}" }
}

private fun formatFrequency(khz: Long): String = when {
    khz >= 1_000_000 -> String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0)
    khz >= 1_000 -> String.format(Locale.US, "%.0f MHz", khz / 1_000.0)
    else -> "$khz kHz"
}

/** Voyage rounds totals to the nearest marketing capacity, e.g. 11.2 GB -> 12 GB. */
private fun marketingGb(bytes: Long, candidates: List<Int>): Int? {
    if (bytes <= 0L) return null
    val rawGb = bytes / 1_000_000_000.0
    return candidates.firstOrNull { it >= rawGb * 0.98 }
}

/** Query renderer/vendor/version through a 1x1 pbuffer; never leaves an EGL context around. */
private fun readGpuInfo(): GpuInfo? {
    var display = EGL14.EGL_NO_DISPLAY
    var context = EGL14.EGL_NO_CONTEXT
    var surface = EGL14.EGL_NO_SURFACE
    return try {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) {
            null
        } else {
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                null
            } else {
                val configs = arrayOfNulls<EGLConfig>(1)
                val configCount = IntArray(1)
                val attributes = intArrayOf(EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE)
                if (!EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, configCount, 0) || configCount[0] == 0) {
                    null
                } else {
                    context = EGL14.eglCreateContext(
                        display,
                        configs[0],
                        EGL14.EGL_NO_CONTEXT,
                        intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
                        0,
                    )
                    if (context == EGL14.EGL_NO_CONTEXT) {
                        null
                    } else {
                        surface = EGL14.eglCreatePbufferSurface(
                            display,
                            configs[0],
                            intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
                            0,
                        )
                        if (surface == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(display, surface, surface, context)) {
                            null
                        } else {
                            GpuInfo(
                                renderer = GLES20.glGetString(GLES20.GL_RENDERER).orEmpty().ifBlank { "系统未提供" },
                                vendor = GLES20.glGetString(GLES20.GL_VENDOR).orEmpty().ifBlank { "系统未提供" },
                                version = GLES20.glGetString(GLES20.GL_VERSION).orEmpty().ifBlank { "系统未提供" },
                            )
                        }
                    }
                }
            }
        }
    } catch (_: Throwable) {
        null
    } finally {
        if (display != EGL14.EGL_NO_DISPLAY) {
            runCatching { EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT) }
            if (surface != EGL14.EGL_NO_SURFACE) runCatching { EGL14.eglDestroySurface(display, surface) }
            if (context != EGL14.EGL_NO_CONTEXT) runCatching { EGL14.eglDestroyContext(display, context) }
            runCatching { EGL14.eglTerminate(display) }
        }
    }
}

private fun readVulkanVersion(packageManager: PackageManager): String? {
    val feature = packageManager.systemAvailableFeatures?.firstOrNull { it.name == "android.hardware.vulkan.version" } ?: return null
    val version = feature.version
    if (version <= 0) return null
    val major = version shr 22
    val minor = (version shr 12) and 0x3ff
    return "$major.$minor"
}

private fun readHdrTypes(display: Display?): String {
    val types = display?.hdrCapabilities?.supportedHdrTypes ?: return "系统未提供"
    val labels = types.toList().mapNotNull { type ->
        when (type) {
            Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
            Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
            Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
            else -> null
        }
    }.distinct()
    return labels.joinToString(" / ").ifBlank { "不支持/未知" }
}

private fun readCameras(context: Context): List<CameraBrief> {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
    return runCatching {
        manager.cameraIdList.mapNotNull { id ->
            runCatching {
                val characteristics = manager.getCameraCharacteristics(id)
                val facing = when (characteristics.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_BACK -> "后置"
                    CameraCharacteristics.LENS_FACING_FRONT -> "前置"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "外接"
                    else -> "未知"
                }
                val size = characteristics.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val megapixels = size?.let { it.width.toDouble() * it.height / 1_000_000.0 }
                val aperture = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.firstOrNull()
                val focalLength = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                val streamMap = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                CameraBrief(facing, megapixels, aperture, focalLength, maxVideoLabel(streamMap))
            }.getOrNull()
        }
    }.getOrDefault(emptyList())
}

private fun maxVideoLabel(map: StreamConfigurationMap?): String? {
    val sizes = runCatching { map?.getOutputSizes(MediaRecorder::class.java)?.toList() }.getOrNull().orEmpty()
    val largest = sizes.maxByOrNull { it.width.toLong() * it.height } ?: return null
    return when {
        largest.width >= 3840 || largest.height >= 2160 -> "4K"
        largest.width >= 1920 || largest.height >= 1080 -> "1080P"
        largest.width >= 1280 || largest.height >= 720 -> "720P"
        else -> "${largest.width}×${largest.height}"
    }
}

private fun summarizeCameras(cameras: List<CameraBrief>): String {
    if (cameras.isEmpty()) return "系统未提供"
    val shown = cameras.take(6).joinToString("；") { camera ->
        buildString {
            append(camera.facing)
            camera.megapixels?.let { append(String.format(Locale.US, " %.0fMP", it)) }
            camera.aperture?.let { append(String.format(Locale.US, " f/%.1f", it)) }
            camera.focalLength?.let { append(String.format(Locale.US, " %.1fmm", it)) }
            camera.maxVideo?.let { append(" $it") }
        }
    }
    return if (cameras.size > 6) "$shown 等 ${cameras.size} 个" else shown
}

private fun formatDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val days = totalSeconds / 86_400
    val hours = (totalSeconds % 86_400) / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    return if (days > 0) "${days}天 ${hours}小时 ${minutes}分" else "${hours}小时 ${minutes}分"
}

private fun thermalStatusLabel(status: Int): String = when (status) {
    PowerManager.THERMAL_STATUS_NONE -> "正常"
    PowerManager.THERMAL_STATUS_LIGHT -> "轻微"
    PowerManager.THERMAL_STATUS_MODERATE -> "中等"
    PowerManager.THERMAL_STATUS_SEVERE -> "严重"
    PowerManager.THERMAL_STATUS_CRITICAL -> "临界"
    PowerManager.THERMAL_STATUS_EMERGENCY -> "紧急"
    PowerManager.THERMAL_STATUS_SHUTDOWN -> "系统保护关机状态"
    else -> "未知"
}

private fun formatBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024 * 1024)
    return when {
        gb >= 1 -> "%.1f GB".format(gb)
        else -> "%.0f MB".format(bytes / (1024.0 * 1024))
    }
}
