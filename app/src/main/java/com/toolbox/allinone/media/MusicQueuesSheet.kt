package com.toolbox.allinone.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import ui.feice.mochi.basic.MochiTextField


/**
 * 播放列表（多播放队列）管理面板：全部播放列表、新建空白/复制当前/在新播放列表中播放、
 * 切换、重命名与删除确认。数据只来自本机 MusicQueueStore，不联网。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicQueuesSheet(
    state: MusicQueuesState,
    currentQueueCount: Int,
    notice: String?,
    onSwitch: (String) -> Unit,
    onCreateBlank: () -> Unit,
    onCreateCopy: () -> Unit,
    onPlayNew: () -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var manage by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MusicQueueProfile?>(null) }
    var deleteTarget by remember { mutableStateOf<MusicQueueProfile?>(null) }
    val active = state.active
    val atLimit = state.queues.size >= MusicQueues.MAX_QUEUES
    val onlyOne = state.queues.size <= 1

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 40.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    MusicQueuesText.TITLE,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = { manage = !manage; showNew = false }) {
                    Text(if (manage) MusicQueuesText.DONE else MusicQueuesText.MANAGE)
                }
                TextButton(onClick = { showNew = !showNew; manage = false }) {
                    Text(MusicQueuesText.NEW)
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${MusicQueuesText.ALL} · ${state.queues.size}/${MusicQueues.MAX_QUEUES}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (atLimit) {
                    Text(
                        MusicQueuesText.full(MusicQueues.MAX_QUEUES),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (notice != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        notice,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (showNew) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth().padding(8.dp)) {
                        TextButton(
                            onClick = { onCreateBlank(); showNew = false },
                            enabled = !atLimit,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(MusicQueuesText.NEW_BLANK) }
                        TextButton(
                            onClick = { onCreateCopy(); showNew = false },
                            enabled = !atLimit,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(MusicQueuesText.NEW_COPY) }
                        TextButton(
                            onClick = { onPlayNew(); showNew = false },
                            enabled = !atLimit && active?.songs?.isNotEmpty() == true,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(MusicQueuesText.PLAY_NEW) }
                        if (atLimit) {
                            Text(
                                MusicQueuesText.full(MusicQueues.MAX_QUEUES),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.queues.forEach { queue ->
                    val isActive = queue.id == state.activeId
                    val count = if (isActive) currentQueueCount else queue.songs.size
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                            )
                            .padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        queue.name,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (isActive) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        ) {
                                            Text(
                                                MusicQueuesText.IN_USE,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (count > 0) "共 $count 首" else MusicQueuesText.EMPTY_QUEUE,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!isActive) {
                                TextButton(onClick = { onSwitch(queue.id) }) {
                                    Text(MusicQueuesText.SWITCH)
                                }
                            }
                        }
                        if (manage) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(onClick = { renameTarget = queue }) {
                                    Text(MusicQueuesText.RENAME)
                                }
                                TextButton(
                                    onClick = { deleteTarget = queue },
                                    enabled = !onlyOne,
                                ) {
                                    Text(MusicQueuesText.DELETE)
                                }
                            }
                        }
                    }
                }
            }
            if (onlyOne) {
                Spacer(Modifier.height(8.dp))
                Text(
                    MusicQueuesText.LAST,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showNew && atLimit) {
                    Text(
                        MusicQueuesText.full(MusicQueues.MAX_QUEUES),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(MusicQueuesText.CLOSE)
                }
            }
        }
    }

    renameTarget?.let { target ->
        RenameQueueDialog(
            target = target,
            onConfirm = { name ->
                onRename(target.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }
    deleteTarget?.let { target ->
        DeleteQueueDialog(
            target = target,
            isActive = target.id == state.activeId,
            onlyOne = onlyOne,
            onConfirm = {
                onDelete(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun RenameQueueDialog(
    target: MusicQueueProfile,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(target.id, target.name) { mutableStateOf(target.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(MusicQueuesText.RENAME) },
        text = {
            MochiTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = MusicQueuesText.NAME,
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
            ) { Text(MusicQueuesText.SAVE) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(MusicQueuesText.CANCEL) }
        },
    )
}

@Composable
private fun DeleteQueueDialog(
    target: MusicQueueProfile,
    isActive: Boolean,
    onlyOne: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(MusicQueuesText.deleteTitle(target.name)) },
        text = {
            Text(if (isActive) MusicQueuesText.DELETE_ACTIVE else MusicQueuesText.DELETE_INACTIVE)
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !onlyOne) {
                Text(MusicQueuesText.DELETE)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(MusicQueuesText.CANCEL) }
        },
    )
}