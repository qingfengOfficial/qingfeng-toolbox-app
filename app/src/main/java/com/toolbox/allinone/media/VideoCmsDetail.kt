package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

internal data class VideoCmsEpisode(
    val index: Int,
    val title: String,
    val url: String,
)

internal data class VideoCmsLine(
    val name: String,
    val episodes: List<VideoCmsEpisode>,
)

/**
 * Apple CMS puts play lines in [playFrom] and their episodes in [playUrl]. Both use
 * `$$$` as the line separator; an individual episode is `label$url` and episodes in
 * one line use `#`. Some providers omit labels, so a positional fallback is kept.
 */
internal fun parseAppleCmsPlayLines(playFrom: String, playUrl: String): List<VideoCmsLine> {
    val rawLines = playUrl.split("$$$").map { it.trim() }.filter { it.isNotBlank() }.take(6)
    if (rawLines.isEmpty()) return emptyList()
    val lineNames = playFrom.split("$$$").map { it.trim() }.filter { it.isNotBlank() }
    return rawLines.mapIndexed { lineIndex, rawLine ->
        var episodeIndex = 0
        val episodes = buildList {
            for (part in rawLine.split('#')) {
                val trimmed = part.trim()
                if (trimmed.isBlank()) continue
                val candidate = if (trimmed.contains('$')) trimmed.substringAfterLast('$').trim() else trimmed
                if (!isHttpUrl(candidate)) continue
                val label = if (trimmed.contains('$')) {
                    trimmed.substringBeforeLast('$').trim()
                        .replace("&nbsp;", " ")
                        .replace("&amp;", "&")
                        .take(80)
                } else ""
                episodeIndex++
                add(
                    VideoCmsEpisode(
                        index = episodeIndex,
                        title = label.ifBlank { "第${episodeIndex}集" },
                        url = candidate.take(2048),
                    )
                )
                if (size >= 500) break
            }
        }
        VideoCmsLine(
            name = lineNames.getOrNull(lineIndex)?.take(24).orEmpty().ifBlank { "线路 ${lineIndex + 1}" },
            episodes = episodes,
        )
    }.filter { it.episodes.isNotEmpty() }
}

@Composable
internal fun VideoCmsDetailDialog(
    entry: VideoEntry,
    onDismiss: () -> Unit,
    onPlay: (VideoCmsLine, VideoCmsEpisode) -> Unit,
    /** 可选：进入 9:16 竖屏连播；为空时不显示入口。 */
    onVerticalPlay: ((VideoCmsLine, VideoCmsEpisode) -> Unit)? = null,
) {
    val lines = entry.cmsLines
    if (lines.isEmpty()) return
    val seriesTitle = entry.cmsSeriesTitle.ifBlank { entry.title }
    var selectedLineName by remember(entry.id, entry.url, entry.cmsLineName) {
        mutableStateOf(
            entry.cmsLineName.takeIf { name -> lines.any { it.name == name } }
                ?: lines.first().name
        )
    }
    val selectedLine = lines.firstOrNull { it.name == selectedLineName } ?: lines.first()
    val episodeCount = lines.sumOf { it.episodes.size }
    // 竖屏入口从当前高亮集开始；把集数写在按钮上，避免用户以为只能从头看。
    val currentEpisodeIndex = selectedLine.episodes.indexOfFirst { it.url == entry.url }
    val verticalLabel = if (currentEpisodeIndex >= 0) "竖屏 · 第${currentEpisodeIndex + 1}集" else "竖屏连播"
    val meta = listOf(entry.year, entry.area, entry.remarks)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 12.dp, vertical = 20.dp),
            shape = QfPopupDefaults.dialogShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            Column(Modifier.fillMaxHeight().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("剧集详情", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(
                            seriesTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(13.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Surface(
                                modifier = Modifier.width(106.dp).height(150.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                if (entry.cover.isNotBlank()) {
                                    AsyncImage(
                                        model = entry.cover,
                                        contentDescription = seriesTitle,
                                        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Box(
                                        Modifier.fillMaxWidth().fillMaxHeight().background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                    Color(0xFF202034),
                                                )
                                            )
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Default.Movie, null, tint = Color.White.copy(alpha = 0.82f), modifier = Modifier.size(38.dp))
                                    }
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(meta.ifBlank { "CMS 接口返回" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${lines.size} 条线路 · $episodeCount 集",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "先选线路，再选集；播放后会自动按当前线路生成连播队列。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                ) {
                                    Text(
                                        "接口 · ${entry.sourceLabel.ifBlank { "视频接口" }}",
                                        Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (entry.description.isNotBlank()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("简介", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    entry.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("播放线路", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                lines.forEach { line ->
                                    FilterChip(
                                        selected = line.name == selectedLine.name,
                                        onClick = { selectedLineName = line.name },
                                        label = { Text("${line.name} · ${line.episodes.size}集", maxLines = 1) },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "选集 · ${selectedLine.name}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    items(selectedLine.episodes.chunked(4), key = { row -> "${selectedLine.name}:${row.first().index}" }) { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            row.forEach { episode ->
                                val current = episode.url == entry.url
                                Surface(
                                    onClick = { onPlay(selectedLine, episode) },
                                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (current) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (current) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    ),
                                ) {
                                    Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            episode.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier.weight(1f).clickable {
                                    selectedLine.episodes.firstOrNull()?.let { onPlay(selectedLine, it) }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("从第一集播放", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                            onVerticalPlay?.let { callback ->
                                Surface(
                                    modifier = Modifier.weight(1f).clickable {
                                        // Start from the episode already highlighted in this
                                        // series when possible; otherwise fall back to episode 1.
                                        val start = selectedLine.episodes.firstOrNull { it.url == entry.url }
                                            ?: selectedLine.episodes.firstOrNull()
                                            ?: return@clickable
                                        callback(selectedLine, start)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Default.ScreenRotation, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            verticalLabel,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
