package com.toolbox.allinone.filetools

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.feel.QfPaperPlaneSendButton
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfEmptyState
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfWavyProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileShareScreen(
    navController: NavController,
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val service = remember { LanShareService(context) }
    val scope = rememberCoroutineScope()

    var host by remember { mutableStateOf<LanShareService.HostInfo?>(null) }
    val peersState = remember { mutableStateOf<List<LanShareService.Peer>>(emptyList()) }
    var peers by peersState
    var selectedPeer by remember { mutableStateOf<LanShareService.Peer?>(null) }
    var selectedPeerKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var files by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var folderSpecs by remember { mutableStateOf<List<LanShareService.SendFileSpec>>(emptyList()) }
    // 【P1-4】uri 元数据缓存：files 变化时一次性 IO 查询，避免每次重组逐文件 ContentResolver IPC
    var metaMap by remember { mutableStateOf<Map<Uri, ShareMeta>>(emptyMap()) }
    LaunchedEffect(files) {
        val result = withContext(Dispatchers.IO) {
            files.associateWith { queryUriMeta(context, it) }
        }
        metaMap = result
    }
    var history by remember { mutableStateOf(loadTransferHistory(context)) }
    var historyFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(ShareTab.SEND) }
    var status by remember { mutableStateOf("正在初始化局域网服务…") }
    var discovering by remember { mutableStateOf(false) }
    var transferJob by remember { mutableStateOf<Job?>(null) }
    var sendSucceeded by remember { mutableStateOf(false) }
    var transferStartedAtMs by remember { mutableStateOf(0L) }
    // key = 设备地址:端口#文件序号；value = (已传百分比, 该文件字节数) 用于按字节加权总进度
    val progressMap = remember { mutableStateMapOf<String, Pair<Int, Long>>() }
    var showReceiveSettings by remember { mutableStateOf(false) }
    var showDeviceDetail by remember { mutableStateOf<LanShareService.Peer?>(null) }
    var tlsTrustRevision by remember { mutableIntStateOf(0) }
    var receivedCount by remember { mutableIntStateOf(history.count { it.success && it.isReceivedResult() }) }
    var favoriteRevision by remember { mutableIntStateOf(0) }
    var autoReceive by remember { mutableStateOf(service.autoReceiveEnabled()) }
    var incomingRequest by remember { mutableStateOf<LanShareService.IncomingRequest?>(null) }
    // 接收进度：(文件名, 百分比)；为 null 表示当前无接收中文件。
    var receiveProgress by remember { mutableStateOf<ActiveReceiveProgress?>(null) }
    // 移植底层的本机回环自检状态（不需要第二台设备）。
    var selfTestRunning by remember { mutableStateOf(false) }
    var selfTestResult by remember { mutableStateOf<String?>(null) }

    fun runSelfTest() {
        if (selfTestRunning) return
        selfTestRunning = true
        selfTestResult = null
        scope.launch {
            val outcome = LanShareSelfTest.run(context)
            selfTestRunning = false
            selfTestResult = outcome.detail
            status = if (outcome.success) "底层自检通过" else "底层自检失败"
        }
    }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            files = (files + uris).distinct()
            sendSucceeded = false
            status = "已加入 ${uris.size} 个文件，可继续添加或直接发送"
        }
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(treeUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                status = "正在扫描文件夹…"
                val collected = withContext(Dispatchers.IO) { collectTreeFiles(context, treeUri) }
                folderSpecs = (folderSpecs + collected).distinctBy { it.id }
                sendSucceeded = false
                status = "文件夹扫描完成：新增 ${collected.size} 个文件"
            }
        }
    }

    fun discover() {
        peersState.value = emptyList()
        selectedPeer = null
        selectedPeerKeys = emptySet()
        discovering = true
        status = "正在发现附近设备…"
        service.discover { peer ->
            scope.launch(Dispatchers.Main.immediate) {
                val identity = peer.fingerprint.takeIf { it.isNotBlank() }
                // Discovery callbacks outlive the composition that started the scan.
                // Read/write the state holder directly so each packet merges into the latest list,
                // instead of a stale captured snapshot silently dropping previously found peers.
                val currentPeers = peersState.value
                peersState.value = if (identity != null) {
                    (currentPeers.filterNot { it.fingerprint == identity } + peer)
                } else {
                    (currentPeers.filterNot { it.address == peer.address && it.port == peer.port } + peer)
                }
            }
        }
        scope.launch {
            delay(3_800L)
            discovering = false
            service.stopDiscovery()
            status = if (peers.isEmpty()) {
                "未发现设备：确认双方在同一局域网，且路由器没有 AP 隔离"
            } else {
                "已发现 ${peers.size} 台附近设备"
            }
        }
    }

    fun copyText(text: String) {
        clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
        status = "已复制到剪贴板"
    }

    fun copyAddress() {
        host?.let { copyText("${it.address}:${it.port}") }
    }

    fun openFile(item: LanShareService.TransferResult) {
        val uri = item.savedUri
        TransferFileActions.open(context, uri, item.mimeType, item.name)
            .onSuccess { status = "正在打开：${item.name}" }
            .onFailure { status = "无法打开：${it.message ?: "没有可用应用"}" }
    }

    fun shareFile(item: LanShareService.TransferResult) {
        val uri = item.savedUri
        TransferFileActions.share(context, uri, item.mimeType, item.name)
            .onSuccess { status = "已打开系统分享：${item.name}" }
            .onFailure { status = "无法分享：${it.message ?: "没有可用应用"}" }
    }

    fun resendFile(item: LanShareService.TransferResult) {
        val raw = item.resendUri()
        if (raw.isBlank()) {
            status = "该记录没有可再次发送的文件地址"
            return
        }
        val uri = runCatching { Uri.parse(raw) }.getOrNull()
        if (uri == null) {
            status = "文件地址无效，无法再次发送"
            return
        }
        files = (files + uri).distinct()
        sendSucceeded = false
        tab = ShareTab.SEND
        status = "已加入待发送列表：${item.name}"
    }

    fun clearHistory() {
        history = emptyList()
        historyFilter = HistoryFilter.ALL
        receivedCount = 0
        saveTransferHistory(context, emptyList())
        showClearHistoryConfirm = false
        status = "传输记录已清空，已下载文件不会删除"
    }

    fun startSend(target: LanShareService.Peer, destinations: List<LanShareService.Peer> = listOf(target)) {
        if (transferJob != null || (files.isEmpty() && folderSpecs.isEmpty())) return
        val selected = files
        val selectedFolders = folderSpecs
        sendSucceeded = false
        progressMap.clear()
        transferStartedAtMs = System.currentTimeMillis()
        transferJob = scope.launch {
            try {
                status = "正在准备 ${selected.size} 个文件…"
                val specs = withContext(Dispatchers.IO) {
                    selected.mapIndexed { index, uri ->
                        val meta = queryUriMeta(context, uri)
                        LanShareService.SendFileSpec(
                            id = "qf-${index}-${System.nanoTime().toString(16)}",
                            name = meta.name,
                            size = meta.size,
                            mimeType = meta.mimeType.ifBlank { "application/octet-stream" },
                            modified = meta.modified,
                            uri = uri,
                            open = {
                                context.contentResolver.openInputStream(uri)
                                    ?: error("无法读取文件：${meta.name}")
                            }
                        )
                    }
                }
                val allSpecs = specs + selectedFolders
                val sizes = allSpecs.map { it.size.coerceAtLeast(0L) }
                val resultByPeer = service.sendFilesToPeers(destinations, allSpecs) { peer, index, percent ->
                    val size = sizes.getOrNull(index) ?: 0L
                    progressMap["${peer.address}:${peer.port}#$index"] = percent to size
                }
                val results = resultByPeer.values.flatten()
                history = (results.reversed() + history).take(MAX_SHARE_HISTORY)
                saveTransferHistory(context, history)
                val success = results.count { it.success }
                if (success == results.size) {
                    status = "发送完成 · ${destinations.size} 台设备 · ${results.size} 个文件"
                    files = emptyList()
                    folderSpecs = emptyList()
                    sendSucceeded = true
                } else {
                    status = "多设备发送完成 ${success}/${results.size}，请检查失败项目"
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                status = "已取消发送"
            } catch (e: Throwable) {
                status = "发送失败：${e.message ?: "未知错误"}"
            } finally {
                transferJob = null
                progressMap.clear()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            transferJob?.cancel()
            service.stop()
        }
    }

    fun handleReceived(result: LanShareService.TransferResult) {
        scope.launch(Dispatchers.Main.immediate) {
            history = (listOf(result) + history).take(MAX_SHARE_HISTORY)
            saveTransferHistory(context, history)
            if (result.success) receivedCount++
            receiveProgress = null
            status = if (result.success) "收到文件：${result.name}" else "接收失败：${result.message}"
            tab = ShareTab.RECEIVE
        }
    }

    fun installReceiveHandlers() {
        service.setIncomingRequestHandler { request ->
            scope.launch(Dispatchers.Main.immediate) { incomingRequest = request }
        }
        service.setReceiveProgressHandler { _, name, written, total ->
            scope.launch(Dispatchers.Main.immediate) {
                val previous = receiveProgress
                receiveProgress = ActiveReceiveProgress(
                    name = name,
                    writtenBytes = written,
                    totalBytes = total,
                    startedAtMs = previous?.takeIf { it.name == name }?.startedAtMs ?: System.currentTimeMillis(),
                )
            }
        }
    }

    fun restartHost() {
        scope.launch {
            status = "正在重启接收服务…"
            host = null
            val started = withContext(Dispatchers.IO) {
                service.stop()
                installReceiveHandlers()
                runCatching { service.startHost { result -> handleReceived(result) } }.getOrNull()
            }
            host = started
            if (started != null) {
                discover()
                status = "直连快传已就绪：TLS ${started.tlsPort} · 分块与 SHA-256 校验已启用"
            } else {
                status = "接收服务启动失败，请检查 39771 端口占用后重试"
            }
        }
    }

    LaunchedEffect(Unit) {
        // 【P1】TLS 预热与 startHost 全部下放到 IO 线程：主线程不再被 AndroidKeyStore 与端口扫描阻塞，
        // 进入页面即可渲染骨架，地址拿到后立刻刷新。
        launch(Dispatchers.IO) { service.warmUpTls() }.join()
        installReceiveHandlers()
        host = withContext(Dispatchers.IO) {
            service.startHost { result -> handleReceived(result) }
        }
        discover()
    }

    // 【P1-4】totalBytes 用 metaMap 缓存（IO 已异步预取），不在组合期逐文件 IPC
    val perDestinationBytes = metaMap.values.sumOf { it.size.coerceAtLeast(0L) } + folderSpecs.sumOf { it.size.coerceAtLeast(0L) }
    val destinationMultiplier = selectedPeerKeys.size.coerceAtLeast(1).toLong()
    val totalBytes = if (perDestinationBytes > Long.MAX_VALUE / destinationMultiplier) Long.MAX_VALUE
        else perDestinationBytes * destinationMultiplier
    val overallProgress = if (progressMap.isEmpty()) 0 else {
        val totalSize = progressMap.values.sumOf { it.second }
        if (totalSize <= 0L) progressMap.values.map { it.first }.average().toInt()
        else (progressMap.values.sumOf { it.first.toLong() * it.second } / totalSize).toInt()
    }

    val latestReceived = history.firstOrNull { it.success && it.isReceivedResult() && it.savedUri.isNotBlank() }
    val historyCounts = mapOf(
        HistoryFilter.ALL to history.size,
        HistoryFilter.RECEIVED to history.count { it.isReceivedResult() },
        HistoryFilter.SENT to history.count { it.isSentResult() },
        HistoryFilter.FAILED to history.count { !it.success },
    )
    val filteredHistory = when (historyFilter) {
        HistoryFilter.ALL -> history
        HistoryFilter.RECEIVED -> history.filter { it.isReceivedResult() }
        HistoryFilter.SENT -> history.filter { it.isSentResult() }
        HistoryFilter.FAILED -> history.filter { !it.success }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            if (!embedded) {
                TopAppBar(
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("清风快传", fontWeight = FontWeight.Bold)
                            Text("局域网直连传输", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                    actions = {
                        IconButton(onClick = { showReceiveSettings = true }) { Icon(Icons.Default.Settings, "接收设置") }
                        IconButton(onClick = { discover() }) { Icon(Icons.Default.Refresh, "重新发现") }
                    }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ShareHeroCard(
                    host = host,
                    status = status,
                    discovering = discovering,
                    receivedCount = receivedCount,
                    peerCount = peers.size,
                    onCopyAddress = { copyAddress() },
                    onDiscover = { discover() },
                )
            }

            item { ShareProtocolStrip() }

            item {
                ShareTabSelector(
                    selected = tab,
                    sendCount = files.size + folderSpecs.size,
                    historyCount = history.size,
                    receiving = receiveProgress != null,
                    onSelect = { tab = it },
                )
            }

            when (tab) {
                ShareTab.SEND -> {
                    item {
                        ShareSectionCard(
                            title = "选择文件",
                            subtitle = if (files.isEmpty() && folderSpecs.isEmpty()) "支持批量文件、整个文件夹及目录结构传输"
                            else "${files.size + folderSpecs.size} 个文件 · ${formatShareBytes(perDestinationBytes)}",
                            icon = Icons.Default.UploadFile,
                            trailing = {
                                if (files.isNotEmpty() || folderSpecs.isNotEmpty()) {
                                    TextButton(onClick = {
                                        files = emptyList()
                                        folderSpecs = emptyList()
                                        status = "已清空待发送列表"
                                    }) { Text("清空") }
                                }
                            },
                        ) {
                            if (files.isNotEmpty()) {
                                files.take(6).forEachIndexed { index, uri ->
                                    val meta = metaMap[uri] ?: ShareMeta(
                                        name = uri.lastPathSegment.orEmpty().substringAfterLast('/').ifBlank { "文件" },
                                        size = -1L,
                                        modified = null,
                                    )
                                    ShareSelectedFileRow(
                                        index = index,
                                        name = meta.name,
                                        size = meta.size,
                                        mimeType = meta.mimeType,
                                        onRemove = {
                                            files = files - uri
                                            status = "已移除：${meta.name}"
                                        },
                                    )
                                }
                                if (files.size > 6) {
                                    Text("还有 ${files.size - 6} 个文件未展开显示", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { pickFiles.launch(arrayOf("*/*")) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                ) {
                                    Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (files.isEmpty()) "添加文件" else "继续添加", style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(
                                    onClick = { pickFolder.launch(null) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                ) {
                                    Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("添加文件夹", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            if (folderSpecs.isNotEmpty()) {
                                ShareFolderSummaryRow(
                                    count = folderSpecs.size,
                                    bytes = folderSpecs.sumOf { it.size.coerceAtLeast(0L) },
                                    onClear = {
                                        folderSpecs = emptyList()
                                        status = "已移除文件夹内容"
                                    },
                                )
                            }
                        }
                    }

                    item {
                        ShareSectionCard(
                            title = "附近设备",
                            subtitle = if (discovering) "自动发现中…" else "已发现 ${peers.size} 台 · 点击设备可多选发送目标",
                            icon = Icons.Default.DevicesOther,
                            trailing = {
                                FilledTonalButton(
                                    onClick = { discover() },
                                    modifier = Modifier.height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                ) {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("刷新", style = MaterialTheme.typography.labelMedium)
                                }
                            },
                        ) {
                            if (peers.isEmpty()) {
                                ShareEmptyHint(
                                    title = if (discovering) "正在搜索附近设备…" else "附近没有可发现的设备",
                                    message = "确认对方已打开文件快传页，且与本机连同一个 Wi-Fi（路由器未开启 AP 隔离）",
                                    icon = Icons.Default.DevicesOther,
                                )
                            }
                            peers.forEach { peer ->
                                val favorite = remember(peer.fingerprint, peer.address, peer.port, favoriteRevision) { service.isFavorite(peer) }
                                ShareDeviceRow(
                                    peer = peer,
                                    selected = "${peer.address}:${peer.port}" in selectedPeerKeys,
                                    favorite = favorite,
                                    onSelect = {
                                        val key = "${peer.address}:${peer.port}"
                                        selectedPeerKeys = if (key in selectedPeerKeys) selectedPeerKeys - key else selectedPeerKeys + key
                                        selectedPeer = if (key in selectedPeerKeys) peer else null
                                    },
                                    onFavorite = { service.setFavorite(peer, !favorite); favoriteRevision++ },
                                    onDetail = { showDeviceDetail = peer },
                                )
                            }
                        }
                    }

                    item {
                        ShareSectionCard(
                            title = "开始传输",
                            subtitle = when {
                                selectedPeerKeys.isEmpty() -> "先选择接收设备（可多选）"
                                files.isEmpty() && folderSpecs.isEmpty() -> "先选择文件或文件夹"
                                else -> "发送到 ${selectedPeerKeys.size} 台设备 · ${formatShareBytes(totalBytes)}"
                            },
                            icon = Icons.Default.Send,
                        ) {
                            if (transferJob != null) {
                                val animated = animateFloatAsState(overallProgress / 100f, label = "shareProgress").value
                                QfWavyProgress(progress = { com.toolbox.allinone.ui.animation.safeProgress(animated) }, modifier = Modifier.fillMaxWidth().height(16.dp))
                                val sentBytes = progressMap.values.sumOf { (it.first.toLong() * it.second) / 100L }
                                val elapsedMs = (System.currentTimeMillis() - transferStartedAtMs).coerceAtLeast(1L)
                                val speedBytesPerSecond = sentBytes * 1000L / elapsedMs
                                Text(
                                    "正在发送… ${overallProgress}% · ${formatShareBytes(sentBytes)} / ${formatShareBytes(totalBytes)} · ${formatShareBytes(speedBytesPerSecond)}/s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                progressMap.entries.sortedBy { it.key }.take(5).forEach { (progressKey, progressValue) ->
                                    val fileIndex = progressKey.substringAfterLast('#').toIntOrNull() ?: -1
                                    val fileLabel = if (fileIndex >= files.size) {
                                        folderSpecs.getOrNull(fileIndex - files.size)?.name
                                    } else {
                                        files.getOrNull(fileIndex)?.let { metaMap[it]?.name }
                                    } ?: "文件 ${fileIndex + 1}"
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(fileLabel, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${progressValue.first}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        QfWavyProgress(
                                            progress = { com.toolbox.allinone.ui.animation.safeProgress(progressValue.first / 100f) },
                                            modifier = Modifier.fillMaxWidth().height(14.dp)
                                        )
                                    }
                                }
                            }
                            QfPaperPlaneSendButton(
                                label = "发送 ${files.size + folderSpecs.size} 个文件",
                                onClick = { val targets = peers.filter { p -> "${p.address}:${p.port}" in selectedPeerKeys }; targets.firstOrNull()?.let { startSend(it, destinations = targets) } },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = transferJob == null && selectedPeerKeys.isNotEmpty() && (files.isNotEmpty() || folderSpecs.isNotEmpty()),
                                sending = transferJob != null,
                                sent = sendSucceeded,
                            )
                            if (transferJob != null) {
                                OutlinedButton(
                                    onClick = { transferJob?.cancel(); status = "已取消发送" },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("取消发送") }
                            }
                        }
                    }
                }

                ShareTab.RECEIVE -> {
                    item {
                        ShareReceivePanel(
                            host = host,
                            autoReceive = autoReceive,
                            onCopy = { text -> copyText(text) },
                            onSettings = { showReceiveSettings = true },
                            receiveProgress = receiveProgress,
                            selfTestRunning = selfTestRunning,
                            selfTestResult = selfTestResult,
                            onSelfTest = { runSelfTest() },
                            onRestart = { restartHost() },
                            latestReceived = latestReceived,
                            onOpenReceived = { openFile(it) },
                            onShareReceived = { shareFile(it) },
                            onResendReceived = { resendFile(it) },
                            onShowHistory = { tab = ShareTab.HISTORY },
                        )
                    }
                }

                ShareTab.HISTORY -> {
                    if (history.isEmpty()) {
                        item {
                            QfEmptyState(
                                title = "还没有传输记录",
                                message = "接收或发送文件后，这里会保留最近 $MAX_SHARE_HISTORY 条记录；已接收文件可直接打开、分享或再次发送。",
                                icon = Icons.Default.History,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    } else {
                        item {
                            ShareSectionCard(
                                title = "传输记录",
                                subtitle = "最近 ${history.size} 条 · 清空记录不会删除已下载文件",
                                icon = Icons.Default.History,
                                trailing = {
                                    TextButton(onClick = { showClearHistoryConfirm = true }) { Text("清空") }
                                },
                            ) {
                                ShareHistoryFilterRow(
                                    selected = historyFilter,
                                    counts = historyCounts,
                                    onSelect = { historyFilter = it },
                                )
                            }
                        }
                        if (filteredHistory.isEmpty()) {
                            item {
                                ShareEmptyHint(
                                    title = "当前筛选下没有记录",
                                    message = "切换筛选条件查看其它传输记录。",
                                    icon = Icons.Default.FilterList,
                                )
                            }
                        } else {
                            items(filteredHistory) { item ->
                                ShareHistoryRow(
                                    item = item,
                                    onCopyTrace = { trace -> copyText(trace) },
                                    onOpen = { openFile(item) },
                                    onShare = { shareFile(item) },
                                    onResend = { resendFile(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("清空传输记录？") },
            text = { Text("只会删除本页的最近传输记录，不会删除已保存到「下载/清风工具箱/files/清风快传」的文件。") },
            confirmButton = { TextButton(onClick = { clearHistory() }) { Text("清空记录") } },
            dismissButton = { TextButton(onClick = { showClearHistoryConfirm = false }) { Text("取消") } },
        )
    }

    if (showReceiveSettings) {
        ReceiveSettingsDialog(
            autoReceive = autoReceive,
            onDismiss = { showReceiveSettings = false },
            onSave = { autoAccept ->
                service.setAutoReceive(autoAccept)
                autoReceive = service.autoReceiveEnabled()
                showReceiveSettings = false
                status = if (autoReceive) "已允许自动接收，文件仍逐个校验 SHA-256" else "接收请求将由你手动确认"
            }
        )
    }

    incomingRequest?.let { request ->
        AlertDialog(
            onDismissRequest = {
                request.respond(false)
                incomingRequest = null
            },
            title = { Text("收到文件传输请求") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("来自 ${request.address}，共 ${request.files.size} 个文件。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!request.tlsCertificateFingerprint.isNullOrBlank()) {
                        DetailLine("发送方 TLS 证书", request.tlsCertificateFingerprint)
                    } else {
                        Text("该请求未提供可用的 TLS 证书指纹；请拒绝并让对方重新连接。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    request.files.take(6).forEach { file ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.UploadFile, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                    Text(formatShareBytes(file.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    if (request.files.size > 6) {
                        Text("还有 ${request.files.size - 6} 个文件…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { request.respond(true); incomingRequest = null }) { Text("允许接收") }
            },
            dismissButton = {
                TextButton(onClick = { request.respond(false); incomingRequest = null }) { Text("拒绝") }
            },
        )
    }

    showDeviceDetail?.let { peer ->
        val certificatePin = peer.tlsCertificateFingerprint.ifBlank { peer.fingerprint }
        val isTlsPeer = certificatePin.replace(":", "").replace(" ", "").matches(Regex("[0-9A-Fa-f]{64}"))
        val isTlsTrusted = isTlsPeer && service.isPeerTlsCertificateTrusted(peer)
        // Read the revision so trust/revoke actions immediately refresh this dialog state.
        val currentTrustRevision = tlsTrustRevision
        AlertDialog(
            onDismissRequest = { showDeviceDetail = null },
            title = { Text(peer.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailLine("设备地址", "${peer.address}:${peer.port}")
                    DetailLine("设备", peer.deviceModel.ifBlank { peer.deviceType })
                    DetailLine("传输协议", "直连 TLS 1.2/1.3")
                    DetailLine("设备发现 ID", peer.qfDeviceId.ifBlank { peer.fingerprint }.ifBlank { "未提供" })
                    if (isTlsPeer) {
                        DetailLine("TLS 证书 SHA-256", certificatePin)
                        Text(
                            "安全核对方式：在对端手机的接收中心查看“本机 TLS 证书 SHA-256”，与此处 64 位指纹逐字比对。发送端会在连接前固定发现报文里的证书指纹，指纹不一致会直接断开；首次连接建议先通过另一可信渠道核对完整指纹。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            if (isTlsTrusted) "本机已记录此设备证书；连接时仍会固定本次发现报文中的指纹。"
                            else "此设备尚未记录。首次发送前请核对指纹，确认后可将它加入本机可信设备。",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTlsTrusted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            "未取得对方的 TLS 证书指纹，无法建立加密连接。请让对方重新打开接收页后再试。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    DetailLine("对端下载", if (peer.download) "支持" else "不支持")
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isTlsPeer && isTlsTrusted) {
                        TextButton(onClick = {
                            service.revokePeerTlsTrust(peer)
                            tlsTrustRevision = currentTrustRevision + 1
                        }) { Text("撤销信任") }
                    } else if (isTlsPeer) {
                        TextButton(onClick = {
                            service.trustPeerTlsCertificate(peer, certificatePin)
                            tlsTrustRevision = currentTrustRevision + 1
                        }) { Text("我已核对指纹，信任设备") }
                    }
                    TextButton(onClick = { showDeviceDetail = null }) { Text("关闭") }
                }
            }
        )
    }
}

@Composable
private fun ReceiveSettingsDialog(
    autoReceive: Boolean,
    onDismiss: () -> Unit,
    onSave: (Boolean) -> Unit,
) {
    var auto by remember { mutableStateOf(autoReceive) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("接收设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("直连快传使用 TLS 加密传输，不设 PIN。你可以选择每次接收前手动确认，或自动接收同一局域网设备的文件。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ) {
                    Row(Modifier.padding(start = 4.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = auto, onCheckedChange = { auto = it })
                        Column(Modifier.weight(1f)) {
                            Text("自动接收", fontWeight = FontWeight.Medium)
                            Text("关闭后，每次接收都会先弹出设备与文件确认；自动接收仍会逐文件校验 SHA-256。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(auto) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}


private data class ShareMeta(val name: String, val size: Long, val modified: Long?, val mimeType: String = "")

private fun queryUriMeta(context: Context, uri: Uri): ShareMeta {
    val base = queryUriMetaBase(context, uri)
    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
    return base.copy(mimeType = mime)
}

private fun queryUriMetaBase(context: Context, uri: Uri): ShareMeta {
    val fallbackName = uri.lastPathSegment.orEmpty().substringAfterLast('/').ifBlank { "未命名文件" }
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE, Document.COLUMN_LAST_MODIFIED, MediaStore.MediaColumns.DATE_MODIFIED),
            null, null, null,
        )?.use { c ->
            if (!c.moveToFirst()) return@use ShareMeta(fallbackName, -1L, null)
            val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = c.getColumnIndex(OpenableColumns.SIZE)
            val modifiedIndex = c.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
            val dateModifiedIndex = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val rawModified = when {
                modifiedIndex >= 0 && !c.isNull(modifiedIndex) -> c.getLong(modifiedIndex)
                dateModifiedIndex >= 0 && !c.isNull(dateModifiedIndex) -> c.getLong(dateModifiedIndex) * 1000L
                else -> 0L
            }
            ShareMeta(
                name = if (nameIndex >= 0) c.getString(nameIndex)?.takeIf { it.isNotBlank() } ?: fallbackName else fallbackName,
                size = if (sizeIndex >= 0 && !c.isNull(sizeIndex)) c.getLong(sizeIndex) else -1L,
                modified = rawModified.takeIf { it > 0L }?.let { if (it < 100_000_000_000L) it * 1000L else it },
            )
        } ?: ShareMeta(fallbackName, -1L, null)
    }.getOrElse {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (!c.moveToFirst()) ShareMeta(fallbackName, -1L, null) else {
                    val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val z = c.getColumnIndex(OpenableColumns.SIZE)
                    ShareMeta(if (n >= 0) c.getString(n) ?: fallbackName else fallbackName, if (z >= 0 && !c.isNull(z)) c.getLong(z) else -1L, null)
                }
            } ?: ShareMeta(fallbackName, -1L, null)
        }.getOrDefault(ShareMeta(fallbackName, -1L, null))
    }
}

/** 递归读取 SAF 文件夹，目录只作为相对路径元数据，不把文件夹压成 ZIP。 */
private fun collectTreeFiles(context: Context, treeUri: Uri): List<LanShareService.SendFileSpec> {
    val resolver = context.contentResolver
    val rootId = DocumentsContract.getTreeDocumentId(treeUri)
    val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
    val rootName = runCatching {
        resolver.query(rootUri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0).orEmpty() else ""
        }.orEmpty()
    }.getOrDefault("")
    val result = mutableListOf<LanShareService.SendFileSpec>()
    val visited = hashSetOf<String>()
    fun walk(parentId: String, relative: String, depth: Int) {
        if (depth > 32 || !visited.add(parentId)) return
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndex(Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndex(Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndex(Document.COLUMN_SIZE)
            val modifiedCol = cursor.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                if (result.size >= 20_000) break
                if (idCol < 0 || nameCol < 0) continue
                val id = cursor.getString(idCol) ?: continue
                val name = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: "未命名"
                val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                val childPath = listOf(relative, name).filter { it.isNotBlank() }.joinToString("/")
                if (mime == Document.MIME_TYPE_DIR) {
                    walk(id, childPath, depth + 1)
                } else {
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else -1L
                    val modified = if (modifiedCol >= 0 && !cursor.isNull(modifiedCol)) cursor.getLong(modifiedCol) else null
                    val parentPath = childPath.substringBeforeLast('/', "")
                    result += LanShareService.SendFileSpec(
                        id = "qf-tree-${id.hashCode().toUInt().toString(16)}-${result.size}",
                        name = name,
                        size = size,
                        mimeType = mime.ifBlank { "application/octet-stream" },
                        modified = modified,
                        relativePath = parentPath,
                        uri = uri,
                        open = { resolver.openInputStream(uri) ?: error("无法读取文件：$name") },
                    )
                }
            }
        }
    }
    walk(rootId, rootName, 0)
    return result
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.width(58.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
    }
}

private const val MAX_SHARE_HISTORY = 50

private fun loadTransferHistory(context: Context): List<LanShareService.TransferResult> {
    return runCatching {
        val raw = context.getSharedPreferences("qf_file_share", Context.MODE_PRIVATE)
            .getString("history", "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until minOf(array.length(), MAX_SHARE_HISTORY)) {
                val obj = array.optJSONObject(i) ?: continue
                val message = obj.optString("message")
                val legacyReceivedUri = if (message.startsWith("已接收并校验：")) message.removePrefix("已接收并校验：").trim() else ""
                val savedUri = obj.optString("savedUri").ifBlank { legacyReceivedUri.takeIf { it.startsWith("content://") }.orEmpty() }
                val displayMessage = if (legacyReceivedUri.isNotBlank()) "已接收并通过 SHA-256 校验" else message
                add(LanShareService.TransferResult(
                    name = obj.optString("name"),
                    bytes = obj.optLong("bytes"),
                    success = obj.optBoolean("success"),
                    message = displayMessage,
                    traceId = obj.optString("traceId"),
                    savedUri = savedUri,
                    sourceUri = obj.optString("sourceUri"),
                    mimeType = obj.optString("mimeType"),
                    direction = obj.optString("direction").ifBlank { LanShareService.DIRECTION_RECEIVED },
                    peerName = obj.optString("peerName"),
                    relativeFolder = obj.optString("relativeFolder"),
                    timestamp = obj.optLong("timestamp"),
                ))
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveTransferHistory(context: Context, history: List<LanShareService.TransferResult>) {
    runCatching {
        val array = JSONArray()
        history.take(MAX_SHARE_HISTORY).forEach { item ->
            array.put(JSONObject().apply {
                put("name", item.name)
                put("bytes", item.bytes)
                put("success", item.success)
                put("message", item.message)
                put("traceId", item.traceId)
                put("savedUri", item.savedUri)
                put("sourceUri", item.sourceUri)
                put("mimeType", item.mimeType)
                put("direction", item.direction)
                put("peerName", item.peerName)
                put("relativeFolder", item.relativeFolder)
                put("timestamp", item.timestamp)
            })
        }
        context.getSharedPreferences("qf_file_share", Context.MODE_PRIVATE)
            .edit().putString("history", array.toString()).apply()
    }
}
