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
import ui.feice.mochi.basic.MochiTextField


/** R99「本地音乐设置」面板：扫描/自动扫描、最短时长、隐藏文件夹、补全信息与写入标签说明。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicLocalSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(MusicLocalStore.load(context)) }
    var folderInput by remember { mutableStateOf("") }

    fun commit(next: MusicLocalSettings) {
        settings = MusicLocalStore.save(context, next)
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
            Text(MusicLocalText.TITLE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                MusicLocalText.SETTINGS,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))

            Text(MusicLocalText.SETTINGS_SCAN, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            LocalSwitchRow(MusicLocalText.AUTO_SCAN, MusicLocalText.AUTO_SCAN_DESC, settings.autoScan) {
                commit(settings.copy(autoScan = it))
            }
            LocalSwitchRow(MusicLocalText.MEDIA_STORE, MusicLocalText.MEDIA_STORE_DESC, settings.scanMediaStore) {
                commit(settings.copy(scanMediaStore = it))
            }

            Spacer(Modifier.height(10.dp))
            Text(MusicLocalText.MIN_DURATION, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicLocalRules.minDurationOptions().forEach { sec ->
                    val selected = settings.minDurationSec == sec
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        onClick = { commit(settings.copy(minDurationSec = sec)) },
                    ) {
                        Text(
                            MusicLocalRules.minDurationLabel(sec),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                MusicLocalText.MIN_DURATION_DESC,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            Text(MusicLocalText.SETTINGS_HIDDEN, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            if (settings.hiddenFolders.isEmpty()) {
                Text(
                    "未隐藏任何文件夹",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                settings.hiddenFolders.forEach { folder ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            folder,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                        )
                        TextButton(onClick = {
                            commit(MusicLocalStore.unhideFolder(context, folder))
                        }) {
                            Text(MusicLocalText.RESET)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            MochiTextField(
                value = folderInput,
                onValueChange = { folderInput = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = MusicLocalText.INFO_FOLDER,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    enabled = folderInput.isNotBlank(),
                    onClick = {
                        settings = MusicLocalStore.hideFolder(context, folderInput)
                        folderInput = ""
                    },
                ) { Text(MusicLocalText.HIDE_FOLDER) }
            }

            Spacer(Modifier.height(10.dp))
            Text(MusicLocalText.ENRICH_GROUP, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                MusicLocalRules.enrichStateText(settings.enrichMatched, settings.enrichMissing, settings.lastScanAt > 0),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LocalSwitchRow(MusicLocalText.OVERWRITE, MusicLocalText.OVERWRITE_DESC, settings.overwriteExisting) {
                commit(settings.copy(overwriteExisting = it))
            }
            LocalSwitchRow(MusicLocalText.WRITE_AFTER, MusicLocalText.WRITE_AFTER_DESC, settings.writeTagsAfter) {
                commit(settings.copy(writeTagsAfter = it))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                MusicLocalText.PRIVACY,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (settings.lastScanAt > 0L) {
                Spacer(Modifier.height(4.dp))
                Text(
                    MusicLocalRules.lastScanText(settings.lastScanAt, settings.lastScanCount) { ms ->
                        java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))
                    }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(MusicLocalText.CLOSE) }
            }
        }
    }
}

@Composable
private fun LocalSwitchRow(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QfSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
