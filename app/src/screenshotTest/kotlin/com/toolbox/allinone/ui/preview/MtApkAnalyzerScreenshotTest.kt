package com.toolbox.allinone.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.filetools.ApkAnalyzerContent
import com.toolbox.allinone.filetools.ApkEntryInfo
import com.toolbox.allinone.filetools.ApkEntryKind
import com.toolbox.allinone.filetools.ApkSummary
import com.toolbox.allinone.filetools.BrowserBookmark
import com.toolbox.allinone.filetools.MtLocalStorageSheet
import com.toolbox.allinone.filetools.localStorageFolderShortcuts
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

private val sampleSummary = ApkSummary(
    fileName = "qingfeng-kit-v3.0-r60-arm64-v8a.apk",
    fileSize = 182_620_164L,
    packageName = "com.toolbox.allinone",
    versionName = "3.0",
    versionCode = 30L,
    appLabel = "清风工具箱",
    minSdk = 29,
    targetSdk = 35,
    debuggable = false,
    permissions = listOf(
        "android.permission.INTERNET",
        "android.permission.CAMERA",
        "android.permission.RECORD_AUDIO",
        "android.permission.POST_NOTIFICATIONS",
        "android.permission.SCHEDULE_EXACT_ALARM",
        "android.permission.USE_FULL_SCREEN_INTENT",
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_AUDIO",
        "android.permission.ACTIVITY_RECOGNITION",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "com.google.android.c2dm.permission.RECEIVE",
    ),
    activities = 42,
    services = 6,
    receivers = 4,
    providers = 2,
    signatures = listOf("8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d"),
    entries = listOf(
        ApkEntryInfo("AndroidManifest.xml", 48_210, 14_990, ApkEntryKind.MANIFEST),
        ApkEntryInfo("classes.dex", 14_882_310, 5_210_440, ApkEntryKind.DEX),
        ApkEntryInfo("classes2.dex", 6_230_118, 2_150_330, ApkEntryKind.DEX),
        ApkEntryInfo("lib/arm64-v8a/libffmpegkit.so", 28_310_720, 10_220_450, ApkEntryKind.NATIVE_LIB),
        ApkEntryInfo("lib/arm64-v8a/libavcodec.so", 18_220_450, 6_950_120, ApkEntryKind.NATIVE_LIB),
        ApkEntryInfo("resources.arsc", 12_450_800, 3_220_190, ApkEntryKind.RESOURCE),
        ApkEntryInfo("META-INF/CERT.RSA", 1_206, 640, ApkEntryKind.SIGNATURE),
        ApkEntryInfo("META-INF/MANIFEST.MF", 18_420, 5_630, ApkEntryKind.SIGNATURE),
        ApkEntryInfo("assets/music_recognize/afp.wasm", 231_182, 198_100, ApkEntryKind.ASSET),
        ApkEntryInfo("assets/music_recognize/afp_bundle.js", 88_106, 24_320, ApkEntryKind.ASSET),
        ApkEntryInfo("res/drawable/abc_ic_star.xml", 2_410, 890, ApkEntryKind.OTHER),
    ),
    totalEntries = 1024,
    dexCount = 2,
    abis = listOf("arm64-v8a"),
    hasResourcesArsc = true,
)

@PreviewTest
@Preview(name = "APK分析器 MT风格", widthDp = 390, heightDp = 1480, showBackground = true)
@Composable
fun MtApkAnalyzerLoadedScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ApkAnalyzerContent(
            summary = sampleSummary,
            loading = false,
            error = null,
            status = null,
            onBack = {},
            onPick = {},
            onRefresh = {},
            onCopyPackage = {},
            onCopySignature = {},
            onExtract = {},
        )
    }
}

@PreviewTest
@Preview(name = "APK分析器 空态", widthDp = 390, heightDp = 920, showBackground = true)
@Composable
fun MtApkAnalyzerEmptyScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ApkAnalyzerContent(
            summary = null,
            loading = false,
            error = null,
            status = null,
            onBack = {},
            onPick = {},
            onRefresh = {},
            onCopyPackage = {},
            onCopySignature = {},
            onExtract = {},
        )
    }
}

@PreviewTest
@Preview(name = "本地存储文件夹 MT风格", widthDp = 390, heightDp = 1050, showBackground = true)
@Composable
fun MtLocalStorageSheetScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        Box(Modifier.fillMaxSize().background(Color(0xFFFAFAFA))) {
            MtLocalStorageSheet(
                shortcuts = localStorageFolderShortcuts("/storage/emulated/0"),
                bookmarks = listOf(
                    BrowserBookmark("content://com.android.externalstorage.documents/tree/primary%3AWork", "Work"),
                    BrowserBookmark("content://com.android.externalstorage.documents/tree/primary%3ADownload%2Fmusic", "Download/music"),
                ),
                storageTotalBytes = 128L * 1024 * 1024 * 1024,
                storageAvailableBytes = 41_800_000_000L,
                activePaneLabel = "左",
                onOpenPath = {},
                onOpenBookmark = {},
                onRemoveBookmark = {},
                onAddCurrent = {},
                onAddFolder = {},
                onClose = {},
            )
        }
    }
}
