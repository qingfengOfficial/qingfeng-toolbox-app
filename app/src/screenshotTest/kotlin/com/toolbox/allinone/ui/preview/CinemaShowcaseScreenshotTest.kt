package com.toolbox.allinone.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.media.VoyageVideoApiPresets
import com.toolbox.allinone.media.onlinecinema.CinemaApiSourceOption
import com.toolbox.allinone.media.onlinecinema.CinemaApiSourceRail
import com.toolbox.allinone.media.onlinecinema.CinemaChannel
import com.toolbox.allinone.media.onlinecinema.CinemaChannelCard
import com.toolbox.allinone.media.onlinecinema.CinemaCmsEpisode
import com.toolbox.allinone.media.onlinecinema.CinemaCmsLine
import com.toolbox.allinone.media.onlinecinema.CinemaCollectionTabs
import com.toolbox.allinone.media.onlinecinema.CinemaFeaturedCarousel
import com.toolbox.allinone.media.onlinecinema.CinemaFilm
import com.toolbox.allinone.media.onlinecinema.CinemaFilmCard
import com.toolbox.allinone.media.onlinecinema.CinemaFilmDetailContent
import com.toolbox.allinone.media.onlinecinema.CinemaFilmRail
import com.toolbox.allinone.media.onlinecinema.CinemaFilterChip
import com.toolbox.allinone.media.onlinecinema.CinemaHallMasthead
import com.toolbox.allinone.media.onlinecinema.CinemaHeroSkeleton
import com.toolbox.allinone.media.onlinecinema.CinemaLiveConsole
import com.toolbox.allinone.media.onlinecinema.CinemaLiveHistory
import com.toolbox.allinone.media.onlinecinema.CinemaLiveHistoryCard
import com.toolbox.allinone.media.onlinecinema.CinemaLoadMoreButton
import com.toolbox.allinone.media.onlinecinema.CinemaPlaylistStrip
import com.toolbox.allinone.media.onlinecinema.CinemaSearchField
import com.toolbox.allinone.media.onlinecinema.CinemaSectionHeader
import com.toolbox.allinone.media.onlinecinema.CinemaPlayerEndCard
import com.toolbox.allinone.media.onlinecinema.CinemaPlayerEpisodeDrawer
import com.toolbox.allinone.media.onlinecinema.CinemaWatchManagerContent
import com.toolbox.allinone.media.onlinecinema.CinemaWatchProgress
import com.toolbox.allinone.media.onlinecinema.CinemaSkeletonGrid
import com.toolbox.allinone.media.onlinecinema.EpgProgram
import com.toolbox.allinone.media.onlinecinema.IptvChannel
import com.toolbox.allinone.media.onlinecinema.IptvHealth
import com.toolbox.allinone.media.onlinecinema.IptvPlaylist
import com.toolbox.allinone.media.onlinecinema.cinemaColorScheme
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

/** 影视模块（清风影厅）视觉预览：流媒体版式 + 深夜蓝 + 3 列海报。 */

@Composable
private fun cinemaLightTour(content: @Composable ColumnScope.() -> Unit) {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = cinemaColorScheme(false)) {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun cinemaDarkTour(content: @Composable ColumnScope.() -> Unit) {
    ToolboxTheme(darkTheme = true, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = cinemaColorScheme(true)) {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
}

private val sampleFilms = listOf(
    CinemaFilm(
        id = "archive:city-lights",
        identifier = "city-lights",
        title = "城市之光",
        description = "流浪汉遇见卖花女，在城市的霓虹与窘迫之间，守住一份笨拙而温柔的善意。",
        year = "1931",
        provider = "Internet Archive",
        licenseUrl = "https://archive.org/details/CC0",
    ),
    CinemaFilm(id = "archive:nosferatu", identifier = "nosferatu", title = "诺斯费拉图", description = "1922 年德国表现主义默片，吸血鬼电影的开山之作。", year = "1922", provider = "Internet Archive"),
    CinemaFilm(id = "archive:metropolis", identifier = "metropolis", title = "大都会", description = "未来都市的地上与地下，机器人与阶级寓言。", year = "1927", provider = "Internet Archive"),
    CinemaFilm(id = "archive:general", identifier = "general", title = "将军号", description = "巴斯特·基顿的铁路追逐喜剧经典。", year = "1926", provider = "Internet Archive"),
    CinemaFilm(id = "archive:kid", identifier = "kid", title = "寻子遇仙记", description = "卓别林首部长片，笑中带泪的父子情。", year = "1921", provider = "Internet Archive"),
    CinemaFilm(id = "archive:sherlock-jr", identifier = "sherlock-jr", title = "福尔摩斯二世", description = "放映员做梦走进银幕，在电影世界里完成一场机智追逐。", year = "1924", provider = "Internet Archive"),
    CinemaFilm(id = "archive:caligari", identifier = "caligari", title = "卡里加里博士的小屋", description = "德国表现主义代表作，歪斜布景与梦境般的叙事。", year = "1920", provider = "Internet Archive"),
)

private val sampleApiFilms = listOf(
    CinemaFilm(
        id = "cms:voyage:ruyi:a1",
        identifier = "cms:voyage:ruyi:a1",
        title = "流浪地球",
        description = "太阳即将毁灭，人类在地球表面建造出巨大的推进器，寻找新家园。",
        year = "2019",
        provider = "Voyage·如意",
        sourceKind = "cms",
        playUrls = listOf(
            "https://media.example.com/ruyi/wandering-earth/index.m3u8",
            "https://media.example.com/lz/wandering-earth/index.m3u8",
            "https://media.example.com/ffzy/wandering-earth/index.m3u8",
        ),
        cmsLines = listOf(
            CinemaCmsLine("如意线路", listOf(CinemaCmsEpisode(1, "正片", "https://media.example.com/ruyi/wandering-earth/index.m3u8"))),
            CinemaCmsLine("量子线路", listOf(CinemaCmsEpisode(1, "正片", "https://media.example.com/lz/wandering-earth/index.m3u8"))),
            CinemaCmsLine("非凡线路", listOf(CinemaCmsEpisode(1, "正片", "https://media.example.com/ffzy/wandering-earth/index.m3u8"))),
        ),
    ),
    CinemaFilm(
        id = "cms:voyage:lz:a2",
        identifier = "cms:voyage:lz:a2",
        title = "长安三万里",
        description = "安史之乱后，高适回忆与李白相识相知的往事。",
        year = "2023",
        provider = "Voyage·量子资源",
        sourceKind = "cms",
        playUrls = listOf("https://media.example.com/lz/changan/index.m3u8"),
    ),
    CinemaFilm(
        id = "cms:voyage:ffzy:a3",
        identifier = "cms:voyage:ffzy:a3",
        title = "满江红",
        description = "南宋绍兴年间，一桩发生在宰相府的迷案。",
        year = "2023",
        provider = "Voyage·非凡资源",
        sourceKind = "cms",
        playUrls = listOf(
            "https://media.example.com/ffzy/manjianghong/index.m3u8",
            "https://media.example.com/ffzy/manjianghong-b/index.m3u8",
        ),
    ),
    CinemaFilm(
        id = "cms:voyage:bfzy:a4",
        identifier = "cms:voyage:bfzy:a4",
        title = "封神第一部",
        description = "商王殷寿与狐妖勾结，引发天谴，姬发卷入其中。",
        year = "2023",
        provider = "Voyage·暴风资源",
        sourceKind = "cms",
        playUrls = listOf("https://media.example.com/bfzy/fengshen/index.m3u8"),
    ),
)

private val sampleApiSeries = CinemaFilm(
    id = "cms:voyage:ruyi:s1",
    identifier = "cms:voyage:ruyi:s1",
    title = "三体",
    description = "纳米材料科学家汪淼与刑警史强联手调查地球基础科学异常，逐步揭开三体文明与人类命运的秘密。",
    year = "2023",
    area = "中国大陆",
    category = "科幻 / 悬疑 / 剧集",
    director = "杨磊",
    actor = "张鲁一 / 于和伟 / 陈瑾 / 王子文",
    score = "8.7",
    remarks = "全30集",
    updatedAt = "2024-03-01 18:00:00",
    provider = "Voyage·如意",
    sourceKind = "cms",
    playUrls = listOf(
        "https://media.example.com/ruyi/three-body/1/index.m3u8",
        "https://media.example.com/lz/three-body/1/index.m3u8",
    ),
    cmsLines = listOf(
        CinemaCmsLine(
            name = "如意线路",
            episodes = (1..18).map { episode ->
                CinemaCmsEpisode(
                    index = episode,
                    title = "第${episode}集",
                    url = "https://media.example.com/ruyi/three-body/$episode/index.m3u8",
                )
            },
        ),
        CinemaCmsLine(
            name = "量子线路",
            episodes = (1..18).map { episode ->
                CinemaCmsEpisode(
                    index = episode,
                    title = "第${episode}集",
                    url = "https://play.example.com/lz/three-body/$episode.html",
                )
            },
        ),
    ),
)

private val sampleWatchByFilm = mapOf(
    sampleApiSeries.identifier to CinemaWatchProgress(
        filmId = sampleApiSeries.id,
        filmIdentifier = sampleApiSeries.identifier,
        title = sampleApiSeries.title,
        sourceKind = "cms",
        lineIndex = 0,
        lineName = "如意线路",
        episodeIndex = 2,
        episodeNumber = 3,
        episodeTitle = "第3集",
        episodeLabel = "第3集",
        episodeCount = 18,
        episodeUrl = "https://media.example.com/ruyi/three-body/3/index.m3u8",
        positionMs = 840_000L,
        durationMs = 2_400_000L,
        updatedAt = 1_800_000_300_000L,
        watchedEpisodeNumbers = listOf(1, 2),
    ),
    sampleApiFilms[0].identifier to CinemaWatchProgress(
        filmId = sampleApiFilms[0].id,
        filmIdentifier = sampleApiFilms[0].identifier,
        title = sampleApiFilms[0].title,
        sourceKind = "cms",
        lineIndex = 0,
        lineName = "如意线路",
        episodeIndex = 0,
        episodeNumber = 1,
        episodeTitle = "正片",
        episodeLabel = "正片",
        episodeCount = 1,
        episodeUrl = "https://media.example.com/ruyi/wandering-earth/index.m3u8",
        positionMs = 3_720_000L,
        durationMs = 6_000_000L,
        updatedAt = 1_800_000_100_000L,
    ),
    sampleFilms[0].identifier to CinemaWatchProgress(
        filmId = sampleFilms[0].id,
        filmIdentifier = sampleFilms[0].identifier,
        title = sampleFilms[0].title,
        sourceKind = "archive",
        lineIndex = 0,
        lineName = "公版片源",
        episodeIndex = 0,
        episodeNumber = 1,
        episodeTitle = "正片",
        episodeLabel = "正片",
        episodeCount = 1,
        episodeUrl = "https://media.example.com/archive/city-lights.mp4",
        positionMs = 2_280_000L,
        durationMs = 6_000_000L,
        updatedAt = 1_800_000_200_000L,
    ),
)

private val sampleChannels = listOf(
    IptvChannel(
        id = "c1",
        name = "CCTV-13 新闻",
        url = "https://example.com/cctv13.m3u8",
        group = "新闻",
        backupUrls = listOf("https://example.com/cctv13-b.m3u8"),
    ),
    IptvChannel(
        id = "c2",
        name = "Discovery HD",
        url = "https://example.com/discovery.m3u8",
        group = "纪录",
    ),
    IptvChannel(
        id = "c3",
        name = "凤凰中文",
        url = "https://example.com/phoenix.m3u8",
        group = "综合",
    ),
)

private val samplePlaylists = listOf(
    IptvPlaylist(id = "p1", name = "家庭直播源", sourceUrl = "https://example.com/tv.m3u", channels = sampleChannels.take(2)),
    IptvPlaylist(id = "p2", name = "备用片单", sourceUrl = "", channels = sampleChannels.drop(2)),
)

@Composable
private fun filmRow(
    films: List<CinemaFilm>,
    favoriteIds: Set<String> = emptySet(),
    watchByFilm: Map<String, CinemaWatchProgress> = emptyMap(),
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        films.forEach { film ->
            CinemaFilmCard(
                film = film,
                favorite = film.identifier in favoriteIds,
                resolving = false,
                onClick = {},
                onFavorite = {},
                onPlay = {},
                watch = watchByFilm[film.identifier],
                modifier = Modifier.weight(1f),
            )
        }
        repeat(2 - films.size) { Spacer(Modifier.weight(1f)) }
    }
}

@PreviewTest
@Preview(name = "清风影厅片库", widthDp = 390, heightDp = 1340, showBackground = true)
@Composable
fun CinemaLibraryShowcaseScreenshot() = cinemaLightTour {
    CinemaHallMasthead(
        selected = CinemaChannel.RECOMMEND,
        counts = mapOf(CinemaChannel.RECOMMEND to 24, CinemaChannel.API to 16, CinemaChannel.LIVE to 38, CinemaChannel.FAVORITES to 6),
        dateLabel = "12月19日 · 周六",
        onSelect = {},
    )
    CinemaSearchField(
        value = "",
        onValueChange = {},
        placeholder = "搜索公版片名 / 导演 / 年份",
        onSearch = {},
    )
    CinemaSectionHeader(
        title = "继续观看",
        subtitle = "3 部 · 从上次集数与进度续播",
        actionLabel = "管理",
        onAction = {},
    )
    CinemaFilmRail(
        films = listOf(sampleApiSeries, sampleFilms[0], sampleApiFilms[0]),
        favoriteIds = setOf(sampleApiSeries.identifier),
        resolvingId = null,
        onFilmClick = {},
        onPlay = {},
        onFavorite = {},
        watchByFilm = sampleWatchByFilm,
    )
    CinemaFeaturedCarousel(
        films = sampleFilms.take(5),
        favoriteIds = setOf("city-lights", "metropolis"),
        resolvingId = null,
        onPlay = {},
        onFavorite = {},
        onDetails = {},
    )
    CinemaSectionHeader(
        title = "热门推荐",
        subtitle = "按热度排序 · 公版 / CC 标注",
    )
    CinemaFilmRail(
        films = sampleFilms,
        favoriteIds = setOf("city-lights", "metropolis"),
        resolvingId = null,
        onFilmClick = {},
        onPlay = {},
        onFavorite = {},
    )
    CinemaSectionHeader(
        title = "为你推荐",
        subtitle = "已载入 24 部 · 均为公版 / CC 标注",
        actionLabel = "刷新",
        onAction = {},
    )
    filmRow(listOf(sampleFilms[1], sampleFilms[2]), setOf("metropolis"))
    filmRow(listOf(sampleFilms[3], sampleFilms[4]), setOf("general"))
    CinemaLoadMoreButton(loading = false, onClick = {})
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
        Spacer(Modifier.size(5.dp))
        Text(
            "仅收录公版 / CC 标注影片，播放前请以来源页许可为准",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@PreviewTest
@Preview(name = "清风影厅直播", widthDp = 390, heightDp = 1184, showBackground = true)
@Composable
fun CinemaLiveShowcaseScreenshot() {
    val nowMs = System.currentTimeMillis()
    val currentProgram = EpgProgram(
        startMs = nowMs - 34 * 60_000L,
        endMs = nowMs + 26 * 60_000L,
        title = "新闻联播 · 晚间特别报道",
    )
    val nextProgram = EpgProgram(
        startMs = nowMs + 26 * 60_000L,
        endMs = nowMs + 76 * 60_000L,
        title = "焦点访谈",
    )
    cinemaLightTour {
        CinemaHallMasthead(
            selected = CinemaChannel.LIVE,
            counts = mapOf(CinemaChannel.RECOMMEND to 24, CinemaChannel.API to 16, CinemaChannel.LIVE to 38, CinemaChannel.FAVORITES to 6),
            dateLabel = "12月19日 · 周六",
            onSelect = {},
        )
        CinemaLiveConsole(
            playlistCount = 2,
            channelCount = 38,
            importBusy = false,
            expanded = false,
            onToggleExpanded = {},
            onImportUrl = {},
            onPaste = {},
            onPickFile = {},
            epgUrl = "",
            onEpgUrlChange = {},
            epgLoading = false,
            epgError = null,
            epgChannelCount = 2,
            epgProgramCount = 14,
            onLoadEpg = {},
            onClearEpg = {},
            healthScanning = false,
            healthProgress = 0,
            healthTotal = 0,
            scanTargetCount = 3,
            healthyCount = 1,
            recordedHealthCount = 2,
            onScan = {},
        )
        CinemaPlaylistStrip(playlists = samplePlaylists, onDelete = {})
        CinemaSectionHeader(
            title = "最近观看",
            subtitle = "2 个直播频道 · 点按继续观看",
            actionLabel = "清空",
            onAction = {},
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CinemaLiveHistoryCard(
                history = CinemaLiveHistory(
                    channelId = sampleChannels[0].id,
                    name = sampleChannels[0].name,
                    url = sampleChannels[0].url,
                    backupUrls = sampleChannels[0].backupUrls,
                    group = sampleChannels[0].group,
                    watchedAt = nowMs - 18 * 60_000L,
                ),
                nowMs = nowMs,
                onOpen = {},
                onRemove = {},
            )
            CinemaLiveHistoryCard(
                history = CinemaLiveHistory(
                    channelId = sampleChannels[1].id,
                    name = sampleChannels[1].name,
                    url = sampleChannels[1].url,
                    group = sampleChannels[1].group,
                    watchedAt = nowMs - 5 * 3_600_000L,
                ),
                nowMs = nowMs,
                onOpen = {},
                onRemove = {},
            )
        }
        CinemaSearchField(value = "", onValueChange = {}, placeholder = "搜索频道或分组")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CinemaFilterChip(label = "只看收藏", selected = true, icon = Icons.Default.Star, onClick = {})
            CinemaFilterChip(label = "只看可用", selected = false, icon = Icons.Default.NetworkCheck, onClick = {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CinemaFilterChip(label = "全部", selected = true, onClick = {})
            CinemaFilterChip(label = "新闻", selected = false, onClick = {})
            CinemaFilterChip(label = "纪录", selected = false, onClick = {})
            CinemaFilterChip(label = "综合", selected = false, onClick = {})
        }
        CinemaChannelCard(
            channel = sampleChannels[0],
            index = 0,
            favorite = true,
            probing = false,
            health = IptvHealth(ok = true, latencyMs = 42),
            nowProgram = currentProgram,
            nextProgram = nextProgram,
            nowMs = nowMs,
            onProbe = {},
            onFavorite = {},
            onOpen = {},
        )
        CinemaChannelCard(
            channel = sampleChannels[1],
            index = 1,
            favorite = false,
            probing = false,
            health = null,
            nowProgram = null,
            nextProgram = null,
            nowMs = nowMs,
            onProbe = {},
            onFavorite = {},
            onOpen = {},
        )
        CinemaChannelCard(
            channel = sampleChannels[2],
            index = 2,
            favorite = false,
            probing = false,
            health = IptvHealth(ok = false, latencyMs = 1200, detail = "timeout"),
            nowProgram = null,
            nextProgram = null,
            nowMs = nowMs,
            onProbe = {},
            onFavorite = {},
            onOpen = {},
        )
    }
}

@PreviewTest
@Preview(name = "清风影厅收藏", widthDp = 390, heightDp = 792, showBackground = true)
@Composable
fun CinemaFavoritesShowcaseScreenshot() = cinemaLightTour {
    CinemaHallMasthead(
        selected = CinemaChannel.FAVORITES,
        counts = mapOf(CinemaChannel.RECOMMEND to 24, CinemaChannel.API to 16, CinemaChannel.LIVE to 38, CinemaChannel.FAVORITES to 6),
        dateLabel = "12月19日 · 周六",
        onSelect = {},
    )
    CinemaCollectionTabs(selected = "films", filmCount = 4, channelCount = 1, onSelect = {})
    CinemaSectionHeader(
        title = "继续观看",
        subtitle = "3 部 · 从上次集数与进度续播",
        actionLabel = "管理",
        onAction = {},
    )
    CinemaFilmRail(
        films = listOf(sampleApiSeries, sampleFilms[0], sampleApiFilms[0]),
        favoriteIds = setOf(sampleApiSeries.identifier, sampleApiFilms[0].identifier, sampleFilms[0].identifier),
        resolvingId = null,
        onFilmClick = {},
        onPlay = {},
        onFavorite = {},
        watchByFilm = sampleWatchByFilm,
    )
    CinemaSectionHeader(title = "收藏影片", subtitle = "4 部 · 保存在本机")
    filmRow(listOf(sampleApiSeries, sampleApiFilms[0]), setOf(sampleApiSeries.identifier, sampleApiFilms[0].identifier), sampleWatchByFilm)
    filmRow(listOf(sampleFilms[0], sampleFilms[2]), setOf("city-lights", "metropolis"))
}

@PreviewTest
@Preview(name = "清风影厅影片详情", widthDp = 390, heightDp = 940, showBackground = true)
@Composable
fun CinemaFilmDetailShowcaseScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = cinemaColorScheme(false)) {
            Surface(color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize().padding(16.dp)) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 38.dp, height = 4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                            CinemaFilmDetailContent(
                                film = sampleFilms.first(),
                                favorite = true,
                                resolving = false,
                                onPlay = { _ -> },
                                onFavorite = {},
                                onDismiss = {},
                                relatedFilms = sampleFilms.drop(1).take(6),
                                relatedFavoriteIds = setOf("metropolis"),
                                resolvingRelatedId = null,
                                onRelatedClick = {},
                                onRelatedPlay = {},
                                onRelatedFavorite = {},
                                watch = sampleWatchByFilm[sampleFilms.first().identifier],
                                relatedWatchByFilm = sampleWatchByFilm,
                            )
                        }
                    }
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "清风影厅暗色片库", widthDp = 390, heightDp = 1020, showBackground = true)
@Composable
fun CinemaLibraryDarkShowcaseScreenshot() = cinemaDarkTour {
    CinemaHallMasthead(
        selected = CinemaChannel.RECOMMEND,
        counts = mapOf(CinemaChannel.RECOMMEND to 24, CinemaChannel.API to 16, CinemaChannel.LIVE to 38, CinemaChannel.FAVORITES to 6),
        dateLabel = "12月19日 · 周六",
        onSelect = {},
    )
    CinemaSectionHeader(
        title = "继续观看",
        subtitle = "3 部 · 从上次集数与进度续播",
        actionLabel = "管理",
        onAction = {},
    )
    CinemaFilmRail(
        films = listOf(sampleApiSeries, sampleFilms[0], sampleApiFilms[0]),
        favoriteIds = setOf(sampleApiSeries.identifier),
        resolvingId = null,
        onFilmClick = {},
        onPlay = {},
        onFavorite = {},
        watchByFilm = sampleWatchByFilm,
    )
    CinemaFeaturedCarousel(
        films = sampleFilms.take(5),
        favoriteIds = setOf("city-lights", "metropolis"),
        resolvingId = null,
        onPlay = {},
        onFavorite = {},
        onDetails = {},
    )
    CinemaSectionHeader(
        title = "热门推荐",
        subtitle = "按热度排序 · 公版 / CC 标注",
    )
    CinemaFilmRail(
        films = sampleFilms,
        favoriteIds = setOf("city-lights", "metropolis"),
        resolvingId = null,
        onFilmClick = {},
        onPlay = {},
        onFavorite = {},
    )
    CinemaSectionHeader(
        title = "为你推荐",
        subtitle = "已载入 24 部 · 均为公版 / CC 标注",
        actionLabel = "刷新",
        onAction = {},
    )
    filmRow(sampleFilms.drop(1).take(2), setOf("metropolis"))
}

@PreviewTest
@Preview(name = "清风影厅片库加载", widthDp = 390, heightDp = 852, showBackground = true)
@Composable
fun CinemaLoadingShowcaseScreenshot() = cinemaLightTour {
    CinemaHallMasthead(
        selected = CinemaChannel.RECOMMEND,
        counts = mapOf(CinemaChannel.RECOMMEND to 0, CinemaChannel.API to 16, CinemaChannel.LIVE to 0, CinemaChannel.FAVORITES to 0),
        dateLabel = "12月19日 · 周六",
        onSelect = {},
    )
    CinemaSearchField(
        value = "",
        onValueChange = {},
        placeholder = "搜索公版片名 / 导演 / 年份",
        onSearch = {},
        searching = true,
    )
    CinemaHeroSkeleton()
    CinemaSkeletonGrid(count = 6)
}
@PreviewTest
@Preview(name = "清风影厅接口", widthDp = 390, heightDp = 1296, showBackground = true)
@Composable
fun CinemaApiShowcaseScreenshot() = cinemaLightTour {
    CinemaHallMasthead(
        selected = CinemaChannel.API,
        counts = mapOf(CinemaChannel.RECOMMEND to 24, CinemaChannel.API to 16, CinemaChannel.LIVE to 38, CinemaChannel.FAVORITES to 6),
        dateLabel = "12月19日 · 周六",
        onSelect = {},
    )
    CinemaSearchField(
        value = "",
        onValueChange = {},
        placeholder = "搜索 Voyage 接口片名 / 年份",
        onSearch = {},
    )
    CinemaApiSourceRail(
        sources = VoyageVideoApiPresets.presets().map { CinemaApiSourceOption(it.key, it.name) },
        selectedKey = "",
        onSelect = {},
        loading = false,
    )
    CinemaSectionHeader(
        title = "继续观看",
        subtitle = "2 部 · 从上次集数与进度续播",
    )
    CinemaFilmRail(
        films = listOf(sampleApiSeries, sampleApiFilms[0]),
        favoriteIds = setOf(sampleApiFilms[0].identifier),
        resolvingId = null,
        onFilmClick = {},
        onPlay = {},
        onFavorite = {},
        watchByFilm = sampleWatchByFilm,
    )
    CinemaSectionHeader(
        title = "接口片库",
        subtitle = "已载入 48 部 · 全部 16 个 Voyage 接口",
        actionLabel = "刷新",
        onAction = {},
    )
    CinemaFeaturedCarousel(
        films = sampleApiFilms.take(3),
        favoriteIds = setOf("cms:voyage:ruyi:a1"),
        resolvingId = null,
        onPlay = {},
        onFavorite = {},
        onDetails = {},
    )
    filmRow(listOf(sampleApiSeries, sampleApiFilms[0]), setOf("cms:voyage:ruyi:a1"), sampleWatchByFilm)
    filmRow(sampleApiFilms.drop(2).take(2))
    CinemaLoadMoreButton(loading = false, onClick = {})
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
        Spacer(Modifier.size(5.dp))
        Text(
            "片源由第三方 CMS 接口返回，本应用不托管视频；请确认你有权访问该来源",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@PreviewTest
@Preview(name = "清风影厅接口详情", widthDp = 390, heightDp = 1232, showBackground = true)
@Composable
fun CinemaApiDetailShowcaseScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = cinemaColorScheme(false)) {
            Surface(color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize().padding(16.dp)) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 38.dp, height = 4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                            CinemaFilmDetailContent(
                                film = sampleApiSeries,
                                favorite = true,
                                resolving = false,
                                onPlay = { _ -> },
                                onFavorite = {},
                                onDismiss = {},
                                relatedFilms = listOf(sampleApiFilms[0], sampleApiFilms[1], sampleApiFilms[2], sampleApiFilms[3]),
                                relatedFavoriteIds = setOf("cms:voyage:ruyi:a1"),
                                resolvingRelatedId = null,
                                onRelatedClick = {},
                                onRelatedPlay = {},
                                onRelatedFavorite = {},
                                watch = sampleWatchByFilm[sampleApiSeries.identifier],
                                relatedWatchByFilm = sampleWatchByFilm,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaPlayerStageBackdrop() {
    // 16:9 模拟播放画面：深夜蓝幕布与地平线微光，弹层打开时被半透明遮罩压暗。
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A1630),
                        Color(0xFF163766),
                        Color(0xFF060B16),
                    )
                )
            ),
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0x556EA8FF),
                            Color(0x220B1B3A),
                        )
                    )
                ),
        )
    }
}

@PreviewTest
@Preview(name = "清风影厅播放器选集", widthDp = 390, heightDp = 620, showBackground = true)
@Composable
fun CinemaPlayerEpisodesShowcaseScreenshot() {
    Box(Modifier.fillMaxSize().background(Color(0xFF05070D))) {
        CinemaPlayerStageBackdrop()
        CinemaPlayerEpisodeDrawer(
            filmTitle = sampleApiSeries.title,
            lines = sampleApiSeries.cmsLines,
            activeLineIndex = 0,
            activeEpisodeIndex = 2,
            onSelectLine = {},
            onSelectEpisode = {},
            onDismiss = {},
            watchedEpisodeNumbers = setOf(1, 2),
            currentEpisodeProgressPercent = 35,
        )
    }
}

@PreviewTest
@Preview(name = "清风影厅片尾提示", widthDp = 390, heightDp = 620, showBackground = true)
@Composable
fun CinemaEndNextShowcaseScreenshot() {
    Box(Modifier.fillMaxSize().background(Color(0xFF05070D))) {
        CinemaPlayerStageBackdrop()
        CinemaPlayerEndCard(
            filmTitle = sampleApiSeries.title,
            lineName = "如意线路",
            currentLabel = "第3集",
            nextLabel = "第4集",
            totalEpisodes = 18,
            countdownSeconds = 5,
            onPlayNext = {},
            onReplay = {},
            onCancelAuto = {},
            onExit = {},
            onOpenEpisodes = {},
        )
    }
}

@PreviewTest
@Preview(name = "清风影厅全剧完结", widthDp = 390, heightDp = 620, showBackground = true)
@Composable
fun CinemaEndLastShowcaseScreenshot() {
    Box(Modifier.fillMaxSize().background(Color(0xFF05070D))) {
        CinemaPlayerStageBackdrop()
        CinemaPlayerEndCard(
            filmTitle = sampleApiSeries.title,
            lineName = "如意线路",
            currentLabel = "第18集",
            nextLabel = null,
            totalEpisodes = 18,
            countdownSeconds = 0,
            onPlayNext = {},
            onReplay = {},
            onCancelAuto = {},
            onExit = {},
            onOpenEpisodes = {},
        )
    }
}

@PreviewTest
@Preview(name = "清风影厅观看记录", widthDp = 390, heightDp = 600, showBackground = true)
@Composable
fun CinemaWatchManagerShowcaseScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = cinemaColorScheme(false)) {
            Surface(color = Color(0xFFB9C6DA)) {
                Box(Modifier.fillMaxSize().padding(top = 36.dp), contentAlignment = Alignment.BottomCenter) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 38.dp, height = 4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                            CinemaWatchManagerContent(
                                records = listOf(
                                    sampleWatchByFilm.getValue(sampleApiSeries.identifier),
                                    sampleWatchByFilm.getValue(sampleApiFilms[0].identifier),
                                    sampleWatchByFilm.getValue(sampleFilms[0].identifier),
                                    CinemaWatchProgress(
                                        filmId = "archive:metropolis",
                                        filmIdentifier = "metropolis",
                                        title = "大都会",
                                        sourceKind = "archive",
                                        lineIndex = 0,
                                        lineName = "公版片源",
                                        episodeIndex = 0,
                                        episodeNumber = 1,
                                        episodeTitle = "正片",
                                        episodeLabel = "正片",
                                        episodeCount = 1,
                                        episodeUrl = "https://media.example.com/archive/metropolis.mp4",
                                        positionMs = 5_640_000L,
                                        durationMs = 5_640_000L,
                                        updatedAt = 1_799_000_000_000L,
                                    ),
                                ),
                                onOpen = {},
                                onRemove = {},
                                onClear = {},
                                onDismiss = {},
                            )
                        }
                    }
                }
            }
        }
    }
}
