@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfTintedSurface
import com.toolbox.allinone.ui.theme.QfDropdownMenu
import com.toolbox.allinone.ui.theme.QfWavyLoadingProgress
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerControlView
import androidx.media3.ui.PlayerView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.toolbox.allinone.imageviewer.AppImageLoader
import com.toolbox.allinone.imageviewer.ImageMeta
import com.toolbox.allinone.imageviewer.ImageViewerRoute
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.core.UiState
import com.toolbox.allinone.media.MediaPlayerRoute
import com.toolbox.allinone.reader.ReaderBookmark
import com.toolbox.allinone.reader.ReaderPreferences
import com.toolbox.allinone.reader.ReaderTheme
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.material3.MochiMaterialTheme
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem

@Composable
fun FilePreviewScreen(
    navController: NavController,
    uri: Uri,
    forceReader: Boolean = false
) {
    MochiMaterialTheme(useMochiControls = true) { FilePreviewScreenContent(navController, uri, forceReader) }
}

@Composable
private fun FilePreviewScreenContent(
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
    var showMainMenu by remember { mutableStateOf(false) }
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
    val mode = spec?.mode
    val readerCapable = file != null && mode in setOf(FileViewerMode.PDF, FileViewerMode.TEXT, FileViewerMode.OFFICE)
    val readerMode = readerCapable
    val hasCopy = mode == FileViewerMode.TEXT || mode == FileViewerMode.OFFICE || mode == FileViewerMode.BINARY
    val hasConversion = file != null && FileCapabilities.conversionOptions(file).isNotEmpty()
    val immersive = file != null && (
        mode == FileViewerMode.IMAGE ||
            (mode == FileViewerMode.MEDIA && file.kind == FileKind.VIDEO)
        )
    val subtitle = previewSubtitle(file, spec, body)

    fun copyContent() {
        val current = file ?: return
        val copied = when (val result = body) {
            is ParseResult.Text -> FileViewerSupport.copyText(context, current.name, result.text)
            is ParseResult.Office -> FileViewerSupport.copyText(context, current.name, result.textPreview)
            is ParseResult.Binary -> FileViewerSupport.copyText(context, current.name, result.hex)
            else -> false
        }
        if (!copied) message = "当前文件没有可复制的内容"
    }

    fun openMenuAction(action: () -> Unit) {
        showMainMenu = false
        action()
    }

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
        containerColor = if (immersive) Color.Black else MaterialTheme.colorScheme.background,
        topBar = {
            if (file != null && immersive) {
                ImmersiveViewerTopBar(
                    title = file.name,
                    subtitle = subtitle,
                    favorite = favorite,
                    onBack = { navController.popBackStack() },
                    onFavorite = { favorite = FileViewerSupport.toggleFavorite(context, file.uri) },
                    menuExpanded = showMainMenu,
                    onDismissMenu = { showMainMenu = false },
                    onOpenMenu = { showMainMenu = true },
                ) {
                    ViewerOverflowItems(
                        file = file,
                        mode = mode,
                        showReaderEntry = false,
                        hasCopy = hasCopy,
                        hasConversion = hasConversion,
                        onOpenImage = { openMenuAction { navController.navigate(ImageViewerRoute.create(file.uri)) { launchSingleTop = true } } },
                        onOpenPlayer = { openMenuAction { navController.navigate(MediaPlayerRoute.create(file.uri)) { launchSingleTop = true } } },
                        onOpenReader = { openMenuAction { navController.navigate(FileReaderRoute.create(file.uri)) { launchSingleTop = true } } },
                        onOpenApkAnalyzer = { openMenuAction { navController.navigate(ApkAnalyzerRoute.create(file.uri)) { launchSingleTop = true } } },
                        onShare = { openMenuAction { FileViewerSupport.shareFile(context, file) } },
                        onSaveCopy = { openMenuAction { saveCopy.launch(FileViewerSupport.suggestName(file, file.extension.ifBlank { "copy" })) } },
                        onConvert = { openMenuAction { converting = true } },
                        onCopyContent = { openMenuAction { copyContent() } },
                        onExternal = { openMenuAction { FileViewerSupport.openExternal(context, file.uri, file.mimeType) } },
                        onInfo = { openMenuAction { showInfo = true } },
                    )
                }
            } else {
                QfTopAppBar(
                    title = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(file?.name ?: "文件预览", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                subtitle,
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
                            }
                            IconButton(onClick = { favorite = FileViewerSupport.toggleFavorite(context, file.uri) }) {
                                Icon(if (favorite) Icons.Default.Star else Icons.Default.StarBorder, "收藏")
                            }
                            Box {
                                IconButton(onClick = { showMainMenu = true }) {
                                    Icon(Icons.Default.MoreVert, "更多操作")
                                }
                                QfDropdownMenu(expanded = showMainMenu, onDismissRequest = { showMainMenu = false }) {
                                    ViewerOverflowItems(
                                        file = file,
                                        mode = mode,
                                        showReaderEntry = !forceReader && (mode in setOf(FileViewerMode.PDF, FileViewerMode.TEXT, FileViewerMode.OFFICE) ||
                                            (mode == FileViewerMode.ARCHIVE && file.extension.equals("cbz", true))),
                                        hasCopy = hasCopy,
                                        hasConversion = hasConversion,
                                        onOpenImage = { openMenuAction { navController.navigate(ImageViewerRoute.create(file.uri)) { launchSingleTop = true } } },
                                        onOpenPlayer = { openMenuAction { navController.navigate(MediaPlayerRoute.create(file.uri)) { launchSingleTop = true } } },
                                        onOpenReader = { openMenuAction { navController.navigate(FileReaderRoute.create(file.uri)) { launchSingleTop = true } } },
                                        onOpenApkAnalyzer = { openMenuAction { navController.navigate(ApkAnalyzerRoute.create(file.uri)) { launchSingleTop = true } } },
                                        onShare = { openMenuAction { FileViewerSupport.shareFile(context, file) } },
                                        onSaveCopy = { openMenuAction { saveCopy.launch(FileViewerSupport.suggestName(file, file.extension.ifBlank { "copy" })) } },
                                        onConvert = { openMenuAction { converting = true } },
                                        onCopyContent = { openMenuAction { copyContent() } },
                                        onExternal = { openMenuAction { FileViewerSupport.openExternal(context, file.uri, file.mimeType) } },
                                        onInfo = { openMenuAction { showInfo = true } },
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                file == null && openError == null -> {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        QfWavyLoadingProgress(modifier = Modifier.width(180.dp).height(16.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("正在读取文件…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                openError != null -> {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        ViewerError(openError)
                    }
                }
                file != null && body != null && spec != null -> {
                    if (file.kind == FileKind.APK) {
                        ApkViewerBody(
                            file = file,
                            onOpenAnalyzer = { navController.navigate(ApkAnalyzerRoute.create(file.uri)) { launchSingleTop = true } },
                            onExternal = { FileViewerSupport.openExternal(context, file.uri, file.mimeType) },
                        )
                    } else {
                        when (spec.mode) {
                            FileViewerMode.IMAGE -> ImageViewerBody(
                                file = file,
                                parsed = body as? ParseResult.Image,
                                onOpenImage = { navController.navigate(ImageViewerRoute.create(file.uri)) { launchSingleTop = true } },
                            )
                            FileViewerMode.PDF -> PdfViewer(
                                context = context,
                                uri = file.uri,
                                pageCount = (body as? ParseResult.Pdf)?.pages ?: 0,
                                preferences = readerPreferences,
                                requestedPosition = requestedReaderPosition,
                                onPositionChanged = { readerPosition = it },
                            )
                            FileViewerMode.MEDIA -> if (file.kind == FileKind.AUDIO) {
                                AudioViewer(file = file, onOpenPlayer = { navController.navigate(MediaPlayerRoute.create(file.uri)) { launchSingleTop = true } })
                            } else {
                                VideoViewer(file = file)
                            }
                            FileViewerMode.TEXT -> TextViewer(
                                parsed = body as? ParseResult.Text,
                                preferences = readerPreferences,
                                requestedPosition = requestedReaderPosition,
                                onPositionChanged = { readerPosition = it },
                            )
                            FileViewerMode.OFFICE -> OfficeViewer(
                                parsed = body as? ParseResult.Office,
                                preferences = readerPreferences,
                                requestedPosition = requestedReaderPosition,
                                onPositionChanged = { readerPosition = it },
                            )
                            FileViewerMode.ARCHIVE -> ArchiveViewer(parsed = body as? ParseResult.Archive)
                            FileViewerMode.BINARY -> BinaryViewer(file = file, parsed = body as? ParseResult.Binary)
                        }
                    }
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

private fun previewSubtitle(file: FileDescriptor?, spec: FileViewerSpec?, body: ParseResult?): String {
    if (file == null || spec == null) return spec?.title ?: "正在读取文件"
    val size = FileViewerSupport.formatBytes(file.size)
    if (file.kind == FileKind.APK) return "APK 安装包 · $size"
    return when (val result = body) {
        is ParseResult.Image -> "${spec.title} · ${result.width} × ${result.height} · $size"
        is ParseResult.Pdf -> "${spec.title} · ${result.pages} 页 · $size"
        is ParseResult.Media -> "${spec.title} · ${formatDuration(result.durationMs)} · $size"
        is ParseResult.Text -> "${spec.title} · ${result.encoding} · $size"
        is ParseResult.Office -> "${spec.title} · ${result.entryCount} 个资源 · $size"
        is ParseResult.Archive -> "${spec.title} · ${result.entries.size} 个条目 · $size"
        else -> "${spec.title} · ${file.extension.uppercase().ifBlank { file.kind.name }} · $size"
    }
}

@Composable
private fun ImmersiveViewerTopBar(
    title: String,
    subtitle: String,
    favorite: Boolean,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    menuExpanded: Boolean,
    onDismissMenu: () -> Unit,
    onOpenMenu: () -> Unit,
    menuContent: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.94f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(46.dp)) {
                Icon(Icons.Default.ArrowBack, "返回", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    "收藏",
                    tint = if (favorite) Color(0xFFFFC857) else Color.White,
                )
            }
            Box {
                IconButton(onClick = onOpenMenu) {
                    Icon(Icons.Default.MoreVert, "更多操作", tint = Color.White)
                }
                QfDropdownMenu(expanded = menuExpanded, onDismissRequest = onDismissMenu) {
                    menuContent()
                }
            }
        }
    }
}

@Composable
private fun ViewerOverflowItems(
    file: FileDescriptor,
    mode: FileViewerMode?,
    showReaderEntry: Boolean,
    hasCopy: Boolean,
    hasConversion: Boolean,
    onOpenImage: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenReader: () -> Unit,
    onOpenApkAnalyzer: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
    onConvert: () -> Unit,
    onCopyContent: () -> Unit,
    onExternal: () -> Unit,
    onInfo: () -> Unit,
) {
    if (mode == FileViewerMode.IMAGE) {
        QfDropdownMenuItem(
            text = { Text("全屏查看") },
            leadingIcon = { Icon(Icons.Default.Fullscreen, null) },
            onClick = onOpenImage,
        )
    }
    if (mode == FileViewerMode.MEDIA) {
        QfDropdownMenuItem(
            text = { Text("打开完整播放器") },
            leadingIcon = { Icon(Icons.Default.Headphones, null) },
            onClick = onOpenPlayer,
        )
    }
    if (file.kind == FileKind.APK) {
        QfDropdownMenuItem(
            text = { Text("打开 APK 分析器") },
            leadingIcon = { Icon(Icons.Default.Android, null) },
            onClick = onOpenApkAnalyzer,
        )
    }
    if (showReaderEntry) {
        QfDropdownMenuItem(
            text = { Text("进入阅读器") },
            leadingIcon = { Icon(Icons.Default.MenuBook, null) },
            onClick = onOpenReader,
        )
    }
    if (mode == FileViewerMode.IMAGE || mode == FileViewerMode.MEDIA || file.kind == FileKind.APK || showReaderEntry) {
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
    }
    QfDropdownMenuItem(
        text = { Text("分享") },
        leadingIcon = { Icon(Icons.Default.Share, null) },
        onClick = onShare,
    )
    QfDropdownMenuItem(
        text = { Text("另存副本") },
        leadingIcon = { Icon(Icons.Default.FileCopy, null) },
        onClick = onSaveCopy,
    )
    QfDropdownMenuItem(
        text = { Text(if (hasConversion) "转换格式" else "转换（当前格式暂不支持）") },
        enabled = hasConversion,
        leadingIcon = { Icon(Icons.Default.Transform, null) },
        onClick = onConvert,
    )
    if (hasCopy) {
        QfDropdownMenuItem(
            text = { Text("复制内容") },
            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
            onClick = onCopyContent,
        )
    }
    QfDropdownMenuItem(
        text = { Text("系统打开") },
        leadingIcon = { Icon(Icons.Default.OpenInNew, null) },
        onClick = onExternal,
    )
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    QfDropdownMenuItem(
        text = { Text("文件信息") },
        leadingIcon = { Icon(Icons.Default.Info, null) },
        onClick = onInfo,
    )
}

@Composable
private fun ImageViewerBody(
    file: FileDescriptor,
    parsed: ParseResult.Image?,
    onOpenImage: () -> Unit,
) {
    val context = LocalContext.current
    val loader = remember(context) { AppImageLoader.get(context) }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context).data(file.uri).size(2400, 2400).crossfade(true).build(),
            contentDescription = file.name,
            imageLoader = loader,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().clickable(onClick = onOpenImage),
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            },
            success = { SubcomposeAsyncImageContent(Modifier.fillMaxSize()) },
            error = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.BrokenImage, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(46.dp))
                        Text("无法解码这张图片", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("可以尝试用系统图片查看器打开", color = Color.White.copy(alpha = 0.62f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        parsed?.let { "${it.width} × ${it.height}" } ?: file.name,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${file.extension.uppercase().ifBlank { "IMAGE" }} · ${FileViewerSupport.formatBytes(file.size)} · 双指缩放 / 左右切换",
                        color = Color.White.copy(alpha = 0.66f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(onClick = onOpenImage) {
                    Icon(Icons.Default.Fullscreen, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("全屏查看")
                }
            }
        }
    }
}

@Composable
private fun ApkViewerBody(
    file: FileDescriptor,
    onOpenAnalyzer: () -> Unit,
    onExternal: () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(82.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF2E7D32)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Android, null, tint = Color.White, modifier = Modifier.size(46.dp))
                }
                Text(file.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "APK 安装包 · ${FileViewerSupport.formatBytes(file.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "查看包名、版本、签名证书、权限、组件与 ZIP 结构，并可按条目提取文件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(4.dp))
                FilledTonalButton(onClick = onOpenAnalyzer, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Android, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("打开 APK 分析器")
                }
                OutlinedButton(onClick = onExternal, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("交给系统打开")
                }
            }
        }
    }
}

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
    LaunchedEffect(pageIndex) { onPositionChanged(pageIndex) }
    LaunchedEffect(requestedPosition) {
        requestedPosition?.let { pageIndex = it.coerceIn(0, (pageCount.coerceAtLeast(1)) - 1) }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF202124)),
            contentAlignment = Alignment.Center,
        ) {
            val renderedPage = pageBitmap
            if (renderedPage != null) {
                Image(
                    renderedPage.asImageBitmap(),
                    "PDF 第 ${pageIndex + 1} 页",
                    Modifier.fillMaxSize().padding(6.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                CircularProgressIndicator(color = Color.White)
            }
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                    Icon(Icons.Default.ChevronLeft, "上一页")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "第 ${pageIndex + 1} / ${pageCount.coerceAtLeast(1)} 页",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        if (preferences.theme == ReaderTheme.SYSTEM) "PDF 阅读器" else "阅读主题：${themeLabel(preferences.theme)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { if (pageIndex + 1 < pageCount) pageIndex++ }, enabled = pageIndex + 1 < pageCount) {
                    Icon(Icons.Default.ChevronRight, "下一页")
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
private fun AudioViewer(
    file: FileDescriptor,
    onOpenPlayer: () -> Unit,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val state by container.media.state.collectAsStateWithLifecycle()
    LaunchedEffect(file.uri) {
        container.media.setMedia(file.uri.toString(), file.name, file.mimeType)
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(188.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        )
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.MusicNote,
                null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(86.dp),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                file.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${file.extension.uppercase().ifBlank { "AUDIO" }} · ${FileViewerSupport.formatBytes(file.size)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            AndroidView(
                factory = { PlayerControlView(it) },
                update = { it.player = container.media.player },
                modifier = Modifier.fillMaxWidth().height(72.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("倍速", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                MochiChip(
                    label = value.toString().removeSuffix(".0") + "×",
                    selected = state.speed == value,
                    onClick = { container.media.setSpeed(value) },
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        OutlinedButton(onClick = onOpenPlayer, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Headphones, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("打开完整播放器")
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun VideoViewer(file: FileDescriptor) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    LaunchedEffect(file.uri) {
        container.media.setMedia(file.uri.toString(), file.name, file.mimeType)
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    setBackgroundColor(AndroidColor.BLACK)
                }
            },
            update = { view ->
                view.player = container.media.player
                view.useController = true
                view.controllerShowTimeoutMs = 3000
                view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            },
            modifier = Modifier.fillMaxSize(),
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
        snapshotFlow { scrollState.value }.collect { onPositionChanged(it) }
    }
    LaunchedEffect(requestedPosition) {
        requestedPosition?.let { scrollState.scrollTo(it.coerceIn(0, maxOf(0, scrollState.maxValue))) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = readerBackground(preferences),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("文本阅读", fontWeight = FontWeight.SemiBold)
                        Text(
                            "编码：${parsed?.encoding.orEmpty().ifBlank { "未知" }} · ${text.length} 字符",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    ) {
                        Text(
                            if (parsed?.truncated == true) "已截取" else "完整",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (text.isBlank()) {
                    EmptyContent("文件内容为空")
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState)) {
                        SelectionContainer {
                            Text(
                                text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = preferences.fontSizeSp.sp,
                                    lineHeight = (preferences.fontSizeSp * preferences.lineSpacing).sp,
                                ),
                                color = readerTextColor(preferences),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                            )
                        }
                    }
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
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = readerBackground(preferences),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${parsed?.packageType.orEmpty().ifBlank { "Office" }} 文档", fontWeight = FontWeight.SemiBold)
                        Text(
                            "内部资源：${parsed?.entryCount ?: 0} 个 · ${preview.length} 字符正文",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(8.dp))
                if (preview.isNotBlank()) {
                    Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState)) {
                        SelectionContainer {
                            Text(
                                preview,
                                color = readerTextColor(preferences),
                                fontSize = preferences.fontSizeSp.sp,
                                lineHeight = (preferences.fontSizeSp * preferences.lineSpacing).sp,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                            )
                        }
                    }
                } else {
                    EmptyContent("暂未解析出可显示的正文，可从右上角菜单选择“系统打开”交给文档应用处理。")
                }
            }
        }
    }
}

@Composable
private fun ArchiveViewer(parsed: ParseResult.Archive?) {
    val entries = parsed?.entries.orEmpty()
    val folderCount = entries.count { it.directory }
    val fileCount = entries.size - folderCount
    val totalSize = entries.sumOf { if (it.directory) 0L else it.size }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF7B5448)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.FolderZip, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("归档内容", fontWeight = FontWeight.Bold)
                        Text(
                            "$folderCount 个文件夹 · $fileCount 个文件 · ${FileViewerSupport.formatBytes(totalSize)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (entries.isEmpty()) {
            item { EmptyContent("没有可显示的归档条目") }
        } else {
            items(entries) { entry ->
                val visual = mtFileVisual(entry.name, entry.directory)
                val shortName = entry.name.substringAfterLast('/').ifBlank { entry.name }
                val ext = entry.name.substringAfterLast('.', "").uppercase()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(visual.tile),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(visual.icon, null, tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(shortName, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (entry.directory) "文件夹" else listOf(ext.ifBlank { "文件" }, FileViewerSupport.formatBytes(entry.size)).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BinaryViewer(
    file: FileDescriptor,
    parsed: ParseResult.Binary?,
) {
    var tab by remember(file.uri) { mutableIntStateOf(0) }
    val content = if (tab == 0) parsed?.hex.orEmpty() else parsed?.printable.orEmpty()
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MochiChip(label = "HEX 十六进制", selected = tab == 0, onClick = { tab = 0 })
            MochiChip(label = "可打印字符", selected = tab == 1, onClick = { tab = 1 })
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
                if (content.isBlank()) {
                    Text("没有可预览的数据", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    SelectionContainer {
                        Text(
                            content,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        if (file.kind == FileKind.APK) {
            Text(
                "提示：APK 可在「工具 → APK 分析器」中查看清单、签名、权限与 ZIP 结构。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                QfSlider(value = preferences.fontSizeSp, onValueChange = { onChanged(preferences.copy(fontSizeSp = it)) }, valueRange = 12f..28f, steps = 7)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("行间距 ${"%.2f".format(preferences.lineSpacing)}", style = MaterialTheme.typography.labelLarge)
                QfSlider(value = preferences.lineSpacing, onValueChange = { onChanged(preferences.copy(lineSpacing = it)) }, valueRange = 1f..2.2f, steps = 5)
            }
            Text("阅读主题", style = MaterialTheme.typography.labelLarge)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReaderTheme.values().forEach { theme ->
                    MochiChip(label = themeLabel(theme), selected = preferences.theme == theme, onClick = { onChanged(preferences.copy(theme = theme)) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("屏幕常亮")
                    Text("阅读时防止屏幕自动熄灭", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                QfSwitch(checked = preferences.keepScreenOn, onCheckedChange = { onChanged(preferences.copy(keepScreenOn = it)) })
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

@Composable
private fun readerBackground(preferences: ReaderPreferences): Color = when (preferences.theme) {
    ReaderTheme.SYSTEM -> MaterialTheme.colorScheme.surface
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
    QfTintedSurface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(8.dp))
                Text("无法打开这个文件", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

private fun formatDuration(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60)
}