package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toolbox.allinone.feel.QfUndoDeleteBar
import com.toolbox.allinone.feel.QfUndoDeleteItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiTextField


/** 播放队列面板本机偏好：队列上限与侧栏宽度，仅保存在本机 SharedPreferences。 */
object MusicQueueLimitStore {
    private const val PREFS = "qf_music_queue_panel"
    private const val KEY_LIMIT = "queue_limit"
    private const val KEY_WIDTH = "panel_width_dp"

    fun load(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return MusicQueueRules.normalizeLimit(prefs.getInt(KEY_LIMIT, 0))
    }

    fun save(context: Context, limit: Int) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LIMIT, MusicQueueRules.normalizeLimit(limit))
            .apply()
    }

    fun loadWidth(context: Context, screenWidthDp: Int): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getInt(KEY_WIDTH, 0)
        val candidate = if (raw > 0) raw else MusicQueueRules.defaultPanelWidthDp(screenWidthDp)
        return MusicQueueRules.clampPanelWidth(candidate, screenWidthDp)
    }

    fun saveWidth(context: Context, widthDp: Int) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_WIDTH, widthDp)
            .apply()
    }
}

/**
 * 把当前队列全部加入收藏：本地/直链歌曲写入 qf_media 的本机收藏标记；
 * 能反查到在线歌曲 ID 的条目同步写入在线收藏列表。仅本机读写，不发起网络请求。
 */
internal fun favoriteQueueSongs(context: Context, queue: List<QueueSong>): Int {
    if (queue.isEmpty()) return 0
    val editor = context.applicationContext
        .getSharedPreferences("qf_media", Context.MODE_PRIVATE)
        .edit()
    val online = MusicFavorites.load(context).toMutableList()
    var onlineChanged = false
    var count = 0
    queue.forEach { song ->
        if (song.uri.isBlank()) return@forEach
        editor.putBoolean("fav_${song.uri.hashCode()}", true)
        count += 1
        val songId = runCatching { MusicApiClient.songIdForUrl(context, song.uri) }.getOrNull()
        if (songId != null && online.none { it.id == songId }) {
            online.add(
                OnlineSong(
                    id = songId,
                    title = song.title.ifBlank { "未命名音乐" },
                    artist = song.artist,
                    album = song.album,
                    durationMs = song.durationMs,
                    coverUrl = song.coverUrl,
                    songUrl = null,
                )
            )
            onlineChanged = true
        }
    }
    editor.apply()
    if (onlineChanged) MusicFavorites.save(context, online)
    return count
}

/**
 * 播放队列侧栏：分组（已播放 / 正在播放 / 接下来播放 / 其他）、队列内查找、
 * 定位当前播放、拖动排序、移出队列（3 秒撤销）、清空、队列上限、全部收藏、存为歌单。
 * 左侧分隔条可左右拖动调整侧栏宽度。
 */
@Composable
fun MusicQueuePanelSheet(
    queue: List<QueueSong>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
    onOpenQueues: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthDp = configuration.screenWidthDp
    val maxPanelWidth = (screenWidthDp - MusicQueueRules.PANEL_HANDLE_WIDTH_DP)
        .coerceAtLeast(240).dp
    val minPanelWidth = minOf(MusicQueueRules.MIN_PANEL_WIDTH_DP.dp, maxPanelWidth)

    var panelWidth by remember(screenWidthDp) {
        mutableStateOf(MusicQueueLimitStore.loadWidth(context, screenWidthDp).dp)
    }
    var limit by remember { mutableStateOf(MusicQueueLimitStore.load(context)) }
    var query by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var pendingRemoveUri by remember { mutableStateOf<String?>(null) }
    var pendingRemoveTitle by remember { mutableStateOf("歌曲") }
    var confirmClear by remember { mutableStateOf(false) }
    var showSavePlaylist by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }
    var playlistError by remember { mutableStateOf<String?>(null) }

    val latestQueue by rememberUpdatedState(queue)
    val latestOnMove by rememberUpdatedState(onMove)
    val fillFailed by MusicQueueFillStatus.failed.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    var draggedUri by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }

    val rows = remember(queue, currentIndex, query) {
        MusicQueueRules.entries(queue, currentIndex, query).flatten()
    }

    // 「移出队列」延迟 3 秒生效，期间可点「撤销」。
    LaunchedEffect(pendingRemoveUri) {
        val uri = pendingRemoveUri ?: return@LaunchedEffect
        delay(3000)
        val index = latestQueue.indexOfFirst { it.uri == uri }
        if (pendingRemoveUri == uri && index >= 0) {
            pendingRemoveUri = null
            onRemove(index)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismiss,
                    )
            )
            Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight()) {
                Box(
                    modifier = Modifier
                        .width(MusicQueueRules.PANEL_HANDLE_WIDTH_DP.dp)
                        .fillMaxHeight()
                        .semantics { contentDescription = MusicQueueText.DIVIDER }
                        .pointerInput(screenWidthDp) {
                            detectDragGestures(
                                onDragEnd = {
                                    MusicQueueLimitStore.saveWidth(context, panelWidth.value.toInt())
                                },
                                onDragCancel = {
                                    MusicQueueLimitStore.saveWidth(context, panelWidth.value.toInt())
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val deltaDp = with(density) { dragAmount.x.toDp() }
                                    panelWidth = (panelWidth - deltaDp).coerceIn(minPanelWidth, maxPanelWidth)
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
                Surface(
                    modifier = Modifier
                        .width(panelWidth)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = panelInteraction,
                            indication = null,
                            onClick = {},
                        ),
                    shape = QfPopupDefaults.sideSheetShape,
                    color = musicSheetCanvasColor(),
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                MusicQueueText.TITLE,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = MusicQueueText.CLOSE)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (queue.isEmpty()) MusicQueueText.EMPTY else "共 ${queue.size} 首",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (limit > 0 && queue.size >= limit) {
                                Text(
                                    MusicQueueText.FULL,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { confirmClear = true },
                                enabled = queue.isNotEmpty(),
                            ) { Text(MusicQueueText.CLEAR) }
                            TextButton(
                                onClick = {
                                    query = ""
                                    scope.launch {
                                        val position = MusicQueueRules.locateRow(latestQueue, currentIndex, "")
                                        if (position >= 0) listState.animateScrollToItem(position)
                                    }
                                },
                                enabled = currentIndex in queue.indices,
                            ) { Text(MusicQueueText.LOCATE) }
                        }
                        MochiTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = MusicQueueText.FILTER,
                            singleLine = true,
                            leading = { Icon(Icons.Default.Search, contentDescription = null) },
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            MusicQueueText.LIMIT,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MusicQueueRules.ALLOWED_LIMITS.forEach { option ->
                                val selected = option == limit
                                TextButton(
                                    onClick = {
                                        if (MusicQueueRules.canSelectLimit(option, queue.size)) {
                                            limit = option
                                            MusicQueueLimitStore.save(context, option)
                                            notice = null
                                        } else {
                                            notice = MusicQueueText.limitReached(option)
                                        }
                                    }
                                ) {
                                    Text(
                                        if (option == 0) MusicQueueText.LIMIT_UNLIMITED else "$option 首",
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        if (limit > 0 && queue.size >= limit) {
                            Text(
                                MusicQueueText.limitReached(limit),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        val statusText = notice ?: if (fillFailed) MusicQueueText.FILL_FAILED else null
                        if (statusText != null) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    statusText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (queue.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    MusicQueueText.EMPTY,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    MusicQueueText.EMPTY_HINT,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else if (rows.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    MusicQueueText.NO_MATCH,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            ) {
                                itemsIndexed(rows, key = { _, entry -> entry.song.uri }) { position, entry ->
                                    val song = entry.song
                                    val active = entry.index == currentIndex
                                    val isDragging = draggedUri == song.uri
                                    val dragEnabled = query.isBlank()
                                    val previousBucket = rows.getOrNull(position - 1)?.bucket
                                    QfUndoDeleteItem(
                                        removed = pendingRemoveUri == song.uri,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (isDragging) Modifier else Modifier.animateItem())
                                            .zIndex(if (isDragging) 1f else 0f),
                                        travel = 36.dp,
                                        durationMs = 320,
                                    ) {
                                        Column(Modifier.fillMaxWidth()) {
                                        if (entry.bucket != previousBucket) {
                                            Text(
                                                MusicQueueText.label(entry.bucket),
                                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        val rowModifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                translationY = if (isDragging) dragOffsetY else 0f
                                                shadowElevation = if (isDragging) 12.dp.toPx() else 0f
                                                alpha = if (isDragging) 0.94f else 1f
                                            }
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                when {
                                                    isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                    active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                if (dragEnabled) {
                                                    Modifier.pointerInput(song.uri) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = {
                                                                draggedUri = song.uri
                                                                dragOffsetY = 0f
                                                                pendingRemoveUri = null
                                                            },
                                                            onDragEnd = {
                                                                draggedUri = null
                                                                dragOffsetY = 0f
                                                            },
                                                            onDragCancel = {
                                                                draggedUri = null
                                                                dragOffsetY = 0f
                                                            },
                                                            onDrag = { change, amount ->
                                                                change.consume()
                                                                if (draggedUri != song.uri) {
                                                                    return@detectDragGesturesAfterLongPress
                                                                }
                                                                val visibleItems = listState.layoutInfo.visibleItemsInfo
                                                                val ownItem = visibleItems.firstOrNull { it.key == song.uri }
                                                                    ?: return@detectDragGesturesAfterLongPress
                                                                dragOffsetY += amount.y
                                                                val draggedCenter = ownItem.offset + dragOffsetY + ownItem.size / 2f
                                                                val targetItem = visibleItems
                                                                    .filter { it.key != song.uri }
                                                                    .minByOrNull { item ->
                                                                        kotlin.math.abs(draggedCenter - (item.offset + item.size / 2f))
                                                                    } ?: return@detectDragGesturesAfterLongPress
                                                                val currentItems = latestQueue
                                                                val from = currentItems.indexOfFirst { it.uri == song.uri }
                                                                val targetUri = targetItem.key as? String
                                                                val to = currentItems.indexOfFirst { it.uri == targetUri }
                                                                val targetCenter = targetItem.offset + targetItem.size / 2f
                                                                if (from >= 0 && to >= 0 && from != to &&
                                                                    kotlin.math.abs(draggedCenter - targetCenter) <= targetItem.size * 0.62f
                                                                ) {
                                                                    dragOffsetY += (ownItem.offset - targetItem.offset).toFloat()
                                                                    latestOnMove(from, to)
                                                                }
                                                            },
                                                        )
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { onSelect(entry.index) }
                                            .padding(horizontal = 4.dp, vertical = 8.dp)
                                        Row(
                                            modifier = rowModifier,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            SongCoverImage(
                                                uri = Uri.parse(song.uri),
                                                coverUrl = song.coverUrl,
                                                size = 44.dp,
                                                title = song.title,
                                                artist = song.artist,
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    song.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (active) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    if (song.artist.isNotBlank()) song.artist else "本地音乐",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (dragEnabled) {
                                                Icon(
                                                    Icons.Default.DragIndicator,
                                                    contentDescription = MusicQueueText.REORDER,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                    modifier = Modifier.padding(horizontal = 2.dp).size(18.dp),
                                                )
                                                if (entry.index > 0) {
                                                    IconButton(
                                                        onClick = { onMove(entry.index, entry.index - 1) },
                                                        modifier = Modifier.size(48.dp),
                                                    ) {
                                                        Icon(
                                                            Icons.Default.KeyboardArrowUp,
                                                            contentDescription = "上移",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                                if (entry.index < queue.lastIndex) {
                                                    IconButton(
                                                        onClick = { onMove(entry.index, entry.index + 1) },
                                                        modifier = Modifier.size(48.dp),
                                                    ) {
                                                        Icon(
                                                            Icons.Default.KeyboardArrowDown,
                                                            contentDescription = "下移",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    pendingRemoveUri = song.uri
                                                    pendingRemoveTitle = song.title.ifBlank { "未命名音乐" }
                                                },
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = MusicQueueText.REMOVE,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        }
                                    }
                                }
                            }
                        }
                        QfUndoDeleteBar(
                            message = "已移出「$pendingRemoveTitle」",
                            visible = pendingRemoveUri != null,
                            onUndo = { pendingRemoveUri = null },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = {
                                    val count = runCatching { favoriteQueueSongs(context, queue) }.getOrNull()
                                    notice = if (count == null) MusicQueueText.FAVORITE_FAILED
                                    else MusicQueueText.favorited(count)
                                },
                                enabled = queue.isNotEmpty(),
                            ) { Text(MusicQueueText.SAVE) }
                            TextButton(
                                onClick = {
                                    val repo = LocalPlaylistRepository(context)
                                    playlistName = MusicPlaylistRules.defaultName(repo.all().map { it.name })
                                    playlistError = null
                                    showSavePlaylist = true
                                },
                                enabled = queue.isNotEmpty(),
                            ) { Text(MusicQueueText.SAVE_PLAYLIST) }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onOpenQueues) { Text(MusicQueuesText.TITLE) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onDismiss) { Text(MusicQueueText.CLOSE) }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        MusicThemeAlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(MusicQueueText.CLEAR_CONFIRM_TITLE) },
            text = { Text(MusicQueueText.CLEAR_CONFIRM_TEXT) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    pendingRemoveUri = null
                    onClear()
                }) { Text(MusicQueueText.CLEAR) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(MusicQueueText.CANCEL) }
            },
        )
    }

    if (showSavePlaylist) {
        MusicThemeAlertDialog(
            onDismissRequest = { showSavePlaylist = false },
            title = { Text(MusicQueueText.SAVE_PLAYLIST) },
            text = {
                Column {
                    MochiTextField(
                        value = playlistName,
                        onValueChange = {
                            playlistName = it
                            playlistError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = MusicPlaylistText.NAME,
                        singleLine = true,
                    )
                    if (playlistError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            playlistError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = playlistName.trim()
                    val repo = LocalPlaylistRepository(context)
                    when {
                        name.isBlank() -> playlistError = MusicQueueText.PLAYLIST_NAME_REQUIRED
                        repo.all().any { it.name.trim() == name } -> playlistError = MusicQueueText.PLAYLIST_NAME_DUPLICATE
                        else -> {
                            val created = repo.create(name = name, songs = queue.map { it.uri })
                            playlistError = null
                            showSavePlaylist = false
                            notice = MusicPlaylistText.created(created.name)
                        }
                    }
                }) { Text(MusicPlaylistText.SAVE) }
            },
            dismissButton = {
                TextButton(onClick = { showSavePlaylist = false }) { Text(MusicQueueText.CANCEL) }
            },
        )
    }
}