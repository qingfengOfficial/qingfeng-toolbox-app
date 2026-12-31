/*
 * 设备信息增强采集（移植/改写自开源项目 kamgurgul/cpu-info）
 *
 * 原项目：https://github.com/kamgurgul/cpu-info
 * Copyright KG Soft
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * 本文件参考其 Android 端数据提供器：
 * - HardwareDataProvider（电池/无线/蜂窝/摄像头/声卡）
 * - OsDataProvider（Build/系统属性/加密/Root/安全/特性）
 * - CpuDataProvider（每核心当前与最小最大频率）
 * - GpuDataProvider（OpenGL ES / Vulkan 版本）
 * - ScreenDataProvider（屏幕级别/密度等级/逻辑尺寸）
 * - StorageDataProvider（StorageStatsManager 与挂载卷）
 * - SensorsInfoProvider（传感器元数据）
 * - TemperatureProvider（thermal_zone / hwmon 温度读取与单位归一化）
 *
 * 改写说明：仅保留读取本机设备信息的逻辑，适配清风工具箱的字段命名与 Compose 页面，
 * 未引入原项目的 Koin / Compose Multiplatform / 资源体系，也不包含任何联网或上传逻辑。
 */
package com.toolbox.allinone.devtools

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.ConsumerIrManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.File
import java.security.Security
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object CpuInfoPort {
    data class Line(val label: String, val value: String)

    private const val CPU_INFO_DIR = "/sys/devices/system/cpu/"
    private const val THERMAL_ZONE_DIR = "/sys/class/thermal/thermal_zone"
    private const val HWMON_DIR = "/sys/class/hwmon/hwmon"
    private const val MAX_SENSOR_INDEX = 100
    private val NON_TEMPERATURE_TYPE_KEYWORDS =
        listOf("socd", "ibat", "vbat", "vph", "bcl", "-lvl")

    // ── OS / Build 扩展（对应 cpu-info OsDataProvider）────────────────────────

    @Suppress("DEPRECATION")
    fun osExtras(context: Context, props: Map<String, String>): List<Line> {
        val out = mutableListOf<Line>()
        val pm = context.packageManager
        fun prop(key: String): String? = props[key]?.trim()?.takeIf { it.isNotEmpty() }

        out += Line("版本代号", Build.VERSION.CODENAME.ifBlank { "未知" })
        Build.VERSION.BASE_OS.takeIf { it.isNotBlank() }?.let { out += Line("基础系统", it) }
        out += Line("构建指纹", Build.FINGERPRINT.ifBlank { "未知" })
        out += Line("构建类型", Build.TYPE.ifBlank { "未知" })
        out += Line("Bootloader", Build.BOOTLOADER.ifBlank { "未知" })
        val vmVersion = System.getProperty("java.vm.version").orEmpty()
        out += Line(
            "运行环境",
            if (vmVersion.startsWith("2")) "ART $vmVersion" else "Dalvik${if (vmVersion.isNotBlank()) " $vmVersion" else ""}",
        )
        out += Line("系统语言", Locale.getDefault().displayName.ifBlank { "未知" })
        out += Line("时区", TimeZone.getDefault().id)

        runCatching {
            val apps = pm.getInstalledApplications(0)
            val (systemApps, userApps) = apps.partition { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 }
            out += Line("可见系统应用数", systemApps.size.toString())
            out += Line("可见用户应用数", userApps.size.toString())
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val moduleVersion = listOf("com.google.android.modulemetadata", "com.android.modulemetadata")
                .firstNotNullOfOrNull { pkg ->
                    runCatching { pm.getPackageInfo(pkg, 0).versionName }.getOrNull()?.takeIf { it.isNotBlank() }
                }
            if (moduleVersion != null) out += Line("Play 系统更新", moduleVersion)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.VERSION.MEDIA_PERFORMANCE_CLASS > 0) {
            out += Line("媒体性能等级", Build.VERSION.MEDIA_PERFORMANCE_CLASS.toString())
        }

        prop("ro.treble.enabled")?.let { out += Line("Treble", yesNo(it == "true")) }
        prop("ro.build.ab_update")?.let { out += Line("A/B 无缝更新", yesNo(it == "true")) }

        runCatching {
            val dpm = context.getSystemService(DevicePolicyManager::class.java)
            val status = dpm?.storageEncryptionStatus
            if (status != null) out += Line("系统加密", encryptionStatusLabel(status))
        }

        out += Line("Root 状态", if (isDeviceRooted()) "检测到 Root（su / test-keys）" else "未检测到 Root")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            out += Line(
                "安全元件",
                if (runCatching { pm.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE) }.getOrDefault(false)) {
                    "StrongBox 可用"
                } else {
                    "不支持 StrongBox"
                },
            )
        }

        runCatching {
            val providers = Security.getProviders()
            if (providers.isNotEmpty()) {
                val names = providers.take(6).joinToString(" · ") { "${it.name} ${it.version}" }
                out += Line("安全提供者", if (providers.size > 6) "$names 等 ${providers.size} 项" else names)
            }
        }

        runCatching {
            val features = pm.systemAvailableFeatures?.count { !it.name.isNullOrBlank() } ?: 0
            if (features > 0) out += Line("系统特性数", "$features 项")
        }

        @SuppressLint("HardwareIds")
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()
        if (!androidId.isNullOrBlank()) out += Line("Android ID", androidId)

        return out
    }

    private fun encryptionStatusLabel(status: Int): String = when (status) {
        DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED -> "不支持"
        DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> "未加密"
        DevicePolicyManager.ENCRYPTION_STATUS_ACTIVATING -> "正在加密"
        DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE -> "已加密"
        DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER -> "按用户加密"
        else -> "未知"
    }

    private fun isDeviceRooted(): Boolean = checkRootBuildTags() || checkRootPaths() || checkRootSuBinary()

    private fun checkRootBuildTags(): Boolean = runCatching { Build.TAGS?.contains("test-keys") == true }.getOrDefault(false)

    private fun checkRootPaths(): Boolean {
        val paths = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
        )
        return paths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }

    private fun checkRootSuBinary(): Boolean {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec(arrayOf("/system/xbin/which", "su"))
            process.inputStream.bufferedReader().use { it.readLine() != null }
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { process?.destroy() }
        }
    }

    // ── CPU / GPU 扩展（对应 CpuDataProvider / GpuDataProvider）───────────────

    fun cpuExtras(): List<Line> {
        val cores = (0 until 20).mapNotNull { index ->
            val base = "${CPU_INFO_DIR}cpu$index/cpufreq"
            if (!runCatching { File(base).isDirectory }.getOrDefault(false)) return@mapNotNull null
            CoreFreq(
                index = index,
                currentKhz = readLongFile("$base/scaling_cur_freq") ?: readLongFile("$base/cpuinfo_cur_freq"),
                minKhz = readLongFile("$base/cpuinfo_min_freq") ?: readLongFile("$base/scaling_min_freq"),
                maxKhz = readLongFile("$base/cpuinfo_max_freq") ?: readLongFile("$base/scaling_max_freq"),
            )
        }
        if (cores.isEmpty()) return emptyList()
        val out = mutableListOf<Line>()
        out += Line(
            "CPU 当前频率",
            cores.joinToString(" · ") { core ->
                "CPU${core.index} " + (core.currentKhz?.takeIf { it > 0 }?.let(::formatKHz) ?: "休眠")
            },
        )
        val mins = cores.mapNotNull { it.minKhz?.takeIf { v -> v > 0 } }
        val maxs = cores.mapNotNull { it.maxKhz?.takeIf { v -> v > 0 } }
        if (mins.isNotEmpty() && maxs.isNotEmpty()) {
            out += Line("CPU 频率范围", "${formatKHz(mins.min())} – ${formatKHz(maxs.max())}")
        }
        return out
    }

    fun gpuExtras(context: Context): List<Line> {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val glEsVersion = runCatching { activityManager?.deviceConfigurationInfo?.glEsVersion }.getOrNull()
        return buildList {
            if (!glEsVersion.isNullOrBlank()) add(Line("OpenGL ES", glEsVersion))
        }
    }

    private data class CoreFreq(
        val index: Int,
        val currentKhz: Long?,
        val minKhz: Long?,
        val maxKhz: Long?,
    )

    private fun readLongFile(path: String): Long? = runCatching { File(path).readText().trim().toLong() }.getOrNull()

    private fun formatKHz(khz: Long): String = when {
        khz >= 1_000_000 -> String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0)
        khz >= 1_000 -> String.format(Locale.US, "%.0f MHz", khz / 1_000.0)
        else -> "$khz kHz"
    }

    // ── 电池扩展（对应 cpu-info HardwareDataProvider 电池段）──────────────────

    @SuppressLint("PrivateApi")
    fun batteryExtras(context: Context): List<Line> {
        val out = mutableListOf<Line>()
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

        if (batteryIntent != null) {
            val technology = batteryIntent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            if (!technology.isNullOrBlank()) out += Line("电池技术", technology)
            val present = batteryIntent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)
            out += Line("电池在位", if (present) "是" else "否")
            val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (isCharging) {
                val plug = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
                val plugLabel = when (plug) {
                    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                    BatteryManager.BATTERY_PLUGGED_AC -> "交流电源"
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "无线充电"
                    else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                        plug == BatteryManager.BATTERY_PLUGGED_DOCK
                    ) {
                        "底座"
                    } else {
                        "未知"
                    }
                }
                out += Line("充电方式", plugLabel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val cycles = batteryIntent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)
                if (cycles >= 0) out += Line("电池循环次数", "$cycles 次")
            }
        }

        if (batteryManager != null) {
            runCatching {
                val currentAvg = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
                if (currentAvg != Int.MIN_VALUE && currentAvg != 0) {
                    out += Line("电池平均电流", String.format(Locale.US, "%.1f mA", currentAvg / 1000.0))
                }
            }
            runCatching {
                val chargeCounter = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                if (chargeCounter != Int.MIN_VALUE && chargeCounter > 0) {
                    out += Line("电池剩余电荷", String.format(Locale.US, "%.1f mAh", chargeCounter / 1000.0))
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val remainingMs = batteryManager.computeChargeTimeRemaining()
                    if (remainingMs > 0) {
                        val minutes = remainingMs / 1000 / 60
                        val hours = minutes / 60
                        val remain = minutes % 60
                        out += Line("预计充满时间", if (hours > 0) "${hours}小时 ${remain}分" else "${remain}分钟")
                    }
                }
            }
        }

        runCatching {
            val powerProfile = Class.forName("com.android.internal.os.PowerProfile")
                .getConstructor(Context::class.java)
                .newInstance(context)
            val capacity = Class.forName("com.android.internal.os.PowerProfile")
                .getMethod("getAveragePower", String::class.java)
                .invoke(powerProfile, "battery.capacity") as? Double
            if (capacity != null && capacity > 100.0 && capacity < 30000.0) {
                out += Line("电池设计容量", "${capacity.roundToInt()} mAh")
            }
        }

        return out
    }

    // ── 网络 / 无线 / 蜂窝（对应 HardwareDataProvider 无线与蜂窝段）─────────────

    @Suppress("DEPRECATION")
    fun wirelessExtras(context: Context): List<Line> {
        val pm = context.packageManager
        val out = mutableListOf<Line>()
        fun has(feature: String): Boolean = runCatching { pm.hasSystemFeature(feature) }.getOrDefault(false)

        out += Line("蓝牙", yesNo(has(PackageManager.FEATURE_BLUETOOTH)))
        out += Line("蓝牙 LE", yesNo(has(PackageManager.FEATURE_BLUETOOTH_LE)))
        out += Line("GPS", yesNo(has(PackageManager.FEATURE_LOCATION_GPS)))
        out += Line("NFC", yesNo(has(PackageManager.FEATURE_NFC)))
        if (has(PackageManager.FEATURE_NFC)) {
            out += Line("NFC 卡模拟", yesNo(has(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)))
        }
        val hasWifi = has(PackageManager.FEATURE_WIFI)
        out += Line("Wi-Fi", yesNo(hasWifi))
        if (hasWifi) {
            out += Line("Wi-Fi Aware", yesNo(has(PackageManager.FEATURE_WIFI_AWARE)))
            out += Line("Wi-Fi Direct", yesNo(has(PackageManager.FEATURE_WIFI_DIRECT)))
            out += Line("Wi-Fi Passpoint", yesNo(has(PackageManager.FEATURE_WIFI_PASSPOINT)))
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager != null) {
                runCatching {
                    out += Line("Wi-Fi P2P", yesNo(wifiManager.isP2pSupported))
                }
                val bands = mutableListOf<String>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { if (wifiManager.is24GHzBandSupported) bands += "2.4 GHz" }
                    runCatching { if (wifiManager.is5GHzBandSupported) bands += "5 GHz" }
                    runCatching { if (wifiManager.is6GHzBandSupported) bands += "6 GHz" }
                    runCatching { if (wifiManager.is60GHzBandSupported) bands += "60 GHz" }
                } else {
                    runCatching { if (wifiManager.is5GHzBandSupported) bands += "5 GHz" }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching { if (wifiManager.is6GHzBandSupported) bands += "6 GHz" }
                    }
                }
                if (bands.isNotEmpty()) out += Line("Wi-Fi 频段能力", bands.joinToString(" · "))
            }
        }
        runCatching {
            val wifiMac = File("/sys/class/net/wlan0/address").readLines().firstOrNull()?.trim()
            if (!wifiMac.isNullOrBlank()) out += Line("Wi-Fi MAC", wifiMac)
        }
        runCatching {
            val bluetoothMac = Settings.Secure.getString(context.contentResolver, "bluetooth_address")
            if (!bluetoothMac.isNullOrBlank()) out += Line("蓝牙 MAC", bluetoothMac)
        }
        val irManager = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        out += Line("红外发射器", yesNo(runCatching { irManager?.hasIrEmitter() == true }.getOrDefault(false)))
        out += Line("USB OTG", yesNo(has(PackageManager.FEATURE_USB_HOST)))

        if (has(PackageManager.FEATURE_TELEPHONY)) {
            val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            if (telephony != null) {
                runCatching { telephony.phoneType }.getOrNull()?.let { type ->
                    phoneTypeLabel(type)?.let { out += Line("手机制式", it) }
                }
                runCatching { telephony.simOperatorName }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                    out += Line("SIM 运营商", it)
                }
                runCatching { telephony.simState }.getOrNull()?.let {
                    out += Line("SIM 状态", simStateLabel(it))
                }
                runCatching { telephony.simCountryIso }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                    out += Line("SIM 国家", it.uppercase(Locale.ROOT))
                }
                runCatching { telephony.networkCountryIso }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                    out += Line("网络国家", it.uppercase(Locale.ROOT))
                }
                runCatching { telephony.networkOperator }.getOrNull()?.takeIf { it.length >= 5 }?.let {
                    out += Line("MCC / MNC", "${it.substring(0, 3)} / ${it.substring(3)}")
                }
                runCatching { telephony.dataState }.getOrNull()?.let {
                    out += Line("移动数据状态", dataStateLabel(it))
                }
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) telephony.dataNetworkType else telephony.networkType
                }.getOrNull()?.let { type ->
                    networkTypeName(type)?.let { out += Line("移动网络类型", it) }
                }
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) telephony.activeModemCount else telephony.phoneCount
                }.getOrNull()?.takeIf { it > 0 }?.let { out += Line("SIM 卡数量", it.toString()) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    out += Line("eSIM 支持", yesNo(has(PackageManager.FEATURE_TELEPHONY_EUICC)))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    out += Line("5G NR 支持", yesNo(has("android.hardware.telephony.radio.access.nr")))
                }
            }
        }
        return out
    }

    private fun phoneTypeLabel(type: Int): String? = when (type) {
        TelephonyManager.PHONE_TYPE_GSM -> "GSM"
        TelephonyManager.PHONE_TYPE_CDMA -> "CDMA"
        TelephonyManager.PHONE_TYPE_SIP -> "SIP"
        else -> null
    }

    private fun simStateLabel(state: Int): String = when (state) {
        TelephonyManager.SIM_STATE_READY -> "就绪"
        TelephonyManager.SIM_STATE_ABSENT -> "无 SIM 卡"
        TelephonyManager.SIM_STATE_PIN_REQUIRED, TelephonyManager.SIM_STATE_PUK_REQUIRED -> "已锁定（PIN/PUK）"
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "网络锁定"
        TelephonyManager.SIM_STATE_NOT_READY -> "未就绪"
        TelephonyManager.SIM_STATE_CARD_IO_ERROR -> "卡读写错误"
        TelephonyManager.SIM_STATE_CARD_RESTRICTED -> "卡受限"
        TelephonyManager.SIM_STATE_PERM_DISABLED -> "永久停用"
        else -> "未知"
    }

    private fun dataStateLabel(state: Int): String = when (state) {
        TelephonyManager.DATA_CONNECTED -> "已连接"
        TelephonyManager.DATA_CONNECTING -> "连接中"
        TelephonyManager.DATA_DISCONNECTED -> "已断开"
        TelephonyManager.DATA_SUSPENDED -> "已挂起"
        else -> "未知"
    }

    @Suppress("DEPRECATION")
    private fun networkTypeName(type: Int): String? = when (type) {
        TelephonyManager.NETWORK_TYPE_GPRS -> "GPRS (2G)"
        TelephonyManager.NETWORK_TYPE_EDGE -> "EDGE (2G)"
        TelephonyManager.NETWORK_TYPE_UMTS -> "UMTS (3G)"
        TelephonyManager.NETWORK_TYPE_CDMA -> "CDMA (2G)"
        TelephonyManager.NETWORK_TYPE_EVDO_0 -> "EVDO Rev.0 (3G)"
        TelephonyManager.NETWORK_TYPE_EVDO_A -> "EVDO Rev.A (3G)"
        TelephonyManager.NETWORK_TYPE_1xRTT -> "1xRTT (2G)"
        TelephonyManager.NETWORK_TYPE_HSDPA -> "HSDPA (3G)"
        TelephonyManager.NETWORK_TYPE_HSUPA -> "HSUPA (3G)"
        TelephonyManager.NETWORK_TYPE_HSPA -> "HSPA (3G)"
        TelephonyManager.NETWORK_TYPE_IDEN -> "iDEN (2G)"
        TelephonyManager.NETWORK_TYPE_EVDO_B -> "EVDO Rev.B (3G)"
        TelephonyManager.NETWORK_TYPE_LTE -> "LTE (4G)"
        TelephonyManager.NETWORK_TYPE_EHRPD -> "eHRPD (3G)"
        TelephonyManager.NETWORK_TYPE_HSPAP -> "HSPA+ (3G)"
        TelephonyManager.NETWORK_TYPE_GSM -> "GSM (2G)"
        TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "TD-SCDMA (3G)"
        TelephonyManager.NETWORK_TYPE_IWLAN -> "IWLAN"
        TelephonyManager.NETWORK_TYPE_NR -> "NR (5G)"
        else -> null
    }

    // ── 声卡（对应 HardwareDataProvider 声卡段）──────────────────────────────

    fun audioExtras(): List<Line> = buildList {
        val dir = File("/proc/asound")
        if (!dir.exists() || !dir.isDirectory) return@buildList
        val cards = runCatching {
            dir.listFiles { file -> file.isDirectory && Regex("card[0-7]+").matches(file.name) }
                ?.sortedBy { it.name }
        }.getOrNull().orEmpty()
        val ids = cards.mapNotNull { card ->
            runCatching { File(card, "id").readLines().firstOrNull()?.trim() }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        if (cards.isNotEmpty()) {
            add(Line("声卡数量", cards.size.toString()))
            if (ids.isNotEmpty()) add(Line("声卡", ids.joinToString(" · ")))
        }
        val alsa = runCatching { File(dir, "version").readLines().firstOrNull()?.trim() }.getOrNull()
        if (!alsa.isNullOrBlank()) add(Line("ALSA 版本", alsa))
    }

    // ── 存储（对应 StorageDataProvider）──────────────────────────────────────

    /** 与系统设置一致的内置存储总量/可用量（含系统分区），失败返回 null 由调用方回退 StatFs。 */
    fun internalStorageStats(context: Context): Pair<Long, Long>? = runCatching {
        val statsManager = context.getSystemService(StorageStatsManager::class.java) ?: return@runCatching null
        val total = statsManager.getTotalBytes(StorageManager.UUID_DEFAULT)
        val free = statsManager.getFreeBytes(StorageManager.UUID_DEFAULT)
        if (total > 0L && free in 0L..total) total to free else null
    }.getOrNull()

    /** 已挂载的 SD 卡 / USB 等非主存储卷，标签形如「SD 卡：已用 x / 总量 y · 可用 z」。 */
    fun storageVolumeLines(context: Context): List<Line> {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager ?: return emptyList()
        val out = mutableListOf<Line>()
        val seen = mutableSetOf<String>()

        fun addVolume(volume: android.os.storage.StorageVolume, directory: File) {
            val key = volume.uuid ?: volume.getDescription(context) + directory.absolutePath
            if (!seen.add(key)) return
            val total = runCatching { directory.totalSpace }.getOrDefault(0L)
            val usable = runCatching { directory.usableSpace }.getOrDefault(0L)
            if (total <= 0L) return
            val label = runCatching { volume.getDescription(context) }.getOrNull()?.takeIf { it.isNotBlank() } ?: "外部存储卷"
            out += Line(
                "挂载存储卷",
                "$label：已用 ${humanBytes(total - usable)} / 总量 ${humanBytes(total)} · 可用 ${humanBytes(usable)}",
            )
        }

        runCatching { context.getExternalFilesDirs(null).toList() }.getOrDefault(emptyList()).forEach { dir ->
            if (dir == null) return@forEach
            val volume = runCatching { storageManager.getStorageVolume(dir) }.getOrNull() ?: return@forEach
            // 与内置存储重复的模拟主卷跳过（cpu-info 同口径）
            if (volume.isPrimary && volume.isEmulated && volume.uuid == null) return@forEach
            addVolume(volume, dir)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { storageManager.storageVolumes }.getOrNull()?.forEach { volume ->
                val dir = runCatching { volume.directory }.getOrNull() ?: return@forEach
                if (volume.isPrimary && volume.isEmulated) return@forEach
                addVolume(volume, dir)
            }
        }
        return out
    }

    private fun humanBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024 * 1024)
        return if (gb >= 1) String.format(Locale.US, "%.1f GB", gb)
        else String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024))
    }

    // ── 屏幕（对应 ScreenDataProvider）────────────────────────────────────────

    fun screenExtras(context: Context): List<Line> {
        val out = mutableListOf<Line>()
        val resources = context.resources
        val sizeClass = resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
        out += Line(
            "屏幕级别",
            when (sizeClass) {
                Configuration.SCREENLAYOUT_SIZE_SMALL -> "小屏 (small)"
                Configuration.SCREENLAYOUT_SIZE_NORMAL -> "标准 (normal)"
                Configuration.SCREENLAYOUT_SIZE_LARGE -> "大屏 (large)"
                Configuration.SCREENLAYOUT_SIZE_XLARGE -> "超大 (xlarge)"
                else -> "未知"
            },
        )
        val dpi = resources.displayMetrics.densityDpi
        val densityClass = when {
            dpi <= DisplayMetrics.DENSITY_LOW -> "ldpi"
            dpi <= DisplayMetrics.DENSITY_MEDIUM -> "mdpi"
            dpi <= DisplayMetrics.DENSITY_HIGH -> "hdpi"
            dpi <= DisplayMetrics.DENSITY_XHIGH -> "xhdpi"
            dpi <= DisplayMetrics.DENSITY_XXHIGH -> "xxhdpi"
            else -> "xxxhdpi"
        }
        out += Line("密度等级", "$densityClass（$dpi dpi）")
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val display = runCatching { windowManager?.defaultDisplay }.getOrNull()
        if (display != null) {
            @Suppress("DEPRECATION")
            val real = DisplayMetrics().also { display.getRealMetrics(it) }
            val density = real.density.takeIf { it > 0f } ?: resources.displayMetrics.density
            out += Line(
                "屏幕逻辑尺寸",
                "${(real.widthPixels / density).roundToInt()} × ${(real.heightPixels / density).roundToInt()} dp",
            )
        }
        return out
    }

    // ── 传感器（对应 SensorsInfoProvider 元数据部分）────────────────────────────

    fun sensorExtras(context: Context): List<Line> {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return emptyList()
        val sensors = runCatching { sensorManager.getSensorList(Sensor.TYPE_ALL) }.getOrNull().orEmpty()
        if (sensors.isEmpty()) return emptyList()
        val vendors = sensors.mapNotNull { it.vendor?.trim()?.takeIf { v -> v.isNotEmpty() } }.distinct()
        val detail = sensors.take(24).joinToString("；") { sensor ->
            buildString {
                append(sensor.name)
                sensorTypeName(sensor.type).takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                sensor.vendor?.trim()?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                if (sensor.power > 0f) {
                    append(" · ").append(String.format(Locale.US, "%.2f", sensor.power)).append(" mA")
                }
            }
        }
        return buildList {
            if (vendors.isNotEmpty()) add(Line("传感器供应商", vendors.joinToString(" · ")))
            add(Line("传感器详情", if (sensors.size > 24) "$detail 等 ${sensors.size} 个" else detail))
        }
    }

    private fun sensorTypeName(type: Int): String = when (type) {
        Sensor.TYPE_ACCELEROMETER -> "加速度计"
        Sensor.TYPE_MAGNETIC_FIELD -> "磁场"
        Sensor.TYPE_ORIENTATION -> "方向"
        Sensor.TYPE_GYROSCOPE -> "陀螺仪"
        Sensor.TYPE_LIGHT -> "光线"
        Sensor.TYPE_PRESSURE -> "气压"
        Sensor.TYPE_PROXIMITY -> "距离"
        Sensor.TYPE_GRAVITY -> "重力"
        Sensor.TYPE_LINEAR_ACCELERATION -> "线性加速度"
        Sensor.TYPE_ROTATION_VECTOR -> "旋转矢量"
        Sensor.TYPE_RELATIVE_HUMIDITY -> "相对湿度"
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "环境温度"
        Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> "未校准磁场"
        Sensor.TYPE_GAME_ROTATION_VECTOR -> "游戏旋转矢量"
        Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> "未校准陀螺仪"
        Sensor.TYPE_SIGNIFICANT_MOTION -> "显著运动"
        Sensor.TYPE_STEP_DETECTOR -> "计步检测"
        Sensor.TYPE_STEP_COUNTER -> "计步器"
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> "地磁旋转矢量"
        Sensor.TYPE_HEART_RATE -> "心率"
        Sensor.TYPE_POSE_6DOF -> "6DoF 姿态"
        Sensor.TYPE_STATIONARY_DETECT -> "静止检测"
        Sensor.TYPE_MOTION_DETECT -> "运动检测"
        Sensor.TYPE_HEART_BEAT -> "心跳"
        Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT -> "离体检测"
        Sensor.TYPE_ACCELEROMETER_UNCALIBRATED -> "未校准加速度计"
        Sensor.TYPE_HINGE_ANGLE -> "铰链角度"
        else -> ""
    }

    // ── 温度（对应 TemperatureProvider）───────────────────────────────────────

    fun thermalExtras(): List<Line> {
        val zones = readIndexedThermalSources(THERMAL_ZONE_DIR, "temp", "type")
            .ifEmpty { readIndexedThermalSources(HWMON_DIR, "temp1_input", "name") }
        if (zones.isEmpty()) return emptyList()
        val sorted = zones.sortedByDescending { it.second }.take(12)
        return listOf(
            Line("温度传感器数量", "${zones.size} 个"),
            Line("温度传感器", sorted.joinToString(" · ") { "${it.first} ${formatTemperature(it.second)}℃" }),
        )
    }

    private fun readIndexedThermalSources(dirPrefix: String, tempFile: String, nameFile: String): List<Pair<String, Float>> {
        val result = mutableListOf<Pair<String, Float>>()
        for (index in 0 until MAX_SENSOR_INDEX) {
            val tempPath = "$dirPrefix$index/$tempFile"
            val temp = readTemperature(tempPath) ?: continue
            val type = runCatching { File("$dirPrefix$index/$nameFile").readLines().firstOrNull()?.trim() }.getOrNull()
            val lower = type?.lowercase(Locale.ROOT).orEmpty()
            if (NON_TEMPERATURE_TYPE_KEYWORDS.any { lower.contains(it) }) continue
            val label = type?.takeIf { it.isNotBlank() } ?: "thermal_zone$index"
            result += label to temp
        }
        return result
    }

    /** 与 cpu-info 相同的原始值单位归一化：兼容 ℃/毫℃/微℃ 等驱动输出，过滤明显非温度值。 */
    private fun readTemperature(path: String): Float? {
        val raw = readLongFile(path) ?: return null
        val temp = when {
            raw <= 0L -> return null
            raw > 1_500_000L -> if (raw > 20_000_000L) return null else raw / 100_000f
            raw > 15_000L -> if (raw > 200_000L) return null else raw / 1000f
            raw > 150L -> if (raw > 2000L) return null else raw / 10f
            else -> raw.toFloat()
        }
        if (temp !in -50f..250f) return null
        return (temp * 10f).roundToInt() / 10f
    }

    private fun formatTemperature(temp: Float): String = String.format(Locale.US, "%.1f", temp)

    private fun yesNo(value: Boolean): String = if (value) "支持" else "不支持"
}