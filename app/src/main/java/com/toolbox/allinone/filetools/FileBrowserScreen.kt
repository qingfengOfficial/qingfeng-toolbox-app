package com.toolbox.allinone.filetools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.qfMotionLanguage
import com.toolbox.allinone.ui.theme.QfEmptyState

private enum class PaneId { LEFT, RIGHT }

private data class BrowserEntry(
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

private data class PaneState(
    val root: DocumentFile?,
    val current: DocumentFile?,
    val stack: List<DocumentFile> = emptyList(),
    val entries: List<BrowserEntry> = emptyList(),
    val selected: Set<String> = emptySet(),
    val sortMode: String = "name",
    val ascending: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FileBrowserScreen(navController: NavController) {
    val context = LocalContext.current
    // MT 式全盘访问：有"所有文件访问"权限时直接用存储根目录（免 SAF 授权）
    var allFilesGranted by remember {
        mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager())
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

    var left by remember(initialRoot) { mutableStateOf(PaneState(initialRoot, initialRoot)) }
    var right by remember(initialRoot) { mutableStateOf(PaneState(initialRoot, initialRoot)) }
    var activePane by remember { mutableStateOf(PaneId.LEFT) }
    var gridMode by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var propertyVisible by remember { mutableStateOf(false) }
    var propertyTarget by remember { mutableStateOf<FileBrowserTools.FileProperty?>(null) }
    var zipTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var showZipMenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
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

    val allFilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // Permission settings may grant MANAGE_EXTERNAL_STORAGE without recreating this screen.
        allFilesGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        if (allFilesGranted) {
            val root = DocumentFile.fromFile(Environment.getExternalStorageDirectory())
            left = PaneState(root, root)
            right = PaneState(root, root)
            activePane = PaneId.LEFT
        }
        refreshToken++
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

    LaunchedEffect(left.current, left.sortMode, left.ascending, refreshToken) {
        left = left.copy(entries = listEntries(left.current, left.sortMode, left.ascending))
    }
    LaunchedEffect(right.current, right.sortMode, right.ascending, refreshToken) {
        right = right.copy(entries = listEntries(right.current, right.sortMode, right.ascending))
    }

    val active = if (activePane == PaneId.LEFT) left else right

    fun updatePane(pane: PaneId, next: PaneState) {
        if (pane == PaneId.LEFT) left = next else right = next
    }

    fun goUp(pane: PaneId) {
        val state = if (pane == PaneId.LEFT) left else right
        if (state.stack.isNotEmpty()) {
            updatePane(pane, state.copy(current = state.stack.last(), stack = state.stack.dropLast(1), selected = emptySet()))
        }
    }

    fun openEntry(pane: PaneId, entry: BrowserEntry) {
        val state = if (pane == PaneId.LEFT) left else right
        if (entry.isDir) {
            updatePane(pane, state.copy(current = entry.file, stack = state.stack + listOfNotNull(state.current), selected = emptySet()))
        } else {
            // 把当前目录里的图片登记给全屏看图页，供左右切换；非图片保持原行为。
            if (ImageMeta.isImageName(entry.file.name)) {
                val images = state.entries
                    .map { it.file }
                    .filter { !it.isDirectory && ImageMeta.isImageName(it.name) }
                ImageGalleryStore.set(
                    images.map { GalleryImage(it.uri, it.name ?: "图片") }
                )
            }
            navController.navigate(FileViewerRoute.create(entry.file.uri))
        }
    }

    fun toggleSelection(pane: PaneId, uri: String) {
        val state = if (pane == PaneId.LEFT) left else right
        val next = if (uri in state.selected) state.selected - uri else state.selected + uri
        updatePane(pane, state.copy(selected = next))
        activePane = pane
    }

    fun selectAll(pane: PaneId) {
        val state = if (pane == PaneId.LEFT) left else right
        updatePane(pane, state.copy(selected = state.entries.map { it.file.uri.toString() }.toSet()))
        activePane = pane
    }

    fun clearSelection() {
        left = left.copy(selected = emptySet())
        right = right.copy(selected = emptySet())
    }

    fun selectedFiles(pane: PaneId): List<DocumentFile> {
        val state = if (pane == PaneId.LEFT) left else right
        return state.entries.map { it.file }.filter { it.uri.toString() in state.selected }
    }

    fun swapPaneDirectories() {
        val newLeft = left.copy(current = right.current, stack = right.stack, selected = emptySet(), entries = right.entries)
        val newRight = right.copy(current = left.current, stack = left.stack, selected = emptySet(), entries = left.entries)
        left = newLeft
        right = newRight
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

    suspend fun performCompress(pane: PaneId) {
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
        val compressionResult = runCatching {
            val actualName = uniqueName(targetDir, defaultName)
            val target = targetDir.createFile("application/zip", actualName) ?: error("无法创建压缩文件")
            val completed = FileBrowserTools.compressToZip(context, sources, target.uri)
            if (!completed) target.delete()
            completed
        }
        val ok = compressionResult.getOrDefault(false)
        busy = false
        status = compressionResult.exceptionOrNull()?.let { "压缩失败：${it.message ?: "未知错误"}" }
            ?: if (ok) "已压缩 ${sources.size} 项到 $defaultName" else "压缩失败，已清理未完成的压缩文件"
        refreshToken++
    }

    suspend fun performExtract(pane: PaneId, zipFile: DocumentFile) {
        val paneState = if (pane == PaneId.LEFT) left else right
        val targetDir = paneState.current ?: return
        busy = true
        val folderName = uniqueName(targetDir, (zipFile.name ?: "解压").substringBeforeLast('.').ifBlank { "解压" })
        val outDir = targetDir.createDirectory(folderName)
        val ok = outDir != null && FileBrowserTools.decompressZip(context, zipFile.uri, outDir)
        if (!ok) outDir?.delete()
        busy = false
        status = if (ok) "已解压到 $folderName/" else "解压失败：文件可能已损坏或没有写入权限，未完成目录已清理"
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
        if (paneState.selected.isNotEmpty()) {
            clearSelection()
        } else if (paneState.stack.isNotEmpty()) {
            goUp(activePane)
        } else {
            navController.popBackStack()
        }
    }

    if (searchActive) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜索当前目录文件…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        { IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Clear, null) } }
                    } else null
                )
                IconButton(onClick = { searchActive = false; searchQuery = "" }) { Icon(Icons.Default.Close, "关闭搜索") }
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("双窗口文件浏览", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") }
                },
                actions = {
                    IconButton(onClick = { gridMode = !gridMode }) {
                        Icon(if (gridMode) Icons.Default.ViewList else Icons.Default.GridView, "切换列表")
                    }
                    IconButton(onClick = { refreshToken++ }) { Icon(Icons.Default.Refresh, "刷新") }
                    IconButton(onClick = { searchActive = true }) { Icon(Icons.Default.Search, "搜索") }
                    IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.MoreVert, "更多") }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("全选当前窗口") }, leadingIcon = { Icon(Icons.Default.SelectAll, null) }, onClick = { selectAll(activePane); showMenu = false })
                        DropdownMenuItem(text = { Text("清除选择") }, leadingIcon = { Icon(Icons.Default.Clear, null) }, onClick = { clearSelection(); showMenu = false })
                        DropdownMenuItem(text = { Text("交换双窗口") }, leadingIcon = { Icon(Icons.Default.SwapHoriz, null) }, onClick = { swapPaneDirectories(); showMenu = false })
                        DropdownMenuItem(text = { Text("重新选择根目录") }, leadingIcon = { Icon(Icons.Default.Storage, null) }, onClick = { showMenu = false; chooseRoot.launch(null) })
                    }
                },
            )
        },
        bottomBar = {
            FileOperationBar(
                selectedCount = active.selected.size,
                onCopy = {
                    scope.launch { performCopy(activePane, cut = false) }
                },
                onMove = {
                    val source = activePane
                    scope.launch { performCopy(source, cut = true) }
                },
                onDelete = {
                    deletePane = activePane
                    showDeleteConfirm = selectedFiles(activePane).isNotEmpty()
                },
                onRename = {
                    selectedFiles(activePane).firstOrNull()?.let {
                        dialogValue = it.name.orEmpty()
                        showRename = true
                    }
                },
                onShare = {
                    scope.launch { performShare(activePane) }
                },
                onCompress = {
                    scope.launch { performCompress(activePane) }
                },
                onProperty = {
                    scope.launch { showProperty(activePane) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            status?.let { msg ->
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        IconButton(onClick = { status = null }) { Icon(Icons.Default.Clear, "关闭提示") }
                    }
                }
            }
            if (left.root == null || right.root == null) {
                if (!allFilesGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    AllFilesPermissionCard(
                        onGrant = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                allFilesLauncher.launch(intent)
                            }.onFailure {
                                allFilesLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            }
                        },
                        onPickFolder = { chooseRoot.launch(null) },
                    )
                } else {
                    RootPickerCard(onPick = { chooseRoot.launch(null) })
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            FilePane(
                                paneId = PaneId.LEFT,
                                state = left,
                                active = activePane == PaneId.LEFT,
                                gridMode = gridMode,
                                showSystemQuickNav = allFilesGranted,
                                onActivate = { activePane = PaneId.LEFT },
                                onBack = { goUp(PaneId.LEFT) },
                                onOpen = { openEntry(PaneId.LEFT, it) },
                                onLongClick = {
                                if (it.file.name.orEmpty().endsWith(".zip", ignoreCase = true)) {
                                    activePane = PaneId.LEFT
                                    zipTarget = it.file
                                    showZipMenu = true
                                } else {
                                    toggleSelection(PaneId.LEFT, it.file.uri.toString())
                                }
                            },
                                searchQuery = if (activePane == PaneId.LEFT) searchQuery else "",
                                onSort = { mode, asc -> left = left.copy(sortMode = mode, ascending = asc) },
                                onNewFolder = { showCreateFolder = true; dialogValue = ""; activePane = PaneId.LEFT },
                                onNewFile = { showCreateFile = true; dialogValue = ""; activePane = PaneId.LEFT },
                                onSelectAll = { selectAll(PaneId.LEFT) },
                                onQuickNav = { dir ->
                                    left = left.copy(current = dir, stack = emptyList(), selected = emptySet())
                                    refreshToken++
                                },
                            )
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            FilePane(
                                paneId = PaneId.RIGHT,
                                state = right,
                                active = activePane == PaneId.RIGHT,
                                gridMode = gridMode,
                                showSystemQuickNav = allFilesGranted,
                                onActivate = { activePane = PaneId.RIGHT },
                                onBack = { goUp(PaneId.RIGHT) },
                                onOpen = { openEntry(PaneId.RIGHT, it) },
                                onLongClick = {
                                if (it.file.name.orEmpty().endsWith(".zip", ignoreCase = true)) {
                                    activePane = PaneId.RIGHT
                                    zipTarget = it.file
                                    showZipMenu = true
                                } else {
                                    toggleSelection(PaneId.RIGHT, it.file.uri.toString())
                                }
                            },
                                searchQuery = if (activePane == PaneId.RIGHT) searchQuery else "",
                                onSort = { mode, asc -> right = right.copy(sortMode = mode, ascending = asc) },
                                onNewFolder = { showCreateFolder = true; dialogValue = ""; activePane = PaneId.RIGHT },
                                onNewFile = { showCreateFile = true; dialogValue = ""; activePane = PaneId.RIGHT },
                                onSelectAll = { selectAll(PaneId.RIGHT) },
                                onQuickNav = { dir ->
                                    right = right.copy(current = dir, stack = emptyList(), selected = emptySet())
                                    refreshToken++
                                },
                            )
                        }
                    }
                }
            }
        }

    if (showDeleteConfirm) {
        val count = selectedFiles(deletePane).size
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除") },
            text = { Text("将永久删除选中的 $count 项。此操作无法从回收站恢复，是否继续？") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    scope.launch { performDelete(deletePane) }
                }) { Text("永久删除", color = MaterialTheme.colorScheme.error) }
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

    zipTarget?.let { zipFile ->
        DropdownMenu(expanded = showZipMenu, onDismissRequest = { showZipMenu = false }) {
            DropdownMenuItem(
                text = { Text("解压到当前目录") },
                leadingIcon = { Icon(Icons.Default.Unarchive, null) },
                onClick = {
                    showZipMenu = false
                    scope.launch { performExtract(activePane, zipFile) }
                }
            )
            DropdownMenuItem(
                text = { Text("属性") },
                leadingIcon = { Icon(Icons.Default.Info, null) },
                onClick = {
                    showZipMenu = false
                    scope.launch { showProperty(activePane) }
                }
            )
        }
    }

    if (propertyVisible) {
        FilePropertyDialog(
            property = propertyTarget,
            onDismiss = { propertyVisible = false }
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
}

@Composable
private fun AllFilesPermissionCard(onGrant: () -> Unit, onPickFolder: () -> Unit) {
    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("开启所有文件访问", fontWeight = FontWeight.Bold)
                    Text("浏览整个存储需要系统授权，需要系统授权", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.LockOpen, null)
                Spacer(Modifier.width(6.dp))
                Text("开启全部文件访问")
            }
            androidx.compose.material3.OutlinedButton(onClick = onPickFolder, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.FolderOpen, null)
                Spacer(Modifier.width(6.dp))
                Text("仅选择一个文件夹")
            }
            Text("可选择完整存储访问，或只授权某个文件夹；双栏都能独立浏览和互相复制。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RootPickerCard(onPick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.FolderOpen, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text("双窗口文件管理器", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("双窗口、目录管理、批量选择、复制移动、重命名和分享", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        Button(onClick = onPick) { Text("选择存储目录") }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilePane(
    paneId: PaneId,
    state: PaneState,
    active: Boolean,
    gridMode: Boolean,
    showSystemQuickNav: Boolean,
    searchQuery: String = "",
    onActivate: () -> Unit,
    onBack: () -> Unit,
    onOpen: (BrowserEntry) -> Unit,
    onLongClick: (BrowserEntry) -> Unit,
    onSort: (String, Boolean) -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onSelectAll: () -> Unit,
    onQuickNav: (DocumentFile) -> Unit = {},
) {
    val motion = qfMotionLanguage()
    var showSort by remember { mutableStateOf(false) }
    var showPaneMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var typeFilter by remember(state.current) { mutableStateOf("全部") }
    var showHidden by remember(state.current) { mutableStateOf(false) }
    var displayLimit by remember(state.current?.uri?.toString(), typeFilter, showHidden, searchQuery) { mutableStateOf(200) }
    Column(
        Modifier.fillMaxSize().background(if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)).combinedClickable(onClick = onActivate, onLongClick = onActivate),
    ) {
        Surface(
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val breadcrumb = (state.stack.mapNotNull { it.name } + listOfNotNull(state.current?.name)).joinToString(" / ").ifBlank { "存储根目录" }
            Row(
                Modifier.fillMaxWidth().padding(start = 7.dp, end = 3.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (paneId == PaneId.LEFT) Icons.Default.ViewList else Icons.Default.GridView, null, Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    if (paneId == PaneId.LEFT) "左" else "右",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(4.dp))
                Text(breadcrumb, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (state.selected.isNotEmpty()) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50)) {
                        Text("${state.selected.size}", modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Text("${state.entries.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onBack, modifier = Modifier.size(26.dp)) { Icon(Icons.Default.ArrowBack, "上一级", Modifier.size(16.dp)) }
                Box {
                    IconButton(onClick = { showPaneMenu = true }, modifier = Modifier.size(26.dp)) { Icon(Icons.Default.MoreVert, "窗口操作", Modifier.size(16.dp)) }
                    DropdownMenu(expanded = showPaneMenu, onDismissRequest = { showPaneMenu = false }) {
                        DropdownMenuItem(text = { Text("新建文件夹") }, leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) }, onClick = { showPaneMenu = false; onNewFolder() })
                        DropdownMenuItem(text = { Text("新建文件") }, leadingIcon = { Icon(Icons.Default.Description, null) }, onClick = { showPaneMenu = false; onNewFile() })
                        DropdownMenuItem(text = { Text("排序") }, leadingIcon = { Icon(Icons.Default.ArrowDropDown, null) }, onClick = { showPaneMenu = false; showSort = true })
                        DropdownMenuItem(text = { Text("全选") }, leadingIcon = { Icon(Icons.Default.SelectAll, null) }, onClick = { showPaneMenu = false; onSelectAll() })
                    }
                }
            }
        }

        if (state.stack.isEmpty() && showSystemQuickNav) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickNavChip("存储", Icons.Default.Storage) { onQuickNav(DocumentFile.fromFile(Environment.getExternalStorageDirectory())) }
                QuickNavChip("下载", Icons.Default.Download) {
                    val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    onQuickNav(DocumentFile.fromFile(dl))
                }
                QuickNavChip("图片", Icons.Default.Image) {
                    val pic = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                    onQuickNav(DocumentFile.fromFile(pic))
                }
                QuickNavChip("音乐", Icons.Default.MusicNote) {
                    val mus = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                    onQuickNav(DocumentFile.fromFile(mus))
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("筛选", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box {
                FilterChip(
                    selected = typeFilter != "全部",
                    onClick = { showFilterMenu = true },
                    label = { Text(typeFilter, style = MaterialTheme.typography.labelSmall) },
                )
                DropdownMenu(expanded = showFilterMenu, onDismissRequest = { showFilterMenu = false }) {
                    listOf("全部", "图片", "视频", "音频", "文档", "压缩包", "安装包", "代码", "字体").forEach { filter ->
                        DropdownMenuItem(
                            text = { Text(filter) },
                            onClick = { typeFilter = filter; showFilterMenu = false },
                        )
                    }
                }
            }
            FilterChip(
                selected = showHidden,
                onClick = { showHidden = !showHidden },
                label = { Text("隐藏项", style = MaterialTheme.typography.labelSmall) },
            )
        }

        // Render in chunks so a very large directory does not compose thousands of rows at once.
        // The directory metadata is still loaded for sorting/select-all, but the visible UI is bounded.
        val visibleEntries = state.entries.asSequence().filter { entry ->
            val name = entry.file.name.orEmpty()
            val hidden = name.startsWith(".")
            val queryMatches = searchQuery.isBlank() || name.contains(searchQuery, ignoreCase = true)
            val typeMatches = entry.isDir || matchesBrowserType(name, typeFilter)
            queryMatches && typeMatches && (showHidden || !hidden)
        }.take(displayLimit + 1).toList()
        val hasMoreEntries = visibleEntries.size > displayLimit
        val renderedEntries = visibleEntries.take(displayLimit)

        if (renderedEntries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
                QfEmptyState(
                    title = if (searchQuery.isBlank()) "空目录" else "无匹配文件",
                    message = if (searchQuery.isBlank()) "这里还没有文件，可以从右下角新建或从其他应用发送。" else "换个关键词，或清空搜索与类型筛选后再看。",
                    icon = Icons.Default.Folder,
                )
            }
        } else if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                gridItems(
                    renderedEntries,
                    key = { it.file.uri.toString() },
                    contentType = { if (it.isDir) "directory-card" else "file-card" }
                ) { entry ->
                    val isSelected = entry.file.uri.toString() in state.selected
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .animateItem(
                                fadeInSpec = tween(motion.itemEnterMs, easing = motion.enterEasing()),
                                fadeOutSpec = tween((motion.itemEnterMs * motion.exitRatio).toInt().coerceAtLeast(70)),
                                placementSpec = spring(dampingRatio = motion.springDamping, stiffness = motion.springStiffness),
                            )
                            .combinedClickable(
                                onClick = { onActivate(); onOpen(entry) },
                                onLongClick = { onActivate(); onLongClick(entry) }
                            ),
                        shape = RoundedCornerShape(15.dp),
                        color = androidx.compose.animation.animateColorAsState(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            label = "file-grid-selection"
                        ).value,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                    ) {
                        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                BrowserThumb(
                                    file = entry.file,
                                    isDir = entry.isDir,
                                    size = 42.dp,
                                    tint = if (entry.isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                )
                                if (isSelected) Icon(Icons.Default.CheckCircle, "已选择", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(entry.file.name ?: "未命名", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (entry.isDir) "文件夹 · ${fileTimeText(entry.file.lastModified())}"
                                    else "${bytesText(entry.file.length())} · ${fileTimeText(entry.file.lastModified())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 10.dp)) {
                items(
                    renderedEntries,
                    key = { it.file.uri.toString() },
                    contentType = { if (it.isDir) "directory-row" else "file-row" }
                ) { entry ->
                    val isSelected = entry.file.uri.toString() in state.selected
                    ListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                            .animateItem(
                                fadeInSpec = tween(motion.itemEnterMs, easing = motion.enterEasing()),
                                fadeOutSpec = tween((motion.itemEnterMs * motion.exitRatio).toInt().coerceAtLeast(70)),
                                placementSpec = spring(dampingRatio = motion.springDamping, stiffness = motion.springStiffness),
                            )
                            .background(
                                androidx.compose.animation.animateColorAsState(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    label = "file-row-selection"
                                ).value,
                                RoundedCornerShape(13.dp)
                            )
                            .combinedClickable(onClick = { onActivate(); onOpen(entry) }, onLongClick = { onActivate(); onLongClick(entry) }),
                        leadingContent = {
                            BrowserThumb(
                                file = entry.file,
                                isDir = entry.isDir,
                                size = 40.dp,
                                tint = if (entry.isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        headlineContent = { Text(entry.file.name ?: "未命名", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(
                                if (entry.isDir) "文件夹 · ${fileTimeText(entry.file.lastModified())}"
                                else "${bytesText(entry.file.length())} · ${entry.file.type ?: "未知"} · ${fileTimeText(entry.file.lastModified())}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingContent = { if (isSelected) Icon(Icons.Default.Check, "已选择", tint = MaterialTheme.colorScheme.primary) },
                    )
                }
            }
        }
        if (hasMoreEntries) {
            TextButton(
                onClick = { displayLimit += 200 },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text("继续显示后续文件（每次 200 项）")
            }
        }

        DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
            DropdownMenuItem(text = { Text("名称 A-Z") }, onClick = { onSort("name", true); showSort = false })
            DropdownMenuItem(text = { Text("名称 Z-A") }, onClick = { onSort("name", false); showSort = false })
            DropdownMenuItem(text = { Text("大小从小到大") }, onClick = { onSort("size", true); showSort = false })
            DropdownMenuItem(text = { Text("大小从大到小") }, onClick = { onSort("size", false); showSort = false })
            DropdownMenuItem(text = { Text("类型") }, onClick = { onSort("type", true); showSort = false })
        }
    }
}

@Composable
private fun FileOperationBar(
    selectedCount: Int,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onCompress: () -> Unit,
    onProperty: () -> Unit,
) {
    Surface(shadowElevation = 6.dp) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OperationItem(Icons.Default.ContentCopy, "复制", selectedCount > 0, onCopy)
            OperationItem(Icons.Default.ContentCut, "移动", selectedCount > 0, onMove)
            OperationItem(Icons.Default.Delete, "删除", selectedCount > 0, onDelete)
            OperationItem(Icons.Default.Edit, "重命名", selectedCount == 1, onRename)
            OperationItem(Icons.Default.Share, "分享", selectedCount == 1, onShare)
            OperationItem(Icons.Default.Archive, "压缩", selectedCount > 0, onCompress)
            OperationItem(Icons.Default.Info, "属性", selectedCount == 1, onProperty)
        }
    }
}

@Composable
private fun OperationItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.widthIn(min = 58.dp), contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun QuickNavChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        onClick = onClick,
    ) {
        Row(
            Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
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
        text = { OutlinedTextField(value, onValueChange, singleLine = true, label = { Text(label) }, modifier = Modifier.fillMaxWidth()) },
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
        "压缩包" -> ext in setOf("zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz")
        "安装包" -> ext in setOf("apk", "apks", "xapk", "obb")
        "代码" -> ext in setOf("kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "html", "css", "scss", "json", "xml", "yaml", "yml", "toml", "gradle", "sh", "c", "cpp", "h", "hpp", "sql")
        "字体" -> ext in setOf("ttf", "otf", "woff", "woff2")
        else -> true
    }
}

private suspend fun listEntries(dir: DocumentFile?, sortMode: String, ascending: Boolean): List<BrowserEntry> =
    withContext(Dispatchers.IO) {
        if (dir == null || !dir.isDirectory) return@withContext emptyList()
        val values = dir.listFiles().map { BrowserEntry(it, it.isDirectory) }
        val collator = Collator.getInstance(Locale.getDefault())
        fun compareEntries(a: BrowserEntry, b: BrowserEntry): Int = when (sortMode) {
            "size" -> a.file.length().compareTo(b.file.length()).takeIf { it != 0 }
                ?: collator.compare(a.file.name.orEmpty(), b.file.name.orEmpty())
            "type" -> collator.compare(a.file.type.orEmpty(), b.file.type.orEmpty()).takeIf { it != 0 }
                ?: collator.compare(a.file.name.orEmpty(), b.file.name.orEmpty())
            else -> collator.compare(a.file.name.orEmpty(), b.file.name.orEmpty())
        }
        val directories = values.filter { it.isDir }.sortedWith { a, b -> compareEntries(a, b) }
        val files = values.filterNot { it.isDir }.sortedWith { a, b -> compareEntries(a, b) }
        (if (ascending) directories else directories.reversed()) + (if (ascending) files else files.reversed())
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

/**
 * 列表/网格里的文件图标：图片用 Coil 生成 40dp 级缩略图，其它类型保持原图标。
 * 解码失败或目录时回落为图标，不出现空白块。
 */
@Composable
private fun BrowserThumb(
    file: DocumentFile,
    isDir: Boolean,
    size: Dp,
    tint: Color,
) {
    if (!isDir && ImageMeta.isImageName(file.name)) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val px = (size.value * 3).toInt().coerceAtLeast(96)
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context).data(file.uri).size(px, px).build(),
            contentDescription = null,
            imageLoader = AppImageLoader.get(context),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(RoundedCornerShape(8.dp)),
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Image, null, tint = tint.copy(alpha = 0.5f), modifier = Modifier.size(size * 0.6f))
                }
            },
            error = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Image, null, tint = tint.copy(alpha = 0.5f), modifier = Modifier.size(size * 0.6f))
                }
            },
        )
    } else {
        Icon(
            if (isDir) Icons.Default.Folder else iconForFile(file),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.72f),
        )
    }
}

private fun iconForFile(file: DocumentFile): androidx.compose.ui.graphics.vector.ImageVector {
    val name = file.name.orEmpty().lowercase(Locale.getDefault())
    val ext = name.substringAfterLast('.', "")
    return when (ext) {
        "zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz" -> Icons.Default.FolderOpen
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif" -> Icons.Default.Image
        "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "mid", "midi" -> Icons.Default.MusicNote
        "mp4", "mkv", "avi", "mov", "webm", "m4v", "3gp", "ts" -> Icons.Default.PlayCircle
        "apk", "aab", "obb" -> Icons.Default.Storage
        "txt", "md", "json", "xml", "kt", "java", "js", "ts", "html", "css", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "epub" -> Icons.Default.Description
        else -> Icons.Default.InsertDriveFile
    }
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
