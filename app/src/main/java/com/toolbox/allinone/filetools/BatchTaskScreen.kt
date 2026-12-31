package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfWavyProgress
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.data.db.BatchTaskEntity
import com.toolbox.allinone.domain.BatchFileUseCase
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.material3.MochiMaterialTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

@Composable
fun BatchTaskScreen(navController: NavController) {
    MochiMaterialTheme(useMochiControls = true) { BatchTaskScreenContent(navController) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchTaskScreenContent(navController: NavController) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    val tasks by container.batchTasks.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val templates by container.batchTasks.templates.collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var outputTreeUri by remember { mutableStateOf("") }
    var operations by remember { mutableStateOf(listOf(BatchOperation.RENAME)) }
    var title by remember { mutableStateOf("图片批处理") }
    var message by remember { mutableStateOf<String?>(null) }
    var showIntro by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("toolbox_feature_intro", android.content.Context.MODE_PRIVATE)
        if (!prefs.getBoolean("batch_tasks", false)) showIntro = true
    }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val names = uris.map { FileTypeDetector.detect(context.contentResolver, it).name }
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                }
            }
            withContext(Dispatchers.Main) {
                selectedUris = uris
                selectedNames = names
                message = "已选择 ${uris.size} 个文件"
            }
        }
    }
    val pickOutput = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            outputTreeUri = uri.toString()
        }
    }
    val exportTemplate = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null || operations.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val json = JSONObject().apply {
                put("format", "qf-batch-template")
                put("version", 1)
                put("title", title)
                put("operations", JSONArray(operations.map { it.encode() }))
                put("createdAt", System.currentTimeMillis())
            }.toString(2)
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("无法创建模板文件") }
                .onSuccess { withContext(Dispatchers.Main) { message = "任务模板已导出" } }
                .onFailure { withContext(Dispatchers.Main) { message = "导出失败：${it.message}" } }
        }
    }
    val importTemplate = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("无法读取模板")
                val root = JSONObject(text)
                require(root.optString("format") == "qf-batch-template") { "不是清风批量任务模板" }
                val importedTitle = root.optString("title", "批量文件任务")
                val ops = root.optJSONArray("operations") ?: JSONArray()
                val parsed = buildList { for (i in 0 until ops.length()) add(BatchOperation.decode(ops.getString(i))) }
                importedTitle to parsed.ifEmpty { listOf(BatchOperation.RENAME) }
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { (newTitle, newOps) -> title = newTitle; operations = newOps; message = "模板已加载" }
                    .onFailure { message = "导入失败：${it.message}" }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text("批量文件工作台", fontWeight = FontWeight.Bold); Text("本地队列 · 可恢复执行", style = MaterialTheme.typography.labelSmall) } },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { importTemplate.launch(arrayOf("application/json", "text/json", "text/plain")) }) { Icon(Icons.Default.FileDownload, "导入模板") }
                    IconButton(onClick = { exportTemplate.launch("qingfeng-batch-template.qftask.json") }) { Icon(Icons.Default.FileUpload, "导出模板") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("新建批量任务", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        MochiTextField(title, { title = it }, Modifier.fillMaxWidth(), placeholder = "任务名称", singleLine = true)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { pickFiles.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.AttachFile, null); Spacer(Modifier.width(6.dp)); Text("选择文件") }
                            OutlinedButton(onClick = { pickOutput.launch(null) }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Folder, null); Spacer(Modifier.width(6.dp)); Text("输出目录") }
                        }
                        Text(
                            if (selectedNames.isEmpty()) "尚未选择文件" else "已选择 ${selectedNames.size} 个文件：${selectedNames.take(3).joinToString("、")}${if (selectedNames.size > 3) "…" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(if (outputTreeUri.isBlank()) "请选择一个有写权限的输出目录" else "输出目录已设置", style = MaterialTheme.typography.labelSmall, color = if (outputTreeUri.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item {
                Text("任务链", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "点击卡片启用或停用步骤，序号就是执行顺序；用右侧箭头调整先后。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BatchOperation.values().forEach { operation ->
                        val index = operations.indexOf(operation)
                        val enabled = index >= 0
                        val accent = MaterialTheme.colorScheme.primary
                        Surface(
                            onClick = {
                                operations = if (enabled) {
                                    operations.filterNot { it == operation }.ifEmpty { listOf(BatchOperation.RENAME) }
                                } else {
                                    operations + operation
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (enabled) accent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (enabled) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (enabled) accent else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                        if (enabled) {
                                            Text(
                                                "${index + 1}",
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.Add,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(operation.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        operation.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (enabled) {
                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                operations = operations.toMutableList().apply { add(index - 1, removeAt(index)) }
                                            }
                                        },
                                        modifier = Modifier.size(44.dp),
                                        enabled = index > 0
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上移", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (index < operations.lastIndex) {
                                                operations = operations.toMutableList().apply { add(index + 1, removeAt(index)) }
                                            }
                                        },
                                        modifier = Modifier.size(44.dp),
                                        enabled = index < operations.lastIndex
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下移", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                runCatching { BatchFileUseCase(context, container.batchTasks).saveTemplate(title.ifBlank { "批量模板" }, selectedUris.map(Uri::toString), selectedNames, operations, outputTreeUri) }
                                    .onSuccess { message = "本地模板已保存" }.onFailure { message = it.message }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = operations.isNotEmpty()
                    ) { Icon(Icons.Default.BookmarkAdd, null); Spacer(Modifier.width(6.dp)); Text("保存模板") }
                    Button(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    BatchFileUseCase(context, container.batchTasks).createTask(title, selectedUris.map(Uri::toString), selectedNames, operations, outputTreeUri)
                                }.onSuccess { message = "任务已加入后台队列" }.onFailure { message = it.message }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedUris.isNotEmpty() && outputTreeUri.isNotBlank() && operations.isNotEmpty()
                    ) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("加入队列并执行") }
                }
            }

            if (templates.isNotEmpty()) {
                item { Text("已保存模板", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(templates, key = { it.id }) { template ->
                    TemplateCard(template, onApply = { title = template.title; operations = BatchFileUseCase.decodeOperations(template.operationsJson); message = "模板已应用，请重新选择文件和输出目录" }, onDelete = { scope.launch { container.batchTasks.delete(template.id) } })
                }
            }
            item { Text("后台任务", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (tasks.isEmpty()) {
                item { Text("暂无任务", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(tasks, key = { it.id }) { task ->
                    BatchTaskCard(
                        task,
                        onPause = { scope.launch { BatchFileUseCase(context, container.batchTasks).pauseWork(context, task.id) } },
                        onResume = { BatchFileUseCase(context, container.batchTasks).enqueueWork(context, task.id) },
                        onDelete = { BatchFileUseCase(context, container.batchTasks).cancelWork(context, task.id); scope.launch { container.batchTasks.delete(task.id) } }
                    )
                }
            }
        }
    }

    if (showIntro) {
        AlertDialog(
            onDismissRequest = { showIntro = false },
            icon = { Icon(Icons.Default.AutoAwesome, null) },
            title = { Text("批量文件工作台") },
            text = { Text("一次选择多个文件，按顺序执行重命名、转换、压缩、水印或文本提取。任务会持久化到本地并交给 WorkManager 执行。") },
            confirmButton = { TextButton(onClick = { context.getSharedPreferences("toolbox_feature_intro", 0).edit().putBoolean("batch_tasks", true).apply(); showIntro = false }) { Text("开始使用") } }
        )
    }

    message?.let { msg -> AlertDialog(onDismissRequest = { message = null }, title = { Text("批量任务") }, text = { Text(msg) }, confirmButton = { TextButton(onClick = { message = null }) { Text("知道了") } }) }
}

@Composable
private fun TemplateCard(template: BatchTaskEntity, onApply: () -> Unit, onDelete: () -> Unit) {
    MochiListCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(template.title, fontWeight = FontWeight.SemiBold); Text(BatchFileUseCase.decodeOperations(template.operationsJson).joinToString(" → ") { it.title }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            TextButton(onClick = onApply) { Text("应用") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "删除") }
        }
    }
}

@Composable
private fun BatchTaskCard(
    task: BatchTaskEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val statusText = when (task.status) {
        "QUEUED" -> "排队中"
        "RUNNING" -> "处理中"
        "PAUSED" -> "已暂停"
        "SUCCEEDED" -> "已完成"
        "FAILED" -> "失败"
        else -> task.status
    }
    MochiListCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(task.title, fontWeight = FontWeight.SemiBold)
                    Text(statusText, color = if (task.status == "FAILED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
                when (task.status) {
                    "RUNNING" -> IconButton(onClick = onPause) { Icon(Icons.Default.PauseCircleOutline, "暂停任务") }
                    "PAUSED" -> IconButton(onClick = onResume) { Icon(Icons.Default.PlayCircleOutline, "继续任务") }
                }
                IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "删除任务") }
            }
            QfWavyProgress(progress = { com.toolbox.allinone.ui.animation.safeProgress(task.progress / 100f) }, modifier = Modifier.fillMaxWidth().height(16.dp))
            Text("${task.progress}% · ${task.currentIndex}/${task.totalCount} · ${task.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(task.createdAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
