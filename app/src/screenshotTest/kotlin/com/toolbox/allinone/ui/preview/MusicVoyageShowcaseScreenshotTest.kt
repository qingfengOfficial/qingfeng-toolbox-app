package com.toolbox.allinone.ui.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.rememberNavController
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.media.MusicAmbientBackdrop
import com.toolbox.allinone.media.MusicChartShelf
import com.toolbox.allinone.media.MusicDailyShelf
import com.toolbox.allinone.media.MusicNavBar
import com.toolbox.allinone.media.MusicNavTab
import com.toolbox.allinone.media.MusicPlaylistRecommendationsScreen
import com.toolbox.allinone.media.MusicThemeState
import com.toolbox.allinone.media.MusicTopBar
import com.toolbox.allinone.media.MusicVoyage
import com.toolbox.allinone.media.MusicVoyageAction
import com.toolbox.allinone.media.MusicVoyageActionDock
import com.toolbox.allinone.media.MusicVoyageAlbumSleeve
import com.toolbox.allinone.media.MusicVoyageControlDeck
import com.toolbox.allinone.media.MusicVoyageCoverArt
import com.toolbox.allinone.media.MusicVoyageEmptyState
import com.toolbox.allinone.media.MusicVoyageEntry
import com.toolbox.allinone.media.MusicVoyageEntryGroup
import com.toolbox.allinone.media.MusicVoyageHaloIcon
import com.toolbox.allinone.media.MusicVoyageHero
import com.toolbox.allinone.media.MusicVoyageMasthead
import com.toolbox.allinone.media.MusicVoyageMiniModel
import com.toolbox.allinone.media.MusicVoyageMiniPlayer
import com.toolbox.allinone.media.MusicVoyagePlaylistCard
import com.toolbox.allinone.media.MusicVoyagePlaylistShelf
import com.toolbox.allinone.media.MusicVoyagePrimaryButton
import com.toolbox.allinone.media.MusicVoyageProfileHeader
import com.toolbox.allinone.media.MusicVoyageSectionHeader
import com.toolbox.allinone.media.MusicVoyageStat
import com.toolbox.allinone.media.MusicVoyageStatStrip
import com.toolbox.allinone.media.MusicVoyageTrackRow
import com.toolbox.allinone.media.MusicVoyageVinylDisc
import com.toolbox.allinone.media.NcmToplistInfo
import com.toolbox.allinone.media.OnlinePlaylist
import com.toolbox.allinone.media.OnlineSong
import com.toolbox.allinone.media.MusicDailyRecommendation
import com.toolbox.allinone.media.musicColorScheme
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.ToolboxTheme

/**
 * 音乐界面 v39 预览稿（截图测试专用）：
 * 直接组合真实页面使用的 Voyage 组件与样例数据，用于验证视觉与版式；
 * 不依赖 AppContainer/ExoPlayer/网络，避免 layoutlib 里初始化播放器失败。
 */

private val showcaseSongs = listOf(
    OnlineSong(1001, "晨雾里的海", "林屿", "潮汐来信", 252_000, "", null, "FLAC", "SQ"),
    OnlineSong(1002, "十一月信笺", "苏晚", "纸上季节", 228_000, "", null, "HQ", ""),
    OnlineSong(1003, "南岸咖啡", "白日慢车", "城市午后", 206_000, "", null, "", ""),
    OnlineSong(1004, "月光车站", "顾青", "夜行手记", 245_000, "", null, "SQ", ""),
    OnlineSong(1005, "风的形状", "木格子", "山野回声", 219_000, "", null, "", ""),
    OnlineSong(1006, "慢日落", "陈未", "黄昏练习册", 262_000, "", null, "HQ", ""),
    OnlineSong(1007, "雨后便利店", "小岛电台", "蓝色收据", 197_000, "", null, "", ""),
    OnlineSong(1008, "旧唱片店", "周末复调", "胶片与灰", 234_000, "", null, "FLAC", "SQ"),
)

private val showcasePlaylists = listOf(
    OnlinePlaylist(2001, "冬日暖茶与旧唱片", "", 28, 128_400, creatorName = "清风编辑部", tags = listOf("冬日", "复古")),
    OnlinePlaylist(2002, "通勤地铁的白噪音", "", 42, 96_200, creatorName = "林屿", tags = listOf("通勤")),
    OnlinePlaylist(2003, "深夜写作电台", "", 19, 74_500, creatorName = "苏晚", tags = listOf("夜晚")),
    OnlinePlaylist(2004, "周末厨房摇摆", "", 31, 52_800, creatorName = "白日慢车", tags = listOf("爵士")),
    OnlinePlaylist(2005, "海风与公路", "", 36, 88_100, creatorName = "顾青", tags = listOf("公路")),
    OnlinePlaylist(2006, "雨天窗边爵士", "", 24, 61_300, creatorName = "木格子", tags = listOf("爵士")),
)

private val showcaseCharts = listOf(
    NcmToplistInfo(3001, "热歌榜", "实时热度", "", 8_420_000, trackCount = 100, updateFrequency = "每日更新", type = "热歌"),
    NcmToplistInfo(3002, "新歌榜", "最新上架", "", 3_180_000, trackCount = 100, updateFrequency = "每日更新", type = "新歌"),
    NcmToplistInfo(3003, "飙升榜", "涨幅最快", "", 2_760_000, trackCount = 100, updateFrequency = "每日更新", type = "飙升"),
    NcmToplistInfo(3004, "原创榜", "独立新声", "", 1_940_000, trackCount = 50, updateFrequency = "每周更新", type = "原创"),
)

private val showcaseDaily = MusicDailyRecommendation(
    dateLabel = "12月19日",
    songs = showcaseSongs.take(8),
    reasons = mapOf(1001L to "今晚从一首舒缓的歌开始，把夜色放慢。"),
)

private fun showcaseMiniModel() = MusicVoyageMiniModel(
    title = "晨雾里的海",
    artist = "林屿",
    album = "潮汐来信",
    quality = "无损",
    isPlaying = true,
    progress = 0.38f,
)

@Composable
private fun voyageShowcase(content: @Composable () -> Unit) {
    // 截图进程内会与其他主题预览共用单例，进入前固定主题，避免互相串色。
    MusicThemeState.set("voyage")
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = musicColorScheme(false)) {
            CompositionLocalProvider(LocalMotionEnabled provides false) {
                content()
            }
        }
    }
}

@PreviewTest
@Preview(name = "音乐首页Voyage", widthDp = 390, heightDp = 2230, showBackground = true)
@Composable
fun MusicVoyageHomeShowcaseScreenshot() = voyageShowcase {
    MusicAmbientBackdrop(accent = MusicVoyage.Clay to MusicVoyage.Amber) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 116.dp, bottom = 200.dp),
            ) {
                item {
                    MusicVoyageMasthead(
                        greeting = "晚上好",
                        poem = "把白天没听完的歌，留给今晚的灯。",
                        songCount = 6,
                        favoriteCount = 23,
                        playlistCount = 6,
                        songLabel = "热歌",
                        sourceLabel = "清风编辑部",
                    )
                }
                item {
                    MusicVoyageHero(
                        song = showcaseSongs.first(),
                        onPlay = {},
                        onShuffle = {},
                        supportingText = "从一首舒缓的歌开始，把夜色放慢。",
                    )
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf("推荐", "热歌", "新歌", "歌单", "飙升", "原创").forEachIndexed { index, label ->
                            val selected = index == 0
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) MusicVoyage.Clay else MusicVoyage.card(false).copy(alpha = 0.62f))
                                    .border(1.dp, if (selected) Color.Transparent else MusicVoyage.line(false), RoundedCornerShape(50))
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    label,
                                    color = if (selected) MusicVoyage.Cream else MusicVoyage.muted(false),
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MusicVoyage.card(false).copy(alpha = 0.72f))
                                .border(1.dp, MusicVoyage.line(false), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Search, null, tint = MusicVoyage.muted(false), modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("搜索歌曲、专辑、歌手、歌单", color = MusicVoyage.muted(false), fontSize = 11.5.sp)
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("搜索类型", color = MusicVoyage.muted(false), fontSize = 9.sp)
                            Spacer(Modifier.width(8.dp))
                            Text("歌曲", color = MusicVoyage.accent(false), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(10.dp))
                            Text("清风曲库", color = MusicVoyage.accent(false), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item {
                    MusicDailyShelf(daily = showcaseDaily, onOpenSong = {}, onPlayAll = {})
                }
                item {
                    MusicChartShelf(charts = showcaseCharts, onOpen = {}, onOpenAll = {})
                }
                item {
                    MusicVoyagePlaylistShelf(playlists = showcasePlaylists, onOpen = {})
                }
                item {
                    MusicVoyageSectionHeader(
                        kicker = "CHART",
                        title = "热歌榜",
                        subtitle = "实时榜单 · 本周最受注目",
                        trailing = "播放全部",
                    )
                }
                itemsIndexed(showcaseSongs.take(3), key = { _, song -> song.id }) { index, song ->
                    MusicVoyageTrackRow(
                        song = song,
                        rank = index + 1,
                        onClick = {},
                        onDownload = {},
                        onFavorite = {},
                    )
                }
            }
            MusicTopBar(
                tab = MusicNavTab.DISCOVER,
                onOpenEcosystem = {},
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
            )
            MusicVoyageMiniPlayer(
                model = showcaseMiniModel(),
                onOpen = {},
                onToggle = {},
                onNext = {},
                onClose = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp)
                    .width(342.dp),
            )
            MusicNavBar(
                selected = MusicNavTab.DISCOVER,
                onSelect = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )
        }
    }
}

@PreviewTest
@Preview(name = "音乐播放页Voyage", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun MusicVoyagePlayerShowcaseScreenshot() = voyageShowcase {
    val coverColors = Color(0xFF7E3324) to Color(0xFFC86C48)
    Box(Modifier.fillMaxSize().background(MusicVoyage.playerBrush(coverColors.first, false))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(coverColors.first.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(w * 0.18f, h * 0.08f),
                    radius = w * 1.08f,
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(coverColors.second.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.90f, h * 0.45f),
                    radius = w * 0.85f,
                )
            )
            val c = Offset(w * 0.5f, h * 0.30f)
            listOf(0.66f, 0.84f, 1.02f).forEach { f ->
                drawCircle(
                    color = MusicVoyage.Cream.copy(alpha = 0.032f),
                    radius = w * f,
                    center = c,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                )
            }
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.16f),
                    0.22f to Color.Transparent,
                    0.80f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.32f),
                )
            )
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶栏：收起 / 正在聆听 / 信息与分享
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(96.dp), contentAlignment = Alignment.CenterStart) {
                    Box(
                        Modifier.size(38.dp).clip(CircleShape)
                            .background(MusicVoyage.Cream.copy(alpha = 0.07f))
                            .border(1.dp, MusicVoyage.Cream.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, "收起", tint = MusicVoyage.Cream.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
                    }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(MusicVoyage.ClayLight))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "正在聆听",
                        color = MusicVoyage.CreamMuted,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        fontFamily = MusicVoyage.DisplayFamily,
                    )
                }
                Row(Modifier.width(96.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(MusicVoyage.Cream.copy(alpha = 0.07f))
                            .border(1.dp, MusicVoyage.Cream.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Info, "歌曲信息", tint = MusicVoyage.Cream.copy(alpha = 0.9f), modifier = Modifier.size(18.dp)) }
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(MusicVoyage.Cream.copy(alpha = 0.07f))
                            .border(1.dp, MusicVoyage.Cream.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Share, "分享", tint = MusicVoyage.Cream.copy(alpha = 0.9f), modifier = Modifier.size(18.dp)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
            // 封面舞台：黑胶盘 + 叠层封套
            val coverSize = 256.dp
            val discSize = coverSize * 0.90f
            Box(Modifier.width(coverSize + 50.dp).height(coverSize), contentAlignment = Alignment.Center) {
                MusicVoyageVinylDisc(
                    discSize = discSize,
                    rotationZ = 18f,
                    coverColors = coverColors,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = 84.dp),
                )
                MusicVoyageAlbumSleeve(
                    coverSize = coverSize,
                    sleeveScale = 1f,
                    coverColors = coverColors,
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    MusicVoyageCoverArt(
                        seed = "晨雾里的海|林屿",
                        title = "晨雾里的海",
                        modifier = Modifier.fillMaxSize(),
                        corner = 26.dp,
                    )
                    // 顶部微光 + 底部暗角
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.10f),
                                0.34f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.34f),
                            )
                        )
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Text(
                "晨雾里的海",
                color = MusicVoyage.Cream,
                fontFamily = MusicVoyage.DisplayFamily,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text("林屿 · 潮汐来信", color = MusicVoyage.CreamMuted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.width(18.dp).height(2.dp).clip(RoundedCornerShape(50)).background(MusicVoyage.ClayLight.copy(alpha = 0.85f)))
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ShowcaseMetaChip("在线音源", emphasized = true)
                ShowcaseMetaChip("FLAC · 无损", emphasized = false)
            }
            Spacer(Modifier.height(10.dp))

            MusicVoyageControlDeck(
                progress = { 0.38f },
                positionMs = 95_760L,
                durationMs = 252_000L,
                isPlaying = true,
                modeIndex = 0,
                favorite = true,
                onProgressChange = {},
                onModeClick = {},
                onPrevious = {},
                onTogglePlay = {},
                onNext = {},
                onToggleFavorite = {},
            )
            Spacer(Modifier.height(10.dp))
            MusicVoyageActionDock(
                actions = listOf(
                    MusicVoyageAction("lyrics", Icons.Default.Notes, "歌词"),
                    MusicVoyageAction("timer", Icons.Default.Bedtime, "定时 30", active = true),
                    MusicVoyageAction("queue", Icons.Default.QueueMusic, "队列 6", active = true),
                    MusicVoyageAction("more", Icons.Default.MoreVert, "更多"),
                )
            )
            }
        }
    }
}

@Composable
private fun ShowcaseMetaChip(text: String, emphasized: Boolean) {
    val accent = MusicVoyage.ClayLight
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (emphasized) accent.copy(alpha = 0.16f) else MusicVoyage.Cream.copy(alpha = 0.07f))
            .border(1.dp, if (emphasized) accent.copy(alpha = 0.34f) else MusicVoyage.Cream.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (emphasized) {
            Box(Modifier.size(4.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, color = if (emphasized) accent else MusicVoyage.CreamMuted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
    }
}

@PreviewTest
@Preview(name = "音乐我的Voyage", widthDp = 390, heightDp = 1660, showBackground = true)
@Composable
fun MusicVoyageMineShowcaseScreenshot() = voyageShowcase {
    MusicAmbientBackdrop(accent = MusicVoyage.Clay to MusicVoyage.Amber) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 116.dp, bottom = 170.dp),
            ) {
                item {
                    MusicVoyageProfileHeader(
                        nickname = "清风听众",
                        signature = "在音乐里遇见另一个自己",
                        userId = "QF284610",
                        onEdit = {},
                    )
                }
                item {
                    MusicVoyageStatStrip(
                        stats = listOf(
                            MusicVoyageStat("收藏", "23", Icons.Default.Favorite),
                            MusicVoyageStat("歌单", "6", Icons.Default.QueueMusic),
                            MusicVoyageStat("本地", "356", Icons.Default.Headphones),
                        )
                    )
                }
                item {
                    MusicVoyageSectionHeader(
                        kicker = "SOURCE HEALTH",
                        title = "音源健康",
                        subtitle = "根据实际播放结果记录表现，用于后续取链优化",
                    )
                    val shape = RoundedCornerShape(22.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(shape)
                            .background(MusicVoyage.card(false).copy(alpha = 0.76f))
                            .border(1.dp, MusicVoyage.line(false), shape)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MusicVoyageHaloIcon(Icons.Default.Language, MusicVoyage.accent(false), size = 32.dp, iconSize = 16.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(
                            "尚未积累性能数据，播放后会自动统计。",
                            fontSize = 11.sp,
                            color = MusicVoyage.muted(false),
                        )
                    }
                }
                item {
                    MusicVoyageEntryGroup(
                        kicker = "LIBRARY · 音乐功能",
                        title = "你的音乐",
                        entries = listOf(
                            MusicVoyageEntry("我的歌单", "6 个本地歌单", Icons.Default.PlaylistPlay) {},
                            MusicVoyageEntry("收藏歌曲", "23 首收藏歌曲", Icons.Default.Favorite) {},
                            MusicVoyageEntry("平台账号与歌单", "登录多平台账号并同步歌单", Icons.Default.QueueMusic) {},
                            MusicVoyageEntry("最近播放", "48 条播放记录", Icons.Default.History) {},
                            MusicVoyageEntry("下载管理", "查看下载任务与保存结果", Icons.Default.Download) {},
                        ),
                    )
                }
                item {
                    MusicVoyageEntryGroup(
                        kicker = "PREFERENCES · 设置",
                        title = "偏好与维护",
                        entries = listOf(
                            MusicVoyageEntry("音源生态", "切换音乐源与默认搜索源", Icons.Default.Language) {},
                            MusicVoyageEntry("音乐主题", "暖纸、原生、iOS、液态玻璃四套视觉风格", Icons.Default.Palette) {},
                            MusicVoyageEntry("音乐诊断", "查看播放状态、队列、缓存与音源健康度", Icons.Default.Info) {},
                            MusicVoyageEntry("运行日志", "查看音乐模块运行日志，帮助定位问题", Icons.Default.Info) {},
                            MusicVoyageEntry("清除缓存", "清理封面与临时缓存", Icons.Default.Storage) {},
                            MusicVoyageEntry("关于音乐", "版本信息与开源说明", Icons.Default.Info) {},
                        ),
                    )
                }
            }
            MusicTopBar(
                tab = MusicNavTab.MINE,
                onOpenEcosystem = {},
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
            )
            MusicNavBar(
                selected = MusicNavTab.MINE,
                onSelect = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )
        }
    }
}

@PreviewTest
@Preview(name = "音乐歌单Voyage", widthDp = 390, heightDp = 930, showBackground = true)
@Composable
fun MusicVoyagePlaylistShowcaseScreenshot() = voyageShowcase {
    MusicAmbientBackdrop(accent = MusicVoyage.Clay to MusicVoyage.Amber) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 116.dp, bottom = 200.dp),
            ) {
                item {
                    MusicVoyageSectionHeader(
                        kicker = "MY RECORDS · 唱片册",
                        title = "我的唱片册",
                        subtitle = "把喜欢的歌收集成一张张私人唱片",
                        trailing = "6 张 · 新建",
                    )
                }
                itemsIndexed(showcasePlaylists.take(5), key = { _, pl -> pl.id }) { index, pl ->
                    MusicVoyagePlaylistCard(
                        name = pl.name,
                        songCount = pl.trackCount,
                        index = index,
                        onClick = {},
                        onRename = {},
                    )
                }
                item {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        MusicVoyagePrimaryButton(text = "新建歌单", icon = Icons.Default.Add, onClick = {})
                    }
                }
            }
            MusicTopBar(
                tab = MusicNavTab.PLAYLIST,
                onOpenEcosystem = {},
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
            )
            MusicNavBar(
                selected = MusicNavTab.PLAYLIST,
                onSelect = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )
        }
    }
}

@PreviewTest
@Preview(name = "音乐歌单空态Voyage", widthDp = 390, heightDp = 780, showBackground = true)
@Composable
fun MusicVoyagePlaylistEmptyShowcaseScreenshot() = voyageShowcase {
    MusicAmbientBackdrop(accent = MusicVoyage.Clay to MusicVoyage.Amber) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(116.dp))
                MusicVoyageSectionHeader(
                    kicker = "MY RECORDS · 唱片册",
                    title = "我的唱片册",
                    subtitle = "把喜欢的歌收集成一张张私人唱片",
                    trailing = "0 张 · 新建",
                )
                Box(Modifier.fillMaxWidth().height(390.dp), contentAlignment = Alignment.Center) {
                    MusicVoyageEmptyState(
                        icon = Icons.Default.QueueMusic,
                        title = "还没有一张歌单",
                        subtitle = "把常听的本地音乐收进第一张私人唱片，\n按场景与心情慢慢整理。",
                        action = {
                            MusicVoyagePrimaryButton(text = "新建第一张歌单", icon = Icons.Default.Add, onClick = {})
                        },
                    )
                }
            }
            MusicTopBar(
                tab = MusicNavTab.PLAYLIST,
                onOpenEcosystem = {},
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
            )
            MusicNavBar(
                selected = MusicNavTab.PLAYLIST,
                onSelect = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )
        }
    }
}
@PreviewTest
@Preview(name = "音乐收藏Voyage", widthDp = 390, heightDp = 980, showBackground = true)
@Composable
fun MusicVoyageCloudShowcaseScreenshot() = voyageShowcase {
    MusicAmbientBackdrop(accent = MusicVoyage.Clay to MusicVoyage.Amber) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 116.dp, bottom = 170.dp, start = 16.dp, end = 16.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "COLLECTION · 收藏夹",
                                color = MusicVoyage.accent(false),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "我的收藏",
                                color = MusicVoyage.ink(false),
                                fontFamily = MusicVoyage.DisplayFamily,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "共 23 首 · 点亮红心，留给下次循环",
                                color = MusicVoyage.muted(false),
                                fontSize = 10.sp,
                            )
                        }
                        MusicVoyagePrimaryButton(text = "播放全部", icon = Icons.Default.PlayArrow, onClick = {})
                    }
                }
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 8.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MusicVoyage.card(false).copy(alpha = 0.72f))
                            .border(1.dp, MusicVoyage.line(false), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, null, tint = MusicVoyage.muted(false), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("在收藏中搜索歌名 / 歌手 / 专辑", color = MusicVoyage.muted(false), fontSize = 11.sp)
                    }
                }
                item {
                    Text(
                        "共 23 首收藏",
                        color = MusicVoyage.muted(false),
                        fontSize = 9.5.sp,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                    )
                }
                itemsIndexed(showcaseSongs.take(6), key = { _, song -> song.id }) { _, song ->
                    val rowShape = RoundedCornerShape(18.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(rowShape)
                            .background(MusicVoyage.card(false).copy(alpha = 0.80f))
                            .border(1.dp, MusicVoyage.line(false), rowShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MusicVoyageCoverArt(
                            seed = "${song.title}|${song.artist}",
                            title = song.title,
                            modifier = Modifier.size(46.dp),
                            corner = 10.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                song.title,
                                color = MusicVoyage.ink(false),
                                fontFamily = MusicVoyage.DisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${song.artist} · ${song.album}",
                                color = MusicVoyage.muted(false),
                                fontSize = 10.sp,
                                maxLines = 1,
                            )
                        }
                        Icon(
                            Icons.Default.Favorite,
                            "取消收藏",
                            tint = MusicVoyage.accent(false),
                            modifier = Modifier.padding(horizontal = 9.dp).size(19.dp),
                        )
                    }
                }
            }
            MusicTopBar(
                tab = MusicNavTab.CLOUD,
                onOpenEcosystem = {},
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
            )
            MusicNavBar(
                selected = MusicNavTab.CLOUD,
                onSelect = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )
        }
    }
}
