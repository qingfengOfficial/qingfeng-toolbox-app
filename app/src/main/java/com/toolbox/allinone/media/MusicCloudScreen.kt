package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.LocalThemeDark

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.launch

/** 收藏的在线歌曲（持久化到 SharedPreferences） */
object MusicFavorites {
    private const val PREFS = "music_favorites"
    private const val KEY = "favorites_json"

    fun load(context: android.content.Context): List<OnlineSong> {
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                OnlineSong(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    album = o.optString("album"),
                    durationMs = o.optLong("durationMs"),
                    coverUrl = o.optString("coverUrl"),
                    songUrl = null,
                    qualityTag = o.optString("qualityTag"),
                    platformTag = o.optString("platformTag"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: android.content.Context, list: List<OnlineSong>) {
        val arr = org.json.JSONArray()
        list.forEach { s ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("album", s.album)
                    put("durationMs", s.durationMs)
                    put("coverUrl", s.coverUrl)
                    put("qualityTag", s.qualityTag)
                    put("platformTag", s.platformTag)
                }
            )
        }
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    fun toggle(context: android.content.Context, song: OnlineSong): Boolean {
        val list = load(context).toMutableList()
        val exists = list.any { it.id == song.id }
        if (exists) list.removeAll { it.id == song.id } else list.add(0, song)
        save(context, list)
        return !exists
    }

    fun isFavorite(context: android.content.Context, songId: Long): Boolean =
        load(context).any { it.id == songId }
}

/** 音乐云端页：收藏聚合（在线收藏 + 本地喜欢），无真实云盘（免登录） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicCloudScreen(
    navController: NavController,
    container: AppContainer,
) {
    val context = LocalContext.current
    var favorites by remember { mutableStateOf(MusicFavorites.load(context)) }
    var query by remember { mutableStateOf("") }
    val voyage = MusicThemeState.isVoyage()
    val dark = LocalThemeDark.current
    val playbackController = remember { MusicPlaybackController(context, container.media) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // 【点歌加载/失败提示】startSong 取链最长 12s，期间给用户可见反馈；失败不再静默
    var playMessage by remember { mutableStateOf<String?>(null) }

    val visibleFavorites = remember(favorites, query) {
        val keyword = query.trim()
        if (keyword.isBlank()) favorites else favorites.filter { song ->
            song.title.contains(keyword, ignoreCase = true) ||
                song.artist.contains(keyword, ignoreCase = true) ||
                song.album.contains(keyword, ignoreCase = true)
        }
    }

    fun playSong(song: OnlineSong, list: List<OnlineSong>) {
        scope.launch {
            playMessage = "正在获取《${song.title}》播放地址…"
            val result = runCatching {
                playbackController.startSong(
                    song = song,
                    list = list,
                    preferredSource = MusicPlaybackPreferences.sourceName(context),
                )
            }.getOrNull()
            if (result == null) {
                playMessage = "无法获取《${song.title}》的播放地址，请检查网络后重试"
                return@launch
            }
            playMessage = null
            navController.navigate(MediaPlayerRoute.create(android.net.Uri.parse(result.url))) { launchSingleTop = true }
        }
    }

    // edge-to-edge：整页避开状态栏/挖孔/导航条，标题与列表末项不被系统栏遮挡
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp)) {
        // 收藏页作为 CLOUD tab 嵌入：顶部悬浮顶栏占 0~94dp（状态栏~28 + 8 + 顶栏58），
        // safeDrawing 已避状态栏（内容从~28dp 起），固定标题需再避 8+58=66dp → Spacer 加大到 80dp
        Spacer(Modifier.height(80.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "我的收藏",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (voyage) MusicVoyage.DisplayFamily else androidx.compose.ui.text.font.FontFamily.Default,
                    color = if (voyage) MusicVoyage.ink(dark) else androidx.compose.ui.graphics.Color.Unspecified,
                )
                Text(
                    "收藏与喜欢的歌曲会出现在这里（免登录）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (favorites.isNotEmpty()) {
                TextButton(onClick = { playSong(favorites.first(), favorites) }) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("播放全部", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (favorites.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("在收藏中搜索歌名 / 歌手 / 专辑", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (query.isBlank()) null else {
                    {
                        Icon(
                            Icons.Default.Clear,
                            "清除",
                            modifier = Modifier.size(18.dp).clickable { query = "" },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        when {
            favorites.isEmpty() -> {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.FavoriteBorder, null, modifier = Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("还没有收藏歌曲", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("在播放页点击 ♥ 即可收藏", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            visibleFavorites.isEmpty() -> {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("没有匹配的收藏歌曲", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else -> {
                Text(
                    "共 ${visibleFavorites.size} 首收藏" + if (query.isBlank()) "" else " · 筛选结果",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    // 顶部不再叠加 116dp：标题/搜索框已经在列表外，列表直接从第一首开始。
                    contentPadding = PaddingValues(top = 2.dp, bottom = 200.dp),
                ) {
                    items(visibleFavorites, key = { song -> "${song.id}_${song.title}" }) { song ->
                        Surface(
                            onClick = { playSong(song, visibleFavorites) },
                            shape = RoundedCornerShape(if (voyage) 16.dp else 14.dp),
                            color = musicCardColor(dark),
                            border = if (voyage) androidx.compose.foundation.BorderStroke(1.dp, MusicVoyage.line(dark)) else null,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            ListItem(
                                leadingContent = { SongCoverImage(coverUrl = song.coverUrl, size = 42.dp) },
                                headlineContent = {
                                    Text(
                                        song.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = if (voyage) MusicVoyage.DisplayFamily else androidx.compose.ui.text.font.FontFamily.Default,
                                        color = if (voyage) MusicVoyage.ink(dark) else androidx.compose.ui.graphics.Color.Unspecified,
                                    )
                                },
                                supportingContent = {
                                    Text("${song.artist} · ${song.album}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                trailingContent = {
                                    Icon(
                                        Icons.Default.Favorite,
                                        "取消收藏",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp).clickable {
                                            MusicFavorites.toggle(context, song)
                                            favorites = MusicFavorites.load(context)
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
        // 【点歌加载/失败提示】浮动在列表下方（加载/失败时可见，不遮挡列表）
        playMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(
                msg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
        }
    }
}
