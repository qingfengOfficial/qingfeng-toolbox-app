/*
 * SPDX-License-Identifier: GPL-3.0-only
 * Album/artist detail flow adapted from MeloX
 * (https://github.com/youshen2/MeloX), Features/Album/AlbumDetailView.swift
 * and Features/Artist/ArtistDetailView.swift. Android UI is a Kotlin/Compose adaptation.
 */
package com.toolbox.allinone.media

import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped

import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Typed album / artist detail pages adapted from MeloX's AlbumDetailView and ArtistDetailView.
 * Catalog entities stay separate from playable Song entries; only page.songs can enter the queue.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicCatalogDetailScreen(
    navController: NavController,
    type: MusicSearchType,
    catalogId: Long,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val controller = remember { MusicPlaybackController(context, container.media) }
    val scope = rememberCoroutineScope()
    var page by remember(catalogId, type) { mutableStateOf<MusicCatalogPage?>(null) }
    var loading by remember(catalogId, type) { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var requestGeneration by remember { mutableStateOf(0L) }

    fun load() {
        val generation = ++requestGeneration
        loading = page == null
        refreshing = true
        error = null
        scope.launch {
            try {
                MusicApiClient.loadBase(context)
                MusicApiClient.loadMode(context)
                val result = MusicApiClient.catalogDetail(type, catalogId)
                if (generation == requestGeneration) {
                    page = result
                    if (result == null) error = "目录详情暂不可用，请检查网络或稍后重试。"
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                if (generation == requestGeneration) error = failure.message ?: "目录详情加载失败"
            } finally {
                if (generation == requestGeneration) {
                    loading = false
                    refreshing = false
                }
            }
        }
    }

    LaunchedEffect(catalogId, type) {
        page = null
        load()
    }

    fun playSong(song: OnlineSong, queue: List<OnlineSong>) {
        scope.launch {
            feedback = "正在获取《${song.title}》播放地址…"
            val result = controller.startSong(
                song = song,
                list = queue,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            )
            if (result == null) {
                feedback = "《${song.title}》暂时没有可用播放地址"
                delay(2500)
                feedback = null
            } else {
                feedback = null
                navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
            }
        }
    }

    val screenTitle = when (type) {
        MusicSearchType.ALBUM -> "专辑详情"
        MusicSearchType.ARTIST -> "歌手主页"
        else -> "音乐详情"
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(page?.title ?: screenTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { load() }, enabled = !refreshing) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { load() },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when {
                loading && page == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                page == null -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(error ?: "详情暂不可用", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { load() }) { Text("重新加载") }
                }
                else -> {
                    val content = page!!
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    SongCoverImage(
                                        coverUrl = content.coverUrl.takeIf { it.startsWith("http") },
                                        size = 124.dp,
                                        title = content.title,
                                        artist = content.subtitle,
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(content.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        if (content.subtitle.isNotBlank()) {
                                            Text(content.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (content.metadata.isNotBlank()) {
                                            Text(content.metadata, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Text(
                                            if (content.type == MusicSearchType.ALBUM) "专辑" else "歌手",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        if (content.description.isNotBlank()) {
                            item {
                                Text(content.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 5, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (content.relatedArtists.isNotEmpty()) {
                            item {
                                Text("艺人信息", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            items(content.relatedArtists, key = { "related_artist_${it.id}" }) { artist ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(MaterialTheme.shapes.large)
                                        .clickable { navController.navigateTyped(QfTypedRoute.MusicArtist(artist.id.toString())) { launchSingleTop = true } }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SongCoverImage(coverUrl = artist.coverUrl.takeIf { it.startsWith("http") }, size = 48.dp)
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(artist.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(artist.detail.ifBlank { artist.subtitle }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (content.songs.isNotEmpty()) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("热门歌曲 / 曲目", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { playSong(content.songs.first(), content.songs) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("播放全部")
                                    }
                                }
                            }
                            items(content.songs, key = { "catalog_song_${it.id}_${it.title}" }) { song ->
                                CatalogSongRow(song) { playSong(song, content.songs) }
                            }
                        }
                        if (content.relatedAlbums.isNotEmpty()) {
                            item {
                                Text("专辑作品", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            items(content.relatedAlbums, key = { "related_album_${it.id}" }) { album ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(MaterialTheme.shapes.large)
                                        .clickable { navController.navigateTyped(QfTypedRoute.MusicAlbum(album.id.toString())) { launchSingleTop = true } }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SongCoverImage(coverUrl = album.coverUrl.takeIf { it.startsWith("http") }, size = 54.dp)
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(album.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(listOf(album.subtitle, album.detail).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Default.Album, contentDescription = "打开专辑", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (feedback != null) {
                            item { Text(feedback.orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogSongRow(song: OnlineSong, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongCoverImage(coverUrl = song.coverUrl.takeIf { it.startsWith("http") }, size = 48.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(song.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            if (song.durationMs > 0L) formatCatalogDuration(song.durationMs) else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(Icons.Default.PlayArrow, contentDescription = "播放", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp).size(20.dp))
    }
}

private fun formatCatalogDuration(durationMs: Long): String {
    val seconds = durationMs.coerceAtLeast(0L) / 1_000L
    return "%d:%02d".format(java.util.Locale.ROOT, seconds / 60L, seconds % 60L)
}
