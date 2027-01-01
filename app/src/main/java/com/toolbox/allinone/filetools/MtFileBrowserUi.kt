package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfDropdownMenu
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.basic.MochiTextField

/** 文件列表行在 UI 层的数据，与 DocumentFile 解耦，便于双窗口预览与真实页面共用同一套渲染。 */
internal data class MtFileRowUi(
    val name: String,
    val isDir: Boolean,
    val time: String,
    val size: String = "",
    val selected: Boolean = false,
)

internal data class MtFileVisual(
    val icon: ImageVector,
    val tile: Color,
)

private val MtDividerEdge = Color(0xFF9D9D9D)
private val MtDividerFade = Color(0xFFEAEAEA)
private val MtFolderTile = Color(0xFF252525)
private val MtAccentBlue = Color(0xFF1E88E5)
private val MtTileDoc = Color(0xFF3F5FB0)
private val MtTileArchive = Color(0xFF7B5448)
private val MtTileImage = Color(0xFF7B3FA0)
private val MtTileVideo = Color(0xFFC62828)
private val MtTileAudio = Color(0xFF00838F)
private val MtTileCode = Color(0xFF00695C)
private val MtTileFont = Color(0xFF6A1B9A)
private val MtTileApk = Color(0xFF2E7D32)
private val MtTileOther = Color(0xFF616161)

internal fun mtFileVisual(name: String, isDir: Boolean): MtFileVisual {
    if (isDir) return MtFileVisual(Icons.Default.Folder, MtFolderTile)
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
        "apk", "apks", "xapk", "apkm" -> MtFileVisual(Icons.Default.Android, MtTileApk)
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "br" -> MtFileVisual(Icons.Default.Archive, MtTileArchive)
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg" -> MtFileVisual(Icons.Default.Image, MtTileImage)
        "mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp", "ts", "mpeg", "mpg" -> MtFileVisual(Icons.Default.PlayCircle, MtTileVideo)
        "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "mid", "midi" -> MtFileVisual(Icons.Default.MusicNote, MtTileAudio)
        "ttf", "otf", "woff", "woff2" -> MtFileVisual(Icons.Default.TextFields, MtTileFont)
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "css", "scss", "json", "xml", "yaml", "yml", "toml", "gradle", "sh", "c", "cpp", "h", "hpp", "sql", "html" -> MtFileVisual(Icons.Default.Code, MtTileCode)
        "txt", "md", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "epub", "log", "rtf" -> MtFileVisual(Icons.Default.Description, MtTileDoc)
        else -> MtFileVisual(Icons.Default.InsertDriveFile, MtTileOther)
    }
}

internal fun mtTimeText(time: Long): String =
    if (time <= 0L) "时间未知" else SimpleDateFormat("yy-MM-dd HH:mm", Locale.getDefault()).format(Date(time))

internal fun mtStorageShort(bytes: Long): String = when {
    bytes <= 0L -> "0B"
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2fG", bytes.toDouble() / (1024 * 1024 * 1024))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1fM", bytes.toDouble() / (1024 * 1024))
    bytes >= 1024L -> "${bytes / 1024}K"
    else -> "${bytes}B"
}

internal fun mtPaneTitle(state: PaneState): String {
    val cur = state.current ?: return "存储根目录"
    return if (cur.uri.scheme == "file") {
        val path = cur.uri.path ?: "/"
        if (path == "/") "/" else path.trimEnd('/') + "/"
    } else {
        (state.stack.mapNotNull { it.name } + listOfNotNull(cur.name)).joinToString(" / ").ifBlank { "存储根目录" }
    }
}

internal fun mtPaneSummary(state: PaneState, totalBytes: Long, availableBytes: Long): String {
    val folders = state.entries.count { it.isDir }
    val files = state.entries.count { !it.isDir }
    val base = "文件夹: $folders 文件: $files"
    if (totalBytes <= 0L) return base
    val used = (totalBytes - availableBytes).coerceAtLeast(0L)
    return "$base 储存: ${mtStorageShort(used)}/${mtStorageShort(totalBytes)}"
}

/** 仿 MT 主界面的暗色文件路径顶栏：左菜单、白色路径、灰摘要、右溢出。 */
@Composable
internal fun MtBrowserTopBar(
    title: String,
    subtitle: String,
    onMenu: () -> Unit,
    onKebab: () -> Unit,
    menuExpanded: Boolean,
    onMenuDismiss: () -> Unit,
    menuContent: @Composable () -> Unit,
    selectionMode: Boolean = false,
    onExitSelection: () -> Unit = {},
    onPathClick: (() -> Unit)? = null,
) {
    val p = rememberMtPalette()
    Column(Modifier.fillMaxWidth().background(p.topBar)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(62.dp).padding(start = 2.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = if (selectionMode) onExitSelection else onMenu, modifier = Modifier.size(46.dp)) {
                Icon(
                    if (selectionMode) Icons.Default.Close else Icons.Default.Menu,
                    contentDescription = if (selectionMode) "退出选择" else "本地存储与文件夹",
                    tint = p.onTopBar,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .then(if (onPathClick != null) Modifier.clickable(onClick = onPathClick) else Modifier)
                    .padding(start = 4.dp, end = 4.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f, fill = false),
                        color = p.onTopBar,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (onPathClick != null) {
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = "路径与跳转",
                            tint = p.topBarSub,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    subtitle,
                    color = p.topBarSub,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = onKebab, modifier = Modifier.size(46.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "更多", tint = p.onTopBar, modifier = Modifier.size(24.dp))
                }
                QfDropdownMenu(expanded = menuExpanded, onDismissRequest = onMenuDismiss) {
                    menuContent()
                }
            }
        }
    }
}

/** MT 风格暗色顶栏搜索态：返回关闭 + 深色输入框，避免旧版搜索条被 Scaffold 盖住。 */
@Composable
internal fun MtBrowserSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val p = rememberMtPalette()
    Column(Modifier.fillMaxWidth().background(p.topBar).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(46.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = "关闭搜索", tint = p.onTopBar, modifier = Modifier.size(24.dp))
            }
            MochiTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                placeholder = "搜索当前窗口的文件…",
                singleLine = true,
                shape = RoundedCornerShape(4.dp),
                leading = { Icon(Icons.Default.Search, null, tint = p.topBarSub, modifier = Modifier.size(19.dp)) },
                trailing = if (query.isNotBlank()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, null, tint = p.topBarSub, modifier = Modifier.size(18.dp))
                        }
                    }
                } else null,
                clearButton = false,
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
            )
        }
    }
}

@Composable
internal fun MtBrowserDivider() {
    Box(
        Modifier
            .width(5.dp)
            .fillMaxHeight()
            .background(
                Brush.horizontalGradient(
                    0f to MtDividerEdge,
                    0.28f to Color(0xFFB4B4B4),
                    0.62f to Color(0xFFD6D6D6),
                    1f to MtDividerFade,
                )
            )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MtBrowserFileList(
    modifier: Modifier = Modifier,
    side: PaneId,
    rows: List<MtFileRowUi>,
    active: Boolean,
    showActiveBar: Boolean,
    gridMode: Boolean,
    emptyTitle: String,
    emptyMessage: String,
    onActivate: () -> Unit,
    onClick: (Int) -> Unit,
    onLongClick: (Int) -> Unit,
    onBackgroundClick: () -> Unit = {},
    selectionMode: Boolean = false,
    scrollResetKey: Any? = null,
) {
    val p = rememberMtPalette()
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    // MT 行为：进入/切换目录后新目录从顶部开始，不沿用上一个目录的滚动位置。
    LaunchedEffect(scrollResetKey, gridMode) {
        listState.scrollToItem(0)
        gridState.scrollToItem(0)
    }
    Column(
        modifier
            .fillMaxSize()
            .background(p.paper)
            .combinedClickable(
                onClick = { onActivate(); onBackgroundClick() },
                onLongClick = { onActivate(); onBackgroundClick() },
            ),
    ) {
        if (showActiveBar) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(if (active) p.accent else Color.Transparent)
            )
        }
        if (rows.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.Folder, null, tint = p.muted.copy(alpha = 0.45f), modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(8.dp))
                Text(emptyTitle, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(emptyMessage, color = p.muted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 17.sp)
            }
        } else if (gridMode) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 96.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                gridItemsIndexed(rows) { index, row ->
                    val visual = mtFileVisual(row.name, row.isDir)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (row.selected) p.accentSoft else Color.Transparent)
                            .combinedClickable(
                                onClick = { onActivate(); onClick(index) },
                                onLongClick = { onActivate(); onLongClick(index) },
                            )
                            .padding(horizontal = 4.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            Box(
                                Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(visual.tile),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(visual.icon, null, tint = Color.White, modifier = Modifier.size(23.dp))
                            }
                            if (selectionMode) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .size(19.dp)
                                        .clip(CircleShape)
                                        .background(if (row.selected) p.accent else Color.White.copy(alpha = 0.82f))
                                        .border(1.5.dp, if (row.selected) p.accent else p.muted, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (row.selected) {
                                        Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            row.name,
                            color = p.ink,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            lineHeight = 15.sp,
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            if (row.isDir) row.time else listOf(row.time, row.size).filter { it.isNotBlank() }.joinToString(" "),
                            color = p.muted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                itemsIndexed(rows, key = { index, row -> "$side-$index-${row.name}" }) { index, row ->
                    MtFileListRow(
                        row = row,
                        active = active,
                        selectionMode = selectionMode,
                        onClick = { onActivate(); onClick(index) },
                        onLongClick = { onActivate(); onLongClick(index) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MtFileListRow(
    row: MtFileRowUi,
    active: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val p = rememberMtPalette()
    val visual = mtFileVisual(row.name, row.isDir)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (row.selected) p.accentSoft else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 8.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (row.selected) p.accent else Color.Transparent)
                    .border(1.6.dp, if (row.selected) p.accent else p.muted.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (row.selected) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(visual.tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(visual.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                row.name,
                color = p.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (row.isDir) row.time else listOf(row.time, row.size).filter { it.isNotBlank() }.joinToString("  "),
                color = p.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
internal fun MtBrowserBottomBar(
    normalMode: Boolean,
    canBack: Boolean,
    canForward: Boolean,
    selectedCount: Int,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onSwapPanes: () -> Unit,
    onGoUp: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onBookmarkCurrent: () -> Unit,
    onOpenLocalStorage: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onCompress: () -> Unit,
    onExtract: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onProperty: () -> Unit,
    onClearSelection: () -> Unit,
    canExtract: Boolean,
) {
    val p = rememberMtPalette()
    var showAddMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var dragDistance by remember { mutableStateOf(0f) }
    val latestOnOpenLocalStorage by rememberUpdatedState(onOpenLocalStorage)
    Column(
        Modifier
            .fillMaxWidth()
            .background(p.paper)
            .navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.divider))
        if (normalMode) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { dragDistance = 0f },
                            onDragEnd = {
                                if (dragDistance < -24f) latestOnOpenLocalStorage()
                                dragDistance = 0f
                            },
                            onDragCancel = { dragDistance = 0f },
                            onVerticalDrag = { change, amount ->
                                change.consume()
                                dragDistance += amount
                            },
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MtBottomIcon(
                    icon = Icons.Default.ArrowBack,
                    description = "后退",
                    enabled = canBack,
                    tint = p.ink,
                    modifier = Modifier.weight(1f),
                    onClick = onGoBack,
                )
                MtBottomIcon(
                    icon = Icons.Default.ArrowForward,
                    description = "前进",
                    enabled = canForward,
                    tint = p.ink,
                    modifier = Modifier.weight(1f),
                    onClick = onGoForward,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    MtBottomIcon(
                        icon = Icons.Default.Add,
                        description = "新建",
                        enabled = true,
                        tint = p.ink,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showAddMenu = true },
                    )
                    QfDropdownMenu(expanded = showAddMenu, onDismissRequest = { showAddMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("新建文件夹") },
                            leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) },
                            onClick = { showAddMenu = false; onNewFolder() },
                        )
                        DropdownMenuItem(
                            text = { Text("新建文件") },
                            leadingIcon = { Icon(Icons.Default.Description, null) },
                            onClick = { showAddMenu = false; onNewFile() },
                        )
                        DropdownMenuItem(
                            text = { Text("收藏当前目录") },
                            leadingIcon = { Icon(Icons.Default.BookmarkAdd, null) },
                            onClick = { showAddMenu = false; onBookmarkCurrent() },
                        )
                        DropdownMenuItem(
                            text = { Text("本地存储与文件夹") },
                            leadingIcon = { Icon(Icons.Default.Bookmarks, null) },
                            onClick = { showAddMenu = false; onOpenLocalStorage() },
                        )
                    }
                }
                MtBottomIcon(
                    icon = Icons.Default.SwapHoriz,
                    description = "交换左右窗口",
                    enabled = true,
                    tint = p.ink,
                    modifier = Modifier.weight(1f),
                    onClick = onSwapPanes,
                )
                MtBottomIcon(
                    icon = Icons.Default.ArrowUpward,
                    description = "上一级",
                    enabled = canBack,
                    tint = p.ink,
                    modifier = Modifier.weight(1f),
                    onClick = onGoUp,
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MtBottomIcon(
                    icon = Icons.Default.ContentCopy,
                    description = "复制到另一窗口",
                    enabled = selectedCount > 0,
                    tint = p.ink,
                    modifier = Modifier.weight(1f),
                    onClick = onCopy,
                )
                MtBottomIcon(
                    icon = Icons.Default.ContentCut,
                    description = "移动到另一窗口",
                    enabled = selectedCount > 0,
                    tint = p.ink,
                    modifier = Modifier.weight(1f),
                    onClick = onMove,
                )
                MtBottomIcon(
                    icon = Icons.Default.Delete,
                    description = "删除",
                    enabled = selectedCount > 0,
                    tint = Color(0xFFD32F2F),
                    modifier = Modifier.weight(1f),
                    onClick = onDelete,
                )
                MtBottomIcon(
                    icon = Icons.Default.Share,
                    description = "分享",
                    enabled = selectedCount == 1,
                    tint = p.ink,
                    modifier = Modifier.weight(1f),
                    onClick = onShare,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    MtBottomIcon(
                        icon = Icons.Default.MoreVert,
                        description = "更多操作",
                        enabled = true,
                        tint = p.ink,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showMoreMenu = true },
                    )
                    QfDropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("重命名") },
                            enabled = selectedCount == 1,
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = { showMoreMenu = false; onRename() },
                        )
                        DropdownMenuItem(
                            text = { Text("解压到当前目录") },
                            enabled = canExtract,
                            leadingIcon = { Icon(Icons.Default.Unarchive, null) },
                            onClick = { showMoreMenu = false; onExtract() },
                        )
                        DropdownMenuItem(
                            text = { Text("压缩为 ZIP") },
                            leadingIcon = { Icon(Icons.Default.Archive, null) },
                            onClick = { showMoreMenu = false; onCompress() },
                        )
                        DropdownMenuItem(
                            text = { Text("全选") },
                            leadingIcon = { Icon(Icons.Default.SelectAll, null) },
                            onClick = { showMoreMenu = false; onSelectAll() },
                        )
                        DropdownMenuItem(
                            text = { Text("反选") },
                            leadingIcon = { Icon(Icons.Default.CheckCircle, null) },
                            onClick = { showMoreMenu = false; onInvertSelection() },
                        )
                        DropdownMenuItem(
                            text = { Text("属性") },
                            enabled = selectedCount == 1,
                            leadingIcon = { Icon(Icons.Default.Info, null) },
                            onClick = { showMoreMenu = false; onProperty() },
                        )
                        DropdownMenuItem(
                            text = { Text("取消选择") },
                            leadingIcon = { Icon(Icons.Default.Clear, null) },
                            onClick = { showMoreMenu = false; onClearSelection() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MtBottomIcon(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = rememberMtPalette()
    Box(modifier.height(56.dp), contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(
                icon,
                contentDescription = description,
                tint = if (enabled) tint else p.muted.copy(alpha = 0.35f),
                modifier = Modifier.size(25.dp),
            )
        }
    }
}

/**
 * 设计页预览：用官方样张一致的顶栏、暗色底托/彩色文件类型方块、左右双窗口与底部 5 个等距图标，
 * 展示 MT 风格主界面的真实结构（示例数据，不读取真实文件）。
 */
@Composable
fun MtFileBrowserShowcase(modifier: Modifier = Modifier) {
    val p = rememberMtPalette()
    val leftRows = remember {
        listOf(
            MtFileRowUi(".dlprovider", true, "22-07-31 16:46"),
            MtFileRowUi(".gamecenter", true, "22-07-31 16:52"),
            MtFileRowUi(".Rcs", true, "70-01-01 09:10"),
            MtFileRowUi(".UTSystemConfig", true, "22-07-31 18:24"),
            MtFileRowUi("Alarms", true, "70-01-01 09:10"),
            MtFileRowUi("Android", true, "70-01-01 09:10"),
            MtFileRowUi("backups", true, "22-07-31 16:43"),
            MtFileRowUi("baidu", true, "22-07-31 16:53"),
            MtFileRowUi("browser", true, "22-07-31 16:58"),
            MtFileRowUi("DCIM", true, "22-08-01 15:47"),
            MtFileRowUi("Download", true, "70-01-01 09:10"),
            MtFileRowUi("downloaded_rom", true, "22-07-31 16:49"),
        )
    }
    val rightRows = remember {
        listOf(
            MtFileRowUi("AnalyticsCore", true, "09-01-01 00:00"),
            MtFileRowUi("AntHalService", true, "09-01-01 00:00"),
            MtFileRowUi("AntiSpam", true, "09-01-01 00:00"),
            MtFileRowUi("AppIndexProvider", true, "09-01-01 00:00"),
            MtFileRowUi("BasicDreams", true, "09-01-01 00:00"),
            MtFileRowUi("Bluetooth", true, "09-01-01 00:00"),
            MtFileRowUi("BookmarkProvider", true, "09-01-01 00:00"),
            MtFileRowUi("btmultisim", true, "09-01-01 00:00"),
            MtFileRowUi("BugReport", true, "09-01-01 00:00"),
            MtFileRowUi("Camera", true, "09-01-01 00:00"),
            MtFileRowUi("Screenshots", true, "09-01-01 00:00"),
            MtFileRowUi("Toolbox.apk", false, "22-08-01 15:39", "18.74M"),
            MtFileRowUi("notes.txt", false, "22-08-01 16:23", "2.4K"),
            MtFileRowUi("backup.zip", false, "22-08-01 16:24", "8.1M"),
            MtFileRowUi("cover.png", false, "22-08-01 16:25", "1.2M"),
        )
    }
    Column(modifier.fillMaxSize().background(p.paper)) {
        MtBrowserTopBar(
            title = "/storage/emulated/0/",
            subtitle = "文件夹: 12 文件: 15 储存: 2.86G/53.69G",
            onMenu = {},
            onKebab = {},
            menuExpanded = false,
            onMenuDismiss = {},
            menuContent = {},
        )
        Row(Modifier.weight(1f).fillMaxWidth()) {
            MtBrowserFileList(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                side = PaneId.LEFT,
                rows = leftRows,
                active = true,
                showActiveBar = true,
                gridMode = false,
                emptyTitle = "空目录",
                emptyMessage = "这里还没有文件",
                onActivate = {},
                onClick = {},
                onLongClick = {},
            )
            MtBrowserDivider()
            MtBrowserFileList(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                side = PaneId.RIGHT,
                rows = rightRows,
                active = false,
                showActiveBar = true,
                gridMode = false,
                emptyTitle = "空目录",
                emptyMessage = "这里还没有文件",
                onActivate = {},
                onClick = {},
                onLongClick = {},
            )
        }
        MtBrowserBottomBar(
            normalMode = true,
            canBack = true,
            canForward = false,
            selectedCount = 0,
            onGoBack = {},
            onGoForward = {},
            onSwapPanes = {},
            onGoUp = {},
            onNewFolder = {},
            onNewFile = {},
            onBookmarkCurrent = {},
            onOpenLocalStorage = {},
            onCopy = {},
            onMove = {},
            onDelete = {},
            onShare = {},
            onRename = {},
            onCompress = {},
            onExtract = {},
            onSelectAll = {},
            onInvertSelection = {},
            onProperty = {},
            onClearSelection = {},
            canExtract = false,
        )
    }
}
