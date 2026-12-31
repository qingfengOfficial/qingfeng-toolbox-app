package com.toolbox.allinone.filetools.cloudlan

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.toolbox.allinone.feel.QfCopyButtonStyle
import com.toolbox.allinone.feel.QfCopyConfirmButton
import com.toolbox.allinone.ui.screens.QrScannerContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import ui.feice.mochi.basic.MochiTextField


private const val CLOUD_PREFS = "qf_cloud_lan_share"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudLanShareScreen(
    navController: NavController,
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var page by remember { mutableStateOf(0) }
    Scaffold(
        modifier = modifier,
        topBar = {
            if (!embedded) {
                TopAppBar(
                    title = { Text("云枢 · 局域网共享", fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (page == 0) Button(onClick = { page = 0 }, modifier = Modifier.weight(1f)) { Text("本机共享") }
                else OutlinedButton(onClick = { page = 0 }, modifier = Modifier.weight(1f)) { Text("本机共享") }
                if (page == 1) Button(onClick = { page = 1 }, modifier = Modifier.weight(1f)) { Text("浏览共享") }
                else OutlinedButton(onClick = { page = 1 }, modifier = Modifier.weight(1f)) { Text("浏览共享") }
            }
            if (page == 0) CloudLanHostPanel(context, clipboard) else CloudLanClientPanel(context, clipboard)
        }
    }
}

@Composable
private fun CloudLanHostPanel(context: Context, clipboard: androidx.compose.ui.platform.ClipboardManager) {
    val prefs = remember { context.getSharedPreferences(CLOUD_PREFS, Context.MODE_PRIVATE) }
    var running by remember { mutableStateOf(prefs.getBoolean("running", false)) }
    var starting by remember { mutableStateOf(prefs.getBoolean("starting", false)) }
    var port by remember { mutableStateOf(prefs.getInt("port", 0)) }
    var webPort by remember { mutableStateOf(prefs.getInt("web_port", 0)) }
    var token by remember { mutableStateOf(prefs.getString("token", "").orEmpty()) }
    var hostAddress by remember { mutableStateOf(prefs.getString("host_address", "").orEmpty()) }
    var fingerprint by remember { mutableStateOf(prefs.getString("server_fingerprint", "").orEmpty()) }
    var treeUri by remember { mutableStateOf(prefs.getString("tree_uri", "").orEmpty()) }
    var lastError by remember { mutableStateOf(prefs.getString("last_error", "").orEmpty()) }
    var showQr by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableStateOf(0) }

    val startShare: (Uri) -> Unit = { uri ->
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            prefs.edit().putString("tree_uri", uri.toString()).putBoolean("starting", true).remove("last_error").apply()
            starting = true
            val service = Intent(context, CloudLanShareService::class.java)
                .setAction(CloudLanShareService.ACTION_START)
                .putExtra(CloudLanShareService.EXTRA_TREE_URI, uri.toString())
            ContextCompat.startForegroundService(context, service)
            treeUri = uri.toString()
            lastError = ""
        }.onFailure {
            starting = false
            prefs.edit().putBoolean("starting", false).apply()
            lastError = it.message ?: "目录授权失败"
        }
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) startShare(uri)
    }
    LaunchedEffect(refreshKey) {
        while (true) {
            running = prefs.getBoolean("running", false)
            starting = prefs.getBoolean("starting", false)
            port = prefs.getInt("port", 0)
            webPort = prefs.getInt("web_port", 0)
            token = prefs.getString("token", "").orEmpty()
            hostAddress = prefs.getString("host_address", "").orEmpty()
            fingerprint = prefs.getString("server_fingerprint", "").orEmpty()
            treeUri = prefs.getString("tree_uri", "").orEmpty()
            lastError = prefs.getString("last_error", "").orEmpty()
            delay(900)
        }
    }

    val pairing = remember(running, hostAddress, port, token, fingerprint) {
        if (running && hostAddress.isNotBlank() && port > 0 && token.isNotBlank() && fingerprint.isNotBlank()) {
            runCatching { CloudLanPairing(hostAddress, port, token, fingerprint).toJson() }.getOrNull()
        } else null
    }
    val qrBitmap = remember(pairing) {
        pairing?.let { value ->
            runCatching {
                val matrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 640, 640)
                val pixels = IntArray(640 * 640) { i -> if (matrix[i % 640, i / 640]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
                android.graphics.Bitmap.createBitmap(pixels, 640, 640, android.graphics.Bitmap.Config.ARGB_8888)
            }.getOrNull()
        }
    }

    // 浏览器访问地址：明文 HTTP + 短链 /s/<token>，扫码即可打开，无需安装客户端。
    val webUrl = remember(running, hostAddress, webPort, token) {
        if (running && hostAddress.isNotBlank() && webPort > 0 && token.isNotBlank()) {
            "http://" + hostAddress + ":" + webPort + "/s/" + token
        } else ""
    }
    var showWebQr by remember { mutableStateOf(false) }
    val webQrBitmap = remember(webUrl, showWebQr) {
        if (webUrl.isBlank() || !showWebQr) null else runCatching {
            val matrix = MultiFormatWriter().encode(webUrl, BarcodeFormat.QR_CODE, 640, 640)
            val pixels = IntArray(640 * 640) { i -> if (matrix[i % 640, i / 640]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
            android.graphics.Bitmap.createBitmap(pixels, 640, 640, android.graphics.Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("把手机变成局域网文件空间", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when { running -> "共享正在运行 · 仅限已配对客户端"; starting -> "正在准备安全连接与共享服务…"; else -> "选择目录后，另一台清风工具箱可在应用内浏览" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { refreshKey++ }) { Icon(Icons.Default.Refresh, contentDescription = "刷新状态") }
                }
                if (running) {
                    Text("原生客户端：$hostAddress:$port", fontWeight = FontWeight.SemiBold)
                    Text("TLS 双向认证 · 证书指纹固定", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (webUrl.isNotBlank()) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(
                                "浏览器：$webUrl",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { clipboard.setText(AnnotatedString(webUrl)) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                            ) { Text("复制", style = MaterialTheme.typography.labelSmall) }
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                            ) { Text("打开", style = MaterialTheme.typography.labelSmall) }
                        }
                        Text("打开即云枢网盘界面（只读，可浏览与下载）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showQr = !showQr }, modifier = Modifier.weight(1f)) { Text(if (showQr) "隐藏配对码" else "显示配对码") }
                        Button(onClick = {
                            context.startService(Intent(context, CloudLanShareService::class.java).setAction(CloudLanShareService.ACTION_STOP))
                            running = false
                        }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.StopCircle, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("停止共享")
                        }
                    }
                } else {
                    val hasStoredTree = treeUri.isNotBlank()
                    if (starting) {
                        Text("正在启动云枢服务，请稍候…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        OutlinedButton(onClick = {
                            context.startService(Intent(context, CloudLanShareService::class.java).setAction(CloudLanShareService.ACTION_STOP))
                            starting = false
                        }, modifier = Modifier.fillMaxWidth()) { Text("取消启动") }
                    } else if (hasStoredTree) {
                        Button(onClick = { startShare(Uri.parse(treeUri)) }, enabled = !starting, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Cloud, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text("重新启动上次共享目录")
                        }
                        OutlinedButton(onClick = { pickFolder.launch(null) }, enabled = !starting, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text("更换共享目录")
                        }
                    } else {
                        Button(onClick = { pickFolder.launch(null) }, enabled = !starting, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text("选择要共享的手机目录")
                        }
                    }
                }
            }
        }

        if (running && pairing != null) {
            if (showQr && qrBitmap != null) {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("清风工具箱配对二维码", fontWeight = FontWeight.Bold)
                        Image(qrBitmap.asImageBitmap(), contentDescription = "云枢原生客户端配对二维码", modifier = Modifier.size(220.dp))
                        Text("请在另一台设备的「浏览共享」中粘贴配对码；二维码不是网页链接。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("网页访问（手机/电脑浏览器直接打开）", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (webUrl.isBlank()) "共享启动后这里会出现网页地址" else webUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "同一 Wi-Fi 下，用相机扫码或把这个地址粘到浏览器即可浏览和下载；无需安装客户端。地址含访问码，请只发给可信的人。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QfCopyConfirmButton(
                            text = "复制网页地址",
                            onCopy = {
                                if (webUrl.isNotBlank()) {
                                    runCatching {
                                        clipboard.setText(AnnotatedString(webUrl))
                                        true
                                    }.getOrDefault(false)
                                } else {
                                    false
                                }
                            },
                            enabled = webUrl.isNotBlank(),
                            style = QfCopyButtonStyle.Outlined,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { showWebQr = !showWebQr },
                            enabled = webUrl.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) { Text(if (showWebQr) "隐藏二维码" else "显示二维码") }
                    }
                    if (webQrBitmap != null) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(webQrBitmap.asImageBitmap(), contentDescription = "云枢网页访问二维码", modifier = Modifier.size(200.dp))
                        }
                    }
                }
            }
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("应用配对数据", fontWeight = FontWeight.SemiBold)
                    Text("包含临时访问凭证和 TLS 证书指纹，请只分享给可信设备。停止共享后凭证会立即失效。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    QfCopyConfirmButton(
                        text = "复制配对码",
                        onCopy = {
                            runCatching {
                                clipboard.setText(AnnotatedString(pairing))
                                true
                            }.getOrDefault(false)
                        },
                        style = QfCopyButtonStyle.Outlined,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, tint = MaterialTheme.colorScheme.primary, contentDescription = null)
                    Text("共享安全策略", fontWeight = FontWeight.Bold)
                }
                Text("只共享你选择的 SAF 目录；远端仅能列目录和下载；不提供上传、删除或覆盖；配对使用 TLS 双向认证、SHA-256 证书固定和临时访问码。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (lastError.isNotBlank()) Text("共享状态：$lastError", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun CloudLanClientPanel(context: Context, clipboard: androidx.compose.ui.platform.ClipboardManager) {
    val scope = rememberCoroutineScope()
    val client = remember(context) { CloudLanShareClient(context) }
    var pairingText by remember { mutableStateOf("") }
    var pairing by remember { mutableStateOf<CloudLanPairing?>(null) }
    var connectedName by remember { mutableStateOf("") }
    var nodes by remember { mutableStateOf<List<CloudLanNode>>(emptyList()) }
    var breadcrumbs by remember { mutableStateOf(listOf(CloudLanBreadcrumb(null, "共享目录"))) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("粘贴另一台设备生成的云枢配对码，连接后即可在本应用内浏览目录。") }
    var pendingDownload by remember { mutableStateOf<CloudLanNode?>(null) }
    var showScanner by remember { mutableStateOf(false) }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { destination ->
        val node = pendingDownload
        val activePairing = pairing
        if (destination != null && node != null && activePairing != null) {
            scope.launch {
                loading = true
                val existingResumeBytes = withContext(Dispatchers.IO) {
                    runCatching {
                        client.resumableBytes(activePairing, node.id, node.size, node.modified)
                    }.getOrDefault(0L)
                }
                status = if (existingResumeBytes > 0L) {
                    "发现上次下载进度 ${existingResumeBytes}/${node.size} 字节，正在续传 ${node.name}…"
                } else {
                    "正在保存 ${node.name}…"
                }
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        client.download(
                            activePairing,
                            node.id,
                            openOutput = {
                                context.contentResolver.openOutputStream(destination, "w")
                                    ?: error("无法创建目标文件")
                            },
                            expectedBytes = node.size,
                            expectedModified = node.modified,
                        )
                    }
                }
                loading = false
                if (result.isSuccess) {
                    status = "已保存：${node.name}（${result.getOrNull() ?: 0L} 字节；长度与 SHA-256 校验通过）"
                } else {
                    val cleanupSucceeded = withContext(Dispatchers.IO) {
                        runCatching { DocumentsContract.deleteDocument(context.contentResolver, destination) }.getOrDefault(false)
                    }
                    val retainedBytes = withContext(Dispatchers.IO) {
                        runCatching {
                            client.resumableBytes(activePairing, node.id, node.size, node.modified)
                        }.getOrDefault(0L)
                    }
                    val detail = result.exceptionOrNull()?.message ?: "未知错误"
                    status = when {
                        retainedBytes > 0L -> "下载中断，已保留续传进度 ${retainedBytes}/${node.size} 字节；再次下载同一文件会自动续传。" +
                            (if (cleanupSucceeded) "本次未完成目标文件已清理。" else "目标文件可能残留不完整内容，请检查后删除。") + " 错误：$detail"
                        cleanupSucceeded -> "下载失败，未完成文件已清理：$detail"
                        else -> "下载失败：$detail；目标文件可能保留了不完整内容，请检查后删除"
                    }
                }
                pendingDownload = null
            }
        }
    }

    fun connect() {
        scope.launch {
            loading = true
            status = "正在验证设备证书并连接…"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val parsed = CloudLanPairing.parse(pairingText)
                    val info = client.getInfo(parsed)
                    require(info.optString("protocol") == "qingfeng-cloud-share" && info.optInt("version") == 1) { "远端云枢协议不匹配" }
                    val root = info.optString("root").takeIf { it.isNotBlank() } ?: error("远端未返回共享目录")
                    val listing = client.list(parsed, root)
                    Triple(parsed, info.optString("name", "云枢设备"), Pair(root, listing))
                }
            }
            result.onSuccess { (parsed, name, rootAndList) ->
                pairing = parsed
                connectedName = name
                breadcrumbs = listOf(CloudLanBreadcrumb(rootAndList.first, "共享目录"))
                nodes = rootAndList.second
                status = "已安全连接：$name"
            }.onFailure { status = "连接失败：${it.message ?: "请检查配对码和局域网连接"}" }
            loading = false
        }
    }

    fun openFolder(node: CloudLanNode) {
        val activePairing = pairing ?: return
        scope.launch {
            loading = true
            status = "正在读取目录…"
            val result = withContext(Dispatchers.IO) { runCatching { client.list(activePairing, node.id) } }
            result.onSuccess {
                breadcrumbs = breadcrumbs + CloudLanBreadcrumb(node.id, node.name)
                nodes = it
                status = "当前目录：${node.name}"
            }.onFailure { status = "读取目录失败：${it.message ?: "未知错误"}" }
            loading = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (pairing == null) {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("连接另一台清风设备", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("在共享主机上显示配对二维码并复制配对码，然后粘贴到这里。连接过程验证 TLS 证书指纹，不会打开网页。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MochiTextField(
                        value = pairingText,
                        onValueChange = { pairingText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "粘贴 qingfeng-cloud-share 配对数据",
                        singleLine = false,
                    )
                    Button(onClick = { connect() }, enabled = pairingText.isNotBlank() && !loading, modifier = Modifier.fillMaxWidth()) {
                        Text(if (loading) "正在连接…" else "安全连接并浏览目录")
                    }
                    OutlinedButton(onClick = { showScanner = !showScanner }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (showScanner) "关闭二维码扫描" else "扫描主机配对二维码")
                    }
                    if (showScanner) {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("扫描共享主机上的云枢二维码", fontWeight = FontWeight.SemiBold)
                                Box(Modifier.fillMaxWidth().height(360.dp)) {
                                    QrScannerContent { decoded ->
                                        pairingText = decoded
                                        showScanner = false
                                        connect()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(connectedName, fontWeight = FontWeight.Bold)
                            Text("TLS 双向认证 · 只读", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = {
                            pairing = null
                            connectedName = ""
                            nodes = emptyList()
                            breadcrumbs = listOf(CloudLanBreadcrumb(null, "共享目录"))
                            status = "已断开连接"
                        }) { Text("断开") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            val activePairing = pairing ?: return@TextButton
                            scope.launch {
                                loading = true
                                val id = breadcrumbs.lastOrNull()?.id
                                val result = withContext(Dispatchers.IO) { runCatching { client.list(activePairing, id) } }
                                result.onSuccess { nodes = it; status = "目录已刷新" }.onFailure { status = "刷新失败：${it.message}" }
                                loading = false
                            }
                        }) { Icon(Icons.Default.Refresh, contentDescription = null); Text("刷新") }
                        if (breadcrumbs.size > 1) TextButton(onClick = {
                            val next = breadcrumbs.dropLast(1)
                            val activePairing = pairing ?: return@TextButton
                            scope.launch {
                                loading = true
                                val result = withContext(Dispatchers.IO) { runCatching { client.list(activePairing, next.last().id) } }
                                result.onSuccess { breadcrumbs = next; nodes = it; status = "已返回上级目录" }
                                    .onFailure { status = "读取目录失败：${it.message}" }
                                loading = false
                            }
                        }) { Text("上一级") }
                    }
                }
            }
            if (nodes.isEmpty()) {
                Text("此目录为空", modifier = Modifier.fillMaxWidth().padding(22.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                nodes.forEach { node ->
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = node.directory && !loading) { openFolder(node) }.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(if (node.directory) Icons.Default.Folder else Icons.Default.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                            Column(Modifier.weight(1f)) {
                                Text(node.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text(if (node.directory) "文件夹" else formatCloudSize(node.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!node.directory) {
                                IconButton(onClick = {
                                    pendingDownload = node
                                    saveFile.launch(safeCloudDownloadName(node.name))
                                }, enabled = !loading) { Icon(Icons.Default.Download, contentDescription = "下载 ${node.name}") }
                            }
                        }
                    }
                }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = if (status.startsWith("连接失败") || status.startsWith("下载失败")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        if (loading) Text("正在处理，请勿关闭页面…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

private data class CloudLanBreadcrumb(val id: String?, val name: String)


private fun safeCloudDownloadName(name: String): String {
    val leafName = name.substringAfterLast('/').substringAfterLast('\\')
    val safe = buildString(leafName.length) {
        leafName.forEach { character ->
            val invalid = character.code < 0x20 || character.code in 0x7f..0x9f || character in "/\\:*?\"<>|"
            append(if (invalid) '_' else character)
        }
    }.trim().take(120)
    return safe.ifBlank { "download" }
}

private fun formatCloudSize(size: Long): String {
    if (size < 0) return "大小未知"
    if (size < 1024) return "$size B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = size.toDouble()
    var index = -1
    do { value /= 1024.0; index++ } while (value >= 1024.0 && index < units.lastIndex)
    return String.format(Locale.getDefault(), "%.1f %s", value, units[index])
}
