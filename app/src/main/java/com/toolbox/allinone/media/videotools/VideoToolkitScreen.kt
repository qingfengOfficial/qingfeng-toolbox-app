package com.toolbox.allinone.media.videotools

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeOff
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VideoToolkitScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var prepared by remember { mutableStateOf<VideoToolkitEngine.PreparedVideo?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var operationName by rememberSaveable { mutableStateOf(VideoToolkitEngine.Operation.COMPRESS.name) }
    val operation = runCatching { VideoToolkitEngine.Operation.valueOf(operationName) }
        .getOrDefault(VideoToolkitEngine.Operation.COMPRESS)
    var presetName by rememberSaveable { mutableStateOf(VideoToolkitEngine.CompressPreset.STANDARD.name) }
    val compressPreset = runCatching { VideoToolkitEngine.CompressPreset.valueOf(presetName) }
        .getOrDefault(VideoToolkitEngine.CompressPreset.STANDARD)
    var codecName by rememberSaveable { mutableStateOf(VideoToolkitEngine.CodecFamily.H264.name) }
    val codec = runCatching { VideoToolkitEngine.CodecFamily.valueOf(codecName) }
        .getOrDefault(VideoToolkitEngine.CodecFamily.H264)
    var resolutionName by rememberSaveable { mutableStateOf(compressPreset.resolution.name) }
    val resolution = runCatching { VideoToolkitEngine.Resolution.valueOf(resolutionName) }
        .getOrDefault(compressPreset.resolution)
    var frameRateName by rememberSaveable { mutableStateOf(VideoToolkitEngine.FrameRateOption.SOURCE.name) }
    val frameRate = runCatching { VideoToolkitEngine.FrameRateOption.valueOf(frameRateName) }
        .getOrDefault(VideoToolkitEngine.FrameRateOption.SOURCE)
    var audioModeName by rememberSaveable { mutableStateOf(VideoToolkitEngine.AudioMode.COMPRESS.name) }
    val audioMode = runCatching { VideoToolkitEngine.AudioMode.valueOf(audioModeName) }
        .getOrDefault(VideoToolkitEngine.AudioMode.COMPRESS)
    var rateModeName by rememberSaveable { mutableStateOf(VideoToolkitEngine.RateMode.QUALITY.name) }
    val rateMode = runCatching { VideoToolkitEngine.RateMode.valueOf(rateModeName) }
        .getOrDefault(VideoToolkitEngine.RateMode.QUALITY)
    var encodeSpeedName by rememberSaveable { mutableStateOf(VideoToolkitEngine.EncodeSpeed.BALANCED.name) }
    val encodeSpeed = runCatching { VideoToolkitEngine.EncodeSpeed.valueOf(encodeSpeedName) }
        .getOrDefault(VideoToolkitEngine.EncodeSpeed.BALANCED)
    var quality by rememberSaveable { mutableFloatStateOf(compressPreset.quality.toFloat()) }
    var videoBitrate by rememberSaveable { mutableFloatStateOf(4000f) }
    var targetSize by rememberSaveable { mutableFloatStateOf(20f) }
    var audioBitrate by rememberSaveable { mutableFloatStateOf(128f) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var speedName by rememberSaveable { mutableStateOf(VideoToolkitEngine.Speed.DOUBLE.name) }
    val speed = runCatching { VideoToolkitEngine.Speed.valueOf(speedName) }
        .getOrDefault(VideoToolkitEngine.Speed.DOUBLE)
    var rotationName by rememberSaveable { mutableStateOf(VideoToolkitEngine.Rotation.R90.name) }
    val rotation = runCatching { VideoToolkitEngine.Rotation.valueOf(rotationName) }
        .getOrDefault(VideoToolkitEngine.Rotation.R90)
    var extractFormatName by rememberSaveable { mutableStateOf(VideoToolkitEngine.ExtractFormat.M4A.name) }
    val extractFormat = runCatching { VideoToolkitEngine.ExtractFormat.valueOf(extractFormatName) }
        .getOrDefault(VideoToolkitEngine.ExtractFormat.M4A)
    var extractBitrate by rememberSaveable { mutableFloatStateOf(192f) }
    var extractSampleRate by rememberSaveable { mutableIntStateOf(0) }
    var extractChannels by rememberSaveable { mutableIntStateOf(0) }
    var normalizeLoudness by rememberSaveable { mutableStateOf(false) }
    val extractSettings = VideoToolkitEngine.ExtractSettings(
        format = extractFormat,
        bitrateKbps = extractBitrate.roundToInt(),
        sampleRate = extractSampleRate.takeIf { it > 0 },
        channels = extractChannels.takeIf { it > 0 },
        normalizeLoudness = normalizeLoudness,
    )
    val compressSettings = VideoToolkitEngine.CompressSettings(
        preset = compressPreset,
        codec = codec,
        resolution = resolution,
        frameRate = frameRate,
        audio = audioMode,
        audioBitrateKbps = audioBitrate.roundToInt(),
        rateMode = rateMode,
        quality = quality.roundToInt(),
        videoBitrateKbps = videoBitrate.roundToInt(),
        targetSizeMb = targetSize,
        speed = encodeSpeed,
    )

    var startFraction by rememberSaveable { mutableFloatStateOf(0f) }
    var endFraction by rememberSaveable { mutableFloatStateOf(1f) }
    var frameFraction by rememberSaveable { mutableFloatStateOf(0f) }

    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var outputName by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || preparing) return@rememberLauncherForActivityResult
        preparing = true
        status = ""
        statusIsError = false
        outputFile = null
        outputName = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { VideoToolkitEngine.prepare(context, uri) }
            }
            preparing = false
            result.onSuccess { video ->
                VideoToolkitEngine.deletePrepared(prepared)
                prepared = video
                startFraction = 0f
                endFraction = 1f
                frameFraction = 0f
                status = "已读取：${video.displayName}"
                statusIsError = false
            }.onFailure {
                statusIsError = true
                status = "读取视频失败：${it.message.orEmpty()}"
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
                statusIsError = false
                status = "已保存：$outputName"
            }.onFailure {
                statusIsError = true
                status = "保存失败：${it.message.orEmpty()}"
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { job?.cancel() }
    }

    LaunchedEffect(prepared) {
        if (prepared == null) {
            startFraction = 0f
            endFraction = 1f
            frameFraction = 0f
        }
    }

    fun startProcessing() {
        val input = prepared ?: return
        if (running || preparing) return
        val duration = input.metadata.durationMs.coerceAtLeast(1L)
        val startMs = (duration * startFraction).toLong()
        val endMs = (duration * endFraction).toLong()
        val request = VideoToolkitEngine.Request(
            operation = operation,
            compress = compressSettings,
            extract = extractSettings,
            startMs = startMs.coerceAtMost(endMs - 100L).coerceAtLeast(0L),
            endMs = endMs.coerceAtLeast(startMs + 100L).coerceAtMost(duration),
            speed = speed,
            frameMs = (duration * frameFraction).toLong(),
            rotation = rotation,
        )
        outputFile?.delete()
        outputFile = null
        outputName = request.outputFileName(audioCodec = input.metadata.audioCodec)
        running = true
        progress = 0f
        status = ""
        statusIsError = false
        job = scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    VideoToolkitEngine.process(input, request) { value ->
                        progress = value
                    }
                }
            }
            running = false
            result.onSuccess { file ->
                outputFile = file
                progress = 1f
                statusIsError = false
                status = "处理完成，可以保存到文件"
            }.onFailure { error ->
                progress = 0f
                if (error is CancellationException) {
                    statusIsError = false
                    status = "已取消"
                } else {
                    statusIsError = true
                    status = error.message ?: "视频处理失败"
                }
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("视频处理") },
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
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Movie, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("本地视频处理", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { picker.launch(arrayOf("video/*")) }, enabled = !preparing && !running) {
                            Text(if (prepared == null) "选择视频" else "更换视频")
                        }
                    }
                    Text(
                        "压缩、裁剪、变速、抽帧、提取音频、静音、旋转、GIF 全部在本机完成；不解析网址、不上传文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (preparing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("正在读取视频…", style = MaterialTheme.typography.bodySmall)
                    }
                    prepared?.let { video ->
                        Text(video.displayName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${formatDuration(video.metadata.durationMs)} · ${video.metadata.width}×${video.metadata.height} · ${formatBytes(video.file.length())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!video.metadata.hasAudio) {
                            Text("检测到没有音轨；变速时会自动跳过音频滤镜。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }

            if (prepared == null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Movie, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("先选择一个本地视频", fontWeight = FontWeight.Bold)
                        Text("从文件管理器或相册导入，处理后用系统文件选择器保存。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                return@Column
            }
            val video = prepared ?: return@Column

            Text("选择操作", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoToolkitEngine.Operation.entries.forEach { item ->
                    FilterChip(
                        selected = operation == item,
                        onClick = {
                            operationName = item.name
                            status = ""
                            statusIsError = false
                        },
                        label = { Text(item.label) },
                        leadingIcon = { Icon(iconFor(item), null, modifier = Modifier.width(17.dp).height(17.dp)) },
                    )
                }
            }
            Text(operation.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    when (operation) {
                        VideoToolkitEngine.Operation.COMPRESS -> {
                            val planPreview = remember(video, compressSettings) {
                                runCatching { VideoToolkitEngine.previewPlan(video, compressSettings) }.getOrNull()
                            }
                            Text("压缩预设", fontWeight = FontWeight.SemiBold)
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                VideoToolkitEngine.CompressPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = compressPreset == preset,
                                        onClick = {
                                            presetName = preset.name
                                            resolutionName = preset.resolution.name
                                            quality = preset.quality.toFloat()
                                        },
                                        label = { Text(preset.label) },
                                    )
                                }
                            }
                            Text(
                                "轻度保留原始分辨率；标准/强力/极限按短边缩到 1080P/720P/480P，并同步调整 CRF。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            planPreview?.let { plan ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("计划摘要", fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${plan.codec.label} · ${plan.width}×${plan.height} · ${plan.fps.roundToInt()} fps",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Text(
                                            "${plan.encoder} · ${if (plan.twoPass) "两遍编码" else "单遍编码"} · 预计 ${formatBytes(plan.estimatedBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        val rateText = when {
                                            plan.crf != null -> "质量 ${plan.quality} → CRF ${plan.crf}"
                                            plan.rateMode == VideoToolkitEngine.RateMode.TARGET_SIZE -> "目标 ${plan.videoBitrateKbps} kbps"
                                            else -> "视频 ${plan.videoBitrateKbps} kbps"
                                        }
                                        val audioText = when {
                                            plan.copyAudio -> "音频复制"
                                            plan.audioEncoder != null -> "音频 ${plan.audioEncoder} ${plan.audioBitrateKbps}k"
                                            else -> "无音频"
                                        }
                                        Text(
                                            "$rateText · $audioText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("压缩参数", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = { advanced = !advanced }) {
                                    Text(if (advanced) "收起高级设置" else "高级设置")
                                }
                            }

                            if (advanced) {
                                Text("编码器", fontWeight = FontWeight.Medium)
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    VideoToolkitEngine.CodecFamily.entries.forEach { item ->
                                        FilterChip(
                                            selected = codec == item,
                                            onClick = { codecName = item.name },
                                            label = { Text(item.label) },
                                        )
                                    }
                                }
                                Text(
                                    "H.264 兼容性最好；H.265 体积更小但更慢；VP9 输出 WebM。运行时优先使用软件编码器，缺少时回退硬件编码器。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Text("分辨率（按短边）", fontWeight = FontWeight.Medium)
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    VideoToolkitEngine.Resolution.entries.forEach { item ->
                                        FilterChip(
                                            selected = resolution == item,
                                            onClick = { resolutionName = item.name },
                                            label = { Text(item.label) },
                                        )
                                    }
                                }

                                Text("帧率", fontWeight = FontWeight.Medium)
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    VideoToolkitEngine.FrameRateOption.entries.forEach { item ->
                                        FilterChip(
                                            selected = frameRate == item,
                                            onClick = { frameRateName = item.name },
                                            label = { Text(item.label) },
                                        )
                                    }
                                }

                                Text("码率模式", fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VideoToolkitEngine.RateMode.entries.forEach { item ->
                                        FilterChip(
                                            selected = rateMode == item,
                                            onClick = { rateModeName = item.name },
                                            label = { Text(item.label) },
                                        )
                                    }
                                }

                                when (rateMode) {
                                    VideoToolkitEngine.RateMode.QUALITY -> {
                                        Text("质量 ${quality.roundToInt()}（越低体积越小；软件编码器会换算成 CRF）", style = MaterialTheme.typography.bodySmall)
                                        Slider(
                                            value = quality,
                                            onValueChange = { quality = it.coerceIn(0f, 100f) },
                                            valueRange = 0f..100f,
                                        )
                                    }
                                    VideoToolkitEngine.RateMode.BITRATE -> {
                                        Text("视频码率 ${videoBitrate.roundToInt()} kbps", style = MaterialTheme.typography.bodySmall)
                                        Slider(
                                            value = videoBitrate,
                                            onValueChange = { videoBitrate = it.coerceIn(200f, 40000f) },
                                            valueRange = 200f..12000f,
                                        )
                                    }
                                    VideoToolkitEngine.RateMode.TARGET_SIZE -> {
                                        Text("目标大小 ${targetSize.roundToInt()} MB（软件编码器自动两遍编码）", style = MaterialTheme.typography.bodySmall)
                                        Slider(
                                            value = targetSize,
                                            onValueChange = { targetSize = it.coerceIn(5f, 200f) },
                                            valueRange = 5f..200f,
                                        )
                                    }
                                }

                                Text("音频", fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VideoToolkitEngine.AudioMode.entries.forEach { item ->
                                        FilterChip(
                                            selected = audioMode == item,
                                            onClick = { audioModeName = item.name },
                                            label = { Text(item.label) },
                                        )
                                    }
                                }
                                if (audioMode == VideoToolkitEngine.AudioMode.COMPRESS) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf(64, 96, 128, 192, 256).forEach { value ->
                                            FilterChip(
                                                selected = audioBitrate.roundToInt() == value,
                                                onClick = { audioBitrate = value.toFloat() },
                                                label = { Text("${value}k") },
                                            )
                                        }
                                    }
                                }

                                Text("编码速度", fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VideoToolkitEngine.EncodeSpeed.entries.forEach { item ->
                                        FilterChip(
                                            selected = encodeSpeed == item,
                                            onClick = { encodeSpeedName = item.name },
                                            label = { Text(item.label) },
                                        )
                                    }
                                }
                            }
                        }
                        VideoToolkitEngine.Operation.TRIM -> {
                            Text("截取范围", fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = startFraction,
                                onValueChange = { startFraction = it.coerceIn(0f, (endFraction - 0.01f).coerceAtLeast(0f)) },
                                valueRange = 0f..1f,
                            )
                            Slider(
                                value = endFraction,
                                onValueChange = { endFraction = it.coerceIn((startFraction + 0.01f).coerceAtMost(1f), 1f) },
                                valueRange = 0f..1f,
                            )
                            Text(
                                "开始 ${formatDuration((video.metadata.durationMs * startFraction).toLong())} · 结束 ${formatDuration((video.metadata.durationMs * endFraction).toLong())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        VideoToolkitEngine.Operation.SPEED -> {
                            Text("播放速度", fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VideoToolkitEngine.Speed.entries.forEach { item ->
                                    FilterChip(
                                        selected = speed == item,
                                        onClick = { speedName = item.name },
                                        label = { Text(item.label) },
                                    )
                                }
                            }
                            Text("视频和音频同步变速，音调保持不变。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        VideoToolkitEngine.Operation.FRAME -> {
                            Text("抽帧时间点", fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = frameFraction,
                                onValueChange = { frameFraction = it.coerceIn(0f, 1f) },
                                valueRange = 0f..1f,
                            )
                            Text(
                                formatDuration((video.metadata.durationMs * frameFraction).toLong()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        VideoToolkitEngine.Operation.AUDIO -> {
                            Text("提取音频", fontWeight = FontWeight.SemiBold)
                            if (!video.metadata.hasAudio) {
                                Text(
                                    "这个视频没有音轨，无法提取。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else {
                                Text(
                                    "源音频：${video.metadata.audioCodec.ifBlank { "未知" }} · ${video.metadata.audioBitrateKbps} kbps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text("提取片段", fontWeight = FontWeight.Medium)
                            Slider(
                                value = startFraction,
                                onValueChange = { startFraction = it.coerceIn(0f, (endFraction - 0.01f).coerceAtLeast(0f)) },
                                valueRange = 0f..1f,
                            )
                            Slider(
                                value = endFraction,
                                onValueChange = { endFraction = it.coerceIn((startFraction + 0.01f).coerceAtMost(1f), 1f) },
                                valueRange = 0f..1f,
                            )
                            Text(
                                "开始 ${formatDuration((video.metadata.durationMs * startFraction).toLong())} · 结束 ${formatDuration((video.metadata.durationMs * endFraction).toLong())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("输出格式", fontWeight = FontWeight.Medium)
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                VideoToolkitEngine.ExtractFormat.entries.forEach { item ->
                                    FilterChip(
                                        selected = extractFormat == item,
                                        onClick = { extractFormatName = item.name },
                                        label = { Text(item.label) },
                                    )
                                }
                            }
                            Text(
                                if (extractFormat == VideoToolkitEngine.ExtractFormat.COPY) {
                                    "原样提取不重新编码，容器按源音频编码自动选择；此模式会忽略采样率、声道和响度设置。"
                                } else {
                                    "重新编码可以统一格式、码率、采样率和声道，兼容性更稳。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (extractFormat == VideoToolkitEngine.ExtractFormat.M4A ||
                                extractFormat == VideoToolkitEngine.ExtractFormat.MP3
                            ) {
                                Text("音频码率 ${extractBitrate.roundToInt()} kbps", fontWeight = FontWeight.Medium)
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(96, 128, 192, 256, 320).forEach { value ->
                                        FilterChip(
                                            selected = extractBitrate.roundToInt() == value,
                                            onClick = { extractBitrate = value.toFloat() },
                                            label = { Text("${value}k") },
                                        )
                                    }
                                }
                            }
                            Text("采样率", fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "原始", 44100 to "44.1k", 48000 to "48k").forEach { (value, label) ->
                                    FilterChip(
                                        selected = extractSampleRate == value,
                                        onClick = { extractSampleRate = value },
                                        label = { Text(label) },
                                    )
                                }
                            }
                            Text("声道", fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "原始", 1 to "单声道", 2 to "立体声").forEach { (value, label) ->
                                    FilterChip(
                                        selected = extractChannels == value,
                                        onClick = { extractChannels = value },
                                        label = { Text(label) },
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("响度标准化", fontWeight = FontWeight.Medium)
                                    Text(
                                        "EBU R128，目标 -16 LUFS，适合人声和播客。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = normalizeLoudness && extractFormat != VideoToolkitEngine.ExtractFormat.COPY,
                                    onCheckedChange = { normalizeLoudness = it },
                                    enabled = extractFormat != VideoToolkitEngine.ExtractFormat.COPY,
                                )
                            }
                        }
                        VideoToolkitEngine.Operation.MUTE -> {
                            Text("移除音轨", fontWeight = FontWeight.SemiBold)
                            Text("视频画面直接复制，不重新编码；若源视频编码不适合 MP4，FFmpeg 会报错。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        VideoToolkitEngine.Operation.ROTATE -> {
                            Text("旋转方向", fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VideoToolkitEngine.Rotation.entries.forEach { item ->
                                    FilterChip(
                                        selected = rotation == item,
                                        onClick = { rotationName = item.name },
                                        label = { Text(item.label) },
                                    )
                                }
                            }
                        }
                        VideoToolkitEngine.Operation.GIF -> {
                            Text("GIF 参数", fontWeight = FontWeight.SemiBold)
                            Text("10fps、宽度 480、循环播放；文件会比 MP4 大，适合短片段。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Button(
                onClick = { startProcessing() },
                enabled = !running && !preparing &&
                    (operation != VideoToolkitEngine.Operation.AUDIO || video.metadata.hasAudio),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text(if (running) "处理中…" else "开始处理")
            }

            if (running) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${(progress * 100).roundToInt()}%", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                job?.cancel()
                                job = null
                                running = false
                                status = "已取消"
                                statusIsError = false
                            }) { Text("取消") }
                        }
                    }
                }
            }

            if (status.isNotBlank()) {
                Text(
                    status,
                    color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            outputFile?.let { file ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.width(7.dp))
                            Text("处理完成", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Text(outputName, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val before = video.file.length().coerceAtLeast(1L)
                        val after = file.length()
                        val saved = ((before - after).toDouble() / before * 100.0).roundToInt()
                        Text(
                            "${formatBytes(before)} → ${formatBytes(after)} · ${if (saved >= 0) "缩小 $saved%" else "增大 ${-saved}%"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Button(onClick = { exporter.launch(outputName) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.width(18.dp).height(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("保存到文件")
                        }
                    }
                }
            }

            Text(
                "输出文件先放在应用缓存，保存到系统文件后才长期保留；卸载应用或清理缓存会删除未导出的结果。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

private fun iconFor(operation: VideoToolkitEngine.Operation) = when (operation) {
    VideoToolkitEngine.Operation.COMPRESS -> Icons.Default.Movie
    VideoToolkitEngine.Operation.TRIM -> Icons.Default.ContentCut
    VideoToolkitEngine.Operation.SPEED -> Icons.Default.Speed
    VideoToolkitEngine.Operation.FRAME -> Icons.Default.Image
    VideoToolkitEngine.Operation.AUDIO -> Icons.Default.MusicNote
    VideoToolkitEngine.Operation.MUTE -> Icons.Default.VolumeOff
    VideoToolkitEngine.Operation.ROTATE -> Icons.Default.RotateRight
    VideoToolkitEngine.Operation.GIF -> Icons.Default.Image
}

private fun formatDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}
