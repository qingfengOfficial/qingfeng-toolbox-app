@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalView
import androidx.media3.ui.PlayerControlView
import androidx.media3.ui.PlayerView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.toolbox.allinone.imageviewer.AppImageLoader
import com.toolbox.allinone.imageviewer.ImageMeta
import com.toolbox.allinone.imageviewer.ImageViewerRoute
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.media.MediaPlayerRoute
import com.toolbox.allinone.reader.ReaderBookmark
import com.toolbox.allinone.reader.ReaderPreferences
import com.toolbox.allinone.reader.ReaderTheme
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.core.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider

@Composable
fun FilePreviewScreen(
    navController: NavController,
    uri: Uri,
    forceReader: Boolean = false
) {
    val context = LocalContext.current
    var loadState by remember(uri) { mutableStateOf<UiState<Pair<FileDescriptor, ParseResult>>>(UiState.Loading) }
    var converting by remember { mutableStateOf(false) }
    var targetExtension by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var checksum by remember(uri) { mutableStateOf<String?>(null) }
    var checksumLoading by remember(uri) { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var savingCopy by remember { mutableStateOf(false) }
    var favorite by remember(uri) { mutableStateOf(FileViewerSupport.isFavorite(context, uri)) }
    var readerPreferences by remember(uri) { mutableStateOf(ReaderPreferences()) }
    var readerBookmarks by remember(uri) { mutableStateOf<List<ReaderBookmark>>(emptyList()) }
    var readerPosition by remember(uri) { mutableIntStateOf(0) }
    var requestedReaderPosition by remember(uri) { mutableStateOf<Int?>(null) }
    var showReaderSettings by remember { mutableStateOf(false) }
    var showReaderBookmarks by remember { mutableStateOf(false) }
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uri) {
        loadState = withContext(Dispatchers.IO) {
            runCatching {
                FileSecurityGuard.ensureReadable(context.contentResolver, uri)
                val file = FileTypeDetector.detect(context.contentResolver, uri)
                val result = FileParser.parse(context.contentResolver, file)
                if (result is ParseResult.Error) error(result.message)
                FileViewerSupport.addRecent(context, file.uri, file.name)
                file to result
            }.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.message ?: "文件读取失败", it) }
            )
        }
    }

    LaunchedEffect(uri) {
        readerPreferences = container.readerPreferences.load(uri.toString())
        readerBookmarks = container.readerPreferences.bookmarks(uri.toString())
    }

    LaunchedEffect(showInfo, uri) {
        if (!showInfo || checksum != null) return@LaunchedEffect
        checksumLoading = true
        checksum = withContext(Dispatchers.IO) { FileViewerSupport.sha256(context, uri) }
        checksumLoading = false
    }

    val loaded = loadState as? UiState.Success<Pair<FileDescriptor, ParseResult>>
    val currentFile = loaded?.data?.first
    val currentBody = loaded?.data?.second
    val currentError = (loadState as? UiState.Error)?.message

    val saveFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { outputUri ->
        val file = currentFile ?: return@rememberLauncherForActivityResult
        val ext = targetExtension ?: return@rememberLauncherForActivityResult
        if (outputUri == null) return@rememberLauncherForActivityResult
        targetExtension = null
        scope.launch {
            val detail = withContext(Dispatchers.IO) {
                runCatching {
                    ConversionQueue.enqueue(context, file, ext, outputUri)
                    "已加入转换队列：${file.name} → ${ext.uppercase()}"
                }.getOrElse { it.message ?: "转换任务创建失败" }
            }
            message = detail
        }
    }

    val saveCopy = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { outputUri ->
        val source = currentFile ?: return@rememberLauncherForActivityResult
        if (outputUri == null) return@rememberLauncherForActivityResult
        savingCopy = true
        scope.launch {
            val detail = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(source.uri)?.use { input ->
                        context.contentResolver.openOutputStream(outputUri)?.use { output -> input.copyTo(output, 32 * 1024) }
                            ?: error("无法创建输出文件")
                    } ?: error("无法读取源文件")
                    "已保存副本"
                }.getOrElse { it.message ?: "保存副本失败" }
            }
            savingCopy = false
            message = detail
        }
    }

    val file = currentFile
    val body = currentBody
    val openError = currentError
    val spec = file?.let { FileViewerRegistry.spec(it) }
    val readerCapable = file != null && spec?.mode in setOf(FileViewerMode.PDF, FileViewerMode.TEXT, FileViewerMode.OFFICE)
    val readerMode = readerCapable

    LaunchedEffect(uri, file?.name, readerMode) {
        if (readerMode && file != null) {
            var segmentStart = android.os.SystemClock.elapsedRealtime()
            try {
                while (currentCoroutineContext().isActive) {
                    delay(30_000L)
                    val now = android.os.SystemClock.elapsedRealtime()
                    val delta = (now - segmentStart).coerceAtLeast(0L)
                    if (delta > 1000L) {
                        container.previewUsage.recordReading(uri.toString(), file.name, delta, false)
                    }
                    segmentStart = now
                }
            } finally {
                val now = android.os.SystemClock.elapsedRealtime()
                val delta = (now - segmentStart).coerceAtLeast(0L)
                if (delta > 1000L) {
                    container.previewUsage.recordReading(uri.toString(), file.name, delta, true)
                }
            }
        }
    }

    val view = LocalView.current
    DisposableEffect(readerMode, readerPreferences.keepScreenOn) {
        view.keepScreenOn = readerMode && readerPreferences.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            QfTopAppBar(
                title = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(file?.name ?: "文件预览", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            spec?.title ?: "正在读取文件",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = navController::popBackStack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    if (file != null) {
                        if (readerMode) {
                            IconButton(onClick = { showReaderBookmarks = true }) {
                                Icon(Icons.Default.Bookmarks, "书签")
                            }
                            IconButton(onClick = { showReaderSettings = true }) {
                                Icon(Icons.Default.Settings, "阅读设置")
                            }
                            val bookmarked = readerBookmarks.any { it.position == readerPosition }
                            IconButton(onClick = {
                                scope.launch {
                                    container.readerPreferences.toggleBookmark(
                                        uri.toString(),
                                        readerPosition,
                                        if (file.kind == FileKind.PDF) "第 ${readerPosition + 1} 页" else "位置 ${readerPosition}",
                                    )
                                    readerBookmarks = container.readerPreferences.bookmarks(uri.toString())
                                }
                            }) {
                                Icon(if (bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "书签当前阅读位置")
                            }
                        }
                        IconButton(onClick = {
                            favorite = FileViewerSupport.toggleFavorite(context, file.uri)
                        }) {
                            Icon(if (favorite) Icons.Default.Star else Icons.Default.StarBorder, "收藏")
                        }
                        IconButton(onClick = { FileViewerSupport.shareFile(context, file) }) {
                            Icon(Icons.Default.Share, "分享")
                        }
                        IconButton(onClick = { showInfo = true }) {
                            Icon(Icons.Default.Info, "文件信息")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PreviewHeroCard(
                    file = file,
                    favorite = favorite,
                    onFavorite = {
                        if (file != null) favorite = FileViewerSupport.toggleFavorite(context, file.uri)
                    },
                    onExternal = { file?.let { FileViewerSupport.openExternal(context, it.uri, it.mimeType) } },
                    onSaveCopy = { file?.let { saveCopy.launch(FileViewerSupport.suggestName(it, it.extension.ifBlank { "copy" })) } },
                    onConvert = { converting = true },
                    onOpenPlayer = { currentFile?.uri?.let { navController.navigate(MediaPlayerRoute.create(it)) } },
                    onOpenReader = { currentFile?.uri?.let { navController.navigate(FileReaderRoute.create(it)) } },
                    showReaderEntry = !forceReader,
                    onCopy = {
                        when (val result = body) {
                            is ParseResult.Text -> FileViewerSupport.copyText(context, file?.name ?: "文本", result.text)
                            is ParseResult.Office -> FileViewerSupport.copyText(context, file?.name ?: "文档", result.textPreview)
                            is ParseResult.Binary -> FileViewerSupport.copyText(context, file?.name ?: "二进制", result.hex)
                            else -> false
                        }
                    }
                )
            }
            openError?.let { errorMessage -> item { ViewerError(errorMessage) } }
            if (file != null && body != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("预览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(spec?.actionLabel ?: "打开", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                item {
                    ViewerBody(
                        context = context,
                        file = file,
                        parsed = body,
                        readerPreferences = readerPreferences,
                        requestedReaderPosition = requestedReaderPosition,
                        onReaderPositionChanged = { readerPosition = it },
                        onOpenImage = { navController.navigate(ImageViewerRoute.create(file.uri)) },
                    )
                }
            } else if (file == null && openError == null) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("正在读取文件…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showReaderSettings && readerMode) {
        ReaderSettingsSheet(
            preferences = readerPreferences,
            onDismiss = { showReaderSettings = false },
            onChanged = { next ->
                readerPreferences = next
                scope.launch { container.readerPreferences.save(uri.toString(), next) }
            },
        )
    }

    if (showReaderBookmarks && readerMode) {
        ReaderBookmarkSheet(
            bookmarks = readerBookmarks,
            onDismiss = { showReaderBookmarks = false },
            onSelect = { selected ->
                readerPosition = selected.position
                requestedReaderPosition = selected.position
                showReaderBookmarks = false
            },
        )
    }

    if (converting && file != null) {
        AlertDialog(
            onDismissRequest = { converting = false },
            title = { Text("转换文件") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("选择目标格式", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FileCapabilities.conversionOptions(file).forEach { option ->
                        OutlinedButton(
                            onClick = {
                                converting = false
                                targetExtension = option.extension
                                saveFile.launch(FileViewerSupport.suggestName(file, option.extension))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(option.title, fontWeight = FontWeight.SemiBold)
                                Text(option.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { converting = false }) { Text("取消") } }
        )
    }

    if (showInfo && file != null) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("文件信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoLine("名称", file.name)
                    InfoLine("类型", spec?.title ?: "未知")
                    InfoLine("扩展名", file.extension.ifBlank { "无" })
                    InfoLine("大小", FileViewerSupport.formatBytes(file.size))
                    InfoLine("MIME", file.mimeType.ifBlank { "未知" })
                    InfoLine("SHA-256", when {
                        checksumLoading -> "正在计算…"
                        else -> checksum ?: "无法计算"
                    })
                    when (val result = body) {
                        is ParseResult.Text -> InfoLine("编码", result.encoding)
                        is ParseResult.Pdf -> InfoLine("页数", "${result.pages} 页")
                        is ParseResult.Media -> InfoLine("时长", formatDuration(result.durationMs))
                        is ParseResult.Image -> {
                            InfoLine("尺寸", "${result.width} × ${result.height}")
                            InfoLine("比例", "${ImageMeta.aspectLabel(result.width, result.height)} · ${ImageMeta.megapixels(result.width, result.height)}")
                            InfoLine("形态", if (ImageMeta.isLongImage(result.width, result.height)) "长图" else if (ImageMeta.isPanorama(result.width, result.height)) "全景图" else "常规")
                        }
                        is ParseResult.Archive -> InfoLine("条目", "${result.entries.size} 个")
                        is ParseResult.Office -> InfoLine("内部资源", "${result.entryCount} 个")
                        else -> Unit
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { FileViewerSupport.openExternal(context, file.uri, file.mimeType); showInfo = false }) { Text("系统打开") }
                    TextButton(onClick = { showInfo = false }) { Text("关闭") }
                }
            }
        )
    }

    if (savingCopy) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("正在保存") },
            text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Text("正在创建本地副本…") } },
            confirmButton = {}
        )
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("处理结果") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("知道了") } }
        )
    }
}

@Composable
private fun PreviewHeroCard(
    file: FileDescriptor?,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onExternal: () -> Unit,
    onSaveCopy: () -> Unit,
    onConvert: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenReader: () -> Unit,
    showReaderEntry: Boolean = true,
    onCopy: () -> Unit
) {
    val mode = file?.let { FileViewerRegistry.spec(it).mode }
    val icon = when (mode) {
        FileViewerMode.IMAGE -> Icons.Default.Image
        FileViewerMode.PDF -> Icons.Default.PictureAsPdf
        FileViewerMode.MEDIA -> if (file?.kind == FileKind.AUDIO) Icons.Default.AudioFile else Icons.Default.PlayCircle
        FileViewerMode.TEXT -> Icons.Default.TextSnippet
        FileViewerMode.OFFICE -> Icons.Default.Description
        FileViewerMode.ARCHIVE -> Icons.Default.FolderZip
        FileViewerMode.BINARY, null -> Icons.Default.InsertDriveFile
    }
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(58.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(file?.name ?: "正在读取", fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (file != null) {
                        Text(
                            "${file.extension.uppercase().ifBlank { file.kind.name }} · ${FileViewerSupport.formatBytes(file.size)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            if (file != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    when (mode) {
                        FileViewerMode.MEDIA -> FilledTonalButton(onClick = onOpenPlayer, modifier = Modifier.weight(1f)) {
                            Icon(if (file.kind == FileKind.AUDIO) Icons.Default.Headphones else Icons.Default.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (file.kind == FileKind.AUDIO) "打开播放器" else "打开视频播放器")
                        }
                        FileViewerMode.PDF, FileViewerMode.TEXT, FileViewerMode.OFFICE, FileViewerMode.ARCHIVE -> if (
                            showReaderEntry && (mode != FileViewerMode.ARCHIVE || file.extension.equals("cbz", true))
                        ) {
                            FilledTonalButton(onClick = onOpenReader, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.MenuBook, null)
                                Spacer(Modifier.width(6.dp))
                                Text("进入阅读器")
                            }
                        }
                        else -> Unit
                    }
                    FilledTonalButton(onClick = onFavorite, modifier = Modifier.weight(1f)) {
                        Icon(if (favorite) Icons.Default.Star else Icons.Default.StarBorder, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (favorite) "已收藏" else "收藏")
                    }
                    OutlinedButton(onClick = onExternal, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.OpenInNew, null)
                        Spacer(Modifier.width(6.dp))
                        Text("系统打开")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    val hasCopy = mode == FileViewerMode.TEXT || mode == FileViewerMode.OFFICE || mode == FileViewerMode.BINARY
                    OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f), enabled = hasCopy) {
                        Icon(Icons.Default.ContentCopy, null)
                        Spacer(Modifier.width(6.dp))
                        Text("复制内容")
                    }
                    OutlinedButton(onClick = onSaveCopy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.FileCopy, null)
                        Spacer(Modifier.width(6.dp))
                        Text("另存副本")
                    }
                    OutlinedButton(onClick = onConvert, modifier = Modifier.weight(1f), enabled = FileCapabilities.conversionOptions(file).isNotEmpty()) {
                        Icon(Icons.Default.Transform, null)
                        Spacer(Modifier.width(6.dp))
                        Text("转换")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ViewerBody(
    context: Context,
    file: FileDescriptor,
    parsed: ParseResult,
    readerPreferences: ReaderPreferences,
    requestedReaderPosition: Int?,
    onReaderPositionChanged: (Int) -> Unit,
    onOpenImage: () -> Unit,
) {
    when (FileViewerRegistry.spec(file).mode) {
        FileViewerMode.IMAGE -> ImagePreviewCard(
            uri = file.uri,
            parseError = (parsed as? ParseResult.Error)?.message,
            onOpen = onOpenImage,
        )
        FileViewerMode.PDF -> PdfViewer(context, file.uri, (parsed as? ParseResult.Pdf)?.pages ?: 0, readerPreferences, requestedReaderPosition, onReaderPositionChanged)
        FileViewerMode.MEDIA -> if (file.kind == FileKind.AUDIO) AudioViewer(file) else VideoViewer(file)
        FileViewerMode.TEXT -> TextViewer(parsed as? ParseResult.Text, readerPreferences, requestedReaderPosition, onReaderPositionChanged)
        FileViewerMode.OFFICE -> OfficeViewer(parsed as? ParseResult.Office, readerPreferences, requestedReaderPosition, onReaderPositionChanged)
        FileViewerMode.ARCHIVE -> ArchiveViewer(parsed as? ParseResult.Archive)
        FileViewerMode.BINARY -> BinaryViewer(parsed as? ParseResult.Binary)
    }
}

/**
 * 文件预览里的图片卡：只做缩略展示与入口，真正的缩放/翻页/存相册在全屏 [com.toolbox.allinone.imageviewer.ImageViewerScreen]。
 * 解析失败时直接展示原因，避免出现一块什么都没有的空白卡。
 */
@Composable
private fun ImagePreviewCard(
    uri: Uri,
    parseError: String?,
    onOpen: () -> Unit,
) {
    val context = LocalContext.current
    val loader = remember(context) { AppImageLoader.get(context) }
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(Color.Black.copy(alpha = 0.92f))
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            if (parseError != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.BrokenImage, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(44.dp))
                    Text("无法读取这张图片", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(parseError, color = Color.White.copy(alpha = 0.66f), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context).data(uri).size(1600, 1600).crossfade(true).build(),
                    contentDescription = filePreviewDescription(uri),
                    imageLoader = loader,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                    },
                    success = { SubcomposeAsyncImageContent(Modifier.fillMaxSize()) },
                    error = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.BrokenImage, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(40.dp))
                            Text("无法解码，可能在设备上不受支持", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                        }
                    },
                )
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                shape = MaterialTheme.shapes.large,
                color = Color.Black.copy(alpha = 0.55f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.ZoomIn, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("全屏查看", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun filePreviewDescription(uri: Uri): String = "图片预览"

@Composable
private fun PdfViewer(
    context: Context,
    uri: Uri,
    pageCount: Int,
    preferences: ReaderPreferences,
    requestedPosition: Int?,
    onPositionChanged: (Int) -> Unit,
) {
    var pageIndex by remember(uri) { mutableIntStateOf(0) }
    val pageBitmap by produceState<Bitmap?>(initialValue = null, uri, pageIndex) {
        value = withContext(Dispatchers.IO) { renderPdfPage(context, uri, pageIndex) }
    }
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LaunchedEffect(pageIndex) { onPositionChanged(pageIndex) }
            LaunchedEffect(requestedPosition) {
                requestedPosition?.let { pageIndex = it.coerceIn(0, pageCount.coerceAtLeast(1) - 1) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PDF 阅读器", fontWeight = FontWeight.SemiBold)
                    Text("第 ${pageIndex + 1} / ${pageCount.coerceAtLeast(1)} 页", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) { Icon(Icons.Default.ChevronLeft, "上一页") }
                IconButton(onClick = { if (pageIndex + 1 < pageCount) pageIndex++ }, enabled = pageIndex + 1 < pageCount) { Icon(Icons.Default.ChevronRight, "下一页") }
            }
            val renderedPage = pageBitmap
            if (renderedPage != null) {
                Image(
                    renderedPage.asImageBitmap(),
                    "PDF 第 ${pageIndex + 1} 页",
                    Modifier.fillMaxWidth().background(readerBackground(preferences)),
                )
            } else {
                Box(Modifier.fillMaxWidth().height(360.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

private fun renderPdfPage(context: Context, uri: Uri, pageIndex: Int): Bitmap? = runCatching {
    val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@runCatching null
    pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            if (pageIndex !in 0 until renderer.pageCount) {
                null
            } else renderer.openPage(pageIndex).use { page ->
                val scale = (1080f / page.width.toFloat()).coerceIn(1f, 2f)
                val bitmap = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(AndroidColor.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }
}.getOrNull()

@Composable
private fun AudioViewer(file: FileDescriptor) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val state by container.media.state.collectAsStateWithLifecycle()
    LaunchedEffect(file.uri) {
        container.media.setMedia(file.uri.toString(), file.name, file.mimeType)
    }
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.fillMaxWidth().height(150.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraLarge),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(60.dp), tint = MaterialTheme.colorScheme.primary)
            }
            AndroidView(
                factory = { PlayerControlView(it) },
                update = { it.player = container.media.player },
                modifier = Modifier.fillMaxWidth().height(64.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("播放速度", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                    FilterChip(selected = state.speed == value, onClick = { container.media.setSpeed(value) }, label = { Text(value.toString().removeSuffix(".0") + "×") })
                }
            }
        }
    }
}

@Composable
private fun VideoViewer(file: FileDescriptor) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    LaunchedEffect(file.uri) {
        container.media.setMedia(file.uri.toString(), file.name, file.mimeType)
    }
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        AndroidView(
            factory = { PlayerView(it) },
            update = { view ->
                view.player = container.media.player
                view.useController = true
                view.controllerShowTimeoutMs = 3000
                view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )
    }
}

@Composable
private fun TextViewer(
    parsed: ParseResult.Text?,
    preferences: ReaderPreferences,
    requestedPosition: Int?,
    onPositionChanged: (Int) -> Unit,
) {
    val text = parsed?.text.orEmpty()
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }
            .collect { onPositionChanged(it) }
    }
    LaunchedEffect(requestedPosition) {
        requestedPosition?.let { scrollState.scrollTo(it.coerceIn(0, maxOf(0, scrollState.maxValue))) }
    }
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("文本阅读", fontWeight = FontWeight.SemiBold)
                    Text("编码：${parsed?.encoding.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (parsed?.truncated == true) "已截取" else "完整", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (text.isBlank()) {
                EmptyContent("文件内容为空")
            } else {
                SelectionContainer {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = preferences.fontSizeSp.sp, lineHeight = (preferences.fontSizeSp * preferences.lineSpacing).sp),
                        color = readerTextColor(preferences),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(scrollState).background(readerBackground(preferences))
                    )
                }
            }
        }
    }
}

@Composable
private fun OfficeViewer(
    parsed: ParseResult.Office?,
    preferences: ReaderPreferences,
    requestedPosition: Int?,
    onPositionChanged: (Int) -> Unit,
) {
    val preview = parsed?.textPreview.orEmpty()
    val scrollState = rememberScrollState()
    LaunchedEffect(requestedPosition) {
        requestedPosition?.let { scrollState.animateScrollTo(it.coerceAtLeast(0)) }
    }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }.collect { onPositionChanged(it) }
    }
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${parsed?.packageType.orEmpty()} 文档预览", fontWeight = FontWeight.SemiBold)
            Text("内部资源：${parsed?.entryCount ?: 0} 个", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (preview.isNotBlank()) {
                SelectionContainer {
                    Text(
                        preview,
                        color = readerTextColor(preferences),
                        fontSize = preferences.fontSizeSp.sp,
                        lineHeight = (preferences.fontSizeSp * preferences.lineSpacing).sp,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(scrollState).background(readerBackground(preferences))
                    )
                }
            } else {
                EmptyContent("暂未解析出可显示的正文，可使用“系统打开”交给文档应用处理。")
            }
        }
    }
}

@Composable
private fun ArchiveViewer(parsed: ParseResult.Archive?) {
    val entries = parsed?.entries.orEmpty().take(120)
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("归档内容 · ${entries.size} 个条目", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
            entries.forEach { entry ->
                ListItem(
                    leadingContent = { Icon(if (entry.directory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null) },
                    headlineContent = { Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(if (entry.directory) "目录" else FileViewerSupport.formatBytes(entry.size), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                )
            }
            if (parsed != null && parsed.entries.size > entries.size) {
                Text("已显示前 ${entries.size} 个条目", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    onDismiss: () -> Unit,
    onChanged: (ReaderPreferences) -> Unit,
) {
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("阅读设置", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("字号 ${preferences.fontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelLarge)
                Slider(value = preferences.fontSizeSp, onValueChange = { onChanged(preferences.copy(fontSizeSp = it)) }, valueRange = 12f..28f, steps = 7)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("行间距 ${"%.2f".format(preferences.lineSpacing)}", style = MaterialTheme.typography.labelLarge)
                Slider(value = preferences.lineSpacing, onValueChange = { onChanged(preferences.copy(lineSpacing = it)) }, valueRange = 1f..2.2f, steps = 5)
            }
            Text("阅读主题", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTheme.values().forEach { theme ->
                    FilterChip(selected = preferences.theme == theme, onClick = { onChanged(preferences.copy(theme = theme)) }, label = { Text(themeLabel(theme)) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("屏幕常亮")
                    Text("阅读时防止屏幕自动熄灭", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = preferences.keepScreenOn, onCheckedChange = { onChanged(preferences.copy(keepScreenOn = it)) })
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderBookmarkSheet(
    bookmarks: List<ReaderBookmark>,
    onDismiss: () -> Unit,
    onSelect: (ReaderBookmark) -> Unit,
) {
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("书签", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (bookmarks.isEmpty()) {
                Text("还没有书签", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp))
            } else {
                bookmarks.forEach { bookmark ->
                    ListItem(
                        headlineContent = { Text(bookmark.label) },
                        supportingContent = { Text("位置 ${bookmark.position}", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.clickable { onSelect(bookmark) },
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun themeLabel(theme: ReaderTheme): String = when (theme) {
    ReaderTheme.SYSTEM -> "跟随系统"
    ReaderTheme.PAPER -> "纸张"
    ReaderTheme.SEPIA -> "羊皮"
    ReaderTheme.GREEN -> "护眼"
    ReaderTheme.NIGHT -> "夜间"
    ReaderTheme.OLED -> "纯黑"
}

private fun readerBackground(preferences: ReaderPreferences): Color = when (preferences.theme) {
    ReaderTheme.SYSTEM -> Color.Transparent
    ReaderTheme.PAPER -> Color(0xFFFFFBF2)
    ReaderTheme.SEPIA -> Color(0xFFEFE3C9)
    ReaderTheme.GREEN -> Color(0xFFDCE5D2)
    ReaderTheme.NIGHT -> Color(0xFF191C20)
    ReaderTheme.OLED -> Color.Black
}

@Composable
private fun readerTextColor(preferences: ReaderPreferences): Color = when (preferences.theme) {
    ReaderTheme.SYSTEM -> MaterialTheme.colorScheme.onSurface
    ReaderTheme.PAPER -> Color(0xFF25282D)
    ReaderTheme.SEPIA -> Color(0xFF4A3D2E)
    ReaderTheme.GREEN -> Color(0xFF33402F)
    ReaderTheme.NIGHT -> Color(0xFFF0F2F5)
    ReaderTheme.OLED -> Color(0xFFF5F7FA)
}

@Composable
private fun BinaryViewer(parsed: ParseResult.Binary?) {
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("二进制预览", fontWeight = FontWeight.SemiBold)
            Text("Hex", style = MaterialTheme.typography.labelLarge)
            SelectionContainer { Text(parsed?.hex.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) }
            Text("可打印字符", style = MaterialTheme.typography.labelLarge)
            SelectionContainer { Text(parsed?.printable.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.heightIn(max = 140.dp).verticalScroll(rememberScrollState())) }
        }
    }
}

@Composable
private fun EmptyContent(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ViewerError(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(8.dp))
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

private fun formatDuration(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60)
}
