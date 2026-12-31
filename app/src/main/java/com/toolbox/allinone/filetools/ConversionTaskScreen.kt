package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfSurface
import androidx.compose.foundation.layout.height
import com.toolbox.allinone.ui.theme.QfWavyLoadingProgress
import com.toolbox.allinone.ui.theme.QfWavyProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.toolbox.allinone.ToolboxApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversionTaskScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val container = remember { (context.applicationContext as ToolboxApp).container }
    val tasks by container.conversionTasks.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("转换任务") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch(Dispatchers.IO) {
                            tasks.filter { it.status == "QUEUED" || it.status == "RUNNING" }
                                .forEach { task -> runCatching { ConversionQueue.cancel(context, task.id) } }
                            container.conversionTasks.clear()
                        }
                    }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "取消活动任务并清空记录")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tasks.isEmpty()) {
                item {
                    ListItem(
                        headlineContent = { Text("暂无转换任务") },
                        supportingContent = { Text("后台转换完成后会在这里实时更新状态") }
                    )
                }
            } else {
                items(tasks, key = { it.id }) { task ->
                    QfSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${task.sourceName} → ${task.targetExtension.uppercase()}",
                                    modifier = Modifier.weight(1f),
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (task.status == "QUEUED" || task.status == "RUNNING") {
                                    IconButton(onClick = {
                                        scope.launch { runCatching { ConversionQueue.cancel(context, task.id) } }
                                    }) {
                                        Icon(Icons.Default.Cancel, contentDescription = "取消转换")
                                    }
                                }
                            }
                            Text(
                                task.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (task.status == "RUNNING") {
                                // Media conversions report processed media time; keep the bar
                                // indeterminate rather than presenting a fabricated percentage.
                                QfWavyLoadingProgress(modifier = Modifier.fillMaxWidth().height(16.dp))
                            } else {
                                QfWavyProgress(
                                    progress = { com.toolbox.allinone.ui.animation.safeProgress(task.progress / 100f) },
                                    modifier = Modifier.fillMaxWidth().height(16.dp)
                                )
                            }
                            Text(
                                "${when (task.status) {
                                    "QUEUED" -> "排队中"
                                    "RUNNING" -> "处理中"
                                    "SUCCEEDED" -> "已完成"
                                    "FAILED" -> "失败"
                                    "CANCELLED" -> "已取消"
                                    else -> task.status
                                }} · ${task.progress}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = when (task.status) {
                                    "FAILED" -> MaterialTheme.colorScheme.error
                                    "CANCELLED" -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
