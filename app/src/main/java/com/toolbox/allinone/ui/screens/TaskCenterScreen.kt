package com.toolbox.allinone.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.domain.ModuleState
import com.toolbox.allinone.domain.TaskCenter
import com.toolbox.allinone.domain.TaskEntry
import com.toolbox.allinone.domain.TaskType
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.list.MochiListCard
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCenterScreen(navController: NavController) {
    val tasks by TaskCenter.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val running = remember(tasks) {
        tasks.filter { it.state is ModuleState.Running || it.state is ModuleState.Loading }
    }
    val done = remember(tasks) {
        tasks.filter {
            it.state is ModuleState.Success || it.state is ModuleState.Failed ||
                it.state is ModuleState.Cancelled || it.state is ModuleState.Timeout
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("任务中心", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (running.isEmpty() && done.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.CheckCircle, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("暂无任务", style = MaterialTheme.typography.titleMedium)
                        Text("文件转换、传输、清理等耗时操作会在这里显示", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (running.isNotEmpty()) {
                item { Text("正在执行", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(running, key = { it.id }) { task -> TaskCard(task) }
            }
            if (done.isNotEmpty()) {
                item { Text("已完成", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                items(done, key = { it.id }) { task -> TaskCard(task) }
            }
        }
    }
}

@Composable
private fun TaskCard(task: TaskEntry) {
    val typeIcon = when (task.type) {
        TaskType.FILE_CONVERT -> Icons.Default.Transform
        TaskType.FILE_COPY -> Icons.Default.ContentCopy
        TaskType.LAN_TRANSFER -> Icons.Default.Wifi
        TaskType.FILE_SCAN -> Icons.Default.Search
        TaskType.GARBAGE_CLEAN -> Icons.Default.CleaningServices
        TaskType.BATCH_PROCESS -> Icons.Default.BatchPrediction
    }
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(typeIcon, null, Modifier.padding(9.dp).size(22.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(task.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (task.subtitle.isNotBlank()) Text(task.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                when (task.state) {
                    is ModuleState.Running -> Icon(Icons.Default.Pending, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    is ModuleState.Success -> Icon(Icons.Default.CheckCircle, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    is ModuleState.Failed -> Icon(Icons.Default.Error, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    is ModuleState.Cancelled -> Icon(Icons.Default.Cancel, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> {}
                }
            }
            when (val st = task.state) {
                is ModuleState.Running -> {
                    LinearProgressIndicator(progress = { com.toolbox.allinone.ui.animation.safeProgress(task.progress / 100f) }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${task.progress}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        if (task.canCancel) TextButton(onClick = { TaskCenter.update(task.id, ModuleState.Cancelled()) }) { Text("取消") }
                    }
                }
                is ModuleState.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(st.message ?: "准备中…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is ModuleState.Failed -> Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                is ModuleState.Timeout -> Text(st.message ?: "操作超时", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                is ModuleState.Success -> Text(st.message ?: "完成", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                else -> {}
            }
        }
    }
}