package com.toolbox.allinone.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.navigation.NavController
import com.toolbox.allinone.ui.recordToolUsage
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.qfClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val APP_SEARCH_PREFS = "app_search_prefs"
private const val APP_FAVORITES_KEY = "favorites"

private data class InstalledApp(
    val label: String,
    val packageName: String,
    val icon: ImageBitmap?,
    val system: Boolean,
    val versionName: String,
    val versionCode: Long,
    val apkSize: Long,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val uid: Int,
)

private data class AppDetail(
    val app: InstalledApp,
    val targetSdk: Int,
    val minSdk: Int,
    val installer: String,
    val sourceDir: String,
    val dataDir: String,
    val primaryCpuAbi: String,
    val signatureSha256: String,
    val permissions: List<String>,
    val dangerousPermissions: Set<String>,
    val activityCount: Int,
    val serviceCount: Int,
    val receiverCount: Int,
    val providerCount: Int,
)

private enum class AppSort(val label: String) {
    NAME("名称"),
    SIZE("大小"),
    INSTALL("安装时间"),
    UPDATE("更新时间"),
}

@Composable
fun AppSearchScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(APP_SEARCH_PREFS, Context.MODE_PRIVATE) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("全部") }
    var tab by remember { mutableStateOf("应用库") }
    var sort by remember { mutableStateOf(AppSort.NAME) }
    var favorites by remember {
        mutableStateOf(prefs.getStringSet(APP_FAVORITES_KEY, emptySet())?.toSet() ?: emptySet())
    }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selectedPackage by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<AppDetail?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf("") }
    var extractStatus by remember { mutableStateOf("") }
    var pendingExtract by remember { mutableStateOf<AppDetail?>(null) }

    val extractLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        val target = pendingExtract
        pendingExtract = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult
        scope.launch {
            extractStatus = "正在导出安装包…"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        File(target.sourceDir).inputStream().use { input -> input.copyTo(output) }
                    } ?: error("无法打开目标文件")
                }
            }
            extractStatus = result.fold(
                onSuccess = { "已导出：${target.app.label}_${target.app.versionName}.apk" },
                onFailure = { "导出失败：${it.message.orEmpty()}" }
            )
        }
    }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            runCatching { loadLaunchableApps(context) }.getOrDefault(emptyList())
        }
        loading = false
    }

    LaunchedEffect(selectedPackage) {
        val packageName = selectedPackage ?: return@LaunchedEffect
        detailLoading = true
        detailError = ""
        extractStatus = ""
        detail = null
        val result = withContext(Dispatchers.IO) {
            runCatching { loadAppDetail(context, packageName) }
        }
        detailLoading = false
        result.onSuccess { detail = it }
            .onFailure { detailError = it.message ?: "读取应用详情失败" }
    }

    BackHandler(enabled = selectedPackage != null) {
        selectedPackage = null
        detail = null
        detailError = ""
        extractStatus = ""
    }

    val currentDetail = detail
    if (selectedPackage != null) {
        if (detailLoading || currentDetail == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (detailLoading) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(10.dp))
                    Text("正在读取应用详情…", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(
                        detailError.ifBlank { "应用详情不可用" },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { selectedPackage = null }) { Text("返回应用列表") }
            }
            return
        }
        AppDetailContent(
            detail = currentDetail,
            favorite = favorites.contains(currentDetail.app.packageName),
            extractStatus = extractStatus,
            onBack = {
                selectedPackage = null
                detail = null
                extractStatus = ""
            },
            onToggleFavorite = {
                favorites = toggleFavorite(prefs, favorites, currentDetail.app.packageName)
            },
            onLaunch = {
                recordToolUsage(context, "tool_app_search")
                launchApp(context, currentDetail.app.packageName)
            },
            onInfo = { openAppInfo(context, currentDetail.app.packageName) },
            onExtract = {
                pendingExtract = currentDetail
                extractLauncher.launch(
                    "${currentDetail.app.label}_${currentDetail.app.versionName}.apk"
                )
            },
            onUninstall = {
                uninstallApp(context, currentDetail.app.packageName)
            },
        )
        return
    }

    val filtered = remember(apps, query, filter, tab, sort, favorites) {
        val q = query.trim()
        val base = apps.asSequence()
            .filter { app ->
                q.isBlank() ||
                    app.label.contains(q, true) ||
                    app.packageName.contains(q, true)
            }
            .filter { app ->
                when (filter) {
                    "用户应用" -> !app.system
                    "系统应用" -> app.system
                    else -> true
                }
            }
            .filter { app -> tab != "收藏" || favorites.contains(app.packageName) }
        when (sort) {
            AppSort.NAME -> base.sortedWith(compareBy<InstalledApp>({ it.system }, { it.label.lowercase() }))
            AppSort.SIZE -> base.sortedWith(compareByDescending<InstalledApp> { it.apkSize }.thenBy { it.label })
            AppSort.INSTALL -> base.sortedWith(compareByDescending<InstalledApp> { it.firstInstallTime }.thenBy { it.label })
            AppSort.UPDATE -> base.sortedWith(compareByDescending<InstalledApp> { it.lastUpdateTime }.thenBy { it.label })
        }.toList()
    }
    val userCount = remember(apps) { apps.count { !it.system } }
    val systemCount = remember(apps) { apps.count { it.system } }
    val totalSize = remember(apps) { apps.sumOf { it.apkSize } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            FeatureHero(
                title = "应用搜索",
                subtitle = "应用库、收藏、详情三段式：看版本、安装包、签名、权限和组件，不只是一个列表。",
                icon = Icons.Default.Apps,
                eyebrow = "系统工具",
                accent = MaterialTheme.colorScheme.primary,
            )
        }
        item {
            AppSummaryCard(
                total = apps.size,
                user = userCount,
                system = systemCount,
                totalSize = totalSize,
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("搜索应用名称或包名") },
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("应用库" to apps.size, "收藏" to favorites.size).forEach { (label, count) ->
                    FilterChip(
                        selected = tab == label,
                        onClick = { tab = label },
                        label = { Text("$label $count") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("全部" to apps.size, "用户应用" to userCount, "系统应用" to systemCount).forEach { (label, count) ->
                    FilterChip(
                        selected = filter == label,
                        onClick = { filter = label },
                        label = { Text("$label $count") },
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "排序",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 7.dp),
                )
                AppSort.entries.forEach { item ->
                    FilterChip(
                        selected = sort == item,
                        onClick = { sort = item },
                        label = { Text(item.label) },
                    )
                }
            }
        }
        if (loading) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator()
                    Text("正在读取已安装应用…", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Android, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("没有匹配的应用", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (tab == "收藏") "还没有收藏应用；在应用列表点星标即可加入。"
                            else "换个名称、包名，或切换「全部 / 用户应用 / 系统应用」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.packageName }) { app ->
                AppRow(
                    app = app,
                    favorite = favorites.contains(app.packageName),
                    onOpen = { selectedPackage = app.packageName },
                    onToggleFavorite = {
                        favorites = toggleFavorite(prefs, favorites, app.packageName)
                    },
                )
            }
        }
    }
}

@Composable
private fun AppSummaryCard(total: Int, user: Int, system: Int, totalSize: Long) {
    val start = MaterialTheme.colorScheme.primary
    val end = MaterialTheme.colorScheme.tertiary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(start, end)),
                    RoundedCornerShape(24.dp),
                )
                .padding(horizontal = 18.dp, vertical = 15.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "本机应用概览",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        formatBytes(totalSize),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    SummaryStat("应用总数", total.toString(), Modifier.weight(1f))
                    SummaryStat("用户应用", user.toString(), Modifier.weight(1f))
                    SummaryStat("系统应用", system.toString(), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
        )
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    favorite: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().qfClickable(onOpen).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.label,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (app.system) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                "系统",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    "v${app.versionName.ifBlank { "?" }} (${app.versionCode}) · ${formatBytes(app.apkSize)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    if (favorite) "取消收藏" else "收藏",
                    tint = if (favorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppIcon(app: InstalledApp, size: Int = 44) {
    Surface(
        modifier = Modifier.size(size.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val icon = app.icon
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = app.label,
                    modifier = Modifier.size((size - 8).dp),
                )
            } else {
                Icon(Icons.Default.Android, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AppDetailContent(
    detail: AppDetail,
    favorite: Boolean,
    extractStatus: String,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLaunch: () -> Unit,
    onInfo: () -> Unit,
    onExtract: () -> Unit,
    onUninstall: () -> Unit,
) {
    val app = detail.app
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
            Text(
                "应用详情",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    if (favorite) "取消收藏" else "收藏",
                    tint = if (favorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.surface,
                                )
                            ),
                            RoundedCornerShape(24.dp),
                        )
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(app, size = 72)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    app.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DetailChip("v${app.versionName.ifBlank { "?" }}")
                                    DetailChip(if (app.system) "系统应用" else "用户应用")
                                    DetailChip(formatBytes(app.apkSize))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onLaunch, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Launch, null, Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("打开")
                            }
                            OutlinedButton(onClick = onInfo, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Info, null, Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("应用信息")
                            }
                            OutlinedButton(onClick = onExtract, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Save, null, Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("提包")
                            }
                        }
                    }
                }
            }

            DetailSection("基本信息") {
                InfoRow("版本", "${app.versionName.ifBlank { "?" }} (${app.versionCode})")
                InfoRow("目标 SDK", "API ${detail.targetSdk}")
                InfoRow("最低 SDK", "API ${detail.minSdk}")
                InfoRow("UID", app.uid.toString())
                InfoRow("安装来源", detail.installer.ifBlank { "未知" })
                InfoRow("架构", detail.primaryCpuAbi.ifBlank { "未声明 / 纯 Java" })
                InfoRow("安装时间", formatDate(app.firstInstallTime))
                InfoRow("更新时间", formatDate(app.lastUpdateTime))
            }

            DetailSection("安装包") {
                InfoRow("大小", formatBytes(app.apkSize))
                InfoRow("APK 路径", detail.sourceDir, selectable = true)
                InfoRow("数据目录", detail.dataDir, selectable = true)
                InfoRow("签名 SHA-256", detail.signatureSha256.ifBlank { "读取失败" }, selectable = true)
                if (extractStatus.isNotBlank()) {
                    Text(
                        extractStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (extractStatus.startsWith("导出失败")) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    "「提包」只导出基础 APK；App Bundle 安装的应用可能还有 split APK，基础包不能单独还原全部资源。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            DetailSection("组件") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComponentStat("Activity", detail.activityCount, Modifier.weight(1f))
                    ComponentStat("Service", detail.serviceCount, Modifier.weight(1f))
                    ComponentStat("Receiver", detail.receiverCount, Modifier.weight(1f))
                    ComponentStat("Provider", detail.providerCount, Modifier.weight(1f))
                }
            }

            DetailSection("权限（${detail.permissions.size}）") {
                if (detail.permissions.isEmpty()) {
                    Text("未声明权限", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    detail.permissions.take(10).forEach { permission ->
                        PermissionRow(permission, permission in detail.dangerousPermissions)
                    }
                    if (detail.permissions.size > 10) {
                        Text(
                            "还有 ${detail.permissions.size - 10} 项未展开；权限越多不代表都会实际使用。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!app.system) {
                OutlinedButton(
                    onClick = onUninstall,
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                ) {
                    Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("卸载应用")
                }
            }
        }
    }
}

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(3.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, selectable: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(84.dp),
        )
        if (selectable) {
            androidx.compose.foundation.text.selection.SelectionContainer(Modifier.weight(1f)) {
                Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PermissionRow(permission: String, dangerous: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.Lock,
            null,
            modifier = Modifier.size(14.dp),
            tint = if (dangerous) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(7.dp))
        Text(
            permission.substringAfterLast('.'),
            style = MaterialTheme.typography.bodySmall,
            color = if (dangerous) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (dangerous) {
            Text("敏感", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ComponentStat(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
    ) {
        Column(
            Modifier.padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(count.toString(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailChip(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
        )
    }
}

private fun toggleFavorite(
    prefs: android.content.SharedPreferences,
    current: Set<String>,
    packageName: String,
): Set<String> {
    val next = current.toMutableSet().apply {
        if (!add(packageName)) remove(packageName)
    }.toSet()
    prefs.edit().putStringSet(APP_FAVORITES_KEY, next).apply()
    return next
}

private fun loadLaunchableApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
    val seen = HashSet<String>(resolved.size)
    return resolved.asSequence()
        .mapNotNull { info ->
            val activityInfo = info.activityInfo ?: return@mapNotNull null
            val packageName = activityInfo.packageName
            if (!seen.add(packageName)) return@mapNotNull null
            val appInfo = activityInfo.applicationInfo ?: return@mapNotNull null
            val packageInfo = runCatching { pm.getPackageInfo(packageName, 0) }.getOrNull()
                ?: return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString() }
                .getOrDefault(packageName)
                .ifBlank { packageName }
            val icon = runCatching {
                info.loadIcon(pm).toBitmap(width = 96, height = 96).asImageBitmap()
            }.getOrNull()
            InstalledApp(
                label = label,
                packageName = packageName,
                icon = icon,
                system = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                versionName = packageInfo.versionName.orEmpty(),
                versionCode = if (Build.VERSION.SDK_INT >= 28) {
                    packageInfo.longVersionCode
                } else {
                    packageInfo.versionCode.toLong()
                },
                apkSize = runCatching { File(appInfo.sourceDir).length() }.getOrDefault(0L),
                firstInstallTime = packageInfo.firstInstallTime,
                lastUpdateTime = packageInfo.lastUpdateTime,
                uid = appInfo.uid,
            )
        }
        .sortedWith(compareBy<InstalledApp>({ it.system }, { it.label.lowercase() }))
        .toList()
}

private fun loadAppDetail(context: Context, packageName: String): AppDetail {
    val pm = context.packageManager
    val flags = PackageManager.GET_PERMISSIONS or
        PackageManager.GET_ACTIVITIES or
        PackageManager.GET_SERVICES or
        PackageManager.GET_RECEIVERS or
        PackageManager.GET_PROVIDERS or
        PackageManager.GET_SIGNING_CERTIFICATES
    val info = pm.getPackageInfo(packageName, flags)
    val appInfo = info.applicationInfo ?: error("应用信息不可用")
    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
        .getOrDefault(packageName)
        .ifBlank { packageName }
    val icon = runCatching {
        pm.getApplicationIcon(packageName).toBitmap(width = 96, height = 96).asImageBitmap()
    }.getOrNull()
    val permissions = info.requestedPermissions?.toList().orEmpty()
    val dangerous = permissions.filterTo(mutableSetOf()) { isDangerousPermission(pm, it) }
    val app = InstalledApp(
        label = label,
        packageName = packageName,
        icon = icon,
        system = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
        versionName = info.versionName.orEmpty(),
        versionCode = if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        },
        apkSize = runCatching { File(appInfo.sourceDir).length() }.getOrDefault(0L),
        firstInstallTime = info.firstInstallTime,
        lastUpdateTime = info.lastUpdateTime,
        uid = appInfo.uid,
    )
    return AppDetail(
        app = app,
        targetSdk = appInfo.targetSdkVersion,
        minSdk = if (Build.VERSION.SDK_INT >= 24) appInfo.minSdkVersion else 0,
        installer = runCatching { pm.getInstallerPackageName(packageName) }.getOrNull().orEmpty(),
        sourceDir = appInfo.sourceDir.orEmpty(),
        dataDir = appInfo.dataDir.orEmpty(),
        primaryCpuAbi = appInfo.nativeLibraryDir
            ?.substringAfterLast("/lib/", "")
            ?.substringBefore("/")
            .orEmpty()
            .ifBlank { Build.SUPPORTED_ABIS.firstOrNull().orEmpty() },
        signatureSha256 = runCatching { signatureSha256(pm, packageName) }.getOrDefault(""),
        permissions = permissions,
        dangerousPermissions = dangerous,
        activityCount = info.activities?.size ?: 0,
        serviceCount = info.services?.size ?: 0,
        receiverCount = info.receivers?.size ?: 0,
        providerCount = info.providers?.size ?: 0,
    )
}

private fun isDangerousPermission(pm: PackageManager, permission: String): Boolean = runCatching {
    (pm.getPermissionInfo(permission, 0).protectionLevel and PermissionInfo.PROTECTION_DANGEROUS) != 0
}.getOrDefault(false)

private fun signatureSha256(pm: PackageManager, packageName: String): String {
    val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
    val signature = info.signingInfo?.apkContentsSigners?.firstOrNull() ?: return ""
    return MessageDigest.getInstance("SHA-256")
        .digest(signature.toByteArray())
        .joinToString(":") { "%02X".format(it) }
}

private fun launchApp(context: Context, packageName: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (intent == null) {
        Toast.makeText(context, "这个应用没有可启动的入口", Toast.LENGTH_SHORT).show()
        return
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "无法打开：${it.message.orEmpty()}", Toast.LENGTH_SHORT).show() }
}

private fun openAppInfo(context: Context, packageName: String) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$packageName"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "无法打开应用信息", Toast.LENGTH_SHORT).show() }
}

private fun uninstallApp(context: Context, packageName: String) {
    val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "无法发起卸载", Toast.LENGTH_SHORT).show() }
}

private fun formatDate(milliseconds: Long): String {
    if (milliseconds <= 0L) return "未知"
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(milliseconds))
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "未知"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}
