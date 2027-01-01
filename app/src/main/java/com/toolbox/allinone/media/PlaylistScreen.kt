package com.toolbox.allinone.media

import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import androidx.activity.compose.BackHandler
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.toolbox.allinone.ui.theme.QfIconButton as IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfTopAppBarBack


/** 解析单个音频 uri → (标题, 歌手, 时长ms)，本地库/歌单通用 */
suspend fun resolveSongMeta(context: Context, uriString: String): Triple<String, String, Long> =
    withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val projection = arrayOf(
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    Triple(
                        c.getString(0) ?: "未知歌曲",
                        c.getString(1) ?: "",
                        c.getLong(2),
                    )
                } else Triple(uri.lastPathSegment ?: uriString, "", 0L)
            } ?: Triple(uriString, "", 0L)
        }.getOrDefault(Triple(uriString, "", 0L))
    }

/** 将所选歌曲加入目标歌单：统一处理未选择/无效/歌单缺失/全部已存在/失败，返回可直接展示的结果。 */
internal fun addSongsToPlaylist(
    repo: LocalPlaylistRepository,
    targetId: String,
    targetName: String,
    selected: List<String>,
): PlaylistAddOutcome = runCatching {
    val target = repo.get(targetId)
    if (target == null) {
        MusicPlaylistRules.resolveAddOutcome(false, targetName, selected, emptyList())
    } else {
        val outcome = MusicPlaylistRules.resolveAddOutcome(true, target.name, selected, target.songUris)
        if (outcome.status != PlaylistAddStatus.ADDED) {
            outcome
        } else {
            val added = repo.addSongs(targetId, selected)
            when {
                added == null -> MusicPlaylistRules.resolveAddOutcome(false, target.name, selected, target.songUris)
                added == 0 -> PlaylistAddOutcome(PlaylistAddStatus.ALL_PRESENT, message = MusicPlaylistText.ADD_NONE)
                else -> PlaylistAddOutcome(
                    PlaylistAddStatus.ADDED,
                    added,
                    MusicPlaylistText.added(added, target.name),
                )
            }
        }
    }
}.getOrElse { MusicPlaylistRules.failedOutcome() }

// ===== 歌单列表页 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistListScreen(navController: NavController, showTopBar: Boolean = true) {
    val context = LocalContext.current
    val repo = remember { LocalPlaylistRepository(context) }
    var playlists by remember { mutableStateOf(repo.all()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editorTargetId by remember { mutableStateOf<String?>(null) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var batchTargetId by remember { mutableStateOf<String?>(null) }
    var showBatchSongPicker by remember { mutableStateOf(false) }
    var showCreateSongPicker by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }

    fun refresh() { playlists = repo.all() }

    fun openCreateEditor() {
        editorTargetId = null
        showEditor = true
    }

    fun openEditEditor(id: String) {
        editorTargetId = id
        showEditor = true
    }

    // 信息排版统一（v40）：所有主题共用 顶栏 → 分区标题 → 卡片列表 / 空态 → 新建主按钮 结构
    val dark = LocalThemeDark.current
    val topPad = if (showTopBar) 8.dp else 116.dp
    val bottomPad = if (showTopBar) 36.dp else 200.dp
    Column(Modifier.fillMaxSize()) {
        if (showTopBar) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .border(1.dp, musicUiLine(dark), CircleShape)
                        .clickable { navController.popBackStack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.ArrowBack, "返回", tint = musicUiInk(dark), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "COLLECTIONS",
                        color = musicUiAccent(dark),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                    )
                    Text(
                        "本地歌单",
                        color = musicUiInk(dark),
                        fontFamily = MusicVoyage.DisplayFamily,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPad, bottom = bottomPad),
        ) {
            item {
                MusicVoyageSectionHeader(
                    kicker = "MY RECORDS · 唱片册",
                    title = MusicPlaylistText.CUSTOM,
                    subtitle = "把喜欢的歌收集成一张张私人唱片",
                    trailing = if (playlists.isEmpty()) "0 张" else "${playlists.size} 张 · 新建",
                    onTrailing = { openCreateEditor() },
                )
            }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { showTargetPicker = true },
                        enabled = playlists.isNotEmpty(),
                    ) {
                        Text(MusicPlaylistText.ADD_ALL_TO)
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { showCreateSongPicker = true }) {
                        Text(MusicPlaylistText.CREATE_WITH_SELECTION)
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { showImport = true }) {
                        Text(MusicImportText.TITLE)
                    }
                }
            }
            notice?.let { msg ->
                item {
                    Text(
                        msg,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
            }
            if (playlists.isEmpty()) {
                item {
                    Box(
                        Modifier.fillMaxWidth().height(320.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MusicVoyageEmptyState(
                            icon = Icons.Default.QueueMusic,
                            title = MusicPlaylistText.CUSTOM_NONE,
                            subtitle = "把常听的本地音乐收进第一张私人唱片，\n按场景与心情慢慢整理。",
                            action = {
                                MusicVoyagePrimaryButton(
                                    text = MusicPlaylistText.CREATE,
                                    icon = Icons.Default.Add,
                                    onClick = { openCreateEditor() },
                                )
                            },
                        )
                    }
                }
            } else {
                itemsIndexed(playlists, key = { index, pl -> "v_${index}_${pl.id}" }) { index, pl ->
                    MusicVoyagePlaylistCard(
                        name = pl.name,
                        songCount = pl.songUris.size,
                        description = pl.description,
                        coverUri = pl.coverUri,
                        index = index,
                        onClick = {
                            navController.navigateTyped(QfTypedRoute.PlaylistDetail(pl.id)) { launchSingleTop = true }
                        },
                        onRename = { openEditEditor(pl.id) },
                    )
                }
                item {
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MusicVoyagePrimaryButton(
                            text = MusicPlaylistText.CREATE,
                            icon = Icons.Default.Add,
                            onClick = { openCreateEditor() },
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        val target = editorTargetId?.let { repo.get(it) }
        MusicPlaylistEditorSheet(
            title = if (target != null) MusicPlaylistText.EDIT else MusicPlaylistText.CREATE,
            initialName = target?.name ?: MusicPlaylistRules.defaultName(playlists.map { it.name }),
            initialDescription = target?.description.orEmpty(),
            initialCoverUri = target?.coverUri.orEmpty(),
            isEdit = target != null,
            original = target,
            onDismiss = {
                showEditor = false
                editorTargetId = null
            },
            onSave = { name, description, coverUri ->
                if (target != null) {
                    repo.update(target.id, name, description, coverUri)
                    notice = MusicPlaylistText.SAVED
                } else {
                    val proposed = MusicPlaylistRules.normalizedName(
                        name,
                        MusicPlaylistRules.defaultName(playlists.map { it.name }),
                    )
                    if (playlists.any { it.name == proposed }) {
                        notice = "已有同名歌单，请修改名称"
                    } else {
                        repo.create(proposed, description, coverUri)
                        notice = MusicPlaylistText.created(proposed)
                    }
                }
                showEditor = false
                editorTargetId = null
                refresh()
            },
        )
    }

    if (showTargetPicker) {
        MusicPlaylistTargetPickerSheet(
            playlists = repo.all(),
            onDismiss = { showTargetPicker = false },
            onPick = { pl ->
                showTargetPicker = false
                batchTargetId = pl.id
                showBatchSongPicker = true
            },
        )
    }

    if (showBatchSongPicker) {
        val targetId = batchTargetId
        val target = targetId?.let { repo.get(it) }
        MusicPlaylistSongPickerSheet(
            title = MusicPlaylistText.ADD_TO,
            hint = MusicPlaylistText.PICK_SONGS,
            confirmLabel = MusicPlaylistText.ADD_ALL_TO,
            existingSongs = target?.songUris?.toSet().orEmpty(),
            onDismiss = {
                showBatchSongPicker = false
                batchTargetId = null
            },
            onConfirm = { selected ->
                val outcome = if (targetId != null) {
                    addSongsToPlaylist(repo, targetId, target?.name.orEmpty(), selected)
                } else {
                    MusicPlaylistRules.resolveAddOutcome(false, target?.name.orEmpty(), selected, emptyList())
                }
                notice = outcome.message
                showBatchSongPicker = false
                batchTargetId = null
                refresh()
            },
        )
    }

    if (showImport) {
        MusicImportSheet(
            navController = navController,
            container = AppContainer.from(context),
            onDismiss = { showImport = false },
        )
    }

    if (showCreateSongPicker) {
        MusicPlaylistSongPickerSheet(
            title = MusicPlaylistText.CREATE,
            hint = MusicPlaylistText.PICK_SONGS,
            confirmLabel = MusicPlaylistText.CREATE_WITH_SELECTION,
            existingSongs = emptySet(),
            onDismiss = { showCreateSongPicker = false },
            onConfirm = { selected ->
                val name = MusicPlaylistRules.defaultName(playlists.map { it.name })
                repo.create(name = name, songs = selected)
                notice = MusicPlaylistText.created(name)
                showCreateSongPicker = false
                refresh()
            },
        )
    }
}

// ===== 歌单详情页 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(navController: NavController, playlistId: String) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    val repo = remember { LocalPlaylistRepository(context) }
    var playlist by remember { mutableStateOf(repo.get(playlistId)) }
    var metas by remember { mutableStateOf<Map<String, Triple<String, String, Long>>>(emptyMap()) }
    var showEditor by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSongPicker by remember { mutableStateOf(false) }
    var manageMode by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf(setOf<String>()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showReminder by remember { mutableStateOf(false) }
    var reminderTick by remember { mutableStateOf(0) }
    val reminder = remember(playlistId, reminderTick) {
        MusicReminderStore.get(context, MusicReminderRules.idForPlaylist(playlistId))
    }

    fun loadMetas(uris: List<String>) {
        scope.launch {
            val result = mutableMapOf<String, Triple<String, String, Long>>()
            uris.forEach { u -> result[u] = resolveSongMeta(context, u) }
            metas = result
        }
    }

    LaunchedEffect(playlistId) {
        playlist = repo.get(playlistId)
        loadMetas(playlist?.songUris.orEmpty())
    }

    fun refresh() {
        playlist = repo.get(playlistId)
        selectedUris = selectedUris.intersect(playlist?.songUris.orEmpty().toSet())
        loadMetas(playlist?.songUris.orEmpty())
    }

    fun playAll(startIndex: Int = 0) {
        val pl = playlist ?: return
        val songs = pl.songUris
        if (songs.isEmpty() || startIndex !in songs.indices) return
        val queue = songs.map { uri ->
            val m = metas[uri]
            QueueSong(uri = uri, title = m?.first ?: "未知", artist = m?.second ?: "", durationMs = m?.third ?: 0L)
        }
        container.media.setQueue(queue, startIndex)
        container.media.play()
        navController.navigate(MediaPlayerRoute.create(Uri.parse(songs[startIndex]))) { launchSingleTop = true }
    }

    val pl = playlist
    val songUris = pl?.songUris.orEmpty()
    val handlePlaylistBack: () -> Unit = {
        if (manageMode) {
            manageMode = false
            selectedUris = emptySet()
        } else {
            navController.popBackStack()
        }
    }
    // 管理歌单属于页面内临时态：系统返回先退出管理，再返回上一页。
    BackHandler(enabled = manageMode) {
        manageMode = false
        selectedUris = emptySet()
    }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            QfTopAppBarBack(
                onBack = handlePlaylistBack,
                title = pl?.name ?: "歌单",
                actions = {
                    IconButton(onClick = { showEditor = true }) {
                        Icon(Icons.Default.Edit, MusicPlaylistText.EDIT, Modifier.size(20.dp))
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, "删除歌单", Modifier.size(20.dp))
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            pl?.let { current ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (current.coverUri.isNotBlank()) {
                        SongCoverImage(
                            uri = Uri.parse(current.coverUri),
                            size = 60.dp,
                            title = current.name,
                            corner = 16.dp,
                        )
                    } else {
                        MusicVoyageCoverArt(
                            seed = "playlist:${current.name}",
                            title = current.name,
                            modifier = Modifier.size(60.dp),
                            corner = 16.dp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${current.songUris.size} 首 · ${MusicPlaylistText.CUSTOM}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (current.description.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                current.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            notice?.let { msg ->
                Text(
                    msg,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                )
            }
            reminder?.takeIf { it.enabled }?.let { active ->
                Text(
                    MusicReminderRules.nextText(active),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (songUris.isNotEmpty()) {
                    Button(onClick = { playAll(0) }) {
                        Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("播放全部（${songUris.size} 首）")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton(onClick = { showSongPicker = true }) {
                    Text(MusicPlaylistText.ADD_SONGS)
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { showReminder = true }) {
                    Text(MusicReminderText.TITLE)
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    manageMode = !manageMode
                    selectedUris = emptySet()
                }) {
                    Text(if (manageMode) "完成" else MusicPlaylistText.MANAGE)
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    val copied = repo.copy(playlistId)
                    notice = if (copied != null) {
                        MusicPlaylistText.created(copied.name)
                    } else {
                        MusicPlaylistText.ADD_MISSING
                    }
                    refresh()
                    if (copied != null) {
                        navController.navigateTyped(QfTypedRoute.PlaylistDetail(copied.id)) { launchSingleTop = true }
                    }
                }) {
                    Text(MusicPlaylistText.COPY)
                }
            }
            if (manageMode) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        MusicPlaylistText.CUSTOM_ORDER,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(onClick = {
                        repo.reverseSongs(playlistId)
                        refresh()
                    }) {
                        Text(MusicPlaylistText.SORT_REVERSE)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        if (selectedUris.isEmpty()) {
                            notice = MusicPlaylistText.ADD_NOTHING
                        } else {
                            val removed = repo.removeSongs(playlistId, selectedUris)
                            selectedUris = emptySet()
                            notice = when {
                                removed == null -> MusicPlaylistText.ADD_MISSING
                                removed > 0 -> MusicPlaylistText.removed(removed)
                                else -> MusicPlaylistText.ADD_NOTHING
                            }
                            refresh()
                        }
                    }) {
                        Text("${MusicPlaylistText.REMOVE}（${selectedUris.size}）")
                    }
                }
            }
            if (songUris.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.MusicNote, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("歌单还是空的", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "点上方「${MusicPlaylistText.ADD_SONGS}」从本地歌库挑选歌曲",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(songUris, key = { i, uri -> "uri_${i}_$uri" }) { index, uri ->
                        val m = metas[uri]
                        val checked = uri in selectedUris
                        ListItem(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (manageMode) {
                                    selectedUris = if (checked) selectedUris - uri else selectedUris + uri
                                } else {
                                    playAll(index)
                                }
                            },
                            leadingContent = {
                                if (manageMode) {
                                    Checkbox(checked = checked, onCheckedChange = { want ->
                                        selectedUris = if (want) selectedUris + uri else selectedUris - uri
                                    })
                                } else {
                                    Icon(
                                        Icons.Default.MusicNote,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            },
                            headlineContent = {
                                Text(
                                    m?.first ?: uri,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Medium,
                                )
                            },
                            supportingContent = {
                                Text(
                                    m?.second?.ifBlank { "本地音乐" } ?: "本地音乐",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (manageMode) {
                                        IconButton(
                                            onClick = {
                                                repo.moveSong(playlistId, index, index - 1)
                                                refresh()
                                            },
                                            enabled = index > 0,
                                        ) {
                                            Icon(
                                                Icons.Default.KeyboardArrowUp,
                                                "上移",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                repo.moveSong(playlistId, index, index + 1)
                                                refresh()
                                            },
                                            enabled = index < songUris.lastIndex,
                                        ) {
                                            Icon(
                                                Icons.Default.KeyboardArrowDown,
                                                "下移",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    if (!manageMode) {
                                        Text(
                                            formatPlaylistDuration(m?.third ?: 0L),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = {
                                        val removed = repo.removeSong(playlistId, uri)
                                        notice = if (removed) {
                                            MusicPlaylistText.removed(1)
                                        } else {
                                            MusicPlaylistText.ADD_FAILED
                                        }
                                        refresh()
                                    }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            MusicPlaylistText.REMOVE,
                                            Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditor && pl != null) {
        MusicPlaylistEditorSheet(
            title = MusicPlaylistText.EDIT,
            initialName = pl.name,
            initialDescription = pl.description,
            initialCoverUri = pl.coverUri,
            isEdit = true,
            original = pl,
            onDismiss = { showEditor = false },
            onSave = { name, description, coverUri ->
                repo.update(playlistId, name, description, coverUri)
                notice = MusicPlaylistText.SAVED
                showEditor = false
                refresh()
            },
        )
    }

    if (showSongPicker) {
        MusicPlaylistSongPickerSheet(
            title = MusicPlaylistText.ADD_TO,
            hint = MusicPlaylistText.PICK_SONGS,
            confirmLabel = MusicPlaylistText.ADD_ALL_TO,
            existingSongs = pl?.songUris?.toSet().orEmpty(),
            onDismiss = { showSongPicker = false },
            onConfirm = { selected ->
                val outcome = addSongsToPlaylist(repo, playlistId, pl?.name.orEmpty(), selected)
                notice = outcome.message
                showSongPicker = false
                refresh()
            },
        )
    }

    if (showReminder && pl != null) {
        MusicReminderSheet(
            playlistId = playlistId,
            playlistTitle = pl.name,
            onDismiss = {
                showReminder = false
                reminderTick += 1
            },
            onChanged = { reminderTick += 1 },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除歌单") },
            text = { Text("确定删除「${pl?.name.orEmpty()}」吗？歌单内的歌曲文件不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    repo.delete(playlistId)
                    showDeleteConfirm = false
                    navController.popBackStack()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") } }
        )
    }
}

// ===== 加入歌单弹层（音乐库歌曲行调用） =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    songUri: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember { LocalPlaylistRepository(context) }
    var playlists by remember { mutableStateOf(repo.all()) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .padding(horizontal = 20.dp)
                // ModalBottomSheet 默认不处理底部导航栏 inset，这里补上再留 24dp 呼吸位
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(MusicPlaylistText.ADD_TO, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            feedback?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(6.dp))
            if (playlists.isEmpty()) {
                Text("还没有歌单，先新建一个吧", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
                    itemsIndexed(playlists, key = { index, pl -> "${index}_${pl.id}" }) { index, pl ->
                        val contains = songUri in pl.songUris
                        ListItem(
                            modifier = Modifier.fillMaxWidth().clickable {
                                val added = repo.addSong(pl.id, songUri)
                                feedback = if (added) "已加入「${pl.name}」" else "已在「${pl.name}」中"
                                playlists = repo.all()
                            },
                            leadingContent = { Icon(Icons.Default.QueueMusic, null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary) },
                            headlineContent = { Text(pl.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text("${pl.songUris.size} 首") },
                            trailingContent = {
                                if (contains) {
                                    Text(
                                        MusicPlaylistText.CONTAINS_ALL,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(MusicPlaylistText.CREATE)
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(MusicPlaylistText.CREATE) },
            text = { MochiTextField(
                value = newName,
                onValueChange = { newName = it },
                placeholder = MusicPlaylistText.NAME,
                singleLine = true,
            ) },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        // 直接用 create 的返回值，不再靠 repo.all().last() 猜新建歌单
                        val created = repo.create(newName)
                        repo.addSong(created.id, songUri)
                        playlists = repo.all()
                        feedback = "已新建并加入"
                        newName = ""
                        showCreate = false
                    }
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("取消") } }
        )
    }
}

private fun formatPlaylistDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1_000L
    return "%d:%02d".format(java.util.Locale.ROOT, totalSeconds / 60L, totalSeconds % 60L)
}
