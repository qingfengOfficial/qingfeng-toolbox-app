package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.Manifest
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.util.Size
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.DecodeHintType
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.LuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QRCodeScreen(navController: NavController) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("二维码") },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("生成") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("扫描") })
            }
            if (tab == 0) QRGeneratorTab(context) else QRScannerTab(context)
        }
    }
}

@Composable
private fun QRGeneratorTab(context: android.content.Context) {
    var mode by remember { mutableIntStateOf(0) }
    val modes = listOf("文本", "网址", "WiFi", "名片")
    var text by remember { mutableStateOf("") }
    var ssid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var encryption by remember { mutableStateOf("WPA") }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf("") }
    var contactOrg by remember { mutableStateOf("") }
    var size by remember { mutableIntStateOf(720) }
    var margin by remember { mutableIntStateOf(4) }
    var darkColor by remember { mutableIntStateOf(android.graphics.Color.BLACK) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrError by remember { mutableStateOf<String?>(null) }
    var qrVerified by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    val scope = rememberCoroutineScope()

    val content = remember(
        mode, text, ssid, wifiPassword, encryption,
        contactName, contactPhone, contactEmail, contactOrg
    ) {
        when (mode) {
            1 -> {
                val trimmed = text.trim()
                if (trimmed.isNotBlank() && !trimmed.contains("://")) "https://$trimmed" else trimmed
            }
            2 -> buildString {
                append("WIFI:T:").append(encryption).append(";S:").append(escapeQrField(ssid))
                append(";P:").append(escapeQrField(wifiPassword)).append(";;")
            }
            3 -> buildString {
                appendLine("BEGIN:VCARD")
                appendLine("VERSION:3.0")
                appendLine("FN:${escapeQrField(contactName)}")
                if (contactOrg.isNotBlank()) appendLine("ORG:${escapeQrField(contactOrg)}")
                if (contactPhone.isNotBlank()) appendLine("TEL;TYPE=CELL:${escapeQrField(contactPhone)}")
                if (contactEmail.isNotBlank()) appendLine("EMAIL:${escapeQrField(contactEmail)}")
                append("END:VCARD")
            }
            else -> text.trim()
        }
    }

    fun resetImage() {
        qrBitmap?.recycle()
        qrBitmap = null
        qrVerified = false
        qrError = null
    }

    LaunchedEffect(content, size, margin, darkColor) {
        if (qrBitmap != null) resetImage()
    }

    fun copyContent() {
        if (content.isBlank()) return
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("二维码内容", content))
        Toast.makeText(context, "内容已复制", Toast.LENGTH_SHORT).show()
    }

    fun saveBitmap(bitmap: Bitmap) {
        var savedUri: android.net.Uri? = null
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "qingfeng_qr_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/清风工具箱")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建图片条目")
            savedUri = uri
            val wrote = context.contentResolver.openOutputStream(uri)?.use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG 编码失败" }
                true
            } ?: false
            check(wrote) { "无法写入图片" }
            if (Build.VERSION.SDK_INT >= 29) {
                val publish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, publish, null, null)
            }
            Toast.makeText(context, "二维码已保存到图片/清风工具箱", Toast.LENGTH_SHORT).show()
        }.onFailure { error ->
            savedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            Toast.makeText(context, "保存失败：${error.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()).imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            modes.forEachIndexed { index, label ->
                FilterChip(
                    selected = mode == index,
                    onClick = { mode = index; resetImage() },
                    label = { Text(label) },
                    leadingIcon = {
                        Icon(
                            when (index) {
                                1 -> Icons.Default.Link
                                2 -> Icons.Default.Wifi
                                3 -> Icons.Default.Person
                                else -> Icons.Default.TextFields
                            },
                            null,
                            Modifier.size(15.dp)
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (mode) {
            2 -> {
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text("WiFi 名称 SSID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = wifiPassword,
                    onValueChange = { wifiPassword = it },
                    label = { Text("WiFi 密码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("WPA" to "WPA/WPA2", "WEP" to "WEP", "nopass" to "无密码").forEach { (value, label) ->
                        FilterChip(
                            selected = encryption == value,
                            onClick = { encryption = value },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("扫码后手机会提示连接该 WiFi；密码会直接写进二维码，请勿随意分享。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            3 -> {
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text("姓名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("手机") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = contactOrg,
                        onValueChange = { contactOrg = it },
                        label = { Text("公司/组织") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = contactEmail,
                    onValueChange = { contactEmail = it },
                    label = { Text("邮箱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("生成标准 vCard 名片，扫码后可保存到通讯录。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(if (mode == 1) "网址" else "文本内容") },
                    placeholder = { Text(if (mode == 1) "example.com" else "输入要编码的内容") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5,
                    supportingText = {
                        Text(
                            if (mode == 1) "不带协议时会自动补全 https://"
                            else "支持 UTF-8 文本；内容过长会提示无法生成"
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("编码内容预览", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${content.length} 字符", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    content.ifBlank { "填写内容后在这里预览" },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 4,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                if (content.isNotBlank()) {
                    TextButton(onClick = { copyContent() }, contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Default.ContentCopy, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("复制编码内容")
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("尺寸", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(512, 720, 1024).forEach { option ->
                FilterChip(
                    selected = size == option,
                    onClick = { size = option; resetImage() },
                    label = { Text("${option}px") }
                )
            }
        }
        Text("留白", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(1, 2, 4).forEach { option ->
                FilterChip(
                    selected = margin == option,
                    onClick = { margin = option; resetImage() },
                    label = { Text("$option 格") }
                )
            }
        }
        Text("前景色", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(
                "墨黑" to android.graphics.Color.BLACK,
                "深蓝" to android.graphics.Color.rgb(21, 48, 92),
                "墨绿" to android.graphics.Color.rgb(18, 72, 55),
                "酒红" to android.graphics.Color.rgb(110, 28, 42)
            ).forEach { (label, color) ->
                FilterChip(
                    selected = darkColor == color,
                    onClick = { darkColor = color; resetImage() },
                    label = { Text(label) },
                    leadingIcon = {
                        Surface(
                            modifier = Modifier.size(13.dp),
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = androidx.compose.ui.graphics.Color(color)
                        ) {}
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (content.isBlank()) {
                    qrError = "请先填写要编码的内容"
                    return@Button
                }
                qrError = null
                qrBitmap?.recycle()
                qrBitmap = null
                qrVerified = false
                generating = true
                scope.launch {
                    var candidate: Bitmap? = null
                    try {
                        candidate = withContext(Dispatchers.Default) {
                            generateQrBitmap(content, size, margin, darkColor)
                        }
                        val generated = candidate
                        if (generated == null) {
                            qrError = "生成失败：内容可能超过二维码容量"
                        } else {
                            val verified = withContext(Dispatchers.Default) { verifyQrBitmap(generated, content) }
                            if (!verified) {
                                generated.recycle()
                                qrError = "校验失败：生成图无法被解码，未显示为可用二维码"
                            } else {
                                qrBitmap = generated
                                candidate = null
                                qrVerified = true
                                history = (listOf(content) + history).distinct().take(6)
                            }
                        }
                    } finally {
                        candidate?.recycle()
                        generating = false
                    }
                }
            }, enabled = content.isNotBlank() && !generating) {
                if (generating) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else {
                    Icon(Icons.Default.QrCode, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("生成并校验")
                }
            }
            OutlinedButton(
                onClick = {
                    when (mode) {
                        2 -> { ssid = ""; wifiPassword = "" }
                        3 -> { contactName = ""; contactPhone = ""; contactEmail = ""; contactOrg = "" }
                        else -> text = ""
                    }
                    resetImage()
                },
                enabled = !generating
            ) { Text("清空") }
        }
        qrError?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        AnimatedVisibility(visible = qrBitmap != null, enter = fadeIn() + scaleIn()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                qrBitmap?.let { bitmap ->
                    Spacer(Modifier.height(16.dp))
                    ElevatedCard(modifier = Modifier.size(250.dp)) {
                        Image(bitmap.asImageBitmap(), "已校验二维码", Modifier.fillMaxSize().padding(14.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (qrVerified) "已通过本地解码校验 · ${content.length} 个字符 · ${bitmap.width}×${bitmap.height}" else "未验证",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (qrVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { saveBitmap(bitmap) }) {
                            Icon(Icons.Default.SaveAlt, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("保存 PNG")
                        }
                        OutlinedButton(onClick = { copyContent() }) {
                            Icon(Icons.Default.ContentCopy, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("复制内容")
                        }
                    }
                }
            }
        }
        if (history.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最近生成", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { history = emptyList() }) { Text("清空") }
            }
            history.forEach { value ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            value,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        TextButton(onClick = {
                            mode = 0
                            text = value
                            resetImage()
                        }) { Text("再用") }
                    }
                }
            }
        }
    }
}

private fun generateQrBitmap(content: String, size: Int, margin: Int, darkColor: Int): Bitmap? = runCatching {
    val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
        put(EncodeHintType.CHARACTER_SET, "UTF-8")
        put(EncodeHintType.MARGIN, margin)
    }
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
    Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            setPixel(x, y, if (matrix.get(x, y)) darkColor else android.graphics.Color.WHITE)
        }
    }
}.getOrNull()

private fun verifyQrBitmap(bitmap: Bitmap, expected: String): Boolean = runCatching {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
    val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
        put(DecodeHintType.TRY_HARDER, true)
        put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
    }
    MultiFormatReader().apply { setHints(hints) }
        .decode(BinaryBitmap(HybridBinarizer(source))).text == expected
}.getOrDefault(false)

private fun escapeQrField(value: String): String =
    value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:")

@Composable
fun QrScannerContent(onResult: (String) -> Unit) {
    QRScannerTab(LocalContext.current, onResult)
}

@Composable
private fun QRScannerTab(context: android.content.Context, onResult: ((String) -> Unit)? = null) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var permission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var result by remember { mutableStateOf("") }
    var scannerMessage by remember { mutableStateOf<String?>(null) }
    val scanLocked = remember { AtomicBoolean(false) }
    val lastAnalysisAt = remember { AtomicLong(0L) }
    val luminanceBuffer = remember { QrLuminanceBuffer() }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> permission = granted }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    var providerRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var analysisRef by remember { mutableStateOf<ImageAnalysis?>(null) }

    LaunchedEffect(Unit) {
        if (!permission) launcher.launch(Manifest.permission.CAMERA)
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            runCatching { analysisRef?.clearAnalyzer() }
            runCatching { providerRef?.unbindAll() }
            analyzerExecutor.shutdownNow()
        }
    }

    if (!permission) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.CameraAlt,
                null,
                Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Text("扫描二维码需要相机权限")
            Spacer(Modifier.height(8.dp))
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                Text("授权")
            }
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).also { previewView ->
                    val future = runCatching {
                        ProcessCameraProvider.getInstance(ctx)
                    }.getOrElse {
                        scannerMessage = "相机初始化失败：${it.message ?: "未知错误"}"
                        return@also
                    }

                    future.addListener({
                        runCatching {
                            val provider = future.get()
                            providerRef = provider

                            val preview = Preview.Builder()
                                .build()
                                .also { it.setSurfaceProvider(previewView.surfaceProvider) }

                            val analysis = ImageAnalysis.Builder()
                                // Bound the amount of pixel work on mid-range devices.
                                .setTargetResolution(Size(1280, 720))
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            analysisRef = analysis

                            analysis.setAnalyzer(analyzerExecutor) { image ->
                                if (scanLocked.get()) { image.close(); return@setAnalyzer }
                                val now = SystemClock.elapsedRealtime()
                                val previous = lastAnalysisAt.get()
                                if (now - previous < QR_SCAN_INTERVAL_MS) {
                                    image.close()
                                    return@setAnalyzer
                                }
                                lastAnalysisAt.set(now)
                                try {
                                    val plane = image.planes.firstOrNull()
                                    if (plane != null) {
                                        val crop = image.cropRect
                                        val cropWidth = crop.width()
                                        val cropHeight = crop.height()
                                        if (cropWidth > 0 && cropHeight > 0) {
                                            val required = cropWidth.toLong() * cropHeight.toLong()
                                            if (required <= MAX_QR_FRAME_PIXELS) {
                                                val luminance = luminanceBuffer.acquire(required.toInt())
                                                val buffer = plane.buffer
                                                val basePosition = buffer.position()
                                                val bufferLimit = buffer.limit()
                                                var destinationIndex = 0
                                                for (y in 0 until cropHeight) {
                                                    val rowOffset = basePosition + (crop.top + y) * plane.rowStride + crop.left * plane.pixelStride
                                                    for (x in 0 until cropWidth) {
                                                        val sourceIndex = rowOffset + x * plane.pixelStride
                                                        luminance[destinationIndex++] = if (sourceIndex in basePosition until bufferLimit) {
                                                            buffer.get(sourceIndex)
                                                        } else {
                                                            0x80.toByte()
                                                        }
                                                    }
                                                }
                                                val graySource = ByteArrayQrLuminanceSource(luminance, cropWidth, cropHeight)
                                                val orientedSource = RotatedQrLuminanceSource(
                                                    graySource, image.imageInfo.rotationDegrees
                                                )
                                                val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                                                    put(DecodeHintType.TRY_HARDER, true)
                                                    put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
                                                }
                                                val decoded = runCatching {
                                                    MultiFormatReader().apply { setHints(hints) }
                                                        .decode(BinaryBitmap(HybridBinarizer(orientedSource)))
                                                }.getOrNull()

                                                if (decoded != null && scanLocked.compareAndSet(false, true)) {
                                                    ContextCompat.getMainExecutor(context).execute {
                                                        result = decoded.text
                                                        scannerMessage = "扫描成功 · 已解析二维码内容"
                                                        onResult?.invoke(decoded.text)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } catch (_: Exception) {
                                    // 单帧解析失败是正常情况，继续分析下一帧。
                                } finally {
                                    image.close()
                                }
                            }

                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        }.onFailure {
                            scannerMessage = "相机启动失败：${it.message ?: "设备暂不支持"}"
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            tonalElevation = 4.dp,
            shape = MaterialTheme.shapes.large
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "将二维码放入取景框",
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )

                scannerMessage?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        message,
                        color = if (result.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                AnimatedVisibility(visible = result.isNotBlank(), enter = fadeIn() + slideInVertically { it / 4 }) {
                    Column {
                    Spacer(Modifier.height(6.dp))
                    Text(result, style = MaterialTheme.typography.bodyMedium)

                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(onClick = {
                            val clipboard =
                                context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                    as? ClipboardManager
                            if (clipboard != null) {
                                clipboard.setPrimaryClip(
                                    android.content.ClipData.newPlainText(
                                        "二维码结果",
                                        result
                                    )
                                )
                                Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Text("复制")
                        }

                        TextButton(onClick = {
                            result = ""
                            scannerMessage = null
                            scanLocked.set(false)
                        }) {
                            Text("再次扫描")
                        }
                    }
                    }
                }
            }
        }
    }
}


/** Scanner decodes at most about 8 frames per second to limit CPU and thermal load. */
private const val QR_SCAN_INTERVAL_MS = 120L
private const val MAX_QR_FRAME_PIXELS = 1_280L * 720L

/** Reuses the grayscale frame array on the single analyzer thread. */
private class QrLuminanceBuffer {
    private var bytes: ByteArray = ByteArray(0)

    fun acquire(requiredSize: Int): ByteArray {
        require(requiredSize in 1..MAX_QR_FRAME_PIXELS.toInt())
        if (bytes.size != requiredSize) bytes = ByteArray(requiredSize)
        return bytes
    }
}

/** A grayscale ZXing source backed directly by the copied Y-plane crop. */
private class ByteArrayQrLuminanceSource(
    private val luminance: ByteArray,
    width: Int,
    height: Int,
) : LuminanceSource(width, height) {
    override fun getRow(y: Int, row: ByteArray?): ByteArray {
        require(y in 0 until height)
        val output = row?.takeIf { it.size >= width } ?: ByteArray(width)
        System.arraycopy(luminance, y * width, output, 0, width)
        return output
    }

    override fun getMatrix(): ByteArray = luminance
}

/** Rotates luminance coordinates without converting the camera frame to RGB/IntArray. */
private class RotatedQrLuminanceSource(
    private val source: LuminanceSource,
    rotationDegrees: Int,
) : LuminanceSource(
    if (normalizeQrRotation(rotationDegrees) == 90 || normalizeQrRotation(rotationDegrees) == 270) source.height else source.width,
    if (normalizeQrRotation(rotationDegrees) == 90 || normalizeQrRotation(rotationDegrees) == 270) source.width else source.height,
) {
    private val rotation = normalizeQrRotation(rotationDegrees)
    private val sourceMatrix = source.matrix

    override fun getRow(y: Int, row: ByteArray?): ByteArray {
        require(y in 0 until height)
        val output = row?.takeIf { it.size >= width } ?: ByteArray(width)
        for (x in 0 until width) {
            val sourceIndex = when (rotation) {
                90 -> (source.height - 1 - x) * source.width + y
                180 -> (source.height - 1 - y) * source.width + (source.width - 1 - x)
                270 -> x * source.width + (source.width - 1 - y)
                else -> y * source.width + x
            }
            output[x] = sourceMatrix[sourceIndex]
        }
        return output
    }

    override fun getMatrix(): ByteArray {
        if (rotation == 0) return sourceMatrix
        return ByteArray(width * height).also { output ->
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val sourceIndex = when (rotation) {
                        90 -> (source.height - 1 - x) * source.width + y
                        180 -> (source.height - 1 - y) * source.width + (source.width - 1 - x)
                        270 -> x * source.width + (source.width - 1 - y)
                        else -> y * source.width + x
                    }
                    output[y * width + x] = sourceMatrix[sourceIndex]
                }
            }
        }
    }
}

private fun normalizeQrRotation(rotationDegrees: Int): Int =
    ((rotationDegrees % 360) + 360) % 360
