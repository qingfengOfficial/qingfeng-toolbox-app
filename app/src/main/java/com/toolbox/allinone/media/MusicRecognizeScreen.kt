package com.toolbox.allinone.media

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.core.permission.PermissionCenter
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.LocalThemeDark
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class RecognizePhase { IDLE, LISTENING, ENCODING, MATCHING, RESULT, ERROR }

/** WebView 与原生活动共享最近一次 6 秒 PCM16 录音（288000 样本 = 576000 字节）。 */
private object RecognizerPcmStore {
    @Volatile var pcm: ByteArray = ByteArray(0)
}

/** JS 桥：wasm 指纹计算完成后回调到主线程。 */
private class QfFpBridge {
    var onFingerprint: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onFingerprint(fp: String) {
        main.post { onFingerprint?.invoke(fp) }
    }

    @JavascriptInterface
    fun onError(message: String) {
        main.post { onError?.invoke(message) }
    }
}

/**
 * 听歌识曲：
 * 1) AudioRecord 录 6 秒 48kHz 单声道 PCM（失败时 44.1kHz + 线性重采样）；
 * 2) 隐藏 WebView 加载随包 afp.wasm 计算声学指纹（完全本地，不发原始录音）；
 * 3) OkHttp 上传指纹到网易云 audio/match，解析歌曲并可直接取链播放。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MusicRecognizeScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val playbackController = remember { MusicPlaybackController(context, container.media) }
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)
    val isDark = LocalThemeDark.current
    val voyage = MusicThemeState.isVoyage()
    val accent = if (voyage) MusicVoyage.Clay else MaterialTheme.colorScheme.primary
    val accent2 = if (voyage) MusicVoyage.Amber else MaterialTheme.colorScheme.tertiary
    val ink = if (voyage) MusicVoyage.ink(isDark) else MaterialTheme.colorScheme.onBackground
    val muted = if (voyage) MusicVoyage.muted(isDark) else MaterialTheme.colorScheme.onSurfaceVariant

    var phase by remember { mutableStateOf(RecognizePhase.IDLE) }
    var progress by remember { mutableFloatStateOf(0f) }
    var amplitude by remember { mutableFloatStateOf(0f) }
    var results by remember { mutableStateOf<List<RecognizedSong>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var playMessage by remember { mutableStateOf<String?>(null) }
    var playingId by remember { mutableStateOf<Long?>(null) }
    var recordingJob by remember { mutableStateOf<Job?>(null) }
    var fpDeferred by remember { mutableStateOf<CompletableDeferred<String>?>(null) }

    var hasMicPermission by remember {
        mutableStateOf(PermissionCenter.isRuntimeGranted(context, Manifest.permission.RECORD_AUDIO))
    }
    var permissionRequested by remember {
        mutableStateOf(PermissionCenter.wasPermissionRequested(context, Manifest.permission.RECORD_AUDIO))
    }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var pendingStartAfterGrant by remember { mutableStateOf(false) }

    // ── 随包 afp.wasm 隐藏 WebView（资源全部由 shouldInterceptRequest 从 assets 提供） ──
    var webReady by remember { mutableStateOf(false) }
    val bridge = remember { QfFpBridge() }
    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(1, 1)
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.domStorageEnabled = false
            settings.databaseEnabled = false
            settings.loadsImagesAutomatically = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            addJavascriptInterface(bridge, "QfBridge")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    webReady = true
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return request?.url?.host != "appassets.qf"
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val url = request?.url ?: return notFoundResponse()
                    if (url.host != "appassets.qf") return notFoundResponse()
                    return when (url.path?.trimStart('/').orEmpty()) {
                        "recognize.html" -> assetResponse(context, "music_recognize/recognize.html", "text/html", "utf-8")
                        "afp_bundle.js" -> assetResponse(context, "music_recognize/afp_bundle.js", "application/javascript", "utf-8")
                        "afp.wasm" -> assetResponse(context, "music_recognize/afp.wasm", "application/wasm", null)
                        "pcm" -> WebResourceResponse(
                            "application/octet-stream",
                            null,
                            200,
                            "OK",
                            mapOf("Cache-Control" to "no-store"),
                            ByteArrayInputStream(RecognizerPcmStore.pcm),
                        )
                        else -> notFoundResponse()
                    }
                }
            }
            loadUrl("https://appassets.qf/recognize.html")
        }
    }
    DisposableEffect(webView) {
        onDispose {
            fpDeferred?.cancel()
            runCatching {
                webView.stopLoading()
                webView.removeJavascriptInterface("QfBridge")
                webView.destroy()
            }
        }
    }

    fun refreshMicPermission() {
        hasMicPermission = PermissionCenter.isRuntimeGranted(context, Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshMicPermission()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun cancelListening() {
        recordingJob?.cancel()
        recordingJob = null
        amplitude = 0f
        progress = 0f
        phase = RecognizePhase.IDLE
    }

    fun startListening() {
        if (recordingJob?.isActive == true) return
        errorMessage = null
        playMessage = null
        results = emptyList()
        progress = 0f
        amplitude = 0f
        phase = RecognizePhase.LISTENING
        recordingJob = scope.launch {
            try {
                val pcm = MicPcmRecorder.recordSixSeconds(
                    onProgress = { p -> mainHandler.post { progress = p } },
                    onAmplitude = { a -> mainHandler.post { amplitude = a } },
                )
                amplitude = 0f
                phase = RecognizePhase.ENCODING
                // 等 wasm 页面就绪（正常进入页面 1 秒内就绪）
                withTimeoutOrNull(6_000L) {
                    while (!webReady) delay(50)
                }
                if (!webReady) error("识别引擎尚未就绪，请稍后重试")
                RecognizerPcmStore.pcm = pcm
                val deferred = CompletableDeferred<String>()
                fpDeferred = deferred
                webView.evaluateJavascript(
                    "window.QfRecognition && window.QfRecognition.encodeFromUrl('https://appassets.qf/pcm')",
                    null,
                )
                phase = RecognizePhase.MATCHING
                val fp = withTimeoutOrNull(15_000L) { deferred.await() }
                if (fp.isNullOrBlank()) error("指纹计算超时或未返回有效数据，请重试")
                val matched = MusicRecognizer.matchFingerprint(fp).getOrElse { throw it }
                if (matched.isEmpty()) {
                    phase = RecognizePhase.ERROR
                    errorMessage = "没有听出这首歌。请调大音量、靠近声源，或换 6 秒重新识别。"
                } else {
                    results = matched
                    progress = 1f
                    phase = RecognizePhase.RESULT
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                phase = RecognizePhase.ERROR
                errorMessage = t.message?.ifBlank { null } ?: "识别失败，请检查网络后重试"
            } finally {
                recordingJob = null
                fpDeferred = null
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        PermissionCenter.markPermissionRequested(context, Manifest.permission.RECORD_AUDIO)
        permissionRequested = true
        hasMicPermission = granted
        if (granted) {
            if (pendingStartAfterGrant) {
                pendingStartAfterGrant = false
                startListening()
            }
        } else {
            pendingStartAfterGrant = false
            val permanentlyDenied = !PermissionCenter.shouldShowRationale(context, Manifest.permission.RECORD_AUDIO)
            if (permanentlyDenied) {
                showSettingsDialog = true
            } else {
                errorMessage = "需要麦克风权限才能听歌识曲。再次点击麦克风并选择允许即可。"
                phase = RecognizePhase.ERROR
            }
        }
    }

    fun onMicTap() {
        if (phase == RecognizePhase.LISTENING) {
            cancelListening()
            return
        }
        if (phase == RecognizePhase.ENCODING || phase == RecognizePhase.MATCHING) return
        if (playMessage != null) return
        refreshMicPermission()
        if (!hasMicPermission) {
            val permanentlyDenied = permissionRequested &&
                !PermissionCenter.shouldShowRationale(context, Manifest.permission.RECORD_AUDIO)
            if (permanentlyDenied) {
                showSettingsDialog = true
            } else {
                pendingStartAfterGrant = true
                PermissionCenter.markPermissionRequested(context, Manifest.permission.RECORD_AUDIO)
                permissionRequested = true
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            return
        }
        startListening()
    }

    fun playRecognized(song: RecognizedSong) {
        if (playingId != null) return
        scope.launch {
            playingId = song.id
            playMessage = "正在获取《${song.title}》播放地址…"
            val list = results.map { it.toOnlineSong() }
            val target = song.toOnlineSong()
            val resolved = playbackController.startSong(
                song = target,
                list = list,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            )
            playingId = null
            if (resolved == null) {
                playMessage = "暂时没有可用播放地址，可稍后重试或切换音源"
                return@launch
            }
            playMessage = null
            navController.navigate(MediaPlayerRoute.create(Uri.parse(resolved.url))) { launchSingleTop = true }
        }
    }

    bridge.onFingerprint = { fp -> fpDeferred?.complete(fp) }
    bridge.onError = { msg -> fpDeferred?.completeExceptionally(IllegalStateException("指纹引擎：$msg")) }

    MusicAmbientBackdrop(accent = accent to accent2) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // 顶栏：返回 + 标题 + 引擎状态
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = ink)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "听歌识曲",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (voyage) MusicVoyage.DisplayFamily else FontFamily.Default,
                        color = ink,
                    )
                    Text(
                        if (voyage) "暖纸 · 6 秒听见旋律" else "6 秒听见旋律，找到正在播放的歌",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                ) {
                    Row(
                        Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            Modifier.size(6.dp).clip(CircleShape)
                                .background(if (webReady) Color(0xFF34A853) else Color(0xFFE5A000))
                        )
                        Text(
                            if (webReady) "指纹引擎就绪" else "引擎加载中",
                            style = MaterialTheme.typography.labelSmall,
                            color = ink,
                        )
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(4.dp))
                RecognizerHero(
                    phase = phase,
                    progress = progress,
                    amplitude = amplitude,
                    accent = accent,
                    accent2 = accent2,
                    voyage = voyage,
                    motionEnabled = motionEnabled,
                    motionScale = motionScale,
                    onTap = { onMicTap() },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when (phase) {
                        RecognizePhase.IDLE -> "点击圆形按钮开始识别"
                        RecognizePhase.LISTENING -> "正在聆听… ${(progress * 100).roundToInt()}%（请靠近声源）"
                        RecognizePhase.ENCODING -> "正在生成声学指纹…"
                        RecognizePhase.MATCHING -> "正在匹配合唱曲库…"
                        RecognizePhase.RESULT -> "识别完成 · 共 ${results.size} 个结果"
                        RecognizePhase.ERROR -> "这次没有识别成功"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    when (phase) {
                        RecognizePhase.IDLE -> "只上传约 2KB 的声学指纹，不保存、不上传原始录音"
                        RecognizePhase.LISTENING -> "请把手机靠近音乐声源，保持环境相对安静"
                        RecognizePhase.ENCODING -> "afp.wasm 在本机计算指纹，稍等片刻"
                        RecognizePhase.MATCHING -> "通过网易云识曲接口比对曲库"
                        RecognizePhase.RESULT -> "点击歌曲即可获取播放地址并进入播放页"
                        RecognizePhase.ERROR -> errorMessage.orEmpty()
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (phase == RecognizePhase.ERROR) MaterialTheme.colorScheme.error else muted,
                )
                Spacer(Modifier.height(14.dp))

                // 错误态：重试 + 设置入口
                AnimatedVisibility(
                    visible = phase == RecognizePhase.ERROR,
                    enter = fadeIn(tween(220)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 4 },
                    exit = fadeOut(tween(150)),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(onClick = { onMicTap() }, shape = RoundedCornerShape(50)) {
                            Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasMicPermission) "重新识别" else "授权并重试")
                        }
                        if (!hasMicPermission && permissionRequested &&
                            !PermissionCenter.shouldShowRationale(context, Manifest.permission.RECORD_AUDIO)
                        ) {
                            OutlinedButton(onClick = { PermissionCenter.openAppSettings(context) }, shape = RoundedCornerShape(50)) {
                                Icon(Icons.Default.Settings, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("系统设置")
                            }
                        }
                    }
                }

                // 结果卡片
                AnimatedVisibility(
                    visible = phase == RecognizePhase.RESULT && results.isNotEmpty(),
                    enter = fadeIn(tween(260)) + slideInVertically(tween(360, easing = FastOutSlowInEasing)) { it / 3 } +
                        scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f)),
                    exit = fadeOut(tween(160)),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        results.forEachIndexed { index, song ->
                            RecognizedResultCard(
                                song = song,
                                primary = index == 0,
                                accent = accent,
                                accent2 = accent2,
                                ink = ink,
                                muted = muted,
                                voyage = voyage,
                                playing = playingId == song.id,
                                enabled = playingId == null,
                                onPlay = { playRecognized(song) },
                            )
                        }
                        playMessage?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    msg,
                                    Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            TextButton(onClick = { onMicTap() }) {
                                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("再识一次")
                            }
                        }
                    }
                }
                if (phase == RecognizePhase.RESULT && results.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                }
                if (phase != RecognizePhase.RESULT) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (voyage) 0.55f else 0.70f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    ) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                "识别小技巧",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = ink,
                            )
                            Text(
                                "• 外放音乐音量调到 50% 以上，手机距声源 20–50cm 效果最好\n• 戴耳机时请摘下一边耳机贴近麦克风\n• 识曲需要联网；请允许麦克风权限，否则无法采集声音",
                                style = MaterialTheme.typography.bodySmall,
                                color = muted,
                            )
                        }
                    }
                }
            }
        }

        // 1x1 隐藏 WebView：只跑本地 afp.wasm
        AndroidView(
            factory = { webView },
            modifier = Modifier.size(1.dp),
        )

        if (showSettingsDialog) {
            AlertDialog(
                onDismissRequest = { showSettingsDialog = false },
                title = { Text("需要麦克风权限") },
                text = {
                    Text(
                        if (hasMicPermission) "麦克风权限已开启，返回后会自动继续。"
                        else "系统不再弹出麦克风授权框。请前往「应用设置 → 权限 → 麦克风」选择允许，返回后即可重新识别。"
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        showSettingsDialog = false
                        PermissionCenter.openAppSettings(context)
                    }) { Text("前往设置") }
                },
                dismissButton = {
                    TextButton(onClick = { showSettingsDialog = false }) { Text("暂不") }
                },
            )
        }
    }
}

@Composable
private fun RecognizerHero(
    phase: RecognizePhase,
    progress: Float,
    amplitude: Float,
    accent: Color,
    accent2: Color,
    voyage: Boolean,
    motionEnabled: Boolean,
    motionScale: Float,
    onTap: () -> Unit,
) {
    val listening = phase == RecognizePhase.LISTENING
    val busy = phase == RecognizePhase.ENCODING || phase == RecognizePhase.MATCHING
    val transition = rememberInfiniteTransition(label = "recognize_hero")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((2400 * if (listening) 0.62f else 1f * motionScale).toInt().coerceAtLeast(600), easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse",
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (listening) 2600 else 15000,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation",
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "wave",
    )
    val progressAnim by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(180, easing = LinearEasing),
        label = "record_progress",
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (listening) 1.05f + amplitude * 0.05f else if (busy) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
        label = "mic_button_scale",
    )
    val heroSize = 264.dp
    Box(
        Modifier.fillMaxWidth().height(340.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(heroSize + 44.dp)) {
            val c = center
            val base = size.minDimension * 0.27f
            val motion = if (motionEnabled) 1f else 0.35f
            if (listening || busy) {
                // 3 圈呼吸声波
                for (i in 0 until 3) {
                    val p = ((pulse + i / 3f) % 1f)
                    val r = base + p * size.minDimension * 0.24f * motion
                    drawCircle(
                        color = accent.copy(alpha = ((1f - p) * 0.30f).coerceAtLeast(0f)),
                        radius = r,
                        center = c,
                        style = Stroke(width = (2.2f - p * 1.2f).dp.toPx()),
                    )
                }
            } else {
                drawCircle(
                    color = accent.copy(alpha = 0.07f),
                    radius = base * 1.42f,
                    center = c,
                )
                drawCircle(
                    color = accent.copy(alpha = 0.10f),
                    radius = base * 1.22f,
                    center = c,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
            // 黑胶唱片
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2B2522), Color(0xFF171412)),
                    center = c,
                    radius = base * 0.94f,
                ),
                radius = base * 0.94f,
                center = c,
            )
            rotate(degrees = rotation, pivot = c) {
                // 唱片纹路
                for (k in 1..5) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.065f),
                        radius = base * (0.94f - k * 0.085f),
                        center = c,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                // 高光扇形（让旋转可见）
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.18f), Color.Transparent),
                        center = c,
                    ),
                    startAngle = 0f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(c.x - base * 0.83f, c.y - base * 0.83f),
                    size = Size(base * 1.66f, base * 1.66f),
                    style = Stroke(width = base * 0.19f),
                )
                drawCircle(color = Color.White.copy(alpha = 0.32f), radius = 2.6.dp.toPx(), center = Offset(c.x + base * 0.56f, c.y - base * 0.16f))
            }
            // 唱片中心标签
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent2.copy(alpha = 0.95f), accent.copy(alpha = 0.98f)),
                    center = c,
                    radius = base * 0.34f,
                ),
                radius = base * 0.34f,
                center = c,
            )
            drawCircle(color = Color(0xFF171412), radius = base * 0.075f, center = c)
            // 聆听进度环
            if (listening) {
                drawArc(
                    color = Color.White.copy(alpha = 0.20f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(c.x - base * 1.10f, c.y - base * 1.10f),
                    size = Size(base * 2.20f, base * 2.20f),
                    style = Stroke(width = 5.dp.toPx()),
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progressAnim,
                    useCenter = false,
                    topLeft = Offset(c.x - base * 1.10f, c.y - base * 1.10f),
                    size = Size(base * 2.20f, base * 2.20f),
                    style = Stroke(width = 5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }

        // 麦克风主按钮（唱片下部悬浮）
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(214.dp))
            Surface(
                onClick = onTap,
                enabled = !busy,
                shape = CircleShape,
                color = if (listening) Color(0xFFE5484D) else accent,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 2.6.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            if (listening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (listening) "停止聆听" else "开始听歌识曲",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // 波形条
            RecognizeWaveform(
                listening = listening,
                busy = busy,
                amplitude = amplitude,
                phase = if (motionEnabled) wavePhase else 0f,
                accent = accent,
                modifier = Modifier.width(190.dp).height(26.dp),
            )
        }
    }
}

@Composable
private fun RecognizeWaveform(
    listening: Boolean,
    busy: Boolean,
    amplitude: Float,
    phase: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val bars = 32
        val step = size.width / bars
        val barW = step * 0.46f
        for (i in 0 until bars) {
            val base = if (listening || busy) {
                val env = 0.28f + amplitude * 0.85f
                val wobble = 0.55f + 0.45f * abs(sin(phase * 1.35f + i * 0.58f))
                (0.18f + env * wobble * 0.82f).coerceIn(0.12f, 1f)
            } else {
                0.16f + 0.12f * abs(sin(i * 0.55f))
            }
            val h = base * size.height
            val left = i * step + (step - barW) / 2
            drawRoundRect(
                color = accent.copy(alpha = if (listening || busy) 0.88f else 0.36f),
                topLeft = Offset(left, (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
private fun RecognizedResultCard(
    song: RecognizedSong,
    primary: Boolean,
    accent: Color,
    accent2: Color,
    ink: Color,
    muted: Color,
    voyage: Boolean,
    playing: Boolean,
    enabled: Boolean,
    onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(if (voyage) 16.dp else 22.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (voyage) 0.72f else 0.82f),
        border = androidx.compose.foundation.BorderStroke(
            if (primary) 1.2.dp else 1.dp,
            if (primary) accent.copy(alpha = 0.42f) else accent.copy(alpha = 0.16f),
        ),
        shadowElevation = if (primary) 4.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(if (primary) 82.dp else 56.dp)
                        .clip(RoundedCornerShape(if (voyage) 12.dp else 16.dp))
                        .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), accent2.copy(alpha = 0.85f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (song.coverUrl.isNotBlank()) {
                        AsyncImage(
                            model = song.coverUrl,
                            contentDescription = "${song.title} 封面",
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Default.MusicNote, null, tint = Color.White, modifier = Modifier.size(if (primary) 34.dp else 24.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (primary) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accent.copy(alpha = 0.14f),
                                modifier = Modifier.padding(end = 6.dp),
                            ) {
                                Text(
                                    "最佳匹配",
                                    Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (song.score > 0) {
                            Text(
                                "匹配度 ${song.score}",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted,
                            )
                        }
                    }
                    Text(
                        song.title,
                        style = if (primary) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (primary && song.album.isNotBlank()) {
                        Text(
                            "专辑 · ${song.album}",
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (primary) {
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onPlay,
                        enabled = enabled,
                        shape = CircleShape,
                        modifier = Modifier.height(40.dp),
                    ) {
                        if (playing) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(3.dp))
                        Text(if (playing) "取链中" else "播放", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    IconButton(onClick = onPlay, enabled = enabled) {
                        if (playing) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                        } else {
                            Icon(Icons.Default.PlayArrow, "播放 ${song.title}", tint = accent)
                        }
                    }
                }
            }
            if (primary) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfoPill("时长 ${formatDuration(song.durationMs)}", accent, ink)
                    if (song.albumId > 0) InfoPill("网易云曲库", accent, ink)
                    if (song.startTimeMs > 0) InfoPill("命中位置 ${"%.1f".format(Locale.US, song.startTimeMs / 1000f)}s", accent, ink)
                }
            }
        }
    }
}

@Composable
private fun InfoPill(text: String, accent: Color, ink: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.08f),
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = ink.copy(alpha = 0.78f),
        )
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return "--:--"
    val total = (ms / 1000).toInt()
    return "%d:%02d".format(total / 60, total % 60)
}

private fun assetResponse(context: Context, name: String, mime: String, encoding: String?): WebResourceResponse {
    return runCatching {
        val bytes = context.assets.open(name).use { it.readBytes() }
        WebResourceResponse(
            mime,
            encoding,
            200,
            "OK",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(bytes),
        )
    }.getOrElse { notFoundResponse() }
}

private fun notFoundResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "utf-8",
    404,
    "Not Found",
    emptyMap(),
    ByteArrayInputStream(ByteArray(0)),
)

/**
 * 音乐发现页的听歌识曲入口卡片：四套音乐主题共用信息结构，仅在配色/圆角上跟随主题。
 * 带缓慢流光与声波呼吸动画，点击进入独立识曲页。
 */
@Composable
fun MusicRecognizeBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalThemeDark.current
    val voyage = MusicThemeState.isVoyage()
    val ink = if (voyage) MusicVoyage.ink(isDark) else MaterialTheme.colorScheme.onSurface
    val muted = if (voyage) MusicVoyage.muted(isDark) else MaterialTheme.colorScheme.onSurfaceVariant
    val accent = if (voyage) MusicVoyage.Clay else MaterialTheme.colorScheme.primary
    val accent2 = if (voyage) MusicVoyage.Amber else MaterialTheme.colorScheme.tertiary
    val motion = LocalMotionEnabled.current
    val transition = rememberInfiniteTransition(label = "recognize_banner")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "banner_phase",
    )
    val shape = RoundedCornerShape(if (voyage) 16.dp else 22.dp)
    val p = if (motion) phase else 0.35f
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(86.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = if (voyage) 0.72f else 0.78f))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isDark) 0.34f else 0.16f),
                        accent2.copy(alpha = if (isDark) 0.26f else 0.20f),
                        accent.copy(alpha = if (isDark) 0.22f else 0.10f),
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.26f), shape)
            .clickable(onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // 右侧声波柱：缓慢起伏，暗示「听歌识曲」
            val bars = 9
            val startX = size.width - 108.dp.toPx()
            val barW = 3.2.dp.toPx()
            val gap = 5.6.dp.toPx()
            for (i in 0 until bars) {
                val amp = 0.25f + 0.75f * abs(sin(p * 4.2f + i * 0.72f))
                val h = size.height * (0.16f + 0.44f * amp)
                drawRoundRect(
                    color = accent.copy(alpha = 0.20f + 0.18f * amp),
                    topLeft = Offset(startX + i * (barW + gap), (size.height - h) / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
            // 斜向流光
            val sweepX = -size.width * 0.25f + (size.width * 1.5f) * p
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = if (isDark) 0.09f else 0.20f), Color.Transparent),
                    start = Offset(sweepX, 0f),
                    end = Offset(sweepX + size.width * 0.22f, size.height),
                ),
                topLeft = Offset(sweepX, 0f),
                size = Size(size.width * 0.22f, size.height),
            )
        }
        Row(
            Modifier.fillMaxSize().padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.92f),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "听歌识曲",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (voyage) MusicVoyage.DisplayFamily else FontFamily.Default,
                        color = ink,
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.16f)) {
                        Text(
                            "NEW",
                            Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    "听见一段旋律，6 秒找到它 · 本机指纹",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = accent,
                modifier = Modifier.height(44.dp),
            ) {
                Box(
                    Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "开始识别",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
