package com.toolbox.allinone.media.audio

import com.toolbox.allinone.ui.theme.QfSurface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import ui.feice.mochi.basic.MochiChip


@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AudioToolkitScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<AudioToolkitEngine.PreparedAudio>>(emptyList()) }
    var operationName by rememberSaveable { mutableStateOf(AudioToolkitEngine.Operation.CONVERT.name) }
    val operation = runCatching { AudioToolkitEngine.Operation.valueOf(operationName) }
        .getOrDefault(AudioToolkitEngine.Operation.CONVERT)
    var formatName by rememberSaveable { mutableStateOf(AudioToolkitEngine.AudioFormat.MP3.name) }
    val format = runCatching { AudioToolkitEngine.AudioFormat.valueOf(formatName) }
        .getOrDefault(AudioToolkitEngine.AudioFormat.MP3)
    var bitrateName by rememberSaveable { mutableStateOf(AudioToolkitEngine.Bitrate.K192.name) }
    val bitrate = runCatching { AudioToolkitEngine.Bitrate.valueOf(bitrateName) }
        .getOrDefault(AudioToolkitEngine.Bitrate.K192)
    var sampleRateIndex by rememberSaveable { mutableIntStateOf(0) }
    val sampleRate = AudioToolkitEngine.sampleRates[sampleRateIndex.coerceIn(AudioToolkitEngine.sampleRates.indices)]
    var speedName by rememberSaveable { mutableStateOf(AudioToolkitEngine.Speed.DOUBLE.name) }
    val speed = runCatching { AudioToolkitEngine.Speed.valueOf(speedName) }
        .getOrDefault(AudioToolkitEngine.Speed.DOUBLE)
    var startFraction by rememberSaveable { mutableFloatStateOf(0f) }
    var endFraction by rememberSaveable { mutableFloatStateOf(1f) }
    var fadeIndex by rememberSaveable { mutableIntStateOf(1) }
    val fadeMs = AudioToolkitEngine.fadeOptionsMs[fadeIndex.coerceIn(AudioToolkitEngine.fadeOptionsMs.indices)]
    var running by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var outputName by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(items) {
        startFraction = 0f
        endFraction = 1f
        outputFile?.delete()
        outputFile = null
        outputName = ""
        status = ""
        statusIsError = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty() || preparing) return@rememberLauncherForActivityResult
        val old = items
        preparing = true
        status = "正在读取音频…"
        statusIsError = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val prepared = mutableListOf<AudioToolkitEngine.PreparedAudio>()
                    val failures = mutableListOf<String>()
                    uris.take(12).forEach { uri ->
                        runCatching { AudioToolkitEngine.prepare(context, uri) }
                            .onSuccess { prepared += it }
                            .onFailure { failures += (it.message ?: "未知错误") }
                    }
                    if (prepared.isEmpty()) error(failures.firstOrNull() ?: "无法读取所选音频")
                    if (!operation.multiInput && prepared.size > 1) {
                        prepared.drop(1).forEach { AudioToolkitEngine.cleanup(it) }
                        prepared.take(1) to failures
                    } else {
                        prepared to failures
                    }
                }
            }
            preparing = false
            result.onSuccess { (prepared, failures) ->
                old.forEach { AudioToolkitEngine.cleanup(it) }
                items = prepared
                status = if (failures.isEmpty()) "已选择 ${prepared.size} 个音频"
                else "已读取 ${prepared.size} 个音频，${failures.size} 个失败：${failures.first()}"
                statusIsError = failures.isNotEmpty()
            }.onFailure {
                status = "读取失败：${it.message ?: "未知错误"}"
                statusIsError = true
            }
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val source = outputFile
        if (uri == null || source == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { target ->
                        source.inputStream().use { input -> input.copyTo(target) }
                    } ?: error("无法打开目标文件")
                }
            }
            result.onSuccess {
                status = "已保存：$outputName"
                statusIsError = false
            }.onFailure {
                status = "保存失败：${it.message.orEmpty()}"
                statusIsError = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { job?.cancel() }
    }

    val activeInputs = if (operation.multiInput) items else items.take(1)
    val firstInput = activeInputs.firstOrNull()
    val durationMs = firstInput?.durationMs?.coerceAtLeast(1L) ?: 1L

    fun startProcessing() {
        if (running || preparing || activeInputs.isEmpty()) return
        if (operation.multiInput && activeInputs.size < 2) {
            status = if (operation == AudioToolkitEngine.Operation.MIX) "混音至少需要选择两个音频文件" else "合并至少需要选择两个音频文件"
            statusIsError = true
            return
        }
        if (operation == AudioToolkitEngine.Operation.TRIM && (firstInput?.durationMs ?: 0L) <= 0L) {
            status = "无法读取音频时长，不能精确裁剪；请换用格式转换或压缩"
            statusIsError = true
            return
        }
        val startMs = (durationMs * startFraction).toLong()
        val endMs = (durationMs * endFraction).toLong().coerceAtLeast(startMs + 500L).coerceAtMost(durationMs)
        val request = AudioToolkitEngine.Request(
            operation = operation,
            format = format,
            bitrateKbps = bitrate.kbps,
            sampleRateHz = sampleRate.hz,
            startMs = startMs,
            endMs = endMs,
            speedFactor = speed.factor,
            fadeMs = fadeMs,
            totalDurationMs = firstInput?.durationMs ?: 0L,
        )
        outputFile?.delete()
        outputFile = null
        outputName = request.outputFileName(firstInput?.displayName ?: "audio")
        running = true
        progress = 0f
        status = ""
        statusIsError = false
        job = scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    AudioToolkitEngine.process(activeInputs, request) { value -> progress = value }
                }
            }
            running = false
            result.onSuccess { file ->
                outputFile = file
                progress = 1f
                status = "处理完成，可以保存到文件"
                statusIsError = false
            }.onFailure { error ->
                progress = 0f
                if (error is CancellationException) {
                    status = "已取消"
                    statusIsError = false
                } else {
                    status = error.message ?: "音频处理失败"
                    statusIsError = true
                }
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("音频工具箱") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("本地音频处理", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { picker.launch(arrayOf("audio/*")) }, enabled = !preparing && !running) {
                            Text(if (items.isEmpty()) "选择音频" else if (operation.multiInput) "更换 / 追加" else "更换音频")
                        }
                    }
                    Text(
                        "格式转换、压缩、裁剪、变速、倒放、淡入淡出、合并与混音全部在本机用 FFmpeg 完成；不上传、不覆盖原文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (preparing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
                        Text("正在读取音频…", style = MaterialTheme.typography.bodySmall)
                    }
                    if (items.isEmpty()) {
                        Text("还没有选择音频", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        items.forEachIndexed { index, item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (operation.multiInput) "${index + 1}. ${item.displayName}" else item.displayName,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${formatDuration(item.durationMs)} · ${formatBytes(item.sizeBytes)}" +
                                            if (!operation.multiInput && items.size > 1) " · 当前操作只处理第 1 个文件" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (operation.multiInput && !running) {
                                    IconButton(onClick = {
                                        val removed = item
                                        items = items.filter { it !== removed }
                                        AudioToolkitEngine.cleanup(removed)
                                    }) { Icon(Icons.Default.Close, "移除 ${item.displayName}") }
                                }
                            }
                        }
                    }
                }
            }

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("处理方式", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioToolkitEngine.Operation.entries.forEach { op ->
                            MochiChip(
                                label = op.label,
                                selected = operation == op,
                                onClick = { operationName = op.name },
                            )
                        }
                    }
                    Text(operation.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (operation == AudioToolkitEngine.Operation.TRIM) {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("截取范围", fontWeight = FontWeight.Bold)
                        Text(
                            "${formatDuration((durationMs * startFraction).toLong())} → ${formatDuration((durationMs * endFraction).toLong())}（共 ${formatDuration(((endFraction - startFraction) * durationMs).toLong())}）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("开始时间", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = startFraction,
                            onValueChange = { startFraction = it.coerceIn(0f, (endFraction - 0.01f).coerceAtLeast(0f)) },
                            valueRange = 0f..1f,
                            enabled = !running,
                        )
                        Text("结束时间", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = endFraction,
                            onValueChange = { endFraction = it.coerceIn((startFraction + 0.01f).coerceAtMost(1f), 1f) },
                            valueRange = 0f..1f,
                            enabled = !running,
                        )
                    }
                }
            }

            if (operation == AudioToolkitEngine.Operation.SPEED) {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("变速倍率", fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioToolkitEngine.Speed.entries.forEach { option ->
                                MochiChip(
                                    label = option.label,
                                    selected = speed == option,
                                    onClick = { speedName = option.name },
                                )
                            }
                        }
                        Text("使用 atempo 滤镜，只改变速度不改变音调；0.5x–2.0x 无需额外滤镜链。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (operation == AudioToolkitEngine.Operation.FADE) {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("淡入淡出时长", fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioToolkitEngine.fadeOptionsMs.forEachIndexed { index, ms ->
                                MochiChip(
                                    label = "${ms / 1000} 秒",
                                    selected = fadeIndex == index,
                                    onClick = { fadeIndex = index },
                                )
                            }
                        }
                        Text("开头淡入、结尾淡出使用相同时长；音频短于两倍时长时自动缩短为总时长的一半。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("输出格式", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioToolkitEngine.AudioFormat.entries.forEach { option ->
                            MochiChip(
                                label = option.label,
                                selected = format == option,
                                onClick = { formatName = option.name },
                            )
                        }
                    }
                    if (format.lossless) {
                        Text("${format.label} 为无损格式，忽略码率选项。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("码率", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioToolkitEngine.Bitrate.entries.forEach { option ->
                                MochiChip(
                                    label = option.label,
                                    selected = bitrate == option,
                                    onClick = { bitrateName = option.name },
                                )
                            }
                        }
                    }
                    Text("采样率", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioToolkitEngine.sampleRates.forEachIndexed { index, option ->
                            MochiChip(
                                label = option.label,
                                selected = sampleRateIndex == index,
                                onClick = { sampleRateIndex = index },
                            )
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { startProcessing() },
                    enabled = !running && !preparing && activeInputs.isNotEmpty() &&
                        (!operation.multiInput || activeInputs.size >= 2),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.GraphicEq, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (running) "处理中…" else "开始处理")
                }
                if (running) {
                    OutlinedButton(onClick = { job?.cancel() }) { Text("取消") }
                }
            }
            if (running || progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                )
            }
            if (status.isNotBlank()) {
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            outputFile?.let { file ->
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("处理完成", fontWeight = FontWeight.Bold)
                                Text("$outputName · ${formatBytes(file.length())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Button(onClick = { exporter.launch(outputName) }, modifier = Modifier.fillMaxWidth()) {
                            Text("保存到文件")
                        }
                    }
                }
            }

            Text(
                "说明：在线音乐平台的加密格式（如 .ncm / .kgm / .qmc）不能靠普通转码解开；请仅处理你有权使用的本地音频。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) "${minutes}分${seconds.toString().padStart(2, '0')}秒" else "${seconds}秒"
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
