@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.media.onlinecinema

import com.toolbox.allinone.ui.theme.QfDropdownMenu
import android.app.Activity
import android.media.AudioManager
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import android.net.Uri
import android.util.Base64
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem
import com.toolbox.allinone.ui.theme.QfSlider
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.toolbox.allinone.media.DlnaCastSheet
import com.toolbox.allinone.media.VideoCenterStore
import com.toolbox.allinone.media.VideoEntry
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Seconds before the end-of-episode card auto-advances to the next episode. */
private const val AUTO_NEXT_SECONDS = 5

private const val CINEMA_SEEK_STEP_MS = 10_000L

/** 手势反馈：快进/快退累计秒数，用于画面左右两侧的圆形 HUD。 */
private data class CinemaSeekFeedback(
    val forward: Boolean,
    val seconds: Int,
    val key: Int,
)

private enum class CinemaLevelKind { BRIGHTNESS, VOLUME }

/** 手势反馈：上下滑调节亮度/音量时的侧边竖条 HUD。 */
private data class CinemaLevelFeedback(
    val kind: CinemaLevelKind,
    val fraction: Float,
    val label: String,
    val key: Int,
)

/** Minimal cinema player for the built-in public-domain catalogue and user-supplied IPTV streams. */
@Composable
fun OnlineCinemaPlayerScreen(
    navController: NavController,
    encodedUrl: String,
    encodedTitle: String,
    live: Boolean,
    encodedSeries: String = "",
    encodedFilm: String = "",
    watchKind: String = "",
    resumeMs: Long = 0L,
) {
    // 播放器是黑底影院场景，固定使用深色影院配色，菜单/弹窗/按钮不再跟随全局浅色主题。
    CinemaThemeScope(dark = true) {
        OnlineCinemaPlayerScreenContent(
            navController = navController,
            encodedUrl = encodedUrl,
            encodedTitle = encodedTitle,
            live = live,
            encodedSeries = encodedSeries,
            encodedFilm = encodedFilm,
            watchKind = watchKind,
            resumeMs = resumeMs,
        )
    }
}

@Composable
private fun OnlineCinemaPlayerScreenContent(
    navController: NavController,
    encodedUrl: String,
    encodedTitle: String,
    live: Boolean,
    encodedSeries: String,
    encodedFilm: String,
    watchKind: String,
    resumeMs: Long,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val pipSupported = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
    val urlPayload = remember(encodedUrl) { String(Base64.decode(encodedUrl, flags), Charsets.UTF_8) }
    val initialUrls = remember(urlPayload) {
        val decoded = if (urlPayload.trimStart().startsWith("[")) {
            runCatching {
                val array = JSONArray(urlPayload)
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optString(index).trim()
                        if (OnlineCinemaRepository.isHttpUrl(item)) add(item.take(2048))
                    }
                }.distinct().take(OnlineCinemaRepository.MAX_CHANNEL_LINES)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        if (decoded.isNotEmpty()) decoded else listOf(urlPayload.trim()).filter(OnlineCinemaRepository::isHttpUrl)
    }
    val decodedTitle = remember(encodedTitle) { String(Base64.decode(encodedTitle, flags), Charsets.UTF_8) }
    val decodedFilm = remember(encodedFilm) {
        if (encodedFilm.isBlank()) "" else runCatching { String(Base64.decode(encodedFilm, flags), Charsets.UTF_8) }.getOrDefault("")
    }
    val initialSession = remember(encodedSeries) {
        if (encodedSeries.isBlank()) null else CinemaPlaybackSessionStore.get(encodedSeries)
    }
    var catalogLineIndex by rememberSaveable(encodedSeries) {
        mutableIntStateOf(initialSession?.activeLineIndex ?: 0)
    }
    var catalogEpisodeIndex by rememberSaveable(encodedSeries) {
        mutableIntStateOf(initialSession?.episodeIndex ?: 0)
    }
    var activeSession by remember(encodedSeries) {
        mutableStateOf(
            initialSession?.let { session ->
                val safeLine = catalogLineIndex.coerceIn(0, (session.lines.size - 1).coerceAtLeast(0))
                val episodeCount = session.lines.getOrNull(safeLine)?.episodes?.size ?: 1
                session.copy(
                    activeLineIndex = safeLine,
                    episodeIndex = catalogEpisodeIndex.coerceIn(0, (episodeCount - 1).coerceAtLeast(0)),
                )
            }
        )
    }
    var sourceSet by remember(encodedUrl, encodedSeries) {
        mutableStateOf(
            initialSession?.let { buildCinemaPlayerSource(it.lines, catalogLineIndex, catalogEpisodeIndex) }
                ?: CinemaPlayerSource(
                    urls = initialUrls,
                    lineLabels = initialUrls.indices.map { "线路 ${it + 1}" },
                    activeLineIndex = 0,
                    episodeIndex = 0,
                )
        )
    }
    var title by rememberSaveable(encodedTitle, encodedSeries) { mutableStateOf(decodedTitle) }
    var episodeDrawerOpen by rememberSaveable { mutableStateOf(false) }
    var endCardVisible by remember { mutableStateOf(false) }
    var endCountdown by remember { mutableIntStateOf(0) }
    val urls = sourceSet.urls
    val lineLabels = sourceSet.lineLabels
    val publicUrl = remember(initialUrls) { initialUrls.firstOrNull().orEmpty() }
    val exoPlayer = remember(context) { ExoPlayer.Builder(context).build() }
    val watchStore = remember(context) { CinemaWatchStore(context) }
    var activeWatchRecord by remember { mutableStateOf<CinemaWatchProgress?>(null) }
    LaunchedEffect(episodeDrawerOpen, activeSession?.filmIdentifier, activeSession?.activeEpisode?.url) {
        val identifier = activeSession?.filmIdentifier
        activeWatchRecord = if (episodeDrawerOpen && !identifier.isNullOrBlank()) {
            withContext(Dispatchers.IO) { runCatching { watchStore.find(identifier) }.getOrNull() }
        } else {
            null
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var buffering by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubPositionMs by remember { mutableStateOf<Long?>(null) }
    // 统一控制层：默认显示，播放中 3.5 秒无操作自动隐藏，单击画面重新呼出。
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsResetTick by remember { mutableIntStateOf(0) }
    var seekFeedback by remember { mutableStateOf<CinemaSeekFeedback?>(null) }
    var levelFeedback by remember { mutableStateOf<CinemaLevelFeedback?>(null) }
    var gestureHudSeq by remember { mutableIntStateOf(0) }
    var bufferedPercent by remember { mutableIntStateOf(0) }
    var retryKey by remember { mutableIntStateOf(0) }
    var sourceIndex by rememberSaveable { mutableIntStateOf(0) }
    // 线路自动切换/手动重试时把播放位置带过去，避免每次都从 0 重新开始。
    // 从片库/收藏“继续播放”进来时，会话里的上次进度在这里作为首帧续播位置。
    var pendingSeekMs by remember {
        val initialResume = maxOf(initialSession?.resumePositionMs ?: 0L, resumeMs)
        mutableIntStateOf(
            initialResume.takeIf { it > 0L }?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: -1
        )
    }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    val compactTopBar = LocalConfiguration.current.screenWidthDp < 420
    var moreMenuOpen by remember { mutableStateOf(false) }
    var showCast by remember { mutableStateOf(false) }
    var seekHint by remember { mutableStateOf("") }
    val speedPrefs = remember { context.getSharedPreferences("qf_cinema", android.content.Context.MODE_PRIVATE) }
    var speed by rememberSaveable { mutableFloatStateOf(speedPrefs.getFloat("speed", 1f).takeIf { it in 0.75f..2f } ?: 1f) }
    var holdSpeed by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    var sleepMinutes by rememberSaveable { mutableIntStateOf(0) }
    var sleepLeftSec by remember { mutableIntStateOf(0) }
    val url = urls.getOrElse(sourceIndex) { urls.firstOrNull().orEmpty() }
    val currentSourceLabel = cinemaFriendlyLineLabel(
        lineLabels.getOrElse(sourceIndex) { "线路 ${sourceIndex + 1}" },
        sourceIndex,
    )
    val hasEpisodePicker = activeSession?.canPick == true
    val overlayVisible = controlsVisible && !endCardVisible && !episodeDrawerOpen
    val currentSessionForControls = activeSession
    val canStepPreviousEpisode = currentSessionForControls != null && currentSessionForControls.episodeIndex > 0
    val canStepNextEpisode = currentSessionForControls?.let { session ->
        val count = session.activeLine?.episodes?.size ?: 0
        session.episodeIndex < count - 1
    } == true

    fun showControlsBriefly() {
        controlsVisible = true
        controlsResetTick += 1
    }

    fun toggleControls() {
        if (controlsVisible) {
            controlsVisible = false
        } else {
            showControlsBriefly()
        }
    }

    fun togglePlayPause() {
        showControlsBriefly()
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
            exoPlayer.play()
        }
    }

    fun seekBy(deltaMs: Long, showSideHud: Boolean = true) {
        if (live) return
        showControlsBriefly()
        val knownDuration = exoPlayer.duration.takeIf { it > 0L }
        val target = (exoPlayer.currentPosition + deltaMs).let {
            if (knownDuration != null) it.coerceIn(0L, knownDuration) else it.coerceAtLeast(0L)
        }
        exoPlayer.seekTo(target)
        currentPositionMs = target
        if (showSideHud) {
            val seconds = (abs(deltaMs) / 1000L).toInt().coerceAtLeast(1)
            seekFeedback = CinemaSeekFeedback(deltaMs > 0L, seconds, ++gestureHudSeq)
            levelFeedback = null
        }
    }

    // 把当前会话的线路/集数与进度写进持久化追剧记录；片库、收藏与详情据此显示“看到第N集”。
    fun saveWatchProgress(session: CinemaPlaybackSession?, positionMs: Long, durationMs: Long) {
        val current = session
        if (current == null) {
            // 公版影片没有剧集会话：用路由带来的影片标识写入单集观看记录（直播不记录进度）。
            if (live) return
            val identifier = decodedFilm.trim()
            if (identifier.isBlank() || !OnlineCinemaRepository.isHttpUrl(publicUrl)) return
            val kind = watchKind.trim().take(16).ifBlank { "archive" }
            runCatching {
                watchStore.save(
                    CinemaWatchProgress(
                        filmId = if (kind == "archive") "archive:$identifier" else identifier,
                        filmIdentifier = identifier,
                        title = title.ifBlank { decodedTitle }.ifBlank { "在线影视" }.take(180),
                        sourceKind = kind,
                        lineIndex = 0,
                        lineName = if (kind == "archive") "公版片源" else "线路 1",
                        episodeIndex = 0,
                        episodeNumber = 1,
                        episodeTitle = "正片",
                        episodeLabel = "正片",
                        episodeCount = 1,
                        episodeUrl = publicUrl,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        updatedAt = System.currentTimeMillis(),
                    )
                )
            }
            return
        }
        val line = current.activeLine ?: return
        val episode = current.activeEpisode ?: return
        val episodeCount = line.episodes.size
        val episodeLabel = cinemaEpisodeShortLabel(episode, current.episodeIndex, episodeCount)
        runCatching {
            watchStore.save(
                CinemaWatchProgress(
                    filmId = current.filmId,
                    filmIdentifier = current.filmIdentifier,
                    title = current.filmTitle,
                    sourceKind = "cms",
                    lineIndex = current.activeLineIndex,
                    lineName = line.name,
                    episodeIndex = current.episodeIndex,
                    episodeNumber = episode.index,
                    episodeTitle = episode.title,
                    episodeLabel = episodeLabel,
                    episodeCount = episodeCount,
                    episodeUrl = episode.url,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    // 在详情页传来的线路/剧集目录中切换集数或换线：默认保留当前进度，切集从头开始。
    fun applyEpisodeSelection(targetLineIndex: Int, targetEpisodeIndex: Int, keepPosition: Boolean) {
        val current = activeSession ?: return
        val line = current.lines.getOrNull(targetLineIndex) ?: return
        if (line.episodes.isEmpty()) return
        val updated = current.copy(
            activeLineIndex = targetLineIndex,
            episodeIndex = targetEpisodeIndex.coerceIn(0, line.episodes.lastIndex),
        )
        val nextSource = updated.sourceFor() ?: return
        endCardVisible = false
        endCountdown = 0
        val keepPositionMs = if (keepPosition && !live && exoPlayer.currentPosition > 0) exoPlayer.currentPosition else 0L
        val keepDurationMs = if (keepPosition) exoPlayer.duration.takeIf { it > 0L } ?: 0L else 0L
        pendingSeekMs = if (keepPositionMs > 0L) keepPositionMs.toInt() else -1
        activeSession = updated
        sourceSet = nextSource
        catalogLineIndex = updated.activeLineIndex
        catalogEpisodeIndex = updated.episodeIndex
        sourceIndex = 0
        title = cinemaPlayerTitleFor(
            filmTitle = updated.filmTitle,
            episode = updated.activeEpisode,
            position = updated.episodeIndex,
            episodeCount = line.episodes.size,
        )
        retryKey += 1
        saveWatchProgress(
            updated,
            if (keepPosition) keepPositionMs else 0L,
            if (keepPosition) keepDurationMs else 0L,
        )
        val lineName = line.name.ifBlank { "线路 ${updated.activeLineIndex + 1}" }
        seekHint = if (keepPosition) "已切换 $lineName" else {
            val label = updated.activeEpisode?.let { cinemaEpisodeShortLabel(it, updated.episodeIndex, line.episodes.size) }.orEmpty()
            "正在播放 $label"
        }
    }

    fun stepEpisode(delta: Int) {
        val current = activeSession ?: return
        val line = current.activeLine ?: return
        val target = current.episodeIndex + delta
        if (target !in line.episodes.indices) return
        showControlsBriefly()
        applyEpisodeSelection(current.activeLineIndex, target, keepPosition = false)
    }

    fun hasNextEpisode(session: CinemaPlaybackSession? = activeSession): Boolean {
        val current = session ?: return false
        val line = current.activeLine ?: return false
        return current.episodeIndex < line.episodes.lastIndex
    }

    fun beginEndCard() {
        if (live) return
        val current = activeSession
        if (current == null) {
            val durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L
            val positionMs = durationMs.takeIf { it > 0L } ?: exoPlayer.currentPosition
            saveWatchProgress(null, positionMs, durationMs)
            return
        }
        endCardVisible = true
        endCountdown = if (hasNextEpisode(current)) AUTO_NEXT_SECONDS else 0
        val durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L
        val positionMs = exoPlayer.currentPosition.takeIf { it > 0L } ?: durationMs
        saveWatchProgress(current, positionMs, durationMs)
    }

    fun cancelAutoNext() {
        endCardVisible = false
        endCountdown = 0
        seekHint = "已取消自动连播"
    }

    fun playNextEpisode() {
        val current = activeSession ?: return
        if (!hasNextEpisode(current)) return
        applyEpisodeSelection(current.activeLineIndex, current.episodeIndex + 1, keepPosition = false)
    }

    fun replayCurrentEpisode() {
        endCardVisible = false
        endCountdown = 0
        runCatching {
            exoPlayer.seekTo(0L)
            exoPlayer.play()
        }
        saveWatchProgress(activeSession, 0L, exoPlayer.duration.takeIf { it > 0L } ?: 0L)
        seekHint = "重播本集"
    }
    val originalOrientation = remember {
        (context as? Activity)?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    fun applyFullscreen(enabled: Boolean) {
        val activity = context as? Activity ?: return
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (enabled) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            // 全屏时切横屏，让 16:9 画面铺满；退出恢复进入前的方向。
            runCatching { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE }
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            runCatching { activity.requestedOrientation = originalOrientation }
        }
    }

    // 恢复（进程重建/深色模式切换）时把系统栏状态与 fullscreen 对齐。
    LaunchedEffect(fullscreen) { applyFullscreen(fullscreen) }
    LaunchedEffect(exoPlayer, speed, holdSpeed) {
        runCatching { exoPlayer.setPlaybackSpeed(if (holdSpeed) 2f else speed) }
    }
    // 片尾倒计时：每秒减一，归零时自动切到当前线路的下一集；取消/切集/手动操作会清空状态并取消计时。
    LaunchedEffect(endCardVisible, endCountdown, activeSession?.activeLineIndex, activeSession?.episodeIndex) {
        if (!endCardVisible || endCountdown <= 0) return@LaunchedEffect
        delay(1_000)
        if (!endCardVisible) return@LaunchedEffect
        endCountdown -= 1
        if (endCountdown <= 0) {
            if (hasNextEpisode()) playNextEpisode() else endCountdown = 0
        }
    }

    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val originalBrightness = remember { (context as? Activity)?.window?.attributes?.screenBrightness ?: -1f }

    fun adjustBrightness(up: Boolean) {
        val window = (context as? Activity)?.window ?: return
        val attrs = window.attributes
        val current = attrs.screenBrightness.takeIf { it in 0f..1f } ?: 0.5f
        val next = (current + if (up) 0.1f else -0.1f).coerceIn(0.05f, 1f)
        attrs.screenBrightness = next
        window.attributes = attrs
        levelFeedback = CinemaLevelFeedback(
            kind = CinemaLevelKind.BRIGHTNESS,
            fraction = next,
            label = "${(next * 100).roundToInt()}%",
            key = ++gestureHudSeq,
        )
        seekFeedback = null
    }

    fun adjustVolume(up: Boolean) {
        val audio = audioManager ?: return
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            0,
        )
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        levelFeedback = CinemaLevelFeedback(
            kind = CinemaLevelKind.VOLUME,
            fraction = current / max.toFloat(),
            label = "$current/$max",
            key = ++gestureHudSeq,
        )
        seekFeedback = null
    }

    fun cyclePlaybackSpeed() {
        val next = when (speed) {
            1f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2f
            else -> 1f
        }
        speed = next
        speedPrefs.edit().putFloat("speed", next).apply()
        seekHint = "倍速 ${cinemaSpeedLabel(next)}"
    }

    fun enterPip() {
        runCatching {
            (context as? Activity)?.enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            )
        }
    }

    // 睡眠定时：按关机时间计时，到点暂停播放；直播同样适用。
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes <= 0) {
            sleepLeftSec = 0
            return@LaunchedEffect
        }
        var left = sleepMinutes * 60
        sleepLeftSec = left
        while (left > 0) {
            delay(1_000)
            left--
            sleepLeftSec = left
        }
        if (sleepMinutes > 0) {
            runCatching { exoPlayer.pause() }
            seekHint = "定时关闭：已暂停"
            sleepMinutes = 0
        }
    }

    // 线路切换会更新 url/title，但 release 的 DisposableEffect 只挂载一次，
    // 这里用 rememberUpdatedState 保证退出时写入的是当前那一条。
    val latestUrl by rememberUpdatedState(url)
    val latestTitle by rememberUpdatedState(title)
    val latestLive by rememberUpdatedState(live)
    val latestSession by rememberUpdatedState(activeSession)

    // 每 15 秒落一次点播进度：进程被杀时最多丢 15 秒，不用等退出。
    LaunchedEffect(exoPlayer, latestUrl, latestLive) {
        while (true) {
            delay(15_000)
            if (latestLive || !exoPlayer.isPlaying || exoPlayer.currentPosition <= 0L) continue
            val position = exoPlayer.currentPosition
            val duration = exoPlayer.duration.takeIf { it > 0L } ?: 0L
            val currentUrl = latestUrl
            val currentTitle = latestTitle.ifBlank { "在线影视" }
            val currentSession = latestSession
            withContext(Dispatchers.IO) {
                runCatching {
                    VideoCenterStore.updateProgress(
                        context,
                        VideoEntry(
                            id = "cinema:$currentUrl",
                            title = currentTitle,
                            url = currentUrl,
                            sourceLabel = "在线影视",
                            positionMs = position,
                            durationMs = duration,
                        ),
                    )
                }
                saveWatchProgress(currentSession, position, duration)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val window = (context as? Activity)?.window
            window?.let {
                WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars())
                // 退出播放器把亮度改回原值（-1 表示跟随系统），避免影响其他页面。
                val attrs = it.attributes
                attrs.screenBrightness = originalBrightness
                it.attributes = attrs
                runCatching { (context as? Activity)?.requestedOrientation = originalOrientation }
            }
            // 点播退出时把进度写进最近记录，下次从详情页进来可以续播；直播没有意义，跳过。
            if (!latestLive && exoPlayer.currentPosition > 0L) {
                val durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L
                runCatching {
                    VideoCenterStore.updateProgress(
                        context,
                        VideoEntry(
                            id = "cinema:$latestUrl",
                            title = latestTitle.ifBlank { "在线影视" },
                            url = latestUrl,
                            sourceLabel = "在线影视",
                            positionMs = exoPlayer.currentPosition,
                            durationMs = durationMs,
                        ),
                    )
                }
                saveWatchProgress(latestSession, exoPlayer.currentPosition, durationMs)
            }
            exoPlayer.release()
        }
    }

    LaunchedEffect(url, retryKey) {
        error = null
        buffering = true
        bufferedPercent = 0
        scrubPositionMs = null
        currentPositionMs = 0L
        durationMs = 0L
        seekFeedback = null
        levelFeedback = null
        showControlsBriefly()
        runCatching {
            // 续播优先级：本次换线带过来的位置 > 最近记录里的上次进度。
            // 看到 95% 以上视为看完，下次从 0 开始，避免一进来就卡在片尾。
            val saved = if (!live) withContext(Dispatchers.IO) {
                runCatching { VideoCenterStore.recent(context).firstOrNull { it.url == url } }.getOrNull()
            } else null
            val resumeMs = when {
                pendingSeekMs > 0 -> pendingSeekMs.toLong()
                saved != null && saved.positionMs > 0L &&
                    (saved.durationMs <= 0L || saved.positionMs < saved.durationMs * 95 / 100) -> saved.positionMs
                else -> 0L
            }
            pendingSeekMs = -1
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(url)), resumeMs)
            exoPlayer.prepare()
            // 切线路/重试后重新套用倍速，不同媒体项不保证沿用播放参数。
            runCatching { exoPlayer.setPlaybackSpeed(speed) }
            exoPlayer.playWhenReady = true
        }.onFailure {
            error = it.message ?: "播放器初始化失败"
            buffering = false
        }
    }

    // 退到后台就暂停，回来再续播；否则锁屏/切应用时播放器仍在后台耗电。
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeOnStart by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    resumeOnStart = exoPlayer.isPlaying
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_START -> if (resumeOnStart) {
                    resumeOnStart = false
                    exoPlayer.play()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(exoPlayer, sourceSet) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    error = null
                    exoPlayer.duration.takeIf { it > 0L }?.let { durationMs = it }
                }
                if (playbackState == Player.STATE_ENDED) beginEndCard()
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(playerError: PlaybackException) {
                buffering = false
                if (sourceIndex < urls.lastIndex) {
                    if (!live && exoPlayer.currentPosition > 0) pendingSeekMs = exoPlayer.currentPosition.toInt()
                    val failedLabel = lineLabels.getOrElse(sourceIndex) { "线路 ${sourceIndex + 1}" }
                    error = "$failedLabel 不可用，正在切换下一条…"
                    sourceIndex += 1
                } else {
                    error = "播放失败：${playerError.errorCodeName}。已尝试 ${urls.size.coerceAtLeast(1)} 条线路，请检查直播源是否仍然有效。"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // 自定义进度条与时间显示：400ms 采样一次，拖动滑块时不被播放器位置覆盖。
    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(400)
            val duration = exoPlayer.duration
            if (duration > 0L) durationMs = duration
            if (scrubPositionMs == null) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedPercent = exoPlayer.bufferedPercentage.coerceIn(0, 100)
            isPlaying = exoPlayer.isPlaying
        }
    }

    // 控制层自动隐藏：仅在播放中且没有菜单/弹窗/拖动时计时；暂停与缓冲时保持可见。
    LaunchedEffect(
        controlsVisible,
        controlsResetTick,
        isPlaying,
        buffering,
        error,
        endCardVisible,
        episodeDrawerOpen,
        moreMenuOpen,
        sleepMenu,
        showCast,
        holdSpeed,
        scrubPositionMs != null,
    ) {
        if (!controlsVisible) return@LaunchedEffect
        if (!isPlaying || holdSpeed || scrubPositionMs != null || buffering || error != null ||
            endCardVisible || episodeDrawerOpen || moreMenuOpen || sleepMenu || showCast
        ) return@LaunchedEffect
        delay(3_500)
        controlsVisible = false
    }

    BackHandler {
        when {
            episodeDrawerOpen -> episodeDrawerOpen = false
            endCardVisible -> {
                endCardVisible = false
                endCountdown = 0
            }
            fullscreen -> {
                fullscreen = false
                applyFullscreen(false)
            }
            else -> navController.popBackStack()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                val playerView = PlayerView(ctx)
                // 双击左/右三分之一快退/快进 10 秒，长按 2x，上下滑调亮度/音量，单击显示或隐藏控制层。
                val detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
                    private var scrollAccum = 0f

                    override fun onDown(event: MotionEvent): Boolean {
                        scrollAccum = 0f
                        return true
                    }

                    override fun onScroll(
                        e1: MotionEvent?,
                        e2: MotionEvent,
                        distanceX: Float,
                        distanceY: Float,
                    ): Boolean {
                        if (live) return false
                        if (abs(distanceY) < abs(distanceX)) return false
                        scrollAccum += distanceY
                        val threshold = playerView.height.coerceAtLeast(1) / 7f
                        if (abs(scrollAccum) < threshold) return true
                        val up = scrollAccum < 0
                        scrollAccum = 0f
                        val startX = e1?.x ?: e2.x
                        if (startX < playerView.width / 2f) adjustBrightness(up) else adjustVolume(up)
                        return true
                    }

                    override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                        toggleControls()
                        return true
                    }

                    override fun onLongPress(event: MotionEvent) {
                        if (live) return
                        controlsVisible = true
                        seekFeedback = null
                        levelFeedback = null
                        holdSpeed = true
                        seekHint = "2x 加速中，松手恢复 ${cinemaSpeedLabel(speed)}"
                    }

                    override fun onDoubleTap(event: MotionEvent): Boolean {
                        if (live) return false
                        val width = playerView.width.coerceAtLeast(1)
                        val forward = when {
                            event.x < width / 3f -> false
                            event.x > width * 2 / 3f -> true
                            else -> return false
                        }
                        // 连续双击同一侧时累加提示秒数（10 → 20 → 30…），实际每次仍快进/快退 10 秒。
                        val previous = seekFeedback
                        val seconds = if (previous != null && previous.forward == forward) {
                            (previous.seconds + 10).coerceAtMost(60)
                        } else {
                            10
                        }
                        val delta = if (forward) CINEMA_SEEK_STEP_MS else -CINEMA_SEEK_STEP_MS
                        val duration = exoPlayer.duration.takeIf { it > 0L }
                        val target = (exoPlayer.currentPosition + delta).let {
                            if (duration != null) it.coerceIn(0L, duration) else it.coerceAtLeast(0L)
                        }
                        exoPlayer.seekTo(target)
                        currentPositionMs = target
                        // 只显示侧边快进/快退 HUD，不打断沉浸式播放的自动隐藏节奏。
                        seekFeedback = CinemaSeekFeedback(forward, seconds, ++gestureHudSeq)
                        levelFeedback = null
                        return true
                    }
                })
                playerView.apply {
                    player = exoPlayer
                    // 关闭 ExoPlayer 原生控制层，统一由 Compose 自绘控制层接管，
                    // 避免原生暂停/进度条与自定义缓冲提示、选集/线路胶囊重叠成两套控件。
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    keepScreenOn = true
                    setOnTouchListener { _, event ->
                        if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
                            if (holdSpeed) {
                                holdSpeed = false
                                seekHint = "已恢复 ${speed}x"
                            }
                        }
                        detector.onTouchEvent(event)
                        true
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // 统一自绘控制层：顶部/底部/中央控制随 controlsVisible 一起淡入淡出，
        // 单击画面切换；播放中 3.5 秒自动隐藏，暂停、缓冲或打开菜单时保持可见。
        // 统一顶栏：返回 + 标题/副标题 + 单一玻璃工具轨（倍速 / 定时 / 更多 / 全屏）。
        AnimatedVisibility(
            visible = overlayVisible,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 },
        ) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Black.copy(alpha = 0.32f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .systemBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        onClick = {
                            if (fullscreen) {
                                fullscreen = false
                                applyFullscreen(false)
                            } else {
                                navController.popBackStack()
                            }
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = "返回",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            title.ifBlank { "在线影视" },
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (compactTopBar) 15.sp else 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (live) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                CinemaOnAirPulse(color = Color(0xFFFF8A80))
                                Text(
                                    if (urls.size > 1) "LIVE · IPTV · ${sourceIndex + 1}/${urls.size} 线路" else "LIVE · IPTV",
                                    color = Color(0xFFFF8A80),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            val sourceSummary = when {
                                urls.size > 1 -> "$currentSourceLabel · ${sourceIndex + 1}/${urls.size} 线路"
                                activeSession != null -> currentSourceLabel
                                else -> "公版片源 · "
                            }
                            // 副标题不再重复显示倍速（右上工具轨与更多菜单里已有倍速入口）。
                            Text(
                                "点播 · $sourceSummary".trimEnd().trimEnd('·').trimEnd(),
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.46f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!live) {
                                CinemaToolbarAction(
                                    onClick = {
                                        cyclePlaybackSpeed()
                                        showControlsBriefly()
                                    },
                                    contentDescription = "切换播放倍速",
                                ) {
                                    Text(
                                        cinemaSpeedLabel(if (holdSpeed) 2f else speed),
                                        color = if (holdSpeed) Color(0xFF6EA8FF) else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                CinemaToolbarDivider()
                            }
                            Box {
                                CinemaToolbarAction(
                                    onClick = {
                                        sleepMenu = true
                                        showControlsBriefly()
                                    },
                                    contentDescription = if (sleepLeftSec > 0) "睡眠定时，剩余 ${(sleepLeftSec + 59) / 60} 分钟" else "睡眠定时",
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Timer,
                                            contentDescription = null,
                                            tint = if (sleepLeftSec > 0) Color(0xFF6EA8FF) else Color.White,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        if (sleepLeftSec > 0) {
                                            Text(
                                                "${(sleepLeftSec + 59) / 60}m",
                                                color = Color(0xFF6EA8FF),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                                QfDropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                                    listOf(0 to "关闭定时", 15 to "15 分钟", 30 to "30 分钟", 60 to "60 分钟").forEach { (minutes, label) ->
                                        QfDropdownMenuItem(
                                            text = { Text(label) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                            },
                                            trailingIcon = {
                                                if (sleepMinutes == minutes) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = Color(0xFF6EA8FF),
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            },
                                            onClick = {
                                                sleepMenu = false
                                                sleepMinutes = minutes
                                                sleepLeftSec = minutes * 60
                                                seekHint = if (minutes == 0) "已关闭定时" else "定时关闭：${minutes} 分钟"
                                                showControlsBriefly()
                                            },
                                        )
                                    }
                                }
                            }
                            CinemaToolbarDivider()
                            Box {
                                CinemaToolbarAction(
                                    onClick = {
                                        showControlsBriefly()
                                        moreMenuOpen = true
                                    },
                                    contentDescription = "更多播放选项",
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                QfDropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                                    if (!live) {
                                        QfDropdownMenuItem(
                                            text = { Text("切换倍速 · 当前 ${cinemaSpeedLabel(if (holdSpeed) 2f else speed)}") },
                                            leadingIcon = {
                                                Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                                            },
                                            onClick = {
                                                moreMenuOpen = false
                                                cyclePlaybackSpeed()
                                                showControlsBriefly()
                                            },
                                        )
                                    }
                                    if (!live && url.isNotBlank()) {
                                        QfDropdownMenuItem(
                                            text = { Text("投屏到电视") },
                                            leadingIcon = {
                                                Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                                            },
                                            onClick = {
                                                moreMenuOpen = false
                                                showCast = true
                                                showControlsBriefly()
                                            },
                                        )
                                    }
                                    if (pipSupported) {
                                        QfDropdownMenuItem(
                                            text = { Text("画中画播放") },
                                            leadingIcon = {
                                                Icon(Icons.Default.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            },
                                            onClick = {
                                                moreMenuOpen = false
                                                enterPip()
                                            },
                                        )
                                    }
                                    if (!live) {
                                        QfDropdownMenuItem(
                                            text = { Text("重新加载当前线路") },
                                            leadingIcon = {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            },
                                            onClick = {
                                                moreMenuOpen = false
                                                if (exoPlayer.currentPosition > 0L) {
                                                    pendingSeekMs = exoPlayer.currentPosition.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                                                }
                                                retryKey += 1
                                                showControlsBriefly()
                                            },
                                        )
                                    }
                                }
                            }
                            CinemaToolbarDivider()
                            CinemaToolbarAction(
                                onClick = {
                                    fullscreen = !fullscreen
                                    applyFullscreen(fullscreen)
                                    showControlsBriefly()
                                },
                                contentDescription = if (fullscreen) "退出全屏" else "全屏",
                            ) {
                                Icon(
                                    if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        LaunchedEffect(seekHint) {
            if (seekHint.isNotBlank()) {
                delay(900)
                seekHint = ""
            }
        }
        LaunchedEffect(seekFeedback?.key) {
            val key = seekFeedback?.key ?: return@LaunchedEffect
            delay(900)
            if (seekFeedback?.key == key) seekFeedback = null
        }
        LaunchedEffect(levelFeedback?.key) {
            val key = levelFeedback?.key ?: return@LaunchedEffect
            delay(1_100)
            if (levelFeedback?.key == key) levelFeedback = null
        }

        if (seekHint.isNotBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(top = 58.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xCC0B1220),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            ) {
                Text(
                    seekHint,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // 中央播放控制：玻璃胶囊承载「上一集 / 快退 / 播放暂停 / 快进 / 下一集」，缓冲时让位给独立提示。
        AnimatedVisibility(
            visible = overlayVisible && !buffering && error == null && !endCardVisible && !episodeDrawerOpen,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140)),
        ) {
            if (live) {
                Surface(
                    onClick = { togglePlayPause() },
                    shape = CircleShape,
                    color = Color(0xFF6EA8FF),
                    shadowElevation = 10.dp,
                    modifier = Modifier.size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = Color(0xFF07111F),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x990B1220),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    shadowElevation = 12.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (canStepPreviousEpisode) {
                            CinemaTransportButton(
                                icon = Icons.Default.SkipPrevious,
                                contentDescription = "上一集",
                                onClick = { stepEpisode(-1) },
                            )
                        }
                        CinemaTransportButton(
                            icon = Icons.Default.Replay10,
                            contentDescription = "快退 10 秒",
                            onClick = { seekBy(-CINEMA_SEEK_STEP_MS, showSideHud = false) },
                        )
                        Surface(
                            onClick = { togglePlayPause() },
                            shape = CircleShape,
                            color = Color(0xFF6EA8FF),
                            modifier = Modifier.size(58.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "暂停" else "播放",
                                    tint = Color(0xFF07111F),
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        CinemaTransportButton(
                            icon = Icons.Default.Forward10,
                            contentDescription = "快进 10 秒",
                            onClick = { seekBy(CINEMA_SEEK_STEP_MS, showSideHud = false) },
                        )
                        if (canStepNextEpisode) {
                            CinemaTransportButton(
                                icon = Icons.Default.SkipNext,
                                contentDescription = "下一集",
                                onClick = { stepEpisode(1) },
                            )
                        }
                    }
                }
            }
        }

        if (buffering && error == null && !endCardVisible) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xB30B1220),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFF6EA8FF),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        when {
                            live -> "正在连接直播源…"
                            bufferedPercent in 1..99 -> "正在缓冲 ${bufferedPercent}%"
                            else -> "正在缓冲…"
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // 双击快进/快退的侧边圆形 HUD：不呼出整套控件，只在触摸侧给出方向与累计秒数。
        val seekHud = seekFeedback
        AnimatedVisibility(
            visible = seekHud != null,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            enter = fadeIn(tween(120)) + scaleIn(tween(160), initialScale = 0.88f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.9f),
        ) {
            if (seekHud != null) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 46.dp)) {
                    Surface(
                        modifier = Modifier.align(if (seekHud.forward) Alignment.CenterEnd else Alignment.CenterStart),
                        shape = CircleShape,
                        color = Color(0x990B1220),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Column(
                            modifier = Modifier.size(84.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = when {
                                    seekHud.seconds > 10 && seekHud.forward -> Icons.Default.FastForward
                                    seekHud.seconds > 10 -> Icons.Default.FastRewind
                                    seekHud.forward -> Icons.Default.Forward10
                                    else -> Icons.Default.Replay10
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (seekHud.forward) "+${seekHud.seconds} 秒" else "-${seekHud.seconds} 秒",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // 上下滑亮度/音量：左侧亮度、右侧音量，竖向进度条替代原来的文字提示。
        val levelHud = levelFeedback
        AnimatedVisibility(
            visible = levelHud != null,
            modifier = Modifier
                .align(if (levelHud?.kind == CinemaLevelKind.VOLUME) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 28.dp),
            enter = fadeIn(tween(120)) + scaleIn(tween(160), initialScale = 0.9f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.92f),
        ) {
            if (levelHud != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xB30B1220),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                ) {
                    Column(
                        modifier = Modifier.width(56.dp).padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (levelHud.kind == CinemaLevelKind.BRIGHTNESS) Icons.Default.BrightnessMedium else Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(72.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(levelHud.fraction.coerceIn(0.04f, 1f))
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF6EA8FF)),
                            )
                        }
                        Text(
                            levelHud.label,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // 底部悬浮控制坞：进度条/直播状态 + 选集与线路共用一块圆角玻璃面板，窄屏与横屏都留出边距。
        if (!live || urls.size > 1 || hasEpisodePicker) {
            AnimatedVisibility(
                visible = overlayVisible,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 4 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 4 },
            ) {
                Box(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(86.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.28f),
                                        Color.Black.copy(alpha = 0.66f),
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Surface(
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xCC0B1220),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            shadowElevation = 12.dp,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (live) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        CinemaOnAirPulse(color = Color(0xFFFF8A80))
                                        Text("直播中", color = Color(0xFFFF8A80), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.weight(1f))
                                        if (urls.size > 1) {
                                            Text(
                                                "$currentSourceLabel · ${sourceIndex + 1}/${urls.size} 线路",
                                                color = Color.White.copy(alpha = 0.62f),
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                } else if (durationMs > 0L) {
                                    val displayedPosition = (scrubPositionMs ?: currentPositionMs).coerceIn(0L, durationMs)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            formatCinemaPlayerTime(displayedPosition),
                                            color = Color.White.copy(alpha = 0.94f),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            modifier = Modifier.width(44.dp),
                                        )
                                        QfSlider(
                                            value = displayedPosition.toFloat(),
                                            onValueChange = { value ->
                                                if (!live) scrubPositionMs = value.toLong()
                                            },
                                            modifier = Modifier.weight(1f).height(32.dp),
                                            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                                            onValueChangeFinished = {
                                                val target = scrubPositionMs
                                                scrubPositionMs = null
                                                if (target != null) {
                                                    exoPlayer.seekTo(target)
                                                    currentPositionMs = target
                                                    seekHint = "已定位到 ${formatCinemaPlayerTime(target)}"
                                                    showControlsBriefly()
                                                }
                                            },
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color(0xFF6EA8FF),
                                                inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                                                activeTickColor = Color.Transparent,
                                                inactiveTickColor = Color.Transparent,
                                            ),
                                            useCallerColors = true,
                                        )
                                        Text(
                                            formatCinemaPlayerTime(durationMs),
                                            color = Color.White.copy(alpha = 0.56f),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            modifier = Modifier.width(44.dp),
                                        )
                                    }
                                } else {
                                    LinearProgressIndicator(
                                        progress = { (bufferedPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(2.dp),
                                        color = Color(0xFF6EA8FF).copy(alpha = 0.8f),
                                        trackColor = Color.White.copy(alpha = 0.12f),
                                        gapSize = (-1).dp,
                                        drawStopIndicator = {},
                                    )
                                }
                                if (urls.size > 1 || hasEpisodePicker) {
                                    val episodeCount = activeSession?.activeLine?.episodes?.size ?: 0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (hasEpisodePicker) {
                                            val currentEpisodeLabel = activeSession?.let { session ->
                                                val line = session.activeLine ?: return@let null
                                                val episode = session.activeEpisode ?: return@let null
                                                cinemaEpisodeShortLabel(episode, session.episodeIndex, line.episodes.size)
                                            }.orEmpty()
                                            Surface(
                                                onClick = {
                                                    showControlsBriefly()
                                                    endCardVisible = false
                                                    endCountdown = 0
                                                    episodeDrawerOpen = true
                                                },
                                                shape = RoundedCornerShape(50),
                                                color = Color(0xFF6EA8FF).copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, Color(0xFF6EA8FF).copy(alpha = 0.34f)),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.PlaylistPlay,
                                                        contentDescription = null,
                                                        tint = Color(0xFF6EA8FF),
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Text(
                                                        if (currentEpisodeLabel.isNotBlank()) "选集 · $currentEpisodeLabel" else "选集",
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                        if (urls.size > 1) {
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                urls.indices.forEach { index ->
                                                    val active = index == sourceIndex
                                                    val accent = if (live) Color(0xFFFF8A80) else Color(0xFF6EA8FF)
                                                    val rawLineLabel = lineLabels.getOrElse(index) { "线路 ${index + 1}" }
                                                    val displayLineLabel = cinemaFriendlyLineLabel(rawLineLabel, index)
                                                    Surface(
                                                        onClick = {
                                                            showControlsBriefly()
                                                            // 当前线路正在正常播放时不重复加载；失败状态点同一线路等于重试。
                                                            if (!active || error != null) {
                                                                if (!live && exoPlayer.currentPosition > 0) pendingSeekMs = exoPlayer.currentPosition.toInt()
                                                                sourceIndex = index
                                                                retryKey += 1
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(50),
                                                        color = if (active) accent else Color.White.copy(alpha = 0.07f),
                                                        border = if (active) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                                    ) {
                                                        Text(
                                                            displayLineLabel,
                                                            color = if (active) Color(0xFF07111F) else Color.White.copy(alpha = 0.9f),
                                                            fontSize = 12.sp,
                                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        } else if (hasEpisodePicker && episodeCount > 0) {
                                            Spacer(Modifier.weight(1f))
                                            Text(
                                                "本线路共 $episodeCount 集",
                                                color = Color.White.copy(alpha = 0.5f),
                                                fontSize = 11.sp,
                                                maxLines = 1,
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

        if (showCast) {
            DlnaCastSheet(
                videoUrl = url,
                title = title.ifBlank { "在线影视" },
                onDismiss = { showCast = false },
                onCast = { runCatching { exoPlayer.pause() } },
            )
        }

        error?.let { message ->
            Card(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xEE1A1A1A)),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("无法播放", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(message, color = Color(0xFFD8D8D8), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            // 重试当前线路；想换线直接点底部线路条。
                            if (!live && exoPlayer.currentPosition > 0) pendingSeekMs = exoPlayer.currentPosition.toInt()
                            retryKey++
                        }) { Text("重试") }
                        if (sourceIndex < urls.lastIndex) {
                            OutlinedButton(onClick = {
                                if (!live && exoPlayer.currentPosition > 0) pendingSeekMs = exoPlayer.currentPosition.toInt()
                                sourceIndex += 1
                                retryKey += 1
                            }) { Text("下一线路") }
                        }
                        Button(onClick = { navController.popBackStack() }) { Text("返回") }
                    }
                }
            }
        }

        if (endCardVisible && !live) {
            activeSession?.let { session ->
                val endLine = session.activeLine
                val totalEpisodes = endLine?.episodes?.size ?: 0
                val currentEpisode = endLine?.episodes?.getOrNull(session.episodeIndex)
                val nextEpisode = endLine?.episodes?.getOrNull(session.episodeIndex + 1)
                CinemaPlayerEndCard(
                    filmTitle = session.filmTitle,
                    lineName = endLine?.let { cinemaFriendlyLineLabel(it.name, session.activeLineIndex) }.orEmpty(),
                    currentLabel = currentEpisode?.let {
                        cinemaEpisodeShortLabel(it, session.episodeIndex, totalEpisodes)
                    }.orEmpty(),
                    nextLabel = nextEpisode?.let {
                        cinemaEpisodeShortLabel(it, session.episodeIndex + 1, totalEpisodes)
                    },
                    totalEpisodes = totalEpisodes,
                    countdownSeconds = endCountdown,
                    onPlayNext = { playNextEpisode() },
                    onReplay = { replayCurrentEpisode() },
                    onCancelAuto = { cancelAutoNext() },
                    onOpenEpisodes = if (hasEpisodePicker) {
                        {
                            endCardVisible = false
                            endCountdown = 0
                            episodeDrawerOpen = true
                        }
                    } else {
                        null
                    },
                    onExit = { navController.popBackStack() },
                )
            }
        }

        if (episodeDrawerOpen && hasEpisodePicker) {
            activeSession?.let { session ->
                CinemaPlayerEpisodeDrawer(
                    filmTitle = session.filmTitle,
                    lines = session.lines,
                    activeLineIndex = session.activeLineIndex,
                    activeEpisodeIndex = session.episodeIndex,
                    onSelectLine = { targetLineIndex ->
                        val currentLine = session.activeLine
                        val targetLine = session.lines.getOrNull(targetLineIndex)
                        if (targetLine != null && targetLineIndex != session.activeLineIndex) {
                            val currentEpisode = currentLine?.episodes?.getOrNull(session.episodeIndex)
                            val sameIndexPosition = currentEpisode?.let { episode ->
                                targetLine.episodes.indexOfFirst { it.index == episode.index }.takeIf { it >= 0 }
                            }
                            val targetEpisodeIndex = sameIndexPosition
                                ?: session.episodeIndex.coerceIn(0, (targetLine.episodes.size - 1).coerceAtLeast(0))
                            applyEpisodeSelection(targetLineIndex, targetEpisodeIndex, keepPosition = true)
                        }
                    },
                    onSelectEpisode = { targetEpisodeIndex ->
                        episodeDrawerOpen = false
                        applyEpisodeSelection(session.activeLineIndex, targetEpisodeIndex, keepPosition = false)
                    },
                    onDismiss = { episodeDrawerOpen = false },
                    watchedEpisodeNumbers = activeWatchRecord?.watchedEpisodeNumbers.orEmpty().toSet(),
                    currentEpisodeProgressPercent = activeWatchRecord
                        ?.takeIf { it.episodeUrl == session.activeEpisode?.url && !it.isCompleted }
                        ?.progressPercent
                        ?.takeIf { it > 0 },
                )
            }
        }
    }
}

/**
 * 线路显示名：上游脚本里的内部线路代号（如 rym3u8 / rygi）不直接当胶囊给用户看，
 * 统一降级为「线路 N」；自带中文/可读名称的线路保留原名。
 */
internal fun cinemaFriendlyLineLabel(raw: String, index: Int): String {
    val text = raw.trim()
    if (text.isBlank()) return "线路 ${index + 1}"
    val looksLikeInternalCode = text.none { it.code > 0x2E7F } &&
        text.all { it.isLetterOrDigit() || it == '_' || it == '-' } &&
        text.any { it.isLetter() }
    return if (looksLikeInternalCode) "线路 ${index + 1}" else text
}

/** 播放器时间格式：不足 1 小时用 m:ss，超过 1 小时用 h:mm:ss。 */
internal fun formatCinemaPlayerTime(positionMs: Long): String {
    val totalSeconds = positionMs.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}

/** 倍速文案：1x / 1.25x / 1.5x / 2x，避免出现 1.0x 这类多余小数。 */
internal fun cinemaSpeedLabel(speed: Float): String {
    return if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x"
}

@Composable
private fun CinemaTransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 44.dp,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.06f),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.94f),
                modifier = Modifier.size(23.dp),
            )
        }
    }
}

/** 顶栏玻璃工具轨中的单个动作：44dp 触控高度、统一语义与按压反馈。 */
@Composable
private fun CinemaToolbarAction(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        modifier = modifier
            .height(44.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Box(
            modifier = Modifier.widthIn(min = 44.dp).padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun CinemaToolbarDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(18.dp)
            .background(Color.White.copy(alpha = 0.10f))
    )
}

/**
 * 播放器内选集抽屉：线路胶囊 + 5 列剧集网格（全部集数，网格内可滚动）。
 * 抽成独立 Composable，便于详情/预览复用与截图验收。
 */
@Composable
internal fun CinemaPlayerEpisodeDrawer(
    filmTitle: String,
    lines: List<CinemaCmsLine>,
    activeLineIndex: Int,
    activeEpisodeIndex: Int,
    onSelectLine: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onDismiss: () -> Unit,
    watchedEpisodeNumbers: Set<Int> = emptySet(),
    currentEpisodeProgressPercent: Int? = null,
    modifier: Modifier = Modifier,
) {
    val safeLineIndex = activeLineIndex.coerceIn(0, (lines.size - 1).coerceAtLeast(0))
    val line = lines.getOrNull(safeLineIndex) ?: return
    val episodes = line.episodes
    if (episodes.isEmpty()) return
    val safeEpisodeIndex = activeEpisodeIndex.coerceIn(0, episodes.lastIndex)
    val activeEpisode = episodes[safeEpisodeIndex]
    val activeLabel = cinemaEpisodeShortLabel(activeEpisode, safeEpisodeIndex, episodes.size)
    val lineName = cinemaFriendlyLineLabel(line.name, safeLineIndex)
    val watchedCount = episodes.count { it.index in watchedEpisodeNumbers }
    val accent = Color(0xFF6EA8FF)
    val onAccent = Color(0xFF07111F)
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = Color(0xFF0B1220),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            shadowElevation = 20.dp,
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 14.dp)) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.28f)),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "选集 · $filmTitle",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            buildString {
                                append(lineName)
                                append(" · ${episodes.size} 集")
                                if (lines.size > 1) append(" · ${lines.size} 条线路")
                            },
                            color = Color.White.copy(alpha = 0.58f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.08f),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "关闭选集",
                            tint = Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.padding(8.dp).size(18.dp),
                        )
                    }
                }
                if (lines.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        lines.forEachIndexed { index, item ->
                            val active = index == safeLineIndex
                            Surface(
                                onClick = { onSelectLine(index) },
                                shape = RoundedCornerShape(50),
                                color = if (active) accent else Color.White.copy(alpha = 0.07f),
                                border = if (active) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (active) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = onAccent,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                    Text(
                                        cinemaFriendlyLineLabel(item.name, index),
                                        color = if (active) onAccent else Color.White.copy(alpha = 0.86f),
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                val drawerGridMaxHeight = if (LocalConfiguration.current.screenHeightDp < 480) 148.dp else 276.dp
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .padding(horizontal = 18.dp)
                        .heightIn(min = 52.dp, max = drawerGridMaxHeight),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    gridItemsIndexed(
                        items = episodes,
                        key = { index, episode -> "${episode.index}:$index:${episode.url}" },
                    ) { index, episode ->
                        val active = index == safeEpisodeIndex
                        val watched = !active && episode.index in watchedEpisodeNumbers
                        val activeProgress = currentEpisodeProgressPercent?.takeIf { active }?.coerceIn(0, 100)
                        Surface(
                            onClick = { onSelectEpisode(index) },
                            shape = RoundedCornerShape(11.dp),
                            color = when {
                                active -> accent
                                watched -> Color(0xFF16263E)
                                else -> Color.White.copy(alpha = 0.07f)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    active -> Color.White.copy(alpha = 0.38f)
                                    watched -> accent.copy(alpha = 0.42f)
                                    else -> Color.White.copy(alpha = 0.10f)
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 4.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    cinemaEpisodeShortLabel(episode, index, episodes.size),
                                    color = if (active) onAccent else Color.White.copy(alpha = 0.90f),
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                                when {
                                    active -> {
                                        Text(
                                            activeProgress?.let { "播放中 · $it%" } ?: "播放中",
                                            color = onAccent.copy(alpha = 0.80f),
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 9.sp,
                                            maxLines = 1,
                                        )
                                        if (activeProgress != null) {
                                            LinearProgressIndicator(
                                                progress = { activeProgress / 100f },
                                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp).height(2.dp).clip(RoundedCornerShape(50)),
                                                color = onAccent.copy(alpha = 0.82f),
                                                trackColor = onAccent.copy(alpha = 0.18f),
                                                gapSize = (-1).dp,
                                                drawStopIndicator = {},
                                            )
                                        }
                                    }
                                    watched -> Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(9.dp),
                                        )
                                        Text(
                                            "已看",
                                            color = accent.copy(alpha = 0.92f),
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 9.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "正在播放 · $activeLabel",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (watchedCount > 0) "已看 $watchedCount/${episodes.size} · 点按立即切换" else "点按集数立即切换",
                        color = Color.White.copy(alpha = 0.46f),
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

/**
 * 片尾下一步提示卡：有下一集时展示倒计时环与「立即播放下一集 / 重播本集 / 取消连播」，
 * 最后一集时展示完结态与「重播本集 / 选集 / 返回」。抽成独立 Composable 便于预览复用。
 */
@Composable
internal fun CinemaPlayerEndCard(
    filmTitle: String,
    lineName: String,
    currentLabel: String,
    nextLabel: String?,
    totalEpisodes: Int,
    countdownSeconds: Int,
    onPlayNext: () -> Unit,
    onReplay: () -> Unit,
    onCancelAuto: () -> Unit,
    onExit: () -> Unit,
    onOpenEpisodes: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = Color(0xFF6EA8FF)
    val onAccent = Color(0xFF07111F)
    val hasNext = nextLabel != null
    val safeLine = lineName.ifBlank { "当前线路" }
    val safeCurrent = currentLabel.ifBlank { "本集" }
    val seconds = countdownSeconds.coerceAtLeast(0)
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.46f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 22.dp)
                .fillMaxWidth()
                .widthIn(max = 344.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF20E1728),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
            shadowElevation = 20.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accent),
                            )
                            Text(
                                if (hasNext) "片尾 · 即将自动播放" else "片尾 · 全剧完结",
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (hasNext) {
                        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { seconds.coerceIn(0, AUTO_NEXT_SECONDS) / AUTO_NEXT_SECONDS.toFloat() },
                                modifier = Modifier.fillMaxSize(),
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.12f),
                                strokeWidth = 3.dp,
                            )
                            Text(
                                "${seconds.coerceAtMost(AUTO_NEXT_SECONDS)}秒",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accent.copy(alpha = 0.12f),
                        ) {
                            Text(
                                "END",
                                color = accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (hasNext) "下一集 · $nextLabel" else "已播完最后一集",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (hasNext) "$filmTitle · $safeLine · 已播完 $safeCurrent"
                        else "$filmTitle · $safeLine · 共 $totalEpisodes 集",
                        color = Color.White.copy(alpha = 0.58f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hasNext) {
                    Text(
                        "$seconds 秒后自动播放下一集",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Surface(
                        onClick = onPlayNext,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = accent,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = onAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "立即播放下一集",
                                color = onAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = onReplay,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.86f),
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "重播本集",
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Surface(
                            onClick = onCancelAuto,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "取消连播",
                                    color = Color.White.copy(alpha = 0.64f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        "当前线路共 $totalEpisodes 集已全部播完，可以重播本集或打开选集",
                        color = Color.White.copy(alpha = 0.56f),
                        fontSize = 11.sp,
                    )
                    Surface(
                        onClick = onReplay,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = accent,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                tint = onAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "重播本集",
                                color = onAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (onOpenEpisodes != null) {
                            Surface(
                                onClick = onOpenEpisodes,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(13.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "打开选集",
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = onExit,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "返回",
                                    color = Color.White.copy(alpha = 0.76f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
