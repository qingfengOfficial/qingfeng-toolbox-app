package com.toolbox.allinone.media

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import kotlinx.coroutines.launch

/**
 * R96 导入歌单面板：
 * 平台选择（自动识别 / 6 平台）→ 分享链接或歌单编号 → 粘贴 / 识别 → 进度与错误提示 →
 * 导入 / 更新到本机（qf_music_imports）→ 打开歌单并点曲目播放 / 导入其他歌单。
 * 网易云走公开歌单接口；其它平台复用账号登录与桥接曲目读取。
 */
@Composable
fun MusicImportSheet(
    navController: NavController,
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    MochiMaterialTheme(useMochiControls = true) { MusicImportSheetContent(navController, container, onDismiss) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicImportSheetContent(
    navController: NavController,
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val playbackController = remember { MusicPlaybackController(context, container.media) }
    var selectedPlatform by remember { mutableStateOf<MusicImportPlatform?>(null) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var progressGot by remember { mutableStateOf(0) }
    var progressTotal by remember { mutableStateOf(0) }
    var resolved by remember { mutableStateOf<MusicImportPlaylist?>(null) }
    var resolvedExists by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<MusicImportPlaylist?>(null) }
    var savedList by remember { mutableStateOf(MusicImportStore.all(context)) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var playingKey by remember { mutableStateOf<String?>(null) }

    fun resetToInput() {
        input = ""
        selectedPlatform = null
        busy = false
        progressGot = 0
        progressTotal = 0
        resolved = null
        resolvedExists = false
        detail = null
        error = null
        notice = null
        playingKey = null
        savedList = MusicImportStore.all(context)
    }

    fun resolve() {
        when (val parsed = MusicImportRules.parse(input, selectedPlatform)) {
            is MusicImportParseResult.Error -> {
                error = parsed.message
                resolved = null
                resolvedExists = false
                notice = null
            }
            is MusicImportParseResult.Resolved -> {
                busy = true
                error = null
                notice = null
                resolved = null
                resolvedExists = false
                progressGot = 0
                progressTotal = 0
                scope.launch {
                    val result = MusicImportRepository.fetch(context, parsed.query) { got, total ->
                        scope.launch {
                            progressGot = got
                            progressTotal = total
                        }
                    }
                    busy = false
                    val playlist = result.playlist
                    if (playlist == null) {
                        error = result.error ?: MusicImportText.ERROR_PLAYLIST
                    } else {
                        resolved = playlist
                        resolvedExists = MusicImportStore.get(context, playlist.platformId, playlist.playlistId) != null
                    }
                }
            }
        }
    }

    fun saveResolved(openAfter: Boolean) {
        val source = resolved ?: return
        val existed = MusicImportStore.get(context, source.platformId, source.playlistId) != null
        val saved = MusicImportStore.save(context, source)
        resolved = saved
        resolvedExists = false
        savedList = MusicImportStore.all(context)
        notice = (if (existed) MusicImportText.UPDATED else MusicImportText.IMPORTED)
            .replace("%1\$s", saved.name)
        if (openAfter) detail = saved
    }

    fun playTrack(track: MusicImportTrack) {
        if (playingKey != null) return
        playingKey = "${track.platformId}:${track.id}"
        notice = null
        scope.launch {
            try {
                val song = MusicImportRepository.resolvePlayable(context, track)
                if (song == null) {
                    notice = MusicImportText.NO_PLAYABLE
                    return@launch
                }
                val result = try {
                    playbackController.startSong(song, listOf(song))
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                if (result == null) {
                    notice = MusicImportText.PLAY_FAILED
                } else {
                    navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
                    onDismiss()
                }
            } finally {
                playingKey = null
            }
        }
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss,
    ) {
        val currentDetail = detail
        if (currentDetail != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
            ) {
                Text(
                    currentDetail.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${currentDetail.platform?.let { MusicImportRules.platformLabel(it) } ?: currentDetail.platformId} · ${currentDetail.trackCount} 首",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (currentDetail.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        currentDetail.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val message = notice ?: if (playingKey != null) MusicImportText.PLAYING else null
                if (message != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (notice == MusicImportText.NO_PLAYABLE || notice == MusicImportText.PLAY_FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                ) {
                    itemsIndexed(
                        currentDetail.tracks,
                        key = { _, track -> "${track.platformId}:${track.id}" },
                    ) { index, track ->
                        val active = playingKey == "${track.platformId}:${track.id}"
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = playingKey == null) { playTrack(track) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(28.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (track.artist.isNotBlank()) {
                                    Text(
                                        track.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            if (active) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    "播放",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { resetToInput() }) {
                        Text(MusicImportText.ANOTHER)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(MusicImportText.DONE)
                    }
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Text(
                MusicImportText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                MusicImportText.LOGIN_HINT,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            Text(
                MusicImportText.PLATFORM,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MochiChip(
                    label = MusicImportText.AUTO,
                    selected = selectedPlatform == null,
                    onClick = {
                        selectedPlatform = null
                        error = null
                    },
                )
                MusicImportRules.platformOptions().forEach { platform ->
                    MochiChip(
                        label = MusicImportRules.platformLabel(platform),
                        selected = selectedPlatform == platform,
                        onClick = {
                            selectedPlatform = platform
                            error = null
                        },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            MochiTextField(
                value = input,
                onValueChange = {
                    input = it
                    error = null
                    notice = null
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = MusicImportText.INPUT,
                singleLine = false,
                maxLines = 3,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = {
                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                    if (pasted.isNotBlank()) {
                        input = pasted
                        error = null
                        notice = null
                    }
                }) {
                    Text(MusicImportText.PASTE)
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = { resolve() },
                    enabled = input.isNotBlank() && !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(MusicImportText.RESOLVE)
                }
            }

            if (busy) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        buildString {
                            append(MusicImportText.RESOLVING)
                            if (progressTotal > 0) {
                                append(" · ")
                                append(MusicImportRules.progressText(progressGot, progressTotal))
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            error?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            notice?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            resolved?.let { playlist ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            playlist.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${playlist.platform?.let { MusicImportRules.platformLabel(it) } ?: playlist.platformId} · ${playlist.trackCount} 首",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (progressTotal > 0) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                MusicImportRules.progressText(progressGot, progressTotal),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (playlist.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                playlist.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { saveResolved(openAfter = false) }) {
                                Text(if (resolvedExists) MusicImportText.UPDATE else MusicImportText.CONFIRM)
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = { saveResolved(openAfter = true) }) {
                                Text(MusicImportText.OPEN)
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = { resetToInput() }) {
                                Text(MusicImportText.ANOTHER)
                            }
                        }
                    }
                }
            }

            if (savedList.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    MusicImportText.SAVED_TITLE,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(6.dp))
                savedList.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${item.platform?.let { MusicImportRules.platformLabel(it) } ?: item.platformId} · ${item.trackCount} 首",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = {
                                    detail = item
                                    error = null
                                    notice = null
                                }) {
                                    Text(MusicImportText.OPEN)
                                }
                                TextButton(onClick = {
                                    MusicImportStore.remove(context, item.platformId, item.playlistId)
                                    savedList = MusicImportStore.all(context)
                                    notice = MusicImportText.REMOVED
                                }) {
                                    Text(
                                        MusicImportText.REMOVE,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(MusicImportText.DONE)
            }
            }
        }
    }
}