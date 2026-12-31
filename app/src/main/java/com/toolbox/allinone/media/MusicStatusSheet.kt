package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfSwitch

/**
 * R98「状态栏歌词」设置面板：SuperLyric 服务探测、显示开关、内容选项、状态栏偏移与恢复默认。
 * 设置即时保存并通过 [MusicStatusController.applySettings] 刷新常驻通知。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicStatusSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(MusicStatusStore.load(context)) }
    var probe by remember { mutableStateOf(MusicStatusController.probeSuperLyric(context)) }
    var showing by remember { mutableStateOf(MusicStatusLyricRuntime.isShowing) }
    var showResetConfirm by remember { mutableStateOf(false) }

    fun commit(next: MusicStatusSettings) {
        settings = MusicStatusController.applySettings(context, next)
        showing = MusicStatusLyricRuntime.isShowing
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Text(
                MusicStatusText.LYRICS,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                MusicStatusText.LYRICS_SERVICE,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                MusicStatusController.probeStatusText(probe),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = {
                            probe = MusicStatusController.probeSuperLyric(context)
                        }) {
                            Text(MusicStatusText.LYRICS_RECHECK)
                        }
                    }
                    if (showing) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            MusicStatusText.LYRICS_SHOWING,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "歌词通过独立常驻通知显示；SuperLyric 仅探测服务状态，不向其发布歌词。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            Text(
                MusicStatusText.LYRICS_SECTION_CONTENT,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            StatusSwitchRow(
                title = MusicStatusText.LYRICS_ENABLE,
                checked = settings.enabled,
                onCheckedChange = { commit(settings.copy(enabled = it)) },
            )
            StatusSwitchRow(
                title = MusicStatusText.LYRICS_ALBUM,
                checked = settings.includeAlbum,
                onCheckedChange = { commit(settings.copy(includeAlbum = it)) },
            )
            StatusSwitchRow(
                title = MusicStatusText.LYRICS_CASTING,
                checked = settings.showWhenCasting,
                onCheckedChange = { commit(settings.copy(showWhenCasting = it)) },
            )
            StatusSwitchRow(
                title = MusicStatusText.LYRICS_CREDITS,
                checked = settings.hideCredits,
                onCheckedChange = { commit(settings.copy(hideCredits = it)) },
            )
            StatusSwitchRow(
                title = MusicStatusText.LYRICS_KARAOKE,
                checked = settings.karaoke,
                onCheckedChange = { commit(settings.copy(karaoke = it)) },
            )
            StatusSwitchRow(
                title = MusicStatusText.LYRICS_FOLLOW_OFFSET,
                checked = settings.followOffset,
                onCheckedChange = { commit(settings.copy(followOffset = it)) },
            )
            StatusSwitchRow(
                title = MusicStatusText.LYRICS_TITLE_FALLBACK,
                checked = settings.titleFallback,
                onCheckedChange = { commit(settings.copy(titleFallback = it)) },
            )

            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            MusicStatusText.LYRICS_OFFSET,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        TextButton(
                            onClick = {
                                commit(settings.copy(offsetDp = settings.offsetDp - MusicStatusRules.STEP_DP))
                            },
                            enabled = settings.offsetDp > MusicStatusRules.MIN_OFFSET_DP,
                        ) {
                            Text("−")
                        }
                        Text(
                            MusicStatusRules.offsetLabel(settings.offsetDp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        TextButton(
                            onClick = {
                                commit(settings.copy(offsetDp = settings.offsetDp + MusicStatusRules.STEP_DP))
                            },
                            enabled = settings.offsetDp < MusicStatusRules.MAX_OFFSET_DP,
                        ) {
                            Text("+")
                        }
                    }
                    Text(
                        "系统通知无法调整状态栏垂直位置，偏移值仅保存并在面板回显。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { showResetConfirm = true }) {
                    Text(MusicStatusText.RESET)
                }
                TextButton(
                    onClick = {
                        showing = MusicStatusLyricRuntime.isShowing
                        onDismiss()
                    },
                ) {
                    Text(MusicStatusText.CLOSE)
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(MusicStatusText.LYRICS_RESET_CONFIRM) },
            confirmButton = {
                TextButton(onClick = {
                    settings = MusicStatusController.resetSettings(context)
                    showing = MusicStatusLyricRuntime.isShowing
                    showResetConfirm = false
                }) {
                    Text(MusicStatusText.CONFIRM)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(MusicStatusText.CANCEL)
                }
            },
        )
    }
}

@Composable
private fun StatusSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        QfSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
