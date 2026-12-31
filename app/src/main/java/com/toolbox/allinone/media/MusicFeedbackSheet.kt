package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfPopupDefaults

/** R105 不感兴趣原因确认对话框：歌曲可选 5 个原因，歌手仅一个明确原因。 */
@Composable
fun MusicDislikeDialog(
    target: DislikeTarget,
    onConfirm: (MusicDislikeReason) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember(target) { MusicDislikeRules.optionsFor(target) }
    var selected by remember(target) { mutableStateOf<MusicDislikeReason?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(MusicDislikeText.TITLE) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    target.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (target.type == MusicFeedbackType.ARTIST) "选择后将暂时不推荐这位歌手"
                    else "选择原因后减少这类推荐，可在「${MusicFeedbackText.TITLE}」中撤销",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                options.forEach { option ->
                    val active = selected == option.reason
                    Surface(
                        onClick = { selected = option.reason },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            option.label,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selected?.let { reason ->
                        onConfirm(reason)
                        onDismiss()
                    }
                },
                enabled = selected != null,
            ) { Text(MusicDislikeText.CONFIRM) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

/** R105「不感兴趣的内容」面板：列出暂不推荐的歌曲/歌手、原因、到期时间并支持撤销。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicFeedbackSheet(
    records: List<MusicFeedbackRecord>,
    onUndo: (MusicFeedbackRecord) -> Boolean,
    onDismiss: () -> Unit,
) {
    var localRecords by remember(records) { mutableStateOf(records) }
    var message by remember { mutableStateOf<String?>(null) }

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
                MusicFeedbackText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                MusicFeedbackText.SUPPRESSED + " · 到期后自动恢复推荐，撤销会立即解除屏蔽",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            message?.let { text ->
                Spacer(Modifier.height(8.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            listOf(MusicFeedbackType.TRACK, MusicFeedbackType.ARTIST).forEach { type ->
                val items = localRecords.filter { it.type == type }
                Spacer(Modifier.height(14.dp))
                Text(
                    MusicDislikeRules.typeLabel(type),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                if (items.isEmpty()) {
                    Text(
                        MusicFeedbackText.EMPTY,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    items.forEach { record ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        ) {
                            Row(
                                Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        record.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        MusicDislikeRules.reasonLabel(
                                            record.reason,
                                            if (record.type == MusicFeedbackType.ARTIST) record.label else "",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        MusicDislikeRules.untilLabel(record),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val ok = onUndo(record)
                                        if (ok) {
                                            localRecords = localRecords.filterNot {
                                                it.type == record.type && it.key == record.key
                                            }
                                            message = MusicFeedbackText.UNDONE
                                        } else {
                                            message = MusicFeedbackText.UNDO_FAILED
                                        }
                                    },
                                ) { Text(MusicFeedbackText.UNDO) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    }
}