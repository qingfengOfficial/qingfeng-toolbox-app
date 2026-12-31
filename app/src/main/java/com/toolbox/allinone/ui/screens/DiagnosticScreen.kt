package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.ui.theme.QfMetricHero
import com.toolbox.allinone.ui.theme.QfStatePanel
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.ThemeKeys
import com.toolbox.allinone.ui.theme.themePrefs
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.material3.MochiMaterialTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class DiagnosticCheck(
    val label: String,
    val ok: Boolean,
    val warnWhenFalse: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScreen(navController: NavController) {
    val context = LocalContext.current
    val pm = context.packageManager
    var checkRevision by remember { mutableIntStateOf(0) }
    val privateStorageWritable = remember(checkRevision) { context.filesDir.exists() && context.filesDir.canWrite() }
    val containerAvailable = remember(checkRevision) { runCatching { AppContainer.from(context) }.isSuccess }
    val networkAvailable = remember(checkRevision) { isNetworkAvailable(context) }
    val notificationPermission = remember(checkRevision) {
        Build.VERSION.SDK_INT < 33 || androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }
    val locationPermission = remember(checkRevision) {
        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val motionEnabled = themePrefs(context).getBoolean(ThemeKeys.MOTION_ENABLED, true)
    val versionName = remember(checkRevision) {
        runCatching { pm.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: AppVersion.NAME
    }
    val checkedAt = remember(checkRevision) {
        SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(Date())
    }
    val checks = remember(checkRevision) {
        listOf(
            // 版本一致性只作为信息项，不因发版时漏改 AppVersion 常量而误报异常。
            DiagnosticCheck("应用版本 v$versionName · 配置 ${AppVersion.NAME}", versionName == AppVersion.NAME, warnWhenFalse = false),
            DiagnosticCheck("应用私有存储可写", privateStorageWritable),
            DiagnosticCheck("应用容器可初始化", containerAvailable),
            DiagnosticCheck("网络已连接", networkAvailable),
            DiagnosticCheck("通知权限", notificationPermission),
            DiagnosticCheck("定位权限", locationPermission),
            DiagnosticCheck("红外硬件", pm.hasSystemFeature(PackageManager.FEATURE_CONSUMER_IR), warnWhenFalse = false),
        )
    }
    val issueCount = checks.count { !it.ok && it.warnWhenFalse }
    var logs by remember { mutableStateOf<List<java.io.File>>(emptyList()) }
    LaunchedEffect(checkRevision) {
        logs = withContext(Dispatchers.IO) { AppLogger.list(context).takeLast(5) }
    }

    // R133：诊断中心接入组件库主题桥，状态检查、日志与继续诊断入口统一改用组件库。
    MochiMaterialTheme(useMochiControls = true) {
    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("清风诊断", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = {
                        val report = buildString {
                            appendLine("清风诊断报告")
                            appendLine("版本：v$versionName（配置 ${AppVersion.NAME}）")
                            appendLine("设备：${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}")
                            appendLine("检测时间：$checkedAt")
                            appendLine("总体：${if (issueCount == 0) "全部正常" else "$issueCount 项需关注"}")
                            checks.forEach { check ->
                                appendLine("${if (check.ok) "✓" else if (check.warnWhenFalse) "!" else "-"} ${check.label}")
                            }
                            appendLine("转场动画：${if (motionEnabled) "已启用" else "已关闭"}")
                            if (logs.isNotEmpty()) appendLine("最近异常：${logs.joinToString { it.name }}")
                        }
                        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        if (manager != null) {
                            manager.setPrimaryClip(ClipData.newPlainText("清风诊断报告", report))
                            Toast.makeText(context, "诊断摘要已复制", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "当前系统不支持剪贴板", Toast.LENGTH_SHORT).show()
                        }
                    }) { Icon(Icons.Default.ContentCopy, "复制诊断摘要") }
                    IconButton(onClick = { checkRevision++ }) {
                        Icon(Icons.Default.Refresh, "重新检测")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                QfMetricHero(
                    title = "系统体检",
                    value = if (issueCount == 0) "全部正常" else "$issueCount 项需关注",
                    caption = "检查只读取本机状态，不上传设备信息；上次检测 $checkedAt。",
                    icon = if (issueCount == 0) Icons.Default.CheckCircle else Icons.Default.Build,
                    trailing = {
                        Text(
                            if (issueCount == 0) "可继续使用" else "按提示处理",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (issueCount == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        )
                    },
                )
            }
            item {
                MochiListSection(
                    header = "系统状态",
                    footer = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
                ) {
                    checks.forEach { check ->
                        DiagnosticRow(label = check.label, ok = check.ok, warnWhenFalse = check.warnWhenFalse)
                    }
                    MochiListRow(
                        title = "页面转场动画",
                        value = if (motionEnabled) "已启用" else "已关闭",
                    )
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("最近异常", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { navController.navigateTyped(QfTypedRoute.SystemLogs) }) { Icon(Icons.Default.ArrowForward, "查看日志") }
                        }
                        if (logs.isEmpty()) {
                            QfStatePanel(
                                title = "暂无异常记录",
                                message = "运行日志会在出现异常时自动落盘；也可以打开日志控制台查看实时输出。",
                                icon = Icons.Default.CheckCircle,
                                actionLabel = "打开日志控制台",
                                onAction = { navController.navigateTyped(QfTypedRoute.LogConsole) },
                            )
                        } else {
                            logs.forEach { file ->
                                MochiListRow(
                                    title = file.name,
                                    leading = { Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.tertiary) },
                                    chevron = true,
                                    onClick = { navController.navigateTyped(QfTypedRoute.SystemLogs) },
                                )
                            }
                            MochiChip(
                                label = "查看全部错误日志",
                                selected = false,
                                onClick = { navController.navigateTyped(QfTypedRoute.SystemLogs) },
                                leadingIcon = { Icon(Icons.Default.FolderOpen, null, Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("继续诊断", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("网络、接口和设备信息各有独立工具；从这里可以直接进入。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MochiChip(
                                label = "网络诊断",
                                selected = false,
                                onClick = { navController.navigateTyped(QfTypedRoute.NetworkDiag) },
                                leadingIcon = { Icon(Icons.Default.Language, null, Modifier.size(16.dp)) },
                            )
                            MochiChip(
                                label = "网速测试",
                                selected = false,
                                onClick = { navController.navigateTyped(QfTypedRoute.ToolSpeed) },
                                leadingIcon = { Icon(Icons.Default.Speed, null, Modifier.size(16.dp)) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MochiChip(
                                label = "设备信息",
                                selected = false,
                                onClick = { navController.navigateTyped(QfTypedRoute.ToolDevice) },
                                leadingIcon = { Icon(Icons.Default.PhoneAndroid, null, Modifier.size(16.dp)) },
                            )
                            MochiChip(
                                label = "数据中心",
                                selected = false,
                                onClick = { navController.navigateTyped(QfTypedRoute.DataCenter) },
                                leadingIcon = { Icon(Icons.Default.Assessment, null, Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    "诊断只做本地检查；修改权限、网络或系统设置需要你手动确认。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
    }
}

@Composable
private fun DiagnosticRow(label: String, ok: Boolean, warnWhenFalse: Boolean = true) {
    MochiListRow(
        title = label,
        leading = {
            Icon(
                if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                null,
                tint = when {
                    ok -> MaterialTheme.colorScheme.primary
                    warnWhenFalse -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        },
    )
}

private fun isNetworkAvailable(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    return manager.activeNetwork != null
}
