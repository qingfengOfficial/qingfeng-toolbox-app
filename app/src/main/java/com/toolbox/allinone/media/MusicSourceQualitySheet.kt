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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfErrorColor
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfShape
import com.toolbox.allinone.ui.theme.QfSuccessColor

/**
 * R139 播放页「音源与音质」独立面板。
 *
 * 旧版把 6 个音质名塞进同一行 TextButton、音源用一排小 chip，选中态只靠加粗，
 * 切换中/成功/失败也只有屏幕底部一条很小的提示，用户感知不到。新版：
 *  - 单独的可滚动底部面板，顶部显示“当前实际播放”与“偏好选择”；
 *  - 音源、音质各自用整行选择卡，选中态有底色 + 边框 + 勾选图标；
 *  - 切换中显示进度条并禁用选项；成功/失败显示整块彩色反馈条（由播放页状态传入）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicSourceQualitySheet(
    currentSource: String,
    currentQuality: String,
    actualSource: String,
    actualQuality: String,
    isLocal: Boolean,
    switchingKind: String?,
    notice: String?,
    noticeError: Boolean,
    onSource: (String) -> Unit,
    onQuality: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val busy = switchingKind != null
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = { if (!busy) onDismiss() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                    Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("音源与音质", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        if (isLocal) "当前是本地文件，仅可查看不能切换" else "点选后立即按所选音源/音质重新取链并切换当前播放",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss, enabled = !busy) { Icon(Icons.Default.Close, "关闭") }
            }

            // 当前播放状态卡：区分“实际出声”与“用户偏好”
            Surface(
                shape = QfShape.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CurrentInfoCell(
                            label = "当前实际播放",
                            value = if (isLocal) "本地文件" else "${actualSource.ifBlank { "未知音源" }} · ${MusicPlaybackPreferences.qualityDisplayName(actualQuality.ifBlank { "未知" })}",
                            accent = true,
                            modifier = Modifier.weight(1f),
                        )
                        CurrentInfoCell(
                            label = "当前偏好",
                            value = "${MusicPlaybackPreferences.sourceDisplayName(currentSource)} · ${MusicPlaybackPreferences.qualityDisplayName(currentQuality)}",
                            accent = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (isLocal) {
                        Text(
                            "本地文件已固定为文件本身的音质，切换音源/音质只对在线歌曲生效。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (busy) {
                Surface(
                    shape = QfShape.medium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            "正在切换${switchingKind.orEmpty()}…",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        QfLinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp))
                        Text(
                            "正在重新获取播放地址，请稍候（最长约 12–18 秒）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            notice?.takeIf { it.isNotBlank() }?.let { text ->
                val accent = if (noticeError) QfErrorColor else QfSuccessColor
                Surface(
                    shape = QfShape.medium,
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (noticeError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                            null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (noticeError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Text("音源", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                "严格按所选音源取链；取不到时保持当前播放，不会偷偷换回网易云。自动 = 多平台择优，JS = 只用已启用脚本。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MusicPlaybackPreferences.SELECTABLE_SOURCES.forEach { source ->
                    ChoiceCard(
                        title = MusicPlaybackPreferences.sourceDisplayName(source),
                        subtitle = sourceHelp(source),
                        selected = currentSource == source,
                        enabled = !busy && !isLocal,
                        onClick = { onSource(source) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("音质", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                "按当前音源能力协商；源只提供较低档位时会明确提示“实际音质”，不会假装已切到无损。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val qualities = listOf(
                MusicPlaybackPreferences.AUTO,
                MusicPlaybackPreferences.ULTRA_SAVER,
                MusicPlaybackPreferences.STANDARD,
                MusicPlaybackPreferences.HIGH,
                MusicPlaybackPreferences.EXTREME,
                MusicPlaybackPreferences.LOSSLESS,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                qualities.forEach { quality ->
                    ChoiceCard(
                        title = MusicPlaybackPreferences.qualityDisplayName(quality),
                        subtitle = qualityHelp(quality),
                        selected = currentQuality == quality,
                        enabled = !busy && !isLocal,
                        onClick = { onQuality(quality) },
                    )
                }
            }
            Text(
                "提示：本次切换只作用于当前歌曲；所选偏好会保存，后续在线歌曲继续沿用。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun CurrentInfoCell(label: String, value: String, accent: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = QfShape.medium,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.28f else 0.16f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        ),
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (selected) "已选择" else "未选择",
                tint = when {
                    selected -> MaterialTheme.colorScheme.primary
                    enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                },
                modifier = Modifier.size(19.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = when {
                        selected -> MaterialTheme.colorScheme.primary
                        enabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    },
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.6f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Text(
                    "当前",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun sourceHelp(source: String): String = when (source) {
    MusicPlaybackPreferences.AUTO -> "多平台择优：优先已启用的 JS 音源，失败后按平台兜底"
    MusicPlaybackPreferences.JS -> "只使用已启用的 JS 音源，不绑定具体平台"
    MusicPlaybackPreferences.QQ -> "严格使用 QQ 音乐取链；需要登录或 JS 源支持"
    MusicPlaybackPreferences.KUWO -> "严格使用酷我音源取链"
    MusicPlaybackPreferences.KUGOU -> "严格使用酷狗音源；取链依赖已启用 JS 源"
    MusicPlaybackPreferences.NETEASE -> "严格使用网易云音源；失败时不再换到其它平台"
    MusicPlaybackPreferences.MIGU -> "咪咕只做目录匹配，确认有同曲后用其它平台取同曲"
    else -> ""
}

private fun qualityHelp(quality: String): String = when (quality) {
    MusicPlaybackPreferences.AUTO -> "按当前网络与省流策略自动决定，约 192k / 128k"
    MusicPlaybackPreferences.ULTRA_SAVER -> "96k，最省流量，适合长时间外放/流量紧张"
    MusicPlaybackPreferences.STANDARD -> "128k MP3，均衡流量与听感"
    MusicPlaybackPreferences.HIGH -> "192k，部分 JS 源无此档时自动取可用档"
    MusicPlaybackPreferences.EXTREME -> "320k MP3，多数平台与 JS 源可用"
    MusicPlaybackPreferences.LOSSLESS -> "FLAC 无损，需要音源/账号支持，否则会提示实际档位"
    else -> ""
}
