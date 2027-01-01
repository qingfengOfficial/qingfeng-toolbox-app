@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.QfPopupDefaults

import java.util.Base64
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.toolbox.allinone.ui.theme.QfSlider

// java.util.Base64 (API 26+) keeps these codecs testable on the JVM; android.util.Base64
// throws "not mocked" in local unit tests.
private val BASE64_ENCODER = Base64.getUrlEncoder().withoutPadding()
private val BASE64_DECODER = Base64.getUrlDecoder()

/** One play line carried inside the vertical-drama route payload. */
internal data class ShortDramaLine(
    val name: String,
    val episodes: List<VideoCmsEpisode>,
)

/** All lines of a series plus the line the user opened, so vertical play can switch source. */
internal data class ShortDramaPlaylist(
    val lines: List<ShortDramaLine>,
    val activeLine: Int,
)

internal fun encodeShortDramaTitle(value: String): String =
    BASE64_ENCODER.encodeToString(value.toByteArray(Charsets.UTF_8))

/**
 * Vertical short-drama payload: a JSON array of `{"t": 集名, "u": 直链}` encoded with
 * URL-safe Base64. Only HTTP(S) links survive decoding; request headers and cookies are
 * never carried across the navigation route.
 */
internal fun encodeShortDramaPayload(episodes: List<VideoCmsEpisode>): String {
    val array = JSONArray()
    episodes.take(500).forEach { episode ->
        array.put(JSONObject().put("t", episode.title.take(80)).put("u", episode.url.take(2048)))
    }
    return BASE64_ENCODER.encodeToString(array.toString().toByteArray(Charsets.UTF_8))
}

/**
 * Multi-line payload: `{"v":2,"a":线路序号,"l":[{"n":线路名,"e":[{"t","u"}…]}…]}`.
 * Base64 keeps it inside one navigation argument; only HTTP(S) links decode.
 */
internal fun encodeShortDramaPlaylist(lines: List<VideoCmsLine>, activeLine: Int): String {
    val root = JSONObject().put("v", 2).put("a", activeLine.coerceAtLeast(0))
    val array = JSONArray()
    lines.take(6).forEach { line ->
        val episodes = JSONArray()
        line.episodes.take(500).forEach { episode ->
            episodes.put(JSONObject().put("t", episode.title.take(80)).put("u", episode.url.take(2048)))
        }
        array.put(JSONObject().put("n", line.name.take(24)).put("e", episodes))
    }
    root.put("l", array)
    return BASE64_ENCODER.encodeToString(root.toString().toByteArray(Charsets.UTF_8))
}

/** Accepts both the v1 array payload and the v2 object payload. */
internal fun decodeShortDramaPlaylist(payload: String): ShortDramaPlaylist {
    if (payload.isBlank()) return ShortDramaPlaylist(emptyList(), 0)
    val raw = runCatching { String(BASE64_DECODER.decode(payload), Charsets.UTF_8) }.getOrNull().orEmpty()
    if (raw.isBlank()) return ShortDramaPlaylist(emptyList(), 0)

    val legacy = decodeShortDramaEpisodes(payload)
    val objectRoot = runCatching { JSONObject(raw) }.getOrNull()
    if (objectRoot == null) {
        return if (legacy.isEmpty()) ShortDramaPlaylist(emptyList(), 0)
        else ShortDramaPlaylist(listOf(ShortDramaLine("线路 1", legacy)), 0)
    }

    val lines = runCatching {
        val array = objectRoot.optJSONArray("l") ?: JSONArray()
        buildList {
            for (lineIndex in 0 until minOf(array.length(), 6)) {
                val lineObject = array.optJSONObject(lineIndex) ?: continue
                val name = lineObject.optString("n").trim().take(24).ifBlank { "线路 ${size + 1}" }
                val episodes = parseShortDramaArray(lineObject.optJSONArray("e"))
                if (episodes.isNotEmpty()) add(ShortDramaLine(name, episodes))
            }
        }
    }.getOrDefault(emptyList())

    if (lines.isEmpty()) return ShortDramaPlaylist(emptyList(), 0)
    return ShortDramaPlaylist(lines, objectRoot.optInt("a", 0).coerceIn(0, lines.lastIndex))
}

private fun parseShortDramaArray(array: JSONArray?): List<VideoCmsEpisode> {
    if (array == null) return emptyList()
    return buildList {
        for (index in 0 until minOf(array.length(), 500)) {
            val item = array.optJSONObject(index) ?: continue
            val url = item.optString("u").trim()
            if (!isHttpUrl(url)) continue
            val title = item.optString("t").trim().take(80).ifBlank { "第${size + 1}集" }
            add(VideoCmsEpisode(index = size + 1, title = title, url = url.take(2048)))
        }
    }
}

internal fun decodeShortDramaEpisodes(payload: String): List<VideoCmsEpisode> {
    if (payload.isBlank()) return emptyList()
    val raw = runCatching { String(BASE64_DECODER.decode(payload), Charsets.UTF_8) }.getOrNull().orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching { parseShortDramaArray(JSONArray(raw)) }.getOrDefault(emptyList())
}

private fun formatDramaClock(milliseconds: Long): String {
    val safe = milliseconds.coerceAtLeast(0L)
    val totalSeconds = safe / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes >= 60) {
        "%d:%02d:%02d".format(minutes / 60, minutes % 60, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

@Composable
fun VideoShortDramaScreen(
    navController: NavController,
    payload: String,
    encodedTitle: String,
    startIndex: Int,
) {
    VideoThemeScope {
        VideoShortDramaScreenContent(navController, payload, encodedTitle, startIndex)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoShortDramaScreenContent(
    navController: NavController,
    payload: String,
    encodedTitle: String,
    startIndex: Int,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playlist = remember(payload) { decodeShortDramaPlaylist(payload) }
    var lineIndex by remember(payload) { mutableIntStateOf(playlist.activeLine) }
    var episodes by remember(payload) {
        mutableStateOf(playlist.lines.getOrNull(playlist.activeLine)?.episodes.orEmpty())
    }
    var reloadToken by remember { mutableIntStateOf(0) }
    val seriesTitle = remember(encodedTitle) {
        runCatching { String(BASE64_DECODER.decode(encodedTitle), Charsets.UTF_8) }
            .getOrDefault("")
            .ifBlank { "竖屏短剧" }
    }

    if (episodes.isEmpty()) {
        Column(
            Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("没有可播放的剧集直链", color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("请返回剧集详情重新选择线路。", color = Color(0xFFB9B9C3), fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            Surface(onClick = { navController.popBackStack() }, shape = RoundedCornerShape(12.dp), color = Color(0xFF2A2A35)) {
                Text("返回", color = Color.White, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
            }
        }
        return
    }

    val seriesEpisodeCount = remember(playlist) { playlist.lines.maxOfOrNull { it.episodes.size } ?: 0 }
    var reservation by remember(seriesTitle) { mutableStateOf(ShortDramaReservations.find(context, seriesTitle)) }
    var releasedReservations by remember { mutableStateOf(ShortDramaReservations.released(context)) }
    var showReleasedDialog by remember { mutableStateOf(false) }
    LaunchedEffect(seriesTitle, seriesEpisodeCount) {
        ShortDramaReservations.checkAndMarkReleased(context, seriesTitle, seriesEpisodeCount)
        reservation = ShortDramaReservations.find(context, seriesTitle)
        releasedReservations = ShortDramaReservations.released(context)
    }

    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, episodes.lastIndex.coerceAtLeast(0)),
        pageCount = { episodes.size },
    )
    val player = remember(context) { ExoPlayer.Builder(context).build() }
    var playing by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var currentIndex by remember { mutableIntStateOf(startIndex.coerceIn(0, episodes.lastIndex.coerceAtLeast(0))) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var fillMode by remember { mutableStateOf(true) }
    var showEpisodes by remember { mutableStateOf(false) }
    var resumeByUrl by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var resumeReady by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("qf_short_drama", android.content.Context.MODE_PRIVATE) }
    var holdSpeed by remember { mutableStateOf(false) }
    var seekHint by remember { mutableStateOf("") }
    var baseSpeed by remember { mutableFloatStateOf(prefs.getFloat("playback_speed", 1f).takeIf { it in 0.5f..2f } ?: 1f) }
    val currentIndexState = rememberUpdatedState(currentIndex)
    val episodesState = rememberUpdatedState(episodes)

    LaunchedEffect(Unit) {
        val recents = withContext(Dispatchers.IO) { VideoCenterStore.recent(context) }
        resumeByUrl = recents.associate { it.url to it.positionMs }
        resumeReady = true
    }

    fun persistProgress(url: String, title: String, position: Long, duration: Long) {
        if (url.isBlank()) return
        if (position > 0L) {
            resumeByUrl = resumeByUrl + (url to position)
        }
        if (position <= 0L) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                VideoCenterStore.updateProgress(
                    context,
                    VideoEntry(
                        id = "short-drama:$url",
                        title = title,
                        url = url,
                        sourceLabel = "竖屏短剧",
                        positionMs = position,
                        durationMs = duration,
                    ),
                )
            }
        }
    }

    fun switchToLine(target: Int) {
        val targetLine = playlist.lines.getOrNull(target) ?: return
        if (target == lineIndex || targetLine.episodes.isEmpty()) return
        // Keep the ordinal episode so switching source lands on the same episode number.
        episodes.getOrNull(currentIndex)?.let { previous ->
            persistProgress(previous.url, previous.title, player.currentPosition, player.duration.takeIf { it > 0L } ?: 0L)
        }
        val page = currentIndex.coerceIn(0, targetLine.episodes.lastIndex)
        lineIndex = target
        episodes = targetLine.episodes
        currentIndex = page
        reloadToken += 1
        scope.launch { pagerState.scrollToPage(page) }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    // 用 settledPage 而不是 currentPage：快速滑动途中结束播放时，
                    // currentPage 可能已经偏到下一集，会和手势抢滚动。
                    val next = pagerState.settledPage + 1
                    if (next <= episodes.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(next) }
                    }
                }
            }

            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                playing = isPlayingNow
            }

            override fun onPlayerError(playerError: PlaybackException) {
                buffering = false
                error = "第${pagerState.currentPage + 1}集播放失败：${playerError.errorCodeName}"
            }
        }
        player.addListener(listener)
        onDispose {
            val episode = episodesState.value.getOrNull(currentIndexState.value)
            if (episode != null && player.currentPosition > 0L) {
                // The composition scope is cancelled at the same time, so write the final
                // position synchronously; this is a single small SharedPreferences update.
                runCatching {
                    VideoCenterStore.updateProgress(
                        context,
                        VideoEntry(
                            id = "short-drama:${episode.url}",
                            title = episode.title,
                            url = episode.url,
                            sourceLabel = "竖屏短剧",
                            positionMs = player.currentPosition,
                            durationMs = player.duration.takeIf { it > 0L } ?: 0L,
                        ),
                    )
                }
            }
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(pagerState.settledPage, resumeReady, episodes, reloadToken) {
        if (!resumeReady) return@LaunchedEffect
        val index = pagerState.settledPage
        val episode = episodes.getOrNull(index) ?: return@LaunchedEffect
        val previous = episodes.getOrNull(currentIndex)
        if (previous != null && previous.url != episode.url) {
            persistProgress(previous.url, previous.title, player.currentPosition, player.duration.takeIf { it > 0 } ?: 0L)
        }
        currentIndex = index
        error = null
        buffering = true
        positionMs = 0L
        durationMs = 0L
        if (!isHttpUrl(episode.url)) {
            error = "第${index + 1}集直链无效，已停止播放"
            buffering = false
            return@LaunchedEffect
        }
        runCatching {
            val resume = resumeByUrl[episode.url] ?: 0L
            // Media3 applies the start position during prepare(), so a slow HLS handshake
            // cannot swallow the seek the way a bare seekTo() can.
            player.setMediaItem(MediaItem.fromUri(episode.url), resume.coerceAtLeast(0L))
            player.prepare()
            player.playWhenReady = true
            playing = true
        }.onFailure {
            error = it.message ?: "播放器初始化失败"
            buffering = false
        }
    }

    LaunchedEffect(player, holdSpeed, baseSpeed) {
        runCatching { player.setPlaybackSpeed(if (holdSpeed) 2f else baseSpeed) }
    }

    LaunchedEffect(seekHint) {
        if (seekHint.isNotBlank()) {
            delay(900)
            seekHint = ""
        }
    }

    LaunchedEffect(player, dragging) {
        while (true) {
            if (!dragging) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                durationMs = player.duration.takeIf { it > 0L } ?: 0L
            }
            delay(500)
        }
    }

    // 每 10 秒落一次进度：进程被系统杀掉时最多丢 10 秒，不用等用户切集或退出。
    LaunchedEffect(player, resumeReady) {
        while (true) {
            delay(10_000)
            if (!resumeReady || !player.isPlaying) continue
            val index = currentIndexState.value
            val episode = episodesState.value.getOrNull(index) ?: continue
            val position = player.currentPosition
            val duration = player.duration.takeIf { it > 0L } ?: 0L
            if (position > 0L) persistProgress(episode.url, episode.title, position, duration)
        }
    }

    LaunchedEffect(player) {
        while (true) {
            delay(5_000)
            if (player.isPlaying) {
                val episode = episodesState.value.getOrNull(currentIndexState.value) ?: continue
                val position = player.currentPosition
                val duration = player.duration.takeIf { it > 0L } ?: 0L
                if (position > 0L) {
                    resumeByUrl = resumeByUrl + (episode.url to position)
                    withContext(Dispatchers.IO) {
                        runCatching {
                            VideoCenterStore.updateProgress(
                                context,
                                VideoEntry(
                                    id = "short-drama:${episode.url}",
                                    title = episode.title,
                                    url = episode.url,
                                    sourceLabel = "竖屏短剧",
                                    positionMs = position,
                                    durationMs = duration,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    BackHandler { navController.popBackStack() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    keepScreenOn = true
                }
            },
            update = { view ->
                view.resizeMode = if (fillMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize(),
        )

        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
        ) { page ->
            val episode = episodes.getOrNull(page) ?: return@VerticalPager
            val lineLabel = playlist.lines.getOrNull(lineIndex)?.name ?: "线路"
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(page) {
                        detectTapGestures(
                            onTap = {
                                if (player.isPlaying) player.pause() else player.play()
                            },
                            onDoubleTap = { offset ->
                                // 双击左/右三分之一快退/快进 10 秒；中间双击不处理。
                                val width = size.width.coerceAtLeast(1)
                                val delta = when {
                                    offset.x < width / 3f -> -10_000L
                                    offset.x > width * 2 / 3f -> 10_000L
                                    else -> 0L
                                }
                                if (delta != 0L) {
                                    val duration = player.duration.takeIf { it > 0L }
                                    val target = (player.currentPosition + delta).let {
                                        if (duration != null) it.coerceIn(0L, duration) else it.coerceAtLeast(0L)
                                    }
                                    player.seekTo(target)
                                    seekHint = if (delta < 0) "快退 10 秒" else "快进 10 秒"
                                }
                            },
                            // Hold to play at 2x, release to fall back to the saved speed.
                            onLongPress = { holdSpeed = true },
                            onPress = {
                                tryAwaitRelease()
                                holdSpeed = false
                            },
                        )
                    },
            ) {
                // Poster backdrop only while the shared player is still preparing this episode.
                if (buffering && page == currentIndex) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center).size(34.dp),
                    )
                }
                if (seekHint.isNotBlank()) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = if (releasedReservations.isNotEmpty()) 142.dp else 64.dp),
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.62f),
                    ) {
                        Text(seekHint, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }

                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                            )
                        )
                        .padding(start = 18.dp, end = 18.dp, top = 42.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        seriesTitle,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        episode.title,
                        color = Color(0xFFE2E2EA),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "第 ${page + 1} / ${episodes.size} 集 · $lineLabel · 上滑切换 · 长按 2 倍速",
                        color = Color(0xFF9E9EAD),
                        fontSize = 11.sp,
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.Close, "关闭", tint = Color.White)
                }
            }
            Surface(
                onClick = {
                    ShortDramaReservations.toggle(
                        context = context,
                        title = seriesTitle,
                        sourceLabel = "竖屏短剧",
                        episodeCount = seriesEpisodeCount,
                    )
                    reservation = ShortDramaReservations.find(context, seriesTitle)
                    releasedReservations = ShortDramaReservations.released(context)
                },
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.45f),
            ) {
                Text(
                    if (reservation != null) "已预约" else "预约",
                    color = if (reservation != null) Color(0xFFFFB74D) else Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = {
                    baseSpeed = when {
                        baseSpeed < 1f -> 1f
                        baseSpeed < 1.5f -> 1.5f
                        baseSpeed < 2f -> 2f
                        else -> 0.75f
                    }
                    prefs.edit().putFloat("playback_speed", baseSpeed).apply()
                },
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.45f),
            ) {
                Text(
                    if (holdSpeed) "2x" else "${baseSpeed}x".replace(".0x", "x"),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                IconButton(onClick = { fillMode = !fillMode }) {
                    Icon(Icons.Default.ScreenRotation, "切换填充方式", tint = Color.White)
                }
            }
            Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                IconButton(onClick = { showEpisodes = true }) {
                    Icon(Icons.Default.PlaylistPlay, "选集", tint = Color.White)
                }
            }
        }

        if (releasedReservations.isNotEmpty()) {
            Column(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 58.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = { showReleasedDialog = true },
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, Color(0x80FFB74D)),
                ) {
                    Text(
                        text = shortDramaReleasesSummaryText(releasedReservations.size),
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                val currentReservation = reservation
                if (currentReservation != null && currentReservation.released) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xE6222836),
                        border = BorderStroke(1.dp, Color(0x66FFB74D)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = shortDramaReleaseCountText(currentReservation.latestEpisodeCount),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Surface(
                                onClick = {
                                    ShortDramaReservations.markSeen(context, seriesTitle)
                                    reservation = ShortDramaReservations.find(context, seriesTitle)
                                    releasedReservations = ShortDramaReservations.released(context)
                                },
                                shape = RoundedCornerShape(50),
                                color = Color(0x33FFB74D),
                            ) {
                                Text(
                                    SHORT_DRAMA_RELEASE_ACTION,
                                    color = Color(0xFFFFD180),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!playing && error == null && !buffering) {
            Surface(
                onClick = { player.play() },
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier.align(Alignment.Center).size(62.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PlayArrow, "播放", tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }
        }

        error?.let { message ->
            Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("无法播放", color = Color.White, fontWeight = FontWeight.Bold)
                Text(message, color = Color(0xFFD8D8DE), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = {
                            error = null
                            buffering = true
                            reloadToken += 1
                            runCatching {
                                player.prepare()
                                player.playWhenReady = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF2A2A35),
                    ) {
                        Text("重试", color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                    Surface(
                        onClick = { navController.popBackStack() },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF2A2A35),
                    ) {
                        Text("返回", color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .background(Color.Black.copy(alpha = 0.42f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            QfSlider(
                value = if (dragging) dragValue else progress,
                onValueChange = { value ->
                    dragging = true
                    dragValue = value
                },
                onValueChangeFinished = {
                    if (durationMs > 0L) player.seekTo((dragValue * durationMs).toLong())
                    dragging = false
                },
                modifier = Modifier.fillMaxWidth().height(26.dp),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatDramaClock(if (dragging) (dragValue * durationMs).toLong() else positionMs),
                    color = Color(0xFFD6D6E0),
                    fontSize = 11.sp,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        "播放/暂停",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(formatDramaClock(durationMs), color = Color(0xFFD6D6E0), fontSize = 11.sp)
            }
        }
    }

    if (showReleasedDialog) {
        VideoThemeScope {
        AlertDialog(
            onDismissRequest = { showReleasedDialog = false },
            title = { Text("预约短剧已上线") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    releasedReservations.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                item.title,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                shortDramaReleaseCountText(item.latestEpisodeCount),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ShortDramaReservations.markAllSeen(context)
                    reservation = ShortDramaReservations.find(context, seriesTitle)
                    releasedReservations = ShortDramaReservations.released(context)
                    showReleasedDialog = false
                }) { Text(SHORT_DRAMA_RELEASE_ACTION) }
            },
            dismissButton = {
                TextButton(onClick = { showReleasedDialog = false }) { Text("关闭") }
            },
        )
        }
    }

    if (showEpisodes) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        VideoThemeScope {
        ModalBottomSheet(
            shape = QfPopupDefaults.sheetShape,
            onDismissRequest = { showEpisodes = false },
            sheetState = sheetState,
            containerColor = Color(0xFF16161C),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(seriesTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "${playlist.lines.getOrNull(lineIndex)?.name ?: "线路"} · 共 ${episodes.size} 集 · 点击跳转",
                    color = Color(0xFF9E9EAD),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
                if (playlist.lines.size > 1) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("线路", color = Color(0xFF9E9EAD), fontSize = 11.sp)
                        playlist.lines.forEachIndexed { index, line ->
                            Surface(
                                onClick = {
                                    switchToLine(index)
                                    showEpisodes = false
                                },
                                shape = RoundedCornerShape(9.dp),
                                color = if (index == lineIndex) Color(0xFF3A3A4A) else Color(0xFF23232C),
                            ) {
                                Text(
                                    line.name.take(10),
                                    color = if (index == lineIndex) Color.White else Color(0xFFC9C9D4),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(episodes, key = { it.index }) { episode ->
                        val current = episode.index - 1 == currentIndex
                        Surface(
                            onClick = {
                                showEpisodes = false
                                scope.launch { pagerState.animateScrollToPage(episode.index - 1) }
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = if (current) Color(0xFF3A3A4A) else Color(0xFF23232C),
                        ) {
                            Box(Modifier.height(42.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    episode.title.take(8),
                                    color = if (current) Color.White else Color(0xFFC9C9D4),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val watched = resumeByUrl[episode.url] ?: 0L
                                if (watched > 0L && !current) {
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 4.dp)
                                            .size(width = 18.dp, height = 2.dp)
                                            .background(Color(0xFFFF8A80), RoundedCornerShape(1.dp))
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        }
    }
}
