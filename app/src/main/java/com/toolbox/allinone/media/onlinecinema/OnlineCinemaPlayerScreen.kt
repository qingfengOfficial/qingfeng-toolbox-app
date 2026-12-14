@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.media.onlinecinema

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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Timer
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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

/** Minimal cinema player for the built-in public-domain catalogue and user-supplied IPTV streams. */
@Composable
fun OnlineCinemaPlayerScreen(
    navController: NavController,
    encodedUrl: String,
    encodedTitle: String,
    live: Boolean,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val pipSupported = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
    val urlPayload = remember(encodedUrl) { String(Base64.decode(encodedUrl, flags), Charsets.UTF_8) }
    val urls = remember(urlPayload) {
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
    val title = remember(encodedTitle) { String(Base64.decode(encodedTitle, flags), Charsets.UTF_8) }
    val exoPlayer = remember(context) { ExoPlayer.Builder(context).build() }
    var error by remember { mutableStateOf<String?>(null) }
    var buffering by remember { mutableStateOf(true) }
    var retryKey by remember { mutableIntStateOf(0) }
    var sourceIndex by rememberSaveable { mutableIntStateOf(0) }
    // 线路自动切换/手动重试时把播放位置带过去，避免每次都从 0 重新开始。
    var pendingSeekMs by remember { mutableIntStateOf(-1) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var showCast by remember { mutableStateOf(false) }
    var seekHint by remember { mutableStateOf("") }
    val speedPrefs = remember { context.getSharedPreferences("qf_cinema", android.content.Context.MODE_PRIVATE) }
    var speed by rememberSaveable { mutableFloatStateOf(speedPrefs.getFloat("speed", 1f).takeIf { it in 0.75f..2f } ?: 1f) }
    var holdSpeed by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    var sleepMinutes by rememberSaveable { mutableIntStateOf(0) }
    var sleepLeftSec by remember { mutableIntStateOf(0) }
    val url = urls.getOrElse(sourceIndex) { urls.firstOrNull().orEmpty() }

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

    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val originalBrightness = remember { (context as? Activity)?.window?.attributes?.screenBrightness ?: -1f }

    fun adjustBrightness(up: Boolean) {
        val window = (context as? Activity)?.window ?: return
        val attrs = window.attributes
        val current = attrs.screenBrightness.takeIf { it in 0f..1f } ?: 0.5f
        val next = (current + if (up) 0.1f else -0.1f).coerceIn(0.05f, 1f)
        attrs.screenBrightness = next
        window.attributes = attrs
        seekHint = "亮度 ${(next * 100).roundToInt()}%"
    }

    fun adjustVolume(up: Boolean) {
        val audio = audioManager ?: return
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            0,
        )
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        seekHint = "音量 ${audio.getStreamVolume(AudioManager.STREAM_MUSIC)}/$max"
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

    // 每 15 秒落一次点播进度：进程被杀时最多丢 15 秒，不用等退出。
    LaunchedEffect(exoPlayer, latestUrl, latestLive) {
        while (true) {
            delay(15_000)
            if (latestLive || !exoPlayer.isPlaying || exoPlayer.currentPosition <= 0L) continue
            val position = exoPlayer.currentPosition
            val duration = exoPlayer.duration.takeIf { it > 0L } ?: 0L
            val currentUrl = latestUrl
            val currentTitle = latestTitle.ifBlank { "在线影视" }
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
                runCatching {
                    VideoCenterStore.updateProgress(
                        context,
                        VideoEntry(
                            id = "cinema:$latestUrl",
                            title = latestTitle.ifBlank { "在线影视" },
                            url = latestUrl,
                            sourceLabel = "在线影视",
                            positionMs = exoPlayer.currentPosition,
                            durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L,
                        ),
                    )
                }
            }
            exoPlayer.release()
        }
    }

    LaunchedEffect(url, retryKey) {
        error = null
        buffering = true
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

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) error = null
            }

            override fun onPlayerError(playerError: PlaybackException) {
                buffering = false
                if (sourceIndex < urls.lastIndex) {
                    if (!live && exoPlayer.currentPosition > 0) pendingSeekMs = exoPlayer.currentPosition.toInt()
                    error = "线路 ${sourceIndex + 1} 不可用，正在切换下一条…"
                    sourceIndex += 1
                } else {
                    error = "播放失败：${playerError.errorCodeName}。已尝试 ${urls.size.coerceAtLeast(1)} 条线路，请检查直播源是否仍然有效。"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    BackHandler {
        if (fullscreen) {
            fullscreen = false
            applyFullscreen(false)
        } else {
            navController.popBackStack()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                val playerView = PlayerView(ctx)
                // 双击左/右三分之一快退/快进 10 秒；OnTouchListener 返回 false，
                // 单击、拖动进度条等原生控制条交互不受影响。
                val detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
                    private var scrollAccum = 0f

                    override fun onDown(event: MotionEvent): Boolean = true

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

                    override fun onLongPress(event: MotionEvent) {
                        if (live) return
                        holdSpeed = true
                        seekHint = "2x 加速中，松手恢复 ${speed}x"
                    }

                    override fun onDoubleTap(event: MotionEvent): Boolean {
                        if (live) return false
                        val width = playerView.width.coerceAtLeast(1)
                        val delta = when {
                            event.x < width / 3f -> -10_000L
                            event.x > width * 2 / 3f -> 10_000L
                            else -> 0L
                        }
                        if (delta == 0L) return false
                        val duration = exoPlayer.duration.takeIf { it > 0L }
                        val target = (exoPlayer.currentPosition + delta).let {
                            if (duration != null) it.coerceIn(0L, duration) else it.coerceAtLeast(0L)
                        }
                        exoPlayer.seekTo(target)
                        seekHint = if (delta < 0) "快退 10 秒" else "快进 10 秒"
                        return true
                    }
                })
                playerView.apply {
                    player = exoPlayer
                    useController = true
                    controllerAutoShow = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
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
                        false
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        Row(
            modifier = Modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                IconButton(onClick = {
                    // 全屏时返回键先退全屏，避免一下退出整个播放页。
                    if (fullscreen) {
                        fullscreen = false
                        applyFullscreen(false)
                    } else {
                        navController.popBackStack()
                    }
                }) {
                    Icon(Icons.Default.ArrowBack, "返回", tint = Color.White)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title.ifBlank { "在线影视" }, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (live) {
                    Text(
                        if (urls.size > 1) "LIVE · IPTV · ${sourceIndex + 1}/${urls.size} 线路" else "LIVE · IPTV",
                        color = Color(0xFFFF8A80),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else if (urls.size > 1) {
                    Text(
                        "点播 · 线路 ${sourceIndex + 1}/${urls.size} · ${speed}x".replace(".0x", "x"),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                    )
                }
            }
            if (!live) {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                    Text(
                        if (holdSpeed) "2x" else "${speed}x".replace(".0x", "x"),
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            val next = when (speed) {
                                1f -> 1.25f
                                1.25f -> 1.5f
                                1.5f -> 2f
                                else -> 1f
                            }
                            speed = next
                            speedPrefs.edit().putFloat("speed", next).apply()
                        }.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            Box {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier
                            .clickable { sleepMenu = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Timer, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            if (sleepLeftSec > 0) "${(sleepLeftSec + 59) / 60}m" else "定时",
                            color = Color.White,
                            fontSize = 12.sp,
                        )
                    }
                }
                DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                    listOf(0 to "关闭定时", 15 to "15 分钟", 30 to "30 分钟", 60 to "60 分钟").forEach { (minutes, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                sleepMenu = false
                                sleepMinutes = minutes
                                sleepLeftSec = minutes * 60
                                seekHint = if (minutes == 0) "已关闭定时" else "定时关闭：${minutes} 分钟"
                            },
                        )
                    }
                }
            }
            if (!live && url.isNotBlank()) {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                    Text(
                        "投屏",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { showCast = true }.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (pipSupported) {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                    IconButton(onClick = {
                        runCatching {
                            (context as? Activity)?.enterPictureInPictureMode(
                                PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                            )
                        }
                    }) {
                        Icon(Icons.Default.PictureInPictureAlt, "画中画", tint = Color.White)
                    }
                }
            }
            Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.45f)) {
                IconButton(onClick = {
                    fullscreen = !fullscreen
                    applyFullscreen(fullscreen)
                }) {
                    Icon(
                        if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        "全屏",
                        tint = Color.White,
                    )
                }
            }
        }

        LaunchedEffect(seekHint) {
            if (seekHint.isNotBlank()) {
                delay(900)
                seekHint = ""
            }
        }
        if (seekHint.isNotBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 76.dp),
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.62f),
            ) {
                Text(seekHint, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
            }
        }

        if (urls.size > 1) {
            // 直播/影视多线路时给出显式线路条，自动切换失败后不必退出重进。
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                urls.indices.forEach { index ->
                    val active = index == sourceIndex
                    Surface(
                        onClick = {
                            // 当前线路正在正常播放时不重复加载；失败状态点同一线路等于重试。
                            if (!active || error != null) {
                                if (!live && exoPlayer.currentPosition > 0) pendingSeekMs = exoPlayer.currentPosition.toInt()
                                sourceIndex = index
                                retryKey += 1
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = if (active) Color(0xFFFF8A80) else Color.Black.copy(alpha = 0.5f),
                    ) {
                        Text(
                            "线路 ${index + 1}",
                            color = if (active) Color(0xFF1A1A1A) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        if (buffering && error == null) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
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
    }
}
