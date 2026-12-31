package com.toolbox.allinone.media

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QueueMusic

/**
 * 「选择歌单」弹层：从全部本地自建歌单中选一个目标，用于批量添加歌曲。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlaylistTargetPickerSheet(
    playlists: List<LocalPlaylist>,
    onDismiss: () -> Unit,
    onPick: (LocalPlaylist) -> Unit,
) {
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                MusicPlaylistText.PICK,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                MusicPlaylistText.CUSTOM,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            if (playlists.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        MusicPlaylistText.CUSTOM_NONE,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        ListItem(
                            modifier = Modifier.fillMaxWidth().clickable { onPick(pl) },
                            leadingContent = {
                                SongCoverImage(
                                    uri = pl.coverUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                                    size = 44.dp,
                                    title = pl.name,
                                    corner = 12.dp,
                                )
                            },
                            headlineContent = {
                                Text(
                                    pl.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Medium,
                                )
                            },
                            supportingContent = {
                                Text(
                                    buildString {
                                        append("${pl.songUris.size} 首")
                                        if (pl.description.isNotBlank()) {
                                            append(" · ${pl.description.trim()}")
                                        }
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = {
                                Icon(
                                    Icons.Default.QueueMusic,
                                    null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("关闭")
            }
        }
    }
}

/**
 * 本地歌曲多选弹层：勾选要加入歌单的本地歌曲，已存在于目标歌单的歌曲标记为「已在歌单」并禁用勾选。
 * 仅在本地 MediaStore 读取，不联网、不新增权限。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlaylistSongPickerSheet(
    title: String = MusicPlaylistText.ADD_TO,
    hint: String = MusicPlaylistText.PICK_SONGS,
    confirmLabel: String = MusicPlaylistText.ADD_ALL_TO,
    existingSongs: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    var songs by remember { mutableStateOf<List<LibrarySong>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        songs = runCatching { scanAudioLibrary(context) }.getOrDefault(emptyList())
        loading = false
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        hint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selected.isNotEmpty()) {
                    Text(
                        "${MusicPlaylistText.SOURCE_PENDING} · ${selected.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (selected.isEmpty()) "${MusicPlaylistText.SOURCE_LOCAL} · ${songs.size} 首"
                else "${MusicPlaylistText.SOURCE_PENDING} · ${selected.size} 首",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            feedback?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(8.dp))
            when {
                loading -> {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text("加载中…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                songs.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text(
                            MusicPlaylistText.SOURCE_EMPTY,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    ) {
                        items(songs, key = { it.uri.toString() }) { song ->
                            val uri = song.uri.toString()
                            val already = uri in existingSongs
                            val checked = uri in selected
                            ListItem(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !already) {
                                    selected = if (checked) selected - uri else selected + uri
                                    feedback = null
                                },
                                leadingContent = {
                                    Checkbox(
                                        checked = checked,
                                        enabled = !already,
                                        onCheckedChange = { want ->
                                            selected = if (want) selected + uri else selected - uri
                                            feedback = null
                                        },
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        song.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        "${song.artist} · ${song.album}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent = {
                                    if (already) {
                                        Text(
                                            MusicPlaylistText.PRESENT,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val picked = selected.toList()
                    when {
                        picked.isEmpty() -> feedback = MusicPlaylistText.ADD_NOTHING
                        MusicPlaylistRules.sanitizeIncoming(picked).isEmpty() ->
                            feedback = MusicPlaylistText.ADD_INVALID
                        else -> onConfirm(MusicPlaylistRules.sanitizeIncoming(picked))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(confirmLabel)
            }
        }
    }
}