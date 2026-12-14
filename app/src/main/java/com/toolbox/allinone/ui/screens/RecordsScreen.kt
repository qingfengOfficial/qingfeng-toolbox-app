package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.domain.RecentOperation
import com.toolbox.allinone.domain.RecentOperationManager
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfSurface
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(navController: NavController) {
    val context = LocalContext.current
    var operations by remember { mutableStateOf(RecentOperationManager.readAll(context)) }
    var refreshRevision by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, refreshRevision) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            operations = RecentOperationManager.readAll(context)
        }
    }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences("toolbox_prefs", android.content.Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "recent_operations") refreshRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var showClear by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            QfTopAppBar(
                title = { Text("记录") },
                navigationIcon = {},
                actions = {
                    if (operations.isNotEmpty()) {
                        IconButton(onClick = { showClear = true }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "清空记录")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // 底部悬浮胶囊导航占 ~92dp，16dp 不够 → bottom 提到 110dp
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                QfMetricGrid(
                    listOf(
                        QfMetricItem("全部记录", operations.size.toString(), Icons.Default.History, "本地保存"),
                        QfMetricItem("今天", operations.count { sameDay(it.timestamp) }.toString(), Icons.Default.OpenInNew, "最近操作")
                    )
                )
            }
            if (operations.isEmpty()) {
                item {
                    QfEmptyPanel(
                        title = "还没有操作记录",
                        message = "使用计算器、文件工具、天气或其他功能后，结果会在这里留下可追溯记录。",
                        icon = Icons.Default.SearchOff
                    )
                }
            } else {
                items(operations, key = { it.id }) { operation ->
                    RecordItem(
                        operation = operation,
                        onOpen = {
                            operation.route?.let { route ->
                                runCatching { navController.navigate(route) }
                            }
                        },
                        onDelete = {
                            RecentOperationManager.remove(context, operation.id)
                            operations = RecentOperationManager.readAll(context)
                        }
                    )
                }
            }
        }
    }

    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text("清空记录？") },
            text = { Text("这只会删除清风保存的操作记录，不会删除文件、备忘或其他业务数据。") },
            confirmButton = {
                Button(onClick = {
                    RecentOperationManager.clear(context)
                    operations = emptyList()
                    showClear = false
                }) { Text("清空") }
            },
            dismissButton = { OutlinedButton(onClick = { showClear = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun RecordItem(operation: RecentOperation, onOpen: () -> Unit, onDelete: () -> Unit) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(Icons.Default.History, null, modifier = Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(operation.toolName, style = MaterialTheme.typography.titleSmall)
                Text(operation.action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(operation.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                Text(RecentOperationManager.formatTime(operation.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (operation.route != null) IconButton(onClick = onOpen) { Icon(Icons.Default.OpenInNew, contentDescription = "再次打开") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteSweep, contentDescription = "删除") }
        }
    }
}

private fun sameDay(timestamp: Long): Boolean {
    val now = java.util.Calendar.getInstance()
    val value = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
    return now.get(java.util.Calendar.YEAR) == value.get(java.util.Calendar.YEAR) &&
        now.get(java.util.Calendar.DAY_OF_YEAR) == value.get(java.util.Calendar.DAY_OF_YEAR)
}
