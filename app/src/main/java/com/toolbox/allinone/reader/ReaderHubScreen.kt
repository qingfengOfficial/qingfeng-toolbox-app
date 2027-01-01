package com.toolbox.allinone.reader

import com.toolbox.allinone.ui.theme.QfDropdownMenu
import com.toolbox.allinone.feel.QfMagneticButton
import com.toolbox.allinone.feel.QfReadingProgressRing
import com.toolbox.allinone.feel.qfScrollProgressLine
import com.toolbox.allinone.feel.QfViewFlipButton
import com.toolbox.allinone.core.AppContainer
import org.json.JSONObject

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.toolbox.allinone.filetools.FileReaderRoute
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import androidx.compose.runtime.CompositionLocalProvider
import com.toolbox.allinone.ui.theme.LocalQfPopupCorner
import com.toolbox.allinone.ui.theme.LocalQfShapeScale
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeFontFamilyChoice
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfShapeScale
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.qfShapesForStyle
import com.toolbox.allinone.ui.theme.qfThemeTypography
import com.toolbox.allinone.ui.theme.QfMotionFlavor
import com.toolbox.allinone.ui.theme.qfMotionLanguage
import com.toolbox.allinone.ui.theme.QfStatePanel
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.VicoTheme
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem

private enum class ReaderHubTab(val label: String) {
    SHELF("书架"), ONLINE("在线书库"), LOCAL("本地导入"), SOURCES("书源管理"), SETTINGS("阅读设置")
}

/** Reader center with a warm paper-and-ink visual system, independent from the music module. */
@Composable
fun ReaderHubScreen(navController: NavController) {
    MochiMaterialTheme(useMochiControls = true) { ReaderHubScreenContent(navController) }
}

@Composable
private fun ReaderHubScreenContent(navController: NavController) {
    val context = LocalContext.current
    val isDark = LocalThemeDark.current
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    val motion = qfMotionLanguage()
    val appContainer = remember(context) { AppContainer.from(context) }
    val repository = remember { ReaderLibraryRepository(context) }
    val onlineRepository = remember { ReaderOnlineRepository(context) }
    val bookSourceRepository = appContainer.readerBookSourceRepository
    val bookSourceEnginePool = appContainer.readerBookSourceEnginePool
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTabName by rememberSaveable { mutableStateOf(ReaderHubTab.SHELF.name) }
    val selectedTab = runCatching { ReaderHubTab.valueOf(selectedTabName) }.getOrDefault(ReaderHubTab.SHELF)
    var shelfBooks by remember { mutableStateOf(repository.all()) }
    var onlineQuery by rememberSaveable { mutableStateOf("") }
    var onlineSource by rememberSaveable { mutableStateOf(ReaderOnlineRepository.SOURCE_WIKISOURCE) }
    var onlineBooks by remember { mutableStateOf<List<OnlineNovel>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    var onlineLoaded by remember { mutableStateOf(false) }
    var onlineSearchRequest by remember { mutableStateOf(0) }
    var onlineSearchJob by remember { mutableStateOf<Job?>(null) }
    // 书城推荐页：按书源缓存 explore 分类，避免每次切回 Tab 都重新解析。
    var discoverCache by remember { mutableStateOf<Map<String, List<ExploreGroup>>>(emptyMap()) }
    var discoverLoading by remember { mutableStateOf(false) }
    var discoverError by remember { mutableStateOf<String?>(null) }
    var discoverRequestSource by remember { mutableStateOf<String?>(null) }
    var customSources by remember { mutableStateOf(bookSourceRepository.all()) }
    var sourceMessage by remember { mutableStateOf<String?>(null) }
    var sourceCacheStats by remember { mutableStateOf(ReaderContentCacheStats(0, 0)) }
    var sourceImportBusy by remember { mutableStateOf(false) }
    var showPasteSourceDialog by rememberSaveable { mutableStateOf(false) }
    var showUrlSourceDialog by rememberSaveable { mutableStateOf(false) }
    var showCloudSourceDialog by rememberSaveable { mutableStateOf(false) }
    var showSourcePreviewDialog by remember { mutableStateOf(false) }
    var pendingSourceImportText by remember { mutableStateOf("") }
    var pendingSourcePreview by remember { mutableStateOf<BookSourceImportPreview?>(null) }
    var duplicateSourceMode by rememberSaveable { mutableStateOf(ReaderBookSourceRepository.DuplicateMode.UPDATE.name) }
    var sourcePasteText by remember { mutableStateOf("") }
    var sourceImportUrl by rememberSaveable { mutableStateOf("") }
    var renameSourceId by remember { mutableStateOf<String?>(null) }
    var renameSourceText by rememberSaveable { mutableStateOf("") }
    var editRulesSourceId by remember { mutableStateOf<String?>(null) }
    var editRulesText by remember { mutableStateOf("") }
    var editRulesError by remember { mutableStateOf<String?>(null) }
    var editRulesVisual by remember { mutableStateOf(true) }
    var loginSource by remember { mutableStateOf<ReaderBookSource?>(null) }
    var loginInputValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loginRememberCredentials by rememberSaveable { mutableStateOf(false) }
    var loginBusy by remember { mutableStateOf(false) }
    var loginStatus by remember { mutableStateOf<String?>(null) }
    // 排行榜/发现页：非 null 时全屏展示对应书源的 explore 结果
    var exploreSourceId by remember { mutableStateOf<String?>(null) }
    // 运行日志页：非 null 时全屏展示
    var showReaderLog by remember { mutableStateOf(false) }
    val onlineSearchActive = onlineLoading || onlineLoaded || (onlineError != null && onlineQuery.isNotBlank())

    // 书籍信息页：点击书架/在线书库/本地导入/发现页的书籍先看详情，再开始或继续阅读。
    var infoShelfBook by remember { mutableStateOf<ShelfBook?>(null) }
    var infoOnlineBook by remember { mutableStateOf<OnlineNovel?>(null) }
    var infoDetail by remember { mutableStateOf<ReaderSourceBookInfo?>(null) }
    var infoChapters by remember { mutableStateOf<List<ReaderSourceChapter>>(emptyList()) }
    var infoLoading by remember { mutableStateOf(false) }
    var infoError by remember { mutableStateOf<String?>(null) }
    var infoLoadJob by remember { mutableStateOf<Job?>(null) }

    // Custom online sources must open through their own rule engine instead of handing the
    // book-page URL to the generic file viewer. The old path could show raw website HTML and
    // never expose the source's table of contents or chapter extraction rules.
    var customReaderBook by remember { mutableStateOf<OnlineNovel?>(null) }
    var customReaderBookInfo by remember { mutableStateOf<ReaderSourceBookInfo?>(null) }
    var customReaderChapters by remember { mutableStateOf<List<ReaderSourceChapter>>(emptyList()) }
    var customReaderLoadingChapters by remember { mutableStateOf(false) }
    var customReaderChaptersError by remember { mutableStateOf<String?>(null) }
    var customReaderChapterIndex by remember { mutableStateOf(-1) }
    var customReaderChapterText by remember { mutableStateOf("") }
    var customReaderLoadingChapter by remember { mutableStateOf(false) }
    var customReaderChapterError by remember { mutableStateOf<String?>(null) }
    var customReaderResumeChapterIndex by remember { mutableStateOf(0) }
    var customReaderPreferences by remember { mutableStateOf(ReaderPreferences()) }
    var showCustomReaderSettings by remember { mutableStateOf(false) }
    val customReaderPrefsKey = customReaderBook?.let { it.bookUrl ?: it.textUrl }.orEmpty()

    LaunchedEffect(Unit) {
        sourceCacheStats = withContext(Dispatchers.IO) { bookSourceRepository.contentCacheStats() }
    }

    LaunchedEffect(customReaderPrefsKey) {
        if (customReaderPrefsKey.isBlank()) return@LaunchedEffect
        customReaderPreferences = appContainer.readerPreferences.load(customReaderPrefsKey)
    }

    fun refreshShelf() {
        shelfBooks = repository.all()
    }

    fun refreshSources() {
        customSources = bookSourceRepository.all()
        scope.launch {
            sourceCacheStats = withContext(Dispatchers.IO) { bookSourceRepository.contentCacheStats() }
        }
        sourceMessage = "当前已保存 ${customSources.size} 个自定义书源"
    }

    fun showImportResult(result: BookSourceImportResult) {
        customSources = bookSourceRepository.all()
        sourceMessage = "新增 ${result.imported} 个，更新 ${result.updated} 个。" + result.messages.take(3).joinToString("；")
    }

    fun saveOnlineBookToShelf(book: OnlineNovel) {
        val uri = onlineUri(book)
        repository.upsert(
            ShelfBook(
                id = onlineShelfId(book),
                title = book.title,
                author = book.author,
                kind = book.source,
                uri = uri.toString(),
                coverUrl = book.coverUrl,
            )
        )
        refreshShelf()
    }

    fun loadCustomBook(book: OnlineNovel) {
        val sourceId = book.customSourceId.orEmpty()
        val bookUrl = (book.bookUrl ?: book.textUrl).trim()
        if (sourceId.isBlank() || bookUrl.isBlank()) {
            customReaderChaptersError = "书源结果缺少来源 ID 或书籍地址。请重新搜索该书目。"
            return
        }
        customReaderBook = book
        customReaderBookInfo = null
        customReaderChapters = emptyList()
        customReaderLoadingChapters = true
        customReaderChaptersError = null
        customReaderChapterIndex = -1
        customReaderChapterText = ""
        customReaderChapterError = null
        saveOnlineBookToShelf(book)
        customReaderResumeChapterIndex = repository.get(onlineShelfId(book))?.chapterIndex ?: 0
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    bookSourceEnginePool.loadBook(
                        sourceId = sourceId,
                        bookUrl = bookUrl,
                        fallbackTitle = book.title,
                        fallbackAuthor = book.author,
                        fallbackCoverUrl = book.coverUrl,
                    )
                }
                if (customReaderBook?.customSourceId == sourceId && (customReaderBook?.bookUrl ?: customReaderBook?.textUrl) == bookUrl) {
                    customReaderBookInfo = loaded.info
                    customReaderChapters = loaded.chapters
                    val enrichedBook = book.copy(
                        title = loaded.info.title.ifBlank { book.title },
                        author = loaded.info.author.ifBlank { book.author },
                        coverUrl = loaded.info.coverUrl.ifBlank { book.coverUrl },
                    )
                    customReaderBook = enrichedBook
                    saveOnlineBookToShelf(enrichedBook)
                    sourceCacheStats = withContext(Dispatchers.IO) { bookSourceRepository.contentCacheStats() }
                    if (loaded.chapters.isEmpty()) customReaderChaptersError = "书源没有返回可读章节。"
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (customReaderBook?.customSourceId == sourceId && (customReaderBook?.bookUrl ?: customReaderBook?.textUrl) == bookUrl) {
                    customReaderChaptersError = failure.message ?: "目录加载失败，请检查书源规则或站点状态。"
                }
            } finally {
                if (customReaderBook?.customSourceId == sourceId && (customReaderBook?.bookUrl ?: customReaderBook?.textUrl) == bookUrl) {
                    customReaderLoadingChapters = false
                }
            }
        }
    }

    fun openCustomChapter(index: Int) {
        val book = customReaderBook ?: return
        val chapter = customReaderChapters.getOrNull(index) ?: return
        val sourceId = book.customSourceId ?: return
        customReaderChapterIndex = index
        customReaderChapterText = ""
        customReaderChapterError = null
        customReaderLoadingChapter = true
        scope.launch {
            try {
                val cachedBody = ReaderOnlineChapterTextCache.get(sourceId, chapter.url)
                val body = cachedBody ?: withContext(Dispatchers.IO) {
                    bookSourceEnginePool.readChapter(
                        sourceId,
                        chapter.url,
                        chapter.title,
                        (book.bookUrl ?: book.textUrl),
                        book.title,
                    )
                }
                ReaderOnlineChapterTextCache.put(sourceId, chapter.url, body)
                if (customReaderBook?.customSourceId == sourceId &&
                    (customReaderBook?.bookUrl ?: customReaderBook?.textUrl) == (book.bookUrl ?: book.textUrl) &&
                    customReaderChapterIndex == index
                ) {
                    customReaderChapterText = body
                    sourceCacheStats = withContext(Dispatchers.IO) { bookSourceRepository.contentCacheStats() }
                    repository.updateReadingPosition(
                        id = onlineShelfId(book),
                        chapterIndex = index,
                        charOffset = 0,
                        progress = if (customReaderChapters.isEmpty()) 0 else (((index + 1) * 100f) / customReaderChapters.size).toInt().coerceIn(0, 100),
                    )
                    refreshShelf()
                    // 预取下一章正文：正文仓库自带章节缓存，用户点「下一章」时不用再等一次网络。
                    val nextChapter = customReaderChapters.getOrNull(index + 1)
                    if (nextChapter != null) {
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                bookSourceEnginePool.readChapter(
                                    sourceId,
                                    nextChapter.url,
                                    nextChapter.title,
                                    book.bookUrl ?: book.textUrl,
                                )
                            }.onSuccess { prefetchedBody ->
                                ReaderOnlineChapterTextCache.put(sourceId, nextChapter.url, prefetchedBody)
                            }
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (customReaderBook?.customSourceId == sourceId &&
                    (customReaderBook?.bookUrl ?: customReaderBook?.textUrl) == (book.bookUrl ?: book.textUrl) &&
                    customReaderChapterIndex == index
                ) {
                    customReaderChapterError = failure.message ?: "章节正文加载失败。"
                }
            } finally {
                if (customReaderBook?.customSourceId == sourceId &&
                    (customReaderBook?.bookUrl ?: customReaderBook?.textUrl) == (book.bookUrl ?: book.textUrl) &&
                    customReaderChapterIndex == index
                ) {
                    customReaderLoadingChapter = false
                }
            }
        }
    }

    fun openOnlineBook(book: OnlineNovel) {
        if (book.source == ReaderOnlineRepository.SOURCE_CUSTOM && !book.customSourceId.isNullOrBlank()) {
            loadCustomBook(book)
        } else {
            saveOnlineBookToShelf(book)
            val uri = onlineUri(book)
            navController.navigate(FileReaderRoute.create(uri)) { launchSingleTop = true }
        }
    }

    fun openShelfBook(book: ShelfBook) {
        val uri = book.uri?.let(Uri::parse)
        val customNovel = shelfBookToCustomNovel(book)
        if (customNovel != null) {
            loadCustomBook(customNovel)
        } else if (uri != null) {
            navController.navigate(FileReaderRoute.create(uri)) { launchSingleTop = true }
        }
    }

    fun closeReaderInfo() {
        infoLoadJob?.cancel()
        infoLoadJob = null
        infoShelfBook = null
        infoOnlineBook = null
        infoDetail = null
        infoChapters = emptyList()
        infoLoading = false
        infoError = null
    }

    fun loadReaderInfoDetail(book: OnlineNovel) {
        val sourceId = book.customSourceId.orEmpty().trim()
        val bookUrl = (book.bookUrl ?: book.textUrl).trim()
        if (sourceId.isBlank() || bookUrl.isBlank()) {
            infoLoading = false
            infoError = "书源结果缺少来源 ID 或书籍地址，无法补全书目信息。"
            return
        }
        infoLoadJob?.cancel()
        infoDetail = null
        infoChapters = emptyList()
        infoError = null
        infoLoading = true
        infoLoadJob = scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    bookSourceEnginePool.loadBook(
                        sourceId = sourceId,
                        bookUrl = bookUrl,
                        fallbackTitle = book.title,
                        fallbackAuthor = book.author,
                        fallbackCoverUrl = book.coverUrl,
                    )
                }
                val current = infoOnlineBook
                if (current != null && current.customSourceId == sourceId && (current.bookUrl ?: current.textUrl).trim() == bookUrl) {
                    infoDetail = loaded.info
                    infoChapters = loaded.chapters
                    if (loaded.chapters.isEmpty()) infoError = "书源没有返回可读章节。"
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val current = infoOnlineBook
                if (current != null && current.customSourceId == sourceId && (current.bookUrl ?: current.textUrl).trim() == bookUrl) {
                    infoError = failure.message ?: "书籍详情加载失败，请检查书源规则或站点状态。"
                }
            } finally {
                val current = infoOnlineBook
                if (current != null && current.customSourceId == sourceId && (current.bookUrl ?: current.textUrl).trim() == bookUrl) {
                    infoLoading = false
                }
            }
        }
    }

    fun openShelfBookInfo(book: ShelfBook) {
        infoLoadJob?.cancel()
        infoLoadJob = null
        infoShelfBook = book
        infoOnlineBook = null
        infoDetail = null
        infoChapters = emptyList()
        infoError = null
        infoLoading = false
        val customNovel = shelfBookToCustomNovel(book)
        if (customNovel != null) {
            infoOnlineBook = customNovel
            loadReaderInfoDetail(customNovel)
        }
    }

    fun openOnlineBookInfo(book: OnlineNovel) {
        infoLoadJob?.cancel()
        infoLoadJob = null
        infoShelfBook = repository.get(onlineShelfId(book))
        infoOnlineBook = book
        infoDetail = null
        infoChapters = emptyList()
        infoError = null
        infoLoading = false
        if (book.source == ReaderOnlineRepository.SOURCE_CUSTOM && !book.customSourceId.isNullOrBlank()) {
            loadReaderInfoDetail(book)
        }
    }

    fun readReaderInfoBook() {
        val shelf = infoShelfBook
        val online = infoOnlineBook
        closeReaderInfo()
        when {
            online != null -> openOnlineBook(online)
            shelf != null -> openShelfBook(shelf)
        }
    }

    fun addReaderInfoBookToShelf() {
        val online = infoOnlineBook ?: return
        val enriched = online.copy(
            title = infoDetail?.title?.takeIf { it.isNotBlank() } ?: online.title,
            author = infoDetail?.author?.takeIf { it.isNotBlank() } ?: online.author,
            coverUrl = infoDetail?.coverUrl?.takeIf { it.isNotBlank() } ?: online.coverUrl,
        )
        saveOnlineBookToShelf(enriched)
        infoShelfBook = repository.get(onlineShelfId(enriched))
        infoOnlineBook = enriched
    }

    fun closeCustomReader() {
        customReaderBook = null
        customReaderBookInfo = null
        customReaderChapters = emptyList()
        customReaderChapterText = ""
        customReaderChapterIndex = -1
        customReaderChaptersError = null
        customReaderChapterError = null
        customReaderLoadingChapters = false
        customReaderLoadingChapter = false
    }

    fun exitOnlineSearch() {
        onlineSearchJob?.cancel()
        onlineSearchRequest++
        onlineLoading = false
        onlineLoaded = false
        onlineBooks = emptyList()
        onlineError = null
        onlineQuery = ""
    }

    fun handleReaderHubBack() {
        when {
            selectedTabName == ReaderHubTab.ONLINE.name && onlineSearchActive -> exitOnlineSearch()
            selectedTabName != ReaderHubTab.SHELF.name -> selectedTabName = ReaderHubTab.SHELF.name
            else -> navController.popBackStack()
        }
    }

    // 注册顺序：子标签回书架 < 在线搜索退出 < 自定义阅读器/书籍详情；后注册的优先级更高。
    BackHandler(enabled = selectedTabName != ReaderHubTab.SHELF.name && !(selectedTabName == ReaderHubTab.ONLINE.name && onlineSearchActive)) {
        selectedTabName = ReaderHubTab.SHELF.name
    }

    BackHandler(enabled = selectedTabName == ReaderHubTab.ONLINE.name && onlineSearchActive) {
        exitOnlineSearch()
    }

    BackHandler(enabled = customReaderBook != null) {
        if (customReaderChapterIndex >= 0) {
            customReaderChapterIndex = -1
            customReaderChapterText = ""
            customReaderChapterError = null
        } else {
            closeCustomReader()
        }
    }

    BackHandler(enabled = customReaderBook == null && (infoShelfBook != null || infoOnlineBook != null)) {
        closeReaderInfo()
    }

    suspend fun prepareSourcePreview(input: String) {
        pendingSourceImportText = input
        pendingSourcePreview = withContext(Dispatchers.IO) { bookSourceRepository.previewImportText(input) }
        showPasteSourceDialog = false
        showUrlSourceDialog = false
        showSourcePreviewDialog = true
    }

    fun openLocal(uri: Uri, title: String) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val normalizedTitle = title.ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "本地书籍" }
        val isCbz = normalizedTitle.endsWith(".cbz", true) || uri.lastPathSegment?.endsWith(".cbz", true) == true
        val book = ShelfBook(
            id = uri.toString(),
            title = normalizedTitle.substringBeforeLast('.'),
            author = if (isCbz) "本地漫画" else "本地文件",
            kind = ReaderLibraryRepository.KIND_LOCAL,
            uri = uri.toString(),
        )
        repository.upsert(book)
        if (isCbz) {
            scope.launch {
                val cover = withContext(Dispatchers.IO) {
                    runCatching { ReaderCbzLoader.cover(context, context.contentResolver, uri) }.getOrNull()
                }
                if (cover != null && repository.get(book.id) != null) {
                    repository.upsert(book.copy(coverUrl = cover))
                    refreshShelf()
                }
            }
        }
        refreshShelf()
        selectedTabName = ReaderHubTab.SHELF.name
        navController.navigate(FileReaderRoute.create(uri)) { launchSingleTop = true }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else "本地书籍"
                }
            }.getOrNull().orEmpty()
            openLocal(uri, name)
        }
    }

    suspend fun searchOnline() {
        val requestId = onlineSearchRequest + 1
        onlineSearchRequest = requestId
        val requestedSource = onlineSource
        val requestedQuery = onlineQuery
        onlineLoading = true
        onlineError = null
        // 新查询先清空旧结果，聚合搜索过程中再按书源陆续上屏。
        onlineBooks = emptyList()
        onlineLoaded = false
        try {
            var completionMessage: String? = null
            val results = when {
                requestedSource == "custom:all" -> {
                    val enabled = bookSourceRepository.all()
                        .filter { it.enabled }
                        // 最近搜到过书的书源优先；连续失败的书源排到最后，避免每次都被它们拖到超时。
                        .sortedWith(
                            compareByDescending<ReaderBookSource> { ReaderSourceSearchHealth.score(it.id) }
                                .thenByDescending { it.priority }
                        )
                    if (enabled.isEmpty()) error("还没有启用的自定义书源。请先导入书源并启用。")
                    // 聚合搜索只取健康度最高的前 48 个源：手机上每个书源都持有独立
                    // Rhino 会话，220 个源全量并发会互相抢带宽并拖到 24 秒总超时。
                    // 未覆盖的源仍可在上方切换到单书源精确搜索。
                    val ranked = enabled
                    val core = ranked.take(24)
                    val rest = ranked.drop(24)
                    val rotate = if (rest.isEmpty()) 0 else ((requestId * 24) % rest.size)
                    val aggregateSources = core + (rest.drop(rotate) + rest.take(rotate)).take(24)
                    // Limit active source work on low-memory phones. Every source owns an
                    // independent rule session and request state.
                    val concurrency = Semaphore(12)
                    val collected = java.util.Collections.synchronizedList(mutableListOf<OnlineNovel>())
                    val seenKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())
                    val failures = java.util.concurrent.atomic.AtomicInteger(0)
                    val completed = withTimeoutOrNull(30_000) {
                        coroutineScope {
                            aggregateSources.map { source ->
                                async {
                                    try {
                                        // 新搜索已经发起时，旧搜索的排队任务直接退出，避免两批 96 路请求互相抢带宽。
                                        if (requestId != onlineSearchRequest) {
                                            throw kotlinx.coroutines.CancellationException("search superseded")
                                        }
                                        val matches = concurrency.withPermit {
                                            // 等信号量期间可能已经有新搜索，拿到许可后必须再检查一次。
                                            if (requestId != onlineSearchRequest) {
                                                throw kotlinx.coroutines.CancellationException("search superseded")
                                            }
                                            // 聚合搜索只要第一页：翻页留给「单书源搜索」，
                                            // 否则 3 页串行会让每个书源的最坏耗时翻三倍。
                                            kotlinx.coroutines.withTimeout(6_000) {
                                                bookSourceEnginePool.search(source.id, requestedQuery, maxPages = 1)
                                            }
                                        }
                                        // 边搜边出：某个书源先返回就先上屏，不再等全部书源跑完。
                                        val fresh = matches.filter { novel ->
                                            seenKeys.add("${novel.customSourceId}:${novel.bookUrl ?: novel.textUrl}")
                                        }
                                        if (fresh.isNotEmpty()) {
                                            collected.addAll(fresh)
                                            if (requestId == onlineSearchRequest &&
                                                requestedSource == onlineSource &&
                                                requestedQuery == onlineQuery
                                            ) {
                                                onlineBooks = collected.toList()
                                                onlineLoaded = true
                                            }
                                        }
                                        ReaderLog.i("SearchUI", "书源「${source.name}」搜索成功：${matches.size} 条")
                                    } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
                                        // 外层 30 秒总超时也会以 TimeoutCancellationException 形式到达这里；
                                        // 先确认父协程仍存活，避免把总超时误记成每个书源的失败。
                                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                        // withTimeout 的单源超时只应跳过这个书源，不能把整个聚合搜索连坐取消。
                                        failures.incrementAndGet()
                                        ReaderSourceSearchHealth.failure(source.id)
                                        ReaderLog.w("SearchUI", "书源「${source.name}」搜索超时")
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (failure: Exception) {
                                        failures.incrementAndGet()
                                        ReaderLog.w("SearchUI", "书源「${source.name}」搜索失败：${failure.message.orEmpty().take(120)}")
                                    }
                                }
                            }.awaitAll()
                        }
                        true
                    } ?: false
                    completionMessage = when {
                        !completed && collected.isNotEmpty() -> "已显示先返回的 ${collected.size} 条结果，其余书源响应较慢，可继续等待或用单书源搜索。"
                        !completed -> "聚合搜索 30 秒内没有取到结果；部分站点可能很慢或被网络拦截，请改用单书源重试。"
                        failures.get() > 0 && collected.isNotEmpty() -> "搜索完成，${failures.get()} 个书源不可用或超时，其余结果仍可使用。"
                        failures.get() > 0 -> "已完成聚合搜索，但 ${failures.get()} 个书源不可用或超时，暂未取得可展示结果。可选择单个书源重试。"
                        else -> null
                    }
                    collected.toList().distinctBy { "${it.customSourceId}:${it.bookUrl ?: it.textUrl}" }
                }
                requestedSource.startsWith("custom:") -> bookSourceEnginePool.search(requestedSource.removePrefix("custom:"), requestedQuery)
                    .distinctBy { "${it.customSourceId}:${it.bookUrl ?: it.textUrl}" }
                else -> onlineRepository.search(requestedQuery, requestedSource)
            }
            if (requestId == onlineSearchRequest && requestedSource == onlineSource && requestedQuery == onlineQuery) {
                onlineBooks = results
                onlineLoaded = true
                onlineError = completionMessage
                if (onlineBooks.isEmpty() && onlineError == null) onlineError = "没有找到匹配书目。可试试书名或作者名。"
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (requestId == onlineSearchRequest && requestedSource == onlineSource && requestedQuery == onlineQuery) {
                onlineError = "在线书库暂时不可用：${failure.message ?: "网络连接失败"}"
            }
        } finally {
            if (requestId == onlineSearchRequest) onlineLoading = false
        }
    }

    val sourceImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                sourceImportBusy = true
                try {
                    val input = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val count = stream.read(buffer)
                                if (count < 0) break
                                total += count
                                output.write(buffer, 0, count)
                            }
                            output.toString(Charsets.UTF_8.name())
                        } ?: error("无法读取所选文件")
                    }
                    prepareSourcePreview(input)
                    sourceMessage = null
                } catch (failure: Exception) {
                    sourceMessage = "读取失败：${failure.message.orEmpty().take(160)}"
                } finally {
                    sourceImportBusy = false
                }
            }
        }
    }

    fun startSearch(queryOverride: String? = null) {
        if (queryOverride != null) onlineQuery = queryOverride
        onlineSearchJob?.cancel()
        // 先失效旧请求，防止旧协程的 finally 把新搜索的 loading 关掉。
        onlineSearchRequest++
        onlineSearchJob = scope.launch { searchOnline() }
    }

    suspend fun loadDiscoverGroups(source: String): List<ExploreGroup> {
        if (source.startsWith("custom:")) {
            val id = source.removePrefix("custom:")
            if (id.isBlank() || id == "all") return emptyList()
            return bookSourceEnginePool.explore(id)
        }
        val isWikisource = source == ReaderOnlineRepository.SOURCE_WIKISOURCE
        val queries = if (isWikisource) {
            listOf("小说" to "热门小说", "武侠" to "武侠经典", "历史" to "历史演义")
        } else {
            listOf("" to "热门经典", "fiction" to "虚构文学", "adventure" to "冒险经典")
        }
        val language = if (isWikisource) "zh" else "en"
        val results = coroutineScope {
            queries.map { (keyword, title) ->
                async {
                    val loaded = runCatching {
                        onlineRepository.search(keyword, source, language)
                    }.getOrDefault(emptyList())
                    title to loaded
                }
            }.awaitAll()
        }
        if (results.all { it.second.isEmpty() }) {
            error(if (isWikisource) "中文维基文库暂时无法连接，请检查网络后重试" else "Gutendex 书库暂时无法连接，请检查网络后重试")
        }
        return results
            .map { (title, loaded) -> ExploreGroup(title = title, books = loaded) }
            .filter { it.books.isNotEmpty() }
    }

    fun requestDiscover(source: String, force: Boolean = false) {
        if (source.isBlank() || source == "custom:all") {
            discoverLoading = false
            discoverError = null
            return
        }
        if (!force && discoverCache.containsKey(source)) {
            discoverLoading = false
            discoverError = null
            return
        }
        discoverRequestSource = source
        discoverLoading = true
        discoverError = null
        scope.launch {
            try {
                val groups = loadDiscoverGroups(source)
                discoverCache = discoverCache + (source to groups)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (discoverRequestSource == source) {
                    discoverError = failure.message?.take(160)?.ifBlank { "推荐内容加载失败，请稍后重试" }
                        ?: "推荐内容加载失败，请稍后重试"
                }
            } finally {
                if (discoverRequestSource == source) discoverLoading = false
            }
        }
    }

    LaunchedEffect(selectedTab, onlineSource) {
        // 在线页默认展示推荐/榜单；搜索只在用户输入关键词或点搜索时触发。
        if (selectedTab == ReaderHubTab.ONLINE) requestDiscover(onlineSource)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshShelf()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    ReaderHubTheme {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(readerBackgroundColors(isDark)))
        ) {
            Column(Modifier.fillMaxSize()) {
                ReaderHubTopBar(
                    title = when (selectedTab) {
                        ReaderHubTab.SHELF -> "阅读空间"
                        ReaderHubTab.ONLINE -> "小说推荐"
                        ReaderHubTab.LOCAL -> "本地书籍"
                        ReaderHubTab.SOURCES -> "自定义书源"
                        ReaderHubTab.SETTINGS -> "阅读偏好"
                    },
                    subtitle = when (selectedTab) {
                        ReaderHubTab.SHELF -> "把喜欢的故事，留在自己的书架"
                        ReaderHubTab.ONLINE -> "精选推荐 · 实时榜单 · 分类书单"
                        ReaderHubTab.LOCAL -> "TXT、EPUB、CBZ、HTML 与 Markdown"
                        ReaderHubTab.SOURCES -> "导入、检查和管理你自己的小说来源"
                        ReaderHubTab.SETTINGS -> "默认阅读体验与内容来源说明"
                    },
                    onBack = { handleReaderHubBack() },
                )
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (!motionEnabled) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val enterMs = (motion.navEnterMs * 0.52f * motionScale).toInt().coerceIn(120, 380)
                            val exitMs = (motion.navExitMs * 0.55f * motionScale).toInt().coerceIn(90, 300)
                            val tabSlide = when (motion.flavor) {
                                QfMotionFlavor.PAPER -> 7
                                QfMotionFlavor.GLASS -> 6
                                QfMotionFlavor.IOS -> 10
                                QfMotionFlavor.NATIVE -> 12
                            }
                            val tabEnterScale = (1f - (1f - motion.enterScale) * 0.35f).coerceIn(0.982f, 0.998f)
                            (slideInHorizontally(
                                initialOffsetX = { width -> if (targetState.ordinal >= initialState.ordinal) width / tabSlide else -width / tabSlide },
                                animationSpec = tween(enterMs, easing = motion.enterEasing()),
                            ) + fadeIn(tween(enterMs)) + scaleIn(initialScale = tabEnterScale, animationSpec = tween(enterMs, easing = motion.enterEasing()))) togetherWith
                                (slideOutHorizontally(
                                    targetOffsetX = { width -> if (targetState.ordinal >= initialState.ordinal) -width / (tabSlide + 5) else width / (tabSlide + 5) },
                                    animationSpec = tween(exitMs, easing = LinearOutSlowInEasing),
                                ) + fadeOut(tween((motion.navExitMs * 0.5f * motionScale).toInt().coerceAtLeast(80))) + scaleOut(targetScale = 0.996f, animationSpec = tween(exitMs, easing = LinearOutSlowInEasing)))
                        }
                    },
                    label = "readerHubTabTransition",
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { tab ->
                    when (tab) {
                        ReaderHubTab.SHELF -> ShelfPage(
                            books = shelfBooks,
                            onPin = { book -> repository.setPinned(book.id, !book.pinned); refreshShelf() },
                            onSetGroup = { book, group -> repository.setGroup(book.id, group); refreshShelf() },
                            onOpen = { book -> openShelfBookInfo(book) },
                            onContinue = { book -> openShelfBook(book) },
                            onDelete = { book -> repository.remove(book.id); refreshShelf() },
                            onImport = { importLauncher.launch(arrayOf("text/*", "application/epub+zip", "application/vnd.comicbook+zip", "application/x-cbz", "application/octet-stream")) },
                            onOnline = { selectedTabName = ReaderHubTab.ONLINE.name },
                        )
                        ReaderHubTab.ONLINE -> ReaderDiscoverPage(
                            query = onlineQuery,
                            source = onlineSource,
                            customSources = customSources.filter { it.enabled },
                            discoverGroups = discoverCache[onlineSource].orEmpty(),
                            discoverLoading = discoverLoading,
                            discoverError = discoverError,
                            onRefreshDiscover = { requestDiscover(onlineSource, force = true) },
                            onManageSources = { selectedTabName = ReaderHubTab.SOURCES.name },
                            onSourceChanged = { source ->
                                if (source != onlineSource) {
                                    onlineSource = source
                                    onlineSearchJob?.cancel()
                                    onlineSearchRequest++
                                    onlineLoading = false
                                    onlineLoaded = false
                                    onlineBooks = emptyList()
                                    onlineError = null
                                    onlineQuery = ""
                                }
                            },
                            onQueryChanged = { value ->
                                onlineQuery = value
                                if (value.isBlank() && (onlineLoaded || onlineLoading || onlineError != null)) {
                                    onlineSearchJob?.cancel()
                                    onlineSearchRequest++
                                    onlineLoading = false
                                    onlineLoaded = false
                                    onlineBooks = emptyList()
                                    onlineError = null
                                }
                            },
                            books = onlineBooks,
                            loading = onlineLoading,
                            error = onlineError,
                            searchActive = onlineSearchActive,
                            onSearch = { startSearch() },
                            onQuickSearch = { keyword -> startSearch(keyword) },
                            onExitSearch = { exitOnlineSearch() },
                            onOpen = { book -> openOnlineBookInfo(book) },
                            onSave = { book ->
                                val uri = onlineUri(book)
                                repository.upsert(
                                    ShelfBook(
                                        id = onlineShelfId(book), title = book.title, author = book.author,
                                        kind = book.source, uri = uri.toString(), coverUrl = book.coverUrl,
                                    )
                                )
                                refreshShelf()
                            },
                        )
                        ReaderHubTab.LOCAL -> LocalShelfPage(
                            books = shelfBooks.filter { it.kind == ReaderLibraryRepository.KIND_LOCAL },
                            onImport = { importLauncher.launch(arrayOf("text/*", "application/epub+zip", "application/vnd.comicbook+zip", "application/x-cbz", "application/octet-stream")) },
                            onOpen = { book -> openShelfBookInfo(book) },
                            onDelete = { book -> repository.remove(book.id); refreshShelf() },
                        )
                        ReaderHubTab.SOURCES -> BookSourceManagementPage(
                            sources = customSources,
                            message = sourceMessage,
                            cacheStats = sourceCacheStats,
                            onClearCache = {
                                scope.launch {
                                    val removed = withContext(Dispatchers.IO) { bookSourceRepository.clearContentCache() }
                                    sourceCacheStats = withContext(Dispatchers.IO) { bookSourceRepository.contentCacheStats() }
                                    sourceMessage = "已清理 $removed 个章节/目录缓存文件；书架、阅读进度和书签未更改。"
                                }
                            },
                            onDiagnose = { source -> bookSourceRepository.diagnoseSource(source.id) },
                            onDiagnoseOnline = { source -> bookSourceEnginePool.diagnoseOnline(source.id) },
                            onLogin = { source ->
                                loginSource = source
                                val loginUi = runCatching { JSONObject(source.rawJson).opt("loginUi") }.getOrNull()
                                loginInputValues = ReaderSourceLoginParser.parse(loginUi?.toString())
                                    .filter { it.type != ReaderLoginField.Type.BUTTON }
                                    .associate { it.name to it.defaultValue }
                                loginRememberCredentials = false
                                loginStatus = null
                            },
                            onDiscover = { source ->
                                onlineSource = "custom:${source.id}"
                                onlineSearchJob?.cancel()
                                onlineSearchRequest++
                                onlineLoading = false
                                onlineLoaded = false
                                onlineBooks = emptyList()
                                onlineError = null
                                onlineQuery = ""
                                selectedTabName = ReaderHubTab.ONLINE.name
                            },
                            onImportFile = { sourceImportLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                            onPaste = { showPasteSourceDialog = true },
                            onImportUrl = { showUrlSourceDialog = true },
                            onImportCloud = { showCloudSourceDialog = true },
                            onToggle = { source, enabled ->
                                bookSourceRepository.setEnabled(source.id, enabled)
                                if (!enabled && onlineSource == "custom:${source.id}") {
                                    onlineSource = ReaderOnlineRepository.SOURCE_WIKISOURCE
                                    onlineLoaded = false
                                    onlineBooks = emptyList()
                                }
                                refreshSources()
                            },
                            onPriority = { source -> bookSourceRepository.setPriority(source.id); refreshSources() },
                            onRename = { source -> renameSourceId = source.id; renameSourceText = source.name },
                            onEditRules = { source -> editRulesSourceId = source.id; editRulesText = source.rawJson; editRulesError = null; editRulesVisual = true },
                            onDelete = { source ->
                                bookSourceRepository.remove(source.id)
                                if (onlineSource == "custom:${source.id}") {
                                    onlineSource = ReaderOnlineRepository.SOURCE_WIKISOURCE
                                    onlineLoaded = false
                                    onlineBooks = emptyList()
                                }
                                refreshSources()
                            },
                        )
                        ReaderHubTab.SETTINGS -> ReaderHubSettingsPage(context, onOpenLog = { showReaderLog = true })
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                ReaderHubNavBar(
                    selected = selectedTab,
                    onSelect = { selectedTabName = it.name },
                    modifier = Modifier,
                )
            }
        }
        val infoShelf = infoShelfBook
        val infoOnline = infoOnlineBook
        if (infoShelf != null || infoOnline != null) {
            val detail = infoDetail
            val customSourceId = infoOnline?.customSourceId ?: infoShelf?.let { shelfBookToCustomNovel(it)?.customSourceId }
            val customSourceName = customSourceId?.takeIf { it.isNotBlank() }?.let { bookSourceRepository.get(it)?.name } ?: "自定义书源"
            val sourceName = when {
                infoOnline?.source == ReaderOnlineRepository.SOURCE_CUSTOM || !customSourceId.isNullOrBlank() -> customSourceName
                infoOnline?.source == ReaderOnlineRepository.SOURCE_WIKISOURCE || infoShelf?.kind == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "中文维基文库"
                infoOnline?.source == ReaderOnlineRepository.SOURCE_GUTENBERG || infoShelf?.kind == ReaderOnlineRepository.SOURCE_GUTENBERG -> "Project Gutenberg"
                infoShelf?.kind == ReaderLibraryRepository.KIND_LOCAL -> "本地文件"
                infoOnline != null -> infoOnline.source.ifBlank { "在线书库" }
                infoShelf?.kind?.isNotBlank() == true -> infoShelf?.kind.orEmpty()
                else -> "小说阅读"
            }
            val inShelf = infoShelf != null || (infoOnline?.let { novel -> shelfBooks.any { it.id == onlineShelfId(novel) } } == true)
            ReaderBookInfoPage(
                shelfBook = infoShelf,
                onlineBook = infoOnline,
                sourceName = sourceName,
                detail = detail,
                chapters = infoChapters,
                loading = infoLoading,
                error = infoError,
                inShelf = inShelf,
                progress = infoShelf?.progress ?: 0,
                chapterIndex = infoShelf?.chapterIndex ?: 0,
                onBack = ::closeReaderInfo,
                onRead = ::readReaderInfoBook,
                onAddShelf = if (!inShelf && infoOnline != null) ({ addReaderInfoBookToShelf() }) else null,
                onRetry = { infoOnline?.let { loadReaderInfoDetail(it) } },
            )
        }
        if (customReaderBook != null) {
            val activeBook = customReaderBook!!
            CustomSourceReaderOverlay(
                book = activeBook,
                bookInfo = customReaderBookInfo,
                sourceName = bookSourceRepository.get(activeBook.customSourceId.orEmpty())?.name ?: "自定义书源",
                chapters = customReaderChapters,
                resumeChapterIndex = customReaderResumeChapterIndex,
                loadingChapters = customReaderLoadingChapters,
                chaptersError = customReaderChaptersError,
                selectedChapterIndex = customReaderChapterIndex,
                chapterText = customReaderChapterText,
                loadingChapter = customReaderLoadingChapter,
                chapterError = customReaderChapterError,
                preferences = customReaderPreferences,
                onPreferencesChange = { updated ->
                    customReaderPreferences = updated
                    if (customReaderPrefsKey.isNotBlank()) {
                        scope.launch { appContainer.readerPreferences.save(customReaderPrefsKey, updated) }
                    }
                },
                onOpenSettings = { showCustomReaderSettings = true },
                onClose = ::closeCustomReader,
                onOpenChapter = ::openCustomChapter,
                onRetryChapters = { loadCustomBook(activeBook) },
                onPreviousChapter = { if (customReaderChapterIndex > 0) openCustomChapter(customReaderChapterIndex - 1) },
                onNextChapter = { if (customReaderChapterIndex < customReaderChapters.lastIndex) openCustomChapter(customReaderChapterIndex + 1) },
                onShowContents = {
                    customReaderChapterIndex = -1
                    customReaderChapterText = ""
                    customReaderChapterError = null
                },
            )
        }
        if (showCustomReaderSettings) {
            // 面板也要跟着纸面走，否则夜间阅读时弹出一块白色底板。
            ReaderThemeScope(customReaderPreferences.theme) {
                ReaderSettingsSheet(
                    preferences = customReaderPreferences,
                    showAssetFolderOption = false,
                    onDismiss = { showCustomReaderSettings = false },
                    onChooseFont = { showCustomReaderSettings = false },
                    onChanged = { updated ->
                        customReaderPreferences = updated
                        if (customReaderPrefsKey.isNotBlank()) {
                            scope.launch { appContainer.readerPreferences.save(customReaderPrefsKey, updated) }
                        }
                    },
                )
            }
        }
        exploreSourceId?.let { sourceId ->
            val source = bookSourceRepository.get(sourceId)
            if (source != null) {
                ReaderExploreScreen(
                    sourceName = source.name,
                    sourceId = source.id,
                    loadGroups = { id -> bookSourceEnginePool.explore(id) },
                    onClose = { exploreSourceId = null },
                    onOpen = { book -> exploreSourceId = null; openOnlineBookInfo(book) },
                )
            }
        }
        if (showReaderLog) {
            ReaderLogScreen(onClose = { showReaderLog = false })
        }
        if (showCloudSourceDialog) {
            ReaderCloudBookSourceDialog(
                repository = bookSourceRepository,
                onDismiss = { showCloudSourceDialog = false },
                onPreviewReady = { input, preview ->
                    pendingSourceImportText = input
                    pendingSourcePreview = preview
                    showCloudSourceDialog = false
                    showSourcePreviewDialog = true
                },
            )
        }
        if (showPasteSourceDialog) {
            AlertDialog(
                onDismissRequest = { showPasteSourceDialog = false },
                title = { Text("粘贴书源 JSON") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("支持通用/阅读书源 JSON 对象或数组。导入时不校验书源字段和规则可用性；原始规则保存在本机，脚本规则会保留但不会执行。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MochiTextField(value = sourcePasteText, onValueChange = { sourcePasteText = it }, modifier = Modifier.fillMaxWidth().height(220.dp), placeholder = "粘贴 JSON 内容…", singleLine = false, maxLines = 10)
                    }
                },
                confirmButton = {
                    TextButton(enabled = !sourceImportBusy && sourcePasteText.isNotBlank(), onClick = {
                        val pasted = sourcePasteText
                        scope.launch {
                            sourceImportBusy = true
                            try {
                                prepareSourcePreview(pasted)
                            } catch (failure: Exception) {
                                sourceMessage = "读取失败：${failure.message.orEmpty().take(160)}"
                            } finally {
                                sourceImportBusy = false
                            }
                        }
                    }) { Text(if (sourceImportBusy) "读取中…" else "读取并预览") }
                },
                dismissButton = { TextButton(onClick = { showPasteSourceDialog = false }) { Text("取消") } },
            )
        }
        if (showUrlSourceDialog) {
            AlertDialog(
                onDismissRequest = { if (!sourceImportBusy) showUrlSourceDialog = false },
                title = { Text("从 URL 导入书源") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("请输入返回书源 JSON 的公开地址。只读取并解析 JSON 结构，不校验书源规则。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MochiTextField(value = sourceImportUrl, onValueChange = { sourceImportUrl = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = "https://example.com/book-source.json")
                        if (sourceImportBusy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                },
                confirmButton = {
                    TextButton(enabled = !sourceImportBusy && sourceImportUrl.isNotBlank(), onClick = {
                        scope.launch {
                            sourceImportBusy = true
                            try {
                                val input = fetchBookSourceTextFromUrlWithAccel(bookSourceRepository, sourceImportUrl)
                                prepareSourcePreview(input)
                            } catch (cancelled: ReaderBookSourceImportCancelledException) {
                                sourceMessage = "已取消导入书源"
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                sourceMessage = when {
                                    failure.message.orEmpty().contains("HTTP ", true) -> "读取失败（${failure.message}）：该地址可能已失效，或手机网络无法访问该域名，请检查链接后重试。"
                                    failure.message.orEmpty().contains("timed out", true) || failure.message.orEmpty().contains("timeout", true) || failure.message.orEmpty().contains("Connect", true) -> "读取失败（网络超时/无法连接）：该域名在当前网络可能不可达，请改用可访问的镜像地址。"
                                    else -> "读取书源失败：${failure.message.orEmpty().take(160)}"
                                }
                            } finally {
                                sourceImportBusy = false
                            }
                        }
                    }) { Text(if (sourceImportBusy) "读取中…" else "读取并预览") }
                },
                dismissButton = { TextButton(enabled = !sourceImportBusy, onClick = { showUrlSourceDialog = false }) { Text("取消") } },
            )
        }
        if (showSourcePreviewDialog && pendingSourcePreview != null) {
            val preview = pendingSourcePreview!!
            AlertDialog(
                onDismissRequest = { if (!sourceImportBusy) showSourcePreviewDialog = false },
                title = { Text("书源导入预览") },
                text = {
                    Column(Modifier.fillMaxWidth().height(340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("识别 ${preview.inputCount} 个 JSON 对象 · 将导入 ${preview.validSources.size} 个", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (preview.validSources.isNotEmpty()) Text("预计新增 ${preview.newCount} 个，已有来源 ${preview.updateCount} 个", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text("重复书源处理", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(
                                ReaderBookSourceRepository.DuplicateMode.UPDATE to "更新已有",
                                ReaderBookSourceRepository.DuplicateMode.SKIP to "跳过重复",
                                ReaderBookSourceRepository.DuplicateMode.KEEP to "全部保留",
                            ).forEach { (mode, label) ->
                                OutlinedButton(onClick = { duplicateSourceMode = mode.name }) {
                                    Text(if (duplicateSourceMode == mode.name) "✓ $label" else label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        preview.validSources.forEach { item ->
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))) {
                                Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(item.sourceUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (item.group.isNotBlank()) Text("分组：${item.group}", style = MaterialTheme.typography.labelSmall)
                                    Text("规则：${item.features.joinToString("、")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        if (preview.messages.isNotEmpty()) {
                            Text("导入说明", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            preview.messages.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = if (it.contains("错误") || it.contains("缺少") || it.contains("过长") || it.contains("无效")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Text("导入只保存规则数据，不执行书源内的 JavaScript。确认前请核对来源地址及网站条款。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                confirmButton = {
                    TextButton(enabled = !sourceImportBusy && preview.validSources.isNotEmpty(), onClick = {
                        val pending = pendingSourceImportText
                        scope.launch {
                            sourceImportBusy = true
                            try {
                                val mode = runCatching { ReaderBookSourceRepository.DuplicateMode.valueOf(duplicateSourceMode) }
                                    .getOrDefault(ReaderBookSourceRepository.DuplicateMode.UPDATE)
                                val result = withContext(Dispatchers.IO) { bookSourceRepository.importText(pending, mode) }
                                showImportResult(result)
                                showSourcePreviewDialog = false
                                pendingSourceImportText = ""
                                pendingSourcePreview = null
                                sourcePasteText = ""
                            } catch (failure: Exception) {
                                sourceMessage = "导入失败：${failure.message.orEmpty().take(160)}"
                            } finally {
                                sourceImportBusy = false
                            }
                        }
                    }) { Text(if (sourceImportBusy) "正在导入…" else "直接导入 ${preview.validSources.size} 个") }
                },
                dismissButton = { TextButton(enabled = !sourceImportBusy, onClick = { showSourcePreviewDialog = false }) { Text("取消") } },
            )
        }
        if (editRulesSourceId != null) {
            AlertDialog(
                onDismissRequest = { if (!sourceImportBusy) { editRulesSourceId = null; editRulesError = null } },
                title = { Text("编辑书源规则 JSON") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("可视化编辑支持基本信息、搜索、详情、目录、正文、发现与登录规则。未识别字段会保留；高级 JSON 可直接编辑完整书源。bookSourceUrl 保持原地址不变。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editRulesVisual = true }) { Text(if (editRulesVisual) "✓ 可视化编辑" else "可视化编辑") }
                            TextButton(onClick = { editRulesVisual = false }) { Text(if (!editRulesVisual) "✓ 高级 JSON" else "高级 JSON") }
                        }
                        if (editRulesVisual) {
                            ReaderVisualRuleEditor(
                                rawJson = editRulesText,
                                onRawJsonChange = { editRulesText = it; editRulesError = null },
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                            )
                        } else {
                            MochiTextField(value = editRulesText, onValueChange = { editRulesText = it; editRulesError = null }, modifier = Modifier.fillMaxWidth().height(300.dp), placeholder = "JSON 对象", singleLine = false, maxLines = 12)
                        }
                        if (editRulesError != null) Text(editRulesError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    TextButton(enabled = !sourceImportBusy && editRulesText.isNotBlank(), onClick = {
                        val id = editRulesSourceId ?: return@TextButton
                        val text = editRulesText
                        scope.launch {
                            sourceImportBusy = true
                            try {
                                val errors = withContext(Dispatchers.IO) { bookSourceRepository.updateRules(id, text) }
                                if (errors.isEmpty()) {
                                    editRulesSourceId = null
                                    editRulesError = null
                                    refreshSources()
                                } else editRulesError = errors.joinToString("；")
                            } catch (failure: Exception) {
                                editRulesError = "保存失败：${failure.message.orEmpty().take(160)}"
                            } finally {
                                sourceImportBusy = false
                            }
                        }
                    }) { Text(if (sourceImportBusy) "正在保存…" else "直接保存") }
                },
                dismissButton = { TextButton(enabled = !sourceImportBusy, onClick = { editRulesSourceId = null; editRulesError = null }) { Text("取消") } },
            )
        }
        loginSource?.let { source ->
            val loginUiRaw = remember(source.id, source.rawJson) {
                runCatching { JSONObject(source.rawJson).opt("loginUi")?.toString().orEmpty() }.getOrDefault("")
            }
            val loginFields = remember(source.id, loginUiRaw) { ReaderSourceLoginParser.parse(loginUiRaw) }
            AlertDialog(
                onDismissRequest = { if (!loginBusy) loginSource = null },
                title = { Text("书源登录 · ${source.name}") },
                text = {
                    Column(
                        Modifier.fillMaxWidth().height(420.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (loginFields.isEmpty()) {
                            Text("该书源没有提供 loginUi 表单定义。可先在“编辑规则 → 登录”配置登录字段与脚本，再回来登录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        loginFields.forEach { field ->
                            when (field.type) {
                                ReaderLoginField.Type.TEXT, ReaderLoginField.Type.PASSWORD -> MochiTextField(
                                    value = loginInputValues[field.name].orEmpty(),
                                    onValueChange = { loginInputValues = loginInputValues + (field.name to it.take(2048)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = field.label + if (field.required) " *" else "",
                                    singleLine = true,
                                    secure = field.type == ReaderLoginField.Type.PASSWORD,
                                )
                                ReaderLoginField.Type.SELECT -> {
                                    var expanded by remember(source.id, field.name) { mutableStateOf(false) }
                                    Column {
                                        Text(field.label, style = MaterialTheme.typography.labelMedium)
                                        Box {
                                            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                                                Text(loginInputValues[field.name]?.takeIf { it.isNotBlank() } ?: field.placeholder.ifBlank { "请选择" })
                                            }
                                            QfDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                                field.options.forEach { option ->
                                                    QfDropdownMenuItem(text = { Text(option) }, onClick = {
                                                        loginInputValues = loginInputValues + (field.name to option)
                                                        expanded = false
                                                    })
                                                }
                                            }
                                        }
                                    }
                                }
                                ReaderLoginField.Type.TOGGLE -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(field.label, modifier = Modifier.weight(1f))
                                    QfSwitch(
                                        checked = loginInputValues[field.name]?.toBooleanStrictOrNull() ?: field.defaultValue.toBooleanStrictOrNull() ?: false,
                                        onCheckedChange = { loginInputValues = loginInputValues + (field.name to it.toString()) },
                                    )
                                }
                                ReaderLoginField.Type.BUTTON -> TextButton(
                                    enabled = !loginBusy,
                                    onClick = {
                                        scope.launch {
                                            loginBusy = true
                                            loginStatus = null
                                            try {
                                                val result = withContext(Dispatchers.IO) {
                                                    bookSourceEnginePool.login(source.id, loginInputValues, loginRememberCredentials, field.action)
                                                }
                                                loginStatus = result.message + " · Cookie ${result.cookieCount}"
                                            } catch (failure: Exception) {
                                                loginStatus = "登录动作失败：${failure.message.orEmpty().take(180)}"
                                            } finally { loginBusy = false }
                                        }
                                    },
                                ) { Text(field.label) }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = loginRememberCredentials, onCheckedChange = { loginRememberCredentials = it })
                            Column(Modifier.weight(1f)) {
                                Text("在本机记住登录信息", style = MaterialTheme.typography.bodyMedium)
                                Text("仅勾选后使用 Android Keystore AES-GCM 加密保存；不勾选则不保留密码。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        loginStatus?.let { Text(it, color = if (it.startsWith("登录") || it.contains("失败")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !loginBusy, onClick = {
                        val missing = loginFields.firstOrNull { it.required && it.type != ReaderLoginField.Type.BUTTON && loginInputValues[it.name].isNullOrBlank() }
                        if (missing != null) {
                            loginStatus = "请填写：${missing.label}"
                        } else {
                            scope.launch {
                                loginBusy = true
                                loginStatus = null
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        bookSourceEnginePool.login(source.id, loginInputValues, loginRememberCredentials)
                                    }
                                    loginStatus = result.message + " · Cookie ${result.cookieCount}"
                                } catch (failure: Exception) {
                                    loginStatus = "登录失败：${failure.message.orEmpty().take(180)}"
                                } finally { loginBusy = false }
                            }
                        }
                    }) { Text(if (loginBusy) "正在登录…" else "执行登录") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(enabled = !loginBusy, onClick = {
                            bookSourceEnginePool.forgetCredentials(source.id)
                            loginRememberCredentials = false
                            loginStatus = "已清除该书源保存在本机的登录凭据；现有 Cookie 会话不受影响。"
                        }) { Text("清除保存凭据") }
                        TextButton(enabled = !loginBusy, onClick = { loginSource = null }) { Text("关闭") }
                    }
                },
            )
        }

        if (renameSourceId != null) {
            AlertDialog(
                onDismissRequest = { renameSourceId = null },
                title = { Text("修改书源显示名称") },
                text = { MochiTextField(value = renameSourceText, onValueChange = { renameSourceText = it }, modifier = Modifier.fillMaxWidth(), placeholder = "书源名称", singleLine = true) },
                confirmButton = { TextButton(onClick = { bookSourceRepository.updateName(renameSourceId!!, renameSourceText); renameSourceId = null; refreshSources() }) { Text("保存") } },
                dismissButton = { TextButton(onClick = { renameSourceId = null }) { Text("取消") } },
            )
        }
    }
}

@Composable
private fun CustomSourceReaderOverlay(
    book: OnlineNovel,
    bookInfo: ReaderSourceBookInfo?,
    sourceName: String,
    chapters: List<ReaderSourceChapter>,
    resumeChapterIndex: Int,
    loadingChapters: Boolean,
    chaptersError: String?,
    selectedChapterIndex: Int,
    chapterText: String,
    loadingChapter: Boolean,
    chapterError: String?,
    preferences: ReaderPreferences,
    onPreferencesChange: (ReaderPreferences) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    onOpenChapter: (Int) -> Unit,
    onRetryChapters: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onShowContents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isReading = selectedChapterIndex >= 0
    val palette = readerPalette(preferences.theme)
    var chapterQuery by remember(book.id) { mutableStateOf("") }
    val visibleChapters = remember(chapters, chapterQuery) {
        chapters.mapIndexed { index, chapter -> index to chapter }
            .filter { (_, chapter) -> chapterQuery.isBlank() || chapter.title.contains(chapterQuery.trim(), ignoreCase = true) }
    }
    // 阅读浮层内部整体切到纸面配色：目录页、按钮、加载圈都不会再冒出一块浅色。
    ReaderThemeScope(preferences.theme) {
    ReaderSystemBars(palette.background)
    Surface(
        modifier = modifier.fillMaxSize(),
        color = palette.background,
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Surface(
                color = palette.chrome,
                border = BorderStroke(1.dp, palette.foreground.copy(alpha = 0.10f)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = if (isReading) onShowContents else onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isReading) "返回目录" else "关闭阅读器")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (isReading) chapters.getOrNull(selectedChapterIndex)?.title ?: book.title else book.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isReading) "第 ${selectedChapterIndex + 1} / ${chapters.size.coerceAtLeast(1)} 章" else "$sourceName · ${book.author}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.foreground.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isReading) {
                        TextButton(
                            onClick = { onPreferencesChange(preferences.copy(fontSizeSp = (preferences.fontSizeSp - 1f).coerceIn(12f, 32f))) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                        ) { Text("A−") }
                        TextButton(
                            onClick = { onPreferencesChange(preferences.copy(fontSizeSp = (preferences.fontSizeSp + 1f).coerceIn(12f, 32f))) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                        ) { Text("A+") }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.FormatSize, "阅读排版", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            if (isReading) {
                when {
                    loadingChapter -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text("正在加载章节正文…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    chapterError != null -> Column(
                        Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("章节加载失败", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(chapterError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { onOpenChapter(selectedChapterIndex) }, shape = RoundedCornerShape(14.dp)) { Text("重试") }
                    }
                    else -> {
                        // 走 Legado 分页 + 跟手翻页：正文里的 HTML 标签在这里被排版成段落，
                        // 不再原样打印；翻页是左右翻而不是上下滑。
                        OnlineChapterPager(
                            content = chapterText,
                            chapterTitle = chapters.getOrNull(selectedChapterIndex)?.title ?: book.title,
                            chapterIndex = selectedChapterIndex,
                            chapterCount = chapters.size,
                            preferences = preferences,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            onReachEnd = onNextChapter,
                            onReachStart = onPreviousChapter,
                            onToggleChrome = { },
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Box(
                                        Modifier.size(width = 76.dp, height = 100.dp).clip(RoundedCornerShape(14.dp)).background(
                                            Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer))
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                                        val cover = bookInfo?.coverUrl.orEmpty().ifBlank { book.coverUrl }
                                        if (cover.isNotBlank()) AsyncImage(
                                            model = cover,
                                            contentDescription = "《${bookInfo?.title ?: book.title}》封面",
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
                                        )
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(bookInfo?.title?.ifBlank { book.title } ?: book.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        Text(bookInfo?.author?.ifBlank { book.author } ?: book.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (!bookInfo?.kind.isNullOrBlank()) Text(bookInfo?.kind.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        val metadata = listOfNotNull(
                                            bookInfo?.wordCount?.takeIf { it.isNotBlank() },
                                            bookInfo?.latestChapterTitle?.takeIf { it.isNotBlank() }?.let { "最新：$it" },
                                            bookInfo?.updateTime?.takeIf { it.isNotBlank() }?.let { "更新：$it" },
                                        )
                                        if (metadata.isNotEmpty()) Text(metadata.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (!bookInfo?.intro.isNullOrBlank()) {
                                    Text(bookInfo?.intro.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 5, overflow = TextOverflow.Ellipsis)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)) {
                                        Text(sourceName, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                    Text(if (chapters.isEmpty()) "目录读取中" else "${chapters.size} 个章节", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { onOpenChapter(resumeChapterIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))) },
                                    enabled = chapters.isNotEmpty() && !loadingChapters,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(15.dp),
                                ) { Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(7.dp)); Text(if (resumeChapterIndex > 0) "继续阅读" else "开始阅读") }
                            }
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("章节目录", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    if (chapterQuery.isBlank()) "共 ${chapters.size} 章 · 点击章节开始阅读"
                                    else "找到 ${visibleChapters.size} 章 · 正文按章节缓存",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (loadingChapters) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            else TextButton(onClick = onRetryChapters) { Text("刷新") }
                        }
                    }
                    if (chapters.isNotEmpty()) item {
                        MochiTextField(
                            value = chapterQuery,
                            onValueChange = { chapterQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "搜索章节名称",
                            singleLine = true,
                            leading = { Icon(Icons.Default.Search, contentDescription = null) },
                        )
                    }
                    if (chaptersError != null) item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("目录暂时无法加载", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(chaptersError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = onRetryChapters, shape = RoundedCornerShape(12.dp)) { Text("重试加载目录") }
                            }
                        }
                    }
                    items(visibleChapters, key = { it.first }) { indexedChapter ->
                        val index = indexedChapter.first
                        val chapter = indexedChapter.second
                        val isResumeChapter = index == resumeChapterIndex
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenChapter(index) },
                            shape = RoundedCornerShape(17.dp),
                            color = if (isResumeChapter) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, if (isResumeChapter) MaterialTheme.colorScheme.primary.copy(alpha = 0.38f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(30.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(chapter.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = if (isResumeChapter) FontWeight.SemiBold else FontWeight.Normal)
                                    if (isResumeChapter) Text("上次阅读位置", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Icon(Icons.Default.PlayArrow, contentDescription = "阅读本章", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                    if (chapterQuery.isNotBlank() && visibleChapters.isEmpty()) {
                        item { EmptyReaderPanel("没有匹配章节", "试试更短的关键词，或清空搜索条件。", Icons.Default.Search) }
                    } else if (!loadingChapters && chapters.isEmpty() && chaptersError == null) {
                        item { EmptyReaderPanel("没有章节", "该来源可能提供整本正文而不是章节目录。请检查书源的目录与正文规则。", Icons.Default.MenuBook) }
                    }
                }
            }
        }
    }
    }
}

private fun onlineShelfId(book: OnlineNovel): String = if (book.source == ReaderOnlineRepository.SOURCE_CUSTOM) {
    "custom:${book.customSourceId.orEmpty()}:${book.bookUrl ?: book.textUrl}"
} else "${book.source}:${book.id}"

private fun onlineUri(book: OnlineNovel): Uri {
    val builder = Uri.Builder().scheme("qfbook").authority(book.source).appendPath(book.id.toString())
        .appendQueryParameter("title", book.title)
        .appendQueryParameter("author", book.author)
        .appendQueryParameter("sourceUrl", book.webUrl)
    if (book.source == ReaderOnlineRepository.SOURCE_CUSTOM) {
        builder.appendQueryParameter("sourceId", book.customSourceId.orEmpty())
            .appendQueryParameter("bookUrl", book.bookUrl ?: book.textUrl)
    }
    return builder.build()
}

private fun shelfBookToCustomNovel(book: ShelfBook): OnlineNovel? {
    val uri = book.uri?.let(Uri::parse) ?: return null
    val sourceId = uri.getQueryParameter("sourceId")
    val bookUrl = uri.getQueryParameter("bookUrl")
    if (uri.scheme != "qfbook" || sourceId.isNullOrBlank() || bookUrl.isNullOrBlank()) return null
    return OnlineNovel(
        id = uri.lastPathSegment?.toIntOrNull() ?: 0,
        title = uri.getQueryParameter("title") ?: book.title,
        author = uri.getQueryParameter("author") ?: book.author,
        textUrl = bookUrl,
        language = "zh",
        downloads = 0,
        source = ReaderOnlineRepository.SOURCE_CUSTOM,
        webUrl = uri.getQueryParameter("sourceUrl").orEmpty(),
        customSourceId = sourceId,
        bookUrl = bookUrl,
        coverUrl = book.coverUrl,
    )
}

internal fun readerBackgroundColors(isDark: Boolean): List<Color> = if (isDark) {
    listOf(Color(0xFF191713), Color(0xFF211D17), Color(0xFF15130F))
} else {
    listOf(Color(0xFFF8F3E8), Color(0xFFF1E8D8), Color(0xFFFBF8F1))
}

internal fun readerColorScheme(isDark: Boolean) = if (isDark) {
    darkColorScheme(
        primary = Color(0xFFD6A76D), onPrimary = Color(0xFF2A1C0E),
        primaryContainer = Color(0xFF4B3824), onPrimaryContainer = Color(0xFFF8E9D0),
        inversePrimary = Color(0xFFD6A76D),
        secondary = Color(0xFFB8C49A), onSecondary = Color(0xFF202916),
        secondaryContainer = Color(0xFF2E3527), onSecondaryContainer = Color(0xFFD8E2C4),
        tertiary = Color(0xFFE6B79E), onTertiary = Color(0xFF3E1B13),
        tertiaryContainer = Color(0xFF5A2C20), onTertiaryContainer = Color(0xFFFFDCCF),
        background = Color(0xFF191713), onBackground = Color(0xFFF3EBDD),
        surface = Color(0xFF24211B), onSurface = Color(0xFFF3EBDD),
        surfaceVariant = Color(0xFF383127), onSurfaceVariant = Color(0xFFC9BDAA),
        surfaceTint = Color(0xFFD6A76D), surfaceBright = Color(0xFF332E25), surfaceDim = Color(0xFF12100D),
        surfaceContainerLowest = Color(0xFF0F0D0A), surfaceContainerLow = Color(0xFF1D1A15),
        surfaceContainer = Color(0xFF24211B), surfaceContainerHigh = Color(0xFF2E2921),
        surfaceContainerHighest = Color(0xFF383127),
        inverseSurface = Color(0xFFF3EBDD), inverseOnSurface = Color(0xFF2A251E),
        outline = Color(0xFF9C8B75), outlineVariant = Color(0xFF665947),
        error = Color(0xFFE7A09A), onError = Color(0xFF2A0F0C),
        errorContainer = Color(0xFF5A211B), onErrorContainer = Color(0xFFFFDAD6),
        scrim = Color.Black,
    )
} else {
    lightColorScheme(
        primary = Color(0xFF80552B), onPrimary = Color.White,
        primaryContainer = Color(0xFFF0DDC1), onPrimaryContainer = Color(0xFF2D1D0C),
        inversePrimary = Color(0xFF80552B),
        secondary = Color(0xFF64704B), onSecondary = Color.White,
        secondaryContainer = Color(0xFFE2E8D5), onSecondaryContainer = Color(0xFF2C3620),
        tertiary = Color(0xFF9A5C2E), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF4DEC6), onTertiaryContainer = Color(0xFF43240F),
        background = Color(0xFFF8F3E8), onBackground = Color(0xFF29241D),
        surface = Color(0xFFFFFCF5), onSurface = Color(0xFF29241D),
        surfaceVariant = Color(0xFFEAE0D0), onSurfaceVariant = Color(0xFF6D6254),
        surfaceTint = Color(0xFF80552B), surfaceBright = Color(0xFFFEFBF5), surfaceDim = Color(0xFFE8DDCA),
        surfaceContainerLowest = Color(0xFFFFFEFA), surfaceContainerLow = Color(0xFFFCF7EC),
        surfaceContainer = Color(0xFFFFFCF5), surfaceContainerHigh = Color(0xFFF0E6D4),
        surfaceContainerHighest = Color(0xFFE7D9C3),
        inverseSurface = Color(0xFF2E2A22), inverseOnSurface = Color(0xFFF8F3E8),
        outline = Color(0xFF8F7A63), outlineVariant = Color(0xFFD0C1AB),
        error = Color(0xFFA63B32), onError = Color.White,
        errorContainer = Color(0xFFF8D7D2), onErrorContainer = Color(0xFF3A0A06),
        scrim = Color.Black,
    )
}

/** 阅读空间统一主题作用域：暖纸配色 + 纸卷圆角尺度 + 字阶 + Qf 风格令牌。 */
@Composable
internal fun ReaderHubTheme(content: @Composable () -> Unit) {
    val isDark = LocalThemeDark.current
    val style = ThemeStyle.VOYAGE
    val scale = remember {
        QfShapeScale(extraSmall = 14.dp, small = 18.dp, medium = 24.dp, large = 28.dp, extraLarge = 34.dp)
    }
    val shapes = remember { qfShapesForStyle(style, scale) }
    val fontChoice = LocalThemeFontFamilyChoice.current
    val typography = remember(fontChoice) { qfThemeTypography(style, fontChoice) }
    CompositionLocalProvider(
        LocalThemeStyle provides style,
        LocalQfShapeScale provides scale,
        LocalQfPopupCorner provides 24.dp,
    ) {
        MaterialTheme(
            colorScheme = readerColorScheme(isDark),
            shapes = shapes,
            typography = typography,
        ) {
            MochiMaterialTheme(useMochiControls = true) { content() }
        }
    }
}

@Composable
internal fun ReaderHubTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(44.dp),
                shadowElevation = 1.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回小说阅读", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("QINGFENG · READ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.AutoStories, contentDescription = "阅读空间", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)))
    }
}

@Composable
private fun ShelfPage(
    books: List<ShelfBook>,
    onOpen: (ShelfBook) -> Unit,
    onContinue: (ShelfBook) -> Unit,
    onDelete: (ShelfBook) -> Unit,
    onImport: () -> Unit,
    onOnline: () -> Unit,
    onPin: (ShelfBook) -> Unit,
    onSetGroup: (ShelfBook, String) -> Unit,
) {
    val motion = qfMotionLanguage()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("全部") }
    var sort by rememberSaveable { mutableStateOf("最近阅读") }
    var gridMode by rememberSaveable { mutableStateOf(true) }
    var editingGroupBook by remember { mutableStateOf<ShelfBook?>(null) }
    var groupEditorText by rememberSaveable { mutableStateOf("") }
    val groups = remember(books) { books.map { it.groupName.trim() }.filter { it.isNotBlank() }.distinct().sorted() }
    val filteredBooks = remember(books, query, filter, sort) {
        val candidates = books.filter { book ->
            val needle = query.trim()
            val matchesQuery = needle.isBlank() || book.title.contains(needle, ignoreCase = true) || book.author.contains(needle, ignoreCase = true)
            val matchesFilter = when (filter) {
                "本地" -> book.kind == ReaderLibraryRepository.KIND_LOCAL
                "在线" -> book.kind != ReaderLibraryRepository.KIND_LOCAL
                "已读" -> book.progress >= 100
                "未读" -> book.progress == 0
                else -> if (filter.startsWith("分组：")) book.groupName == filter.removePrefix("分组：") else true
            }
            matchesQuery && matchesFilter
        }
        candidates.sortedWith(Comparator { a, b ->
            val pinnedOrder = b.pinned.compareTo(a.pinned)
            if (pinnedOrder != 0) pinnedOrder else when (sort) {
                "书名" -> a.title.compareTo(b.title, ignoreCase = true)
                "进度" -> b.progress.compareTo(a.progress)
                "加入时间" -> b.addedAt.compareTo(a.addedAt)
                else -> b.updatedAt.compareTo(a.updatedAt)
            }
        })
    }
    val continueBook = books.filter { it.progress in 1..99 }.maxByOrNull { it.updatedAt }
        ?: books.filter { it.progress > 0 }.maxByOrNull { it.updatedAt }
        ?: books.maxByOrNull { it.updatedAt }
    val dark = LocalThemeDark.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var todayReadingSeconds by remember { mutableIntStateOf(ReaderReadingStatsStore.todaySeconds(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                todayReadingSeconds = ReaderReadingStatsStore.todaySeconds(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shelfListState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = shelfListState,
            modifier = Modifier.fillMaxSize().qfScrollProgressLine(shelfListState).padding(horizontal = 16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = if (dark) Color(0xFF2A241D) else Color(0xFFFFFCF5),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    shadowElevation = 2.dp,
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier.align(Alignment.TopEnd).size(154.dp)
                                .clip(RoundedCornerShape(bottomStart = 90.dp, topEnd = 30.dp))
                                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f), MaterialTheme.colorScheme.tertiary.copy(alpha = 0.04f))))
                        )
                        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(Icons.Default.AutoStories, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                Text("YOUR READING SPACE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("把故事，留在自己的书架。", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${books.size} 本藏书 · 本地优先 · 阅读进度自动保存", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                QfMagneticButton(
                                    onClick = { if (continueBook != null) onContinue(continueBook) else onImport() },
                                    height = 44.dp,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    shape = RoundedCornerShape(15.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    glowColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.34f),
                                    focusColor = MaterialTheme.colorScheme.tertiary,
                                ) {
                                    Icon(if (continueBook != null) Icons.Default.PlayArrow else Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (continueBook != null) "继续阅读" else "导入第一本")
                                }
                                Surface(
                                    onClick = onOnline,
                                    shape = RoundedCornerShape(15.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                ) {
                                    Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Search, null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(5.dp))
                                        Text("发现新书", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            if (continueBook != null && continueBook.progress > 0) {
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                        Box(Modifier.fillMaxWidth((continueBook.progress.coerceIn(0, 100)) / 100f).height(4.dp).background(MaterialTheme.colorScheme.primary))
                                    }
                                    Text("${continueBook.progress}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("上次阅读 · ${continueBook.title}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            item {
                ReadingPulseStrip(books = books, todayReadingSeconds = todayReadingSeconds)
            }
            item {
                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "搜索书名或作者",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, contentDescription = null) },
                )
            }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    (listOf("全部", "本地", "在线", "已读", "未读") + groups.map { "分组：$it" }).forEach { option ->
                        val selected = filter == option
                        Surface(
                            onClick = { filter = option },
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        ) {
                            Text(option, modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp), style = MaterialTheme.typography.labelLarge, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                        }
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${filteredBooks.size} 本",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        listOf("最近阅读", "书名", "进度", "加入时间").forEach { option ->
                            TextButton(
                                onClick = { sort = option },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sort == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (sort == option) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                )
                            }
                        }
                        QfViewFlipButton(
                            gridMode = gridMode,
                            onToggle = { gridMode = !gridMode },
                            radius = 8.dp,
                            durationMs = 320,
                        )
                    }
                }
            }
            if (filteredBooks.isEmpty()) {
                item {
                    EmptyReaderPanel(
                        title = if (books.isEmpty()) "书架还空着" else "没有找到这本书",
                        detail = if (books.isEmpty()) "导入自己的 TXT / EPUB / CBZ，或从公共领域书库挑选作品。" else "试试更短的书名，或切换分类、分组与排序。",
                        icon = if (books.isEmpty()) Icons.Default.LibraryBooks else Icons.Default.Search,
                    )
                }
                if (books.isEmpty()) item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp)) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("导入本地书") }
                        OutlinedButton(onClick = onOnline, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp)) { Icon(Icons.Default.CloudDownload, null); Spacer(Modifier.width(6.dp)); Text("在线书库") }
                    }
                }
            } else {
                items(filteredBooks.chunked(if (gridMode) 2 else 1), key = { row -> row.joinToString("|") { it.id } }) { rowBooks ->
                    Row(
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(motion.itemEnterMs, easing = motion.enterEasing()),
                            fadeOutSpec = tween((motion.itemEnterMs * motion.exitRatio).toInt().coerceAtLeast(70)),
                            placementSpec = spring(dampingRatio = motion.springDamping, stiffness = motion.springStiffness),
                        ),
                        horizontalArrangement = Arrangement.spacedBy(if (gridMode) 10.dp else 0.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        rowBooks.forEach { book ->
                            if (gridMode) {
                                GridShelfBookCard(
                                    book = book,
                                    modifier = Modifier.weight(1f),
                                    onOpen = { onOpen(book) },
                                    onPin = { onPin(book) },
                                    onGroup = { editingGroupBook = book; groupEditorText = book.groupName },
                                    onDelete = { onDelete(book) },
                                )
                            } else {
                                ShelfBookCard(
                                    book = book,
                                    onOpen = { onOpen(book) },
                                    onDelete = { onDelete(book) },
                                    onPin = { onPin(book) },
                                    onGroup = { editingGroupBook = book; groupEditorText = book.groupName },
                                )
                            }
                        }
                        if (gridMode && rowBooks.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item { Text("在线内容仅展示公共领域目录或你主动导入的来源；请在原站确认许可并遵守当地法律。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) }
        }

        if (editingGroupBook != null) {
            AlertDialog(
                onDismissRequest = { editingGroupBook = null },
                title = { Text("设置书架分组") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("分组可用来整理自己的书单，例如“正在读”“稍后看”或“经典”。留空会移除分组。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MochiTextField(value = groupEditorText, onValueChange = { groupEditorText = it.take(64) }, modifier = Modifier.fillMaxWidth(), placeholder = "分组名称", singleLine = true)
                        if (groups.isNotEmpty()) {
                            Text("已有分组", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                groups.forEach { name ->
                                    TextButton(onClick = { groupEditorText = name }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 1.dp)) { Text(name, maxLines = 1) }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        editingGroupBook?.let { onSetGroup(it, groupEditorText.trim()) }
                        editingGroupBook = null
                    }) { Text("保存分组") }
                },
                dismissButton = { TextButton(onClick = { editingGroupBook = null }) { Text("取消") } },
            )
        }
    }
}

private val READER_COVER_PALETTES = listOf(
    listOf(Color(0xFF745044), Color(0xFF30211E)),
    listOf(Color(0xFF5B618C), Color(0xFF272B4B)),
    listOf(Color(0xFF4F7365), Color(0xFF1D352D)),
    listOf(Color(0xFF8A6540), Color(0xFF3B2A1D)),
    listOf(Color(0xFF6F527C), Color(0xFF302339)),
    listOf(Color(0xFF416A83), Color(0xFF1D3244)),
)

/** Decorative, deterministic covers for imported/local titles that do not provide artwork. */
@Composable
private fun ReadingPulseStrip(books: List<ShelfBook>, todayReadingSeconds: Int) {
    val context = LocalContext.current
    var goalMinutes by remember { mutableIntStateOf(ReaderReadingStatsStore.goalMinutes(context)) }
    val goalSeconds = goalMinutes * 60
    val progress = (todayReadingSeconds.toFloat() / goalSeconds.toFloat()).coerceIn(0f, 1f)
    val motionEnabled = LocalMotionEnabled.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(if (motionEnabled) 520 else 0),
        label = "readingPulseProgress",
    )
    val todayMinutes = todayReadingSeconds / 60
    val finished = books.count { it.progress >= 100 }
    val inProgress = books.count { it.progress in 1..99 }
    // R62：7 日阅读柱图 + 连续阅读天数 + 累计阅读（数据来自本地按日历史，无网络请求）。
    val history = remember(todayReadingSeconds, context) { ReaderReadingStatsStore.history(context) }
    val week = remember(history) {
        ReaderReadingStatsStore.dailySeries(history, java.time.LocalDate.now(), 7)
    }
    val streakDays = remember(history) {
        ReaderReadingStatsStore.streakDays(history, java.time.LocalDate.now())
    }
    val longestStreak = remember(history) {
        ReaderReadingStatsStore.longestStreak(history)
    }
    val totalMinutes = remember(history) {
        ReaderReadingStatsStore.totalSeconds(history) / 60
    }
    var showHeatmap by remember { mutableStateOf(false) }
    val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    // R77 / 开源清单 #43：7 日阅读趋势改用 Vico 3.2.3 折线图。
    val vicoModelProducer = remember { CartesianChartModelProducer() }
    val chartColor = MaterialTheme.colorScheme.primary
    val chartLine = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(chartColor)),
        areaFill = LineCartesianLayer.AreaFill.single(Fill(chartColor.copy(alpha = 0.14f))),
    )
    val chartLayer = rememberLineCartesianLayer(
        lineProvider = LineCartesianLayer.LineProvider.series(listOf(chartLine)),
    )
    val readChart = rememberCartesianChart(
        chartLayer,
        startAxis = VerticalAxis.rememberStart(
            valueFormatter = CartesianValueFormatter.decimal(0, suffix = " 分"),
        ),
        bottomAxis = HorizontalAxis.rememberBottom(
            valueFormatter = CartesianValueFormatter { _, value, _ ->
                weekdayLabels[value.toInt().coerceIn(0, weekdayLabels.lastIndex)]
            },
        ),
    )
    LaunchedEffect(week) {
        runCatching {
            vicoModelProducer.runTransaction {
                lineModel { series(week.map { (it.seconds / 60.0).coerceAtLeast(0.0) as Number }) }
            }
        }
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("今日阅读", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "$todayMinutes",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(" 分钟", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                    }
                }
                Surface(
                    onClick = {
                        val nextGoal = when (goalMinutes) { 15 -> 30; 30 -> 45; 45 -> 60; 60 -> 90; else -> 15 }
                        goalMinutes = nextGoal
                        ReaderReadingStatsStore.setGoalMinutes(context, nextGoal)
                    },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (progress >= 1f) "今日目标已完成" else "目标 ${goalMinutes} 分钟 · ${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(Icons.Default.ArrowDropDown, "调整阅读目标", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                gapSize = (-1).dp,
                drawStopIndicator = {},
            )
            // 7 日阅读趋势（参考 Legado / Readest 的阅读统计卡片思路，clean-room 自研实现）
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "7 日阅读",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "连续 $streakDays 天 · 最长 $longestStreak 天 · 累计 $totalMinutes 分钟",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val vicoTheme = VicoTheme(
                    candlestickCartesianLayerColors = VicoTheme.CandlestickCartesianLayerColors(
                        bullish = chartColor,
                        neutral = MaterialTheme.colorScheme.outline,
                        bearish = MaterialTheme.colorScheme.error,
                    ),
                    columnCartesianLayerColors = listOf(chartColor),
                    lineCartesianLayerColors = listOf(chartColor),
                    lineColor = MaterialTheme.colorScheme.outlineVariant,
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProvideVicoTheme(vicoTheme) {
                    CartesianChartHost(
                        chart = readChart,
                        modelProducer = vicoModelProducer,
                        modifier = Modifier.fillMaxWidth().height(128.dp),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "本地按日统计 · 最多保留 120 天",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { showHeatmap = true }) {
                    Text("阅读热力图", style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ReadingPulseMetric("藏书", "${books.size}", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)))
                ReadingPulseMetric("进行中", "$inProgress", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)))
                ReadingPulseMetric("已读完", "$finished", Modifier.weight(1f))
            }
        }
    }
    if (showHeatmap) {
        ReadingHeatmapDialog(
            history = history,
            goalSeconds = goalSeconds,
            streakDays = streakDays,
            onDismiss = { showHeatmap = false },
        )
    }
}

/**
 * R63：30 天阅读热力图（按周一至周日对齐的日历格）。
 * 只读本地阅读统计，不发起网络请求；颜色深浅按当天阅读秒数相对目标/区间最大值分 4 档。
 */
@Composable
private fun ReadingHeatmapDialog(
    history: Map<String, Int>,
    goalSeconds: Int,
    streakDays: Int,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val today = java.time.LocalDate.now()
    var rangeDays by remember { mutableIntStateOf(30) }
    var selectedDate by remember { mutableStateOf(today) }
    val longestStreak = remember(history) { ReaderReadingStatsStore.longestStreak(history) }
    val days = remember(history, rangeDays) { ReaderReadingStatsStore.dailySeries(history, today, rangeDays) }
    val activeDays = days.count { it.seconds > 0 }
    val totalSeconds = days.sumOf { it.seconds }
    val maxSeconds = days.maxOfOrNull { it.seconds } ?: 0
    val leadingBlanks = (days.firstOrNull()?.date?.dayOfWeek?.value ?: 1) - 1
    val cells: List<ReaderReadingStatsStore.DailyReading?> = remember(days) {
        buildList<ReaderReadingStatsStore.DailyReading?> {
            repeat(leadingBlanks) { add(null) }
            addAll(days)
            while (size % 7 != 0) add(null)
        }
    }
    val heatMax = maxOf(goalSeconds, maxSeconds, 60)
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val primary = MaterialTheme.colorScheme.primary
    val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val weekdayLong = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val selectedDay = days.firstOrNull { it.date == selectedDate } ?: days.last()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        dismissButton = {
            TextButton(onClick = {
                val activeDaysText = "$activeDays"
                val averageMinutes = if (activeDays > 0) totalSeconds / activeDays / 60 else 0
                val summary = buildString {
                    appendLine("清风工具箱 · 阅读统计")
                    appendLine("今天：${today.monthValue} 月 ${today.dayOfMonth} 日，连续 $streakDays 天，最长 $longestStreak 天")
                    appendLine("今日目标：${goalSeconds / 60} 分钟")
                    appendLine("近 $rangeDays 天：累计 ${totalSeconds / 60} 分钟，有阅读 $activeDaysText 天，日均 $averageMinutes 分钟，单日最高 ${maxSeconds / 60} 分钟")
                    append("点选详情：${selectedDay.date.monthValue} 月 ${selectedDay.date.dayOfMonth} 日，阅读 ${selectedDay.seconds / 60} 分钟")
                }
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(summary))
                android.widget.Toast.makeText(context, "阅读统计摘要已复制", android.widget.Toast.LENGTH_SHORT).show()
            }) { Text("复制统计") }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("阅读热力图", fontWeight = FontWeight.Bold)
                Text(
                    "今天 ${today.monthValue} 月 ${today.dayOfMonth} 日 · 连续 $streakDays 天 · 最长 $longestStreak 天",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiChip(label = "30 天", selected = rangeDays == 30, onClick = { rangeDays = 30; selectedDate = today })
                    MochiChip(label = "90 天", selected = rangeDays == 90, onClick = { rangeDays = 90; selectedDate = today })
                    Spacer(Modifier.weight(1f))
                    Text(
                        "有阅读 $activeDays 天",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekdayLabels.forEach { label ->
                        Text(
                            label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 224.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    cells.chunked(7).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { day ->
                                val shape = RoundedCornerShape(7.dp)
                                val cellColor = if (day == null || day.seconds <= 0) {
                                    emptyColor
                                } else {
                                    val fraction = (day.seconds.toFloat() / heatMax.toFloat()).coerceIn(0f, 1f)
                                    val alpha = when {
                                        fraction < 0.25f -> 0.28f
                                        fraction < 0.50f -> 0.48f
                                        fraction < 0.75f -> 0.70f
                                        else -> 1f
                                    }
                                    primary.copy(alpha = alpha)
                                }
                                val isToday = day?.date == today
                                val isSelected = day != null && day.date == selectedDay.date
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .clip(shape)
                                        .background(cellColor)
                                        .then(
                                            when {
                                                isSelected -> Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, shape)
                                                isToday -> Modifier.border(1.5.dp, primary, shape)
                                                else -> Modifier
                                            }
                                        )
                                        .clickable(enabled = day != null) {
                                            day?.let { selectedDate = it.date }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isToday) {
                                        Text(
                                            "今",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            color = if ((day?.seconds ?: 0) > 0) MaterialTheme.colorScheme.onPrimary else primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                val detailSeconds = selectedDay.seconds
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${selectedDay.date.monthValue} 月 ${selectedDay.date.dayOfMonth} 日 · ${weekdayLong[selectedDay.date.dayOfWeek.value - 1]}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (selectedDay.date == today) {
                                Text("今天", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text(
                            if (detailSeconds <= 0) {
                                "当天没有阅读记录"
                            } else {
                                val extraSeconds = detailSeconds % 60
                                val minutesText = "${detailSeconds / 60} 分钟" + if (extraSeconds > 0) " $extraSeconds 秒" else ""
                                val percent = (detailSeconds * 100 / goalSeconds.coerceAtLeast(1)).coerceAtMost(999)
                                "阅读 $minutesText · 完成当日目标 $percent%"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (detailSeconds > 0) {
                            Text(
                                if (detailSeconds >= goalSeconds) "已达成 ${goalSeconds / 60} 分钟阅读目标"
                                else "距 ${goalSeconds / 60} 分钟目标还差 ${((goalSeconds - detailSeconds + 59) / 60).coerceAtLeast(1)} 分钟",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("少", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    listOf(emptyColor, primary.copy(alpha = 0.28f), primary.copy(alpha = 0.48f), primary.copy(alpha = 0.70f), primary).forEach { color ->
                        Box(Modifier.padding(horizontal = 2.dp).size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("多", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "点色块查看当天",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ReadingPulseMetric("$rangeDays 天累计", "${totalSeconds / 60} 分钟", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)))
                    ReadingPulseMetric("有记录日均", "${if (activeDays > 0) totalSeconds / activeDays / 60 else 0} 分钟", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)))
                    ReadingPulseMetric("单日最高", "${maxSeconds / 60} 分钟", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)))
                    ReadingPulseMetric("最长连续", "$longestStreak 天", Modifier.weight(1f))
                }
            }
        }
    )
}

@Composable
private fun ReadingPulseMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReaderBookCover(
    book: ShelfBook,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val paletteIndex = Math.floorMod((book.title + book.author + book.kind).hashCode(), READER_COVER_PALETTES.size)
    val palette = READER_COVER_PALETTES[paletteIndex]
    val shape = RoundedCornerShape(if (compact) 15.dp else 0.dp)
    Box(
        modifier = modifier.clip(shape).background(Brush.linearGradient(palette)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.align(Alignment.CenterStart).fillMaxHeight().width(if (compact) 3.dp else 4.dp)
                .background(Color.White.copy(alpha = 0.38f)),
        )
        Box(
            Modifier.align(Alignment.TopEnd).padding(if (compact) 6.dp else 10.dp)
                .size(if (compact) 20.dp else 34.dp)
                .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
        )
        Text(
            text = book.title.trim().take(1).ifBlank { "阅" },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = if (compact) 5.dp else 12.dp, bottom = if (compact) 1.dp else 5.dp),
            color = Color.White.copy(alpha = 0.16f),
            fontSize = if (compact) 35.sp else 76.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Icon(
            imageVector = if (book.kind == ReaderLibraryRepository.KIND_LOCAL) Icons.Default.FolderOpen else Icons.Default.MenuBook,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.94f),
            modifier = Modifier.size(if (compact) 24.dp else 43.dp),
        )
        if (!compact) {
            Box(
                modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 11.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.22f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (book.kind == ReaderLibraryRepository.KIND_LOCAL) "本地藏书" else "阅读书目",
                    color = Color.White.copy(alpha = 0.96f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        if (book.coverUrl.isNotBlank()) {
            AsyncImage(
                model = book.coverUrl,
                contentDescription = "《${book.title}》封面",
                modifier = Modifier.fillMaxSize().clip(shape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun ShelfBookCard(
    book: ShelfBook,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit = {},
    onGroup: () -> Unit = {},
    showCollectionActions: Boolean = true,
) {
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReaderBookCover(book = book, modifier = Modifier.size(width = 54.dp, height = 70.dp), compact = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    book.title.ifBlank { "未命名书籍" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    book.author.ifBlank { "未知作者" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.groupName.isNotBlank() || book.pinned) {
                    Text(
                        buildString { if (book.pinned) append("置顶  "); if (book.groupName.isNotBlank()) append("· ${book.groupName}") },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val progressFraction = book.progress.coerceIn(0, 100) / 100f
                    val animatedProgressFraction by animateFloatAsState(
                        targetValue = progressFraction,
                        animationSpec = tween(durationMillis = if (motionEnabled) (260 * motionScale).toInt().coerceAtLeast(1) else 0),
                        label = "reader_shelf_progress",
                    )
                    Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(animatedProgressFraction).height(4.dp).background(MaterialTheme.colorScheme.primary))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${book.progress.coerceIn(0, 100)}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(2.dp))
            ShelfBookActions(book, onPin, onGroup, onDelete, showCollectionActions)
        }
    }
}

@Composable
private fun GridShelfBookCard(
    book: ShelfBook,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onPin: () -> Unit,
    onGroup: () -> Unit,
    onDelete: () -> Unit,
) {
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    val coverInteraction = remember(book.id) { MutableInteractionSource() }
    val coverPressed by coverInteraction.collectIsPressedAsState()
    val coverScale by animateFloatAsState(
        targetValue = if (motionEnabled && coverPressed) 0.975f else 1f,
        animationSpec = tween(durationMillis = if (motionEnabled) (150 * motionScale).toInt().coerceAtLeast(1) else 0),
        label = "reader_cover_press_scale",
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(23.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)),
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier.fillMaxWidth().height(156.dp)
                    .graphicsLayer { scaleX = coverScale; scaleY = coverScale }
                    .clip(RoundedCornerShape(topStart = 23.dp, topEnd = 23.dp))
                    .clickable(interactionSource = coverInteraction, indication = null, onClick = onOpen),
            ) {
                ReaderBookCover(book = book, modifier = Modifier.fillMaxSize(), compact = false)
                if (book.pinned) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(9.dp).clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.94f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("置顶", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 11.dp, end = 11.dp, top = 10.dp, bottom = 5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    book.title.ifBlank { "未命名书籍" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    book.author.ifBlank { "未知作者" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.groupName.isNotBlank()) {
                    Text(book.groupName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Spacer(Modifier.height(14.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val progressFraction = book.progress.coerceIn(0, 100) / 100f
                    val animatedProgressFraction by animateFloatAsState(
                        targetValue = progressFraction,
                        animationSpec = tween(durationMillis = if (motionEnabled) (260 * motionScale).toInt().coerceAtLeast(1) else 0),
                        label = "reader_grid_progress",
                    )
                    Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(animatedProgressFraction).height(4.dp).background(MaterialTheme.colorScheme.primary))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text("${book.progress.coerceIn(0, 100)}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                ShelfBookActions(book, onPin, onGroup, onDelete, true)
            }
        }
    }
}

@Composable
private fun ShelfBookActions(
    book: ShelfBook,
    onPin: () -> Unit,
    onGroup: () -> Unit,
    onDelete: () -> Unit,
    showCollectionActions: Boolean,
) {
    var expanded by remember(book.id) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "${book.title}操作", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QfDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (showCollectionActions) {
                QfDropdownMenuItem(
                    text = { Text(if (book.pinned) "取消置顶" else "置顶到书架") },
                    onClick = { expanded = false; onPin() },
                    leadingIcon = { Icon(Icons.Default.Star, null) },
                )
                QfDropdownMenuItem(
                    text = { Text("设置分组") },
                    onClick = { expanded = false; onGroup() },
                    leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                )
            }
            QfDropdownMenuItem(
                text = { Text("移出书架", color = MaterialTheme.colorScheme.error) },
                onClick = { expanded = false; onDelete() },
                leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            )
        }
    }
}

@Composable
private fun OnlineShelfPage(
    query: String,
    source: String,
    customSources: List<ReaderBookSource>,
    onManageSources: () -> Unit,
    onSourceChanged: (String) -> Unit,
    onQueryChanged: (String) -> Unit,
    books: List<OnlineNovel>,
    loading: Boolean,
    error: String?,
    onSearch: () -> Unit,
    onOpen: (OnlineNovel) -> Unit,
    onSave: (OnlineNovel) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))) {
                Column(Modifier.padding(16.dp)) {
                    Text("探索在线作品", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onSourceChanged(ReaderOnlineRepository.SOURCE_GUTENBERG) }) {
                            Text("外文经典", color = if (source == ReaderOnlineRepository.SOURCE_GUTENBERG) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (source == ReaderOnlineRepository.SOURCE_GUTENBERG) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                        }
                        TextButton(onClick = { onSourceChanged(ReaderOnlineRepository.SOURCE_WIKISOURCE) }) {
                            Text("中文维基文库", color = if (source == ReaderOnlineRepository.SOURCE_WIKISOURCE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (source == ReaderOnlineRepository.SOURCE_WIKISOURCE) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                        }
                        if (customSources.isNotEmpty()) {
                            TextButton(onClick = { onSourceChanged("custom:all") }) {
                                Text("全部自定义源", color = if (source == "custom:all") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (source == "custom:all") FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                        customSources.forEach { item ->
                            val key = "custom:${item.id}"
                            TextButton(onClick = { onSourceChanged(key) }) {
                                Text(item.name, color = if (source == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (source == key) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                    }
                    TextButton(onClick = onManageSources) { Icon(Icons.Default.RssFeed, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("管理自定义书源") }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MochiTextField(
                            value = query,
                            onValueChange = onQueryChanged,
                            modifier = Modifier.weight(1f),
                            placeholder = if (source.startsWith("custom:")) "在当前书源搜索书名或作者" else "书名或作者（英文检索更全）",
                            singleLine = true,
                            leading = { Icon(Icons.Default.Search, null) },
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = onSearch, enabled = !loading) {
                            if (loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Search, contentDescription = "搜索书目", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(
                        when {
                            source == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "来源：中文维基文库 API。不同作品的版权/许可状态不同，请在原页面确认并遵守署名要求。"
                            source == ReaderOnlineRepository.SOURCE_GUTENBERG -> "来源：Gutendex / Project Gutenberg 公共领域目录。作品版权状态因地区而异，正文会缓存在本机。"
                            source == "custom:all" -> "聚合搜索优先查询健康度前 24 个启用书源，并从其余书源轮换补足 24 个：并发 12、单源 6 秒、总 30 秒；未覆盖的书源可切换到单书源精确搜索。"
                            source.startsWith("custom:") -> "自定义来源：执行你导入的书源规则；JavaScript 在该书源独立 Rhino 环境运行，网络访问受阅读模块限制。请只导入可信书源。"
                            else -> "选择书源，输入书名或作者以搜索。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (loading) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            if (books.isEmpty()) "正在按健康度搜索可用的自定义书源…" else "已返回 ${books.size} 条，其余书源仍在搜索…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (error != null && books.isEmpty()) {
            item {
                QfStatePanel(
                    title = "这次没有取到结果",
                    message = error,
                    icon = Icons.Default.Search,
                    error = true,
                    actionLabel = "重试搜索",
                    onAction = onSearch,
                )
            }
        } else if (error != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(17.dp))
                        Text(error, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        TextButton(onClick = onSearch) { Text("重试") }
                    }
                }
            }
        }
        if (books.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("搜索结果", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${books.size} 条 · ${books.map { it.customSourceId ?: it.source }.distinct().size} 个来源", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(books, key = { "${it.source}:${it.customSourceId.orEmpty()}:${it.id}" }) { book ->
            Surface(onClick = { onOpen(book) }, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 68.dp, height = 88.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
                        // Keep a visible fallback beneath the network image: failed/blocked cover URLs
                        // must not leave a blank rectangle in the results list.
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                            Text(book.title.take(4), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
                        }
                        if (book.coverUrl.isNotBlank()) {
                            AsyncImage(
                                model = book.coverUrl,
                                contentDescription = "《${book.title}》封面",
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp)),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                book.source == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "中文维基文库 · 原文与许可信息见来源页面"
                                book.source == ReaderOnlineRepository.SOURCE_CUSTOM -> "自定义书源 · ${customSources.firstOrNull { it.id == book.customSourceId }?.name ?: "来源"}"
                                else -> "${book.language.uppercase()} · 下载热度 ${book.downloads}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onOpen(book) }, shape = RoundedCornerShape(14.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 5.dp)) { Icon(Icons.Default.MenuBook, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("详情") }
                            TextButton(onClick = { onSave(book) }) { Icon(Icons.Default.Bookmark, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("收藏") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookSourceManagementPage(
    sources: List<ReaderBookSource>,
    message: String?,
    cacheStats: ReaderContentCacheStats,
    onClearCache: () -> Unit,
    onDiagnose: (ReaderBookSource) -> ReaderSourceDiagnostics,
    onDiagnoseOnline: suspend (ReaderBookSource) -> ReaderSourceDiagnostics,
    onLogin: (ReaderBookSource) -> Unit,
    onImportFile: () -> Unit,
    onPaste: () -> Unit,
    onImportUrl: () -> Unit,
    onImportCloud: () -> Unit,
    onToggle: (ReaderBookSource, Boolean) -> Unit,
    onPriority: (ReaderBookSource) -> Unit,
    onRename: (ReaderBookSource) -> Unit,
    onEditRules: (ReaderBookSource) -> Unit,
    onDelete: (ReaderBookSource) -> Unit,
    onDiscover: (ReaderBookSource) -> Unit,
) {
    var diagnostic by remember { mutableStateOf<ReaderSourceDiagnostics?>(null) }
    var diagnosingSourceId by remember { mutableStateOf<String?>(null) }
    val diagnosticScope = rememberCoroutineScope()
    // 分组筛选：按 bookSourceGroup 聚合（未分组的归入「未分组」）
    val groupOptions = remember(sources) {
        listOf("全部") + sources.map { it.group.ifBlank { "未分组" } }.distinct().sorted()
    }
    var selectedGroup by remember { mutableStateOf("全部") }
    var onlyIssueSources by remember { mutableStateOf(false) }
    var sortSourcesByHealth by remember { mutableStateOf(false) }
    // 书源数量可能上百，过滤/按健康度排序本身很轻，不 remember，确保诊断或搜索后健康度标签能刷新。
    val visibleSources = sources
        .filter { selectedGroup == "全部" || it.group.ifBlank { "未分组" } == selectedGroup }
        .filter { !onlyIssueSources || ReaderSourceSearchHealth.score(it.id) < 0L }
        .let { if (sortSourcesByHealth) it.sortedByDescending { source -> ReaderSourceSearchHealth.score(source.id) } else it }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.67f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("你的小说来源", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("${sources.size} 个已保存 · ${sources.count { it.enabled }} 个启用", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.RssFeed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    }
                    Text("支持通用/阅读书源 JSON（单对象或数组），可以从文件、粘贴文本或公开 URL 导入。相同来源地址会更新规则并保留启用状态。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onImportFile, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp)) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("导入文件", maxLines = 1)
                        }
                        OutlinedButton(onClick = onPaste, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp)) {
                            Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("粘贴 JSON", maxLines = 1)
                        }
                    }
OutlinedButton(onClick = onImportUrl, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
                                Icon(Icons.Default.Link, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(7.dp)); Text("从 URL 导入")
                            }
                            OutlinedButton(onClick = onImportCloud, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
                                Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(7.dp)); Text("云端书源库")
                            }
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f))) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("安全与兼容说明", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("导入时不校验书源字段和规则可用性；只解析 JSON 数据结构并尽可能保留原始规则。读取远程地址时若直连失败会自动尝试 CDN 镜像。CSS 与 XPath 规则交给书源解析器处理；书源 JavaScript 由每个书源独立的 Rhino 运行实例执行，不与音乐 QuickJS 共用运行时、上下文或桥接。JS 网络访问由阅读模块单独处理并限制目标地址、跳转次数和响应体大小；当前不能保证对任意死循环脚本实施硬中断，请仅导入可信来源，并遵守站点条款与作品版权。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                groupOptions.forEach { group ->
                    val selected = selectedGroup == group
                    Surface(
                        onClick = { selectedGroup = group },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        Text(
                            if (group == "全部") "$group（${sources.size}）" else "$group（${sources.count { it.group.ifBlank { "未分组" } == group }}）",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                MochiChip(
                    label = "仅看近期失败",
                    selected = onlyIssueSources,
                    onClick = { onlyIssueSources = !onlyIssueSources },
                )
                MochiChip(
                    label = "按健康度排序",
                    selected = sortSourcesByHealth,
                    onClick = { sortSourcesByHealth = !sortSourcesByHealth },
                )
                Text(
                    "本次会话健康度，仅作排序提示",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("章节缓存", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${cacheStats.fileCount} 个文件 · ${cacheStats.formattedSize}", style = MaterialTheme.typography.bodyMedium)
                        Text("目录缓存 6 小时后自动刷新；正文缓存用于加速重读和离线回看。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onClearCache, enabled = cacheStats.fileCount > 0) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("清理", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (message != null) item {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 4.dp))
        }
        if (visibleSources.isEmpty()) {
            item {
                val emptyTitle = when {
                    sources.isEmpty() -> "还没有自定义书源"
                    onlyIssueSources -> "没有近期失败的书源"
                    selectedGroup != "全部" -> "该分组暂无书源"
                    else -> "没有可显示的书源"
                }
                val emptyBody = when {
                    sources.isEmpty() -> "从 JSON 文件、剪贴板或 URL 导入后，就可以在“在线书库”里选择它进行搜索。"
                    onlyIssueSources -> "本次会话还没有记录到失败书源；运行聚合搜索或在线诊断后再查看。"
                    selectedGroup != "全部" -> "切换到“全部”分组查看所有书源，或导入更多书源。"
                    else -> "检查筛选条件，或重新导入书源。"
                }
                EmptyReaderPanel(emptyTitle, emptyBody, Icons.Default.RssFeed)
            }
        } else {
            items(visibleSources, key = { it.id }) { source ->
                Surface(
                    shape = RoundedCornerShape(23.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, if (source.priority > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                ) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(source.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (source.priority > 0) Icon(Icons.Default.Star, contentDescription = "优先源", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                }
                                val healthScore = ReaderSourceSearchHealth.score(source.id)
                                val healthLabel = when {
                                    healthScore >= 1_000_000L -> "近期可用"
                                    healthScore < 0L -> "近期失败"
                                    else -> "待验证"
                                }
                                Text(
                                    "${source.group.ifBlank { "未分组" }} · $healthLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        healthScore >= 1_000_000L -> MaterialTheme.colorScheme.primary
                                        healthScore < 0L -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            QfSwitch(checked = source.enabled, onCheckedChange = { onToggle(source, it) })
                        }
                        Text(source.sourceUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            source.features.forEach { feature ->
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f)) {
                                    Text(feature, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onPriority(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Icon(Icons.Default.Star, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text(if (source.priority > 0) "已设优先" else "设为优先")
                            }
                            TextButton(onClick = { onEditRules(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("编辑规则")
                            }
                            TextButton(onClick = { diagnostic = onDiagnose(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Icon(Icons.Default.Search, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("静态诊断")
                            }
                            TextButton(
                                enabled = diagnosingSourceId == null,
                                onClick = {
                                    diagnosticScope.launch {
                                        diagnosingSourceId = source.id
                                        diagnostic = null
                                        try { diagnostic = onDiagnoseOnline(source) }
                                        catch (failure: Exception) {
                                            diagnostic = ReaderSourceDiagnostics(source.name, source.sourceUrl, listOf(
                                                ReaderSourceDiagnosticFinding("在线诊断执行失败", failure.message.orEmpty().take(220), ReaderDiagnosticLevel.ERROR)
                                            ), online = true)
                                        } finally { diagnosingSourceId = null }
                                    }
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) { Text(if (diagnosingSourceId == source.id) "检测中…" else "在线诊断") }
                            if (source.rawJson.contains("loginUrl", true) || source.rawJson.contains("loginJs", true) || source.rawJson.contains("loginUi", true) || source.rawJson.contains("\"login\"", true)) {
                                TextButton(onClick = { onLogin(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text("登录")
                                }
                            }
                            if (source.rawJson.contains("exploreUrl", true)) {
                                TextButton(onClick = { onDiscover(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.GridView, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("发现")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onRename(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("改名") }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { onDelete(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(4.dp)); Text("删除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    diagnostic?.let { report ->
        AlertDialog(
            onDismissRequest = { diagnostic = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("书源诊断 · ${report.sourceName}", style = MaterialTheme.typography.titleMedium)
                    Text("${report.errorCount} 项错误提示 · ${report.warningCount} 项注意事项", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().height(360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(report.sourceUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    report.findings.forEach { finding ->
                        val tint = when (finding.level) {
                            ReaderDiagnosticLevel.ERROR -> MaterialTheme.colorScheme.error
                            ReaderDiagnosticLevel.WARNING -> MaterialTheme.colorScheme.tertiary
                            ReaderDiagnosticLevel.INFO -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = tint.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(finding.title, color = tint, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(finding.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Text(
                        if (report.online) "说明：已实际尝试执行搜索 → 目录 → 正文链路；每个阶段的结果仅代表本次网络检查，站点可能限流或随时变化。"
                        else "说明：这是本地静态诊断，不会自动请求网站。可运行在线诊断，进一步检查搜索、目录和正文提取链路。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { diagnostic = null }) { Text("完成") } },
        )
    }
}

@Composable
private fun LocalShelfPage(books: List<ShelfBook>, onImport: () -> Unit, onOpen: (ShelfBook) -> Unit, onDelete: (ShelfBook) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Icon(Icons.Default.FolderOpen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("把自己的书带进来", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("通过系统文件选择器授权读取，不扫描未授权的目录。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onImport, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("选择 TXT / EPUB / CBZ / HTML / Markdown") }
                }
            }
        }
        if (books.isEmpty()) item { EmptyReaderPanel("还没有本地书籍", "导入的书籍会保存在这里，阅读进度与书签仅存在本机。", Icons.Default.FolderOpen) }
        items(books, key = { it.id }) {
            book -> ShelfBookCard(
                book = book,
                onOpen = { onOpen(book) },
                onDelete = { onDelete(book) },
                showCollectionActions = false,
            )
        }
    }
}

private fun readerBookFormatLabel(shelfBook: ShelfBook?, onlineBook: OnlineNovel?, title: String): String {
    val raw = listOfNotNull(shelfBook?.uri, shelfBook?.title, onlineBook?.webUrl, onlineBook?.title, title).joinToString(" ")
    val ext = Regex("""\.(txt|epub|cbz|html|htm|md|pdf)\b""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.uppercase()
    if (ext != null) return ext
    return when {
        onlineBook?.source == ReaderOnlineRepository.SOURCE_CUSTOM || shelfBook?.kind == ReaderOnlineRepository.SOURCE_CUSTOM -> "书源章节"
        onlineBook?.source == ReaderOnlineRepository.SOURCE_GUTENBERG -> onlineBook.language.uppercase().ifBlank { "EPUB/TXT" }
        onlineBook?.source == ReaderOnlineRepository.SOURCE_WIKISOURCE || shelfBook?.kind == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "中文文本"
        shelfBook?.kind == ReaderLibraryRepository.KIND_LOCAL -> "本地文件"
        else -> "在线文本"
    }
}

/** 与在线影视详情页同样的“背景头图 + 信息卡 + 主要操作”结构，配色沿用阅读中心暖纸色系。 */
@Composable
private fun ReaderBookInfoPage(
    shelfBook: ShelfBook?,
    onlineBook: OnlineNovel?,
    sourceName: String,
    detail: ReaderSourceBookInfo?,
    chapters: List<ReaderSourceChapter>,
    loading: Boolean,
    error: String?,
    inShelf: Boolean,
    progress: Int,
    chapterIndex: Int,
    onBack: () -> Unit,
    onRead: () -> Unit,
    onAddShelf: (() -> Unit)?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = detail?.title?.takeIf { it.isNotBlank() }
        ?: shelfBook?.title?.takeIf { it.isNotBlank() }
        ?: onlineBook?.title?.takeIf { it.isNotBlank() }
        ?: "未命名书籍"
    val author = detail?.author?.takeIf { it.isNotBlank() }
        ?: shelfBook?.author?.takeIf { it.isNotBlank() }
        ?: onlineBook?.author?.takeIf { it.isNotBlank() }
        ?: "未知作者"
    val coverUrl = detail?.coverUrl?.takeIf { it.isNotBlank() }
        ?: shelfBook?.coverUrl?.takeIf { it.isNotBlank() }
        ?: onlineBook?.coverUrl.orEmpty()
    val kind = shelfBook?.kind ?: onlineBook?.source ?: ReaderLibraryRepository.KIND_LOCAL
    val previewBook = remember(title, author, kind, coverUrl) {
        ShelfBook(id = "reader-info-preview", title = title, author = author, kind = kind, coverUrl = coverUrl)
    }
    val format = readerBookFormatLabel(shelfBook, onlineBook, title)
    val palette = READER_COVER_PALETTES[Math.floorMod((title + author + kind).hashCode(), READER_COVER_PALETTES.size)]
    val readLabel = if (progress > 0) "继续阅读 · $progress%" else "开始阅读"
    val chapterCount = chapters.size.takeIf { it > 0 }
    val latestChapter = detail?.latestChapterTitle?.takeIf { it.isNotBlank() }
    val intro = detail?.intro?.trim().orEmpty()
    val introText = intro.ifBlank {
        when {
            loading -> "正在从书源补全简介、目录与最新章节…"
            !error.isNullOrBlank() -> "未能获取完整书籍信息：$error"
            kind == ReaderLibraryRepository.KIND_LOCAL -> "这是一本保存在本机的书籍，阅读进度与书签仅保留在当前设备。"
            onlineBook?.source == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "来自中文维基文库的公共文化作品。不同作品的版权与许可状态不同，请在来源页面确认并遵守署名要求。"
            onlineBook?.source == ReaderOnlineRepository.SOURCE_GUTENBERG -> "来自 Project Gutenberg 的外文经典。作品版权状态因地区而异，正文会在阅读时缓存到本机。"
            else -> "暂无简介。进入阅读后可在目录中选择章节，或返回在线书库更换书源。"
        }
    }
    val introCollapsible = introText.length > 130 || introText.count { it == '\n' } > 4
    var introExpanded by remember(title) { mutableStateOf(false) }
    var chapterQuery by remember(title) { mutableStateOf("") }
    var chapterDescending by remember(title) { mutableStateOf(false) }
    val indexedChapters = remember(chapters, chapterQuery, chapterDescending) {
        val needle = chapterQuery.trim()
        val filtered = chapters.mapIndexedNotNull { index, chapter ->
            val match = needle.isBlank() ||
                chapter.title.contains(needle, ignoreCase = true) ||
                (index + 1).toString() == needle
            if (match) index to chapter else null
        }
        if (chapterDescending) filtered.reversed() else filtered
    }
    val visibleChapters = indexedChapters.take(12)
    val currentChapterTitle = chapters.getOrNull(chapterIndex)?.title?.takeIf { it.isNotBlank() }
    val infoRows = buildList {
        add("来源" to sourceName)
        add("类型" to format)
        if (!detail?.kind.isNullOrBlank()) add("分类" to detail?.kind.orEmpty())
        if (chapters.isNotEmpty()) add("章节" to "${chapters.size} 章")
        if (latestChapter != null) add("最新章节" to latestChapter)
        if (!detail?.wordCount.isNullOrBlank()) add("字数" to detail?.wordCount.orEmpty())
        if (!detail?.updateTime.isNullOrBlank()) add("更新时间" to detail?.updateTime.orEmpty())
        if (shelfBook != null && shelfBook.addedAt > 0L) {
            add("加入时间" to java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(shelfBook.addedAt)))
        }
    }
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(44.dp),
                        shadowElevation = 1.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            "书籍详情 · $sourceName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            if (inShelf) "已在书架" else "未收藏",
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp),
                ) {
                    Box(Modifier.fillMaxWidth().height(228.dp)) {
                        Box(Modifier.matchParentSize().background(Brush.linearGradient(palette)))
                        if (coverUrl.isNotBlank()) {
                            AsyncImage(
                                model = coverUrl,
                                contentDescription = "《$title》封面",
                                modifier = Modifier.matchParentSize().graphicsLayer { alpha = 0.62f },
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        }
                        Box(
                            Modifier.matchParentSize().background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.28f),
                                        Color.Black.copy(alpha = 0.10f),
                                        Color.Black.copy(alpha = 0.64f),
                                    )
                                )
                            )
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.34f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                        ) {
                            Text(
                                sourceName,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(Modifier.align(Alignment.Center).size(94.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.matchParentSize().border(1.dp, Color.White.copy(alpha = 0.32f), CircleShape))
                            Surface(
                                onClick = onRead,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.24f),
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                                modifier = Modifier.size(62.dp),
                                shadowElevation = 6.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (progress > 0) Icons.Default.PlayArrow else Icons.Default.MenuBook,
                                        contentDescription = readLabel,
                                        tint = Color.White,
                                        modifier = Modifier.size(31.dp),
                                    )
                                }
                            }
                        }
                        Column(
                            Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 112.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(readLabel, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (progress > 0) {
                                Text("已读 $progress% · 第 ${chapterIndex + 1} 章", color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            } else if (chapterCount != null) {
                                Text("共 $chapterCount 章 · 点击播放入口开始阅读", color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 14.dp).size(width = 82.dp, height = 112.dp),
                        ) {
                            ReaderBookCover(book = previewBook, modifier = Modifier.fillMaxSize(), compact = true)
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOfNotNull(
                                sourceName.takeIf { it.isNotBlank() },
                                format.takeIf { it.isNotBlank() },
                                detail?.kind?.takeIf { it.isNotBlank() },
                                if (inShelf) "书架藏书" else null,
                                if (shelfBook?.pinned == true) "置顶" else null,
                                shelfBook?.groupName?.takeIf { it.isNotBlank() }?.let { "分组 · $it" },
                            ).distinct().forEach { label ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                ) {
                                    Text(
                                        label,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        if (shelfBook != null) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    QfReadingProgressRing(
                                        progress = { progress.coerceIn(0, 100) / 100f },
                                        modifier = Modifier.size(64.dp),
                                        strokeWidth = 5.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                        textSize = 15.sp,
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.AutoStories, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("阅读进度", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            if (chapterCount != null) "第 ${chapterIndex + 1} / $chapterCount 章"
                                            else "第 ${chapterIndex + 1} 章 · 进度自动保存",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            "继续上次阅读位置",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        )
                                    }
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                                infoRows.forEachIndexed { index, row ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.Top) {
                                        Text(row.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(76.dp))
                                        Text(
                                            row.second,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = if (row.first == "最新章节") 2 else 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (index != infoRows.lastIndex) {
                                        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)))
                                    }
                                }
                            }
                        }
                        if (loading) {
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text("正在读取书源详情与目录…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }
                        if (!error.isNullOrBlank()) {
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                                    Text(error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.weight(1f))
                                    TextButton(onClick = onRetry) { Text("重试") }
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(onClick = onRead, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                                Icon(if (progress > 0) Icons.Default.PlayArrow else Icons.Default.MenuBook, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(readLabel, maxLines = 1)
                            }
                            if (onAddShelf != null) {
                                OutlinedButton(onClick = onAddShelf, shape = RoundedCornerShape(16.dp)) {
                                    Icon(Icons.Default.Bookmark, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("加入书架")
                                }
                            }
                        }
                        if (shelfBook != null && progress > 0) {
                            Text(
                                buildString {
                                    append("读到 第 ${chapterIndex + 1} 章")
                                    if (!currentChapterTitle.isNullOrBlank()) append(" · $currentChapterTitle")
                                    append(" · $progress%")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("简介", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (detail != null) {
                                    TextButton(onClick = onRetry) { Text("刷新", style = MaterialTheme.typography.labelMedium) }
                                }
                            }
                            Text(
                                introText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 22.sp,
                                maxLines = if (!introExpanded && introCollapsible) 5 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (introCollapsible) {
                                TextButton(
                                    onClick = { introExpanded = !introExpanded },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                ) {
                                    Text(if (introExpanded) "收起" else "展开全文", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        if (chapters.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ViewList, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("目录", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Text("共 ${chapters.size} 章", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (chapters.size > 6) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            MochiTextField(
                                                value = chapterQuery,
                                                onValueChange = { chapterQuery = it.take(40) },
                                                modifier = Modifier.weight(1f),
                                                placeholder = "按章节名或序号查找",
                                                singleLine = true,
                                                leading = { Icon(Icons.Default.Search, null) },
                                            )
                                            TextButton(onClick = { chapterDescending = !chapterDescending }) {
                                                Text(if (chapterDescending) "改为正序" else "改为倒序", maxLines = 1)
                                            }
                                        }
                                    }
                                    if (visibleChapters.isEmpty()) {
                                        Text("没有匹配的章节，换个关键词或序号试试。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        visibleChapters.forEach { (index, chapter) ->
                                            val isCurrent = shelfBook != null && index == chapterIndex
                                            Row(
                                                Modifier.fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .then(if (isCurrent) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) else Modifier)
                                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    "${index + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    modifier = Modifier.width(30.dp),
                                                )
                                                Text(
                                                    chapter.title.ifBlank { "第 ${index + 1} 章" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (isCurrent) {
                                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                                                        Text(
                                                            "当前",
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        val remaining = indexedChapters.size - visibleChapters.size
                                        Text(
                                            when {
                                                remaining > 0 -> "还有 $remaining 章未展示，进入阅读后可查看全部 ${chapters.size} 章目录并选择章节。"
                                                chapters.size > 6 -> "共 ${chapters.size} 章，进入阅读后可在完整目录中切换章节。"
                                                else -> "进入阅读后可从目录切换章节。"
                                            },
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
        }
    }
}

@Composable
private fun ReaderHubSettingsPage(context: android.content.Context, onOpenLog: () -> Unit = {}) {
    val store = remember(context) { ReaderDefaultPreferencesStore(context) }
    var defaults by remember { mutableStateOf(store.load()) }
    var logEnabled by remember { mutableStateOf(ReaderLog.isEnabled()) }
    var logSummary by remember { mutableStateOf(ReaderLog.summary()) }
    fun update(next: ReaderPreferences) {
        defaults = next
        store.save(next)
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 112.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))) {
                Column(Modifier.padding(18.dp)) {
                    Icon(Icons.Default.Settings, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("默认阅读样式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("只影响尚未单独设置过的书籍；每本书也可以在正文页单独调整。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Text("背景主题", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        ReaderTheme.entries.forEach { theme ->
                            TextButton(onClick = { update(defaults.copy(theme = theme)) }) {
                                Text(
                                    when (theme) {
                                        ReaderTheme.SYSTEM -> "系统"
                                        ReaderTheme.PAPER -> "纸张"
                                        ReaderTheme.SEPIA -> "羊皮"
                                        ReaderTheme.GREEN -> "护眼"
                                        ReaderTheme.NIGHT -> "夜间"
                                        ReaderTheme.OLED -> "纯黑"
                                    },
                                    color = if (defaults.theme == theme) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (defaults.theme == theme) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("快捷排版方案", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        ReaderLayoutPreset.entries.forEach { preset ->
                            TextButton(onClick = { update(preset.applyTo(defaults)) }) {
                                Text(
                                    preset.label,
                                    color = if (preset.matches(defaults)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (preset.matches(defaults)) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                    Text("默认字号 ${defaults.fontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = defaults.fontSizeSp,
                        onValueChange = { defaults = defaults.copy(fontSizeSp = it) },
                        onValueChangeFinished = { store.save(defaults) },
                        valueRange = 12f..32f,
                        steps = 19,
                    )
                    Text("默认行距 ${String.format(java.util.Locale.getDefault(), "%.2f", defaults.lineSpacing)}", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = defaults.lineSpacing,
                        onValueChange = { defaults = defaults.copy(lineSpacing = it) },
                        onValueChangeFinished = { store.save(defaults) },
                        valueRange = 1f..2.4f,
                        steps = 13,
                    )
                    Text("默认朗读速度 ${String.format(java.util.Locale.getDefault(), "%.1f", defaults.speechRate)}×", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = defaults.speechRate,
                        onValueChange = { defaults = defaults.copy(speechRate = it) },
                        onValueChangeFinished = { store.save(defaults) },
                        valueRange = 0.7f..1.6f,
                        steps = 8,
                    )
                    Text("默认左右页边距 ${defaults.horizontalMarginDp.toInt()} dp", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = defaults.horizontalMarginDp,
                        onValueChange = { defaults = defaults.copy(horizontalMarginDp = it) },
                        onValueChangeFinished = { store.save(defaults) },
                        valueRange = 8f..42f,
                        steps = 16,
                    )
                    Text("正文对齐方式", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { update(defaults.copy(textAlignment = ReaderTextAlignment.JUSTIFY)) }) {
                            Text("两端对齐", color = if (defaults.textAlignment == ReaderTextAlignment.JUSTIFY) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { update(defaults.copy(textAlignment = ReaderTextAlignment.LEFT)) }) {
                            Text("左对齐", color = if (defaults.textAlignment == ReaderTextAlignment.LEFT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("默认段首缩进", fontWeight = FontWeight.Medium)
                            Text("按中文小说阅读习惯排版", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QfSwitch(checked = defaults.firstLineIndent, onCheckedChange = { update(defaults.copy(firstLineIndent = it)) })
                    }
                    Text(if (defaults.screenBrightness < 0f) "默认亮度：跟随系统" else "默认亮度：${(defaults.screenBrightness * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = if (defaults.screenBrightness < 0f) 0.55f else defaults.screenBrightness,
                        onValueChange = { defaults = defaults.copy(screenBrightness = it.coerceIn(0.15f, 1f)) },
                        onValueChangeFinished = { store.save(defaults) },
                        valueRange = 0.15f..1f,
                        steps = 16,
                    )
                    TextButton(onClick = { update(defaults.copy(screenBrightness = -1f)) }) { Text("默认亮度恢复跟随系统") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("阅读时保持屏幕常亮", fontWeight = FontWeight.Medium)
                            Text("长时间阅读时防止屏幕自动熄灭", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QfSwitch(checked = defaults.keepScreenOn, onCheckedChange = { update(defaults.copy(keepScreenOn = it)) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("音量键翻页", fontWeight = FontWeight.Medium)
                            Text("音量上键上一页，音量下键下一页", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QfSwitch(checked = defaults.volumeKeyTurn, onCheckedChange = { update(defaults.copy(volumeKeyTurn = it)) })
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("自动翻页（每页停留）", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf(0 to "关闭", 5 to "5 秒", 10 to "10 秒", 15 to "15 秒", 30 to "30 秒").forEach { (seconds, label) ->
                            val selected = defaults.autoTurnSeconds == seconds
                            TextButton(onClick = { update(defaults.copy(autoTurnSeconds = seconds)) }) {
                                Text(
                                    label,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                    Text("开启后正文页按设定秒数自动翻到下一页，点按阅读界面或打开菜单时暂停计时。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))) {
                Column(Modifier.padding(18.dp)) {
                    Text("在线内容来源", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("在线书库包含中文维基文库与 Gutendex 提供的 Project Gutenberg 公共领域目录。只接入可公开访问的目录，不内置盗版站点或不明书源。作品版权期限、再利用许可可能因国家/地区不同而不同，请查看来源页面并遵守当地规定。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                        Text("阅读日志", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("记录书源搜索、详情、目录、正文、导入与脚本执行链路，并可导出为文本文件。日志只保存在本机应用私有目录（最多 ${ReaderLog.MAX_ENTRIES} 条 / 约 512 KB）。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("记录运行日志", fontWeight = FontWeight.Medium)
                            Text(if (logEnabled) logSummary else "已关闭：不再记录新日志，已有日志仍保留", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QfSwitch(checked = logEnabled, onCheckedChange = {
                            logEnabled = it
                            ReaderLog.setEnabled(it)
                        })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onOpenLog, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Default.BugReport, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("查看运行日志", maxLines = 1)
                        }
                        OutlinedButton(onClick = {
                            ReaderLog.clear()
                            logSummary = ReaderLog.summary()
                        }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                            Text("清空日志", maxLines = 1)
                        }
                    }
                    Text("关闭开关只停止记录新日志；「清空日志」会同时删除内存缓冲与持久化日志文件。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))) {
                Column(Modifier.padding(18.dp)) {
                    Text("本地优先与隐私", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("本地书籍通过系统授权读取；在线正文缓存到应用私有目录，书架、阅读进度与书签保存在本机。不需要账号。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun EmptyReaderPanel(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.64f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReaderHubNavBar(selected: ReaderHubTab, onSelect: (ReaderHubTab) -> Unit, modifier: Modifier) {
    val tabs = listOf(
        Triple(ReaderHubTab.SHELF, Icons.Default.LibraryBooks, "书架"),
        Triple(ReaderHubTab.ONLINE, Icons.Default.AutoStories, "推荐"),
        Triple(ReaderHubTab.LOCAL, Icons.Default.FolderOpen, "导入"),
        Triple(ReaderHubTab.SOURCES, Icons.Default.RssFeed, "书源"),
        Triple(ReaderHubTab.SETTINGS, Icons.Default.Settings, "设置"),
    )
    com.toolbox.allinone.ui.FeatureLiquidGlassCapsuleNav(
        items = tabs.map { (tab, icon, label) ->
            com.toolbox.allinone.ui.FeatureLiquidGlassNavItem(
                key = tab.name,
                label = label,
                icon = icon,
            )
        },
        selectedKey = selected.name,
        onSelect = { key -> ReaderHubTab.entries.firstOrNull { it.name == key }?.let(onSelect) },
        modifier = modifier,
    )
}
