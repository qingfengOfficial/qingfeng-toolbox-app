#!/usr/bin/env python3
"""Round v56 静态契约：应用内更新下载 + GitHub 加速 + 设备信息移植 + 天气入口回归。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main"
JAVA = APP / "java/com/toolbox/allinone"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


updater = read(JAVA / "update/Updater.kt")
downloader = read(JAVA / "update/UpdateDownloader.kt")
dialog = read(JAVA / "update/AutoUpdateDialog.kt")
manifest = read(APP / "AndroidManifest.xml")
file_paths_yunx = read(ROOT / "feature-yunx/src/main/res/xml/file_paths.xml")
version = read(JAVA / "core/AppVersion.kt")
settings = read(JAVA / "ui/screens/SettingsScreen.kt")
open_source = read(JAVA / "ui/screens/OpenSourceScreen.kt")
port = read(JAVA / "devtools/CpuInfoPort.kt")
device = read(JAVA / "ui/screens/DeviceScreen.kt")
tools = read(JAVA / "ui/screens/ToolsScreen.kt")
home = read(JAVA / "ui/HomeScreen.kt")
changelog = read(ROOT / "CHANGELOG_v2.6.md")
gradle = read(ROOT / "app/build.gradle.kts")

checks = {
    # 修复不引入回归
    "version stays 2.6 / versionCode 26 in AppVersion": 'const val NAME = "2.6"' in version and "const val CODE = 26" in version,
    "version stays 2.6 / versionCode 26 in Gradle": 'versionName = "2.6"' in gradle and "versionCode = 26" in gradle,

    # GitHub 加速下载（Updater）
    "Updater carries public gh-proxy acceleration prefixes": all(
        host in updater for host in [
            "https://gh-proxy.org/", "https://gh-proxy.com/", "https://gh.monlor.com/",
            "https://ghfile.geekertao.top/", "https://tvv.tw/", "https://ghproxy.net/",
        ]
    ),
    "Updater falls back through direct API and proxied APIs": "API_ENDPOINTS" in updater and
        "https://api.github.com/repos/$REPO/releases/latest" in updater and
        'add("https://gh-proxy.org/$API_LATEST")' in updater and 'add("https://gh-proxy.com/$API_LATEST")' in updater,
    "Updater offers acceleration sources plus official direct fallback": "fun downloadSources(" in updater and
        "UpdateDownloadSource(" in updater and '"官方直连"' in updater,
    "Updater reads asset size and file name": "downloadSizeBytes" in updater and "downloadFileName" in updater,
    "Updater keeps https-only release/download trust checks": "isTrustedReleaseUrl" in updater and "isTrustedDownloadUrl" in updater,
    "Updater fetches API with short direct timeout and longer proxy timeout": "fetchJson(endpoint" in updater and "connectTimeoutMs" in updater,

    # 应用内下载器
    "downloader exposes download lifecycle statuses": all(
        status in downloader for status in [
            "IDLE", "PREPARING", "DOWNLOADING", "PAUSED", "VERIFYING", "READY", "FAILED"
        ]
    ),
    "downloader writes partial .part file and supports Range resume": '.part' in downloader and 'Range' in downloader and "Content-Range" in downloader and "parseContentRangeStart" in downloader,
    "downloader rejects html/json masquerading as APK": 'text/html' in downloader and 'application/json' in downloader,
    "downloader switches mirrors and keeps partial data on failure": "for ((index, source) in sources.withIndex())" in downloader and "断点" in downloader,
    "downloader throttles progress notifications and smooths speed": "180L" in downloader and "900L" in downloader and "speedBytesPerSec" in downloader,
    "downloader verifies package name, versionName, versionCode, size and signing cert": all(
        needle in downloader for needle in [
            "archive.packageName != context.packageName",
            "Updater.compareVersion(archiveVersion, info.version) != 0",
            "archive.longVersionCode <= installed.longVersionCode",
            "expectedSize != null && file.length() != expectedSize",
            "archiveSigners != installedSigners",
            "GET_SIGNING_CERTIFICATES",
        ]
    ),
    "download controller supports pause/resume/discard and keeps .part on close": all(
        needle in downloader for needle in ["fun start(info: UpdateInfo)", "fun pause()", "fun discard(info: UpdateInfo)", "pausedByUser", "runId"]
    ),
    "install flow uses FileProvider grant and handles unknown-app-sources permission": all(
        needle in downloader for needle in [
            "REQUEST_INSTALL_PACKAGES" if False else "ACTION_MANAGE_UNKNOWN_APP_SOURCES",
            "canRequestPackageInstalls",
            "awaitingInstallPermission",
            "onHostResume()",
            "FileProvider.getUriForFile",
            "application/vnd.android.package-archive",
            "FLAG_GRANT_READ_URI_PERMISSION",
        ]
    ),

    # 更新弹窗 UI
    "update dialog is a custom rounded dialog with overview header": "usePlatformDefaultWidth = false" in dialog and "RoundedCornerShape(28.dp)" in dialog and "发现新版本" in dialog,
    "update dialog shows current/latest version chips and size": '"当前 v$currentVersion"' in dialog and '"最新 v${info.version}"' in dialog and "formatUpdateBytes" in dialog,
    "update dialog shows progress, speed, bytes and source line": "LinearProgressIndicator" in dialog and "gapSize = (-1).dp" in dialog and "drawStopIndicator = {}" in dialog and "speedBytesPerSec" in dialog and "线路 " in dialog,
    "update dialog offers pause/cancel/resume/install/retry/browser actions": all(
        needle in dialog for needle in ['"立即下载$sizeText"', '"暂停"', '"取消下载"', '"继续下载"', '"立即安装"', '"重试"', '"浏览器下载"', '"清除缓存，从头下载"']
    ),
    "update dialog retains browser fallback URL and release notes": "info.downloadUrl ?: info.releaseUrl" in dialog and "info.body" in dialog,
    "update dialog retains lifecycle foreground check semantics": "Lifecycle.Event.ON_RESUME" in dialog and "foregroundEntry" in dialog and "promptedVersion != result.info.version" in dialog and "promptedVersion = result.info.version" in dialog,
    "update dialog invokes controller.onHostResume and disposes controller": "controller.onHostResume()" in dialog and "DisposableEffect(controller)" in dialog and "controller.dispose()" in dialog,

    # Manifest / FileProvider
    "manifest requests install packages permission": '<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />' in manifest,
    "manifest does not duplicate the shared FileProvider declaration": "androidx.core.content.FileProvider" not in manifest,
    "feature-yunx FileProvider exposes filesDir/updates": 'path="updates/"' in file_paths_yunx and "update_apks" in file_paths_yunx,
    "feature-yunx still provides shared FileProvider authority": 'android:authorities="${applicationId}.fileprovider"' in read(ROOT / "feature-yunx/src/main/AndroidManifest.xml"),

    # 公告 / 设置 / 开源声明
    "latest announcement covers updates, device info port and weather entry": all(
        needle in version for needle in [
            "v2_6_update_download_device_weather_2026_12_20",
            "应用内更新下载、设备信息移植与天气入口回归",
            "应用更新", "设备信息", "功能列表",
            "kamgurgul/cpu-info",
            "修复天气入口未出现在主界面功能列表",
        ]
    ),
    "announcement order keeps v56 notice above v55 notice": version.index("v2_6_update_download_device_weather_2026_12_20") < version.index("v2_6_cinema_watch_center_2026_12_20"),
    "settings mentions in-app accelerated download": "应用内加速下载" in settings,
    "open source screen attributes gh-proxy and cpu-info": "hunshcn/gh-proxy" in open_source and "kamgurgul/cpu-info" in open_source and "Apache-2.0" in open_source,

    # 设备信息移植（kamgurgul/cpu-info）
    "cpu-info port keeps upstream URL and Apache-2.0 attribution": "https://github.com/kamgurgul/cpu-info" in port and "Copyright KG Soft" in port and "Apache License, Version 2.0" in port,
    "port covers OS/build/battery/cpu/gpu/network/audio/storage/screen/sensor/thermal collectors": all(
        needle in port for needle in [
            "fun osExtras(", "fun batteryExtras(", "fun cpuExtras(", "fun gpuExtras(", "fun wirelessExtras(",
            "fun audioExtras(", "fun internalStorageStats(", "fun storageVolumeLines(", "fun screenExtras(",
            "fun sensorExtras(", "fun thermalExtras(",
        ]
    ),
    "port reads CPU per-core frequencies from sysfs": "scaling_cur_freq" in port and "cpuinfo_max_freq" in port and "cpuinfo_min_freq" in port,
    "port normalizes thermal_zone/hwmon temperatures and filters non-temperature zones": "thermal_zone" in port and "hwmon" in port and "NON_TEMPERATURE_TYPE_KEYWORDS" in port and "raw / 100_000f" in port,
    "port reads battery cycle/current/charge/PowerProfile design capacity": "EXTRA_CYCLE_COUNT" in port and "BATTERY_PROPERTY_CURRENT_AVERAGE" in port and "BATTERY_PROPERTY_CHARGE_COUNTER" in port and "com.android.internal.os.PowerProfile" in port,
    "port reads cellular/network/audio/sensor metadata": "dataNetworkType" in port and "/proc/asound" in port and "sensorManager.getSensorList" in port and "activeModemCount" in port,
    "port uses StorageStatsManager for internal storage": "StorageStatsManager" in port and "getTotalBytes(StorageManager.UUID_DEFAULT)" in port,
    "DeviceScreen wires all port collectors and uses StorageStatsManager fallback": all(
        needle in device for needle in [
            "import com.toolbox.allinone.devtools.CpuInfoPort",
            "CpuInfoPort.osExtras(context, props)", "CpuInfoPort.cpuExtras()", "CpuInfoPort.gpuExtras(context)",
            "CpuInfoPort.batteryExtras(context)", "CpuInfoPort.wirelessExtras(context)", "CpuInfoPort.audioExtras()",
            "CpuInfoPort.storageVolumeLines(context)", "CpuInfoPort.screenExtras(context)",
            "CpuInfoPort.sensorExtras(context)", "CpuInfoPort.thermalExtras()",
            "CpuInfoPort.internalStorageStats(context)",
        ]
    ),
    "DeviceScreen redesign has overview card and grouped cards": "private fun DeviceOverviewCard(" in device and "private fun DeviceGroupCard(" in device and "private fun OverviewStat(" in device and "DeviceOverviewCard(deviceItems)" in device,
    "DeviceScreen retains required legacy labels, export and copy": all(
        needle in device for needle in [
            "CPU可用核心数", "主要传感器", "硬件能力", "温控状态", "网络连接", "支持刷新率",
            "电池电流", "电池温度", "电池健康", "CreateDocument", "ContentCopy",
        ]
    ),
    "DeviceScreen avoids stale CPU核心数 label": "CPU核心数" not in device,
    "DeviceScreen shows cpu-info attribution footer": "kamgurgul/cpu-info" in device and "Apache-2.0" in device,
    "Vulkan version decodes major/minor/patch bit fields": "val patch = (version shl 20) ushr 22" in device and 'return "$major.$minor.$patch"' in device,

    # 天气入口回归
    "weather tool is back in main tool list": 'ToolItem("天气", Icons.Default.Cloud, "weather"' in tools,
    "weather tool keeps descriptive keywords": '"实时天气"' in tools and '"7 天预报"' in tools and '"天气地图"' in tools,
    "weather is included in home quality tools": '"weather",' in home and "QUALITY_TOOL_ROUTES" in home,
    "weather route still defined and wired": 'object Weather : Screen("weather", "天气"' in read(JAVA / "ui/Navigation.kt") and "WeatherScreenV3()" in read(JAVA / "ui/MainScreen.kt"),

    # 文档
    "CHANGELOG records Round v56 section": "## 五十二、" in changelog and "Round v56" in changelog,
    "CHANGELOG records in-app update, acceleration, device port and weather entry": all(
        needle in changelog for needle in ["UpdateDownloader", "gh-proxy", "cpu-info", "天气入口", "qf_r56_compile.log"]
    ),
}

failed = []
for name, ok in checks.items():
    print(("PASS " if ok else "FAIL ") + name)
    if not ok:
        failed.append(name)
print(f"RESULT: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)