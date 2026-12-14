package com.toolbox.allinone.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.toolbox.allinone.core.permission.PermissionCenter
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionCenterScreen(navController: NavController) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val weather = PermissionCenter.requirement(PermissionCenter.Module.WEATHER)
    val alarm = PermissionCenter.requirement(PermissionCenter.Module.ALARM)
    val steps = PermissionCenter.requirement(PermissionCenter.Module.STEPS)
    val allRequirements = remember { listOf(weather, alarm, steps) }
    val satisfiedCount = allRequirements.count { PermissionCenter.isSatisfied(context, it) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "全局权限管理",
                subtitle = "只申请功能真正需要的那几项"
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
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
                            else MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            "权限只在对应功能需要时使用，工具箱不会额外请求无关权限。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { PermissionCard(context, weather, refresh, onRequest = { permissionLauncher.launch(weather.runtimePermissions.toTypedArray()) }, onExactAlarm = {}) }
            item { PermissionCard(context, alarm, refresh, onRequest = { if (alarm.runtimePermissions.isNotEmpty()) permissionLauncher.launch(alarm.runtimePermissions.toTypedArray()) }, onExactAlarm = { PermissionCenter.openExactAlarmSettings(context) }) }
            item { PermissionCard(context, steps, refresh, onRequest = { permissionLauncher.launch(steps.runtimePermissions.toTypedArray()) }, onExactAlarm = {}) }
        }
    }
}

@Composable
private fun PermissionCard(
    context: Context,
    requirement: PermissionCenter.Requirement,
    refresh: Int,
    onRequest: () -> Unit,
    onExactAlarm: () -> Unit
) {
    refresh
    val satisfied = PermissionCenter.isSatisfied(context, requirement)
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (satisfied) Icons.Default.CheckCircle else Icons.Default.Security, null, tint = if (satisfied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(10.dp))
                Text(requirement.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (requirement.runtimePermissions.isNotEmpty()) OutlinedButton(onClick = onRequest) { Text("授权") }
                    if (requirement.needsExactAlarm && !PermissionCenter.exactAlarmAllowed(context)) OutlinedButton(onClick = onExactAlarm) { Text("开启准时闹钟") }
                }
            }
        }
    }
}
