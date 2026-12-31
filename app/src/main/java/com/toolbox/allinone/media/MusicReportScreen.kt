package com.toolbox.allinone.media

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 听歌报告：按周/月/年汇总本机播放会话，支持切换上一期/下一期与生成本地分享图。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicReportScreen(
    navController: NavController,
    container: AppContainer,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    val ink = musicUiInk(dark)
    val muted = musicUiMuted(dark)
    val anchorMs = remember { System.currentTimeMillis() }
    var period by remember { mutableStateOf(MusicReportPeriod.WEEK) }
    var offset by remember { mutableStateOf(0) }
    var reloadTick by remember { mutableStateOf(0) }
    var report by remember { mutableStateOf<MusicReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var sharing by remember { mutableStateOf(false) }
    val previewRange = remember(period, offset, anchorMs) {
        MusicReportRanges.rangeFor(period, anchorMs, offset)
    }

    LaunchedEffect(period, offset, reloadTick) {
        loading = true
        report = null
        val loaded = runCatching {
            val range = MusicReportRanges.rangeFor(period, anchorMs, offset)
            val rows = withContext(Dispatchers.IO) {
                container.previewUsage.mediaSessions(0L, range.endMs - 1L)
            }
            val history = withContext(Dispatchers.IO) { PlayHistory.load(context) }
            val historyByUri = history.associateBy { it.uri }
            val artistByTitle = history
                .filter { it.title.isNotBlank() && it.artist.isNotBlank() }
                .groupBy { it.title.trim().lowercase(Locale.ROOT) }
                .mapValues { (_, items) ->
                    items.map { it.artist.trim() }.distinct().singleOrNull().orEmpty()
                }
            val sessions = rows.map { row ->
                val hit = historyByUri[row.uri]
                val title = hit?.title?.takeIf { it.isNotBlank() } ?: row.fileName
                val artist = hit?.artist?.takeIf { it.isNotBlank() }
                    ?: artistByTitle[row.fileName.trim().lowercase(Locale.ROOT)].orEmpty()
                MusicReportSession(
                    uri = row.uri,
                    title = title,
                    artist = artist,
                    durationMs = row.durationMs,
                    startedAt = row.startedAt,
                    endedAt = row.endedAt,
                    completed = row.completed,
                )
            }
            MusicReportBuilder.build(period, anchorMs, offset, sessions)
        }.getOrNull()
        report = loaded
        loading = false
    }

    fun shareReport(target: MusicReport) {
        if (sharing) return
        sharing = true
        scope.launch {
            val file = runCatching {
                withContext(Dispatchers.IO) { MusicReportImage.renderToFile(context, target) }
            }.getOrNull()
            if (file == null) {
                Toast.makeText(context, MusicReportText.SHARE_FAILED, Toast.LENGTH_SHORT).show()
            } else {
                val shared = runCatching {
                    context.startActivity(
                        Intent.createChooser(
                            MusicReportImage.shareIntent(context, file),
                            MusicReportText.SHARE,
                        )
                    )
                }.isSuccess
                val toastText = if (shared) MusicReportText.SHARE_READY else MusicReportText.SHARE_FAILED
                Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
            }
            sharing = false
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = MusicReportText.TITLE,
                subtitle = MusicReportText.SIGNED_OUT_LOCAL_NOTE,
                actions = {
                    IconButton(onClick = { reloadTick += 1 }) {
                        Icon(Icons.Default.Refresh, MusicReportText.REFRESH)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "period") {
                ReportPeriodSelector(
                    selected = period,
                    dark = dark,
                    accent = accent,
                    muted = muted,
                    onSelect = { selected ->
                        if (selected != period) {
                            period = selected
                            offset = 0
                        }
                    },
                )
            }
            item(key = "range") {
                ReportRangeBar(
                    range = previewRange,
                    offset = previewRange.offset,
                    accent = accent,
                    ink = ink,
                    muted = muted,
                    onOlder = { offset = MusicReportRanges.clampOffset(offset - 1) },
                    onNewer = { offset = MusicReportRanges.clampOffset(offset + 1) },
                )
            }
            when {
                loading -> {
                    item(key = "loading") {
                        Box(
                            Modifier.fillMaxWidth().height(180.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = accent)
                        }
                    }
                }
                report == null -> {
                    item(key = "error") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = musicUiCard(dark, 0.82f),
                            border = BorderStroke(1.dp, musicUiLine(dark)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MusicVoyageEmptyState(
                                icon = Icons.Default.MusicNote,
                                title = "暂时无法读取听歌报告",
                                subtitle = "本地播放会话读取失败，请稍后重试。",
                                action = {
                                    MusicVoyagePrimaryButton(
                                        text = "重新加载",
                                        onClick = { reloadTick += 1 },
                                    )
                                },
                            )
                        }
                    }
                }
                else -> {
                    val data = report
                    if (data != null && data.hasData) {
                        item(key = "hero") { ReportHeroCard(data, dark, accent, ink, muted) }
                        item(key = "highlights") { ReportHighlights(data, dark, accent, ink, muted) }
                        item(key = "stats") { ReportStats(data, dark, accent, ink, muted) }
                        item(key = "discoveries") { ReportDiscoveries(data, dark, accent, ink, muted) }
                        item(key = "top_tracks") {
                            ReportRankCard(
                                title = MusicReportText.TOP_TRACKS,
                                kicker = "TOP TRACKS",
                                items = data.topTracks,
                                emptyText = "暂无歌曲记录",
                                dark = dark,
                                accent = accent,
                                ink = ink,
                                muted = muted,
                            )
                        }
                        item(key = "top_artists") {
                            ReportRankCard(
                                title = MusicReportText.TOP_ARTISTS,
                                kicker = "TOP ARTISTS",
                                items = data.topArtists,
                                emptyText = "暂未获取到歌手信息",
                                dark = dark,
                                accent = accent,
                                ink = ink,
                                muted = muted,
                            )
                        }
                        item(key = "distribution") { ReportDistribution(data, dark, accent, ink, muted) }
                        item(key = "share") {
                            Column(Modifier.fillMaxWidth()) {
                                MusicVoyagePrimaryButton(
                                    text = if (sharing) "生成中…" else MusicReportText.SHARE,
                                    icon = Icons.Default.Share,
                                    onClick = { if (!sharing) shareReport(data) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    MusicReportText.SHARE_HINT,
                                    color = muted,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        item(key = "empty") {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = musicUiCard(dark, 0.82f),
                                border = BorderStroke(1.dp, musicUiLine(dark)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                MusicVoyageEmptyState(
                                    icon = Icons.Default.MusicNote,
                                    title = MusicReportText.EMPTY,
                                    subtitle = "切换上一期看看其他周期，或播放几首歌后再回来。",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportPeriodSelector(
    selected: MusicReportPeriod,
    dark: Boolean,
    accent: Color,
    muted: Color,
    onSelect: (MusicReportPeriod) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MusicReportPeriod.values().forEach { item ->
            val active = item == selected
            Surface(
                onClick = { onSelect(item) },
                shape = RoundedCornerShape(50),
                color = if (active) accent.copy(alpha = 0.20f) else musicUiCard(dark, 0.55f),
                border = BorderStroke(
                    1.dp,
                    if (active) accent.copy(alpha = 0.48f) else musicUiLine(dark),
                ),
            ) {
                Text(
                    item.label,
                    color = if (active) accent else muted,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun ReportRangeBar(
    range: MusicReportRange,
    offset: Int,
    accent: Color,
    ink: Color,
    muted: Color,
    onOlder: () -> Unit,
    onNewer: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onOlder,
            enabled = offset > MusicReportRanges.MIN_OFFSET,
        ) {
            Text(MusicReportText.OLDER, color = accent, fontSize = 12.sp)
        }
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                range.label,
                color = ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${range.period.rangeNoun}听歌回顾",
                color = muted,
                fontSize = 10.sp,
            )
        }
        TextButton(
            onClick = onNewer,
            enabled = offset < MusicReportRanges.MAX_OFFSET,
        ) {
            Text(MusicReportText.NEWER, color = accent, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ReportTag(text: String, tint: Color) {
    Surface(shape = RoundedCornerShape(50), color = tint.copy(alpha = 0.12f)) {
        Text(
            text,
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun ReportHeroCard(
    report: MusicReport,
    dark: Boolean,
    accent: Color,
    ink: Color,
    muted: Color,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = musicUiCard(dark, 0.90f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                "REPORT · ${MusicReportText.TITLE}",
                color = accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                report.range.label,
                color = ink,
                fontFamily = musicUiDisplayFamily(),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${report.period.rangeNoun}听歌回顾 · 较 ${report.previousRange.label}",
                color = muted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportTag("${report.plays} 次", accent)
                ReportTag("${report.minutes} ${MusicReportText.MINUTES_UNIT}", accent)
                ReportTag("${report.activeDays} 天", accent)
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.10f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Text(
                        report.changeText,
                        color = if (report.changeKind == "flat") muted else accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "上期播放 ${report.previousPlays} 次",
                        color = muted,
                        fontSize = 10.sp,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(MusicReportText.PRIVACY_NOTE, color = muted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun ReportHighlights(
    report: MusicReport,
    dark: Boolean,
    accent: Color,
    ink: Color,
    muted: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportHighlightCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.FIRST_TRACK,
                value = report.firstTrack?.name ?: "—",
                subtitle = report.firstTrack?.subtitle?.takeIf { it != MusicReportText.UNKNOWN_ARTIST }.orEmpty(),
                dark = dark,
                accent = accent,
                ink = ink,
                muted = muted,
            )
            ReportHighlightCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.PEAK_DAY,
                value = report.peakDay?.label ?: "—",
                subtitle = report.peakDay?.let {
                    "${it.plays} 次 · ${MusicReportBuilder.formatDuration(it.durationMs)}"
                }.orEmpty(),
                dark = dark,
                accent = accent,
                ink = ink,
                muted = muted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportHighlightCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.LATEST_NIGHT,
                value = report.latestNightText,
                subtitle = if (report.hasData) "按播放开始时间" else "",
                dark = dark,
                accent = accent,
                ink = ink,
                muted = muted,
            )
            ReportHighlightCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.MOST_REPEATED,
                value = report.repeatText,
                subtitle = "",
                dark = dark,
                accent = accent,
                ink = ink,
                muted = muted,
            )
        }
    }
}

@Composable
private fun ReportHighlightCard(
    modifier: Modifier,
    label: String,
    value: String,
    subtitle: String,
    dark: Boolean,
    accent: Color,
    ink: Color,
    muted: Color,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = musicUiCard(dark, 0.78f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                color = ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = muted,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ReportStats(
    report: MusicReport,
    dark: Boolean,
    accent: Color,
    ink: Color,
    muted: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportMetricCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.PLAYS,
                value = "${report.plays}",
                unit = "次",
                accent = accent,
                ink = ink,
                muted = muted,
                dark = dark,
            )
            ReportMetricCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.MINUTES,
                value = "${report.minutes}",
                unit = MusicReportText.MINUTES_UNIT,
                accent = accent,
                ink = ink,
                muted = muted,
                dark = dark,
            )
            ReportMetricCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.ACTIVE_DAYS,
                value = "${report.activeDays}",
                unit = "天",
                accent = accent,
                ink = ink,
                muted = muted,
                dark = dark,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportMetricCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.TRACKS,
                value = "${report.trackCount}",
                unit = "首",
                accent = accent,
                ink = ink,
                muted = muted,
                dark = dark,
            )
            ReportMetricCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.ARTISTS,
                value = "${report.artistCount}",
                unit = "位",
                accent = accent,
                ink = ink,
                muted = muted,
                dark = dark,
            )
            ReportMetricCard(
                modifier = Modifier.weight(1f),
                label = MusicReportText.NEW_TRACKS,
                value = "${report.newTrackCount}",
                unit = "首",
                accent = accent,
                ink = ink,
                muted = muted,
                dark = dark,
            )
        }
    }
}

@Composable
private fun ReportMetricCard(
    modifier: Modifier,
    label: String,
    value: String,
    unit: String,
    accent: Color,
    ink: Color,
    muted: Color,
    dark: Boolean,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = musicUiCard(dark, 0.78f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Text(label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value,
                    color = ink,
                    fontFamily = musicUiDisplayFamily(),
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Spacer(Modifier.width(3.dp))
                Text(unit, color = muted, fontSize = 9.sp, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
private fun ReportSectionTitle(
    kicker: String,
    title: String,
    accent: Color,
    ink: Color,
) {
    Column {
        Text(
            kicker,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            title,
            color = ink,
            fontFamily = musicUiDisplayFamily(),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ReportDiscoveries(
    report: MusicReport,
    dark: Boolean,
    accent: Color,
    ink: Color,
    muted: Color,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = musicUiCard(dark, 0.82f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            ReportSectionTitle(
                kicker = "DISCOVERY",
                title = MusicReportText.DISCOVERIES,
                accent = accent,
                ink = ink,
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${MusicReportText.NEW_ARTISTS} ${report.newArtistCount} 位",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${MusicReportText.NEW_TRACKS} ${report.newTrackCount} 首",
                    color = muted,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (report.discoveries.isEmpty()) {
                Text("本期没有新歌手", color = muted, fontSize = 11.sp)
            } else {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    report.discoveries.forEach { name -> ReportTag(name, accent) }
                }
            }
        }
    }
}

@Composable
private fun ReportRankCard(
    title: String,
    kicker: String,
    items: List<MusicReportRank>,
    emptyText: String,
    dark: Boolean,
    accent: Color,
    ink: Color,
    muted: Color,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = musicUiCard(dark, 0.82f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            ReportSectionTitle(kicker = kicker, title = title, accent = accent, ink = ink)
            Spacer(Modifier.height(8.dp))
            if (items.isEmpty()) {
                Text(emptyText, color = muted, fontSize = 11.sp)
            } else {
                items.forEachIndexed { index, item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${index + 1}",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(22.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.name,
                                color = ink,
                                fontSize = 13.sp,
                                fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.subtitle.isNotBlank()) {
                                Text(
                                    item.subtitle,
                                    color = muted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${item.plays} 次",
                                color = ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                MusicReportBuilder.formatDuration(item.durationMs),
                                color = muted,
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportDistribution(
    report: MusicReport,
    dark: Boolean,
    accent: Color,
    ink: Color,
    muted: Color,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = musicUiCard(dark, 0.82f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            ReportSectionTitle(
                kicker = "RHYTHM",
                title = MusicReportText.HOURS,
                accent = accent,
                ink = ink,
            )
            Spacer(Modifier.height(8.dp))
            ReportBarChart(report.hourBuckets, dark, accent, muted)
            if (report.period != MusicReportPeriod.WEEK) {
                ReportDivider(dark)
                Spacer(Modifier.height(10.dp))
                ReportSectionTitle(
                    kicker = "WEEKDAYS",
                    title = MusicReportText.WEEKDAYS,
                    accent = accent,
                    ink = ink,
                )
                Spacer(Modifier.height(8.dp))
                ReportBarChart(report.weekdayBuckets, dark, accent, muted)
            }
            if (report.period == MusicReportPeriod.YEAR) {
                ReportDivider(dark)
                Spacer(Modifier.height(10.dp))
                ReportSectionTitle(
                    kicker = "MONTHS",
                    title = MusicReportText.MONTHS,
                    accent = accent,
                    ink = ink,
                )
                Spacer(Modifier.height(8.dp))
                ReportBarChart(report.monthBuckets, dark, accent, muted)
            }
        }
    }
}

@Composable
private fun ReportDivider(dark: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(musicUiLine(dark))
    )
}

@Composable
private fun ReportBarChart(
    buckets: List<MusicReportBucket>,
    dark: Boolean,
    accent: Color,
    muted: Color,
) {
    val maxRatio = buckets.maxOfOrNull { it.ratio }?.coerceAtLeast(0.0001f) ?: 1f
    Row(
        Modifier.fillMaxWidth().height(112.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        buckets.forEach { bucket ->
            val barHeight = (76f * (bucket.ratio / maxRatio)).coerceIn(2f, 76f)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight.dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            if (bucket.durationMs > 0L) accent.copy(alpha = 0.82f)
                            else musicUiLine(dark)
                        )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    bucket.label,
                    color = muted,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}