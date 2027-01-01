package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.core.permission.PermissionCenter
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.toolbox.allinone.imageviewer.AppImageLoader
import com.toolbox.allinone.imageviewer.GalleryImage
import com.toolbox.allinone.imageviewer.ImageGalleryStore
import com.toolbox.allinone.imageviewer.ImageMeta
import androidx.compose.foundation.layout.widthIn
import androidx.navigation.NavController
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.qfMotionLanguage
import com.toolbox.allinone.ui.theme.QfEmptyState
import com.toolbox.allinone.ui.theme.QfFloatingToolbar
import com.toolbox.allinone.feel.HoldToConfirmButton
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem


internal enum class PaneId { LEFT, RIGHT }

internal data class BrowserEntry(
    val file: DocumentFile,
    val isDir: Boolean,
)

private data class CopyMoveOutcome(
    val copied: Int,
    val moved: Int,
    val failedDeletes: Int,
    val error: String?,
)

private class CopyBudget {
    var entries: Int = 0
    var bytes: Long = 0L
}

private const val MAX_COPY_ENTRIES = 10_000
private const val MAX_COPY_BYTES = 2L * 1024L * 1024L * 1024L
private const val MAX_COPY_DEPTH = 128

internal data class PaneState(
    val root: DocumentFile?,
    val current: DocumentFile?,
    val stack: List<DocumentFile> = emptyList(),
    val forward: List<DocumentFile> = emptyList(),
    val entries: List<BrowserEntry> = emptyList(),
    val selected: Set<String> = emptySet(),
    val sortMode: String = "name",
    val ascending: Boolean = true,
    val foldersFirst: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FileBrowserScreen(navController: NavController) {
    val context = LocalContext.current
    val p = rememberMtPalette()
    // 全盘访问：Android 11+ 看「所有文件访问」，Android 10 看旧版存储读写权限；有权限时直接用存储根目录（免 SAF 授权）
    var allFilesGranted by remember {
        mutableStateOf(PermissionCenter.allFilesAccessAllowed(context))
    }
    val initialUri = remember { if (allFilesGranted) null else loadBrowserRoot(context) }
    val initialRoot = remember(initialUri, allFilesGranted) {
        val root = if (allFilesGranted) {
            DocumentFile.fromFile(Environment.getExternalStorageDirectory())
        } else {
            initialUri?.let { DocumentFile.fromTreeUri(context, it) }
        }
        root?.takeIf { it.isDirectory && it.canRead() }
    }

    val browserPrefs = remember { context.getSharedPreferences("file_browser", Context.MODE_PRIVATE) }
    val initialSort = remember {
        Triple(
            browserPrefs.getString("sort_mode", "name") ?: "name",
            browserPrefs.getBoolean("sort_ascending", true),
            browserPrefs.getBoolean("folders_first", true),
        )
    }
    fun initialPane(pathKey: String): PaneState {
        val base = PaneState(initialRoot, initialRoot, sortMode = initialSort.first, ascending = initialSort.second, foldersFirst = initialSort.third)
        if (!allFilesGranted || initialRoot == null) return base
        val savedPath = browserPrefs.getString(pathKey, null) ?: return base
        val saved = runCatching { File(savedPath).canonicalFile }.getOrNull() ?: return base
        val storageRoot = runCatching { Environment.getExternalStorageDirectory().canonicalFile }.getOrNull() ?: return base
        val rootPath = storageRoot.absolutePath
        val insideStorage = saved.absolutePath == rootPath || saved.absolutePath.startsWith(rootPath + File.separator)
        if (!insideStorage || !saved.isDirectory || !saved.canRead()) return base
        val doc = DocumentFile.fromFile(saved)
        return base.copy(
            current = doc,
            stack = buildLocalAncestors(storageRoot, saved),
            forward = emptyList(),
            selected = emptySet(),
        )
    }
    var left by remember(initialRoot) { mutableStateOf(initialPane("left_path")) }
    var right by remember(initialRoot) { mutableStateOf(initialPane("right_path")) }
    var activePane by remember {
        mutableStateOf(
            if (allFilesGranted && browserPrefs.getString("active_pane", null) == PaneId.RIGHT.name) PaneId.RIGHT else PaneId.LEFT
        )
    }
    var gridMode by remember { mutableStateOf(browserPrefs.getBoolean("grid_mode", false)) }
    var dualPane by remember { mutableStateOf(browserPrefs.getBoolean("dual_pane", true)) }
    var bottomInsetDp by remember { mutableStateOf(context.getSharedPreferences("file_browser", Context.MODE_PRIVATE).getInt("bottom_toolbar_inset_dp", 8)) }
    var bookmarks by remember { mutableStateOf(loadBrowserBookmarks(context)) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var propertyVisible by remember { mutableStateOf(false) }
    var propertyTarget by remember { mutableStateOf<FileBrowserTools.FileProperty?>(null) }
    var extractTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var extractPane by remember { mutableStateOf(PaneId.LEFT) }
    var extractPassword by remember { mutableStateOf("") }
    var showCompressDialog by remember { mutableStateOf(false) }
    var compressPassword by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf("全部") }
    var showHidden by remember { mutableStateOf(browserPrefs.getBoolean("show_hidden", false)) }
    var showPathDialog by remember { mutableStateOf(false) }
    var pathDialogInput by remember { mutableStateOf("") }
    var pathDialogError by remember { mutableStateOf<String?>(null) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deletePane by remember { mutableStateOf(PaneId.LEFT) }
    var showCreateFile by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var dialogValue by remember { mutableStateOf("") }
    var showRootPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var refreshToken by remember { mutableStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    fun saveBookmarks(next: List<BrowserBookmark>) {
        bookmarks = next.take(50)
        context.getSharedPreferences("file_browser", Context.MODE_PRIVATE).edit()
            .putString("bookmarks_v1", encodeBrowserBookmarks(bookmarks))
            .apply()
    }

    fun applyAllFilesAccessState() {
        allFilesGranted = PermissionCenter.allFilesAccessAllowed(context)
        if (allFilesGranted) {
            val root = DocumentFile.fromFile(Environment.getExternalStorageDirectory())
            left = PaneState(root, root)
            right = PaneState(root, root)
            activePane = PaneId.LEFT
        }
        refreshToken++
    }
    val allFilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // Permission settings may grant MANAGE_EXTERNAL_STORAGE without recreating this screen.
        applyAllFilesAccessState()
    }
    // Android 10（API 29）没有「所有文件访问」设置页：改为请求旧版 READ/WRITE_EXTERNAL_STORAGE 运行时权限。
    val legacyStorageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        results.keys.forEach { PermissionCenter.markPermissionRequested(context, it) }
        applyAllFilesAccessState()
        status = if (allFilesGranted) "存储读写权限已授予，可直接浏览内部存储" else "未授予存储读写权限，仍可仅选择一个文件夹（SAF）"
    }
    fun requestAllFilesAccess() {
        if (allFilesGranted) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                allFilesLauncher.launch(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
                )
            }.onFailure {
                runCatching { allFilesLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
        } else {
            val required = PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.ALL_FILES, Build.VERSION.SDK_INT)
            val missing = required.filter { !PermissionCenter.isRuntimeGranted(context, it) }
            if (missing.isEmpty()) {
                applyAllFilesAccessState()
                return
            }
            required.forEach { PermissionCenter.markPermissionRequested(context, it) }
            if (missing.any { PermissionCenter.isPermanentlyDenied(context, it) }) {
                status = "系统已禁止再次弹出存储权限，请在应用设置中手动开启"
                PermissionCenter.openAppSettings(context)
            } else {
                legacyStorageLauncher.launch(missing.toTypedArray())
            }
        }
    }
    val chooseRoot = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val persistable = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            true
        }.getOrDefault(false)
        if (!persistable) {
            status = "系统未能保留此目录授权，请重新选择支持长期授权的文件夹"
            return@rememberLauncherForActivityResult
        }
        val root = DocumentFile.fromTreeUri(context, uri)
        if (root == null || !root.isDirectory || !root.canRead()) {
            runCatching { context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            status = "所选目录不可读取，请重新选择文件夹"
            return@rememberLauncherForActivityResult
        }
        saveBrowserRoot(context, uri)
        left = PaneState(root, root)
        right = PaneState(root, root)
        activePane = PaneId.LEFT
        status = if (root.canWrite()) "文件根目录已切换" else "目录已授权（只读），写入操作将不可用"
        refreshToken++
    }
    val addLocalFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val doc = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
        if (doc == null || !doc.isDirectory || !doc.canRead()) {
            status = "所选文件夹不可读取，请重新选择"
            return@rememberLauncherForActivityResult
        }
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        }.getOrDefault(false)
        val name = doc.name?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
            ?: "本地文件夹"
        when {
            bookmarks.any { it.uri == uri.toString() } -> status = "该文件夹已在本地存储列表中：$name"
            bookmarks.size >= 50 -> status = "最多保存 50 个文件夹，请先移除不常用的"
            else -> {
                saveBookmarks(bookmarks + BrowserBookmark(uri.toString(), name))
                status = if (persisted) "已添加本地文件夹：$name" else "已添加：$name（系统未保留长期授权，下次可能需重新选择）"
            }
        }
    }

    LaunchedEffect(left.current, left.sortMode, left.ascending, left.foldersFirst, refreshToken) {
        left = left.copy(entries = listEntries(left.current, left.sortMode, left.ascending, left.foldersFirst))
    }
    LaunchedEffect(right.current, right.sortMode, right.ascending, right.foldersFirst, refreshToken) {
        right = right.copy(entries = listEntries(right.current, right.sortMode, right.ascending, right.foldersFirst))
    }
    // MT 式记忆：下次进入恢复上次左右窗口目录、活动窗口、视图模式、隐藏项与排序偏好。
    LaunchedEffect(left.current?.uri, right.current?.uri, activePane) {
        val editor = browserPrefs.edit().putString("active_pane", activePane.name)
        if (allFilesGranted) {
            left.current?.takeIf { it.uri.scheme == "file" }?.uri?.path?.let { editor.putString("left_path", it) }
            right.current?.takeIf { it.uri.scheme == "file" }?.uri?.path?.let { editor.putString("right_path", it) }
        }
        editor.apply()
    }
    LaunchedEffect(gridMode, showHidden) {
        browserPrefs.edit().putBoolean("grid_mode", gridMode).putBoolean("show_hidden", showHidden).apply()
    }

    val active = if (activePane == PaneId.LEFT) left else right
    LaunchedEffect(active.sortMode, active.ascending, active.foldersFirst) {
        browserPrefs.edit()
            .putString("sort_mode", active.sortMode)
            .putBoolean("sort_ascending", active.ascending)
            .putBoolean("folders_first", active.foldersFirst)
            .apply()
    }
    val selectionPane = when {
        left.selected.isNotEmpty() -> PaneId.LEFT
        right.selected.isNotEmpty() -> PaneId.RIGHT
        else -> null
    }
    val actionPane = selectionPane ?: activePane

    fun updatePane(pane: PaneId, next: PaneState) {
        if (pane == PaneId.LEFT) left = next else right = next
    }

    fun goUp(pane: PaneId) {
        val state = if (pane == PaneId.LEFT) left else right
        if (state.stack.isNotEmpty()) {
            updatePane(
                pane,
                state.copy(
                    current = state.stack.last(),
                    stack = state.stack.dropLast(1),
                    forward = listOfNotNull(state.current) + state.forward,
                    selected = emptySet(),
                )
            )
        }
    }

    fun goForward(pane: PaneId) {
        val state = if (pane == PaneId.LEFT) left else right
        val next = state.forward.firstOrNull() ?: return
        updatePane(
            pane,
            state.copy(
                current = next,
                stack = state.stack + listOfNotNull(state.current),
                forward = state.forward.drop(1),
                selected = emptySet(),
            )
        )
    }

    fun openEntry(pane: PaneId, entry: BrowserEntry) {
        val state = if (pane == PaneId.LEFT) left else right
        if (entry.isDir) {
            updatePane(pane, state.copy(current = entry.file, stack = state.stack + listOfNotNull(state.current), forward = emptyList(), selected = emptySet()))
        } else {
            // MT 操作逻辑：点击 APK 直接进入安装包分析页，而不是先显示二进制预览。
            if (entry.file.name.orEmpty().lowercase().endsWith(".apk")) {
                navController.navigate(ApkAnalyzerRoute.create(entry.file.uri)) { launchSingleTop = true }
                return
            }
            // 把当前目录里的图片登记给全屏看图页，供左右切换；非图片保持原行为。
            if (ImageMeta.isImageName(entry.file.name)) {
                val images = state.entries
                    .map { it.file }
                    .filter { !it.isDirectory && ImageMeta.isImageName(it.name) }
                ImageGalleryStore.set(
                    images.map { GalleryImage(it.uri, it.name ?: "图片") }
                )
            }
            navController.navigate(FileViewerRoute.create(entry.file.uri)) { launchSingleTop = true }
        }
    }

    fun toggleSelection(pane: PaneId, uri: String) {
        val state = if (pane == PaneId.LEFT) left else right
        val next = if (uri in state.selected) state.selected - uri else state.selected + uri
        // MT 的单窗口选择模型：同一时间只在一个窗口内多选，避免两栏同时勾选造成操作目标不明确。
        if (next.isNotEmpty()) {
            if (pane == PaneId.LEFT) right = right.copy(selected = emptySet()) else left = left.copy(selected = emptySet())
        }
        updatePane(pane, state.copy(selected = next))
        activePane = pane
    }

    fun selectAll(pane: PaneId) {
        val state = if (pane == PaneId.LEFT) left else right
        if (pane == PaneId.LEFT) right = right.copy(selected = emptySet()) else left = left.copy(selected = emptySet())
        updatePane(pane, state.copy(selected = state.entries.map { it.file.uri.toString() }.toSet()))
        activePane = pane
    }

    fun invertSelection(pane: PaneId) {
        val state = if (pane == PaneId.LEFT) left else right
        val all = state.entries.map { it.file.uri.toString() }.toSet()
        val next = all - state.selected
        if (next.isNotEmpty()) {
            if (pane == PaneId.LEFT) right = right.copy(selected = emptySet()) else left = left.copy(selected = emptySet())
        }
        updatePane(pane, state.copy(selected = next))
        activePane = pane
    }

    fun clearPaneSelection(pane: PaneId) {
        val state = if (pane == PaneId.LEFT) left else right
        if (state.selected.isNotEmpty()) updatePane(pane, state.copy(selected = emptySet()))
    }

    fun clearSelection() {
        left = left.copy(selected = emptySet())
        right = right.copy(selected = emptySet())
    }

    fun handleEntryClick(pane: PaneId, entry: BrowserEntry) {
        val state = if (pane == PaneId.LEFT) left else right
        val selectingHere = selectionPane == pane && state.selected.isNotEmpty()
        if (selectingHere) {
            // 进入多选后，单击任意条目只切换勾选，不再打开文件/进入目录（MT 管理器操作逻辑）。
            toggleSelection(pane, entry.file.uri.toString())
        } else {
            // 另一栏正在多选时仍可切到目标栏浏览目录，用于选定复制/移动的目标位置，源栏选择保持不变。
            activePane = pane
            openEntry(pane, entry)
        }
    }

    fun handleEntryLongClick(pane: PaneId, entry: BrowserEntry) {
        toggleSelection(pane, entry.file.uri.toString())
    }

    fun selectedFiles(pane: PaneId): List<DocumentFile> {
        val state = if (pane == PaneId.LEFT) left else right
        return state.entries.map { it.file }.filter { it.uri.toString() in state.selected }
    }

    fun requestExtract(pane: PaneId) {
        val archive = selectedFiles(pane).singleOrNull()
            ?.takeIf { !it.isDirectory && FileBrowserTools.isArchiveName(it.name.orEmpty()) }
        if (archive == null) {
            status = "请先只选中一个压缩包，再执行解压"
            return
        }
        extractPane = pane
        extractPassword = ""
        extractTarget = archive
    }

    fun filterBrowserEntries(entries: List<BrowserEntry>, query: String, filter: String, hidden: Boolean): List<BrowserEntry> =
        entries.filter { entry ->
            val name = entry.file.name.orEmpty()
            val hiddenMatch = hidden || !name.startsWith(".")
            val queryMatch = query.isBlank() || name.contains(query, ignoreCase = true)
            val typeMatch = entry.isDir || matchesBrowserType(name, filter)
            hiddenMatch && queryMatch && typeMatch
        }

    fun BrowserEntry.toMtRow(selected: Set<String>): MtFileRowUi {
        val name = file.name ?: "未命名"
        return MtFileRowUi(
            name = name,
            isDir = isDir,
            time = mtTimeText(file.lastModified()),
            size = if (isDir) "" else bytesText(file.length()),
            selected = file.uri.toString() in selected,
        )
    }

    fun applyActiveSort(mode: String, ascending: Boolean, foldersFirst: Boolean) {
        val pane = activePane
        val next = (if (pane == PaneId.LEFT) left else right).copy(sortMode = mode, ascending = ascending, foldersFirst = foldersFirst)
        updatePane(pane, next)
    }

    fun panePathText(state: PaneState): String {
        val cur = state.current ?: return "存储根目录"
        return if (cur.uri.scheme == "file") cur.uri.path ?: "/" else
            (state.stack.mapNotNull { it.name } + listOfNotNull(cur.name)).joinToString(" / ").ifBlank { "存储根目录" }
    }

    fun openPathDialog() {
        val cur = active.current
        pathDialogInput = cur?.takeIf { it.uri.scheme == "file" }?.uri?.path.orEmpty()
        pathDialogError = null
        showPathDialog = true
    }

    fun copyCurrentPath() {
        val path = panePathText(active)
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("路径", path))
            status = "已复制路径：$path"
            showPathDialog = false
        } else {
            pathDialogError = "系统剪贴板不可用"
        }
    }

    fun jumpToLocalPath(raw: String) {
        val pane = activePane
        val paneState = if (pane == PaneId.LEFT) left else right
        val storageRoot = runCatching { Environment.getExternalStorageDirectory().canonicalFile }.getOrNull()
        if (storageRoot == null) {
            pathDialogError = "无法读取本机存储根目录"
            return
        }
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            pathDialogError = "请输入要跳转的路径"
            return
        }
        val currentDir = paneState.current?.takeIf { it.uri.scheme == "file" }?.uri?.path?.let { File(it) } ?: storageRoot
        val candidate = if (trimmed.startsWith("/")) File(trimmed) else File(currentDir, trimmed)
        val target = runCatching { candidate.canonicalFile }.getOrNull()
        if (target == null || !target.isDirectory || !target.canRead()) {
            pathDialogError = "目录不存在或不可读取：${trimmed}"
            return
        }
        val rootPath = storageRoot.absolutePath
        val allowed = target.absolutePath == rootPath || target.absolutePath.startsWith(rootPath + File.separator)
        if (!allowed) {
            pathDialogError = "只能跳转到本机存储目录：$rootPath"
            return
        }
        val doc = DocumentFile.fromFile(target)
        updatePane(
            pane,
            paneState.copy(
                current = doc,
                stack = buildLocalAncestors(storageRoot, target),
                forward = emptyList(),
                selected = emptySet(),
                entries = emptyList(),
            )
        )
        showPathDialog = false
        pathDialogError = null
        status = "已跳转到：${target.absolutePath}"
    }

    fun jumpToBreadcrumb(index: Int) {
        val pane = activePane
        val paneState = if (pane == PaneId.LEFT) left else right
        val chain = paneState.stack + listOfNotNull(paneState.current)
        val target = chain.getOrNull(index) ?: return
        updatePane(
            pane,
            paneState.copy(
                current = target,
                stack = chain.take(index),
                forward = emptyList(),
                selected = emptySet(),
            )
        )
        showPathDialog = false
        pathDialogError = null
    }

    fun swapPaneDirectories() {
        val newLeft = left.copy(current = right.current, stack = right.stack, forward = right.forward, selected = emptySet(), entries = right.entries)
        val newRight = right.copy(current = left.current, stack = left.stack, forward = left.forward, selected = emptySet(), entries = left.entries)
        left = newLeft
        right = newRight
    }

    fun addBookmark(file: DocumentFile?) {
        val target = file ?: return
        val uri = target.uri.toString()
        if (bookmarks.any { it.uri == uri }) {
            status = "该目录已在书签中：${target.name ?: "当前目录"}"
            return
        }
        if (bookmarks.size >= 50) {
            status = "书签已达 50 个上限，请先移除不常用的书签"
            return
        }
        val name = target.name?.takeIf { it.isNotBlank() } ?: "当前目录"
        saveBookmarks(bookmarks + BrowserBookmark(uri, name))
        status = "已收藏目录：$name"
    }

    fun removeBookmark(bookmark: BrowserBookmark) {
        saveBookmarks(bookmarks.filterNot { it.uri == bookmark.uri })
        status = "已移除书签：${bookmark.name}"
    }

    fun openBookmark(bookmark: BrowserBookmark, targetPane: PaneId = activePane) {
        val doc = documentForBookmark(context, bookmark)
        if (doc == null || !doc.isDirectory || !doc.canRead()) {
            status = "书签目录不可访问：${bookmark.name}，请重新授权或移除该书签"
            return
        }
        val state = if (targetPane == PaneId.LEFT) left else right
        updatePane(targetPane, state.copy(current = doc, stack = emptyList(), forward = emptyList(), selected = emptySet(), entries = emptyList()))
        activePane = targetPane
        refreshToken++
        showBookmarks = false
        status = "已跳转到书签：${bookmark.name}（${if (targetPane == PaneId.LEFT) "左" else "右"}窗口）"
    }

    fun openLocalFolder(path: String) {
        val target = File(path)
        val readable = target.exists() && target.isDirectory && target.canRead()
        if (!readable) {
            if (!allFilesGranted) {
                status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    "需要「所有文件访问」权限才能直接打开本地文件夹：$path"
                } else {
                    "需要存储读写权限才能直接打开本地文件夹：$path"
                }
                showBookmarks = false
                requestAllFilesAccess()
            } else {
                status = "无法打开文件夹：$path"
            }
            return
        }
        val doc = DocumentFile.fromFile(target)
        val state = if (activePane == PaneId.LEFT) left else right
        updatePane(activePane, state.copy(current = doc, stack = emptyList(), forward = emptyList(), selected = emptySet(), entries = emptyList()))
        refreshToken++
        showBookmarks = false
        status = "已打开本地文件夹：${target.name.ifBlank { path }}（${if (activePane == PaneId.LEFT) "左" else "右"}窗口）"
    }

    fun toggleDualPane() {
        dualPane = !dualPane
        context.getSharedPreferences("file_browser", Context.MODE_PRIVATE).edit().putBoolean("dual_pane", dualPane).apply()
        status = if (dualPane) "已切换为双栏模式" else "已切换为单栏模式（${if (activePane == PaneId.LEFT) "左" else "右"}窗口）"
    }

    fun toggleBottomInset() {
        bottomInsetDp = cycleBrowserBottomInset(bottomInsetDp)
        context.getSharedPreferences("file_browser", Context.MODE_PRIVATE).edit().putInt("bottom_toolbar_inset_dp", bottomInsetDp).apply()
        status = "底部工具栏留白：${browserBottomInsetLabel(bottomInsetDp)}"
    }

    suspend fun performCopy(sourcePane: PaneId, cut: Boolean) {
        val sourceState = if (sourcePane == PaneId.LEFT) left else right
        val destinationState = if (sourcePane == PaneId.LEFT) right else left
        val destination = destinationState.current ?: return
        val sources = selectedFiles(sourcePane)
        if (sources.isEmpty()) return
        if (cut && sourceState.current?.uri == destination.uri) {
            status = "左右窗口当前指向同一目录，不能在同一目录中执行移动"
            return
        }
        if (sources.any { it.isDirectory && isSameOrDescendant(it, destination, context) }) {
            status = "不能把文件夹复制到自身或它的子目录中"
            return
        }

        busy = true
        val operation = try {
            withContext(Dispatchers.IO) {
                val createdTargets = mutableListOf<DocumentFile>()
                val budget = CopyBudget()
                try {
                    sources.forEach { source ->
                        currentCoroutineContext().ensureActive()
                        createdTargets += copyInto(source, destination, context, budget)
                    }
                    if (!cut) {
                        CopyMoveOutcome(
                            copied = createdTargets.size,
                            moved = 0,
                            failedDeletes = 0,
                            error = null,
                        )
                    } else {
                        // Do not cooperatively cancel halfway through the source-delete commit.
                        var deleted = 0
                        sources.forEach { source -> if (source.delete()) deleted++ }
                        CopyMoveOutcome(
                            copied = createdTargets.size,
                            moved = deleted,
                            failedDeletes = sources.size - deleted,
                            error = null,
                        )
                    }
                } catch (failure: Throwable) {
                    if (failure is kotlinx.coroutines.CancellationException) {
                        createdTargets.asReversed().forEach { deleteTree(it) }
                        throw failure
                    }
                    val rollbackComplete = createdTargets.asReversed().all { deleteTree(it) }
                    val detail = failure.message ?: "无法处理文件"
                    CopyMoveOutcome(
                        copied = 0,
                        moved = 0,
                        failedDeletes = 0,
                        error = if (rollbackComplete) detail else "$detail；部分目标文件未能自动清理，请检查目标窗口",
                    )
                }
            }
        } finally {
            busy = false
        }

        status = when {
            operation.error != null -> "操作失败，目标端已回滚：${operation.error}"
            !cut -> "已复制 ${operation.copied} 项到${if (sourcePane == PaneId.LEFT) "右" else "左"}窗口"
            operation.failedDeletes == 0 -> "已移动 ${operation.moved} 项到${if (sourcePane == PaneId.LEFT) "右" else "左"}窗口"
            else -> "已复制 ${operation.copied} 项，但仅删除源文件 ${operation.moved} 项，${operation.failedDeletes} 项原件删除失败；目标副本已保留"
        }
        updatePane(sourcePane, sourceState.copy(selected = emptySet()))
        refreshToken++
    }

    suspend fun performDelete(pane: PaneId) {
        val sourceState = if (pane == PaneId.LEFT) left else right
        val sources = selectedFiles(pane)
        if (sources.isEmpty()) return
        busy = true
        val deleted = withContext(Dispatchers.IO) { sources.count { it.delete() } }
        busy = false
        status = if (deleted == sources.size) "已删除 $deleted 项" else "已删除 $deleted 项，${sources.size - deleted} 项删除失败（可能是权限或文件占用问题）"
        updatePane(pane, sourceState.copy(selected = emptySet()))
        refreshToken++
    }

    suspend fun performShare(pane: PaneId) {
        val file = selectedFiles(pane).firstOrNull() ?: return
        if (file.isDirectory) {
            status = "目录不能直接分享"
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = file.type ?: "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, file.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享文件"))
        }.onFailure { status = "分享失败：${it.message ?: "无法打开分享面板"}" }
    }

    suspend fun performCompress(pane: PaneId, password: String = "") {
        val sources = selectedFiles(pane)
        if (sources.isEmpty()) return
        val paneState = if (pane == PaneId.LEFT) left else right
        val targetDir = paneState.current ?: return
        busy = true
        val defaultName = if (sources.size == 1) {
            (sources.first().name ?: "文件").substringBeforeLast('.') + ".zip"
        } else {
            "压缩包_${System.currentTimeMillis() % 10000}.zip"
        }
        val encrypted = password.isNotEmpty()
        val compressionResult = runCatching {
            val actualName = uniqueName(targetDir, defaultName)
            val target = targetDir.createFile("application/zip", actualName) ?: error("无法创建压缩文件")
            val completed = if (encrypted) {
                FileBrowserTools.compressToZipEncrypted(context, sources, target.uri, password)
            } else {
                FileBrowserTools.compressToZip(context, sources, target.uri)
            }
            if (!completed) target.delete()
            completed
        }
        val ok = compressionResult.getOrDefault(false)
        busy = false
        status = compressionResult.exceptionOrNull()?.let { "压缩失败：${it.message ?: "未知错误"}" }
            ?: if (ok) "已${if (encrypted) "加密" else ""}压缩 ${sources.size} 项到 $defaultName" else "压缩失败，已清理未完成的压缩文件"
        refreshToken++
    }

    suspend fun performExtract(pane: PaneId, archiveFile: DocumentFile, password: String = "") {
        val paneState = if (pane == PaneId.LEFT) left else right
        val targetDir = paneState.current ?: return
        busy = true
        val rawArchiveName = archiveFile.name ?: "解压"
        val lowerArchiveName = rawArchiveName.lowercase()
        val archiveBaseName = when {
            lowerArchiveName.endsWith(".tar.gz") || lowerArchiveName.endsWith(".tar.xz") || lowerArchiveName.endsWith(".tar.br") ->
                rawArchiveName.dropLast(7)
            else -> rawArchiveName.substringBeforeLast('.')
        }.ifBlank { "解压" }
        val folderName = uniqueName(targetDir, archiveBaseName)
        val outDir = targetDir.createDirectory(folderName)
        val result = if (outDir == null) {
            FileBrowserTools.ArchiveExtractResult(false, "无法创建解压目录")
        } else {
            FileBrowserTools.extractArchive(
                context = context,
                archiveUri = archiveFile.uri,
                archiveName = archiveFile.name.orEmpty(),
                targetDir = outDir,
                password = password.ifBlank { null },
            )
        }
        val ok = outDir != null && result.ok
        if (!ok) outDir?.delete()
        busy = false
        status = if (ok) {
            "已解压到 $folderName/" + if (password.isNotBlank()) "（已解密）" else ""
        } else {
            "解压失败：${result.message.ifBlank { "文件可能已损坏或没有写入权限" }}，未完成目录已清理"
        }
        refreshToken++
    }

    suspend fun showProperty(pane: PaneId) {
        val file = selectedFiles(pane).firstOrNull() ?: return
        busy = true
        try {
            propertyTarget = FileBrowserTools.readProperty(context, file)
            propertyVisible = true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            status = "属性统计未完成：${error.message ?: "目录可能过大、层级过深或 Provider 不可读取"}"
        } finally {
            busy = false
        }
    }

    BackHandler {
        val paneState = if (activePane == PaneId.LEFT) left else right
        when {
            // 搜索栏打开时返回键先收起搜索，避免直接清选择/退目录/退出页面。
            searchActive -> {
                searchActive = false
                searchQuery = ""
            }
            left.selected.isNotEmpty() || right.selected.isNotEmpty() -> clearSelection()
            paneState.stack.isNotEmpty() -> goUp(activePane)
            else -> navController.popBackStack()
        }
    }

    val storageStats = remember(refreshToken) {
        runCatching {
            val dir = Environment.getExternalStorageDirectory()?.absolutePath ?: return@runCatching Pair(0L, 0L)
            val stat = StatFs(dir)
            stat.totalBytes to stat.availableBytes
        }.getOrDefault(0L to 0L)
    }
    Scaffold(
        containerColor = p.paper,
        topBar = {
            if (searchActive) {
                MtBrowserSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onClose = { searchActive = false; searchQuery = "" },
                )
            } else {
            val selectedCount = selectionPane?.let { if (it == PaneId.LEFT) left.selected.size else right.selected.size } ?: 0
            MtBrowserTopBar(
                title = if (selectedCount > 0) "已选 $selectedCount 项" else mtPaneTitle(active),
                subtitle = if (selectedCount > 0) "单击文件继续勾选 · 点左上角 × 或返回键取消" else mtPaneSummary(active, storageStats.first, storageStats.second),
                onMenu = { showBookmarks = true },
                onKebab = { showMenu = true },
                menuExpanded = showMenu,
                onMenuDismiss = { showMenu = false },
                selectionMode = selectedCount > 0,
                onExitSelection = { clearSelection() },
                onPathClick = if (selectedCount == 0) ({ openPathDialog() }) else null,
                menuContent = {
                    QfDropdownMenuItem(
                        text = { Text("搜索当前窗口") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        onClick = { showMenu = false; searchActive = true }
                    )
                    QfDropdownMenuItem(
                        text = { Text("排序方式") },
                        leadingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                        onClick = { showMenu = false; showSortDialog = true }
                    )
                    QfDropdownMenuItem(
                        text = { Text(if (typeFilter == "全部" && !showHidden) "筛选与隐藏项" else "筛选：$typeFilter${if (showHidden) " · 含隐藏" else ""}") },
                        leadingIcon = { Icon(Icons.Default.ViewList, null) },
                        onClick = { showMenu = false; showFilterDialog = true }
                    )
                    QfDropdownMenuItem(
                        text = { Text("全选当前窗口") },
                        leadingIcon = { Icon(Icons.Default.SelectAll, null) },
                        onClick = { selectAll(actionPane); showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("反选当前窗口") },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, null) },
                        onClick = { invertSelection(actionPane); showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("清除选择") },
                        leadingIcon = { Icon(Icons.Default.Clear, null) },
                        onClick = { clearSelection(); showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("收藏当前目录") },
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null) },
                        onClick = { addBookmark(active.current); showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("本地存储与文件夹") },
                        leadingIcon = { Icon(Icons.Default.Bookmarks, null) },
                        onClick = { showMenu = false; showBookmarks = true }
                    )
                    QfDropdownMenuItem(
                        text = { Text(if (dualPane) "切换为单栏模式" else "切换为双栏模式") },
                        leadingIcon = { Icon(if (dualPane) Icons.Default.ViewAgenda else Icons.Default.ViewColumn, null) },
                        onClick = { toggleDualPane(); showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text(if (gridMode) "切换为列表视图" else "切换为网格视图") },
                        leadingIcon = { Icon(if (gridMode) Icons.Default.ViewList else Icons.Default.GridView, null) },
                        onClick = { gridMode = !gridMode; showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("交换双窗口") },
                        leadingIcon = { Icon(Icons.Default.SwapHoriz, null) },
                        onClick = { swapPaneDirectories(); showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("底部栏留白：${browserBottomInsetLabel(bottomInsetDp)}") },
                        leadingIcon = { Icon(Icons.Default.ViewAgenda, null) },
                        onClick = { toggleBottomInset(); showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("刷新当前目录") },
                        leadingIcon = { Icon(Icons.Default.Refresh, null) },
                        onClick = { refreshToken++; showMenu = false }
                    )
                    QfDropdownMenuItem(
                        text = { Text("重新选择根目录") },
                        leadingIcon = { Icon(Icons.Default.Storage, null) },
                        onClick = { showMenu = false; chooseRoot.launch(null) }
                    )
                },
            )
            }
        },
        bottomBar = {
            val bottomSelected = selectedFiles(actionPane)
            MtBrowserBottomBar(
                normalMode = selectionPane == null,
                canBack = active.stack.isNotEmpty(),
                canForward = active.forward.isNotEmpty(),
                selectedCount = bottomSelected.size,
                canExtract = bottomSelected.size == 1 && !bottomSelected[0].isDirectory &&
                    FileBrowserTools.isArchiveName(bottomSelected[0].name.orEmpty()),
                onGoBack = { goUp(activePane) },
                onGoForward = { goForward(activePane) },
                onSwapPanes = { swapPaneDirectories() },
                onGoUp = { goUp(activePane) },
                onNewFolder = { showCreateFolder = true; dialogValue = "" },
                onNewFile = { showCreateFile = true; dialogValue = "" },
                onBookmarkCurrent = { addBookmark(active.current) },
                onOpenLocalStorage = { showBookmarks = true },
                onCopy = { scope.launch { performCopy(actionPane, cut = false) } },
                onMove = {
                    val source = actionPane
                    scope.launch { performCopy(source, cut = true) }
                },
                onDelete = {
                    deletePane = actionPane
                    showDeleteConfirm = selectedFiles(actionPane).isNotEmpty()
                },
                onShare = { scope.launch { performShare(actionPane) } },
                onRename = {
                    selectedFiles(actionPane).firstOrNull()?.let {
                        dialogValue = it.name.orEmpty()
                        showRename = true
                    }
                },
                onCompress = {
                    if (selectedFiles(actionPane).isNotEmpty()) {
                        compressPassword = ""
                        showCompressDialog = true
                    }
                },
                onExtract = { requestExtract(actionPane) },
                onSelectAll = { selectAll(actionPane) },
                onInvertSelection = { invertSelection(actionPane) },
                onProperty = { scope.launch { showProperty(actionPane) } },
                onClearSelection = { clearSelection() },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).background(p.paper)) {
            status?.let { msg ->
                Surface(color = p.accentSoft, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = p.accent)
                        IconButton(onClick = { status = null }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Clear, "关闭提示", tint = p.accent, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
            if (left.root == null || right.root == null) {
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    if (!allFilesGranted) {
                        AllFilesPermissionCard(
                            onGrant = { requestAllFilesAccess() },
                            onPickFolder = { chooseRoot.launch(null) },
                        )
                    } else {
                        RootPickerCard(onPick = { chooseRoot.launch(null) })
                    }
                }
            } else {
                val leftVisible = filterBrowserEntries(left.entries, if (activePane == PaneId.LEFT) searchQuery else "", typeFilter, showHidden)
                val rightVisible = filterBrowserEntries(right.entries, if (activePane == PaneId.RIGHT) searchQuery else "", typeFilter, showHidden)
                val leftRows = leftVisible.map { it.toMtRow(left.selected) }
                val rightRows = rightVisible.map { it.toMtRow(right.selected) }
                val plainEmpty = searchQuery.isBlank() && typeFilter == "全部" && !showHidden
                val emptyTitle = if (plainEmpty) "空目录" else "无匹配文件"
                val emptyMessage = if (plainEmpty) "这里还没有文件" else "换个关键词或筛选条件"
                Row(Modifier.fillMaxSize().background(p.paper)) {
                    if (dualPane || activePane == PaneId.LEFT) {
                        MtBrowserFileList(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            side = PaneId.LEFT,
                            rows = leftRows,
                            active = activePane == PaneId.LEFT,
                            showActiveBar = dualPane,
                            gridMode = gridMode,
                            selectionMode = selectionPane != null,
                            scrollResetKey = left.current?.uri?.toString(),
                            emptyTitle = emptyTitle,
                            emptyMessage = emptyMessage,
                            onActivate = { activePane = PaneId.LEFT },
                            onClick = { index ->
                                leftVisible.getOrNull(index)?.let { entry -> handleEntryClick(PaneId.LEFT, entry) }
                            },
                            onLongClick = { index ->
                                leftVisible.getOrNull(index)?.let { entry -> handleEntryLongClick(PaneId.LEFT, entry) }
                            },
                            onBackgroundClick = { clearPaneSelection(PaneId.LEFT) },
                        )
                    }
                    if (dualPane) MtBrowserDivider()
                    if (dualPane || activePane == PaneId.RIGHT) {
                        MtBrowserFileList(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            side = PaneId.RIGHT,
                            rows = rightRows,
                            active = activePane == PaneId.RIGHT,
                            showActiveBar = dualPane,
                            gridMode = gridMode,
                            selectionMode = selectionPane != null,
                            scrollResetKey = right.current?.uri?.toString(),
                            emptyTitle = emptyTitle,
                            emptyMessage = emptyMessage,
                            onActivate = { activePane = PaneId.RIGHT },
                            onClick = { index ->
                                rightVisible.getOrNull(index)?.let { entry -> handleEntryClick(PaneId.RIGHT, entry) }
                            },
                            onLongClick = { index ->
                                rightVisible.getOrNull(index)?.let { entry -> handleEntryLongClick(PaneId.RIGHT, entry) }
                            },
                            onBackgroundClick = { clearPaneSelection(PaneId.RIGHT) },
                        )
                    }
                }
            }
        }
    }

    if (showBookmarks) {
        val sheetPalette = rememberMtPalette()
        val shortcuts = remember(showBookmarks) {
            val rootPath = runCatching { Environment.getExternalStorageDirectory()?.absolutePath }.getOrNull().orEmpty().ifBlank { "/storage/emulated/0" }
            localStorageFolderShortcuts(rootPath).filter { shortcut ->
                shortcut.kind == LocalFolderKind.ROOT || shortcut.kind == LocalFolderKind.STORAGE ||
                    runCatching { File(shortcut.path).isDirectory }.getOrDefault(false)
            }
        }
        val storageStats = remember(showBookmarks) {
            runCatching {
                val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
                stat.totalBytes to stat.availableBytes
            }.getOrDefault(0L to 0L)
        }
        ModalBottomSheet(
            onDismissRequest = { showBookmarks = false },
            shape = QfPopupDefaults.sheetShape,
            containerColor = sheetPalette.paper,
        ) {
            MtLocalStorageSheet(
                shortcuts = shortcuts,
                bookmarks = bookmarks,
                storageTotalBytes = storageStats.first,
                storageAvailableBytes = storageStats.second,
                activePaneLabel = if (activePane == PaneId.LEFT) "左" else "右",
                onOpenPath = { path -> openLocalFolder(path) },
                onOpenBookmark = { bookmark -> openBookmark(bookmark) },
                onRemoveBookmark = { bookmark -> removeBookmark(bookmark) },
                onAddCurrent = {
                    addBookmark(active.current)
                    status = "已添加当前目录到本地存储文件夹：${active.current?.name ?: "当前目录"}"
                },
                onAddFolder = {
                    showBookmarks = false
                    runCatching { addLocalFolderLauncher.launch(null) }.onFailure {
                        status = "无法打开文件夹选择器：${it.message}"
                    }
                },
                onClose = { showBookmarks = false },
            )
        }
    }

    if (showDeleteConfirm) {
        val count = selectedFiles(deletePane).size
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除") },
            text = { Text("将永久删除选中的 $count 项。此操作无法从回收站恢复，是否继续？") },
            confirmButton = {
                HoldToConfirmButton(
                    label = "按住永久删除",
                    modifier = Modifier.fillMaxWidth(),
                    onConfirm = {
                        showDeleteConfirm = false
                        scope.launch { performDelete(deletePane) }
                    },
                )
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") } }
        )
    }

    AnimatedVisibility(visible = busy, enter = fadeIn() + scaleIn()) {
        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("正在处理文件…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("请不要关闭页面", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (propertyVisible) {
        FilePropertyDialog(
            property = propertyTarget,
            onDismiss = { propertyVisible = false }
        )
    }

    if (showCompressDialog) {
        AlertDialog(
            onDismissRequest = { showCompressDialog = false },
            title = { Text("压缩为 ZIP") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "密码留空创建普通 ZIP；填写密码可创建 AES-256 加密压缩包。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MochiTextField(
                        value = compressPassword,
                        onValueChange = { compressPassword = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "压缩密码（可选）",
                        singleLine = true,
                        secure = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val pane = activePane
                    val password = compressPassword
                    showCompressDialog = false
                    scope.launch { performCompress(pane, password) }
                }) { Text("开始压缩") }
            },
            dismissButton = { TextButton(onClick = { showCompressDialog = false }) { Text("取消") } }
        )
    }

    extractTarget?.let { archiveFile ->
        AlertDialog(
            onDismissRequest = { extractTarget = null },
            title = { Text("解压 ${archiveFile.name.orEmpty()}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "支持 ZIP、RAR、TAR、TAR.GZ、TAR.XZ、TAR.BR 与单文件 GZ/XZ/BR。普通压缩包无需填写密码；加密 ZIP/RAR 请输入密码。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MochiTextField(
                        value = extractPassword,
                        onValueChange = { extractPassword = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "解压密码（可选）",
                        singleLine = true,
                        secure = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = archiveFile
                    val pane = extractPane
                    val password = extractPassword
                    extractTarget = null
                    scope.launch { performExtract(pane, target, password) }
                }) { Text("开始解压") }
            },
            dismissButton = { TextButton(onClick = { extractTarget = null }) { Text("取消") } }
        )
    }

    if (showCreateFolder) {
        SimpleNameDialog(
            title = "新建文件夹",
            label = "文件夹名称",
            value = dialogValue,
            onValueChange = { dialogValue = it },
            onDismiss = { showCreateFolder = false },
            onConfirm = {
                val target = if (activePane == PaneId.LEFT) left.current else right.current
                val folderName = dialogValue.trim().ifBlank { "新建文件夹" }
                val created = target?.let { it.createDirectory(uniqueName(it, folderName)) }
                status = if (created != null) "文件夹已创建：${created.name}" else "创建文件夹失败：请检查当前目录写入权限"
                showCreateFolder = false
                refreshToken++
            },
        )
    }

    if (showCreateFile) {
        SimpleNameDialog(
            title = "新建文件",
            label = "文件名，例如 note.txt",
            value = dialogValue,
            onValueChange = { dialogValue = it },
            onDismiss = { showCreateFile = false },
            onConfirm = {
                val target = if (activePane == PaneId.LEFT) left.current else right.current
                val name = dialogValue.trim().ifBlank { "新建文件.txt" }
                val created = target?.let { it.createFile(mimeForName(name), uniqueName(it, name)) }
                status = if (created != null) "文件已创建：${created.name}" else "创建文件失败：请检查当前目录写入权限"
                showCreateFile = false
                refreshToken++
            },
        )
    }

    if (showRename) {
        SimpleNameDialog(
            title = "重命名",
            label = "新名称",
            value = dialogValue,
            onValueChange = { dialogValue = it },
            onDismiss = { showRename = false },
            onConfirm = {
                val file = selectedFiles(activePane).firstOrNull()
                val newName = dialogValue.trim().ifBlank { file?.name.orEmpty() }
                val renamed = file?.renameTo(newName) == true
                status = if (renamed) "已重命名为：$newName" else "重命名失败：名称可能重复或目录不可写"
                showRename = false
                clearSelection()
                refreshToken++
            },
        )
    }

    if (showSortDialog) {
        val options = listOf(
            Triple("名称 A-Z", "name", true),
            Triple("名称 Z-A", "name", false),
            Triple("大小 小→大", "size", true),
            Triple("大小 大→小", "size", false),
            Triple("时间 新→旧", "date", false),
            Triple("时间 旧→新", "date", true),
            Triple("按类型", "type", true),
        )
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            title = { Text("排序方式") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { (label, mode, asc) ->
                        val selected = active.sortMode == mode && active.ascending == asc
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                applyActiveSort(mode, asc, active.foldersFirst)
                                showSortDialog = false
                            }.padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                label,
                                modifier = Modifier.weight(1f),
                                color = if (selected) p.accent else p.ink,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            )
                            if (selected) Icon(Icons.Default.Check, null, tint = p.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = p.divider)
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            applyActiveSort(active.sortMode, active.ascending, !active.foldersFirst)
                        }.padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "文件夹置顶",
                            modifier = Modifier.weight(1f),
                            color = if (active.foldersFirst) p.accent else p.ink,
                            fontWeight = if (active.foldersFirst) FontWeight.Medium else FontWeight.Normal,
                        )
                        if (active.foldersFirst) Icon(Icons.Default.Check, null, tint = p.accent, modifier = Modifier.size(18.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSortDialog = false }) { Text("关闭") } },
        )
    }

    if (showFilterDialog) {
        val filters = listOf("全部", "图片", "视频", "音频", "文档", "压缩包", "安装包", "代码", "字体")
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("筛选与隐藏项") },
            text = {
                Column {
                    filters.forEach { option ->
                        val selected = typeFilter == option
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                typeFilter = option
                                showFilterDialog = false
                            }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                option,
                                modifier = Modifier.weight(1f),
                                color = if (selected) p.accent else p.ink,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            )
                            if (selected) Icon(Icons.Default.Check, null, tint = p.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = p.divider)
                    Row(
                        Modifier.fillMaxWidth().clickable { showHidden = !showHidden }.padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "显示隐藏项",
                            modifier = Modifier.weight(1f),
                            color = if (showHidden) p.accent else p.ink,
                            fontWeight = if (showHidden) FontWeight.Medium else FontWeight.Normal,
                        )
                        if (showHidden) Icon(Icons.Default.Check, null, tint = p.accent, modifier = Modifier.size(18.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFilterDialog = false }) { Text("关闭") } },
        )
    }

    if (showPathDialog) {
        val paneState = if (activePane == PaneId.LEFT) left else right
        val chain = paneState.stack + listOfNotNull(paneState.current)
        val isLocal = paneState.current?.uri?.scheme == "file"
        AlertDialog(
            onDismissRequest = { showPathDialog = false; pathDialogError = null },
            title = { Text("路径与跳转") },
            text = {
                Column(
                    Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("当前路径", style = MaterialTheme.typography.labelMedium, color = p.muted)
                    Text(
                        panePathText(paneState),
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.ink,
                        fontWeight = FontWeight.Medium,
                    )
                    HorizontalDivider(color = p.divider)
                    Text("路径层级（点击跳转）", style = MaterialTheme.typography.labelMedium, color = p.muted)
                    if (chain.isEmpty()) {
                        Text("存储根目录", style = MaterialTheme.typography.bodySmall, color = p.muted)
                    } else {
                        chain.forEachIndexed { index, doc ->
                            val isCurrent = index == chain.lastIndex
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable {
                                    if (!isCurrent) jumpToBreadcrumb(index) else {
                                        showPathDialog = false
                                    }
                                }.padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    doc.name?.takeIf { it.isNotBlank() } ?: if (index == 0) "存储根目录" else "目录",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCurrent) p.accent else p.ink,
                                    fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isCurrent) {
                                    Text("当前", style = MaterialTheme.typography.labelSmall, color = p.accent)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = p.divider)
                    if (isLocal) {
                        Text("输入本地路径跳转", style = MaterialTheme.typography.labelMedium, color = p.muted)
                        MochiTextField(
                            value = pathDialogInput,
                            onValueChange = { pathDialogInput = it; pathDialogError = null },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "/storage/emulated/0/Download",
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                        )
                        pathDialogError?.let { message ->
                            Text(message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { jumpToLocalPath(pathDialogInput) }) { Text("跳转到此路径") }
                        }
                    } else {
                        Text(
                            "当前为系统授权目录（SAF），可通过上方路径层级返回上级；如需路径跳转请先授权本机存储目录。",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.muted,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPathDialog = false; pathDialogError = null }) { Text("关闭") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { copyCurrentPath() }) { Text("复制路径") }
                    TextButton(onClick = { addBookmark(active.current); showPathDialog = false }) { Text("收藏目录") }
                }
            },
        )
    }

}

@Composable
private fun AllFilesPermissionCard(onGrant: () -> Unit, onPickFolder: () -> Unit) {
    val p = rememberMtPalette()
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(p.tile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Storage, null, tint = Color.White, modifier = Modifier.size(25.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("开启文件访问权限", color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text("浏览内部存储与根目录需要系统授权；Android 10 申请存储读写，Android 11+ 开启所有文件访问。双栏可独立浏览并互相复制。", color = p.muted, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
        }
        MtButton(
            text = "开启全部文件访问",
            onClick = onGrant,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Default.LockOpen,
        )
        MtButton(
            text = "仅选择一个文件夹",
            onClick = onPickFolder,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Default.FolderOpen,
            filled = false,
        )
        Text(
            "也可以只通过 SAF 授权单个文件夹（Android 10 与 Android 11+ 均支持）；未授权时不会读取其他目录。",
            color = p.muted,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun RootPickerCard(onPick: () -> Unit) {
    val p = rememberMtPalette()
    Column(
        Modifier.fillMaxSize().background(p.paper).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(p.tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.FolderOpen, null, Modifier.size(38.dp), tint = Color.White)
        }
        Spacer(Modifier.height(14.dp))
        Text("双窗口文件管理器", color = p.ink, fontSize = 21.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text(
            "双窗口、目录管理、批量选择、复制移动、重命名和分享",
            color = p.muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(18.dp))
        MtButton(
            text = "选择存储目录",
            onClick = onPick,
            icon = Icons.Default.FolderOpen,
        )
    }
}

@Composable
private fun SimpleNameDialog(
    title: String,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { MochiTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = label,
            singleLine = true,
        ) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun FilePropertyDialog(
    property: FileBrowserTools.FileProperty?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("文件属性", fontWeight = FontWeight.Bold) },
        text = {
            if (property == null) {
                Text("正在读取属性…")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PropertyRow("名称", property.name)
                    PropertyRow("类型", property.type)
                    PropertyRow("大小", property.sizeText)
                    PropertyRow("修改时间", property.modifiedText)
                    PropertyRow("权限", if (property.canRead && property.canWrite) "可读 · 可写" else if (property.canRead) "只读" else "不可访问")
                    PropertyRow("隐藏", if (property.hidden) "是" else "否")
                    if (property.size >= 1024L * 1024L) {
                        Text(
                            "精确大小：${property.size} 字节",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun matchesBrowserType(name: String, filter: String): Boolean {
    if (filter == "全部") return true
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (filter) {
        "图片" -> ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg")
        "视频" -> ext in setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp", "ts", "mpeg", "mpg")
        "音频" -> ext in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "mid", "midi")
        "文档" -> ext in setOf("pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "json", "xml", "html", "epub")
        "压缩包" -> ext in setOf("zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz", "br")
        "安装包" -> ext in setOf("apk", "apks", "xapk", "obb")
        "代码" -> ext in setOf("kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "html", "css", "scss", "json", "xml", "yaml", "yml", "toml", "gradle", "sh", "c", "cpp", "h", "hpp", "sql")
        "字体" -> ext in setOf("ttf", "otf", "woff", "woff2")
        else -> true
    }
}

private suspend fun listEntries(
    dir: DocumentFile?,
    sortMode: String,
    ascending: Boolean,
    foldersFirst: Boolean = true,
): List<BrowserEntry> =
    withContext(Dispatchers.IO) {
        if (dir == null || !dir.isDirectory) return@withContext emptyList()
        val values = dir.listFiles().map { BrowserEntry(it, it.isDirectory) }
        val collator = Collator.getInstance(Locale.getDefault())
        fun naturalCompare(a: BrowserEntry, b: BrowserEntry): Int = when (sortMode) {
            "size" -> a.file.length().compareTo(b.file.length()).takeIf { it != 0 }
                ?: collator.compare(a.file.name.orEmpty(), b.file.name.orEmpty())
            "date" -> a.file.lastModified().compareTo(b.file.lastModified()).takeIf { it != 0 }
                ?: collator.compare(a.file.name.orEmpty(), b.file.name.orEmpty())
            "type" -> collator.compare(a.file.type.orEmpty(), b.file.type.orEmpty()).takeIf { it != 0 }
                ?: collator.compare(a.file.name.orEmpty(), b.file.name.orEmpty())
            else -> collator.compare(a.file.name.orEmpty(), b.file.name.orEmpty())
        }
        val comparator = Comparator<BrowserEntry> { a, b ->
            val base = naturalCompare(a, b)
            if (ascending) base else -base
        }
        if (!foldersFirst) return@withContext values.sortedWith(comparator)
        val directories = values.filter { it.isDir }.sortedWith(comparator)
        val files = values.filterNot { it.isDir }.sortedWith(comparator)
        directories + files
    }

/** 由存储根目录到目标目录之间的祖先链（不含目标自身），供本地路径跳转后的“上一级”使用。 */
private fun buildLocalAncestors(storageRoot: File, target: File): List<DocumentFile> {
    val rootPath = runCatching { storageRoot.canonicalFile.absolutePath }.getOrElse { storageRoot.absolutePath }
    val ancestors = ArrayDeque<File>()
    var cursor = target.parentFile
    var guard = 0
    while (cursor != null && guard++ < 128) {
        val canonical = runCatching { cursor.canonicalFile }.getOrNull() ?: break
        val path = canonical.absolutePath
        if (!(path == rootPath || path.startsWith(rootPath + File.separator))) break
        ancestors.addFirst(canonical)
        if (path == rootPath) break
        cursor = canonical.parentFile
    }
    return ancestors.map { DocumentFile.fromFile(it) }
}

private suspend fun copyInto(
    source: DocumentFile,
    destination: DocumentFile,
    context: Context,
    budget: CopyBudget,
    ancestorDirectories: MutableSet<String> = mutableSetOf(),
    depth: Int = 0,
): DocumentFile {
    currentCoroutineContext().ensureActive()
    require(depth <= MAX_COPY_DEPTH) { "目录层级超过 $MAX_COPY_DEPTH 层，已停止复制" }
    require(source.exists() && source.canRead()) { "无法读取 ${source.name ?: "源文件"}" }
    require(destination.exists() && destination.isDirectory && destination.canWrite()) { "目标目录不可写" }
    budget.entries++
    require(budget.entries <= MAX_COPY_ENTRIES) { "复制内容超过 $MAX_COPY_ENTRIES 个条目上限" }
    if (!source.isDirectory) {
        val reportedSize = source.length()
        require(reportedSize < 0L || reportedSize <= MAX_COPY_BYTES) { "单个文件超过 2 GB 复制上限" }
    }

    val directoryIdentity = if (source.isDirectory) sourceIdentity(source) else null
    if (directoryIdentity != null) {
        require(ancestorDirectories.add(directoryIdentity)) { "检测到循环目录引用，已停止递归复制" }
    }
    val target = try {
        if (source.isDirectory) {
            destination.createDirectory(uniqueName(destination, source.name ?: "文件夹")) ?: error("无法创建目标目录")
        } else {
            destination.createFile(source.type ?: mimeForName(source.name.orEmpty()), uniqueName(destination, source.name ?: "未命名")) ?: error("无法创建目标文件")
        }
    } catch (failure: Throwable) {
        directoryIdentity?.let { ancestorDirectories.remove(it) }
        throw failure
    }

    try {
        if (source.isDirectory) {
            val children = source.listFiles()
            for (child in children) {
                currentCoroutineContext().ensureActive()
                copyInto(child, target, context, budget, ancestorDirectories, depth + 1)
            }
        } else {
            val input = context.contentResolver.openInputStream(source.uri) ?: error("无法读取 ${source.name}")
            val output = context.contentResolver.openOutputStream(target.uri, "w") ?: error("无法写入 ${target.name}")
            input.use { inStream -> output.use { outStream ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = inStream.read(buffer)
                    if (read < 0) break
                    if (read > 0) {
                        require(budget.bytes <= MAX_COPY_BYTES - read.toLong()) { "复制总大小超过 2 GB 上限" }
                        outStream.write(buffer, 0, read)
                        budget.bytes += read.toLong()
                    }
                }
                outStream.flush()
            } }
        }
        return target
    } catch (failure: Throwable) {
        val cleaned = deleteTree(target)
        if (!cleaned) throw IllegalStateException("复制失败，且部分目标内容未能清理，请检查目标目录", failure)
        throw failure
    } finally {
        directoryIdentity?.let { ancestorDirectories.remove(it) }
    }
}

private fun sourceIdentity(source: DocumentFile): String = if (source.uri.scheme == "file") {
    runCatching { File(source.uri.path!!).canonicalPath }.getOrElse { source.uri.toString() }
} else source.uri.toString()

private fun deleteTree(file: DocumentFile): Boolean {
    var complete = true
    if (file.isDirectory) {
        val children = runCatching { file.listFiles().toList() }.getOrElse { emptyList() }
        children.forEach { child -> if (!deleteTree(child)) complete = false }
    }
    val deleted = runCatching { !file.exists() || file.delete() }.getOrDefault(false)
    return complete && deleted
}

private fun isSameOrDescendant(source: DocumentFile, destination: DocumentFile, context: Context): Boolean {
    if (source.uri == destination.uri) return true
    val sourceFile = if (source.uri.scheme == "file") runCatching { File(source.uri.path!!).canonicalFile }.getOrNull() else null
    val destinationFile = if (destination.uri.scheme == "file") runCatching { File(destination.uri.path!!).canonicalFile }.getOrNull() else null
    if (sourceFile != null && destinationFile != null) {
        val root = sourceFile.path.trimEnd(File.separatorChar)
        val child = destinationFile.path
        return child == root || child.startsWith(root + File.separator)
    }
    fun documentId(file: DocumentFile): String? = runCatching {
        when {
            DocumentsContract.isDocumentUri(context, file.uri) -> DocumentsContract.getDocumentId(file.uri)
            DocumentsContract.isTreeUri(file.uri) -> DocumentsContract.getTreeDocumentId(file.uri)
            else -> null
        }
    }.getOrNull()
    val sourceId = documentId(source) ?: return false
    val destinationId = documentId(destination) ?: return false
    val sourceVolume = sourceId.substringBefore(':')
    val destinationVolume = destinationId.substringBefore(':')
    if (!sourceId.contains(':') || sourceVolume != destinationVolume) return false
    val sourcePath = sourceId.substringAfter(':').trim('/').trimEnd('/')
    val destinationPath = destinationId.substringAfter(':').trim('/')
    if (sourcePath.isEmpty()) return true
    return destinationPath == sourcePath || destinationPath.startsWith("$sourcePath/")
}

private fun uniqueName(parent: DocumentFile, wanted: String): String {
    if (!parent.findFile(wanted).let { it?.exists() == true }) return wanted
    val dot = wanted.lastIndexOf('.')
    val base = if (dot > 0) wanted.substring(0, dot) else wanted
    val ext = if (dot > 0) wanted.substring(dot) else ""
    for (i in 1..999) {
        val candidate = "$base ($i)$ext"
        if (parent.findFile(candidate)?.exists() != true) return candidate
    }
    return "${System.currentTimeMillis()}_$wanted"
}

private fun mimeForName(name: String): String = when (name.substringAfterLast('.', "").lowercase(Locale.getDefault())) {
    "txt", "log", "md", "markdown", "json", "xml", "csv", "kt", "java", "js", "ts", "html", "css" -> "text/plain"
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "webp" -> "image/webp"
    "pdf" -> "application/pdf"
    "zip" -> "application/zip"
    else -> "application/octet-stream"
}

private data class BrowserVisual(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val badgeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val badgeColor: Color,
)

private fun browserVisualFor(category: BrowserFileCategory): BrowserVisual = when (category) {
    BrowserFileCategory.DIRECTORY -> BrowserVisual(Icons.Default.Folder, Icons.Default.Folder, Color(0xFF3F7CBF))
    BrowserFileCategory.IMAGE -> BrowserVisual(Icons.Default.Image, Icons.Default.Image, Color(0xFF7C5CBF))
    BrowserFileCategory.VIDEO -> BrowserVisual(Icons.Default.PlayCircle, Icons.Default.PlayCircle, Color(0xFFD9534F))
    BrowserFileCategory.AUDIO -> BrowserVisual(Icons.Default.MusicNote, Icons.Default.MusicNote, Color(0xFF2E9E6B))
    BrowserFileCategory.ARCHIVE -> BrowserVisual(Icons.Default.FolderOpen, Icons.Default.Archive, Color(0xFFC77C1E))
    BrowserFileCategory.APK -> BrowserVisual(Icons.Default.Storage, Icons.Default.Storage, Color(0xFF1F8A9E))
    BrowserFileCategory.DOCUMENT -> BrowserVisual(Icons.Default.Description, Icons.Default.Description, Color(0xFF3B78C9))
    BrowserFileCategory.CODE -> BrowserVisual(Icons.Default.Code, Icons.Default.Code, Color(0xFF5B65C9))
    BrowserFileCategory.FONT -> BrowserVisual(Icons.Default.TextFields, Icons.Default.TextFields, Color(0xFF8A5AA8))
    BrowserFileCategory.OTHER -> BrowserVisual(Icons.Default.InsertDriveFile, Icons.Default.InsertDriveFile, Color(0xFF6B7280))
}

/**
 * 列表/网格里的文件图标：统一圆角底托 + 类型角标。
 * 图片优先用 Coil 缩略图，解码失败或加载中回落为图片图标；角标使用高对比纯白色图标。
 */
@Composable
private fun BrowserThumb(
    file: DocumentFile,
    isDir: Boolean,
    size: Dp,
    tint: Color,
) {
    val category = classifyBrowserFile(file.name, isDir)
    val visual = browserVisualFor(category)
    val tileShape = RoundedCornerShape(11.dp)
    val tileBackground = if (isDir) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    val iconTint = if (isDir) MaterialTheme.colorScheme.primary else tint
    Box(Modifier.size(size)) {
        if (category == BrowserFileCategory.IMAGE) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val px = (size.value * 3).toInt().coerceAtLeast(96)
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context).data(file.uri).size(px, px).build(),
                contentDescription = null,
                imageLoader = AppImageLoader.get(context),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(tileShape),
                loading = {
                    Box(Modifier.fillMaxSize().background(tileBackground), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Image, null, tint = iconTint.copy(alpha = 0.6f), modifier = Modifier.size(size * 0.56f))
                    }
                },
                error = {
                    Box(Modifier.fillMaxSize().background(tileBackground), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Image, null, tint = iconTint.copy(alpha = 0.6f), modifier = Modifier.size(size * 0.56f))
                    }
                },
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().clip(tileShape).background(tileBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    visual.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(size * 0.56f),
                )
            }
        }
        if (category != BrowserFileCategory.DIRECTORY && category != BrowserFileCategory.OTHER) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.46f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(visual.badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    visual.badgeIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.29f),
                )
            }
        }
    }
}

private fun loadBrowserBookmarks(context: Context): List<BrowserBookmark> =
    decodeBrowserBookmarks(
        context.getSharedPreferences("file_browser", Context.MODE_PRIVATE).getString("bookmarks_v1", null)
    )

private fun documentForBookmark(context: Context, bookmark: BrowserBookmark): DocumentFile? {
    val uri = runCatching { Uri.parse(bookmark.uri) }.getOrNull() ?: return null
    return runCatching {
        when (uri.scheme) {
            "file" -> uri.path?.let { DocumentFile.fromFile(File(it)) }
            "content" -> {
                val tree = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
                    ?.takeIf { it.exists() && it.isDirectory && it.canRead() }
                tree ?: runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
                    ?.takeIf { it.exists() && it.isDirectory && it.canRead() }
            }
            else -> null
        }
    }.getOrNull()
}

private fun loadBrowserRoot(context: Context): Uri? = context.getSharedPreferences("file_browser", Context.MODE_PRIVATE).getString("root", null)?.let(Uri::parse)
private fun saveBrowserRoot(context: Context, uri: Uri) = context.getSharedPreferences("file_browser", Context.MODE_PRIVATE).edit().putString("root", uri.toString()).apply()
private fun bytesText(bytes: Long): String = when {
    bytes < 1024 -> "${bytes} B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024L * 1024L -> "${bytes / (1024 * 1024)} MB"
    else -> String.format(Locale.getDefault(), "%.1f GB", bytes.toDouble() / (1024 * 1024 * 1024))


}

private fun fileTimeText(time: Long): String =
    if (time <= 0L) "时间未知" else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(time))
