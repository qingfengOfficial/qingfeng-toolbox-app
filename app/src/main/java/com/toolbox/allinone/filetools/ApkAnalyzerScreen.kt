package com.toolbox.allinone.filetools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.math.abs

enum class ApkEntryKind(val label: String) {
    MANIFEST("清单"),
    DEX("DEX"),
    NATIVE_LIB("SO"),
    RESOURCE("资源"),
    SIGNATURE("签名"),
    ASSET("资源文件"),
    OTHER("文件"),
}

data class ApkEntryInfo(
    val name: String,
    val size: Long,
    val compressedSize: Long,
    val kind: ApkEntryKind,
)

data class ApkSummary(
    val fileName: String,
    val fileSize: Long,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val appLabel: String,
    val minSdk: Int,
    val targetSdk: Int,
    val debuggable: Boolean,
    val permissions: List<String>,
    val activities: Int,
    val services: Int,
    val receivers: Int,
    val providers: Int,
    val signatures: List<String>,
    val entries: List<ApkEntryInfo>,
    val totalEntries: Int,
    val dexCount: Int,
    val abis: List<String>,
    val hasResourcesArsc: Boolean,
)

/**
 * MT 风格安装包分析器的纯本地实现：
 * 读取 APK zip 结构、清单概要（PackageManager 解析）、签名指纹、权限与组件数量，
 * 支持按项提取文件。不修改/回编译 APK，也不包含 MT 管理器的闭源源码。
 */
object ApkInspector {
    private const val MAX_ENTRIES = 160

    fun classifyEntry(name: String): ApkEntryKind {
        val lower = name.lowercase()
        return when {
            lower == "androidmanifest.xml" -> ApkEntryKind.MANIFEST
            Regex("^classes\\d*\\.dex$").matches(lower) -> ApkEntryKind.DEX
            lower.startsWith("lib/") && lower.endsWith(".so") -> ApkEntryKind.NATIVE_LIB
            lower == "resources.arsc" -> ApkEntryKind.RESOURCE
            lower.startsWith("meta-inf/") &&
                (lower.endsWith(".rsa") || lower.endsWith(".dsa") || lower.endsWith(".ec") ||
                    lower.endsWith(".sf") || lower.endsWith(".mf")) -> ApkEntryKind.SIGNATURE
            lower.startsWith("assets/") -> ApkEntryKind.ASSET
            else -> ApkEntryKind.OTHER
        }
    }

    fun abiOf(entryName: String): String? {
        val parts = entryName.split('/')
        return if (parts.size >= 3 && parts[0] == "lib") parts[1] else null
    }

    fun sortRank(kind: ApkEntryKind): Int = when (kind) {
        ApkEntryKind.MANIFEST -> 0
        ApkEntryKind.DEX -> 1
        ApkEntryKind.NATIVE_LIB -> 2
        ApkEntryKind.RESOURCE -> 3
        ApkEntryKind.SIGNATURE -> 4
        ApkEntryKind.ASSET -> 5
        ApkEntryKind.OTHER -> 6
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(java.util.Locale.US, "%.1f MB", mb)
        return String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Suppress("DEPRECATION")
    fun inspect(context: Context, uri: Uri): ApkSummary {
        val pm = context.packageManager
        val safeDir = File(context.cacheDir, "apk_inspector").apply { mkdirs() }
        val temp = File(safeDir, "inspect_${System.currentTimeMillis()}.apk")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取所选文件")
            val flags = PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS or
                PackageManager.GET_PERMISSIONS or
                PackageManager.GET_SIGNING_CERTIFICATES or
                PackageManager.GET_META_DATA
            val archive: PackageInfo = pm.getPackageArchiveInfo(temp.absolutePath, flags)
                ?: error("不是有效的 APK 安装包，或系统无法解析")
            val appInfo = archive.applicationInfo
            appInfo?.apply {
                sourceDir = temp.absolutePath
                publicSourceDir = temp.absolutePath
            }
            val label = runCatching { appInfo?.let { pm.getApplicationLabel(it).toString() } }
                .getOrNull()?.takeIf { it.isNotBlank() } ?: archive.packageName.orEmpty()
            val signatures = ArrayList<String>()
            val signers: Array<Signature>? = if (Build.VERSION.SDK_INT >= 28) {
                archive.signingInfo?.apkContentsSigners ?: archive.signatures
            } else {
                archive.signatures
            }
            signers?.forEach { sig ->
                signatures += sha256Hex(sig.toByteArray())
            }
            val permissions = archive.requestedPermissions?.toList().orEmpty().distinct().sorted()

            val entries = ArrayList<ApkEntryInfo>()
            var total = 0
            var dexCount = 0
            val abis = LinkedHashSet<String>()
            var hasArsc = false
            ZipFile(temp).use { zip ->
                val en = zip.entries()
                while (en.hasMoreElements()) {
                    val e = en.nextElement()
                    if (e.isDirectory) continue
                    total++
                    val kind = classifyEntry(e.name)
                    if (kind == ApkEntryKind.DEX) dexCount++
                    if (kind == ApkEntryKind.NATIVE_LIB) abiOf(e.name)?.let { abis += it }
                    if (e.name.equals("resources.arsc", ignoreCase = true)) hasArsc = true
                    entries += ApkEntryInfo(
                        name = e.name,
                        size = e.size.coerceAtLeast(0L),
                        compressedSize = e.compressedSize.coerceAtLeast(0L),
                        kind = kind,
                    )
                }
            }
            val sorted = entries.sortedWith(
                compareBy<ApkEntryInfo> { sortRank(it.kind) }
                    .thenByDescending { it.size }
                    .thenBy { it.name }
            )
            return ApkSummary(
                fileName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':').orEmpty()
                    .ifBlank { "selected.apk" },
                fileSize = temp.length(),
                packageName = archive.packageName.orEmpty(),
                versionName = archive.versionName.orEmpty(),
                versionCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong(),
                appLabel = label,
                minSdk = appInfo?.minSdkVersion ?: 0,
                targetSdk = appInfo?.targetSdkVersion ?: 0,
                debuggable = ((appInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0,
                permissions = permissions,
                activities = archive.activities?.size ?: 0,
                services = archive.services?.size ?: 0,
                receivers = archive.receivers?.size ?: 0,
                providers = archive.providers?.size ?: 0,
                signatures = signatures,
                entries = sorted.take(MAX_ENTRIES),
                totalEntries = total,
                dexCount = dexCount,
                abis = abis.toList().sorted(),
                hasResourcesArsc = hasArsc,
            )
        } finally {
            runCatching { temp.delete() }
        }
    }

    fun extractEntry(context: Context, uri: Uri, entryName: String, dest: Uri) {
        val temp = File(context.cacheDir, "apk_inspector_extract_${System.currentTimeMillis()}.apk")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取 APK")
            ZipFile(temp).use { zip ->
                val entry = zip.getEntry(entryName) ?: error("安装包内不存在该文件")
                zip.getInputStream(entry).use { input ->
                    context.contentResolver.openOutputStream(dest)?.use { output ->
                        input.copyTo(output)
                    } ?: error("无法写入目标文件")
                }
            }
        } finally {
            runCatching { temp.delete() }
        }
    }
}

@Composable
fun ApkAnalyzerScreen(navController: NavController, initialUri: Uri? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var summary by remember { mutableStateOf<ApkSummary?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var pendingEntry by remember { mutableStateOf<String?>(null) }
    val clipboard = remember { context.getSystemService(ClipboardManager::class.java) }

    fun startInspect(uri: Uri) {
        selectedUri = uri
        error = null
        status = null
        loading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { ApkInspector.inspect(context, uri) } }
            loading = false
            result.onSuccess { summary = it }
                .onFailure {
                    summary = null
                    error = it.message?.ifBlank { null } ?: "APK 解析失败"
                }
        }
    }

    fun copyText(text: String, label: String) {
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        status = "已复制$label"
    }

    LaunchedEffect(initialUri) {
        if (initialUri != null) startInspect(initialUri)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        summary = null
        startInspect(uri)
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { dest ->
        val entry = pendingEntry
        val source = selectedUri
        pendingEntry = null
        if (dest == null || entry == null || source == null) return@rememberLauncherForActivityResult
        status = "正在提取 $entry…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { ApkInspector.extractEntry(context, source, entry, dest) }
            }
            status = result.fold(
                onSuccess = { "已提取：$entry" },
                onFailure = { "提取失败：${it.message ?: "未知错误"}" },
            )
        }
    }

    ApkAnalyzerContent(
        summary = summary,
        loading = loading,
        error = error,
        status = status,
        onBack = { navController.popBackStack() },
        onPick = { picker.launch(arrayOf("*/*")) },
        onRefresh = {
            val uri = selectedUri
            if (uri == null) status = "请先选择 APK 安装包" else startInspect(uri)
        },
        onCopyPackage = { summary?.let { copyText(it.packageName, "包名") } },
        onCopySignature = {
            val sigs = summary?.signatures.orEmpty()
            when {
                sigs.isEmpty() -> status = "没有可复制的签名证书"
                else -> copyText(sigs.joinToString("\n"), "签名 SHA-256")
            }
        },
        onExtract = { entry ->
            pendingEntry = entry.name
            val suggested = entry.name.substringAfterLast('/').ifBlank { "entry.bin" }
            runCatching { exporter.launch(suggested) }.onFailure {
                pendingEntry = null
                status = "无法打开保存对话框：${it.message}"
            }
        },
    )
}

/**
 * MT 管理器风格的 APK 分析页（无状态，可预览）：
 * 暗色顶栏 + 摘要，浅色纸面扁平分组，深色图标底托 + 彩色类型角标，底部等距图标栏。
 */
@Composable
fun ApkAnalyzerContent(
    summary: ApkSummary?,
    loading: Boolean,
    error: String?,
    status: String?,
    onBack: () -> Unit,
    onPick: () -> Unit,
    onRefresh: () -> Unit,
    onCopyPackage: () -> Unit,
    onCopySignature: () -> Unit,
    onExtract: (ApkEntryInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = rememberMtPalette()
    val subtitle = when {
        loading -> "正在解析安装包…"
        error != null -> "解析失败 · 点击右上角重新选择"
        summary != null -> buildString {
            append(ApkInspector.formatBytes(summary.fileSize))
            append(" · ${summary.totalEntries} 项")
            append(" · ${summary.dexCount} 个 DEX")
            append(" · ${summary.abis.firstOrNull() ?: "无 SO"}")
        }
        else -> "安装包分析 · 清单 / 签名 / 权限 / ZIP"
    }
    Scaffold(
        modifier = modifier,
        containerColor = p.paper,
        topBar = {
            MtTopBar(
                title = summary?.fileName ?: "APK 分析器",
                subtitle = subtitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = onPick) {
                        Icon(Icons.Default.FolderZip, contentDescription = "选择 APK", tint = p.onTopBar)
                    }
                    IconButton(onClick = onRefresh, enabled = summary != null || loading) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "重新解析",
                            tint = if (summary != null || loading) p.onTopBar else p.topBarSub.copy(alpha = 0.4f),
                        )
                    }
                },
            )
        },
        bottomBar = {
            MtBottomBar(
                listOf(
                    MtBarAction(Icons.Default.ArrowBack, "返回", onClick = onBack),
                    MtBarAction(Icons.Default.FolderZip, "选择 APK", onClick = onPick),
                    MtBarAction(Icons.Default.ContentCopy, "复制包名", enabled = summary != null, onClick = onCopyPackage),
                    MtBarAction(Icons.Default.Key, "复制签名", enabled = summary?.signatures?.isNotEmpty() == true, onClick = onCopySignature),
                    MtBarAction(Icons.Default.Refresh, "重新解析", enabled = summary != null || loading, onClick = onRefresh),
                )
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).background(p.paper),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            status?.let { msg ->
                item("status") {
                    Surface(color = p.accentSoft, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            msg,
                            color = p.accent,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }
                }
            }
            if (loading) {
                item("loading") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = p.accent, strokeWidth = 2.2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("正在解析安装包…", color = p.ink, fontSize = 14.sp)
                    }
                }
            }
            error?.let { msg ->
                item("error") {
                    Column {
                        MtSectionLabel("解析失败")
                        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("无法读取这个安装包", color = MtColors.Red, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(msg, color = p.muted, fontSize = 13.sp, lineHeight = 18.sp)
                                Spacer(Modifier.height(4.dp))
                                MtButton("重新选择 APK", onPick, icon = Icons.Default.FolderZip)
                            }
                        }
                    }
                }
            }
            if (summary == null && !loading) {
                if (error == null) item("empty") { ApkEmptyState(onPick) }
            } else if (summary != null) {
                val s = summary
                item("identity") {
                    Column {
                        MtSectionLabel("安装包信息", trailing = "只读本地解析")
                        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MtIconTile(Icons.Default.Android, size = 54.dp, badgeText = "APK", badgeColor = MtColors.Green)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                s.appLabel.ifBlank { "未命名应用" },
                                                color = p.ink,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (s.debuggable) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(shape = RoundedCornerShape(3.dp), color = MtColors.Orange) {
                                                    Text(
                                                        "DEBUG",
                                                        color = Color.White,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            s.fileName,
                                            color = p.muted,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 3.dp),
                                        )
                                    }
                                }
                                MtDivider()
                                MtInfoRow("包名", s.packageName, mono = true)
                                MtDivider()
                                MtInfoRow("版本", "${s.versionName.ifBlank { "?" }}（${s.versionCode}）")
                                MtDivider()
                                MtInfoRow("SDK", "min ${s.minSdk} · target ${s.targetSdk}")
                                MtDivider()
                                MtInfoRow("安装包大小", "${ApkInspector.formatBytes(s.fileSize)} · ${s.totalEntries} 个条目")
                                MtDivider()
                                MtInfoRow("DEX / ABI", "${s.dexCount} 个 DEX · ${if (s.abis.isEmpty()) "无原生 SO" else s.abis.joinToString(" / ")}")
                                if (s.hasResourcesArsc) {
                                    MtDivider()
                                    MtInfoRow("资源表", "resources.arsc 已包含")
                                }
                            }
                        }
                    }
                }
                item("components") {
                    Column {
                        MtSectionLabel("组件")
                        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                                ApkComponentCell("Activity", s.activities, Modifier.weight(1f))
                                ApkCellDivider()
                                ApkComponentCell("Service", s.services, Modifier.weight(1f))
                                ApkCellDivider()
                                ApkComponentCell("Receiver", s.receivers, Modifier.weight(1f))
                                ApkCellDivider()
                                ApkComponentCell("Provider", s.providers, Modifier.weight(1f))
                            }
                        }
                    }
                }
                item("signature") {
                    Column {
                        MtSectionLabel("签名证书", trailing = "${s.signatures.size} 个 · SHA-256")
                        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                if (s.signatures.isEmpty()) {
                                    Text(
                                        "未读取到签名证书（可能是系统应用或解析受限）",
                                        color = MtColors.Red,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                } else {
                                    s.signatures.forEachIndexed { index, sig ->
                                        if (index > 0) MtDivider()
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Icon(Icons.Default.Key, null, tint = p.accent, modifier = Modifier.size(17.dp).padding(top = 1.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                sig,
                                                color = p.ink,
                                                fontSize = 11.5.sp,
                                                lineHeight = 16.sp,
                                                fontFamily = FontFamily.Monospace,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item("permissions") {
                    Column {
                        MtSectionLabel("声明权限", trailing = "${s.permissions.size} 项")
                        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                if (s.permissions.isEmpty()) {
                                    Text("未声明权限", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
                                } else {
                                    s.permissions.take(24).forEachIndexed { index, permission ->
                                        if (index > 0) MtDivider(insetStart = 16.dp)
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(Modifier.size(5.dp).clip(CircleShape).background(p.accent))
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                permission.removePrefix("android.permission.").removePrefix("com.google.android."),
                                                color = p.ink,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (s.permissions.size > 24) {
                                        MtDivider(insetStart = 16.dp)
                                        Text(
                                            "还有 ${s.permissions.size - 24} 项未展开",
                                            color = p.muted,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item("zip-header") {
                    MtSectionLabel("ZIP 结构", trailing = "${s.totalEntries} 项 · 显示前 ${s.entries.size} 项")
                }
                items(s.entries.size, key = { index -> s.entries[index].name }) { index ->
                    val entry = s.entries[index]
                    Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            ApkEntryRow(entry, onExtract = { onExtract(entry) })
                            if (index < s.entries.lastIndex) MtDivider(insetStart = 64.dp)
                        }
                    }
                }
                if (s.totalEntries > s.entries.size) {
                    item("zip-more") {
                        Surface(color = p.surface, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "仅显示前 ${s.entries.size} 项（共 ${s.totalEntries} 项），已按类型和体积排序。",
                                color = p.muted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            )
                        }
                    }
                }
                item("disclaimer") {
                    Text(
                        "说明：MT 管理器为闭源商业软件，本页是自研的 MT 风格 APK 检查与提取子集，不包含其源码，也不提供回编译、DEX 反编译或改包签名。",
                        color = p.muted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ApkEmptyState(onPick: () -> Unit) {
    val p = rememberMtPalette()
    Column(Modifier.fillMaxWidth().background(p.paper)) {
        Column(
            Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 34.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MtIconTile(Icons.Default.Android, size = 68.dp, badgeText = "APK", badgeColor = MtColors.Green)
            Spacer(Modifier.height(14.dp))
            Text("选择一个 APK 安装包", color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "像 MT 的安装包信息页一样，直接查看清单、签名、组件、权限与 ZIP 结构，纯本地解析，不上传文件。",
                color = p.muted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(18.dp))
            MtButton(
                "选择 APK 安装包",
                onPick,
                icon = Icons.Default.FolderZip,
                modifier = Modifier.fillMaxWidth().height(46.dp),
            )
        }
        MtDivider(insetStart = 0.dp)
        ApkFeatureRow(Icons.Default.Description, "M", MtColors.Blue, "清单与组件", "应用名、包名、版本、SDK、Activity / Service / Receiver / Provider")
        MtDivider(insetStart = 64.dp)
        ApkFeatureRow(Icons.Default.Key, "K", MtColors.Red, "签名与权限", "签名证书 SHA-256 指纹、声明权限列表")
        MtDivider(insetStart = 64.dp)
        ApkFeatureRow(Icons.Default.FolderZip, "Z", MtColors.Orange, "ZIP 结构与提取", "按类型和体积排序展示条目，支持把单个条目提取到文件夹")
        MtDivider(insetStart = 0.dp)
        Text(
            "说明：MT 管理器为闭源商业软件，本页是自研的 MT 风格 APK 检查与提取子集，不包含其源码，也不提供回编译、DEX 反编译或改包签名。",
            color = p.muted,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}

@Composable
private fun ApkFeatureRow(
    icon: ImageVector,
    badge: String,
    badgeColor: Color,
    title: String,
    summary: String,
) {
    val p = rememberMtPalette()
    Row(
        Modifier.fillMaxWidth().background(p.surface).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MtIconTile(icon, size = 42.dp, badgeText = badge, badgeColor = badgeColor)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(summary, color = p.muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun ApkComponentCell(label: String, count: Int, modifier: Modifier = Modifier) {
    val p = rememberMtPalette()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(count.toString(), color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = p.muted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun ApkCellDivider() {
    val p = rememberMtPalette()
    Box(Modifier.width(0.6.dp).height(28.dp).background(p.divider))
}

@Composable
private fun ApkEntryRow(entry: ApkEntryInfo, onExtract: () -> Unit) {
    val p = rememberMtPalette()
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MtIconTile(
            glyph = apkKindGlyph(entry.kind),
            size = 42.dp,
            badgeText = apkKindBadge(entry.kind),
            badgeColor = apkKindColor(entry.kind),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.name,
                color = p.ink,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${entry.kind.label} · ${ApkInspector.formatBytes(entry.size)} · 压缩后 ${ApkInspector.formatBytes(entry.compressedSize)}",
                color = p.muted,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(4.dp))
                .clickable(onClick = onExtract),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.SaveAlt,
                contentDescription = "提取 ${entry.name}",
                tint = p.accent,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

internal fun apkKindGlyph(kind: ApkEntryKind): ImageVector = when (kind) {
    ApkEntryKind.MANIFEST -> Icons.Default.Description
    ApkEntryKind.DEX -> Icons.Default.Code
    ApkEntryKind.NATIVE_LIB -> Icons.Default.FolderZip
    ApkEntryKind.RESOURCE -> Icons.Default.Description
    ApkEntryKind.SIGNATURE -> Icons.Default.Key
    ApkEntryKind.ASSET -> Icons.Default.Folder
    ApkEntryKind.OTHER -> Icons.Default.InsertDriveFile
}

internal fun apkKindBadge(kind: ApkEntryKind): String = when (kind) {
    ApkEntryKind.MANIFEST -> "M"
    ApkEntryKind.DEX -> "D"
    ApkEntryKind.NATIVE_LIB -> "SO"
    ApkEntryKind.RESOURCE -> "R"
    ApkEntryKind.SIGNATURE -> "K"
    ApkEntryKind.ASSET -> "A"
    ApkEntryKind.OTHER -> "·"
}

internal fun apkKindColor(kind: ApkEntryKind): Color = when (kind) {
    ApkEntryKind.MANIFEST -> MtColors.Blue
    ApkEntryKind.DEX -> MtColors.Green
    ApkEntryKind.NATIVE_LIB -> MtColors.Orange
    ApkEntryKind.RESOURCE -> MtColors.Purple
    ApkEntryKind.SIGNATURE -> MtColors.Red
    ApkEntryKind.ASSET -> MtColors.Teal
    ApkEntryKind.OTHER -> MtColors.Grey
}
