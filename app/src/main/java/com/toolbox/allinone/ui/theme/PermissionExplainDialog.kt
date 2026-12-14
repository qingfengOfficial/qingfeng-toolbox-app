package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 权限解释对话框 — 不再直接弹「请求权限」，
 * 而是先解释为什么需要这个权限，再提供授权/拒绝选项。
 */
@Composable
fun PermissionExplainDialog(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.Security,
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(description, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { QfButton(onClick = onAllow) { Text("允许") } },
        dismissButton = { QfTextButton(onClick = onDismiss) { Text("暂时不用") } }
    )
}

/**
 * 权限拒绝后的回退对话框 — 引导用户手动选择或去设置。
 */
@Composable
fun PermissionDeniedDialog(
    title: String,
    description: String,
    onSelectAlternative: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Info, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.tertiary) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(description, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            if (onSelectAlternative != null) {
                QfButton(onClick = onSelectAlternative) { Text("选择城市") }
            } else {
                QfButton(onClick = onOpenSettings) { Text("去设置") }
            }
        },
        dismissButton = { QfTextButton(onClick = onDismiss) { Text("关闭") } }
    )
}