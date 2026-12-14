package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.core.AppLogger
import java.io.File
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrorLogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var files by remember { mutableStateOf(AppLogger.list(context)) }
    var selected by remember { mutableStateOf<File?>(null) }
    var showClear by remember { mutableStateOf(false) }
    val exportAll = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val text = buildString {
                append(AppLogger.header()).append("\n\n")
                files.forEach { file -> append("===== ").append(file.name).append(" =====\n"); append(AppLogger.read(file)).append("\n") }
            }
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: error("无法创建导出文件") }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            QfTopAppBar(
                title = { Text("错误与诊断日志", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { files = AppLogger.list(context) }) { Icon(Icons.Default.Refresh, "刷新") }
                    IconButton(onClick = { exportAll.launch("qingfeng-diagnostics.txt") }) { Icon(Icons.Default.FileUpload, "导出全部") }
                    IconButton(onClick = { showClear = true }) { Icon(Icons.Default.DeleteSweep, "清空") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "这里记录天气、闹钟、备忘录及全局未捕获异常。发生闪退后重新打开应用即可查看堆栈。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            if (files.isEmpty()) {
                Text("暂无日志", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(files, key = { it.absolutePath }) { file ->
                        ElevatedCard(onClick = { selected = file }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text(file.name, fontWeight = FontWeight.SemiBold)
                                Text("约 %.1f KB".format(file.length() / 1024.0), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { file ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(file.name) },
            text = {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { clipboard.setText(AnnotatedString(AppLogger.read(file))) }) { Icon(Icons.Default.ContentCopy, "复制") }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, file.name); putExtra(Intent.EXTRA_TEXT, AppLogger.read(file)) }
                            context.startActivity(Intent.createChooser(send, "分享日志"))
                        }) { Icon(Icons.Default.Share, "分享") }
                    }
                    Text(
                        AppLogger.read(file),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("关闭") } }
        )
    }
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text("清空诊断日志？") },
            text = { Text("清空后无法恢复，但不会影响应用功能。") },
            dismissButton = { TextButton(onClick = { showClear = false }) { Text("取消") } },
            confirmButton = { TextButton(onClick = { AppLogger.clear(context); files = emptyList(); showClear = false }) { Text("清空") } }
        )
    }
}
