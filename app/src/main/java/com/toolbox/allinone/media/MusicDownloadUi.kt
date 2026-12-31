package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.core.storage.AppStorage
import com.toolbox.allinone.ui.theme.QfButton
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfShape
import com.toolbox.allinone.ui.theme.QfTextButton
import com.toolbox.allinone.ui.theme.QfCheckbox

/**
 * 音乐下载音质与保存位置文案（所有入口共用）。
 *
 * 保存位置固定为公共 `Download/清风工具箱/music`，不再让用户在系统文件管理器里
 * 自己找目录；没有「所有文件访问」权限时 MusicDownloader 会自动走 MediaStore.Downloads
 * 写同一个可见目录，不需要 SAF 授权。
 */
object MusicDownloadQuality {
    const val STANDARD = "128k"
    const val HIGH = "320k"
    const val LOSSLESS = "flac"

    data class Option(
        val value: String,
        val label: String,
        val detail: String,
        val badge: String = "",
    )

    val options: List<Option> = listOf(
        Option(STANDARD, "标准 · 128k MP3", "体积小，适合省流量；可另存同名歌词 .lrc"),
        Option(HIGH, "高品 · 320k MP3", "日常推荐；自动尝试内嵌封面与歌词", "推荐"),
        Option(LOSSLESS, "无损 · FLAC", "保留原始音质；自动尝试内嵌封面与歌词", "音质最好"),
    )

    fun label(value: String): String = when (value.lowercase()) {
        "128k" -> "标准 128k"
        "320k" -> "高品 320k"
        "flac" -> "无损 FLAC"
        else -> value
    }

    fun folderDisplayName(): String = "Download/${AppStorage.ROOT}/${AppStorage.MUSIC}"

    fun folderFile(): String = "${AppStorage.ROOT}/${AppStorage.MUSIC}"

    fun normalize(value: String): String = when (value.lowercase()) {
        "flac", "lossless", "无损" -> LOSSLESS
        "128k", "standard", "标准" -> STANDARD
        else -> HIGH
    }
}

/**
 * 统一的音乐下载确认窗：标题、歌曲信息、固定保存位置、三档音质与歌词选项。
 * 所有下载入口（歌曲/播放器/歌单/账号歌单）共用，避免每个页面各写一套简陋弹窗。
 */
@Composable
fun MusicDownloadDialog(
    title: String,
    subtitle: String,
    initialQuality: String = MusicDownloadQuality.HIGH,
    note: String? = null,
    batchCount: Int = 1,
    busy: Boolean = false,
    initialLyric: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (quality: String, alsoLyric: Boolean) -> Unit,
) {
    val safeInitial = MusicDownloadQuality.normalize(initialQuality)
    var quality by rememberSaveable(safeInitial) { mutableStateOf(safeInitial) }
    var alsoLyric by rememberSaveable(initialLyric) { mutableStateOf(initialLyric) }
    val isBatch = batchCount > 1

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = QfPopupDefaults.dialogShape,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        icon = {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Download, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 固定保存位置：不再打开文件管理器选目录
                Surface(
                    shape = QfShape.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("保存到清风工具箱", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                MusicDownloadQuality.folderDisplayName(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            "自动创建",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Text("选择音质", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    MusicDownloadQuality.options.forEach { option ->
                        val selected = quality == option.value
                        Surface(
                            shape = QfShape.medium,
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            ),
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { quality = option.value },
                        ) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (selected) "已选择" else "未选择",
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            option.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (option.badge.isNotBlank()) {
                                            Text(
                                                option.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 1.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        option.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !busy) { alsoLyric = !alsoLyric }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QfCheckbox(checked = alsoLyric, onCheckedChange = { alsoLyric = it }, enabled = !busy)
                    Column(Modifier.weight(1f)) {
                        Text("同时保存歌词（.lrc）", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(
                            if (quality == MusicDownloadQuality.STANDARD) "标准音质默认不内嵌歌词，勾选后在 music 目录另存同名 .lrc"
                            else "高品质会尝试内嵌封面与歌词；勾选后再额外另存同名 .lrc",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!note.isNullOrBlank()) {
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isBatch) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        Text(
                            "共 $batchCount 首，逐首顺序下载，全部保存到 music 目录",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            QfButton(
                enabled = !busy,
                onClick = { onConfirm(quality, alsoLyric) },
            ) {
                Text(if (busy) "处理中…" else if (isBatch) "下载 $batchCount 首" else "开始下载")
            }
        },
        dismissButton = {
            QfTextButton(enabled = !busy, onClick = onDismiss) { Text("取消") }
        },
    )
}
