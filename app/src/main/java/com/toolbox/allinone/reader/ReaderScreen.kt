package com.toolbox.allinone.reader
import com.toolbox.allinone.feel.FeelDial
import com.toolbox.allinone.feel.QfBookmarkToggleButton
import com.toolbox.allinone.feel.QfHighlightSearchText
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import com.toolbox.reader.core.ReaderCore
import com.toolbox.allinone.ui.theme.QfVoyagePalette
import com.toolbox.reader.core.TxtChapterDetector
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.net.Uri
import android.net.ConnectivityManager
import android.graphics.Typeface
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import io.legado.app.feature.reader.components.ioscurl.IosCurlTurn
import io.legado.app.feature.reader.core.transition.ReaderTurnDirection
import io.legado.app.feature.reader.core.transition.ioscurl.gesture.CurlTouchKind
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider

/**
 * 独立文档阅读器（微信读书风格）
 *  - 四种主题：系统 / 纸页 / 夜间 / OLED
 *  - 字号滑杆（12-32sp）+ 行距滑杆（1.0-2.4）
 *  - 书签记忆 + 阅读进度条 + 目录占位
 */
@Composable
fun ReaderScreen(
    navController: NavController,
    uri: Uri,
) {
    MochiMaterialTheme(useMochiControls = true) { ReaderScreenContent(navController, uri) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderScreenContent(
    navController: NavController,
    uri: Uri,
) {
    val context = LocalContext.current
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    val uriHandler = LocalUriHandler.current
    val activity = remember(context) { context.findHostActivity() }
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    var chapterPrefetchJob by remember(uri) { mutableStateOf<Job?>(null) }
    var prefetchedChapterIndex by remember(uri) { mutableIntStateOf(-1) }
    var progressScope by remember(uri) { mutableStateOf(ReaderProgressScope.CHAPTER) }
    var seekPreview by remember(uri) { mutableStateOf<Float?>(null) }

    DisposableEffect(uri) {
        onDispose { chapterPrefetchJob?.cancel() }
    }

    var textContent by remember(uri) { mutableStateOf("") }
    var paginationContent by remember(uri) { mutableStateOf<String?>(null) }
    var trustedLocalAssetRoot by remember(uri) { mutableStateOf<String?>(null) }
    var internalLinkOffsets by remember(uri) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var supportsSafAssetFolder by remember(uri) { mutableStateOf(false) }
    var paginationBaseUri by remember(uri) { mutableStateOf("") }
    var streamableTextUri by remember(uri) { mutableStateOf<String?>(null) }
    var nextTextSourceOffset by remember(uri) { mutableIntStateOf(0) }
    var hasMoreLocalText by remember(uri) { mutableStateOf(false) }
    var loadingMoreText by remember(uri) { mutableStateOf(false) }
    var fileName by remember(uri) { mutableStateOf("文档") }
    var loading by remember(uri) { mutableStateOf(true) }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    var chapterError by remember(uri) { mutableStateOf<String?>(null) }
    var failedChapterIndex by remember(uri) { mutableIntStateOf(-1) }

    // 阅读偏好
    var preferences by remember(uri) { mutableStateOf(ReaderPreferences()) }
    var documentReloadKey by remember(uri) { mutableIntStateOf(0) }
    var bookmarks by remember(uri) { mutableStateOf<List<ReaderBookmark>>(emptyList()) }
    var customTypeface by remember(uri) { mutableStateOf<Typeface?>(null) }
    var fontLoadError by remember(uri) { mutableStateOf<String?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsSpeaking by remember(uri) { mutableStateOf(false) }
    val finalUtteranceId = remember { AtomicReference("") }
    val tts = remember(context) {
        TextToSpeech(context.applicationContext) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }
    LaunchedEffect(ttsReady) {
        if (ttsReady) {
            val languageResult = tts.setLanguage(Locale.SIMPLIFIED_CHINESE)
            if (languageResult == TextToSpeech.LANG_MISSING_DATA || languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault())
            }
        }
    }
    LaunchedEffect(ttsReady, preferences.speechRate) {
        if (ttsReady) tts.setSpeechRate(preferences.speechRate.coerceIn(0.7f, 1.6f))
    }
    DisposableEffect(tts) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                if (utteranceId == finalUtteranceId.get()) ttsSpeaking = false
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == finalUtteranceId.get()) ttsSpeaking = false
            }
        })
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }
    val fontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selectedUri ->
        if (selectedUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(selectedUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val next = preferences.copy(fontUri = selectedUri.toString())
            preferences = next
            fontLoadError = null
            scope.launch { container.readerPreferences.save(uri.toString(), next) }
        }
    }
    val assetFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            val permissionSaved = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                context.contentResolver.persistedUriPermissions.any { it.uri == treeUri && it.isReadPermission }
            }.getOrDefault(false)
            if (permissionSaved) {
                val oldTreeUri = preferences.assetTreeUri
                if (!oldTreeUri.isNullOrBlank() && oldTreeUri != treeUri.toString()) {
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            Uri.parse(oldTreeUri),
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
                val next = preferences.copy(assetTreeUri = treeUri.toString())
                preferences = next
                scope.launch { container.readerPreferences.save(uri.toString(), next) }
                documentReloadKey++
            } else {
                error = "无法保存图片目录授权，请重新选择并允许读取权限。"
            }
        }
    }
    // 字体解析：导入的字体文件优先，其次使用内置字族；两者都参与分页重排。
    LaunchedEffect(preferences.fontUri, preferences.fontFamily) {
        val selected = preferences.fontUri
        fontLoadError = null
        if (selected.isNullOrBlank()) {
            customTypeface = preferences.fontFamily.toTypeface()
        } else {
            val loadedFont = withContext(Dispatchers.IO) {
                runCatching {
                    val cacheFile = File(context.cacheDir, "reader-font-${selected.hashCode()}.font")
                    if (!cacheFile.exists() || cacheFile.length() <= 0L) {
                        val tempFile = File(context.cacheDir, "reader-font-${selected.hashCode()}.tmp")
                        try {
                            var total = 0
                            context.contentResolver.openInputStream(Uri.parse(selected))?.use { input ->
                                tempFile.outputStream().use { output ->
                                    val buffer = ByteArray(8192)
                                    while (true) {
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        total += count
                                        require(total <= MAX_FONT_BYTES) { "字体文件超过 5 MB 限制" }
                                        output.write(buffer, 0, count)
                                    }
                                }
                            } ?: error("无法读取字体文件，请重新导入")
                            require(total > 0) { "字体文件为空" }
                            if (cacheFile.exists()) cacheFile.delete()
                            if (!tempFile.renameTo(cacheFile)) {
                                tempFile.copyTo(cacheFile, overwrite = true)
                                tempFile.delete()
                            }
                        } catch (failure: Throwable) {
                            tempFile.delete()
                            cacheFile.delete()
                            throw failure
                        }
                    }
                    Typeface.createFromFile(cacheFile)
                }
            }
            customTypeface = loadedFont.getOrNull()
            fontLoadError = loadedFont.exceptionOrNull()?.message?.take(120)
                ?: if (loadedFont.isFailure) "字体加载失败，将使用默认字体" else null
        }
    }
    // Honor the reader's keep-screen-on setting only while this reader destination is visible.
    DisposableEffect(activity, preferences.keepScreenOn) {
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (preferences.keepScreenOn) activity?.window?.addFlags(flag)
        else activity?.window?.clearFlags(flag)
        onDispose {
            if (preferences.keepScreenOn) activity?.window?.clearFlags(flag)
        }
    }
    DisposableEffect(activity, preferences.screenBrightness) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window != null) {
            val params = window.attributes
            params.screenBrightness = if (preferences.screenBrightness < 0f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            else preferences.screenBrightness.coerceIn(0.15f, 1f)
            window.attributes = params
        }
        onDispose {
            if (window != null) {
                val params = window.attributes
                params.screenBrightness = originalBrightness
                window.attributes = params
            }
        }
    }
    var showSettings by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var readerChromeVisible by remember(uri) { mutableStateOf(false) }
    var autoTurnRemaining by remember(uri) { mutableIntStateOf(0) }
    val readerLifecycleOwner = LocalLifecycleOwner.current
    var readerResumed by remember {
        mutableStateOf(readerLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var todayReadingSeconds by remember { mutableIntStateOf(ReaderReadingStatsStore.todaySeconds(context)) }
    val readingGoalMinutes = remember { ReaderReadingStatsStore.goalMinutes(context) }
    DisposableEffect(readerLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> readerResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> readerResumed = false
                else -> Unit
            }
        }
        readerLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { readerLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(readerResumed) {
        if (!readerResumed) return@LaunchedEffect
        while (isActive) {
            delay(60_000)
            ReaderReadingStatsStore.addSeconds(context, 60)
            todayReadingSeconds = ReaderReadingStatsStore.todaySeconds(context)
        }
    }
    // 只记录“第几屏”，不记录像素。滚动中每一像素都写状态会让整页重组，长文阅读会明显卡。
    var scrollPageIndex by remember(uri) { mutableIntStateOf(0) }
    val scrollState = rememberScrollState()
    val readerLazyListState = rememberLazyListState()
    var readingViewportWidthPx by remember(uri) { mutableIntStateOf(0) }
    var readingViewportHeightPx by remember(uri) { mutableIntStateOf(0) }
    val iosCurlTurn = remember(uri) { IosCurlTurn() }
    var iosCurlDirection by remember(uri) { mutableStateOf<ReaderTurnDirection?>(null) }
    DisposableEffect(iosCurlTurn) {
        onDispose { iosCurlTurn.reset() }
    }
    var showToc by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchHighlight by remember(uri) { mutableStateOf<IntRange?>(null) }
    var savedProgress by remember(uri) { mutableIntStateOf(0) }
    val shelfRepository = remember { ReaderLibraryRepository(context) }
    val shelfId = remember(uri) { readerShelfId(uri) }

    var remoteChapters by remember(uri) { mutableStateOf<List<ReaderSourceChapter>>(emptyList()) }
    // EPUB 目录标题（来自 NCX/nav）；非空时优先用它定位章节起点。
    var localChapterTitles by remember(uri) { mutableStateOf<List<String>>(emptyList()) }
    var activeRemoteChapterIndex by remember(uri) { mutableIntStateOf(0) }
    var savedReadOffset by remember(uri) { mutableIntStateOf(0) }
    var restoreReadOffset by remember(uri) { mutableIntStateOf(-1) }
    var textLayoutResult by remember(uri) { mutableStateOf<TextLayoutResult?>(null) }
    var paginatedPages by remember(uri) { mutableStateOf<List<io.legado.app.feature.reader.core.model.ReaderPage>>(emptyList()) }
    var currentPaginatedPageIndex by remember(uri) { mutableIntStateOf(0) }
    var sharedSelectionRange by remember(uri) { mutableStateOf<IntRange?>(null) }
    var crossChapterSelection by remember(uri) { mutableStateOf<ReaderCrossChapterSelection?>(null) }
    var chapterTextCache by remember(uri) { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var selectionAnchorChapterIndex by remember(uri) { mutableIntStateOf(-1) }
    var selectionAnchorOffset by remember(uri) { mutableIntStateOf(-1) }
    var selectionToolbarPageIndex by remember(uri) { mutableIntStateOf(0) }
    var selectionDragActive by remember(uri) { mutableStateOf(false) }
    var selectionPointerX by remember(uri) { mutableStateOf(0f) }
    var selectionPointerY by remember(uri) { mutableStateOf(0f) }
    var selectionEdgeDirection by remember(uri) { mutableIntStateOf(0) }
    var isPaginating by remember(uri) { mutableStateOf(false) }
    var paginationError by remember(uri) { mutableStateOf<String?>(null) }
    LaunchedEffect(
        uri, activeRemoteChapterIndex, textContent.length, preferences.pageTurnMode,
        preferences.fontSizeSp, preferences.lineSpacing, preferences.horizontalMarginDp,
        preferences.firstLineIndent, preferences.textAlignment, customTypeface,
        readingViewportWidthPx, readingViewportHeightPx,
    ) {
        // A content/layout transaction invalidates the two captured pages; never leave an old
        // curl transaction attached to a newly paginated chapter or viewport.
        if (iosCurlDirection != null) {
            iosCurlTurn.reset()
            iosCurlDirection = null
        }
    }

    LaunchedEffect(readerChromeVisible) {
        if (!readerChromeVisible) seekPreview = null
    }
    LaunchedEffect(progressScope) { seekPreview = null }

    val readerDensity = LocalDensity.current.density
    val contentTopPaddingPx = with(LocalDensity.current) { 8.dp.toPx() }
    val horizontalSwipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    // The index contains only measured line anchors, never a duplicate of the chapter text.
    // Compose invalidates it when font size, line spacing, width or viewport height changes.
    val readerPageAnchors = remember(textLayoutResult, readingViewportHeightPx, scrollState.maxValue, contentTopPaddingPx) {
        ReaderPageMap.build(
            layout = textLayoutResult,
            viewportHeightPx = readingViewportHeightPx,
            contentTopPaddingPx = contentTopPaddingPx,
            maxScrollPx = scrollState.maxValue,
        )
    }

    LaunchedEffect(uri, documentReloadKey) {
        loading = true
        error = null
        textContent = ""
        sharedSelectionRange = null
        crossChapterSelection = null
        chapterTextCache = emptyMap()
        selectionAnchorChapterIndex = -1
        selectionAnchorOffset = -1
        selectionToolbarPageIndex = 0
        selectionDragActive = false
        selectionEdgeDirection = 0
        paginationContent = null
        trustedLocalAssetRoot = null
        internalLinkOffsets = emptyMap()
        supportsSafAssetFolder = false
        paginationBaseUri = ""
        streamableTextUri = null
        nextTextSourceOffset = 0
        hasMoreLocalText = false
        loadingMoreText = false
        textLayoutResult = null
        paginatedPages = emptyList()
        currentPaginatedPageIndex = 0
        scrollPageIndex = 0
        // 加载遮罩显示期间阅读列表不在组合中，scrollToItem 可能一直等待布局而永不返回。
        // 加超时只做“尽力复位”，绝不能阻塞正文加载。
        withTimeoutOrNull(1_000) { scrollState.scrollTo(0) }
        withTimeoutOrNull(1_000) { readerLazyListState.scrollToItem(0) }
        remoteChapters = emptyList()
        activeRemoteChapterIndex = 0
        localChapterTitles = emptyList()
        var loadWatchdog: Job? = null
        try {
        // 文件解析在 IO 线程上执行，极端情况下可能长时间不返回。看门狗保证加载遮罩
        // 不会无限停留：超时后显示可读错误，用户可返回重试。
        loadWatchdog = launch {
            delay(30_000)
            if (loading) {
                error = "打开超时：文件解析时间过长或文件授权已失效，请返回后重试。"
                loading = false
            }
        }
        val existingBook = shelfRepository.get(shelfId)
        savedProgress = existingBook?.progress ?: 0
        savedReadOffset = existingBook?.readOffset ?: 0
        restoreReadOffset = savedReadOffset
        bookmarks = container.readerPreferences.bookmarks(uri.toString())
        val loadedPreferences = container.readerPreferences.load(uri.toString())
        preferences = loadedPreferences
            val loadedDocument = withContext(Dispatchers.IO) {
                if (uri.scheme == "qfbook" && uri.host == ReaderOnlineRepository.SOURCE_CUSTOM) {
                    val sourceId = uri.getQueryParameter("sourceId")?.takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("自定义书源标识缺失，请重新从书库打开")
                    val bookUrl = uri.getQueryParameter("bookUrl")?.takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("书籍地址缺失")
                    val title = uri.getQueryParameter("title")?.takeIf { it.isNotBlank() } ?: "在线书籍"
                    val author = uri.getQueryParameter("author")?.takeIf { it.isNotBlank() }.orEmpty()
                    val pool = container.readerBookSourceEnginePool
                    val toc = pool.listChapters(sourceId, bookUrl)
                    require(toc.isNotEmpty()) { "该书源没有返回可读章节" }
                    val storedIndex = (existingBook?.chapterIndex ?: 0).coerceIn(0, toc.lastIndex)
                    val body = pool.readChapter(sourceId, toc[storedIndex].url, toc[storedIndex].title, bookUrl)
                    ReaderDocumentLoad(
                        content = LocalBookContent(
                            title + if (author.isNotBlank()) " · $author" else "",
                            body,
                            htmlBaseUri = toc[storedIndex].url,
                        ),
                        remoteChapters = toc,
                        activeChapterIndex = storedIndex,
                    )
                } else {
                    val document = if (uri.scheme == "qfbook" && uri.host in setOf(ReaderOnlineRepository.SOURCE_GUTENBERG, ReaderOnlineRepository.SOURCE_WIKISOURCE)) {
                        val source = uri.host ?: ReaderOnlineRepository.SOURCE_GUTENBERG
                        val title = uri.getQueryParameter("title")?.takeIf { it.isNotBlank() } ?: "在线书籍 ${uri.lastPathSegment.orEmpty()}"
                        val author = uri.getQueryParameter("author")?.takeIf { it.isNotBlank() }.orEmpty()
                        val id = uri.lastPathSegment?.toIntOrNull() ?: throw IllegalArgumentException("在线书籍编号无效")
                        val body = ReaderOnlineRepository(context).readText(id, source)
                        LocalBookContent(title + if (author.isNotBlank()) " · $author" else "", body)
                    } else {
                        ReaderLocalBookLoader.load(context, uri, loadedPreferences.assetTreeUri)
                    }
                    ReaderDocumentLoad(content = document)
                }
            }
            remoteChapters = loadedDocument.remoteChapters
            activeRemoteChapterIndex = loadedDocument.activeChapterIndex
            val activeChapter = remoteChapters.getOrNull(activeRemoteChapterIndex)
            val bookTitle = loadedDocument.content.title.ifBlank { "文档" }
            fileName = if (activeChapter != null && remoteChapters.size > 1) "$bookTitle · ${activeChapter.title}" else bookTitle
            val savedChapterMatches = existingBook?.chapterIndex == activeRemoteChapterIndex
            val anchor = if (remoteChapters.isNotEmpty() && !savedChapterMatches) 0 else savedReadOffset
            savedReadOffset = anchor
            restoreReadOffset = anchor
            val document = loadedDocument.content
            val htmlContent = document.paginationContent ?: document.text.takeIf { ReaderHtmlPagination.looksLikeHtml(it) }
            paginationContent = htmlContent
            trustedLocalAssetRoot = document.trustedLocalAssetRoot
            internalLinkOffsets = document.internalLinkOffsets
            supportsSafAssetFolder = document.supportsSafAssetFolder
            paginationBaseUri = document.htmlBaseUri
            localChapterTitles = document.chapterTitles
            textContent = if (htmlContent != null) ReaderHtmlPagination.extractPlainText(
                htmlContent, document.trustedLocalAssetRoot, document.htmlBaseUri,
            ) else document.text
            chapterTextCache = if (remoteChapters.isNotEmpty()) mapOf(activeRemoteChapterIndex to textContent) else emptyMap()
            streamableTextUri = document.textSourceUri
            nextTextSourceOffset = document.nextSourceCharOffset
            hasMoreLocalText = document.truncated && document.textSourceUri != null
            if (document.truncated && document.textSourceUri == null) {
                textContent += "\n\n（当前文件解析器仅提供部分正文预览；此格式暂不支持继续分段读取。）"
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (cause: Exception) {
            error = cause.message ?: "无法打开这本书"
            textContent = ""
            paginationContent = null
            trustedLocalAssetRoot = null
            internalLinkOffsets = emptyMap()
            supportsSafAssetFolder = false
            paginationBaseUri = ""
        } finally {
            loadWatchdog?.cancel()
            loading = false
        }
    }

    // Restore a character anchor after text layout completes, not just a pixel value.
    // This keeps the reader near the same sentence after a font/line-spacing change or relaunch.
    LaunchedEffect(uri, textContent, loading, restoreReadOffset, textLayoutResult, paginatedPages, savedProgress, remoteChapters, preferences.pageTurnMode) {
        if (!loading && textContent.isNotBlank() && restoreReadOffset >= 0 &&
            preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL
        ) {
            if (restoreReadOffset > 0) {
                val readyPages = withTimeoutOrNull(10_000) {
                    snapshotFlow { paginatedPages }.first { it.isNotEmpty() }
                }.orEmpty()
                if (readyPages.isNotEmpty()) {
                    val targetPage = readyPages.indexOfLast { page ->
                        page.elements.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                            .minOfOrNull { it.chapterPosition }?.let { it <= restoreReadOffset } == true
                    }.coerceAtLeast(0)
                    if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
                        readerLazyListState.scrollToItem(targetPage)
                    } else if (readingViewportHeightPx > 0) {
                        val requestedTop = targetPage * readingViewportHeightPx
                        val maxValue = snapshotFlow { scrollState.maxValue }.first { it > 0 || requestedTop == 0 }
                        scrollState.scrollTo(requestedTop.coerceIn(0, maxValue))
                    }
                } else {
                    val layout = textLayoutResult
                    val safeTop = if (layout != null) runCatching {
                        (layout.getLineTop(layout.getLineForOffset(restoreReadOffset.coerceIn(0, textContent.length))) + contentTopPaddingPx).toInt()
                    }.getOrElse { (scrollState.maxValue * (restoreReadOffset.toFloat() / textContent.length.coerceAtLeast(1))).toInt() }
                    else (scrollState.maxValue * (restoreReadOffset.toFloat() / textContent.length.coerceAtLeast(1))).toInt()
                    scrollState.scrollTo(safeTop.coerceIn(0, scrollState.maxValue))
                }
            } else if (remoteChapters.isEmpty() && savedProgress > 0) {
                val readyPages = withTimeoutOrNull(10_000) {
                    snapshotFlow { paginatedPages }.first { it.isNotEmpty() }
                }.orEmpty()
                if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && readyPages.isNotEmpty()) {
                    val target = ((readyPages.lastIndex.coerceAtLeast(0)) * (savedProgress / 100f)).toInt()
                        .coerceIn(0, readyPages.lastIndex.coerceAtLeast(0))
                    readerLazyListState.scrollToItem(target)
                } else {
                    val maxValue = snapshotFlow { scrollState.maxValue }.first { it > 0 || textContent.length < 1000 }
                    if (maxValue > 0) scrollState.scrollTo((maxValue * (savedProgress / 100f)).toInt().coerceIn(0, maxValue))
                    else scrollState.scrollTo(0)
                }
            } else {
                scrollState.scrollTo(0)
                readerLazyListState.scrollToItem(0)
            }
            restoreReadOffset = -1
        }
    }

    /** Resolve the nearest character anchor at the actual vertical scroll offset inside a measured page. */
    fun measuredPageCharacterOffsetAtY(
        page: io.legado.app.feature.reader.core.model.ReaderPage,
        yPx: Float,
    ): Int? {
        val anchors = page.elements.mapNotNull { element ->
            when (element) {
                is io.legado.app.feature.reader.core.model.ReaderElement.Text ->
                    Triple(element.bounds.top, element.bounds.bottom, element.chapterPosition to (element.chapterPosition + element.value.length))
                is io.legado.app.feature.reader.core.model.ReaderElement.Image ->
                    Triple(element.bounds.top, element.bounds.bottom, element.chapterPosition to element.chapterPosition)
                is io.legado.app.feature.reader.core.model.ReaderElement.Spacer ->
                    Triple(element.bounds.top, element.bounds.bottom, element.chapterPosition to element.chapterPosition)
                is io.legado.app.feature.reader.core.model.ReaderElement.RoleCast ->
                    Triple(element.bounds.top, element.bounds.bottom, element.chapterPosition to element.chapterPosition)
                is io.legado.app.feature.reader.core.model.ReaderElement.BgmScene ->
                    Triple(element.bounds.top, element.bounds.bottom, element.chapterPosition to element.chapterPosition)
                else -> null
            }
        }.sortedBy { it.first }
        return anchors.firstOrNull { yPx <= it.second }?.third?.first
            ?: anchors.lastOrNull()?.third?.second
    }

    // Debounced progress writes persist the first visible character for both continuous and paged modes.
    LaunchedEffect(uri, textContent, loading, remoteChapters, activeRemoteChapterIndex, preferences.pageTurnMode) {
        if (loading || textContent.isBlank()) return@LaunchedEffect
        snapshotFlow {
            // 只把滚动/翻页当作“发生了变化”的信号；真正的进度计算放到 debounce 之后，
            // 避免滚动时每一帧都在主线程算字符位置（正文长时这就是卡顿来源）。
            scrollState.value
            scrollState.maxValue
            readerLazyListState.firstVisibleItemIndex
            readerLazyListState.firstVisibleItemScrollOffset
            currentPaginatedPageIndex
            paginatedPages.size
            isPaginating
            Unit
        }.debounce(600).collect {
            val pagedMode = preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL
            val paged = pagedMode && paginatedPages.isNotEmpty()
            val continuousPages = preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()
            val verticalFallback = preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isEmpty() && paginationError != null
            if (isPaginating || (pagedMode && !paged) || (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && !continuousPages && !verticalFallback)) {
                return@collect
            }
            val continuousPageIndex = if (continuousPages) readerLazyListState.firstVisibleItemIndex.coerceIn(0, paginatedPages.lastIndex) else 0
            val continuousFraction = if (continuousPages && readingViewportHeightPx > 0) {
                (continuousPageIndex + readerLazyListState.firstVisibleItemScrollOffset.toFloat() / readingViewportHeightPx)
                    .div(paginatedPages.lastIndex.coerceAtLeast(1)).coerceIn(0f, 1f)
            } else 0f
            val localFraction = if (paged || continuousPages) {
                if (paginatedPages.size <= 1) 0f else if (paged) {
                    (currentPaginatedPageIndex.toFloat() / paginatedPages.lastIndex).coerceIn(0f, 1f)
                } else continuousFraction
            } else {
                val maxValue = scrollState.maxValue
                if (maxValue <= 0) 0f else (scrollState.value.toFloat() / maxValue).coerceIn(0f, 1f)
            }
            val overallProgress = if (remoteChapters.isNotEmpty()) {
                (((activeRemoteChapterIndex + localFraction) / remoteChapters.size.coerceAtLeast(1)) * 100f).toInt().coerceIn(0, 100)
            } else (localFraction * 100f).toInt().coerceIn(0, 100)
            val charOffset = if (paged) {
                paginatedPages.getOrNull(currentPaginatedPageIndex)?.elements
                    ?.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                    ?.minOfOrNull { it.chapterPosition }
                    ?: (textContent.length * localFraction).toInt().coerceIn(0, textContent.length)
            } else if (continuousPages) {
                measuredPageCharacterOffsetAtY(
                    paginatedPages[continuousPageIndex],
                    readerLazyListState.firstVisibleItemScrollOffset.toFloat(),
                ) ?: (textContent.length * localFraction).toInt().coerceIn(0, textContent.length)
            } else {
                val layout = textLayoutResult
                val visibleY = (scrollState.value - contentTopPaddingPx).coerceAtLeast(0f)
                if (layout != null) runCatching {
                    val line = layout.getLineForVerticalPosition(visibleY)
                    layout.getLineStart(line).coerceIn(0, textContent.length)
                }.getOrElse { (textContent.length * localFraction).toInt().coerceIn(0, textContent.length) }
                else (textContent.length * localFraction).toInt().coerceIn(0, textContent.length)
            }
            if (textContent.isNotBlank() &&
                (preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL || paginatedPages.isNotEmpty() || textContent.length < 1000)
            ) {
                shelfRepository.updateReadingPosition(shelfId, activeRemoteChapterIndex, charOffset, overallProgress)
            }
        }
    }

    // 只在跨过一屏时更新页码状态：滚动过程中不再逐像素触发 ReaderScreen 重组。
    LaunchedEffect(scrollState, readerPageAnchors) {
        snapshotFlow { ReaderPageMap.currentPageIndex(readerPageAnchors, scrollState.value) }
            .distinctUntilChanged()
            .collect { scrollPageIndex = it }
    }
    // 流式分页模式用 LazyList 的可见页号作为页码；仅在翻页时变化。
    LaunchedEffect(readerLazyListState, paginatedPages.size) {
        snapshotFlow { readerLazyListState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                if (paginatedPages.isNotEmpty()) {
                    scrollPageIndex = index.coerceIn(0, paginatedPages.lastIndex)
                }
            }
    }

    fun visibleCharacterOffset(): Int {
        if (preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()) {
            val page = paginatedPages.getOrNull(currentPaginatedPageIndex)
            val position = page?.elements
                ?.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                ?.minOfOrNull { it.chapterPosition }
            if (position != null) return position.coerceIn(0, textContent.length)
            val fraction = if (paginatedPages.size > 1) currentPaginatedPageIndex.toFloat() / (paginatedPages.size - 1) else 0f
            return (textContent.length * fraction).toInt().coerceIn(0, textContent.length)
        }
        if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()) {
            val visiblePageIndex = readerLazyListState.firstVisibleItemIndex.coerceIn(0, paginatedPages.lastIndex)
            val page = paginatedPages[visiblePageIndex]
            // 只取当前页的文字起点，不再为滚动偏移做逐像素状态更新。
            page.elements.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                .minOfOrNull { it.chapterPosition }
                ?.let { return it.coerceIn(0, textContent.length) }
            val fraction = if (paginatedPages.size <= 1) 0f
            else visiblePageIndex.toFloat() / paginatedPages.lastIndex
            return (textContent.length * fraction.coerceIn(0f, 1f)).toInt()
        }
        return (readerPageAnchors.getOrNull(scrollPageIndex) ?: 0).coerceIn(0, textContent.length)
    }

    fun saveScroll(pos: Int) {
        val anchor = visibleCharacterOffset()
        val percent = when {
            preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty() -> {
                val fraction = if (paginatedPages.size <= 1) 0f else (
                    readerLazyListState.firstVisibleItemIndex + readerLazyListState.firstVisibleItemScrollOffset.toFloat() / readingViewportHeightPx.coerceAtLeast(1)
                ) / paginatedPages.lastIndex
                (fraction.coerceIn(0f, 1f) * 100f).toInt()
            }
            preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty() -> {
                if (paginatedPages.size <= 1) 0 else (currentPaginatedPageIndex * 100 / paginatedPages.lastIndex).coerceIn(0, 100)
            }
            scrollState.maxValue <= 0 -> 0
            else -> (scrollState.value * 100 / scrollState.maxValue).coerceIn(0, 100)
        }
        scope.launch {
            container.readerPreferences.toggleBookmark(
                uri.toString(),
                pos,
                "阅读位置 · ${percent}%",
                activeRemoteChapterIndex,
                anchor,
            )
            bookmarks = container.readerPreferences.bookmarks(uri.toString())
        }
    }

    fun jumpToTextOffset(offset: Int) {
        val safeOffset = offset.coerceIn(0, textContent.length)
        if (preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()) {
            val target = paginatedPages.indexOfLast { page ->
                page.elements.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                    .minOfOrNull { it.chapterPosition }?.let { it <= safeOffset } == true
            }.coerceAtLeast(0)
            currentPaginatedPageIndex = target
        } else {
            val verticalPageTarget = if (paginatedPages.isNotEmpty()) paginatedPages.indexOfLast { page ->
                page.elements.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                    .minOfOrNull { it.chapterPosition }?.let { it <= safeOffset } == true
            }.coerceAtLeast(0) else -1
            val layout = textLayoutResult
            scope.launch {
                if (verticalPageTarget >= 0 && preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
                    readerLazyListState.animateScrollToItem(verticalPageTarget)
                } else if (verticalPageTarget >= 0 && readingViewportHeightPx > 0) {
                    val top = verticalPageTarget * readingViewportHeightPx
                    scrollState.animateScrollTo(top.coerceIn(0, scrollState.maxValue))
                } else if (layout != null) {
                    val top = runCatching {
                        val line = layout.getLineForOffset(safeOffset)
                        (layout.getLineTop(line) + contentTopPaddingPx).toInt()
                    }.getOrElse {
                        val fraction = safeOffset.toFloat() / textContent.length.coerceAtLeast(1)
                        (scrollState.maxValue * fraction).toInt()
                    }
                    scrollState.animateScrollTo(top.coerceIn(0, scrollState.maxValue))
                } else {
                    val fraction = safeOffset.toFloat() / textContent.length.coerceAtLeast(1)
                    scrollState.animateScrollTo((scrollState.maxValue * fraction).toInt().coerceIn(0, scrollState.maxValue))
                }
            }
        }
        showToc = false
        showSearch = false
    }

    fun handleReaderLink(raw: String) {
        val internalKey = ReaderEpubPathResolver.decodeInternalAnchorUri(raw)
        if (internalKey != null) {
            internalLinkOffsets[internalKey]?.let(::jumpToTextOffset)
            return
        }
        openExternalReaderLink(context, raw)
    }

    fun openRemoteChapter(
        index: Int,
        anchorOffset: Int = 0,
        preserveSelection: Boolean = false,
        selectionEdgeForward: Boolean? = null,
    ) {
        val chapter = remoteChapters.getOrNull(index) ?: return
        if (loading) return
        scope.launch {
            loading = true
            chapterError = null
            failedChapterIndex = index
            tts.stop()
            ttsSpeaking = false
            textLayoutResult = null
            paginatedPages = emptyList()
            currentPaginatedPageIndex = 0
            withTimeoutOrNull(1_000) { readerLazyListState.scrollToItem(0) }
            try {
                if (remoteChapters.isNotEmpty() && textContent.isNotBlank()) {
                    chapterTextCache = (chapterTextCache + (activeRemoteChapterIndex to textContent))
                        .toSortedMap().entries.toList().takeLast(64).associate { it.toPair() }
                }
                val sourceId = uri.getQueryParameter("sourceId")?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("自定义书源标识缺失")
                // If the next chapter was prefetched while the reader was near the end, wait for
                // that bounded cache fill instead of issuing a duplicate HTTP request.
                chapterPrefetchJob?.takeIf { prefetchedChapterIndex == index && it.isActive }?.join()
                val body = container.readerBookSourceEnginePool.readChapter(sourceId, chapter.url, chapter.title, uri.getQueryParameter("bookUrl") ?: chapter.url)
                activeRemoteChapterIndex = index
                failedChapterIndex = -1
                savedReadOffset = anchorOffset.coerceAtLeast(0)
                restoreReadOffset = savedReadOffset
                fileName = "${uri.getQueryParameter("title")?.ifBlank { "在线书籍" } ?: "在线书籍"} · ${chapter.title}"
                val chapterHtml = body.takeIf { ReaderHtmlPagination.looksLikeHtml(it) }
                paginationContent = chapterHtml
                trustedLocalAssetRoot = null
                internalLinkOffsets = emptyMap()
                supportsSafAssetFolder = false
                paginationBaseUri = chapter.url
                textContent = if (chapterHtml != null) ReaderHtmlPagination.extractPlainText(chapterHtml, baseUri = chapter.url) else body
                chapterTextCache = (chapterTextCache + (index to textContent)).toSortedMap().entries.toList().takeLast(64).associate { it.toPair() }
                if (preserveSelection && crossChapterSelection != null && selectionEdgeForward != null) {
                    val nextOffset = if (selectionEdgeForward) 0 else textContent.lastIndex.coerceAtLeast(0)
                    crossChapterSelection = crossChapterSelection!!.copy(focus = ReaderTextAnchor(index, nextOffset))
                    sharedSelectionRange = crossChapterSelection!!.localRange(index, textContent.length)
                    selectionToolbarPageIndex = 0
                } else {
                    crossChapterSelection = null
                    sharedSelectionRange = null
                    selectionAnchorChapterIndex = -1
                    selectionAnchorOffset = -1
                }
                streamableTextUri = null
                nextTextSourceOffset = textContent.length
                hasMoreLocalText = false
                val overallProgress = ((index.toFloat() / remoteChapters.size.coerceAtLeast(1)) * 100f).toInt().coerceIn(0, 100)
                shelfRepository.updateReadingPosition(shelfId, index, savedReadOffset, overallProgress)
                withTimeoutOrNull(1_000) { scrollState.scrollTo(0) }
                showToc = false
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (cause: Exception) {
                // 章节失败只影响当前章，不应把整本书的阅读视图替换成“无法打开”。
                chapterError = "章节加载失败：${cause.message.orEmpty().take(180)}"
            } finally {
                loading = false
            }
        }
    }

    /** 提前预取下一章正文；只在非计费网络、且当前章已进入阅读态时执行。 */
    fun prefetchNextCustomChapter() {
        if (uri.scheme != "qfbook" || uri.host != ReaderOnlineRepository.SOURCE_CUSTOM) return
        if (remoteChapters.size <= 1) return
        val nextIndex = activeRemoteChapterIndex + 1
        if (nextIndex !in remoteChapters.indices) return
        if (prefetchedChapterIndex == nextIndex || chapterPrefetchJob?.isActive == true) return
        val sourceId = uri.getQueryParameter("sourceId")?.takeIf { it.isNotBlank() } ?: return
        val isUnmeteredNetwork = runCatching {
            (context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)
                ?.isActiveNetworkMetered == false
        }.getOrDefault(false)
        if (!isUnmeteredNetwork) return
        val nextChapter = remoteChapters[nextIndex]
        prefetchedChapterIndex = nextIndex
        chapterPrefetchJob = scope.launch(Dispatchers.IO) {
            try {
                container.readerBookSourceEnginePool.readChapter(
                    sourceId,
                    nextChapter.url,
                    nextChapter.title,
                    uri.getQueryParameter("bookUrl") ?: nextChapter.url,
                )
                ReaderLog.i("ReaderPrefetch", "下一章已预载：${nextChapter.title.take(48)}")
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ReaderLog.w("ReaderPrefetch", "下一章预载失败：${failure.message.orEmpty().take(120)}")
                prefetchedChapterIndex = -1
            }
        }
    }

    // 进入章节后 1.2s 预取下一章，而不是等到 72% 才发起——真到章末时缓存已经就绪。
    LaunchedEffect(activeRemoteChapterIndex, textContent, loading, remoteChapters.size, uri) {
        if (loading || textContent.isBlank() || remoteChapters.size <= 1) return@LaunchedEffect
        delay(1_200)
        prefetchNextCustomChapter()
    }

    fun loadMoreLocalText() {
        val source = streamableTextUri ?: return
        if (loadingMoreText || !hasMoreLocalText) return
        scope.launch {
            loadingMoreText = true
            chapterError = null
            val anchor = visibleCharacterOffset()
            try {
                val next = withContext(Dispatchers.IO) {
                    ReaderLocalBookLoader.readTextChunk(
                        context = context,
                        uri = Uri.parse(source),
                        startOffset = nextTextSourceOffset,
                        maxChars = READER_LOAD_MORE_CHARS,
                    )
                }
                if (next.text.isEmpty() && !next.hasMore) {
                    hasMoreLocalText = false
                } else {
                    textContent += next.text
                    nextTextSourceOffset = next.nextSourceCharOffset
                    hasMoreLocalText = next.hasMore
                    // Preserve the character anchor rather than jumping to the top after relayout.
                    restoreReadOffset = anchor
                    textLayoutResult = null
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (cause: Exception) {
                chapterError = "后续正文加载失败：${cause.message.orEmpty().take(160)}"
            } finally {
                loadingMoreText = false
            }
        }
    }

    /** Page movement uses Legado measured pages in both paged and vertical-list modes. */
    fun turnReaderPage(forward: Boolean) {
        if (loading || textContent.isBlank()) return
        if (preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isEmpty()) return
        if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()) {
            val currentIndex = readerLazyListState.firstVisibleItemIndex.coerceIn(0, paginatedPages.lastIndex)
            val targetIndex = currentIndex + if (forward) 1 else -1
            if (targetIndex in paginatedPages.indices) {
                scope.launch { readerLazyListState.animateScrollToItem(targetIndex) }
            } else if (forward) {
                when {
                    remoteChapters.isNotEmpty() && activeRemoteChapterIndex < remoteChapters.lastIndex ->
                        openRemoteChapter(activeRemoteChapterIndex + 1)
                    hasMoreLocalText -> loadMoreLocalText()
                    else -> Unit
                }
            } else if (remoteChapters.isNotEmpty() && activeRemoteChapterIndex > 0) {
                openRemoteChapter(activeRemoteChapterIndex - 1)
            }
            return
        }
        val paged = preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()
        val maxScroll = scrollState.maxValue
        val pageStep = (readingViewportHeightPx.takeIf { it > 0 } ?: 640) * 0.84f
        val current = scrollState.value
        val atStart = if (paged) currentPaginatedPageIndex <= 0 else current <= 3
        val atEnd = if (paged) currentPaginatedPageIndex >= paginatedPages.lastIndex else maxScroll <= 0 || current >= maxScroll - 3
        val localFraction = if (paged) {
            if (paginatedPages.size <= 1) 1f else currentPaginatedPageIndex.toFloat() / paginatedPages.lastIndex
        } else if (maxScroll <= 0) 0f else (current.toFloat() / maxScroll).coerceIn(0f, 1f)

        // Warm only one next custom-source chapter after reaching the final quarter.
        val nextChapterIndex = activeRemoteChapterIndex + 1
        val isUnmeteredNetwork = runCatching {
            (context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)
                ?.isActiveNetworkMetered == false
        }.getOrDefault(false)
        val shouldPrefetchNext = forward && isUnmeteredNetwork &&
            uri.scheme == "qfbook" && uri.host == ReaderOnlineRepository.SOURCE_CUSTOM &&
            remoteChapters.isNotEmpty() && nextChapterIndex in remoteChapters.indices &&
            localFraction >= 0.72f && prefetchedChapterIndex != nextChapterIndex && chapterPrefetchJob?.isActive != true
        if (shouldPrefetchNext) {
            val sourceId = uri.getQueryParameter("sourceId")?.takeIf { it.isNotBlank() }
            val nextChapter = remoteChapters[nextChapterIndex]
            if (sourceId != null) {
                prefetchedChapterIndex = nextChapterIndex
                chapterPrefetchJob = scope.launch(Dispatchers.IO) {
                    try {
                        container.readerBookSourceEnginePool.readChapter(sourceId, nextChapter.url, nextChapter.title, uri.getQueryParameter("bookUrl") ?: nextChapter.url)
                        ReaderLog.i("ReaderPrefetch", "下一章已预载：${nextChapter.title.take(48)}")
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        ReaderLog.w("ReaderPrefetch", "下一章预载失败：${failure.message.orEmpty().take(120)}")
                        prefetchedChapterIndex = -1
                    }
                }
            }
        }

        if (!forward && atStart && remoteChapters.isNotEmpty() && activeRemoteChapterIndex > 0) {
            openRemoteChapter(activeRemoteChapterIndex - 1)
            return
        }
        if (forward && atEnd) {
            when {
                remoteChapters.isNotEmpty() && activeRemoteChapterIndex < remoteChapters.lastIndex ->
                    openRemoteChapter(activeRemoteChapterIndex + 1)
                hasMoreLocalText -> loadMoreLocalText()
                else -> Unit
            }
            return
        }

        if (paged) {
            val targetIndex = (currentPaginatedPageIndex + if (forward) 1 else -1)
                .coerceIn(0, paginatedPages.lastIndex)
            if (targetIndex == currentPaginatedPageIndex) return
            if (preferences.pageTurnMode == ReaderPageTurnMode.IOS_CURL) {
                if (iosCurlDirection != null) return
                val width = readingViewportWidthPx.coerceAtLeast(1)
                val height = readingViewportHeightPx.coerceAtLeast(1)
                val direction = if (forward) ReaderTurnDirection.NEXT else ReaderTurnDirection.PREVIOUS
                iosCurlDirection = direction
                iosCurlTurn.begin(
                    direction = direction,
                    width = width,
                    height = height,
                    density = readerDensity,
                    scope = scope,
                    automatic = true,
                )
                scope.launch {
                    try {
                        iosCurlTurn.settle(commit = true, velocity = 0.0)
                        currentPaginatedPageIndex = targetIndex
                    } finally {
                        iosCurlTurn.reset()
                        iosCurlDirection = null
                    }
                }
            } else {
                currentPaginatedPageIndex = targetIndex
            }
            return
        }

        val indexedTarget = ReaderPageMap.nextAnchor(readerPageAnchors, current, forward)
        val target = (indexedTarget ?: (current + if (forward) pageStep else -pageStep).toInt())
            .coerceIn(0, maxScroll)
        scope.launch {
            scrollState.animateScrollTo(target)
        }
    }

    // R62 自动翻页：按设定秒数倒计时，到点调用现有 turnReaderPage(true)，复用分页/卷页/滚动全部翻页逻辑。
    // 打开菜单、设置、选择文字、进入后台或正在重排时暂停并清零；换页/换章后自动重启计时。
    LaunchedEffect(
        uri, preferences.normalizedAutoTurnSeconds, readerResumed, loading, error,
        readerChromeVisible, showSettings, selectionDragActive, isPaginating,
        currentPaginatedPageIndex, scrollPageIndex, activeRemoteChapterIndex,
        remoteChapters.size, paginatedPages.size,
    ) {
        val interval = preferences.normalizedAutoTurnSeconds
        if (
            interval <= 0 || !readerResumed || loading || error != null ||
            readerChromeVisible || showSettings || selectionDragActive || isPaginating
        ) {
            autoTurnRemaining = 0
            return@LaunchedEffect
        }
        autoTurnRemaining = interval
        while (isActive && autoTurnRemaining > 0) {
            delay(1_000L)
            autoTurnRemaining -= 1
        }
        if (isActive && autoTurnRemaining <= 0) {
            turnReaderPage(true)
        }
    }

    fun handleReaderTap(x: Float, y: Float) {
        val (pageIndex, localY) = if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
            val item = readerLazyListState.layoutInfo.visibleItemsInfo.firstOrNull { visible ->
                y >= visible.offset.toFloat() && y < (visible.offset + visible.size).toFloat()
            }
            val index = item?.index?.takeIf { it in paginatedPages.indices }
                ?: readerLazyListState.firstVisibleItemIndex.coerceIn(0, paginatedPages.lastIndex.coerceAtLeast(0))
            index to (y - (item?.offset ?: 0))
        } else currentPaginatedPageIndex to y
        val tappedPage = paginatedPages.getOrNull(pageIndex)
        val tappedLink = tappedPage?.let { readerLinkAt(it, x, localY) }
        if (tappedLink != null) {
            handleReaderLink(tappedLink)
        } else when {
            preferences.pageTurnMode in setOf(
                ReaderPageTurnMode.TAP_ZONES, ReaderPageTurnMode.COVER, ReaderPageTurnMode.SLIDE,
            ) && readingViewportWidthPx > 0 && x <= readingViewportWidthPx * 0.22f -> turnReaderPage(false)
            preferences.pageTurnMode in setOf(
                ReaderPageTurnMode.TAP_ZONES, ReaderPageTurnMode.COVER, ReaderPageTurnMode.SLIDE,
            ) && readingViewportWidthPx > 0 && x >= readingViewportWidthPx * 0.78f -> turnReaderPage(true)
            else -> readerChromeVisible = !readerChromeVisible
        }
    }

    // 音量键翻页：Activity 转发按键，阅读页退出时注销，避免影响系统音量。
    val lastVolumeTurnAt = remember { longArrayOf(0L) }
    DisposableEffect(preferences.volumeKeyTurn) {
        if (preferences.volumeKeyTurn) {
            ReaderHardwareKeys.handler = handler@{ keyCode ->
                if (keyCode != android.view.KeyEvent.KEYCODE_VOLUME_UP &&
                    keyCode != android.view.KeyEvent.KEYCODE_VOLUME_DOWN
                ) {
                    return@handler false
                }
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastVolumeTurnAt[0] >= 220L) {
                    lastVolumeTurnAt[0] = now
                    turnReaderPage(keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
                }
                true
            }
        }
        onDispose { ReaderHardwareKeys.handler = null }
    }

    fun updateSelectionRangeFromHandle(range: IntRange?) {
        sharedSelectionRange = range
        if (range == null) {
            crossChapterSelection = null
            return
        }
        val existing = crossChapterSelection
        if (existing == null || !existing.isCrossChapter) {
            crossChapterSelection = ReaderCrossChapterSelection(
                ReaderTextAnchor(activeRemoteChapterIndex, range.first),
                ReaderTextAnchor(activeRemoteChapterIndex, range.last),
            )
        } else {
            val start = if (activeRemoteChapterIndex == existing.start.chapterIndex) {
                ReaderTextAnchor(activeRemoteChapterIndex, range.first)
            } else existing.start
            val end = if (activeRemoteChapterIndex == existing.end.chapterIndex) {
                ReaderTextAnchor(activeRemoteChapterIndex, range.last)
            } else existing.end
            crossChapterSelection = ReaderCrossChapterSelection(start, end)
        }
    }

    fun extendSelectionToAdjacentPage(forward: Boolean) {
        val currentRange = sharedSelectionRange ?: return
        if (paginatedPages.isEmpty()) return
        val currentIndex = if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
            readerLazyListState.firstVisibleItemIndex.coerceIn(0, paginatedPages.lastIndex)
        } else currentPaginatedPageIndex
        val requestedIndex = currentIndex + if (forward) 1 else -1
        if (requestedIndex !in paginatedPages.indices) {
            val nextChapter = activeRemoteChapterIndex + if (forward) 1 else -1
            if (remoteChapters.isNotEmpty() && nextChapter in remoteChapters.indices) {
                openRemoteChapter(
                    index = nextChapter,
                    preserveSelection = true,
                    selectionEdgeForward = forward,
                )
            }
            return
        }
        val targetPage = paginatedPages[requestedIndex]
        val positions = targetPage.elements.mapNotNull { element ->
            when (element) {
                is io.legado.app.feature.reader.core.model.ReaderElement.Text ->
                    element.chapterPosition to (element.chapterPosition + element.value.length - 1).coerceAtLeast(element.chapterPosition)
                is io.legado.app.feature.reader.core.model.ReaderElement.Image -> element.chapterPosition to element.chapterPosition
                else -> null
            }
        }
        val pageStart = positions.minOfOrNull { it.first } ?: return
        val pageEnd = positions.maxOfOrNull { it.second } ?: return
        sharedSelectionRange = minOf(currentRange.first, pageStart)..maxOf(currentRange.last, pageEnd)
        crossChapterSelection?.let { selection ->
            val endpoint = if (forward) ReaderTextAnchor(activeRemoteChapterIndex, pageEnd) else ReaderTextAnchor(activeRemoteChapterIndex, pageStart)
            crossChapterSelection = selection.copy(focus = endpoint)
        }
        if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
            scope.launch { readerLazyListState.animateScrollToItem(requestedIndex) }
        } else {
            turnReaderPage(forward)
        }
    }

    fun selectionHitAtPoint(x: Float, y: Float): Pair<Int, Int>? {
        if (paginatedPages.isEmpty() || readingViewportHeightPx <= 0) return null
        val pagePoint = if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
            val visibleItem = readerLazyListState.layoutInfo.visibleItemsInfo
                .filter { it.index in paginatedPages.indices }
                .minByOrNull { item ->
                    when {
                        y < item.offset -> item.offset - y
                        y > item.offset + item.size -> y - (item.offset + item.size)
                        else -> 0f
                    }
                } ?: return null
            ReaderSelectionMath.pagePoint(
                pageIndex = visibleItem.index,
                yInPage = y - visibleItem.offset,
                pageHeightPx = readingViewportHeightPx,
                pageCount = paginatedPages.size,
            ) ?: return null
        } else {
            ReaderSelectionMath.PagePoint(
                pageIndex = currentPaginatedPageIndex.coerceIn(0, paginatedPages.lastIndex),
                yInPage = y.coerceIn(0f, (readingViewportHeightPx - 1).coerceAtLeast(0).toFloat()),
            )
        }
        val page = paginatedPages.getOrNull(pagePoint.pageIndex) ?: return null
        selectionToolbarPageIndex = pagePoint.pageIndex
        val text = page.elements.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
        val hit = nearestTextElement(text, x, pagePoint.yInPage) ?: return null
        return hit.chapterPosition to hit.value.length.coerceAtLeast(1)
    }

    fun applySelectionEndpoint(hit: Pair<Int, Int>) {
        val anchor = selectionAnchorOffset
        val anchorChapter = selectionAnchorChapterIndex
        if (anchor < 0 || anchorChapter < 0) return
        val focus = ReaderTextAnchor(activeRemoteChapterIndex, hit.first.coerceAtLeast(0))
        val selection = ReaderCrossChapterSelection(ReaderTextAnchor(anchorChapter, anchor), focus)
        crossChapterSelection = selection
        sharedSelectionRange = selection.localRange(activeRemoteChapterIndex, textContent.length)
            ?: ReaderSelectionMath.range(anchor, hit.first, hit.second)
    }

    fun updateSelectionFromPointer(x: Float, y: Float) {
        selectionPointerX = x
        selectionPointerY = y
        selectionHitAtPoint(x, y)?.let(::applySelectionEndpoint)
        val edgeSize = 44f * readerDensity
        selectionEdgeDirection = if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
            ReaderSelectionMath.edgeDirection(y, readingViewportHeightPx.toFloat(), edgeSize)
        } else {
            ReaderSelectionMath.edgeDirection(x, readingViewportWidthPx.toFloat(), edgeSize)
        }
    }

    fun setSelectionToPageEdge(forward: Boolean) {
        val page = paginatedPages.getOrNull(currentPaginatedPageIndex) ?: return
        selectionToolbarPageIndex = currentPaginatedPageIndex
        val elements = page.elements.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
        val endpoint = if (forward) {
            elements.minByOrNull { it.chapterPosition }
        } else {
            elements.maxByOrNull { it.chapterPosition }
        } ?: return
        val offset = if (forward) endpoint.chapterPosition else endpoint.chapterPosition + endpoint.value.length - 1
        applySelectionEndpoint(offset to 1)
    }

    // Continuous selection uses one viewport-level pointer recognizer. It therefore survives
    // LazyColumn item changes and automatic Curl page turns instead of being cancelled with
    // the ReaderPaginatedSurface that received the initial long-press.
    LaunchedEffect(selectionDragActive, selectionEdgeDirection, preferences.pageTurnMode, paginatedPages.size) {
        if (!selectionDragActive || selectionEdgeDirection == 0 || paginatedPages.isEmpty()) return@LaunchedEffect
        if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
            while (isActive && selectionDragActive && selectionEdgeDirection != 0) {
                delay(16L)
                val delta = ReaderSelectionMath.autoScrollDelta(selectionEdgeDirection, 16L, readerDensity)
                if (delta != 0f) readerLazyListState.scrollBy(delta)
                selectionHitAtPoint(selectionPointerX, selectionPointerY)?.let(::applySelectionEndpoint)
            }
        } else {
            while (isActive && selectionDragActive && selectionEdgeDirection != 0) {
                delay(620L)
                val forward = selectionEdgeDirection > 0
                val previousIndex = currentPaginatedPageIndex
                val canTurn = if (forward) previousIndex < paginatedPages.lastIndex else previousIndex > 0
                if (!canTurn) break
                turnReaderPage(forward)
                val moved = withTimeoutOrNull(1_600L) {
                    snapshotFlow { currentPaginatedPageIndex }.first { it != previousIndex }
                }
                if (moved == null) break
                setSelectionToPageEdge(forward)
            }
        }
    }

    // 本地章节：使用 :reader-core 移植的 Legado 目录规则（26 条内置正则）识别，
    // 替换原先只认“第 X 章”的临时正则，识别不到标题时按固定块兜底。
    val tocRules = remember { ReaderCore.tocRules(context) }
    val chapters = remember(textContent, tocRules, localChapterTitles) {
        if (textContent.isBlank()) {
            emptyList()
        } else if (localChapterTitles.size >= 2) {
            // EPUB：按目录顺序在正文中依次定位标题，得到可跳转的章节锚点。
            var cursor = 0
            localChapterTitles.mapNotNull { title ->
                val normalized = title.trim()
                if (normalized.isEmpty()) return@mapNotNull null
                val found = textContent.indexOf(normalized, cursor, ignoreCase = true)
                val offset = if (found >= 0) found else textContent.indexOf(normalized, 0, ignoreCase = true)
                if (offset < 0) return@mapNotNull null
                cursor = offset + normalized.length
                ReaderJumpItem(normalized.take(100), offset)
            }.ifEmpty {
                TxtChapterDetector.detect(textContent, tocRules, Int.MAX_VALUE)
                    .filter { !it.isVolume }.take(2_000)
                    .map { ReaderJumpItem(it.title.take(100), it.start) }
            }
        } else {
            TxtChapterDetector.detect(
                text = textContent,
                rules = tocRules,
                maxChapterChars = Int.MAX_VALUE,
            ).filter { !it.isVolume }
                .take(2_000)
                .map { ReaderJumpItem(it.title.take(100), it.start) }
        }
    }
    val searchMatches = remember(textContent, searchQuery) {
        if (searchQuery.isBlank()) emptyList() else {
            val result = mutableListOf<ReaderJumpItem>()
            var from = 0
            while (result.size < 100) {
                val index = textContent.indexOf(searchQuery, from, ignoreCase = true)
                if (index < 0) break
                val lineStart = textContent.lastIndexOf('\n', index).let { if (it < 0) 0 else it + 1 }
                val lineEnd = textContent.indexOf('\n', index).let { if (it < 0) textContent.length else it }
                val label = textContent.substring(lineStart, lineEnd).trim().take(120).ifBlank { "匹配位置 ${result.size + 1}" }
                result += ReaderJumpItem(label, index)
                from = index + searchQuery.length.coerceAtLeast(1)
            }
            result
        }
    }

    // 主题背景：只此一份来源，避免和 ReaderPalette 里的值走偏。
    val palette = readerPalette(preferences.theme)
    val bg = palette.background
    val fg = palette.foreground
    val chrome = palette.chrome
    val density = LocalDensity.current
    val readerStatus = rememberReaderStatus()
    val furnitureChapterTitle = remoteChapters.getOrNull(activeRemoteChapterIndex)?.title?.takeIf { it.isNotBlank() } ?: fileName

    // 阅读进度：底部栏与目录面板共用一份口径，避免两处各算一遍。
    val readerUsingFixedPages = preferences.pageTurnMode != ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()
    val readerUsingFlowPages = preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL && paginatedPages.isNotEmpty()
    val readerChapterProgress: Float = when {
        readerUsingFixedPages || readerUsingFlowPages -> {
            if (paginatedPages.size <= 1) 0f
            else if (readerUsingFixedPages) (currentPaginatedPageIndex.toFloat() / paginatedPages.lastIndex).coerceIn(0f, 1f)
            else (readerLazyListState.firstVisibleItemIndex.toFloat() / paginatedPages.lastIndex).coerceIn(0f, 1f)
        }
        readerPageAnchors.size <= 1 -> 0f
        // 页码按“屏”跳变，进度也只按屏更新，避免滚动时整页重组。
        else -> (scrollPageIndex.toFloat() / readerPageAnchors.lastIndex).coerceIn(0f, 1f)
    }
    // 本地单文档没有 remoteChapters：用目录锚点算“本章内进度”，再用章节序号算全书进度。
    val localChapterIndex = if (chapters.isEmpty()) -1 else {
        val offset = visibleCharacterOffset()
        chapters.indexOfLast { it.position <= offset }.coerceAtLeast(0)
    }
    val localChapterStart = chapters.getOrNull(localChapterIndex)?.position ?: 0
    val localChapterEnd = chapters.getOrNull(localChapterIndex + 1)?.position ?: textContent.length.coerceAtLeast(1)
    val localChapterProgress = if (localChapterIndex < 0 || localChapterEnd <= localChapterStart) {
        readerChapterProgress
    } else {
        ((visibleCharacterOffset() - localChapterStart).toFloat() / (localChapterEnd - localChapterStart).toFloat())
            .coerceIn(0f, 1f)
    }
    val displayChapterProgress = if (remoteChapters.isEmpty() && chapters.isNotEmpty()) {
        localChapterProgress
    } else {
        readerChapterProgress
    }
    val readerBookProgress: Float = when {
        remoteChapters.isNotEmpty() ->
            ((activeRemoteChapterIndex + readerChapterProgress) / remoteChapters.size.toFloat()).coerceIn(0f, 1f)
        chapters.isNotEmpty() && localChapterIndex >= 0 ->
            ((localChapterIndex + localChapterProgress) / chapters.size.toFloat()).coerceIn(0f, 1f)
        else -> readerChapterProgress
    }
    val readerPageNumber: Int = when {
        readerUsingFixedPages -> currentPaginatedPageIndex + 1
        readerUsingFlowPages -> readerLazyListState.firstVisibleItemIndex + 1
        else -> (scrollPageIndex + 1).coerceAtMost(readerPageAnchors.size.coerceAtLeast(1))
    }
    val readerPageTotal: Int =
        if (readerUsingFixedPages || readerUsingFlowPages) paginatedPages.size else readerPageAnchors.size.coerceAtLeast(1)

    /** 进度条松手后的唯一提交入口，避免拖动过程连续跳章/连续滚动。 */
    fun applySeek(progress: Float) {
        val clamped = progress.coerceIn(0f, 1f)
        if (progressScope == ReaderProgressScope.BOOK) {
            if (remoteChapters.size > 1) {
                val scaled = clamped * remoteChapters.size
                val target = scaled.toInt().coerceIn(0, remoteChapters.lastIndex)
                val within = (scaled - target).coerceIn(0f, 1f)
                if (target == activeRemoteChapterIndex && paginatedPages.isNotEmpty()) {
                    val page = (paginatedPages.lastIndex * within).toInt()
                        .coerceIn(0, paginatedPages.lastIndex)
                    if (readerUsingFixedPages) currentPaginatedPageIndex = page
                    else scope.launch { readerLazyListState.scrollToItem(page) }
                } else {
                    openRemoteChapter(target)
                }
            } else if (chapters.size > 1) {
                val scaled = clamped * chapters.size
                val target = scaled.toInt().coerceIn(0, chapters.lastIndex)
                val within = (scaled - target).coerceIn(0f, 1f)
                val start = chapters[target].position
                val end = chapters.getOrNull(target + 1)?.position ?: textContent.length
                jumpToTextOffset((start + ((end - start).coerceAtLeast(1) * within)).toInt())
            } else {
                jumpToTextOffset((textContent.length * clamped).toInt())
            }
        } else if (readerUsingFixedPages) {
            currentPaginatedPageIndex = ((paginatedPages.lastIndex.coerceAtLeast(0)) * clamped).toInt()
                .coerceIn(0, paginatedPages.lastIndex.coerceAtLeast(0))
        } else if (readerUsingFlowPages) {
            val target = ((paginatedPages.lastIndex.coerceAtLeast(0)) * clamped).toInt()
                .coerceIn(0, paginatedPages.lastIndex.coerceAtLeast(0))
            scope.launch { readerLazyListState.scrollToItem(target) }
        } else {
            scope.launch { scrollState.scrollTo((scrollState.maxValue * clamped).toInt().coerceIn(0, scrollState.maxValue)) }
        }
    }

    fun furnitureFor(page: io.legado.app.feature.reader.core.model.ReaderPage): ReaderPageFurniture? {
        if (!preferences.showPageFurniture) return null
        val total = paginatedPages.size.coerceAtLeast(1)
        val index = page.id.pageIndex.coerceIn(0, total - 1)
        val chapterPercent = if (remoteChapters.isEmpty() && chapters.isNotEmpty()) {
            (displayChapterProgress * 100f).toInt().coerceIn(0, 100)
        } else if (total <= 1) {
            100
        } else {
            (index * 100 / (total - 1)).coerceIn(0, 100)
        }
        val bookPercent = if (remoteChapters.isNotEmpty()) {
            (readerBookProgress * 100f).toInt().coerceIn(0, 100)
        } else if (chapters.isNotEmpty()) {
            (readerBookProgress * 100f).toInt().coerceIn(0, 100)
        } else {
            chapterPercent
        }
        return ReaderPageFurniture(
            chapterTitle = furnitureChapterTitle,
            pageNumber = index + 1,
            pageCount = total,
            chapterPercent = chapterPercent,
            bookPercent = bookPercent,
            clock = readerStatus.first,
            batteryPercent = readerStatus.second,
        )
    }
    val paginationFontSizePx = with(density) { preferences.fontSizeSp.sp.toPx() }
    val paginationHorizontalMarginPx = with(density) { preferences.horizontalMarginDp.dp.toPx() }
    // 页眉页脚占用上下边距带；开启时把正文区的上下内边距同步加宽，字不会被页眉压住。
    val pageFurnitureBandPx = with(density) { 26.dp.toPx() }
    val paginationVerticalPaddingPx = with(density) { 10.dp.toPx() } +
        if (preferences.showPageFurniture) pageFurnitureBandPx else 0f

    // Reflow via Legado's original page assembler. The source/book repository and chapter engine
    // remain in Toolbox; only glyph measuring and page geometry are delegated to the upstream core.
    LaunchedEffect(
        textContent, paginationContent, trustedLocalAssetRoot, paginationBaseUri, loading, preferences.fontSizeSp,
        preferences.lineSpacing, preferences.horizontalMarginDp, preferences.firstLineIndent,
        preferences.textAlignment, customTypeface, readingViewportWidthPx, readingViewportHeightPx,
        activeRemoteChapterIndex, fg, preferences.paragraphSpacing, preferences.letterSpacing,
        preferences.showPageFurniture,
    ) {
        if (loading || textContent.isBlank() ||
            readingViewportWidthPx <= 0 || readingViewportHeightPx <= 0
        ) {
            paginatedPages = emptyList()
            currentPaginatedPageIndex = 0
            isPaginating = false
            paginationError = null
            return@LaunchedEffect
        }
        val hadPages = paginatedPages.isNotEmpty()
        val preservedAnchor = restoreReadOffset.takeIf { it >= 0 } ?:
            paginatedPages.getOrNull(currentPaginatedPageIndex)?.elements
                ?.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                ?.minOfOrNull { it.chapterPosition } ?: 0
        // 合并连续拖动字号/行距等滑杆产生的多次重排请求；重排期间保留旧页继续显示，避免闪白与逐帧卡顿
        if (hadPages) delay(if (restoreReadOffset >= 0) 60L else 180L)
        isPaginating = true
        paginationError = null
        try {
            val pages = withContext(Dispatchers.Default) {
                ReaderLegadoPagination.paginateContent(
                    content = paginationContent ?: textContent,
                    chapterIndex = activeRemoteChapterIndex,
                    chapterTitle = fileName,
                    viewportWidthPx = readingViewportWidthPx,
                    viewportHeightPx = readingViewportHeightPx,
                    horizontalMarginPx = paginationHorizontalMarginPx,
                    verticalPaddingPx = paginationVerticalPaddingPx,
                    fontSizePx = paginationFontSizePx,
                    lineSpacing = preferences.lineSpacing,
                    foregroundArgb = fg.toArgb(),
                    typeface = customTypeface,
                    firstLineIndent = preferences.firstLineIndent,
                    alignment = preferences.textAlignment,
                    trustedLocalAssetRoot = trustedLocalAssetRoot,
                    baseUri = paginationBaseUri,
                    paragraphSpacing = preferences.paragraphSpacing,
                    letterSpacing = preferences.letterSpacing,
                )
            }
            if (pages.isEmpty()) error("未生成有效分页")
            paginatedPages = pages
            currentPaginatedPageIndex = if (preservedAnchor == 0 && savedReadOffset == 0 && savedProgress > 0 && remoteChapters.isEmpty()) {
                ((pages.lastIndex.coerceAtLeast(0) * savedProgress) / 100).coerceIn(0, pages.lastIndex.coerceAtLeast(0))
            } else {
                pages.indexOfLast { page ->
                    page.elements.filterIsInstance<io.legado.app.feature.reader.core.model.ReaderElement.Text>()
                        .minOfOrNull { it.chapterPosition }?.let { it <= preservedAnchor } == true
                }.coerceAtLeast(0)
            }
            if (restoreReadOffset >= 0) restoreReadOffset = -1
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            paginationError = failure.message.orEmpty().take(120).ifBlank { "未知错误" }
            ReaderLog.e("ReaderPagination", "书源分页失败：${paginationError}")
            if (!hadPages) paginatedPages = emptyList()
        } finally {
            isPaginating = false
        }
    }

    // 搜索跳转后把命中的字符范围写进当前页副本的动态搜索区间，渲染层高亮命中文字
    val displayPages = remember(paginatedPages, searchHighlight) {
        val range = searchHighlight
        if (range == null) paginatedPages else paginatedPages.map { page ->
            page.copy(
                searchStart = range.first,
                searchEndInclusive = range.last,
                searchIsTitle = false,
            )
        }
    }

    ReaderThemeScope(preferences.theme) {
    ReaderSystemBars(bg)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (motionEnabled) {
                            com.toolbox.allinone.ui.theme.QfCircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                strokeWidth = 2.5.dp,
                                color = fg.copy(alpha = 0.78f),
                            )
                        } else {
                            Spacer(Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("正在打开书籍…", color = fg.copy(alpha = 0.68f), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(5.dp))
                        Text("正在整理正文与阅读进度", color = fg.copy(alpha = 0.44f), style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else if (error != null) {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = chrome.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, fg.copy(alpha = 0.08f)),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "暂时无法打开",
                                color = fg,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(error.orEmpty(), color = fg.copy(alpha = 0.76f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            Text("在线书籍可在网络恢复后重新打开；本地文件请检查文件授权。", color = fg.copy(alpha = 0.58f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(18.dp))
                            Row(
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(onClick = { documentReloadKey++ }) {
                                    Text("重新加载", fontSize = 13.sp)
                                }
                                TextButton(onClick = { navController.popBackStack() }) {
                                    Text("返回", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                chapterError?.let { message ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(17.dp))
                            Text(
                                message,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 2,
                            )
                            TextButton(onClick = {
                                val retryIndex = failedChapterIndex.takeIf { it >= 0 } ?: activeRemoteChapterIndex
                                chapterError = null
                                openRemoteChapter(retryIndex)
                            }) { Text("重试本章") }
                            IconButton(onClick = { chapterError = null; failedChapterIndex = -1 }) { Icon(Icons.Default.Close, "关闭错误提示", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onErrorContainer) }
                        }
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .onSizeChanged { size ->
                            readingViewportWidthPx = size.width
                            readingViewportHeightPx = size.height
                        }
                        .pointerInput(
                            uri,
                            textContent.length,
                            readingViewportWidthPx,
                            readingViewportHeightPx,
                            readerChromeVisible,
                            preferences.pageTurnMode,
                            currentPaginatedPageIndex,
                            paginatedPages.size,
                        ) {
                            if (preferences.pageTurnMode == ReaderPageTurnMode.IOS_CURL) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val pointer = down.id.value.toInt()
                                    val downX = down.position.x
                                    val downY = down.position.y
                                    var lastX = downX
                                    var lastY = downY
                                    var lastMillis = down.uptimeMillis
                                    var movedBeyondTapSlop = false
                                    // A nested measured-page long-press selection owns this pointer stream.
                                    // Do not also interpret its drag/release as a Curl turn or tap-zone action.
                                    var selectionGestureConsumed = false
                                    var selectionGestureCancelledCurl = false
                                    var manualDirection: ReaderTurnDirection? = null
                                    val pageWidth = size.width.coerceAtLeast(1)
                                    val pageHeight = size.height.coerceAtLeast(1)
                                    val touchSlop = viewConfiguration.touchSlop
                                    val gestureCanCurl = iosCurlDirection == null && paginatedPages.isNotEmpty()

                                    // Do not replace an in-flight page transaction with a second gesture.
                                    if (gestureCanCurl) {
                                        iosCurlTurn.down(
                                            width = pageWidth,
                                            height = pageHeight,
                                            density = readerDensity,
                                            x = downX,
                                            y = downY,
                                            millis = lastMillis,
                                            previous = currentPaginatedPageIndex > 0,
                                            next = currentPaginatedPageIndex < paginatedPages.lastIndex,
                                            touchSlop = touchSlop,
                                            pointer = pointer,
                                        )
                                    }

                                    var tracking = true
                                    var manualTurnSettling = false
                                    try {
                                    while (tracking) {
                                        val event = awaitPointerEvent()
                                        val active = event.changes.firstOrNull { it.id == down.id }
                                        val secondPointerDown = event.changes.any {
                                            it.id != down.id && it.pressed && !it.previousPressed
                                        }

                                        if (secondPointerDown) {
                                            if (manualDirection != null) {
                                                iosCurlTurn.event(
                                                    CurlTouchKind.Cancel, lastX, lastY, lastMillis, pointer
                                                )
                                                val cancelledDirection = manualDirection
                                                val (_, velocity) = iosCurlTurn.release(cancelledDirection, cancelled = true)
                                                manualTurnSettling = true
                                                scope.launch {
                                                    try {
                                                        iosCurlTurn.settle(commit = false, velocity = velocity)
                                                    } finally {
                                                        iosCurlTurn.reset()
                                                        iosCurlDirection = null
                                                    }
                                                }
                                            }
                                            tracking = false
                                            continue
                                        }

                                        if (active == null) {
                                            tracking = false
                                            continue
                                        }

                                        val longPressElapsed = active.pressed &&
                                            active.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                                        if ((active.isConsumed || longPressElapsed) && manualDirection == null) {
                                            selectionGestureConsumed = true
                                            if (gestureCanCurl && !selectionGestureCancelledCurl) {
                                                // CurlTouch.Down is armed at pointer-down. A nested
                                                // long-press selector takes over the same stream, so
                                                // terminate the unused CurlPan sample explicitly.
                                                iosCurlTurn.event(
                                                    CurlTouchKind.Cancel, lastX, lastY, lastMillis, pointer
                                                )
                                                iosCurlTurn.reset()
                                                selectionGestureCancelledCurl = true
                                            }
                                        }

                                        lastX = active.position.x
                                        lastY = active.position.y
                                        lastMillis = active.uptimeMillis
                                        val dx = lastX - downX
                                        val dy = lastY - downY
                                        if (dx * dx + dy * dy > touchSlop * touchSlop) {
                                            movedBeyondTapSlop = true
                                        }

                                        if (active.pressed) {
                                            if (!selectionGestureConsumed && !active.isConsumed &&
                                                (lastX != downX || lastY != downY)
                                            ) {
                                                if (gestureCanCurl && ReaderCurlTouchGate.shouldFeedCurl(
                                                        deltaX = dx,
                                                        deltaY = dy,
                                                        alreadyRecognized = manualDirection != null,
                                                    )
                                                ) {
                                                    iosCurlTurn.event(
                                                        CurlTouchKind.Move, lastX, lastY, lastMillis, pointer
                                                    )
                                                }
                                                if (gestureCanCurl && manualDirection == null && iosCurlDirection == null) {
                                                    val recognized = iosCurlTurn.recognizedDirection
                                                    if (recognized != null) {
                                                        manualDirection = recognized
                                                        iosCurlTurn.begin(
                                                            direction = recognized,
                                                            width = pageWidth,
                                                            height = pageHeight,
                                                            density = readerDensity,
                                                            scope = scope,
                                                            automatic = false,
                                                        )
                                                        iosCurlDirection = recognized
                                                    }
                                                }
                                            }
                                            if (manualDirection != null) {
                                                iosCurlTurn.drag()
                                                active.consume()
                                            }
                                        } else {
                                            val direction = manualDirection
                                            if (direction != null) {
                                                iosCurlTurn.event(
                                                    CurlTouchKind.Up, lastX, lastY, lastMillis, pointer
                                                )
                                                val (commit, velocity) = iosCurlTurn.release(
                                                    direction, cancelled = false
                                                )
                                                val hasDestinationPage = paginatedPages.isNotEmpty()
                                                val targetIndex = if (hasDestinationPage) {
                                                    (currentPaginatedPageIndex +
                                                        if (direction == ReaderTurnDirection.NEXT) 1 else -1
                                                    ).coerceIn(0, paginatedPages.lastIndex)
                                                } else currentPaginatedPageIndex
                                                val shouldCommit = commit && hasDestinationPage &&
                                                    targetIndex != currentPaginatedPageIndex
                                                manualTurnSettling = true
                                                scope.launch {
                                                    try {
                                                        iosCurlTurn.settle(commit = shouldCommit, velocity = velocity)
                                                        if (shouldCommit) {
                                                            currentPaginatedPageIndex = targetIndex
                                                        }
                                                    } finally {
                                                        iosCurlTurn.reset()
                                                        iosCurlDirection = null
                                                    }
                                                }
                                                active.consume()
                                            } else if (!selectionGestureConsumed && !active.isConsumed &&
                                                !movedBeyondTapSlop && iosCurlDirection == null
                                            ) {
                                                val tappedPage = paginatedPages.getOrNull(currentPaginatedPageIndex)
                                                val tappedLink = tappedPage?.let { readerLinkAt(it, downX, downY) }
                                                if (tappedLink != null) {
                                                    handleReaderLink(tappedLink)
                                                } else when {
                                                    downX <= pageWidth * 0.22f -> turnReaderPage(false)
                                                    downX >= pageWidth * 0.78f -> turnReaderPage(true)
                                                    else -> readerChromeVisible = !readerChromeVisible
                                                }
                                            }
                                            tracking = false
                                        }
                                    }
                                    } finally {
                                        // If Compose cancels this pointer coroutine (for example when the
                                        // reader surface is detached), settle back instead of leaving a half curl.
                                        val interruptedDirection = manualDirection
                                        if (interruptedDirection != null && !manualTurnSettling &&
                                            iosCurlDirection == interruptedDirection
                                        ) {
                                            iosCurlTurn.event(
                                                CurlTouchKind.Cancel, lastX, lastY, lastMillis, pointer
                                            )
                                            val (_, velocity) = iosCurlTurn.release(
                                                interruptedDirection, cancelled = true
                                            )
                                            scope.launch {
                                                try {
                                                    iosCurlTurn.settle(commit = false, velocity = velocity)
                                                } finally {
                                                    iosCurlTurn.reset()
                                                    iosCurlDirection = null
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                detectTapGestures { offset -> handleReaderTap(offset.x, offset.y) }
                            }
                        }
                        .pointerInput(
                            uri,
                            textContent.length,
                            preferences.pageTurnMode,
                            horizontalSwipeThresholdPx,
                            currentPaginatedPageIndex,
                            paginatedPages.size,
                            readingViewportWidthPx,
                            readingViewportHeightPx,
                            activeRemoteChapterIndex,
                            remoteChapters.size,
                            chapters.size,
                            loading,
                            hasMoreLocalText,
                        ) {
                            if (preferences.pageTurnMode == ReaderPageTurnMode.HORIZONTAL_SWIPE) {
                                var horizontalDistance = 0f
                                var horizontalVelocity = 0f
                                var lastDragTime = 0L
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        horizontalDistance = 0f
                                        horizontalVelocity = 0f
                                        lastDragTime = 0L
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        horizontalDistance += dragAmount
                                        change.consume()
                                        val now = change.uptimeMillis
                                        if (lastDragTime > 0L) {
                                            val dt = (now - lastDragTime).coerceAtLeast(1L)
                                            val instant = dragAmount * 1000f / dt.toFloat()
                                            horizontalVelocity = horizontalVelocity * 0.65f + instant * 0.35f
                                        } else {
                                            horizontalVelocity = 0f
                                        }
                                        lastDragTime = now
                                    },
                                    onDragEnd = {
                                        val width = readingViewportWidthPx.coerceAtLeast(1).toFloat()
                                        val commit = kotlin.math.abs(horizontalDistance) >= horizontalSwipeThresholdPx ||
                                            (readingViewportWidthPx > 0 && ReaderPageTurnGeometry.shouldCommit(
                                                dragPx = horizontalDistance,
                                                widthPx = width,
                                                thresholdRatio = horizontalSwipeThresholdPx / width,
                                                velocityPxPerSec = horizontalVelocity,
                                            ))
                                        if (commit) {
                                            turnReaderPage(forward = horizontalDistance < 0f)
                                        }
                                        horizontalDistance = 0f
                                        horizontalVelocity = 0f
                                        lastDragTime = 0L
                                    },
                                    onDragCancel = {
                                        horizontalDistance = 0f
                                        horizontalVelocity = 0f
                                        lastDragTime = 0L
                                    },
                                )
                            }
                        }
                        .pointerInput(uri, textContent.length, preferences.pageTurnMode, readingViewportWidthPx, readingViewportHeightPx, paginatedPages.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { point ->
                                    val hit = selectionHitAtPoint(point.x, point.y) ?: return@detectDragGesturesAfterLongPress
                                    selectionAnchorOffset = hit.first
                                    selectionAnchorChapterIndex = activeRemoteChapterIndex
                                    crossChapterSelection = ReaderCrossChapterSelection(
                                        ReaderTextAnchor(activeRemoteChapterIndex, hit.first),
                                        ReaderTextAnchor(activeRemoteChapterIndex, hit.first),
                                    )
                                    sharedSelectionRange = ReaderSelectionMath.range(hit.first, hit.first, hit.second)
                                    selectionDragActive = true
                                    selectionPointerX = point.x
                                    selectionPointerY = point.y
                                    selectionEdgeDirection = 0
                                },
                                onDrag = { change, _ ->
                                    if (selectionAnchorOffset >= 0) {
                                        change.consume()
                                        updateSelectionFromPointer(change.position.x, change.position.y)
                                    }
                                },
                                onDragEnd = {
                                    selectionDragActive = false
                                    selectionEdgeDirection = 0
                                    selectionAnchorOffset = -1
                                },
                                onDragCancel = {
                                    selectionDragActive = false
                                    selectionEdgeDirection = 0
                                    selectionAnchorOffset = -1
                                },
                            )
                        },
                ) {
                    if (preferences.pageTurnMode == ReaderPageTurnMode.VERTICAL_SCROLL) {
                        if (paginatedPages.isNotEmpty() && readingViewportHeightPx > 0) {
                            val pageHeightDp = with(density) { readingViewportHeightPx.toDp() }
                            LazyColumn(
                                state = readerLazyListState,
                                modifier = Modifier.fillMaxSize().background(bg),
                            ) {
                                itemsIndexed(
                                    displayPages,
                                    key = { _, page -> "${page.id.chapterIndex}-${page.id.pageIndex}-${page.layoutRevision}" },
                                ) { _, page ->
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(pageHeightDp)
                                            .background(bg),
                                    ) {
                                        ReaderPaginatedSurface(
                                            page = page,
                                            typeface = customTypeface,
                                            annotationBookKey = uri.toString(),
                                            chapterText = textContent,
                                            sharedSelectionRange = sharedSelectionRange,
                                            crossChapterSelection = crossChapterSelection,
                                            selectedTextOverride = crossChapterSelection?.let { selection ->
                                                ReaderCrossChapterSelection.selectedText(selection, chapterText = { chapterTextCache[it] })
                                            },
                                            onSelectionRangeChange = ::updateSelectionRangeFromHandle,
                                            onExtendSelection = ::extendSelectionToAdjacentPage,
                                            showSelectionToolbar = page.id.pageIndex == selectionToolbarPageIndex,
                                            furniture = furnitureFor(page),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                if (hasMoreLocalText) {
                                    item(key = "load-more-local-text") {
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = ::loadMoreLocalText,
                                            enabled = !loadingMoreText,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = preferences.horizontalMarginDp.dp, vertical = 16.dp),
                                        ) {
                                            Text(if (loadingMoreText) "正在读取后续正文…" else "继续加载后续正文 · 已载入 ${textContent.length} 字")
                                        }
                                    }
                                }
                                item(key = "reader-bottom-space") { Spacer(Modifier.height(40.dp)) }
                            }
                        } else if (isPaginating) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                com.toolbox.allinone.ui.theme.QfCircularProgressIndicator(strokeWidth = 2.dp)
                            }
                        } else {
                            Column(
                                Modifier.fillMaxSize().verticalScroll(scrollState)
                                    .padding(horizontal = preferences.horizontalMarginDp.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    textContent,
                                    fontSize = preferences.fontSizeSp.sp,
                                    lineHeight = (preferences.fontSizeSp * preferences.lineSpacing).sp,
                                    color = fg,
                                    fontFamily = customTypeface?.let { FontFamily(it) } ?: FontFamily.Default,
                                    textAlign = if (preferences.textAlignment == ReaderTextAlignment.JUSTIFY) TextAlign.Justify else TextAlign.Start,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textIndent = TextIndent(firstLine = if (preferences.firstLineIndent) (preferences.fontSizeSp * 2f).sp else 0.sp),
                                    ),
                                    onTextLayout = { textLayoutResult = it },
                                )
                            }
                        }
                        fontLoadError?.let { warning ->
                            Text(warning, color = fg.copy(alpha = 0.68f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = preferences.horizontalMarginDp.dp, vertical = 8.dp))
                        }
                    } else {
                        Box(Modifier.fillMaxSize().background(bg)) {
                            val currentPage = displayPages.getOrNull(currentPaginatedPageIndex)
                            if (currentPage != null && preferences.pageTurnMode == ReaderPageTurnMode.IOS_CURL) {
                                ReaderIosCurlPaginatedSurface(
                                    pages = displayPages,
                                    pageIndex = currentPaginatedPageIndex,
                                    direction = iosCurlDirection,
                                    turn = iosCurlTurn,
                                    background = bg,
                                    typeface = customTypeface,
                                    annotationBookKey = uri.toString(),
                                    chapterText = textContent,
                                    sharedSelectionRange = sharedSelectionRange,
                                    crossChapterSelection = crossChapterSelection,
                                    selectedTextOverride = crossChapterSelection?.let { selection ->
                                        ReaderCrossChapterSelection.selectedText(selection, chapterText = { chapterTextCache[it] })
                                    },
                                    onSelectionRangeChange = ::updateSelectionRangeFromHandle,
                                    onExtendSelection = ::extendSelectionToAdjacentPage,
                                    furniture = ::furnitureFor,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else if (currentPage != null) {
                                val turnMode = preferences.pageTurnMode
                                if (turnMode == ReaderPageTurnMode.COVER || turnMode == ReaderPageTurnMode.SLIDE) {
                                    ReaderPageTurnSurface(
                                        pages = displayPages,
                                        pageIndex = currentPaginatedPageIndex,
                                        mode = turnMode,
                                        background = bg,
                                        modifier = Modifier.fillMaxSize(),
                                        dragEnabled = !selectionDragActive,
                                        canTurn = { forward ->
                                            if (forward) {
                                                currentPaginatedPageIndex < paginatedPages.lastIndex ||
                                                    (remoteChapters.isNotEmpty() && activeRemoteChapterIndex < remoteChapters.lastIndex) ||
                                                    hasMoreLocalText
                                            } else {
                                                currentPaginatedPageIndex > 0 ||
                                                    (remoteChapters.isNotEmpty() && activeRemoteChapterIndex > 0)
                                            }
                                        },
                                        onTurn = ::turnReaderPage,
                                    ) { page ->
                                        ReaderPaginatedSurface(
                                            page = page,
                                            typeface = customTypeface,
                                            annotationBookKey = uri.toString(),
                                            chapterText = textContent,
                                            sharedSelectionRange = sharedSelectionRange,
                                            crossChapterSelection = crossChapterSelection,
                                            selectedTextOverride = crossChapterSelection?.let { selection ->
                                                ReaderCrossChapterSelection.selectedText(selection, chapterText = { chapterTextCache[it] })
                                            },
                                            onSelectionRangeChange = ::updateSelectionRangeFromHandle,
                                            onExtendSelection = ::extendSelectionToAdjacentPage,
                                            showSelectionToolbar = page.id.pageIndex == currentPaginatedPageIndex,
                                            furniture = furnitureFor(page),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                } else {
                                    ReaderPaginatedSurface(
                                        page = currentPage,
                                        typeface = customTypeface,
                                        annotationBookKey = uri.toString(),
                                        chapterText = textContent,
                                        sharedSelectionRange = sharedSelectionRange,
                                        crossChapterSelection = crossChapterSelection,
                                        selectedTextOverride = crossChapterSelection?.let { selection ->
                                            ReaderCrossChapterSelection.selectedText(selection, chapterText = { chapterTextCache[it] })
                                        },
                                        onSelectionRangeChange = ::updateSelectionRangeFromHandle,
                                        onExtendSelection = ::extendSelectionToAdjacentPage,
                                        furniture = furnitureFor(currentPage),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            } else if (isPaginating) {
                                com.toolbox.allinone.ui.theme.QfCircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center).size(26.dp),
                                    strokeWidth = 2.dp,
                                    color = fg.copy(alpha = 0.7f),
                                )
                            } else if (paginationError != null) {
                                Column(
                                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("固定分页暂不可用", color = fg, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(6.dp))
                                    Text(paginationError.orEmpty(), color = fg.copy(alpha = 0.68f), style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(10.dp))
                                    TextButton(onClick = {
                                        val fallback = preferences.copy(pageTurnMode = ReaderPageTurnMode.VERTICAL_SCROLL)
                                        preferences = fallback
                                        scope.launch { container.readerPreferences.save(uri.toString(), fallback) }
                                    }) { Text("切换连续滚动") }
                                }
                            }
                            if (hasMoreLocalText && currentPage != null && currentPaginatedPageIndex == paginatedPages.lastIndex) {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = ::loadMoreLocalText,
                                    enabled = !loadingMoreText,
                                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                                ) {
                                    Text(if (loadingMoreText) "正在读取后续正文…" else "继续加载后续正文")
                                }
                            }
                            fontLoadError?.let { warning ->
                                Text(
                                    warning,
                                    color = fg.copy(alpha = 0.66f),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

        }

        if (!loading && error == null) {
            val animatedBookProgress by animateFloatAsState(
                targetValue = readerBookProgress.coerceIn(0f, 1f),
                animationSpec = if (motionEnabled) {
                    tween((360 * motionScale).toInt().coerceAtLeast(1))
                } else {
                    snap()
                },
                label = "readerBookProgress",
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(fg.copy(alpha = 0.04f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(animatedBookProgress)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                )
            }
        }

            // R62：自动翻页倒计时胶囊（仅在正文阅读时显示；点按可重新计时）
        val autoInterval = preferences.normalizedAutoTurnSeconds
        AnimatedVisibility(
            visible = autoInterval > 0 && !readerChromeVisible && !loading && error == null &&
                readerResumed && !showSettings && !selectionDragActive && !isPaginating,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 14.dp),
            enter = if (motionEnabled) fadeIn(tween((150 * motionScale).toInt().coerceAtLeast(1))) else EnterTransition.None,
            exit = if (motionEnabled) fadeOut(tween((110 * motionScale).toInt().coerceAtLeast(1))) else ExitTransition.None,
        ) {
            Surface(
                onClick = { autoTurnRemaining = autoInterval },
                shape = RoundedCornerShape(50),
                color = chrome.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, fg.copy(alpha = 0.08f)),
                shadowElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    com.toolbox.allinone.ui.theme.QfCircularProgressIndicator(
                        progress = {
                            (autoTurnRemaining.toFloat() / autoInterval.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.size(13.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = fg.copy(alpha = 0.12f),
                        strokeWidth = 1.6.dp,
                    )
                    Text(
                        if (autoTurnRemaining > 0) "自动翻页 ${autoTurnRemaining}s" else "自动翻页",
                        fontSize = 10.sp,
                        color = fg.copy(alpha = 0.74f),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

            // 重排进度提示：旧页继续显示，仅在中央浮一枚小胶囊，不打断阅读
            if (isPaginating && paginatedPages.isNotEmpty() && !loading && error == null) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(99.dp),
                    color = chrome.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.08f)),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)))
                        Spacer(Modifier.width(7.dp))
                        Text("正在重新排版…", fontSize = 10.sp, color = fg.copy(alpha = 0.62f), letterSpacing = 0.4.sp)
                    }
                }
            }

            AnimatedVisibility(
                visible = readerChromeVisible || loading,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = if (motionEnabled) fadeIn(tween((170 * motionScale).toInt().coerceAtLeast(1))) +
                    slideInVertically(animationSpec = tween((190 * motionScale).toInt().coerceAtLeast(1))) { -it / 4 }
                    else EnterTransition.None,
                exit = if (motionEnabled) fadeOut(tween((120 * motionScale).toInt().coerceAtLeast(1))) +
                    slideOutVertically(animationSpec = tween((140 * motionScale).toInt().coerceAtLeast(1))) { -it / 5 }
                    else ExitTransition.None,
            ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .shadow(14.dp, RoundedCornerShape(24.dp), clip = false),
                shape = RoundedCornerShape(24.dp),
                color = chrome.copy(alpha = 0.965f),
                border = BorderStroke(1.dp, fg.copy(alpha = 0.075f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(fg.copy(alpha = 0.055f))
                            .border(1.dp, fg.copy(alpha = 0.07f), CircleShape),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            "返回",
                            tint = fg.copy(alpha = 0.84f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                furnitureChapterTitle,
                                color = fg.copy(alpha = 0.95f),
                                fontSize = 15.5.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        val chapterIndexLabel = if (remoteChapters.isNotEmpty()) {
                            "第 ${activeRemoteChapterIndex + 1}/${remoteChapters.size} 章 · "
                        } else ""
                        Text(
                            when {
                                loading -> "正在加载…"
                                else -> buildString {
                                    append(chapterIndexLabel)
                                    append("${textContent.length} 字")
                                    if (textContent.isNotBlank()) append(" · 约 ${estimateReadingMinutes(textContent.length)} 分钟")
                                }
                            },
                            color = fg.copy(alpha = 0.42f),
                            fontSize = 10.sp,
                            letterSpacing = 0.25.sp,
                            maxLines = 1,
                        )
                    }
                    ReaderTopAction(
                        icon = if (preferences.theme == ReaderTheme.NIGHT || preferences.theme == ReaderTheme.OLED) {
                            Icons.Default.LightMode
                        } else {
                            Icons.Default.DarkMode
                        },
                        label = "切换夜间",
                        fg = fg,
                    ) {
                        val next = when (preferences.theme) {
                            ReaderTheme.NIGHT, ReaderTheme.OLED -> ReaderTheme.PAPER
                            else -> ReaderTheme.NIGHT
                        }
                        preferences = preferences.copy(theme = next)
                        scope.launch { container.readerPreferences.save(uri.toString(), preferences) }
                    }
                    Spacer(Modifier.width(5.dp))
                    ReaderTopAction(
                        icon = Icons.Default.Search,
                        label = "书内搜索",
                        fg = fg,
                    ) { showSearch = true }
                }
            }
            }
            // 底部面板：章节导航 + 进度 + 四个入口。上半条是“翻到哪儿”，下半条是“想干什么”。
            AnimatedVisibility(
                visible = readerChromeVisible && !loading && error == null,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = if (motionEnabled) fadeIn(tween((170 * motionScale).toInt().coerceAtLeast(1))) +
                    slideInVertically(animationSpec = tween((190 * motionScale).toInt().coerceAtLeast(1))) { it / 5 }
                    else EnterTransition.None,
                exit = if (motionEnabled) fadeOut(tween((120 * motionScale).toInt().coerceAtLeast(1))) +
                    slideOutVertically(animationSpec = tween((140 * motionScale).toInt().coerceAtLeast(1))) { it / 6 }
                    else ExitTransition.None,
            ) {
                val pagedProgress = readerUsingFixedPages
                val continuousPageProgress = readerUsingFlowPages
                val displayProgress = seekPreview ?: if (progressScope == ReaderProgressScope.BOOK) readerBookProgress else displayChapterProgress
                val currentPage = readerPageNumber
                val pageCount = readerPageTotal
                val chapterHasPrev = remoteChapters.size > 1 && activeRemoteChapterIndex > 0
                val chapterHasNext = remoteChapters.size > 1 && activeRemoteChapterIndex < remoteChapters.lastIndex
                val currentBookmarked = bookmarks.any {
                    it.chapterIndex == activeRemoteChapterIndex && it.charOffset == visibleCharacterOffset()
                }
                val pageLabel = when {
                    paginatedPages.size > 1 -> "第 $currentPage / $pageCount 屏"
                    remoteChapters.isNotEmpty() -> "第 ${activeRemoteChapterIndex + 1} / ${remoteChapters.size} 章"
                    chapters.isNotEmpty() -> "共 ${chapters.size} 章"
                    else -> "整篇"
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .shadow(20.dp, RoundedCornerShape(28.dp), clip = false),
                    shape = RoundedCornerShape(28.dp),
                    color = chrome.copy(alpha = 0.985f),
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.08f)),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        // 顶部小握把：让面板像一张可收起的书签卡
                        Box(
                            Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(34.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(fg.copy(alpha = 0.12f)),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ReaderChapterStepButton(
                                previous = true,
                                enabled = chapterHasPrev && !loading,
                                fg = fg,
                            ) { openRemoteChapter(activeRemoteChapterIndex - 1) }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    if (progressScope == ReaderProgressScope.BOOK) "全书进度" else "本章进度",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 1.8.sp,
                                    color = fg.copy(alpha = 0.42f),
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${(displayProgress * 100).toInt()}",
                                        fontSize = 30.sp,
                                        lineHeight = 32.sp,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Medium,
                                        color = fg,
                                    )
                                    Text(
                                        "%",
                                        fontSize = 10.sp,
                                        color = fg.copy(alpha = 0.46f),
                                        modifier = Modifier.padding(start = 1.dp, top = 12.dp),
                                    )
                                    Spacer(Modifier.width(11.dp))
                                    Box(
                                        Modifier
                                            .width(1.dp)
                                            .height(13.dp)
                                            .background(fg.copy(alpha = 0.12f)),
                                    )
                                    Spacer(Modifier.width(11.dp))
                                    Text(
                                        pageLabel,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = fg.copy(alpha = 0.60f),
                                        maxLines = 1,
                                    )
                                }
                            }
                            ReaderChapterStepButton(
                                previous = false,
                                enabled = chapterHasNext && !loading,
                                fg = fg,
                            ) { openRemoteChapter(activeRemoteChapterIndex + 1) }
                        }
                        Spacer(Modifier.height(4.dp))
                        ReaderSeekBar(
                            fraction = displayProgress,
                            enabled = if (progressScope == ReaderProgressScope.BOOK) {
                                remoteChapters.size > 1 || chapters.size > 1 || textContent.length > 0
                            } else if (pagedProgress || continuousPageProgress) paginatedPages.size > 1 else scrollState.maxValue > 0,
                            accent = MaterialTheme.colorScheme.primary,
                            track = fg.copy(alpha = 0.16f),
                            onSeek = { progress -> seekPreview = progress.coerceIn(0f, 1f) },
                            onSeekFinished = { progress ->
                                seekPreview = null
                                applySeek(progress)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(fg.copy(alpha = 0.045f))
                                    .padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                ReaderScopeChip("本章", progressScope == ReaderProgressScope.CHAPTER) {
                                    progressScope = ReaderProgressScope.CHAPTER
                                }
                                ReaderScopeChip("全书", progressScope == ReaderProgressScope.BOOK) {
                                    progressScope = ReaderProgressScope.BOOK
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                buildString {
                                    if (textContent.isNotBlank()) {
                                        append("本章约 ${estimateReadingMinutes(textContent.length)} 分钟")
                                    }
                                    if (todayReadingSeconds > 0) {
                                        if (isNotEmpty()) append(" · ")
                                        append("今日 ${readingDurationLabel(todayReadingSeconds)} / ${readingGoalMinutes} 分钟")
                                    }
                                },
                                fontSize = 10.sp,
                                color = fg.copy(alpha = 0.40f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(fg.copy(alpha = 0.06f)))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ReaderChromeAction(
                                label = "目录",
                                tint = fg,
                                modifier = Modifier.weight(1f),
                                onClick = { showToc = true },
                                icon = { tint -> Icon(Icons.Default.List, null, tint = tint, modifier = Modifier.size(21.dp)) },
                            )
                            QfBookmarkToggleButton(
                                checked = currentBookmarked,
                                onToggle = { saveScroll(scrollState.value) },
                                modifier = Modifier.weight(1f),
                                label = "书签",
                                tint = fg,
                                lift = 7.dp,
                                durationMs = 320,
                            )
                            ReaderChromeAction(
                                label = if (ttsSpeaking) "停止" else "朗读",
                                tint = fg,
                                active = ttsSpeaking,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (ttsSpeaking) {
                                        tts.stop()
                                        ttsSpeaking = false
                                    } else if (ttsReady && textContent.isNotBlank()) {
                                        val start = visibleCharacterOffset().coerceIn(0, textContent.length)
                                        val chunks = splitSpeechText(textContent.substring(start), MAX_TTS_CHUNK_CHARS)
                                        if (chunks.isNotEmpty()) {
                                            val ids = chunks.indices.map { "qf-reader-${System.currentTimeMillis()}-$it" }
                                            finalUtteranceId.set(ids.last())
                                            ttsSpeaking = true
                                            chunks.forEachIndexed { index, chunk ->
                                                tts.speak(chunk, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, ids[index])
                                            }
                                        }
                                    }
                                },
                                icon = { tint ->
                                    Icon(if (ttsSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp, null, tint = tint, modifier = Modifier.size(21.dp))
                                },
                            )
                            ReaderChromeAction(
                                label = "排版",
                                tint = fg,
                                modifier = Modifier.weight(1f),
                                onClick = { showSettings = true },
                                icon = { tint -> Icon(Icons.Default.FormatSize, null, tint = tint, modifier = Modifier.size(21.dp)) },
                            )
                        }
                    }
                }

            }

        if (showSettings) {
            ReaderSettingsSheet(
                preferences = preferences,
                showAssetFolderOption = supportsSafAssetFolder,
                onDismiss = { showSettings = false },
                onChooseFont = {
                    showSettings = false
                    fontLauncher.launch(arrayOf("font/*", "application/octet-stream", "application/x-font-ttf", "application/x-font-opentype"))
                },
                onChooseAssetFolder = {
                    showSettings = false
                    assetFolderLauncher.launch(null)
                },
                onChanged = { next ->
                    val layoutChanged = next.fontSizeSp != preferences.fontSizeSp ||
                        next.lineSpacing != preferences.lineSpacing ||
                        next.horizontalMarginDp != preferences.horizontalMarginDp ||
                        next.firstLineIndent != preferences.firstLineIndent ||
                        next.textAlignment != preferences.textAlignment
                    if (layoutChanged && textContent.isNotBlank() && !loading) {
                        restoreReadOffset = visibleCharacterOffset().coerceAtLeast(1)
                        textLayoutResult = null
                    }
                    val oldAssetTreeUri = preferences.assetTreeUri
                    val assetFolderChanged = next.assetTreeUri != oldAssetTreeUri
                    preferences = next
                    scope.launch { container.readerPreferences.save(uri.toString(), next) }
                    if (assetFolderChanged) {
                        if (!oldAssetTreeUri.isNullOrBlank()) {
                            runCatching {
                                context.contentResolver.releasePersistableUriPermission(
                                    Uri.parse(oldAssetTreeUri),
                                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            }
                        }
                        documentReloadKey++
                    }
                }
            )
        }
        if (showToc || showBookmarks) {
            val navChapters = if (remoteChapters.isNotEmpty()) {
                remoteChapters.mapIndexed { index, chapter -> ReaderJumpItem(chapter.title, index) }
            } else chapters
            ReaderNavigatorSheet(
                initialTab = if (showToc) ReaderNavTab.TOC else ReaderNavTab.BOOKMARKS,
                // 在线书的 fileName 是「书名 · 章节」，面板标题只留书名。
                bookTitle = if (remoteChapters.isNotEmpty()) fileName.substringBefore(" · ") else fileName,
                chapters = navChapters,
                currentChapterPosition = if (remoteChapters.isNotEmpty()) {
                    activeRemoteChapterIndex
                } else {
                    // 单文档 TXT：目录项存的是章节起始字符位，取最后一个“已越过的章节”作为当前项。
                    val offset = visibleCharacterOffset()
                    navChapters.lastOrNull { it.position <= offset }?.position
                },
                currentChapterLabel = if (remoteChapters.isNotEmpty()) {
                    "第 ${activeRemoteChapterIndex + 1}/${remoteChapters.size} 章"
                } else null,
                currentScreenLabel = if (paginatedPages.size > 1) {
                    "第 $readerPageNumber/$readerPageTotal 屏"
                } else null,
                bookmarks = bookmarks,
                chapterTitleOf = { index -> remoteChapters.getOrNull(index)?.title },
                onSelectChapter = { item ->
                    if (remoteChapters.isNotEmpty()) openRemoteChapter(item.position) else jumpToTextOffset(item.position)
                    showToc = false
                    showBookmarks = false
                },
                onSelectBookmark = { bookmark ->
                    when {
                        remoteChapters.isNotEmpty() && bookmark.chapterIndex != activeRemoteChapterIndex ->
                            openRemoteChapter(bookmark.chapterIndex.coerceIn(0, remoteChapters.lastIndex), bookmark.charOffset.coerceAtLeast(0))
                        bookmark.charOffset >= 0 -> jumpToTextOffset(bookmark.charOffset)
                        else -> scope.launch { scrollState.scrollTo(bookmark.position.coerceIn(0, scrollState.maxValue)) }
                    }
                    showToc = false
                    showBookmarks = false
                },
                onDismiss = {
                    showToc = false
                    showBookmarks = false
                },
            )
        }
        if (showSearch) {
            ReaderSearchSheet(
                query = searchQuery,
                onQueryChanged = {
                    searchQuery = it
                    searchHighlight = null
                },
                matches = searchMatches,
                incomplete = hasMoreLocalText,
                onSelect = { item ->
                    searchHighlight = if (searchQuery.isNotEmpty() && item.position in textContent.indices) {
                        item.position..((item.position + searchQuery.length - 1).coerceAtMost(textContent.lastIndex))
                    } else null
                    showSearch = false
                    jumpToTextOffset(item.position)
                },
                onDismiss = { showSearch = false },
            )
        }
    }
    }
}

private data class ReaderDocumentLoad(
    val content: LocalBookContent,
    val remoteChapters: List<ReaderSourceChapter> = emptyList(),
    val activeChapterIndex: Int = 0,
)

private const val MAX_FONT_BYTES = 5 * 1024 * 1024
private const val MAX_TTS_CHUNK_CHARS = 3200

private fun splitSpeechText(text: String, maxChunk: Int): List<String> {
    if (text.isBlank()) return emptyList()
    val chunks = mutableListOf<String>()
    var offset = 0
    while (offset < text.length) {
        var end = minOf(offset + maxChunk, text.length)
        if (end < text.length) {
            val newline = text.lastIndexOf('\n', end).takeIf { it > offset + maxChunk / 2 }
            val sentence = text.lastIndexOfAny(charArrayOf('。', '！', '？', '.', '!', '?', '；', ';'), end)
                .takeIf { it > offset + maxChunk / 2 }
            end = maxOf(newline ?: -1, sentence ?: -1).let { if (it > offset) it + 1 else end }
        }
        val part = text.substring(offset, end).trim()
        if (part.isNotEmpty()) chunks += part
        offset = end.coerceAtLeast(offset + 1)
    }
    return chunks
}

private data class ReaderJumpItem(val title: String, val position: Int)

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

private fun readerShelfId(uri: Uri): String = when {
    uri.scheme == "qfbook" && uri.host == ReaderOnlineRepository.SOURCE_CUSTOM ->
        "custom:${uri.getQueryParameter("sourceId").orEmpty()}:${uri.getQueryParameter("bookUrl").orEmpty()}"
    uri.scheme == "qfbook" && uri.host in setOf(ReaderOnlineRepository.SOURCE_GUTENBERG, ReaderOnlineRepository.SOURCE_WIKISOURCE) ->
        "${uri.host}:${uri.lastPathSegment.orEmpty()}"
    else -> uri.toString()
}


/** 阅读导航面板的两个标签。 */
private enum class ReaderNavTab { TOC, BOOKMARKS }

/**
 * 目录 / 书签合成一张纸面面板。
 *
 * 目录项沿用「序号 + 标题」，当前章带左侧强调条与「当前位置」副行——这是 Readest、
 * JustRead 一类阅读器的通行做法：翻目录时先确认“我现在在哪”，再决定跳哪。
 * 书签项显示章名与备注，样式与目录保持一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderNavigatorSheet(
    initialTab: ReaderNavTab,
    bookTitle: String,
    chapters: List<ReaderJumpItem>,
    currentChapterPosition: Int?,
    currentChapterLabel: String?,
    currentScreenLabel: String?,
    bookmarks: List<ReaderBookmark>,
    chapterTitleOf: (Int) -> String?,
    onSelectChapter: (ReaderJumpItem) -> Unit,
    onSelectBookmark: (ReaderBookmark) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var query by remember { mutableStateOf("") }
    val filteredChapters = remember(chapters, query) {
        val keyword = query.trim()
        chapters.mapIndexed { index, item -> index to item }
            .filter { (_, item) -> keyword.isBlank() || item.title.contains(keyword, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = QfPopupDefaults.sheetShape,
        dragHandle = {
            Box(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                )
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(bottom = 20.dp)
        ) {
            Column(Modifier.padding(horizontal = 22.dp)) {
                Text(
                    bookTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append("共 ${chapters.size} 章")
                        if (currentChapterLabel != null) append(" · ").append(currentChapterLabel)
                        if (currentScreenLabel != null) append(" · ").append(currentScreenLabel)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                ReaderNavChip("目录", chapters.size, tab == ReaderNavTab.TOC) { tab = ReaderNavTab.TOC }
                ReaderNavChip("书签", bookmarks.size, tab == ReaderNavTab.BOOKMARKS) { tab = ReaderNavTab.BOOKMARKS }
            }

            if (tab == ReaderNavTab.TOC) {
                ReaderNavSearch(query = query, onQueryChange = { query = it })
                Spacer(Modifier.height(8.dp))
                when {
                    chapters.isEmpty() -> ReaderNavEmpty("没有识别到标准章节标题。")
                    filteredChapters.isEmpty() -> ReaderNavEmpty("没有匹配的章节")
                    else -> LazyColumn(Modifier.heightIn(max = 440.dp)) {
                        items(filteredChapters, key = { "${it.second.position}_${it.second.title}" }) { indexed ->
                            val item = indexed.second
                            val isCurrent = item.position == currentChapterPosition
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 1.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
                                        else Color.Transparent
                                    )
                                    .clickable { onSelectChapter(item) }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .width(3.dp)
                                            .height(15.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent
                                            ),
                                    )
                                    Spacer(Modifier.width(9.dp))
                                    Text(
                                        (indexed.first + 1).toString().padStart(2, '0'),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        item.title,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    if (isCurrent) {
                                        Text(
                                            "阅读中",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                if (isCurrent && (currentScreenLabel ?: currentChapterLabel) != null) {
                                    Text(
                                        "当前位置 · ${currentScreenLabel ?: currentChapterLabel}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                        modifier = Modifier.padding(start = 12.dp, top = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (bookmarks.isEmpty()) {
                    ReaderNavEmpty("暂无书签\n阅读时点击底栏书签图标可添加")
                } else {
                    LazyColumn(Modifier.heightIn(max = 440.dp)) {
                        itemsIndexed(
                            bookmarks,
                            key = { _, bm -> "${bm.chapterIndex}_${bm.charOffset}_${bm.position}" },
                        ) { index, bookmark ->
                            val chapterName = chapterTitleOf(bookmark.chapterIndex)
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 1.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectBookmark(bookmark) }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Default.Bookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            chapterName ?: bookmark.label.ifBlank { "书签" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            buildString {
                                                if (chapterName != null && bookmark.label.isNotBlank()) {
                                                    append(bookmark.label).append(" · ")
                                                }
                                                append("点击跳转")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (index < bookmarks.lastIndex) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 22.dp)
                                            .height(1.dp)
                                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 面板里的搜索条：约 44dp 高的纸面填充，兼顾紧凑与可点击面积。 */
@Composable
private fun ReaderNavSearch(query: String, onQueryChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isEmpty()) {
                Text(
                    "搜索章节名称",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                )
            }
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "清除章节搜索",
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** 目录 / 书签切换胶囊，带条数。 */
@Composable
private fun ReaderNavChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (count > 0) {
            Spacer(Modifier.width(6.dp))
            Text(
                count.toString(),
                fontSize = 10.sp,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

/** 面板空态：一句纸面口径的提示，不用插图。 */
@Composable
private fun ReaderNavEmpty(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSearchSheet(
    query: String,
    onQueryChanged: (String) -> Unit,
    matches: List<ReaderJumpItem>,
    incomplete: Boolean = false,
    onSelect: (ReaderJumpItem) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = QfPopupDefaults.sheetShape,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text("搜索正文", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            MochiTextField(
                value = query,
                onValueChange = onQueryChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = "关键字",
                singleLine = true,
            )
            if (query.isNotBlank()) {
                Text(
                    if (incomplete) "${matches.size} 个匹配位置（仅搜索已载入正文；最多显示 100 条）" else "${matches.size} 个匹配位置（最多显示 100 条）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            when {
                query.isBlank() -> {
                    Text(
                        "输入关键字搜索已载入的正文内容",
                        modifier = Modifier.padding(vertical = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                matches.isEmpty() -> {
                    Text(
                        "没有找到匹配内容",
                        modifier = Modifier.padding(vertical = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                else -> {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(matches, key = { "${it.position}_${it.title}" }) { item ->
                            Column(Modifier.fillMaxWidth().clickable { onSelect(item) }.padding(vertical = 10.dp)) {
                                QfHighlightSearchText(
                                    text = item.title,
                                    query = query,
                                    modifier = Modifier.fillMaxWidth(),
                                    lift = 10.dp,
                                    durationMs = 320,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text("跳转到正文位置 ${item.position}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun pageTurnHint(mode: ReaderPageTurnMode): String = when (mode) {
    ReaderPageTurnMode.TAP_ZONES -> "点击屏幕左右两侧翻页 · 中间切换工具栏"
    ReaderPageTurnMode.HORIZONTAL_SWIPE -> "左右滑动翻页 · 点击切换工具栏"
    ReaderPageTurnMode.IOS_CURL -> "iOS 仿真翻页 · 拖动页面边缘或点击翻页"
    ReaderPageTurnMode.COVER -> "覆盖翻页 · 新页在下、旧页滑出（兼容覆盖模式）"
    ReaderPageTurnMode.SLIDE -> "平移翻页 · 两页一起横移（兼容平移模式）"
    ReaderPageTurnMode.VERTICAL_SCROLL -> "上下滚动阅读 · 点击切换工具栏"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    showAssetFolderOption: Boolean = false,
    onDismiss: () -> Unit,
    onChooseFont: () -> Unit,
    onChooseAssetFolder: () -> Unit = {},
    onChanged: (ReaderPreferences) -> Unit,
) {
    val themes = listOf(
        Triple(ReaderTheme.SYSTEM, "跟随", MaterialTheme.colorScheme.surfaceVariant),
        Triple(ReaderTheme.PAPER, "纸页", QfVoyagePalette.Paper),
        Triple(ReaderTheme.SEPIA, "羊皮", Color(0xFFEFE3C9)),
        Triple(ReaderTheme.GREEN, "护眼", Color(0xFFDCE5D2)),
        Triple(ReaderTheme.NIGHT, "夜间", QfVoyagePalette.Espresso),
        Triple(ReaderTheme.OLED, "纯黑", Color.Black),
    )
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "阅读设置",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Serif,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onChanged(ReaderPreferences()) }) { Text("恢复默认", fontSize = 12.sp) }
            }

            // 排版方案：四档预设一次改字号/行距/段距/页边距
            ReaderSettingLabel("排版方案")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                ReaderLayoutPreset.values().forEach { preset ->
                    val selected = preset.matches(preferences)
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f).clickable { onChanged(preset.applyTo(preferences)) },
                    ) {
                        Text(
                            preset.label,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        )
                    }
                }
            }
            Text(
                if (ReaderLayoutPreset.values().any { it.matches(preferences) }) "预设只改排版，不动主题与字体"
                else "已手动微调，未套用任何方案",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            // 主题：一行色卡，点选即预览
            ReaderSettingLabel("主题")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            ) {
                themes.forEach { (theme, label, color) ->
                    val selected = preferences.theme == theme
                    val darkSwatch = color.luminance() < 0.45f
                    val lineInk = if (darkSwatch) Color.White.copy(alpha = 0.40f) else Color.Black.copy(alpha = 0.26f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onChanged(preferences.copy(theme = theme)) }
                            .padding(horizontal = 3.dp, vertical = 4.dp),
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(color)
                                .border(
                                    BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
                                    ),
                                    RoundedCornerShape(14.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            // 迷你书页预览：三条正文线，一眼看出纸面/墨色组合
                            Column(
                                Modifier.width(22.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(lineInk))
                                Box(Modifier.fillMaxWidth(0.72f).height(2.dp).clip(RoundedCornerShape(1.dp)).background(lineInk))
                                Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(lineInk))
                            }
                            if (selected) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(13.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onPrimary),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            ReaderSectionHeader("字号与间距")
            // 字号：21 档刻度旋钮（12-32sp），拖动跟手 32%、松手吸附；A-/A+ 仍可一键微调
            ReaderSettingLabel("字号", "${preferences.fontSizeSp.toInt()} sp")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
            ) {
                TextButton(onClick = { onChanged(preferences.copy(fontSizeSp = (preferences.fontSizeSp - 1f).coerceIn(12f, 32f))) }) { Text("A-", fontSize = 15.sp) }
                FeelDial(
                    value = preferences.fontSizeSp.roundToInt().coerceIn(12, 32),
                    range = 12..32,
                    onValueChange = { onChanged(preferences.copy(fontSizeSp = it.toFloat())) },
                    size = 132.dp,
                    label = { "$it" },
                    caption = "sp",
                )
                TextButton(onClick = { onChanged(preferences.copy(fontSizeSp = (preferences.fontSizeSp + 1f).coerceIn(12f, 32f))) }) { Text("A+", fontSize = 17.sp) }
            }

            ReaderSettingLabel("行距", String.format(Locale.getDefault(), "%.2f", preferences.lineSpacing))
            QfSlider(
                value = preferences.lineSpacing,
                onValueChange = { onChanged(preferences.copy(lineSpacing = it)) },
                valueRange = 1f..2.4f,
                steps = 13,
            )

            ReaderSettingLabel("段距", if (preferences.paragraphSpacing <= 0.02f) "关闭" else String.format(Locale.getDefault(), "%.2f 行", preferences.paragraphSpacing))
            QfSlider(
                value = preferences.paragraphSpacing,
                onValueChange = { onChanged(preferences.copy(paragraphSpacing = it)) },
                valueRange = 0f..1.2f,
                steps = 11,
            )

            ReaderSettingLabel("字距", if (preferences.letterSpacing <= 0.002f) "默认" else String.format(Locale.getDefault(), "%.3f em", preferences.letterSpacing))
            QfSlider(
                value = preferences.letterSpacing,
                onValueChange = { onChanged(preferences.copy(letterSpacing = it)) },
                valueRange = 0f..0.16f,
                steps = 15,
            )

            ReaderSectionHeader("版心与对齐")
            ReaderSettingLabel("左右页边距", "${preferences.horizontalMarginDp.toInt()} dp")
            QfSlider(
                value = preferences.horizontalMarginDp,
                onValueChange = { onChanged(preferences.copy(horizontalMarginDp = it)) },
                valueRange = 8f..42f,
                steps = 16,
            )

            ReaderSettingLabel("对齐")
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                listOf(
                    ReaderTextAlignment.JUSTIFY to "两端对齐",
                    ReaderTextAlignment.LEFT to "左对齐",
                ).forEach { (alignment, label) ->
                    val selected = preferences.textAlignment == alignment
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.clickable { onChanged(preferences.copy(textAlignment = alignment)) },
                    ) {
                        Text(
                            label,
                            fontSize = 12.sp,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            ReaderSettingRow("段首缩进两字", "中文正文的常规排版", preferences.firstLineIndent) {
                onChanged(preferences.copy(firstLineIndent = it))
            }
            ReaderSettingRow("页眉页脚", "章节名、页码、本章进度、时间与电量", preferences.showPageFurniture) {
                onChanged(preferences.copy(showPageFurniture = it))
            }

            ReaderSectionHeader("字体")
            Text(
                if (preferences.fontUri.isNullOrBlank()) "内置字族，切换后正文立即重排" else "已导入字体文件，字族暂不生效",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                ReaderFontFamily.values().forEach { family ->
                    val selected = preferences.fontFamily == family
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f).clickable { onChanged(preferences.copy(fontFamily = family)) },
                    ) {
                        Text(
                            family.displayLabel(),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            fontFamily = FontFamily(family.toTypeface() ?: Typeface.DEFAULT),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自定义字体", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (preferences.fontUri.isNullOrBlank()) "当前使用系统默认字体" else "已选择自定义字体",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onChooseFont) { Text("导入字体", fontSize = 12.sp) }
            }
            if (!preferences.fontUri.isNullOrBlank()) {
                TextButton(onClick = { onChanged(preferences.copy(fontUri = null)) }) { Text("恢复默认字体", fontSize = 12.sp) }
            }
            Text(
                "支持 .ttf / .otf；字体文件仅保存在本机，单文件不超过 5 MB。",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ReaderSectionHeader("翻页与交互")
            ReaderSettingLabel("翻页方式")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                ReaderPageTurnMode.entries.forEach { mode ->
                    val selected = preferences.pageTurnMode == mode
                    TextButton(
                        onClick = { onChanged(preferences.copy(pageTurnMode = mode)) },
                        modifier = Modifier.background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            RoundedCornerShape(10.dp),
                        ),
                    ) {
                        Text(
                            when (mode) {
                                ReaderPageTurnMode.TAP_ZONES -> "点击"
                                ReaderPageTurnMode.HORIZONTAL_SWIPE -> "滑动"
                                ReaderPageTurnMode.IOS_CURL -> "仿真"
                                ReaderPageTurnMode.COVER -> "覆盖"
                                ReaderPageTurnMode.SLIDE -> "平移"
                                ReaderPageTurnMode.VERTICAL_SCROLL -> "滚动"
                            },
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            Text(
                pageTurnHint(preferences.pageTurnMode),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(Modifier.height(10.dp))
            ReaderSettingLabel(
                "自动翻页",
                if (preferences.normalizedAutoTurnSeconds == 0) "关闭" else "每 ${preferences.normalizedAutoTurnSeconds} 秒翻到下一页",
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                listOf(0 to "关闭", 5 to "5 秒", 10 to "10 秒", 15 to "15 秒", 30 to "30 秒").forEach { (seconds, label) ->
                    val selected = preferences.normalizedAutoTurnSeconds == seconds
                    TextButton(
                        onClick = { onChanged(preferences.copy(autoTurnSeconds = seconds)) },
                        modifier = Modifier.background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            RoundedCornerShape(10.dp),
                        ),
                    ) {
                        Text(label, fontSize = 12.sp)
                    }
                }
            }
            Text(
                "开启后正文页按设定秒数自动翻到下一页；点正文呼出菜单、打开设置或划选文字时暂停，右下角胶囊显示倒计时，点按可重新计时。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text("亮度与朗读", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (preferences.screenBrightness < 0f) "屏幕亮度：跟随系统" else "屏幕亮度：${(preferences.screenBrightness * 100).toInt()}%",
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    QfSlider(
                        value = if (preferences.screenBrightness < 0f) 0.55f else preferences.screenBrightness,
                        onValueChange = { onChanged(preferences.copy(screenBrightness = it.coerceIn(0.15f, 1f))) },
                        valueRange = 0.15f..1f,
                        steps = 16,
                    )
                    TextButton(onClick = { onChanged(preferences.copy(screenBrightness = -1f)) }) { Text("恢复系统亮度", fontSize = 12.sp) }
                    Text(
                        "朗读速度 ${String.format(Locale.getDefault(), "%.1f", preferences.speechRate)}×",
                        fontSize = 12.sp,
                    )
                    QfSlider(
                        value = preferences.speechRate,
                        onValueChange = { onChanged(preferences.copy(speechRate = it)) },
                        valueRange = 0.7f..1.6f,
                        steps = 8,
                    )
                }
            }

            ReaderSectionHeader("其他")
            ReaderSettingRow("阅读时屏幕常亮", "只在当前阅读页生效", preferences.keepScreenOn) {
                onChanged(preferences.copy(keepScreenOn = it))
            }
            ReaderSettingRow("音量键翻页", "音量上键上一页 · 音量下键下一页", preferences.volumeKeyTurn) {
                onChanged(preferences.copy(volumeKeyTurn = it))
            }

            if (showAssetFolderOption) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text("本地 HTML 图片目录", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (preferences.assetTreeUri.isNullOrBlank()) "选择 HTML 文件所在文件夹，允许阅读器读取其中引用的相对图片。" else "已关联图片目录；仅读取该目录内的图片文件。",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onChooseAssetFolder) { Text(if (preferences.assetTreeUri.isNullOrBlank()) "选择图片目录" else "更换目录", fontSize = 12.sp) }
                            if (!preferences.assetTreeUri.isNullOrBlank()) {
                                TextButton(onClick = { onChanged(preferences.copy(assetTreeUri = null)) }) { Text("取消关联", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }

        }
    }
}

/** 设置面板里的开关行：左标题右开关。 */
@Composable
private fun ReaderSettingRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp)
            Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QfSwitch(checked = checked, onCheckedChange = onChange)
    }
}


private const val READER_LOAD_MORE_CHARS = 60_000

private fun estimateReadingMinutes(characterCount: Int): Int =
    if (characterCount <= 0) 0 else ((characterCount + 449) / 450).coerceAtLeast(1)

private fun estimatePages(totalChars: Int, fontSizeSp: Float, lineSpacing: Float): Int {
    if (totalChars <= 0) return 1
    // 估算：字号越大每行字越少、行距越大每页行越少；以 17sp/1.55 为基准约 24 行/页、每行 30 字
    val baseCharsPerLine = 30 * (17f / fontSizeSp)
    val baseLinesPerPage = 24 / (lineSpacing / 1.55f)
    val charsPerPage = (baseCharsPerLine * baseLinesPerPage).coerceAtLeast(50f)
    return kotlin.math.ceil(totalChars / charsPerPage).toInt().coerceAtLeast(1)
}
/** 状态栏时间与电量，供页脚使用；每 30 秒刷新一次时间，电量走系统广播。 */
@Composable
internal fun rememberReaderStatus(): Pair<String, Int> {
    val context = LocalContext.current
    val formatter = remember { java.text.SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var clock by remember { mutableStateOf(formatter.format(java.util.Date())) }
    var battery by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        while (true) {
            clock = formatter.format(java.util.Date())
            delay(30_000)
        }
    }
    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: android.content.Intent?) {
                val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (level >= 0 && scale > 0) battery = (level * 100 / scale).coerceIn(0, 100)
            }
        }
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return clock to battery
}

/** 底栏进度口径切换：本章 / 全书。 */
@Composable
private fun ReaderScopeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(99.dp)
    Text(
        text = label,
        fontSize = 10.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** 顶栏的圆形小动作，和纸面卡片保持同一套圆角与低对比底色。 */
@Composable
private fun ReaderTopAction(
    icon: ImageVector,
    label: String,
    fg: Color,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(fg.copy(alpha = 0.045f))
            .border(1.dp, fg.copy(alpha = 0.07f), CircleShape),
    ) {
        Icon(icon, label, tint = fg.copy(alpha = 0.76f), modifier = Modifier.size(18.dp))
    }
}

/** 章节前后翻页的圆形按钮；底部面板左右各一个，替代两枚文字按钮。 */
@Composable
private fun ReaderChapterStepButton(
    previous: Boolean,
    enabled: Boolean,
    fg: Color,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            
.background(fg.copy(alpha = if (enabled) 0.045f else 0.02f))
            .border(1.dp, fg.copy(alpha = if (enabled) 0.08f else 0.04f), CircleShape),
    ) {
        Icon(
            if (previous) Icons.Default.KeyboardArrowLeft else Icons.Default.KeyboardArrowRight,
            if (previous) "上一章" else "下一章",
            tint = fg.copy(alpha = if (enabled) 0.76f else 0.20f),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 底部面板里的一个入口：图标 + 一行小字，选中时是一块很淡的陶土色底。 */
@Composable
private fun ReaderChromeAction(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    active: Boolean = false,
    icon: @Composable (Color) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (active) accent.copy(alpha = 0.11f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon(if (active) accent else tint.copy(alpha = 0.76f))
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            color = if (active) accent else tint.copy(alpha = 0.58f),
        )
    }
}

/** 设置面板的区块标题：一小段强调条 + 黑体小标题。 */
@Composable
private fun ReaderSectionHeader(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(12.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
        )
    }
}

/** 设置面板的小标题。 */
@Composable
private fun ReaderSettingLabel(text: String, value: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (value != null) {
            Spacer(Modifier.weight(1f))
            Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * 底部细进度条：3dp 轨道 + 手绘圆点，替代 Material Slider 的大拇指，
 * 让底栏在纸面上只是一条“书脊刻度”，而不是一块控件。
 */
@Composable
private fun ReaderSeekBar(
    fraction: Float,
    enabled: Boolean,
    accent: Color,
    track: Color,
    onSeek: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnSeekFinished by rememberUpdatedState(onSeekFinished)
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (motionEnabled) {
            tween((260 * motionScale).toInt().coerceAtLeast(1))
        } else {
            snap()
        },
        label = "readerSeekFraction",
    )
    // TRACK 阶段直接用拖动值 1:1 跟手，不让 260ms 缓动拖慢滑块；松手后回到父级给出的正式进度。
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(enabled) { if (!enabled) dragFraction = null }
    Canvas(
        modifier = modifier
            .height(44.dp)
            .semantics {
                contentDescription = "阅读进度"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        latestOnSeekFinished(target.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        var value = (down.position.x / width).coerceIn(0f, 1f)
                        dragFraction = value
                        latestOnSeek(value)
                        drag(down.id) { change ->
                            value = (change.position.x / width).coerceIn(0f, 1f)
                            dragFraction = value
                            latestOnSeek(value)
                            change.consume()
                        }
                        latestOnSeekFinished(value)
                        dragFraction = null
                    }
                } finally {
                    dragFraction = null
                }
            },
    ) {
        val shownFraction = (dragFraction ?: animatedFraction).coerceIn(0f, 1f)
        val centerY = size.height / 2f
        val stroke = 3.dp.toPx()
        val alpha = if (enabled) 1f else 0.4f
        drawLine(
            color = track.copy(alpha = track.alpha * alpha),
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val head = size.width * shownFraction
        drawLine(
            color = accent.copy(alpha = alpha),
            start = Offset(0f, centerY),
            end = Offset(head, centerY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(color = accent.copy(alpha = 0.16f * alpha), radius = 8.dp.toPx(), center = Offset(head, centerY))
        drawCircle(color = accent.copy(alpha = alpha), radius = 4.dp.toPx(), center = Offset(head, centerY))
    }
}

/** 阅读时长的轻量格式：不足一分钟不显示“0 分钟”。 */
private fun readingDurationLabel(totalSeconds: Int): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    return if (seconds < 60) "不足 1 分钟" else "${seconds / 60} 分钟"
}

/** 字体族在设置面板里的中文名。 */
private fun ReaderFontFamily.displayLabel(): String = when (this) {
    ReaderFontFamily.SYSTEM -> "系统"
    ReaderFontFamily.SERIF -> "宋体"
    ReaderFontFamily.SANS -> "黑体"
    ReaderFontFamily.MONO -> "等宽"
}
