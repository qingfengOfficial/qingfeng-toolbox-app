package com.toolbox.allinone.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.toolbox.allinone.core.permission.PermissionCenter
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import ui.feice.mochi.list.MochiListCard


@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PermissionCenterScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refresh by remember { mutableIntStateOf(0) }
    val allRequirements = remember { PermissionCenter.allRequirements() }
    val satisfiedCount = allRequirements.count { PermissionCenter.isSatisfied(context, it) }
    var pendingModule by remember { mutableStateOf<PermissionCenter.Module?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        results.keys.forEach { PermissionCenter.markPermissionRequested(context, it) }
        val module = pendingModule
        pendingModule = null
        refresh++
        // 运行时权限全部拿到后，继续打开该模块依赖的精确闹钟 / 全屏提醒设置
        val req = module?.let(PermissionCenter::requirement)
        if (req != null && PermissionCenter.runtimeSatisfied(context, req)) {
            when {
                req.needsExactAlarm && !PermissionCenter.exactAlarmAllowed(context) ->
                    PermissionCenter.openExactAlarmSettings(context)
                req.needsFullScreenIntent && !PermissionCenter.fullScreenIntentAllowed(context) ->
                    PermissionCenter.openFullScreenIntentSettings(context)
                req.needsAllFilesAccess && !PermissionCenter.allFilesAccessAllowed(context) ->
                    PermissionCenter.openAllFilesSettings(context)
                req.needsInstallUnknownApps && !PermissionCenter.installUnknownAppsAllowed(context) ->
                    PermissionCenter.openInstallUnknownAppsSettings(context)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "全局权限管理",
                subtitle = "按功能申请，Android 版本差异自动适配"
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "权限就绪 $satisfiedCount / ${allRequirements.size}",
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (satisfiedCount == allRequirements.size) "全部就绪" else "${allRequirements.size - satisfiedCount} 项待处理",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (satisfiedCount == allRequirements.size) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                            )
                        }
                        LinearProgressIndicator(
                            progress = { satisfiedCount.toFloat() / allRequirements.size },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = if (satisfiedCount == allRequirements.size) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            "权限只在对应功能需要时使用。Android 13+ 通知/音频权限、Android 12+ 精确闹钟、Android 14+ 全屏提醒、Android 11+ 所有文件访问会分别按系统版本显示；系统不再弹授权框时，可从这里直达应用设置。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(allRequirements.size, key = { allRequirements[it].module.name }) { index ->
                val req = allRequirements[index]
                PermissionCard(
                    context = context,
                    requirement = req,
                    refresh = refresh,
                    onRuntimeRequest = {
                        val missing = PermissionCenter.missingRuntimePermissions(context, req)
                        val permanent = missing.any { PermissionCenter.isPermanentlyDenied(context, it) }
                        if (permanent) {
                            PermissionCenter.openPermissionSettings(context, missing)
                        } else if (missing.isNotEmpty()) {
                            missing.forEach { PermissionCenter.markPermissionRequested(context, it) }
                            pendingModule = req.module
                            permissionLauncher.launch(missing.toTypedArray())
                        } else {
                            when {
                                req.needsExactAlarm && !PermissionCenter.exactAlarmAllowed(context) ->
                                    PermissionCenter.openExactAlarmSettings(context)
                                req.needsFullScreenIntent && !PermissionCenter.fullScreenIntentAllowed(context) ->
                                    PermissionCenter.openFullScreenIntentSettings(context)
                                req.needsAllFilesAccess && !PermissionCenter.allFilesAccessAllowed(context) ->
                                    PermissionCenter.openAllFilesSettings(context)
                                req.needsInstallUnknownApps && !PermissionCenter.installUnknownAppsAllowed(context) ->
                                    PermissionCenter.openInstallUnknownAppsSettings(context)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    context: Context,
    requirement: PermissionCenter.Requirement,
    refresh: Int,
    onRuntimeRequest: () -> Unit,
) {
    refresh
    val runtimeOk = PermissionCenter.runtimeSatisfied(context, requirement)
    val specialOk = PermissionCenter.specialSatisfied(context, requirement)
    val satisfied = runtimeOk && specialOk
    val runtimeMissing = PermissionCenter.missingRuntimePermissions(context, requirement)
    val permanentlyDenied = runtimeMissing.any { PermissionCenter.isPermanentlyDenied(context, it) }
    MochiListCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (satisfied) Icons.Default.CheckCircle else Icons.Default.Security,
                    null,
                    tint = if (satisfied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(requirement.module.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        requirement.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (satisfied) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                ) {
                    Text(
                        if (satisfied) "已就绪" else "待处理",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (satisfied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            Text(requirement.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!satisfied) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    if (!runtimeOk && requirement.runtimePermissions.isNotEmpty()) {
                        OutlinedButton(onClick = onRuntimeRequest) {
                            Text(if (permanentlyDenied) "前往系统设置" else "授权")
                        }
                    }
                    if (requirement.needsExactAlarm && !PermissionCenter.exactAlarmAllowed(context)) {
                        OutlinedButton(onClick = { PermissionCenter.openExactAlarmSettings(context) }) { Text("开启准时闹钟") }
                    }
                    if (requirement.needsFullScreenIntent && !PermissionCenter.fullScreenIntentAllowed(context)) {
                        OutlinedButton(onClick = { PermissionCenter.openFullScreenIntentSettings(context) }) { Text("开启全屏提醒") }
                    }
                    if (requirement.needsAllFilesAccess && !PermissionCenter.allFilesAccessAllowed(context)) {
                        OutlinedButton(onClick = { PermissionCenter.openAllFilesSettings(context) }) { Text("开启所有文件访问") }
                    }
                    if (requirement.needsInstallUnknownApps && !PermissionCenter.installUnknownAppsAllowed(context)) {
                        OutlinedButton(onClick = { PermissionCenter.openInstallUnknownAppsSettings(context) }) { Text("允许安装更新") }
                    }
                }
            }
        }
    }
}