package com.toolbox.allinone.media

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.basic.MochiTextField


/**
 * 新建 / 编辑歌单弹层：名称、简介、封面（本地图片或跟随歌曲），带未保存更改放弃确认。
 * 仅操作本地存储，不申请额外权限：封面选择使用系统文件选择器的临时/持久读授权。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlaylistEditorSheet(
    title: String,
    initialName: String,
    initialDescription: String,
    initialCoverUri: String,
    isEdit: Boolean,
    original: LocalPlaylist? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, coverUri: String) -> Unit,
) {
    val context = LocalContext.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }
    var coverUri by remember(initialCoverUri) { mutableStateOf(initialCoverUri) }
    var showDiscard by remember { mutableStateOf(false) }

    val draft = MusicPlaylistDraft(
        playlistId = original?.id,
        name = name,
        description = description,
        coverUri = coverUri,
    )
    val dirty = if (isEdit && original != null) {
        MusicPlaylistRules.isEditDirty(original, draft)
    } else {
        MusicPlaylistRules.isCreateDirty(initialName, draft)
    }
    val canSave = MusicPlaylistRules.normalizedName(name, original?.name.orEmpty()).isNotBlank()

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            coverUri = uri.toString()
        }
    }

    fun requestClose() {
        if (dirty) showDiscard = true else onDismiss()
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = { requestClose() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            MochiTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = MusicPlaylistText.NAME,
                singleLine = true,
            )
            Spacer(Modifier.height(10.dp))
            MochiTextField(
                value = description,
                onValueChange = { description = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = MusicPlaylistText.DESCRIPTION,
                singleLine = false,
                maxLines = 4,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                MusicPlaylistText.COVER,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SongCoverImage(
                    uri = coverUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                    size = 64.dp,
                    title = name.ifBlank { title },
                    corner = 16.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (coverUri.isBlank()) MusicPlaylistText.COVER_AUTO else MusicPlaylistText.COVER,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { coverPicker.launch(arrayOf("image/*")) },
                        ) {
                            Text(MusicPlaylistText.COVER)
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = { coverUri = "" },
                            enabled = coverUri.isNotBlank(),
                        ) {
                            Text(MusicPlaylistText.COVER_AUTO)
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    onSave(name.trim(), description.trim(), coverUri.trim())
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(MusicPlaylistText.SAVE)
            }
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(MusicPlaylistText.DISCARD_TITLE) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscard = false
                        if (canSave) onSave(name.trim(), description.trim(), coverUri.trim())
                    },
                    enabled = canSave,
                ) { Text(MusicPlaylistText.SAVE) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscard = false
                    onDismiss()
                }) { Text(MusicPlaylistText.DISCARD) }
            },
        )
    }
}