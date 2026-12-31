package com.toolbox.allinone.ui.preview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.media.MusicAmbientBackdrop
import com.toolbox.allinone.media.MusicChartShelf
import com.toolbox.allinone.media.MusicDailyRecommendation
import com.toolbox.allinone.media.MusicDailyShelf
import com.toolbox.allinone.media.MusicThemeState
import com.toolbox.allinone.media.MusicVoyage
import com.toolbox.allinone.media.MusicVoyageEntry
import com.toolbox.allinone.media.MusicVoyageEntryGroup
import com.toolbox.allinone.media.MusicVoyageHero
import com.toolbox.allinone.media.MusicVoyageMasthead
import com.toolbox.allinone.media.MusicVoyagePlaylistCard
import com.toolbox.allinone.media.MusicVoyagePlaylistShelf
import com.toolbox.allinone.media.MusicVoyageProfileHeader
import com.toolbox.allinone.media.MusicVoyageStat
import com.toolbox.allinone.media.MusicVoyageStatStrip
import com.toolbox.allinone.media.NcmToplistInfo
import com.toolbox.allinone.media.OnlinePlaylist
import com.toolbox.allinone.media.OnlineSong
import com.toolbox.allinone.media.musicColorScheme
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

/**
 * v40 信息排版一致性预览（非 Voyage 主题）：
 * 验证同一批信息区块在原生/iOS 下继承各自 Material 配色与透明卡片约定，
 * 不串用暖纸的陶土红 / 米纸底 / 衬线字体。
 */

private val consistencySongs = listOf(
    OnlineSong(1001, "晨雾里的海", "林屿", "潮汐来信", 252_000, "", null, "FLAC", "SQ"),
    OnlineSong(1002, "十一月信笺", "苏晚", "纸上季节", 228_000, "", null, "HQ", ""),
    OnlineSong(1003, "南岸咖啡", "白日慢车", "城市午后", 206_000, "", null, "", ""),
    OnlineSong(1004, "月光车站", "顾青", "夜行手记", 245_000, "", null, "SQ", ""),
)

private val consistencyPlaylists = listOf(
    OnlinePlaylist(2001, "冬日暖茶与旧唱片", "", 28, 128_400, creatorName = "清风编辑部", tags = listOf("冬日")),
    OnlinePlaylist(2002, "通勤地铁的白噪音", "", 42, 96_200, creatorName = "林屿", tags = listOf("通勤")),
    OnlinePlaylist(2003, "深夜写作电台", "", 19, 74_500, creatorName = "苏晚", tags = listOf("夜晚")),
)

private val consistencyCharts = listOf(
    NcmToplistInfo(3001, "热歌榜", "实时热度", "", 8_420_000, trackCount = 100, updateFrequency = "每日更新", type = "热歌"),
    NcmToplistInfo(3002, "新歌榜", "最新上架", "", 3_180_000, trackCount = 100, updateFrequency = "每日更新", type = "新歌"),
    NcmToplistInfo(3003, "飙升榜", "涨幅最快", "", 2_760_000, trackCount = 100, updateFrequency = "每日更新", type = "飙升"),
)

private val consistencyDaily = MusicDailyRecommendation(
    dateLabel = "12月19日",
    songs = consistencySongs,
    reasons = mapOf(1001L to "今晚从一首舒缓的歌开始，把夜色放慢。"),
)

@Composable
private fun themedShowcase(style: String, content: @Composable () -> Unit) {
    MusicThemeState.set(style)
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MaterialTheme(colorScheme = musicColorScheme(false)) {
            CompositionLocalProvider(LocalMotionEnabled provides false) {
                content()
            }
        }
    }
}

@PreviewTest
@Preview(name = "原生主题发现页排版", widthDp = 390, heightDp = 1480, showBackground = true)
@Composable
fun MusicNativeDiscoverConsistencyScreenshot() = themedShowcase("native") {
    MusicAmbientBackdrop(accent = MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.tertiary) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        ) {
            item {
                MusicVoyageMasthead(
                    greeting = "晚上好",
                    poem = "把白天没听完的歌，留给今晚的灯。",
                    songCount = 6,
                    favoriteCount = 23,
                    playlistCount = 6,
                    songLabel = "热歌",
                    sourceLabel = "清风曲库",
                )
            }
            item {
                MusicVoyageHero(
                    song = consistencySongs.first(),
                    onPlay = {},
                    onShuffle = {},
                    supportingText = "从一首舒缓的歌开始，把夜色放慢。",
                )
            }
            item {
                MusicDailyShelf(daily = consistencyDaily, onOpenSong = {}, onPlayAll = {})
            }
            item {
                MusicChartShelf(charts = consistencyCharts, onOpen = {}, onOpenAll = {})
            }
            item {
                MusicVoyagePlaylistShelf(playlists = consistencyPlaylists, onOpen = {})
            }
        }
    }
}

@PreviewTest
@Preview(name = "iOS主题我的歌单排版", widthDp = 390, heightDp = 1080, showBackground = true)
@Composable
fun MusicIosMinePlaylistConsistencyScreenshot() = themedShowcase("ios") {
    MusicAmbientBackdrop(accent = MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.tertiary) {
        Column(Modifier.fillMaxSize().padding(top = 20.dp)) {
            MusicVoyageProfileHeader(
                nickname = "清风听众",
                signature = "在音乐里遇见另一个自己",
                userId = "QF284610",
                onEdit = {},
            )
            MusicVoyageStatStrip(
                stats = listOf(
                    MusicVoyageStat("收藏", "23", Icons.Default.Favorite),
                    MusicVoyageStat("歌单", "6", Icons.Default.QueueMusic),
                    MusicVoyageStat("本地", "356", Icons.Default.Headphones),
                ),
            )
            MusicVoyageEntryGroup(
                kicker = "LIBRARY · 音乐功能",
                title = "你的音乐",
                entries = listOf(
                    MusicVoyageEntry("我的歌单", "6 个本地歌单", Icons.Default.PlaylistPlay) {},
                    MusicVoyageEntry("收藏歌曲", "23 首收藏歌曲", Icons.Default.Favorite) {},
                ),
            )
            MusicVoyagePlaylistCard(name = "冬日暖茶与旧唱片", songCount = 28, index = 0, onClick = {}, onRename = {})
            MusicVoyagePlaylistCard(name = "通勤地铁的白噪音", songCount = 42, index = 1, onClick = {}, onRename = {})
        }
    }
}
