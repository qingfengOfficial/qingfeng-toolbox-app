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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import ui.feice.mochi.basic.MochiChip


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
    // 参考 视频 CMSPlayList 与 4k聚合：最多 12 条线路；剧集按 # / 换行切分；
    // 每段在 $ 分隔的片段里寻找首个 http(s) 或 // 地址，// 自动补 https:；
    // 只有一个无名单集时命名为「正片」，重复线路名自动追加序号。
    val rawLines = playUrl.split("$$$").map { it.trim() }.filter { it.isNotBlank() }.take(12)
    if (rawLines.isEmpty()) return emptyList()
    val rawNames = playFrom.split("$$$")
    val nameCounts = HashMap<String, Int>()
    return rawLines.mapIndexedNotNull { lineIndex, rawLine ->
        val parsed = buildList {
            for (part in rawLine.split(Regex("[#\\r\\n]+"))) {
                val trimmed = part.trim()
                if (trimmed.isBlank()) continue
                val tokens = trimmed.split('$').map { it.trim() }.filter { it.isNotEmpty() }
                if (tokens.isEmpty()) continue
                val urlIndex = tokens.indexOfFirst {
                    it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("//")
                }
                val rawName: String
                val rawUrl: String
                if (urlIndex >= 0) {
                    rawName = tokens.take(urlIndex).joinToString(" ")
                    rawUrl = tokens[urlIndex]
                } else if (tokens.size >= 2) {
                    rawName = tokens[0]
                    rawUrl = tokens[1]
                } else {
                    continue
                }
                val candidate = (if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl).take(2048)
                if (!isHttpUrl(candidate)) continue
                val label = rawName
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .trim()
                    .take(80)
                add(label to candidate)
                if (size >= 500) break
            }
        }
        if (parsed.isEmpty()) return@mapIndexedNotNull null
        val normalized = parsed.mapIndexed { episodeIndex, (rawTitle, url) ->
            val title = when {
                rawTitle.isNotBlank() -> rawTitle
                parsed.size == 1 -> "正片"
                else -> "第${episodeIndex + 1}集"
            }
            VideoCmsEpisode(index = episodeIndex + 1, title = title, url = url)
        }
        val baseName = rawNames.getOrNull(lineIndex)?.trim().orEmpty()
            .ifBlank { "线路 ${lineIndex + 1}" }
            .take(24)
        val count = (nameCounts[baseName] ?: 0) + 1
        nameCounts[baseName] = count
        VideoCmsLine(
            name = if (count == 1) baseName else "$baseName $count".take(28),
            episodes = normalized,
        )
    }
        // 真 4K / 1080 线路优先展示，其余保持原顺序（稳定排序）。
        .sortedByDescending { videoLineQualityRank(it.name) }
}

/**
 * 线路画质分层（参考 4k聚合.py 的真 4K 优先策略）：
 * 3 = 4K/2160/UHD，2 = 1080/蓝光/超清，1 = 720/高清，0 = 未标注/其他。
 * 仅用于排序，不按名字硬删线路，避免误伤未标注的优质源。
 */
internal fun videoLineQualityRank(name: String): Int {
    val n = name.uppercase()
    return when {
        "4K" in n || "2160" in n || "UHD" in n -> 3
        "1080" in n || "蓝光" in n || "超清" in n || "FHD" in n -> 2
        "720" in n || "高清" in n -> 1
        else -> 0
    }
}

/** 合并多个源的线路：按「线路名 + 首尾集 URL」去重，同名不同源加后缀，真 4K 优先。 */
internal fun mergeVideoLines(lines: List<VideoCmsLine>, limit: Int = 16): List<VideoCmsLine> {
    if (lines.isEmpty()) return emptyList()
    val seenSignatures = HashSet<String>()
    val usedNames = HashMap<String, Int>()
    val merged = ArrayList<VideoCmsLine>()
    lines.forEach { line ->
        if (line.episodes.isEmpty()) return@forEach
        val signature = line.episodes.first().url + "|" + line.episodes.last().url + "|" + line.episodes.size
        if (!seenSignatures.add(signature)) return@forEach
        val baseName = line.name.ifBlank { "线路" }
        val count = (usedNames[baseName] ?: 0) + 1
        usedNames[baseName] = count
        val displayName = if (count == 1) baseName else "$baseName ${count}"
        merged += line.copy(name = displayName.take(28))
    }
    return merged.sortedByDescending { videoLineQualityRank(it.name) }.take(limit)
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
    val context = LocalContext.current
    val seriesEpisodeCount = remember(lines) { shortDramaEpisodeCount(lines) }
    var reservation by remember(entry.id, entry.url, seriesTitle) {
        mutableStateOf(ShortDramaReservations.find(context, seriesTitle))
    }
    LaunchedEffect(entry.id, entry.url, seriesTitle, seriesEpisodeCount) {
        reservation = ShortDramaReservations.checkAndMarkReleased(context, seriesTitle, seriesEpisodeCount).reservation
    }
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
                val activeReservation = reservation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = {
                            ShortDramaReservations.toggle(
                                context = context,
                                title = seriesTitle,
                                cover = entry.cover,
                                sourceLabel = entry.sourceLabel,
                                episodeCount = seriesEpisodeCount,
                            )
                            reservation = ShortDramaReservations.find(context, seriesTitle)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (activeReservation != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (activeReservation != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                    ) {
                        Text(
                            if (activeReservation != null) "已预约" else "预约更新",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = if (activeReservation != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        if (activeReservation != null) "当前共 $seriesEpisodeCount 集，有新集时提醒" else "预约后集数更新时提醒",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (activeReservation != null && activeReservation.released) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = shortDramaReleaseCountText(activeReservation.latestEpisodeCount),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            TextButton(onClick = {
                                ShortDramaReservations.markSeen(context, seriesTitle)
                                reservation = ShortDramaReservations.find(context, seriesTitle)
                                selectedLine.episodes.firstOrNull()?.let { onPlay(selectedLine, it) }
                            }) {
                                Text(SHORT_DRAMA_RELEASE_ACTION)
                            }
                        }
                    }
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
                                    MochiChip(
                                        label = "${line.name} · ${line.episodes.size}集",
                                        selected = line.name == selectedLine.name,
                                        onClick = { selectedLineName = line.name },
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
