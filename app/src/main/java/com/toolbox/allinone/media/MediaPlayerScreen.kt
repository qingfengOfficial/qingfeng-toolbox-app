@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

// ─── 本轮改动摘要 ───
// 1. 音频区内容改可滚动+居中（verticalScroll+wrapContentHeight），修复溢出裁剪
// 2. 进度条留白统一 SLIDER_HORIZONTAL_PADDING=48dp（≥EDGE_GESTURE_WIDTH=40dp+8dp），thumb 全程可拖
// 3. 边缘手势条收窄至中段 62% 高、加无障碍语义、横向滑动让位系统返回手势
// 4. 底部操作胶囊热区 ≥48dp（heightIn/widthIn），weight 分摊防大字体溢出
// 5. 队列面板按钮 30dp→40dp，「移除」改为 3 秒内可撤销
// 6. 手动重取链改 rememberCoroutineScope+防抖；删除 UI 层重复自动取链 LaunchedEffect
// 7. 歌词进度统一 state.positionMs 单数据源，删除 60ms 轮询
// 8. 唱片暂停角度冻结不归零；均衡器条视觉律动；旋转改 LaunchedEffect(isPlaying) 驱动（暂停零耗电）
// 9. 手势浮层/底部栏图标语义修正；时间标签透明度统一 SecondaryTextAlpha
// 10. 常量抽离（CoverSize/歌词字号）；删除 4 个死函数；downloadPrefs 记忆化
// ─────────────────

package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.app.Activity
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.animation.qfAlbumPresence
import com.toolbox.allinone.ui.theme.LocalThemeDark
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import androidx.documentfile.provider.DocumentFile
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import java.util.concurrent.atomic.AtomicLong

/** 播放模式 */
private enum class PlayMode { SEQUENCE, SINGLE, SHUFFLE }

// ===== 统一常量（本轮修复抽取，避免各处硬编码不一致） =====
/** 边缘手势条宽度（屏幕左右各一条，负责亮度/音量） */
private val EDGE_GESTURE_WIDTH = 40.dp
/** 进度条左右留白：≥ EDGE_GESTURE_WIDTH + 8dp，保证 Slider thumb 两端可拖且不落进手势条触发区 */
private val SLIDER_HORIZONTAL_PADDING = 48.dp
/** 辅助信息统一白字透明度档（播放器为深色沉浸页，与系统主题无关） */
private val SecondaryTextAlpha = 0.72f
/** 唱片直径（外层唱片与刻纹缩进共用，避免两处硬编码 240） */
private val CoverSize = 240.dp
// 歌词页字号：播放器为深色沉浸页，字号独立于全局 typography
private val LyricFontActive = 20.sp
private val LyricFontInactive = 15.sp
private val LyricTransFontActive = 13.sp
private val LyricTransFontInactive = 11.sp

/** 手势调节反馈（进度/亮度/音量统一浮层数据） */
private data class GestureFeedback(
    val type: Int,      // 1=进度 2=亮度 3=音量
    val label: String,  // 显示名：进度/亮度/音量
    val progress: Float,// 0f..1f 进度条值
    val detail: String, // 副文字：百分比或时间
)

/**
 * 屏幕边缘手势条：MXPlayer 式全局亮度（type=2）/ 音量（type=3）调节。
 * 竖向收窄到中段（避开顶栏返回键与底部胶囊行），横向滑动让位系统返回手势。
 */
@Composable
private fun EdgeGestureStrip(
    modifier: Modifier,
    type: Int,
    context: Context,
    onFeedback: (GestureFeedback?) -> Unit,
) {
    Box(
        modifier
            // 无障碍语义：说明该区域的用途（左=亮度 右=音量）
            .semantics {
                contentDescription =
                    if (type == 2) "屏幕左边缘上下滑动调节亮度" else "屏幕右边缘上下滑动调节音量"
            }
            .pointerInput(type) {
                var totalY = 0f
                var totalX = 0f
                var cancelled = false
                val horizontalCancelThreshold = 24.dp.toPx()
                var startBrightness = 0.5f  // 拖动起点亮度
                var startVolume = 0          // 拖动起点音量
                var maxVol = 1
                detectDragGestures(
                    onDragStart = {
                        totalY = 0f
                        totalX = 0f
                        cancelled = false
                        // 记录拖动起点值，拖动过程中基于起点+位移计算（避免累加导致失控）
                        val activity = context.findActivity()
                        val cur = activity?.window?.attributes?.screenBrightness
                        startBrightness = if (cur != null && cur in 0.05f..1f) cur else 0.5f
                        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                        startVolume = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                        maxVol = am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
                    },
                    onDrag = { change, amount ->
                        // 本次手势已判定为横向（系统返回）：不再处理、不再消费事件
                        if (cancelled) return@detectDragGestures
                        change.consume()
                        totalX += amount.x
                        totalY += amount.y
                        // 方向判定：横向位移明显占优且超过阈值 → 判定为系统返回手势，放弃本次边缘调节
                        if (abs(totalX) > abs(totalY) * 1.5f && abs(totalX) > horizontalCancelThreshold) {
                            cancelled = true
                            onFeedback(null)
                            return@detectDragGestures
                        }
                        val h = size.height.coerceAtLeast(1).toFloat()
                        if (type == 2) {
                            // 亮度：上滑变亮。目标 = 起点 - 位移比例（向上为负位移 → 变亮）
                            val next = (startBrightness - totalY / h).coerceIn(0.05f, 1f)
                            setWindowBrightness(context, next)
                            onFeedback(GestureFeedback(2, "亮度", next, "${(next * 100).roundToInt()}%"))
                        } else {
                            // 音量：上滑变大。目标 = 起点 - 位移比例*档位（向上为负 → 变大）
                            val next = (startVolume - (totalY / h * maxVol).roundToInt()).coerceIn(0, maxVol)
                            setMusicVolume(context, next)
                            onFeedback(GestureFeedback(3, "音量", next.toFloat() / maxVol, "$next / $maxVol"))
                        }
                    },
                    onDragEnd = { onFeedback(null) },
                    onDragCancel = { onFeedback(null) }
                )
            }
    )
}

/**
 * 网易云风格音乐播放器：旋转封面 + 模糊背景 + 播放模式 + 喜欢 + 定时关闭 + 歌词面板
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MediaPlayerScreen(
    navController: NavController,
    uri: Uri? = null,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val state by container.media.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // 音源/音质切换请求共享序列；歌曲或队列项变化时，旧请求不得替换新曲目。
    val mediaSwitchSequence = remember { AtomicLong(0L) }
    var gestureFeedback by remember { mutableStateOf<GestureFeedback?>(null) }
    var showLyrics by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showAdjust by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showTrackInfo by remember { mutableStateOf(false) }
    var lyricInfo by remember { mutableStateOf(LyricInfo()) }
    LaunchedEffect(state.uri) { lyricInfo = LyricInfo() }
    // 【通知权限入口】Android 13+ 在「更多」面板请求通知权限；拒绝过/已授权跳应用设置页
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // 用户拒绝授权时引导去系统设置页手动开启（通知权限拒绝后系统不再弹框）
        if (!granted && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            runCatching {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    setData(Uri.parse("package:${context.packageName}"))
                }
                context.startActivity(intent)
            }
        }
    }
    // 【下载通知权限】点下载时若未授权先弹系统框（权限仅影响下载完成通知，拒绝不拦截下载、不跳设置页）
    val downloadPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 回调无需处理：无论授权与否都继续下载流程 */ }
    // 【重新匹配歌词】从「更多」面板触发：每次 +1 让 LyricsPage 重跑并强制按歌名重新搜候选
    var lyricReloadTick by remember { mutableIntStateOf(0) }
    // 播放页下载：音质选择弹窗状态（对齐发现页/歌单详情页）
    var downloadTargetId by rememberSaveable { mutableStateOf(0L) }
    var downloadTargetTitle by rememberSaveable { mutableStateOf("") }
    var downloadTargetArtist by rememberSaveable { mutableStateOf("") }
    var downloadTargetAlbum by rememberSaveable { mutableStateOf("") }
    var downloadTargetCover by rememberSaveable { mutableStateOf("") }
    var downloadQuality by remember { mutableStateOf("320k") }
// 【歌词下载勾选】默认不勾；音频下载成功后拉歌词写同名 .lrc（与音频同目录）
    var downloadLyric by remember { mutableStateOf(false) }
    val downloadPrefs = remember { context.getSharedPreferences("music_download", Context.MODE_PRIVATE) }
    // 【下载目录·改回文件管理应用选择】OpenDocumentTree 选目录（SAF 持久授权，无需 MANAGE_EXTERNAL_STORAGE）
    val savedDirUri = remember { downloadPrefs.getString("dir_uri", null) }
    var downloadDirUri by remember { mutableStateOf(savedDirUri?.let { runCatching { Uri.parse(it) }.getOrNull() }) }
    var downloadDirName by remember { mutableStateOf(downloadPrefs.getString("dir_name", null) ?: "未选择文件夹") }
    val chooseDownloadDir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        downloadDirUri = uri
        // 显示名：取 DocumentFile 名称；取不到用 uri 尾段
        val name = runCatching {
            androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)?.name
        }.getOrNull()?.takeIf { it.isNotBlank() }
        downloadDirName = name ?: uri.lastPathSegment?.substringAfterLast(':') ?: "已选择文件夹"
        downloadPrefs.edit().putString("dir_uri", uri.toString()).putString("dir_name", downloadDirName).apply()
    }
    // 下载操作提示：本地状态（state.errorMessage 是只读播放状态，不能直接赋值）
    var downloadMessage by remember { mutableStateOf<String?>(null) }
    // 【全局睡眠定时】状态在 MusicSleepTimer 单例，离开播放页/进后台仍继续计时。
    val sleepActiveMinutes by MusicSleepTimer.activeMinutes.collectAsStateWithLifecycle()
    // 播放器不依赖 route 参数：uri 优先取路由传入（FilePreview 场景），否则取播放器全局状态（音乐列表场景）
    val effectiveUri = uri ?: state.uri
    var qualityName by rememberSaveable(effectiveUri) { mutableStateOf(MusicPlaybackPreferences.qualityName(context)) }
    var sourceName by rememberSaveable(effectiveUri) { mutableStateOf(MusicPlaybackPreferences.sourceName(context)) }
    var networkMode by rememberSaveable { mutableStateOf(MusicPlaybackPreferences.networkMode(context)) }
    LaunchedEffect(effectiveUri, state.playbackGeneration, state.queueIndex) {
        mediaSwitchSequence.incrementAndGet()
        qualityName = MusicPlaybackPreferences.qualityName(context)
        if (effectiveUri != null && state.uri != effectiveUri) {
            val name = runCatching { effectiveUri.lastPathSegment.orEmpty() }.getOrDefault("媒体文件")
            val mime = context.contentResolver.getType(effectiveUri).orEmpty()
            container.media.setMedia(effectiveUri.toString(), name, mime)
        }
    }

    // 在线直链失效的自动重取已下沉到 MediaPlaybackRepository.onPlayerError（唯一恢复链路），
    // UI 层不再重复发起取链，避免两套链路并发取链风暴。

    val isVideo = state.mimeType.startsWith("video/") ||
        state.mimeType.isBlank() && state.title.substringAfterLast('.', "").lowercase(Locale.US) in setOf("mp4", "mkv", "webm", "mov", "avi", "3gp")

    var playModeName by rememberSaveable {
        mutableStateOf(MusicPlaybackPreferences.playMode(context))
    }
    val playMode = when (playModeName) { "single" -> PlayMode.SINGLE; "shuffle" -> PlayMode.SHUFFLE; else -> PlayMode.SEQUENCE }
    var favorite by rememberSaveable(effectiveUri) { mutableStateOf(effectiveUri?.let { isFavorite(context, it) } ?: false) }
    fun toggleFavorite() {
        favorite = !favorite
        effectiveUri?.let { uri ->
            setFavorite(context, uri, favorite, state.title, state.artist, state.album, state.coverUrl)
        }
        // 【提示】收藏状态反馈
        downloadMessage = if (favorite) "已收藏" else "已取消收藏"
        scope.launch {
            kotlinx.coroutines.delay(2000)
            downloadMessage = null
        }
    }
    /** 全局定时关闭：0 取消，>0 从当前时刻开始倒计时，最后 20 秒渐弱。 */
    fun applySleep(minutes: Int) {
        if (minutes <= 0) {
            MusicSleepTimer.cancel(container.media)
            downloadMessage = "已取消定时关闭"
        } else {
            MusicSleepTimer.start(container.media, minutes)
            downloadMessage = "将在 $minutes 分钟后渐弱并暂停播放"
        }
        scope.launch {
            kotlinx.coroutines.delay(2500)
            downloadMessage = null
        }
    }
    // 播放页下载：用当前歌曲的 songId 弹音质选择窗（本地文件不提供下载）
    fun requestDownload() {
        // 【下载通知权限】Android 13+ 未授权时先弹系统框（拒绝不拦截，仅影响下载完成通知）
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            downloadPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val songId = state.uri?.let { MusicApiClient.songIdForUrl(context, it.toString()) }
            ?: state.uri?.let { extractOnlineSongId(context, it) }
        if (songId == null) {
            // 本地/未知来源：提示不可下载
            MusicLog.d("download", "播放页下载被调用但无 songId，uri=${state.uri}")
            downloadMessage = "当前歌曲不支持下载"
            return
        }
        MusicLog.d("download", "播放页 downloadSong 被调用 song=$songId ${state.title}")
        downloadTargetId = songId
        downloadTargetTitle = state.title.ifBlank { "未命名音乐" }
        downloadTargetArtist = state.artist.ifBlank { "未知歌手" }
        downloadTargetAlbum = state.album
        downloadTargetCover = state.coverUrl
    }
    fun doDownload(songId: Long, title: String, artist: String, quality: String, dirUri: Uri) {
        val key = "song_${songId}_$quality"
        if (MusicDownloader.isDownloading(key)) {
            downloadMessage = "《$title》正在下载中…"
            return
        }
        scope.launch {
            val url = MusicApiClient.songUrlAny(songId, MusicPlaybackPreferences.brFor(quality))
            if (url == null) {
                downloadMessage = "无法获取《$title》的播放地址，下载失败"
                kotlinx.coroutines.delay(3000)
                downloadMessage = null
                return@launch
            }
            downloadMessage = "正在下载《$title》($quality)…"
            var lyricOk = false
            val isHighQuality = quality != "128k" // 高品质（320k/flac）自动内嵌封面+歌词；128k 保持原流程
            if (isHighQuality) {
                // 【高品质内嵌】320k/flac：拉歌词 + 封面，jaudiotagger 写进音频文件本身（SAF 目录）
                val payload = runCatching { MusicApiClient.lyricDetailedAny(songId) }.getOrNull()
                val lrc = payload?.let { if (it.yrc.isNotBlank()) it.yrc else it.lrc }.orEmpty()
                val uri = MusicDownloader.downloadHighQualityToDir(
                    context = context,
                    url = url,
                    title = title,
                    artist = artist,
                    album = downloadTargetAlbum,
                    coverUrl = downloadTargetCover,
                    lyricContent = lrc.ifBlank { null },
                    key = key,
                    dirUri = dirUri,
                    requestedQuality = quality,
                )
                lyricOk = lrc.isNotBlank() // 内嵌路径：只要拿到歌词就算成功（写入结果不强校验）
                if (uri == null) {
                    downloadMessage = "《$title》下载失败"
                } else {
                    downloadMessage = "《$title》已保存到所选文件夹" +
                        (if (lyricOk) "（含歌词）" else "（歌词获取失败）")
                }
            } else {
                // 128k：SAF 目录（downloadToDir 内部走 writeViaSafDir）
                val ok = MusicDownloader.downloadToDir(
                    context = context,
                    url = url,
                    title = title,
                    artist = artist,
                    key = key,
                    dirUri = dirUri,
                    requestedQuality = quality,
                ) != null
                // 【同时下载歌词】勾选 + 音频下载成功 → 拉歌词写同名 .lrc 到同一 SAF 目录
                if (ok && downloadLyric) {
                    lyricOk = runCatching {
                        val payload = MusicApiClient.lyricDetailedAny(songId)
                        val lrc = if (payload.yrc.isNotBlank()) payload.yrc else payload.lrc
                        lrc.isNotBlank() && MusicDownloader.downloadLyricToDir(
                            context = context,
                            dirUri = dirUri,
                            title = title,
                            lrcContent = lrc,
                        ) != null
                    }.getOrDefault(false)
                }
                downloadMessage = if (ok) {
                    "《$title》已保存到所选文件夹" +
                        if (downloadLyric) (if (lyricOk) "（含歌词）" else "（歌词获取失败）") else ""
                } else "《$title》下载失败"
            }
            kotlinx.coroutines.delay(3000)
            downloadMessage = null
        }
    }

    // 唱片旋转：播放时匀速推进（20s/圈），暂停时协程退出、角度冻结（不归零、不耗电）
    // 替代原 rememberInfiniteTransition 永动方案（暂停时仍每帧求值，纯耗电）
    var spinAngle by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(state.isPlaying) {
        if (state.isPlaying) {
            while (isActive) {
                spinAngle = (spinAngle + 360f / 20_000f * 16f) % 360f
                kotlinx.coroutines.delay(16)
            }
        }
    }
    // 【视觉】封面取色：封面加载后由 AudioSection 回传真实主色/辅色，背景渐变/光斑/唱片/进度条全部跟随封面；
    // 未取到时回退到基于 key 的固定配色。两色都做 600ms 平滑过渡，切歌换色不跳变。
    var extractedCoverColors by remember(state.uri) { mutableStateOf<Pair<Color, Color>?>(null) }
    val fallbackCoverColors = remember(effectiveUri, state.coverUrl) {
        musicAccentPalette(state.coverUrl.ifBlank { effectiveUri?.toString().orEmpty() })
    }
    val rawCoverColors = extractedCoverColors ?: fallbackCoverColors
    val animatedCoverFirst by animateColorAsState(rawCoverColors.first, tween(600), label = "coverColorFirst")
    val animatedCoverSecond by animateColorAsState(rawCoverColors.second, tween(600), label = "coverColorSecond")
    val coverColors = Pair(animatedCoverFirst, animatedCoverSecond)

    LaunchedEffect(playMode) {
        MusicPlaybackPreferences.savePlayMode(context, playModeName)
        when (playMode) {
            PlayMode.SEQUENCE -> {
                container.media.player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ALL
                container.media.player.shuffleModeEnabled = false
            }
            PlayMode.SINGLE -> {
                container.media.player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
                container.media.player.shuffleModeEnabled = false
            }
            PlayMode.SHUFFLE -> {
                container.media.player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ALL
                container.media.player.shuffleModeEnabled = true
            }
        }
    }

    val progress = if (state.durationMs > 0L) com.toolbox.allinone.ui.animation.safeProgress(state.positionMs.toFloat() / state.durationMs.toFloat()) else 0f
    val animatedProgress by animateFloatAsState(progress, label = "playerProgress")
    val voyagePlayer = MusicThemeState.isVoyage()
    val playerInk = if (voyagePlayer) MusicVoyage.Cream else Color.White
    val playerMuted = playerInk.copy(alpha = 0.72f)

    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (voyagePlayer) {
                    MusicVoyage.playerBrush(coverColors.first, LocalThemeDark.current)
                } else {
                    Brush.verticalGradient(
                        0f to coverColors.first.copy(alpha = 0.38f),
                        0.35f to Color(0xFF1A1A1A),
                        1f to Color(0xFF0D0D0D)
                    )
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.radialGradient(
                        listOf(coverColors.first.copy(alpha = 0.25f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(500f, 0f),
                        radius = 600f
                    )
                )
        )

        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左右工具区等宽，标题保持屏幕几何居中；歌曲信息与分享不挤压标题。
                Box(Modifier.width(96.dp), contentAlignment = Alignment.CenterStart) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.Default.KeyboardArrowDown, "收起",
                            modifier = Modifier.size(30.dp),
                            tint = if (voyagePlayer) MusicVoyage.Cream else Color.White,
                        )
                    }
                }
                Text(
                    if (isVideo) "视频播放" else if (voyagePlayer) "正在聆听" else "正在播放",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = if (voyagePlayer) MusicVoyage.DisplayFamily else FontFamily.Default,
                    color = playerMuted,
                )
                Row(Modifier.width(96.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showTrackInfo = true }) {
                        Icon(
                            Icons.Default.Info, "歌曲信息",
                            modifier = Modifier.size(20.dp),
                            tint = if (voyagePlayer) MusicVoyage.Cream.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.9f),
                        )
                    }
                    IconButton(onClick = {
                        runCatching {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = state.mimeType.ifBlank { "*/*" }
                                putExtra(Intent.EXTRA_STREAM, state.uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "分享文件"))
                        }
                    }) {
                        Icon(
                            Icons.Default.Share, "分享",
                            modifier = Modifier.size(22.dp),
                            tint = if (voyagePlayer) MusicVoyage.Cream.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            if (isVideo) {
                VideoSection(state, container, animatedProgress, navController, context)
            } else {
                // 内容自适应：不足一屏时垂直居中（Box contentAlignment + wrapContentHeight），超出时可滚动（verticalScroll）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                    AudioSection(
                        state = state,
                    container = container,
                    animatedProgress = animatedProgress,
                    coverColors = coverColors,
                    onCoverExtracted = { extractedCoverColors = it },
                    spinAngle = spinAngle,
                    playMode = playMode,
                    playModeName = playModeName,
                    sleepActiveMinutes = sleepActiveMinutes,
                    favorite = favorite,
                    onModeClick = {
                        playModeName = when (playMode) {
                            PlayMode.SEQUENCE -> "single"
                            PlayMode.SINGLE -> "shuffle"
                            PlayMode.SHUFFLE -> "sequence"
                        }
                        MusicPlaybackPreferences.savePlayMode(context, playModeName)
                        // 【提示】播放模式切换反馈（顺序/单曲/随机）
                        downloadMessage = "播放模式：${when (playModeName) { "single" -> "单曲循环"; "shuffle" -> "随机播放"; else -> "顺序播放" }}"
                        scope.launch {
                            kotlinx.coroutines.delay(2500)
                            downloadMessage = null
                        }
                    },
                    onToggleFavorite = { toggleFavorite() },
                    onShowLyrics = { showLyrics = true },
                    onShowTimer = { showTimer = true },
                    onShowQueue = { showQueue = true },
                    gestureFeedback = gestureFeedback,
                    onGestureFeedback = { gestureFeedback = it },
                    onShare = {
                        runCatching {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = state.mimeType.ifBlank { "*/*" }
                                putExtra(Intent.EXTRA_STREAM, state.uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "分享文件"))
                        }
                    },
                        onShowAdjust = { showAdjust = true }
                    )
                    }
                }
            }

            // 自动重取链由 Repository 内部完成，这里只展示最终错误（成功则自然恢复播放）
            state.errorMessage?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            downloadMessage?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(10.dp))
        }

        // 左右边缘手势条：MXPlayer 式全局亮度/音量调节。竖向收窄到中段 62% 高（上下各留 ~19%），
        // 避开顶栏返回键与底部胶囊行；横向滑动让位系统返回手势
        EdgeGestureStrip(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(EDGE_GESTURE_WIDTH)
                .fillMaxHeight(0.62f),
            type = 2,
            context = context,
            onFeedback = { gestureFeedback = it },
        )
        EdgeGestureStrip(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(EDGE_GESTURE_WIDTH)
                .fillMaxHeight(0.62f),
            type = 3,
            context = context,
            onFeedback = { gestureFeedback = it },
        )
    }
    } // 关 MaterialTheme（播放页独立音乐配色）

    if (showLyrics) {
        // 全屏歌词覆盖层：替代底部弹窗，不挤压播放页 UI
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (MusicThemeState.isVoyage()) Color(0xFF120E0B) else Color(0xFF0D0D0D))
        ) {
            LyricsPage(
                state = state,
                audioUri = effectiveUri ?: state.uri!!,
                reloadTick = lyricReloadTick,
                onSeek = { container.media.seekTo(it) },
                onBack = { showLyrics = false },
                onInfo = { lyricInfo = it },
                onMatched = { hit ->
                    // 歌词匹配项只用于封面补全；音源/音质必须保持实际取链结果，不能被歌词平台覆盖。
                    container.media.updateCurrentMeta(coverUrl = hit.coverUrl)
                }
            )
        }
    }
    if (showQueue) {
        QueueSheet(
            queue = state.queue,
            currentIndex = state.queueIndex,
            onSelect = { index ->
                container.media.seekToQueueIndex(index)
                container.media.play()
                showQueue = false
                // 【提示】切换队列曲目反馈
                val q = state.queue.getOrNull(index)
                downloadMessage = "已切换到：${q?.title ?: "第 ${index + 1} 首"}"
                scope.launch {
                    kotlinx.coroutines.delay(2000)
                    downloadMessage = null
                }
            },
            onMove = { from, to ->
                container.media.reorderQueue(from, to)
                // 【提示】调序反馈（已操作即提示，无需等结果）
                downloadMessage = "已调整播放顺序"
                scope.launch {
                    kotlinx.coroutines.delay(1500)
                    downloadMessage = null
                }
            },
            onClear = {
                container.media.stop()
                showQueue = false
                downloadMessage = "播放队列已清空"
            },
            onRemove = { index ->
                container.media.removeQueueAt(index)
                // 【提示】移除反馈
                downloadMessage = "已从队列移除"
                scope.launch {
                    kotlinx.coroutines.delay(1500)
                    downloadMessage = null
                }
            },
            onDismiss = { showQueue = false }
        )
    }
    if (showTrackInfo) {
        TrackInfoSheet(
            state = state,
            lyricInfo = lyricInfo,
            onDismiss = { showTrackInfo = false },
            onSaveMetadata = { edit ->
                container.media.updateCurrentIdentity(
                    title = edit.title,
                    artist = edit.artist,
                    album = edit.album,
                    coverUrl = edit.coverUri,
                    albumArtist = edit.albumArtist,
                    year = edit.year,
                    genre = edit.genre,
                    trackNumber = edit.trackNumber,
                    composer = edit.composer,
                )
            },
        )
    }

    // ── 播放页下载音质选择弹窗（对齐发现页/歌单详情页） ──
    if (downloadTargetId != 0L) {
        MusicLog.d("download", "播放页 AlertDialog 进入渲染分支 id=$downloadTargetId title=$downloadTargetTitle")
        AlertDialog(
            onDismissRequest = { downloadTargetId = 0L },
            title = { Text("下载《${downloadTargetTitle}》") },
            text = {
                Column {
                    Text("选择音质：", style = MaterialTheme.typography.labelLarge)
                    listOf("128k", "320k", "flac").forEach { q ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable { downloadQuality = q }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (downloadQuality == q) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                null,
                                tint = if (downloadQuality == q) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(q, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("下载到文件夹：", style = MaterialTheme.typography.labelLarge)
                    // 【下载目录·文件管理应用选择】点击弹出系统文件管理器选目录（SAF 持久授权）
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { chooseDownloadDir.launch(null) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            downloadDirName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (downloadDirUri != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.Default.KeyboardArrowRight, "选择文件夹", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    // 【同时下载歌词】音频下载成功后拉歌词写同名 .lrc（MediaStore 公共目录，始终可勾选）
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { downloadLyric = !downloadLyric }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = downloadLyric,
                            onCheckedChange = { downloadLyric = it },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "同时下载歌词（.lrc）",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = downloadDirUri != null,
                    onClick = {
                        val id = downloadTargetId
                        val title = downloadTargetTitle
                        val artist = downloadTargetArtist
                        downloadTargetId = 0L
                        val dir = downloadDirUri
                        if (id != 0L && dir != null) doDownload(id, title, artist, downloadQuality, dir)
                    },
                ) { Text("下载") }
            },
            dismissButton = { TextButton(onClick = { downloadTargetId = 0L }) { Text("取消") } },
        )
    }
    if (showTimer) {
        TimerSheet(sleepActiveMinutes, onSelect = { minutes ->
                showTimer = false
                applySleep(minutes)
            }, onDismiss = { showTimer = false })
    }
    if (showAdjust) {
        AdjustSheet(
            currentSpeed = state.speed,
            currentSleep = sleepActiveMinutes,
            currentQuality = qualityName,
            currentSource = sourceName,
            currentNetworkMode = networkMode,
            onSpeed = { speed ->
                container.media.setSpeed(speed)
                // 【提示】倍速切换反馈（0.5x-2.0x）
                val label = if (speed > 1.01f) "${speed}x 加速" else if (speed < 0.99f) "${speed}x 减速" else "正常速度"
                downloadMessage = "倍速：$label"
                scope.launch {
                    kotlinx.coroutines.delay(2000)
                    downloadMessage = null
                }
            },
            // 拖动结束才落盘，避免 Slider 每帧写 SharedPreferences。
            onSpeedFinished = { speed -> MusicPlaybackPreferences.saveSpeed(context, speed) },
            onSleep = { minutes -> applySleep(minutes) },
            onQuality = { name ->
                qualityName = name
                MusicPlaybackPreferences.saveQuality(context, name)
                // 音质切换：直连重新取流（本地文件忽略）；失败保持原状
                val songId = state.uri?.let { extractOnlineSongId(context, it) }
                if (songId != null) {
                    val br = MusicPlaybackPreferences.effectiveBr(context, name)
                    val switchToken = mediaSwitchSequence.incrementAndGet()
                    val targetUri = state.uri?.toString().orEmpty()
                    val targetGeneration = state.playbackGeneration
                    scope.launch {
                        // 保持用户所选音源重新取链，并把实际命中的来源/音质写入播放状态。
                        // 强制刷新与普通取链使用独立请求去重键，不能 join 到旧缓存请求。
                        val resolved = MusicApiClient.resolveUrlAnySource(songId, br, sourceName, bypassCache = true)
                        val latest = container.media.state.value
                        if (mediaSwitchSequence.get() != switchToken || latest.uri?.toString() != targetUri ||
                            latest.playbackGeneration != targetGeneration
                        ) return@launch
                        if (resolved != null) {
                            MusicApiClient.rememberUrlSongId(context, resolved.url, songId)
                            container.media.replaceCurrentMediaSource(
                                uriString = resolved.url,
                                mimeType = guessAudioMimeType(resolved.url),
                                // 取链等待期间用户可能拖动进度或主动暂停；以提交瞬间的状态为准。
                                positionMs = latest.positionMs.coerceAtLeast(0L),
                                playbackSource = resolved.source,
                                playbackQuality = resolved.quality,
                            )
                            if (latest.isPlaying) container.media.play() else container.media.pause()
                            val switchMessage = "已切换音质：${resolved.quality}"
                            downloadMessage = switchMessage
                            kotlinx.coroutines.delay(2500)
                            if (downloadMessage == switchMessage) downloadMessage = null
                        } else {
                            // 【提示】音质切换失败不再静默
                            val switchMessage = "切换音质失败：暂时无法获取 $name 音质的播放地址，已保持当前播放"
                            downloadMessage = switchMessage
                            kotlinx.coroutines.delay(3500)
                            if (downloadMessage == switchMessage) downloadMessage = null
                        }
                    }
                }
            },
            onNetworkMode = { mode ->
                networkMode = mode
                MusicPlaybackPreferences.saveNetworkMode(context, mode)
                // 【提示】网络模式切换反馈（智能/省流/仅Wi-Fi 影响后续取链策略）
                downloadMessage = "网络模式已切换：$mode"
                scope.launch {
                    kotlinx.coroutines.delay(2500)
                    downloadMessage = null
                }
            },
            onNotificationPermission = {
                // Android 13+ 通知权限：未授权 → 弹系统授权框；拒绝过/已授权 → 跳应用设置页
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    runCatching {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            setData(Uri.parse("package:${context.packageName}"))
                        }
                        context.startActivity(intent)
                    }
                }
            },
            onSource = { name ->
                sourceName = name
                MusicPlaybackPreferences.saveSource(context, name)
                // 音源切换：强制按所选音源重新取链（自动=按策略；指定=只走该平台）
                val songId = state.uri?.let { extractOnlineSongId(context, it) }
                if (songId != null) {
                    val br = MusicPlaybackPreferences.effectiveBr(context, qualityName)
                    val switchToken = mediaSwitchSequence.incrementAndGet()
                    val targetUri = state.uri?.toString().orEmpty()
                    val targetGeneration = state.playbackGeneration
                    scope.launch {
                        // 切源强制刷新：旧歌曲的慢结果不得覆盖用户已经切换的新歌曲。
                        val resolved = MusicApiClient.resolveUrlAnySource(songId, br, name, bypassCache = true)
                        val latest = container.media.state.value
                        if (mediaSwitchSequence.get() != switchToken || latest.uri?.toString() != targetUri ||
                            latest.playbackGeneration != targetGeneration
                        ) return@launch
                        if (resolved != null) {
                            MusicApiClient.rememberUrlSongId(context, resolved.url, songId)
                            container.media.replaceCurrentMediaSource(
                                uriString = resolved.url,
                                mimeType = guessAudioMimeType(resolved.url),
                                // 取链等待期间用户可能拖动进度或主动暂停；以提交瞬间的状态为准。
                                positionMs = latest.positionMs.coerceAtLeast(0L),
                                playbackSource = resolved.source,
                                playbackQuality = resolved.quality,
                            )
                            if (latest.isPlaying) container.media.play() else container.media.pause()
                            val switchMessage = "已切换音源：${MusicPlaybackResolver.platformLabel(resolved.source)}"
                            downloadMessage = switchMessage
                            kotlinx.coroutines.delay(2500)
                            if (downloadMessage == switchMessage) downloadMessage = null
                        } else {
                            // 【提示】切换失败不再静默：明确告知用户该音源暂不可用
                            val switchMessage = "切换音源失败：《${state.title.ifBlank { "当前歌曲" }}》暂时没有可用的${MusicPlaybackResolver.platformLabel(name)}音源，已自动尝试其它音源"
                            downloadMessage = switchMessage
                            kotlinx.coroutines.delay(3500)
                            if (downloadMessage == switchMessage) downloadMessage = null
                        }
                    }
                }
            },
            onDownload = { showAdjust = false; requestDownload() },
            onClearCache = {
                MusicUrlCache.clear(context)
                MusicLyricsCache.clear()
                // 【提示】清空缓存反馈（URL 缓存 + 歌词缓存，可能影响已缓存歌曲的秒开）
                downloadMessage = "播放地址与歌词缓存已清空"
                scope.launch {
                    kotlinx.coroutines.delay(2500)
                    downloadMessage = null
                }
            },
            onRematchLyric = {
                showAdjust = false
                lyricReloadTick++
                showLyrics = true
                // 【提示】重新匹配歌词反馈
                downloadMessage = "正在重新匹配歌词…"
                scope.launch {
                    kotlinx.coroutines.delay(2000)
                    downloadMessage = null
                }
            },
            onClearLyricBinding = {
                state.uri?.let { MusicLyricBinding.unbind(context, it) }
                showAdjust = false
                lyricReloadTick++
                showLyrics = true
                downloadMessage = "已解除本地歌词绑定，重新走同名/在线歌词"
                scope.launch {
                    kotlinx.coroutines.delay(2200)
                    downloadMessage = null
                }
            },
            onDismiss = { showAdjust = false }
        )
    }
}

/**
 * 播放器歌曲信息面板：展示实际播放结果而不是用户偏好，并避免暴露带签名的完整 URL。
 * 适配在线/本地文件、未知时长及单曲/队列播放。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackInfoSheet(
    state: MediaPlaybackState,
    lyricInfo: LyricInfo,
    onDismiss: () -> Unit,
    onSaveMetadata: (MusicMetadataOverrides.Edit) -> Unit = {},
) {
    val context = LocalContext.current
    val uri = state.uri
    val isOnline = uri?.scheme.equals("http", ignoreCase = true) || uri?.scheme.equals("https", ignoreCase = true)
    val isLocal = uri != null && !isOnline
    val source = when {
        !state.playbackSource.isBlank() -> state.playbackSource
        isOnline -> uri?.let { MusicApiClient.sourceLabelForUrl(context, it.toString()) }.orEmpty().ifBlank { "在线音源（未记录）" }
        else -> "本地文件"
    }
    val quality = state.playbackQuality.ifBlank {
        if (isOnline) "音质未记录" else "本地音频"
    }
    val phase = when (state.phase) {
        MusicPlaybackPhase.IDLE -> "待机"
        MusicPlaybackPhase.PREPARING -> "准备播放"
        MusicPlaybackPhase.BUFFERING -> "缓冲中"
        MusicPlaybackPhase.PLAYING -> "正在播放"
        MusicPlaybackPhase.PAUSED -> "已暂停"
        MusicPlaybackPhase.COMPLETED -> "播放完成"
        MusicPlaybackPhase.ERROR -> "播放失败"
    }
    val host = if (isOnline) uri?.host?.takeIf { it.isNotBlank() } ?: "未知主机" else "设备本地存储"
    val format = state.mimeType.takeIf { it.isNotBlank() && !it.endsWith("/*") }
        ?: uri?.lastPathSegment?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT)
        ?: "未知格式"
    val queuePosition = if (state.queue.isNotEmpty() && state.queueIndex in state.queue.indices) {
        "${state.queueIndex + 1} / ${state.queue.size} 首"
    } else "单曲播放"
    val effectiveQuality = MusicNetworkPolicy.effectiveQuality(context, MusicPlaybackPreferences.qualityName(context))
    val estimatedTraffic = MusicNetworkPolicy.estimatedMbPerHour(effectiveQuality)
    val bufferedText = if (state.durationMs > 0L && state.bufferedPositionMs > 0L) {
        val pct = (state.bufferedPositionMs.toFloat() / state.durationMs.toFloat() * 100f)
            .roundToInt().coerceIn(0, 100)
        "${formatMs(state.bufferedPositionMs)} · $pct%"
    } else "—"
    val remainingText = if (state.durationMs > 0L) {
        formatMs((state.durationMs - state.positionMs).coerceAtLeast(0L))
    } else "—"
    val nextTitle = state.queue.getOrNull(state.queueIndex + 1)?.title?.takeIf { it.isNotBlank() }
    var sourceHealth by remember(source) {
        mutableStateOf(MusicSourceHealthManager.Stats(source = source))
    }
    LaunchedEffect(source) {
        sourceHealth = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            MusicSourceHealthManager.load(context, source)
        }
    }
    val healthText = if (sourceHealth.success + sourceHealth.failure == 0) {
        "暂无样本"
    } else {
        "成功 ${sourceHealth.success} / 失败 ${sourceHealth.failure}" +
            (sourceHealth.avgLatencyMs.takeIf { it > 0L }?.let { " · 平均 ${it}ms" } ?: "")
    }
    val apiMode = if (MusicApiClient.isDirectMode()) "网易云直连" else "代理 · ${MusicApiClient.activeBase().hostLabel()}"
    val tech = state.technicalInfo
    val tags = state.tagInfo
    var section by rememberSaveable { mutableStateOf("概览") }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editTitle by remember { mutableStateOf("") }
    var editArtist by remember { mutableStateOf("") }
    var editAlbum by remember { mutableStateOf("") }
    var editAlbumArtist by remember { mutableStateOf("") }
    var editYear by remember { mutableStateOf("") }
    var editGenre by remember { mutableStateOf("") }
    var editTrackNumber by remember { mutableStateOf("") }
    var editComposer by remember { mutableStateOf("") }
    var editCoverUri by remember { mutableStateOf("") }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    picked, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            editCoverUri = picked.toString()
        }
    }
    LaunchedEffect(showEditor, uri) {
        if (showEditor && uri != null) {
            val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                MusicMetadataOverrides.load(context, uri)
            }
            editTitle = loaded?.title?.takeIf { it.isNotBlank() } ?: state.title
            editArtist = loaded?.artist?.takeIf { it.isNotBlank() } ?: state.artist
            editAlbum = loaded?.album?.takeIf { it.isNotBlank() } ?: state.album
            editAlbumArtist = loaded?.albumArtist?.takeIf { it.isNotBlank() } ?: tags.albumArtist
            editYear = loaded?.year?.takeIf { it.isNotBlank() } ?: tags.year
            editGenre = loaded?.genre?.takeIf { it.isNotBlank() } ?: tags.genre
            editTrackNumber = loaded?.trackNumber?.takeIf { it.isNotBlank() } ?: tags.trackNumber
            editComposer = loaded?.composer?.takeIf { it.isNotBlank() } ?: tags.composer
            editCoverUri = loaded?.coverUri.orEmpty()
        }
    }

    fun bitrateText(): String = when {
        tech.bitrateKbps > 0 -> "${tech.bitrateKbps} kbps"
        !isOnline && tech.fileSizeBytes > 0L && state.durationMs > 0L -> {
            val estimated = (tech.fileSizeBytes * 8L / state.durationMs).toInt().coerceAtLeast(1)
            "约 $estimated kbps（按文件大小/时长估算）"
        }
        isOnline -> "在线流未返回"
        else -> "—"
    }
    fun sampleText(): String = if (tech.sampleRateHz > 0) String.format(Locale.getDefault(), "%.1f kHz", tech.sampleRateHz / 1000f) else "—"
    fun channelsText(): String = when (tech.channels) {
        0 -> "—"
        1 -> "1（单声道）"
        2 -> "2（立体声）"
        else -> "${tech.channels} 声道"
    }
    fun sizeText(): String = when {
        tech.fileSizeBytes <= 0L -> "—"
        tech.fileSizeBytes >= 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", tech.fileSizeBytes / 1024f / 1024f)
        else -> String.format(Locale.getDefault(), "%.0f KB", tech.fileSizeBytes / 1024f)
    }
    fun tagText(value: String): String = value.ifBlank { "未写入" }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongCoverImage(
                    uri = state.uri,
                    coverUrl = state.coverUrl,
                    size = 72.dp,
                    title = state.title,
                    artist = state.artist,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("歌曲信息", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        state.title.ifBlank { "未命名音乐" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOf(state.artist, state.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "艺术家 / 专辑信息暂缺" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("概览" to "概览", "音质" to "音质", "来源" to "来源", "歌词" to "歌词").forEach { (id, label) ->
                    FilterChip(
                        selected = section == id,
                        onClick = { section = id },
                        label = { Text(label) },
                    )
                }
            }
            if (isLocal) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showEditor = true }) {
                        Text("编辑歌曲信息")
                    }
                }
            }
            when (section) {
                "音质" -> {
                    TrackInfoCard("实际播放") {
                        TrackInfoRow("实际音质", quality)
                        TrackInfoRow("请求音质", state.requestedQuality.ifBlank { "未记录" })
                        TrackInfoRow("回退原因", state.qualityFallbackReason.ifBlank { "未发生音质回退" })
                        TrackInfoRow("实测码率", bitrateText())
                        TrackInfoRow("采样率", sampleText())
                        TrackInfoRow("声道", channelsText())
                        TrackInfoRow("位深", if (tech.bitDepth > 0) "${tech.bitDepth} bit" else "—")
                        TrackInfoRow("编码", tech.codec.ifBlank { if (isOnline) "在线流未返回" else "—" })
                    }
                    TrackInfoCard("文件") {
                        TrackInfoRow("媒体格式", format)
                        TrackInfoRow("文件大小", sizeText())
                        TrackInfoRow("时长", if (state.durationMs > 0L) formatMs(state.durationMs) else "—")
                    }
                }
                "来源" -> {
                    TrackInfoCard("链接") {
                        TrackInfoRow("实际音源", source)
                        TrackInfoRow("取链方式", state.sourceLinkNote.ifBlank { if (isOnline) "音源未返回链接有效期" else "本地文件" })
                        if (isOnline) TrackInfoRow("接口模式", apiMode)
                        TrackInfoRow("来源主机", host)
                        TrackInfoRow("音源健康", healthText)
                        TrackInfoRow("网络与流量", "${MusicNetworkPolicy.label(context)} · 约 $estimatedTraffic MB/小时")
                    }
                    if (isOnline) {
                        Text(
                            "链接有效期优先读取音源返回的 expires/expire 参数；无法解析时显示“未返回有效期”，不展示完整播放地址和签名参数。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                "歌词" -> {
                    TrackInfoCard("歌词来源") {
                        TrackInfoRow("来源", lyricInfo.source.ifBlank { "未加载" })
                        TrackInfoRow("匹配方式", lyricInfo.detail.ifBlank { "打开歌词页后显示" })
                        TrackInfoRow("时间偏移", "${if (lyricInfo.offsetMs > 0) "+" else ""}${String.format(Locale.getDefault(), "%.1f", lyricInfo.offsetMs / 1000f)} s")
                    }
                    Text(
                        "歌词页支持本地 .lrc/.qrc/.krc、内嵌歌词、在线精确/相似匹配和 LrcLib 兜底；偏移可在歌词页用 -0.2s / +0.2s 校准。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    TrackInfoCard("播放状态") {
                        TrackInfoRow("状态", phase)
                        TrackInfoRow("播放进度", "${formatMs(state.positionMs)} / ${formatMs(state.durationMs)}")
                        TrackInfoRow("缓冲进度", bufferedText)
                        TrackInfoRow("剩余时长", remainingText)
                        TrackInfoRow("下一首", nextTitle ?: if (state.queue.isEmpty()) "单曲播放" else "队列末尾")
                        TrackInfoRow("播放队列", queuePosition)
                        TrackInfoRow("倍速", String.format(Locale.getDefault(), "%.1fx", state.speed))
                    }
                    TrackInfoCard("音乐标签") {
                        TrackInfoRow("专辑", state.album.ifBlank { "未写入" })
                        TrackInfoRow("专辑艺术家", tagText(tags.albumArtist))
                        TrackInfoRow("年份", tagText(tags.year))
                        TrackInfoRow("曲风", tagText(tags.genre))
                        TrackInfoRow("曲目编号", tagText(tags.trackNumber))
                        TrackInfoRow("作曲", tagText(tags.composer))
                    }
                    TrackInfoCard("文件") {
                        TrackInfoRow("媒体格式", format)
                        TrackInfoRow("文件大小", sizeText())
                        TrackInfoRow("来源主机", host)
                    }
                    if (!state.errorMessage.isNullOrBlank()) {
                        Text(
                            "播放提示：${state.errorMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text("编辑歌曲信息") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "只修改本机显示，不写入音频文件；留空表示沿用原值。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SongCoverImage(
                            uri = state.uri,
                            coverUrl = editCoverUri.ifBlank { state.coverUrl },
                            size = 56.dp,
                            title = editTitle,
                            artist = editArtist,
                        )
                        Column(Modifier.weight(1f)) {
                            TextButton(
                                onClick = { coverPicker.launch(arrayOf("image/*")) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(if (editCoverUri.isBlank()) "选择封面" else "更换封面")
                            }
                            Text(
                                if (editCoverUri.isBlank()) "当前使用内嵌/联网封面" else "已选择自定义封面",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("标题") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editArtist,
                        onValueChange = { editArtist = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("歌手") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editAlbum,
                        onValueChange = { editAlbum = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("专辑") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editAlbumArtist,
                        onValueChange = { editAlbumArtist = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("专辑艺术家") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editYear,
                        onValueChange = { editYear = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("年份") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editGenre,
                        onValueChange = { editGenre = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("曲风") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editTrackNumber,
                        onValueChange = { editTrackNumber = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("曲目编号") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = editComposer,
                        onValueChange = { editComposer = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("作曲") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveMetadata(
                            MusicMetadataOverrides.Edit(
                                title = editTitle,
                                artist = editArtist,
                                album = editAlbum,
                                coverUri = editCoverUri,
                                albumArtist = editAlbumArtist,
                                year = editYear,
                                genre = editGenre,
                                trackNumber = editTrackNumber,
                                composer = editComposer,
                            )
                        )
                        showEditor = false
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun TrackInfoCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

private fun String.hostLabel(): String =
    runCatching { Uri.parse(this).host }.getOrNull().orEmpty().ifBlank { this }

@Composable
private fun TrackInfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            label,
            modifier = Modifier.width(92.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value.ifBlank { "—" },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ===== 视频区 =====
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.VideoSection(
    state: com.toolbox.allinone.media.MediaPlaybackState,
    container: com.toolbox.allinone.core.AppContainer,
    animatedProgress: Float,
    navController: NavController,
    context: Context
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black)
    ) {
        if (state.uri != null) {
            AndroidView(
                factory = { PlayerView(it) },
                update = { view ->
                    view.player = container.media.player
                    view.useController = true
                    view.controllerShowTimeoutMs = 3000
                    view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    if (state.durationMs > 0L) {
        // 进度条左右留 SLIDER_HORIZONTAL_PADDING（≥ EDGE_GESTURE_WIDTH + 8dp），
        // 避开边缘手势条（音量/亮度）的触发区，确保 thumb 全程可拖
        Slider(value = animatedProgress, onValueChange = { container.media.seekTo((it * state.durationMs).toLong()) }, modifier = Modifier.fillMaxWidth().padding(horizontal = SLIDER_HORIZONTAL_PADDING))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // Round12：时间标签统一白字体系（播放器背景写死深色，与系统主题无关）
            Text(formatMs(state.positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = SecondaryTextAlpha))
            Text(formatMs(state.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = SecondaryTextAlpha))
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = { container.media.seekTo(state.positionMs - 10_000L) }, modifier = Modifier.size(50.dp)) {
            Icon(Icons.Default.FastRewind, "后退10秒", modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(26.dp))
        Box(
            modifier = Modifier.size(66.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            IconButton(onClick = { container.media.toggle() }) {
                Icon(
                    if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    if (state.isPlaying) "暂停" else "播放",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.width(26.dp))
        IconButton(onClick = { container.media.seekTo(state.positionMs + 10_000L) }, modifier = Modifier.size(50.dp)) {
            Icon(Icons.Default.FastForward, "前进10秒", modifier = Modifier.size(28.dp))
        }
    }
    Spacer(Modifier.height(20.dp))
}

// ===== 音频区：旋转封面 + 控制 =====
@Composable
private fun AudioSection(
    state: com.toolbox.allinone.media.MediaPlaybackState,
    container: com.toolbox.allinone.core.AppContainer,
    animatedProgress: Float,
    coverColors: Pair<Color, Color>,
    /** 封面加载完成后回传采样到的真实主色/辅色（供背景/进度条换色） */
    onCoverExtracted: (Pair<Color, Color>) -> Unit = {},
    spinAngle: Float,
    playMode: PlayMode,
    playModeName: String,
    sleepActiveMinutes: Int,
    favorite: Boolean,
    onModeClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowLyrics: () -> Unit,
    onShowTimer: () -> Unit,
    onShowQueue: () -> Unit,
    gestureFeedback: GestureFeedback?,
    onGestureFeedback: (GestureFeedback?) -> Unit,
    onShare: () -> Unit,
    onShowAdjust: () -> Unit
) {
    val context = LocalContext.current
    var coverBitmap by remember(state.uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    // 暂停时冻结唱片角度（不归零，避免瞬间跳回 0°）；播放时继续用 spinAngle
    // 注：spinAngle 已由 LaunchedEffect(isPlaying) 驱动——暂停时协程退出、角度冻结，不再持续耗电
    var pausedRotation by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) pausedRotation = spinAngle
    }
    // 在线歌曲封面：优先用当前队列项携带的 coverUrl（列表加载的封面，直接复用，不依赖 url 反查）。
    // 队列为空或 coverUrl 为空时，回退到 url 反查（coverUrlFor）。
    val queueCover = state.queue.getOrNull(state.queueIndex)?.coverUrl?.takeIf { it.startsWith("http") }
    // 封面 URL 快速路径只做纯内存计算；URL 反查（可能触发网络请求）一律在 IO 线程执行，
    // 避免 remember{} 在组合期（主线程）发起阻塞网络导致 ANR。
    val quickCover = state.coverUrl.takeIf { it.startsWith("http") } ?: queueCover
    LaunchedEffect(state.uri, quickCover) {
        val target = state.uri
        val loaded: android.graphics.Bitmap? = if (target == null) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { AudioMetadataExtractor.readEmbeddedCover(context, target) }.getOrNull()
                ?: fetchCoverPublic(
                    context,
                    target,
                    quickCover ?: runCatching {
                        com.toolbox.allinone.media.MusicApiClient.coverUrlFor(context, target.toString())
                    }.getOrNull(),
                )
                // 【B3】本地歌封面兜底：读内嵌封面失败、无在线 coverUrl 时，
                // 按「歌手|标题」联网搜封面 URL 并加载为 Bitmap（与列表 SongCoverImage 同款逻辑），
                // 否则播放页对无内嵌封面的本地歌永远出不来封面。
                ?: (if (MusicNetworkPolicy.canUseOnline(context)) runCatching {
                    val t = state.title.ifBlank { "" }
                    if (t.isNotBlank()) {
                        com.toolbox.allinone.media.LocalCoverResolver.coverFor(context, t, state.artist)
                    } else null
                }.getOrNull() else null)?.let { url ->
                    if (!url.isNullOrBlank()) fetchCoverPublic(context, target, url) else null
                }
        }
        coverBitmap = loaded
        // 【视觉】封面取色：加载完成后一次性采样主/辅色回传（24×24 采样，开销可忽略）
        if (loaded != null) {
            val paletteKey = state.coverUrl.ifBlank { state.uri?.toString().orEmpty() }
            MusicCoverPalette.extract(loaded, paletteKey)?.let { onCoverExtracted(it) }
        }
    }
    Box(
        modifier = Modifier
            .size(CoverSize)
            // 【视觉】封面主色光晕：垫在唱片后方的径向柔光（放在 clip 之前才不会被裁进圆内）
            .musicGlow(coverColors.first, glowAlpha = 0.32f)
            .graphicsLayer { rotationZ = if (state.isPlaying) spinAngle else pausedRotation }
            .shadow(28.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(coverColors.second, coverColors.first, coverColors.second)))
            // 【动效】主题签名：暖纸墨色呼吸 / 玻璃扫光；暂停时完全静止
            .qfAlbumPresence(state.isPlaying, coverColors.first)
            .pointerInput(state.uri, state.durationMs) {
                // 手势方向锁定：一次拖动只执行一种操作（进度/亮度/音量），避免互相干扰
                var dragMode = 0 // 0=未锁定 1=进度 2=亮度 3=音量
                var startPosition = 0L
                var startBrightness = 0.5f
                var startVolume = 0
                var maxVol = 1
                var totalX = 0f
                var totalY = 0f
                detectDragGestures(
                    onDragStart = { startOffset ->
                        dragMode = 0
                        totalX = 0f
                        totalY = 0f
                        startPosition = state.positionMs
                        // 记录起点值，拖动中基于起点+位移（避免累加失控）
                        val activity = context.findActivity()
                        val cur = activity?.window?.attributes?.screenBrightness
                        startBrightness = if (cur != null && cur in 0.05f..1f) cur else 0.5f
                        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                        startVolume = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                        maxVol = am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        totalX += amount.x
                        totalY += amount.y
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        if (dragMode == 0) {
                            val lockThreshold = 10.dp.toPx()
                            when {
                                abs(totalX) > abs(totalY) && abs(totalX) > lockThreshold -> dragMode = 1
                                abs(totalY) > abs(totalX) && abs(totalY) > lockThreshold ->
                                    dragMode = if (change.position.x < w / 2f) 2 else 3
                            }
                        }
                        when (dragMode) {
                            1 -> {
                                // 进度：起始位置 + 累计位移比例，目标值夹在有效区间
                                if (state.durationMs > 0L) {
                                    val target = (startPosition + (totalX / w * state.durationMs).toLong())
                                        .coerceIn(0L, state.durationMs)
                                    container.media.seekTo(target)
                                    val progress = (target.toFloat() / state.durationMs).coerceIn(0f, 1f)
                                    onGestureFeedback(GestureFeedback(1, "进度", progress, "${formatMs(target)} / ${formatMs(state.durationMs)}"))
                                }
                            }
                            2 -> {
                                // 亮度：左侧垂直滑动。目标 = 起点 - 位移比例（上滑变亮）
                                val next = (startBrightness - totalY / h).coerceIn(0.05f, 1f)
                                setWindowBrightness(context, next)
                                onGestureFeedback(GestureFeedback(2, "亮度", next, "${(next * 100).roundToInt()}%"))
                            }
                            3 -> {
                                // 音量：右侧垂直滑动。目标 = 起点 - 位移比例*档位（上滑变大）
                                val next = (startVolume - (totalY / h * maxVol).roundToInt()).coerceIn(0, maxVol)
                                setMusicVolume(context, next)
                                onGestureFeedback(GestureFeedback(3, "音量", next.toFloat() / maxVol, "$next / $maxVol"))
                            }
                        }
                    },
                    onDragEnd = { onGestureFeedback(null); dragMode = 0 },
                    onDragCancel = { onGestureFeedback(null); dragMode = 0 }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // 唱片本体：黑胶底盘（深色渐变 + 刻纹）露边，中间内嵌缩小封面
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF3A3A3E),
                            Color(0xFF1A1A1C),
                            Color(0xFF0C0C0E),
                        )
                    )
                )
                .shadow(12.dp, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // 黑胶刻纹：从内到外多圈细环（间距渐变，模拟真实唱片纹路）
            val grooveRatios = listOf(0.28f, 0.36f, 0.44f, 0.52f, 0.60f, 0.68f, 0.76f, 0.84f, 0.92f)
            val coverPx = CoverSize.value
            grooveRatios.forEach { ratio ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding((0.5f * ratio * coverPx).dp)
                        .clip(CircleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.06f), CircleShape)
                )
            }
            // 唱片光泽：上半部高光弧（模拟反光）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                            center = androidx.compose.ui.geometry.Offset(180f, 140f),
                            radius = 420f
                        )
                    )
            )
            // 内圈封面：缩小到唱片 58%（150dp/CoverSize），居中带细金边
            Box(
                modifier = Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .shadow(6.dp, CircleShape)
                    .background(coverColors.second.copy(alpha = 0.6f))
                    // 【视觉】封面加载中：微光扫过占位，不再死板纯色底
                    .shimmer(coverBitmap == null),
                contentAlignment = Alignment.Center
            ) {
                val cover = coverBitmap
                // 【视觉】切歌封面450ms 淡入淡出，不再硬切
                Crossfade(targetState = cover, animationSpec = tween(450), label = "coverFade") { current ->
                    if (current != null) {
                        Image(
                            bitmap = current.asImageBitmap(),
                            contentDescription = "专辑封面",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(64.dp))
                    }
                }
                // 封面内圈细环（唱片内标区）
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.Black.copy(alpha = 0.18f), CircleShape)
                )
            }
            // 唱片中心轴：金属质感小圆点 + 高光
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFE8E8EE), Color(0xFF8A8A94), Color(0xFFD8D8E0)),
                        )
                    )
                    .border(1.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF66666E)))
            }
        }
        // 唱片外沿：金属包边（露出的黑胶外圈更精致）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
        )
        if (state.isPlaying) {
            // 假均衡器条：随 spinAngle 起伏做视觉律动（本轮不接真频谱）
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                repeat(5) { i ->
                    val barHeight = (8 + i * 3 + (if (state.isPlaying) 4f * sin(spinAngle / 12f + i) else 0f)).dp
                    Box(
                        Modifier
                            .size(width = 4.dp, height = barHeight)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }

    // 黑胶唱针：播放时落下、暂停时抬起（文档 4.2 黑胶区）
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
        contentAlignment = Alignment.Center
    ) {
        val needleAngle by animateFloatAsState(
            targetValue = if (state.isPlaying) 0f else -28f,
            animationSpec = androidx.compose.animation.core.tween(280),
            label = "needleAngle"
        )
        Box(
            modifier = Modifier
                .graphicsLayer {
                    rotationZ = needleAngle
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.08f, 0.04f)
                }
                .width(3.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFB0B0B0), Color(0xFF5A5A5A))
                    )
                )
        )
        // 唱针针头：连接唱臂的小圆头
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 12.dp, y = (-18).dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(0xFF3A3A3A))
        )
        // 唱针转轴：固定点
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 14.dp, y = 0.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(Color(0xFF8D8D8D))
        )
    }
    Spacer(Modifier.height(4.dp))

    gestureFeedback?.let { fb ->
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when (fb.type) {
                            2 -> Icons.Default.Brightness6   // 亮度
                            3 -> Icons.Default.VolumeUp      // 音量
                            else -> Icons.Default.DragIndicator // 进度拖动
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(fb.label, color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(6.dp))
                    Text(fb.detail, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { com.toolbox.allinone.ui.animation.safeProgress(fb.progress) },
                    modifier = Modifier.width(120.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f)
                )
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    // Round14 排版层级：歌名升到 titleLarge（22sp）作页面第一视觉焦点；
    // Voyage 样式下改用衬线标题与米白文字，贴近纸面编辑部气质。
    val voyageAudio = MusicThemeState.isVoyage()
    Text(
        text = state.title.ifBlank { "未命名音乐" },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        fontFamily = if (voyageAudio) MusicVoyage.DisplayFamily else FontFamily.Default,
        color = if (voyageAudio) MusicVoyage.Cream else Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(6.dp))
    val infoLine = buildString {
        if (state.artist.isNotBlank()) append(state.artist)
        if (state.album.isNotBlank()) append(if (isNotEmpty()) " · " else "").append(state.album)
    }
    Text(
        text = infoLine.ifBlank { "本地音乐" },
        style = MaterialTheme.typography.bodySmall,
        color = if (voyageAudio) MusicVoyage.CreamMuted else Color.White.copy(alpha = 0.72f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (state.uri?.scheme == "http" || state.uri?.scheme == "https") {
        // 标签唯一可信来源：播放状态里记录的“实际命中”音源/音质（取链结果写入）。
        // 仅在旧数据/未记录时才回退到 URL 反查推断；不再优先展示用户偏好（偏好≠实际出声来源）。
        val sourceLabel = state.playbackSource.takeIf { it.isNotBlank() }
            ?: state.uri?.let { MusicApiClient.sourceLabelForUrl(context, it.toString()) }
            ?: "在线音源"
        val currentQuality = state.playbackQuality.takeIf { it.isNotBlank() }
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerMetaChip(
                text = sourceLabel,
                emphasized = state.phase == MusicPlaybackPhase.PLAYING,
            )
            // 只展示取链实际写入的音质；拿不到就不摆“自动音质”这种伪标签。
            if (currentQuality != null) {
                Spacer(Modifier.width(6.dp))
                PlayerMetaChip(
                    text = currentQuality,
                    emphasized = false,
                )
            }
        }
    }
    // 倍速标签对本地/在线都可见：在线元数据块只覆盖 http(s)，本地音频也必须能看到当前倍速。
    if (state.speed != 1f) {
        Spacer(Modifier.height(4.dp))
        PlayerMetaChip(
            text = String.format(Locale.getDefault(), "%.1fx", state.speed),
            emphasized = true,
        )
    }

    Spacer(Modifier.height(8.dp))
    val phaseText = when (state.phase) {
        MusicPlaybackPhase.PREPARING -> "准备播放"
        MusicPlaybackPhase.BUFFERING -> "缓冲中"
        MusicPlaybackPhase.PLAYING -> "正在播放"
        MusicPlaybackPhase.PAUSED -> "已暂停"
        MusicPlaybackPhase.COMPLETED -> "播放完成"
        MusicPlaybackPhase.ERROR -> "播放失败"
        MusicPlaybackPhase.IDLE -> "待机"
    }
    val phaseColor = if (state.phase == MusicPlaybackPhase.ERROR) MaterialTheme.colorScheme.error else Color.White.copy(alpha = 0.72f)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(phaseText, style = MaterialTheme.typography.labelSmall, color = phaseColor)
    }
    if (state.phase == MusicPlaybackPhase.ERROR && state.uri?.scheme in setOf("http", "https")) {
        Spacer(Modifier.height(6.dp))
        // 【整改】重取链只保留仓库层一处实现（自动恢复与本按钮共用同一计数器、同一套取链逻辑），
        // UI 不再自己另起一套 resolveUrlAnySource + replaceCurrentMediaSource，
        // 否则会与 MediaPlaybackRepository.onPlayerError 的自动恢复并发、互相覆盖播放源。
        var retrying by remember { mutableStateOf(false) }
        val retryScope = rememberCoroutineScope()
        TextButton(
            enabled = !retrying,
            onClick = {
                retrying = true
                container.media.retryOnlineResolve()
                // 取链在仓库层异步进行，UI 只做防抖，避免连点打出多条取链
                retryScope.launch {
                    kotlinx.coroutines.delay(2000)
                    retrying = false
                }
            }
        ) { Text(if (retrying) "正在重新获取…" else "重新获取播放地址") }
    }

    Spacer(Modifier.height(6.dp))
    if (state.durationMs > 0L) {
        // 进度条左右留 SLIDER_HORIZONTAL_PADDING（≥ EDGE_GESTURE_WIDTH + 8dp），
        // 避开边缘手势条（音量/亮度）的触发区，确保 thumb 全程可拖
        // 【视觉】进度条跟随封面主色（激活轨/滑块换色），与背景同源；未激活轨半透明白
        Slider(
            value = animatedProgress,
            onValueChange = { container.media.seekTo((it * state.durationMs).toLong()) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = SLIDER_HORIZONTAL_PADDING),
            colors = SliderDefaults.colors(
                thumbColor = coverColors.first,
                activeTrackColor = coverColors.first,
                inactiveTrackColor = Color.White.copy(alpha = 0.18f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            useCallerColors = true,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(state.positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = SecondaryTextAlpha))
            Text("-${formatMs((state.durationMs - state.positionMs).coerceAtLeast(0L))}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = SecondaryTextAlpha))
        }
    } else {
        Text("准备播放…", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.5f))
    }

    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        IconButton(onClick = onModeClick) {
            val icon = when (playMode) {
                PlayMode.SEQUENCE -> Icons.Default.Repeat
                PlayMode.SINGLE -> Icons.Default.RepeatOne
                PlayMode.SHUFFLE -> Icons.Default.Shuffle
            }
            Icon(icon, "播放模式", tint = if (playMode == PlayMode.SEQUENCE) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
        IconButton(onClick = {
            // 已有 Media3 队列直接上一首；单曲在线/本地则回到当前曲起点。
            if (state.queue.size > 1) container.media.skipToPrevious()
            else container.media.seekTo(0L)
        }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.FastRewind, "上一首", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(30.dp))
        }
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .shadow(12.dp, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            IconButton(onClick = { container.media.toggle() }) {
                Icon(
                    if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    if (state.isPlaying) "暂停" else "播放",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        IconButton(onClick = {
            // 在线音乐：队列尚未补入下一首时现场取链；本地媒体继续走原生队列。
            if (!MusicOnlineQueueCoordinator.requestNext(context, container.media)) {
                container.media.skipToNext()
            }
        }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.FastForward, "下一首", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(30.dp))
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                if (favorite) "取消喜欢" else "喜欢",
                tint = if (favorite) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(26.dp)
            )
        }
    }

    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        BottomAction(Modifier.weight(1f, fill = false), Icons.Default.Notes, "歌词") { onShowLyrics() }
        BottomAction(
            Modifier.weight(1f, fill = false),
            Icons.Default.Bedtime,
            if (sleepActiveMinutes > 0) "定时 ${sleepActiveMinutes}分" else "定时",
        ) { onShowTimer() }
        BottomAction(Modifier.weight(1f, fill = false), Icons.Default.QueueMusic, if (state.queue.isEmpty()) "队列" else "队列 ${state.queue.size}") { onShowQueue() }
        BottomAction(Modifier.weight(1f, fill = false), Icons.Default.MoreVert, "更多") { onShowAdjust() }
    }
    Spacer(Modifier.height(6.dp))
}

// ===== 歌词页（全屏内嵌，左滑/右滑切换，替代原底部弹窗） =====
@Composable
private fun LyricsPage(
    state: MediaPlaybackState,
    audioUri: Uri,
    reloadTick: Int = 0,
    onSeek: (Long) -> Unit,
    onBack: () -> Unit,
    onInfo: (LyricInfo) -> Unit = {},
    onMatched: (OnlineSong) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var translations by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var showRomanization by remember(audioUri) { mutableStateOf(false) }
    var lyricInfo by remember(audioUri) { mutableStateOf(LyricInfo()) }
    var lyricOffsetMs by rememberSaveable(audioUri) { mutableIntStateOf(0) }
    LaunchedEffect(lyricInfo, lyricOffsetMs) {
        onInfo(lyricInfo.copy(offsetMs = lyricOffsetMs))
    }

    // One canonical merge path for all online lyric entry points. This mirrors
    // MeloX's original/YRC + translation + romanization alignment instead of
    // keeping parallel timestamp maps that drift when YRC and LRC differ.
    fun applyLyricsPayload(payload: MusicLyricPayload) {
        val merged = LyricParser.parseMerged(
            yrc = payload.yrc,
            lrc = payload.lrc,
            translatedLrc = payload.translation,
            romanizedLrc = payload.roman,
        )
        lyrics = merged
        translations = merged.mapNotNull { line ->
            line.translation?.takeIf { it.isNotBlank() }?.let { line.timeMs to it }
        }.toMap()
    }
    // 【B1】无歌手歌曲：联网搜歌词候选，弹窗让用户手选
    var lyricCandidates by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var showPicker by remember { mutableStateOf(false) }
    var searchingLyric by remember { mutableStateOf(false) }
    // 【歌词重试】初次获取失败（暂无歌词/搜索空）后，点「重新加载歌词」自增触发重跑整套链路
    var lyricRetryTick by remember { mutableIntStateOf(0) }
    var boundLyricName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(audioUri, lyricRetryTick) {
        boundLyricName = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            MusicLyricBinding.displayName(context, audioUri)
        }
    }
    // 【移植 MeloX / Lyrico】手动绑定本地歌词：同名文件覆盖不到时，允许从任意目录挑 .lrc/.qrc/.krc 并持久授权。
    val lyricPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    picked, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            MusicLyricBinding.bind(context, audioUri, picked)
            lyricRetryTick++
        }
    }
    val listState = rememberLazyListState()
    val lyricsListDragged by listState.interactionSource.collectIsDraggedAsState()
    var followPlayback by remember(audioUri) { mutableStateOf(true) }
    var showTranslations by remember(audioUri) { mutableStateOf(true) }
    val palette = remember(state.uri?.toString(), state.coverUrl) {
        musicAccentPalette(state.coverUrl.ifBlank { state.uri?.toString().orEmpty() })
    }

    // key 含 reloadTick：从「更多」触发重新匹配时强制重跑（audioUri 不变也能重新搜索）
    LaunchedEffect(audioUri, reloadTick, lyricRetryTick) {
        loading = true
        lyrics = emptyList()
        lyricInfo = LyricInfo()
        translations = emptyMap()
        lyricCandidates = emptyList()
        showPicker = false
        val forceRematch = reloadTick > 0
        val local = loadLrc(context, audioUri)
        if (!forceRematch && local.isNotEmpty()) {
            lyrics = local
            lyricInfo = LyricInfo("本地歌词", "同名 .lrc / .qrc / .krc")
        } else {
            val embedded = AudioMetadataExtractor.readEmbeddedLyrics(context, audioUri)
            if (!embedded.isNullOrBlank()) {
                lyrics = LyricParser.parseAny(embedded)
                lyricInfo = LyricInfo("内嵌歌词", "读取音频文件内的歌词标签")
            } else {
                val onlineId = if (forceRematch) null else extractOnlineSongId(context, audioUri)
                if (onlineId != null) {
                    val payload = MusicLyricsCache.getAsync(onlineId) ?: runCatching {
                        MusicApiClient.lyricDetailedAny(onlineId)
                    }.getOrDefault(MusicLyricPayload()).also { MusicLyricsCache.put(onlineId, it) }
                    applyLyricsPayload(payload)
                    lyricInfo = LyricInfo("在线歌词", "歌曲 ID 直连 · 缓存优先")
                } else {
                    // 【B1】无在线映射：按歌名搜候选弹窗。
                    // 触发条件：有歌名 + 无歌手（空白/"未知歌手"）→ 必弹窗；
                    // 有歌名 + 有歌手 → 自动强匹配，不命中才弹窗。
                    val title = state.title.ifBlank { "" }
                    val artist = state.artist.ifBlank { "" }
                    if (title.isNotBlank()) {
                        searchingLyric = true
                        val keywords = if (artist.isNotBlank() && artist != "未知歌手") "$title $artist" else title
                        var results = runCatching {
                            MusicApiClient.searchAny(keywords, limit = 8)
                        }.getOrDefault(emptyList())
                        // 【本地歌词修复1：搜索降级重试】首轮空结果（单平台瞬断/网络抖动）再试一轮，
                        // 避免「正在获取歌词」直接静默落到「暂无歌词」
                        if (results.isEmpty()) {
                            results = runCatching {
                                MusicApiClient.searchAny(keywords, limit = 8)
                            }.getOrDefault(emptyList())
                        }
                        if (artist.isNotBlank() && artist != "未知歌手" && !forceRematch) {
                            // 有歌手且非强制重匹配：强匹配优先，命中直接用
                            val hit = results.firstOrNull { r ->
                                r.title.equals(title, ignoreCase = true) &&
                                    r.artist.contains(artist, ignoreCase = true)
                            }
                            // 【本地歌词修复2：匹配放宽】强匹配不中（本地标题常带杂质/版本后缀），
                            // 用归一化相似度 ≤55 判定为同曲，避免「暂无歌词」静默失败
                            val fuzzyHit = if (hit == null) results.minByOrNull { r ->
                                MusicPlaybackResolver.scoreDistance(
                                    title, artist, state.durationMs,
                                    r.title, r.artist, r.durationMs
                                )
                            }?.takeIf { r ->
                                MusicPlaybackResolver.scoreDistance(
                                    title, artist, state.durationMs,
                                    r.title, r.artist, r.durationMs
                                ) <= 55
                            } else null
                            when {
                                hit != null -> {
                                    MusicApiClient.rememberUrlSongId(context, audioUri.toString(), hit.id)
                                    val payload = MusicLyricsCache.getAsync(hit.id) ?: runCatching {
                                        MusicApiClient.lyricDetailedAny(hit.id)
                                    }.getOrDefault(MusicLyricPayload()).also { MusicLyricsCache.put(hit.id, it) }
                                    applyLyricsPayload(payload)
                                    lyricInfo = LyricInfo("在线歌词", "精确匹配 · ${hit.platformTag.ifBlank { "在线音源" }}")
                                    onMatched(hit)
                                }
                                fuzzyHit != null -> {
                                    MusicApiClient.rememberUrlSongId(context, audioUri.toString(), fuzzyHit.id)
                                    val payload = MusicLyricsCache.getAsync(fuzzyHit.id) ?: runCatching {
                                        MusicApiClient.lyricDetailedAny(fuzzyHit.id)
                                    }.getOrDefault(MusicLyricPayload()).also { MusicLyricsCache.put(fuzzyHit.id, it) }
                                    applyLyricsPayload(payload)
                                    lyricInfo = LyricInfo("在线歌词", "相似匹配 · ${fuzzyHit.platformTag.ifBlank { "在线音源" }}")
                                    onMatched(fuzzyHit)
                                }
                                results.isNotEmpty() -> {
                                    // 强匹配/模糊匹配都没命中但有候选：弹窗让用户选
                                    lyricCandidates = results
                                    showPicker = true
                                }
                                else -> {
                                    // 【本地歌词修复3：失败不静默】搜索空且无匹配 → 弹窗提示未找到，
                                    // 不再直接落到「暂无歌词」
                                    lyricCandidates = emptyList()
                                    showPicker = true
                                }
                            }
                        } else {
                            // 无歌手 / 强制重新匹配：直接弹窗让用户选
                            lyricCandidates = results
                            showPicker = true
                        }
                        // 搜索 + 拉歌词全部结束，关闭加载提示（覆盖命中/弹窗两条路径）
                        searchingLyric = false
                    }
                }
            }
        }
        // 【多源歌词兜底·移植自 MeloX-Android】在线/内嵌/本地歌词全部为空（或只有“纯音乐/暂无歌词”占位）时，
        // 用歌名+歌手+时长查询 LrcLib 的逐行歌词；仅在命中时替换，未命中保持原有结果与弹窗流程。
        if (lyrics.isEmpty() || LyricPlaceholders.onlyPlaceholders(lyrics)) {
            val fallbackTitle = state.title.trim()
            val fallbackArtist = state.artist.trim()
            if (fallbackTitle.isNotBlank() && fallbackArtist.isNotBlank() && fallbackArtist != "未知歌手") {
                // A lyric lookup is optional, but cancellation is not an ordinary lookup failure.
                // Keep the reader's structured lifecycle intact when the song/screen changes.
                val synced = try {
                    LrcLibLyricsClient.syncedLrc(fallbackTitle, fallbackArtist, state.durationMs)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                val parsed = synced?.let { LyricParser.parse(it) } ?: emptyList()
                if (parsed.isNotEmpty() && !LyricPlaceholders.onlyPlaceholders(parsed)) {
                    lyrics = parsed
                    lyricInfo = LyricInfo("LrcLib", "在线逐行歌词 · 兜底匹配")
                    translations = emptyMap()
                    lyricCandidates = emptyList()
                    showPicker = false
                    searchingLyric = false
                }
            }
        }
        if (lyrics.isEmpty()) lyricInfo = LyricInfo("", "暂无歌词")
        loading = false
    }

    val displayedLyrics = remember(lyrics, lyricOffsetMs) {
        if (lyricOffsetMs == 0) lyrics else lyrics.map { line ->
            val shift = lyricOffsetMs.toLong()
            line.copy(
                timeMs = (line.timeMs + shift).coerceAtLeast(0L),
                words = line.words.map { it.copy(startMs = (it.startMs + shift).coerceAtLeast(0L)) },
                romanizationWords = line.romanizationWords.map { it.copy(startMs = (it.startMs + shift).coerceAtLeast(0L)) },
            )
        }
    }

    // Repository position remains the only authoritative anchor. While this lyrics view is
    // visible, interpolate locally between 500 ms repository ticks so per-word highlighting
    // does not visibly step twice per second. The loop stops immediately on pause/exit.
    var wordProgressMs by remember(state.uri) { mutableLongStateOf(state.positionMs.coerceAtLeast(0L)) }
    val hasWordTiming = remember(displayedLyrics) { displayedLyrics.any { it.words.isNotEmpty() } }
    LaunchedEffect(state.uri, state.positionMs, state.isPlaying, state.speed, state.durationMs, hasWordTiming) {
        val anchorPosition = state.positionMs.coerceAtLeast(0L)
        val anchorElapsed = SystemClock.elapsedRealtime()
        wordProgressMs = anchorPosition
        if (!state.isPlaying) return@LaunchedEffect
        val playbackSpeed = state.speed.coerceIn(0.25f, 3f)
        if (!hasWordTiming) {
            // Ordinary LRC changes only by line; 10 Hz is enough and avoids needless recomposition.
            while (isActive) {
                delay(100L)
                val elapsed = (SystemClock.elapsedRealtime() - anchorElapsed).coerceAtLeast(0L)
                val interpolated = anchorPosition + (elapsed * playbackSpeed).toLong()
                wordProgressMs = if (state.durationMs > 0L) interpolated.coerceAtMost(state.durationMs) else interpolated
            }
        } else {
            // YRC/QRC word highlighting follows the actual Compose frame clock (60/90/120 Hz
            // according to the display), instead of a fixed 31 Hz timer that visibly stepped.
            var anchorFrameNanos = 0L
            while (isActive) {
                val frameNanos = withFrameNanos { it }
                if (anchorFrameNanos == 0L) anchorFrameNanos = frameNanos
                val elapsedMs = ((frameNanos - anchorFrameNanos).coerceAtLeast(0L) / 1_000_000L)
                val interpolated = anchorPosition + (elapsedMs * playbackSpeed).toLong()
                wordProgressMs = if (state.durationMs > 0L) interpolated.coerceAtMost(state.durationMs) else interpolated
            }
        }
    }

    val activeIndex = remember(displayedLyrics, wordProgressMs) {
        if (displayedLyrics.isEmpty()) -1 else LyricParser.activeIndex(displayedLyrics, wordProgressMs)
    }
    // Manual lyric browsing temporarily takes ownership of the list. Playback updates no longer
    // yank the reader back to the active line until the user explicitly resumes follow mode.
    LaunchedEffect(lyricsListDragged) {
        if (lyricsListDragged) followPlayback = false
    }
    LaunchedEffect(activeIndex, followPlayback) {
        if (followPlayback && activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.first.copy(alpha = 0.34f),
                        Color(0xFF09090B),
                        palette.second.copy(alpha = 0.18f),
                    )
                )
            )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.22f))
        )
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.KeyboardArrowLeft, "返回唱片页", tint = Color.White.copy(alpha = 0.84f))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("歌词", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        state.title.ifBlank { "未命名" },
                        color = Color.White.copy(alpha = 0.54f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (displayedLyrics.isNotEmpty()) {
                    TextButton(
                        onClick = { followPlayback = !followPlayback },
                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                    ) {
                        Text(if (followPlayback) "跟随中" else "恢复跟随", color = palette.first, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (translations.isNotEmpty()) {
                    TextButton(
                        onClick = { showTranslations = !showTranslations },
                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                    ) {
                        Text(if (showTranslations) "译文开" else "译文关", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (displayedLyrics.any { !it.romanization.isNullOrBlank() }) {
                    TextButton(
                        onClick = { showRomanization = !showRomanization },
                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                    ) {
                        Text(if (showRomanization) "罗马音开" else "罗马音关", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(
                    formatMs(wordProgressMs),
                    color = Color.White.copy(alpha = 0.54f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }

            if (displayedLyrics.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "歌词偏移",
                        color = Color.White.copy(alpha = 0.48f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    TextButton(
                        onClick = { lyricOffsetMs = (lyricOffsetMs - 200).coerceIn(-10_000, 10_000) },
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                    ) { Text("-0.2s", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall) }
                    Text(
                        "${if (lyricOffsetMs > 0) "+" else ""}${String.format(Locale.getDefault(), "%.1f", lyricOffsetMs / 1000f)}s",
                        color = palette.first,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    TextButton(
                        onClick = { lyricOffsetMs = (lyricOffsetMs + 200).coerceIn(-10_000, 10_000) },
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                    ) { Text("+0.2s", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall) }
                    if (lyricOffsetMs != 0) {
                        TextButton(
                            onClick = { lyricOffsetMs = 0 },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                        ) { Text("归零", color = palette.first, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }

            if (state.durationMs > 0L) {
                LinearProgressIndicator(
                    progress = { com.toolbox.allinone.ui.animation.safeProgress(wordProgressMs.toFloat() / state.durationMs) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(2.dp),
                    color = Color.White.copy(alpha = 0.82f),
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }

            Spacer(Modifier.height(16.dp))
            when {
                loading || searchingLyric -> {
                    Column(
                        Modifier.fillMaxSize().weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Default.GraphicEq, null, tint = palette.first, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(if (searchingLyric) "正在获取歌词…" else "正在加载歌词…", color = Color.White.copy(alpha = 0.58f))
                    }
                }
                displayedLyrics.isEmpty() -> {
                    Column(
                        Modifier.fillMaxSize().weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Default.GraphicEq, null, tint = palette.first, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "暂无歌词",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "支持同名 .lrc / .qrc / .krc、内嵌歌词以及在线歌词",
                            color = Color.White.copy(alpha = 0.52f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        // 【歌词重试入口】获取失败后无需退回「更多」，直接在此重新加载
                        Spacer(Modifier.height(18.dp))
                        TextButton(
                            onClick = { lyricRetryTick++ },
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.first),
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("重新加载歌词", fontWeight = FontWeight.Medium)
                        }
                        TextButton(
                            onClick = { lyricPicker.launch(arrayOf("text/*", "application/octet-stream", "*/*")) },
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.first),
                        ) {
                            Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (boundLyricName == null) "绑定本地歌词" else "更换歌词文件", fontWeight = FontWeight.Medium)
                        }
                        if (boundLyricName != null) {
                            TextButton(
                                onClick = {
                                    MusicLyricBinding.unbind(context, audioUri)
                                    lyricRetryTick++
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.62f)),
                            ) {
                                Text("解除绑定：$boundLyricName", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        // 【视觉】歌词上下渐隐（景深感）：只影响绘制，不影响点词跳转
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalFadeMask(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        itemsIndexed(
                            items = displayedLyrics,
                            key = { index, line -> "lyric:$index:${line.timeMs}:${line.text.hashCode()}" },
                        ) { index, line ->
                            val active = index == activeIndex
                            val scale by animateFloatAsState(if (active) 1f else 0.94f, label = "lyricScale")
                            val alpha by animateFloatAsState(if (active) 1f else 0.42f, label = "lyricAlpha")
                            val distance = kotlin.math.abs(index - activeIndex)
                            val verticalPad = when {
                                active -> 10.dp
                                distance <= 1 -> 8.dp
                                else -> 6.dp
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
                                    // 【去白框】clickable 默认涟漪在深色背景显示为白色高亮框，禁用 indication
                                    .clickable(
                                        indication = null,
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    ) { onSeek(line.timeMs) }
                                    .padding(vertical = verticalPad),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (active && line.words.isNotEmpty()) {
                                    val annotated = buildAnnotatedString {
                                        line.words.forEach { w ->
                                            val wordEnd = w.startMs + w.durationMs
                                            val sung = wordProgressMs >= wordEnd
                                            val activeWord = wordProgressMs in w.startMs until wordEnd
                                            withStyle(
                                                SpanStyle(
                                                    color = when {
                                                        sung -> Color.White
                                                        activeWord -> Color.White.copy(alpha = 0.98f)
                                                        else -> Color.White.copy(alpha = 0.38f)
                                                    }
                                                )
                                            ) { append(w.text) }
                                        }
                                    }
                                    Text(
                                        annotated,
                                        fontSize = LyricFontActive,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    Text(
                                        line.text,
                                        fontSize = if (active) LyricFontActive else LyricFontInactive,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (showTranslations) {
                                    (line.translation ?: translations[line.timeMs])?.takeIf { it.isNotBlank() }?.let { trans ->
                                        Text(
                                            trans,
                                            fontSize = if (active) LyricTransFontActive else LyricTransFontInactive,
                                            color = Color.White.copy(alpha = if (active) 0.62f else 0.38f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        )
                                    }
                                    if (showRomanization) {
                                        line.romanization?.takeIf { it.isNotBlank() }?.let { roman ->
                                            val timedRomanization = line.romanizationWords
                                            if (active && timedRomanization.isNotEmpty()) {
                                                val romanAnnotated = buildAnnotatedString {
                                                    timedRomanization.forEach { word ->
                                                        val wordEnd = word.startMs + word.durationMs
                                                        val sung = wordProgressMs >= wordEnd
                                                        val activeWord = wordProgressMs in word.startMs until wordEnd
                                                        withStyle(
                                                            SpanStyle(
                                                                color = when {
                                                                    sung -> Color.White.copy(alpha = 0.78f)
                                                                    activeWord -> Color.White.copy(alpha = 0.96f)
                                                                    else -> Color.White.copy(alpha = 0.32f)
                                                                }
                                                            )
                                                        ) { append(word.text) }
                                                    }
                                                }
                                                Text(
                                                    romanAnnotated,
                                                    fontSize = LyricTransFontInactive,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                                                )
                                            } else {
                                                Text(
                                                    roman,
                                                    fontSize = LyricTransFontInactive,
                                                    color = Color.White.copy(alpha = if (active) 0.52f else 0.30f),
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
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
        }

        // 【B1】无歌手歌曲：歌词候选选择弹窗（覆盖在歌词页之上）
        if (showPicker) {
            // 弹窗背景半透明遮罩，点击外部关闭
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                        showPicker = false
                    }
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = Color(0xFF1C1C1E),
                shadowElevation = 12.dp,
            ) {
                Column(Modifier.padding(vertical = 16.dp)) {
                    Text(
                        "选择要匹配的歌曲",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    if (searchingLyric) {
                        Row(
                            Modifier.fillMaxWidth().padding(20.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White.copy(alpha = 0.7f))
                            Spacer(Modifier.width(10.dp))
                            Text("正在搜索歌曲…", color = Color.White.copy(alpha = 0.6f))
                        }
                    } else if (lyricCandidates.isEmpty()) {
                        Text(
                            "未找到匹配的歌曲，请检查网络后重试",
                            color = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.padding(20.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp).fillMaxWidth(),
                        ) {
                            itemsIndexed(lyricCandidates) { index, hit ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showPicker = false
                                            MusicApiClient.rememberUrlSongId(context, audioUri.toString(), hit.id)
                                            scope.launch {
                                                val payload = MusicLyricsCache.getAsync(hit.id) ?: runCatching {
                                                    MusicApiClient.lyricDetailedAny(hit.id)
                                                }.getOrDefault(MusicLyricPayload()).also { MusicLyricsCache.put(hit.id, it) }
                                                applyLyricsPayload(payload)
                                                lyricInfo = LyricInfo("在线歌词", "手动选择 · ${hit.platformTag.ifBlank { "在线音源" }}")
                                                onMatched(hit)
                                            }
                                        }
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SongCoverImage(coverUrl = hit.coverUrl, size = 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            hit.title,
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            (hit.artist.ifBlank { "未知歌手" }) + if (hit.album.isNotBlank()) " · ${hit.album}" else "",
                                            color = Color.White.copy(alpha = 0.52f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { showPicker = false },
                        modifier = Modifier.align(Alignment.End).padding(end = 12.dp),
                    ) { Text("关闭", color = Color.White.copy(alpha = 0.7f)) }
                }
            }
        }
    }
}

private fun guessAudioMimeType(url: String): String {
    val path = runCatching { Uri.parse(url).path.orEmpty().lowercase(Locale.US) }.getOrDefault("")
    return when {
        path.endsWith(".flac") -> "audio/flac"
        path.endsWith(".m4a") || path.endsWith(".mp4") || path.endsWith(".aac") -> "audio/mp4"
        path.endsWith(".ogg") || path.endsWith(".oga") -> "audio/ogg"
        path.endsWith(".opus") -> "audio/opus"
        path.endsWith(".webm") -> "audio/webm"
        else -> "audio/mpeg"
    }
}

private fun loadLrc(context: Context, audioUri: Uri): List<LyricLine> {
    // 手动绑定优先；绑定文件失效时回退同名 .lrc/.qrc/.krc，避免一次错误选择把歌词彻底卡死。
    val candidates = listOfNotNull(
        MusicLyricBinding.bound(context, audioUri),
        findLrcUri(context, audioUri),
    ).distinct()
    for (lrcUri in candidates) {
        val parsed = runCatching {
            val bytes = context.contentResolver.openInputStream(lrcUri)
                ?.use { it.readBytes() } ?: ByteArray(0)
            val text = LyricCodec.decodeBytes(bytes)
            LyricParser.parseAny(text)
        }.getOrDefault(emptyList())
        if (parsed.isNotEmpty()) return parsed
    }
    return emptyList()
}

private val lyricFileExtensions = listOf(".lrc", ".qrc", ".krc")

private fun findLrcUri(context: Context, audioUri: Uri): Uri? {
    // 1) file:// 直接拼接同级 .lrc / .qrc / .krc，按格式优先级找第一个存在的
    if (audioUri.scheme == "file") {
        val path = audioUri.path ?: return null
        val base = path.substringBeforeLast('.')
        for (ext in lyricFileExtensions) {
            val f = File(base + ext)
            if (f.exists()) return Uri.fromFile(f)
        }
    }
    // 2) content:// 从 DocumentFile 找同名歌词文件
    return runCatching {
        val doc = DocumentFile.fromSingleUri(context, audioUri) ?: return@runCatching null
        val base = doc.name?.substringBeforeLast('.') ?: return@runCatching null
        val parent = doc.parentFile ?: return@runCatching null
        for (ext in lyricFileExtensions) {
            parent.findFile(base + ext)?.uri?.let { return@runCatching it }
        }
        null
    }.getOrNull()
}

// ===== 定时关闭面板 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerSheet(sleepMinutes: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
        ) {
            Text("定时关闭", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("到点自动暂停播放", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            val options = listOf(0, 10, 20, 30, 45, 60)
            options.forEach { minutes ->
                val label = if (minutes == 0) "关闭" else "$minutes 分钟后"
                TextButton(
                    onClick = { onSelect(minutes) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        label,
                        fontWeight = if (sleepMinutes == minutes) FontWeight.Bold else FontWeight.Normal,
                        color = if (sleepMinutes == minutes) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdjustSheet(
    currentSpeed: Float,
    currentSleep: Int,
    currentQuality: String,
    currentSource: String,
    currentNetworkMode: String,
    onSpeed: (Float) -> Unit,
    onSpeedFinished: (Float) -> Unit = {},
    onSleep: (Int) -> Unit,
    onQuality: (String) -> Unit,
    onSource: (String) -> Unit,
    onNetworkMode: (String) -> Unit,
    onClearCache: () -> Unit,
    onNotificationPermission: () -> Unit,
    onDownload: () -> Unit,
    onRematchLyric: () -> Unit,
    onClearLyricBinding: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showEqualizer by remember { mutableStateOf(false) }
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // 【面板可滑动】内容多（倍速/音质/音源/网络/定时/下载/歌词重配/通知/清缓存）时
                // 超出弹窗可视区后可上下滚动，避免底部项被裁掉点不到
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
        ) {
            Text("更多", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("倍速、音源、音质、定时与下载", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            // 下载本曲
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onDownload)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Download, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("下载本曲", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text("选择音质保存到 清风工具箱 文件夹", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.KeyboardArrowRight, "进入", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            // 【重新匹配歌词】部分音源自动匹配到无歌词的条目，需手动重选
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onRematchLyric)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Notes, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("重新匹配歌词", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text("当前歌词可能来自无歌词的音源，点击重新搜索选择", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.KeyboardArrowRight, "进入", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            // 【解除本地歌词绑定】手动绑定优先于同名 .lrc；绑定错了要能回退到在线/同名歌词
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onClearLyricBinding)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Refresh, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("恢复自动歌词", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text("解除手动绑定的歌词，重新走同名文件与在线歌词", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.KeyboardArrowRight, "进入", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            // 【音效均衡器】10 段均衡 + 预设 + 前级增益（移植自 MeloX-Android，默认关闭）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showEqualizer = true }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("音效均衡器", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text("10 段均衡与预设，调节低音/人声/高音", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.KeyboardArrowRight, "进入", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            if (showEqualizer) {
                MusicEqualizerSheet(onDismiss = { showEqualizer = false })
            }
            // 【通知栏控制】通知权限入口：未授权时点击引导开启（Android 13+ 弹系统授权，拒绝过跳设置页）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onNotificationPermission)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("通知栏控制", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text("锁屏 / 通知栏显示播放控制，蓝牙线控可用", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.KeyboardArrowRight, "进入", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("倍速播放与定时关闭", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))

            // 倍速调整
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("倍速", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(
                    String.format(Locale.getDefault(), "%.1fx", currentSpeed),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = currentSpeed,
                onValueChange = onSpeed,
                onValueChangeFinished = { onSpeedFinished(currentSpeed) },
                valueRange = 0.5f..3f,
                steps = 9,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0.5x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("1.0x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("2.0x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("3.0x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(24.dp))
            Text("音源", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text("优先 JS 音源；VIP 受限时自动回退其它平台", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val sources = listOf("自动", "JS", "QQ", "酷我", "网易云")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sources.forEach { s ->
                    TextButton(
                        onClick = { onSource(s) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            s,
                            fontWeight = if (currentSource == s) FontWeight.Bold else FontWeight.Normal,
                            color = if (currentSource == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("音质", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text("按当前音源能力选择；不可用音质会自动回退，不影响本地文件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val qualities = listOf(MusicPlaybackPreferences.AUTO, MusicPlaybackPreferences.ULTRA_SAVER, MusicPlaybackPreferences.STANDARD, MusicPlaybackPreferences.HIGH, MusicPlaybackPreferences.EXTREME, MusicPlaybackPreferences.LOSSLESS)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                qualities.forEach { q ->
                    TextButton(
                        onClick = { onQuality(q) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            q,
                            fontWeight = if (currentQuality == q) FontWeight.Bold else FontWeight.Normal,
                            color = if (currentQuality == q) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text("网络与省流", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                "${MusicNetworkPolicy.label(LocalContext.current)} · 自动音质约 ${MusicNetworkPolicy.estimatedMbPerHour(MusicNetworkPolicy.effectiveQuality(LocalContext.current, currentQuality))} MB/小时",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            val networkModes = listOf(MusicNetworkPolicy.SMART, MusicNetworkPolicy.SAVER, MusicNetworkPolicy.WIFI_ONLY)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                networkModes.forEach { mode ->
                    TextButton(onClick = { onNetworkMode(mode) }, modifier = Modifier.weight(1f)) {
                        Text(
                            mode,
                            fontWeight = if (currentNetworkMode == mode) FontWeight.Bold else FontWeight.Normal,
                            color = if (currentNetworkMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Text(
                "缓存 ${MusicUrlCache.size(LocalContext.current)} 条 · 歌词 ${MusicLyricsCache.size()} 条",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onClearCache, modifier = Modifier.align(Alignment.End)) { Text("清理播放缓存") }

            Spacer(Modifier.height(24.dp))
            Text("定时关闭", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            val options = listOf(0, 10, 20, 30, 45, 60)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.chunked(3).forEach { rowOptions ->
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowOptions.forEach { minutes ->
                            val label = if (minutes == 0) "关" else "${minutes}分"
                            TextButton(
                                onClick = { onSleep(minutes) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    label,
                                    fontWeight = if (currentSleep == minutes) FontWeight.Bold else FontWeight.Normal,
                                    color = if (currentSleep == minutes) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("关闭") }
        }
    }
}
@Composable
private fun PlayerMetaChip(
    text: String,
    emphasized: Boolean,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (emphasized) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = 0.7.dp,
                color = if (emphasized) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) Color.White else Color.White.copy(alpha = 0.68f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BottomAction(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            // 触控热区 ≥48dp（规范要求）；视觉高度由 padding 控制，不明显变大
            .heightIn(min = 48.dp)
            .widthIn(min = 56.dp)
            .background(Color.White.copy(alpha = 0.07f))
            .border(0.7.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, modifier = Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.72f))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1)
    }
}

// ===== 工具函数 =====

private fun isFavorite(context: Context, uri: Uri): Boolean {
    val local = context.getSharedPreferences("qf_media", Context.MODE_PRIVATE)
        .getBoolean("fav_${uri.toString().hashCode()}", false)
    if (local) return true
    val id = MusicApiClient.songIdForUrl(context, uri.toString()) ?: return false
    return MusicFavorites.isFavorite(context, id)
}

private fun setFavorite(
    context: Context,
    uri: Uri,
    value: Boolean,
    title: String = "",
    artist: String = "",
    album: String = "",
    coverUrl: String = "",
) {
    context.getSharedPreferences("qf_media", Context.MODE_PRIVATE)
        .edit().putBoolean("fav_${uri.toString().hashCode()}", value).apply()

    val songId = MusicApiClient.songIdForUrl(context, uri.toString()) ?: return
    val existing = MusicFavorites.load(context)
    if (value) {
        val already = existing.any { it.id == songId }
        if (!already) {
            MusicFavorites.save(
                context,
                existing + OnlineSong(
                    id = songId,
                    title = title.ifBlank { "未命名音乐" },
                    artist = artist,
                    album = album,
                    durationMs = 0L,
                    coverUrl = coverUrl,
                    songUrl = null,
                )
            )
        }
    } else {
        MusicFavorites.save(context, existing.filterNot { it.id == songId })
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** 设置窗口亮度（目标值直接设置，幂等）。 */
private fun setWindowBrightness(context: Context, value: Float) {
    val activity = context.findActivity() ?: return
    val window = activity.window
    window.attributes = window.attributes.apply { screenBrightness = value.coerceIn(0.05f, 1f) }
}

/** 设置音乐音量（目标档位直接设置，幂等）。 */
private fun setMusicVolume(context: Context, value: Int) {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val maxVolume = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    manager.setStreamVolume(AudioManager.STREAM_MUSIC, value.coerceIn(0, maxVolume), 0)
}

private fun formatMs(value: Long): String {
    val total = (value / 1000L).coerceAtLeast(0L)
    val seconds = total % 60
    val minutes = (total / 60) % 60
    val hours = total / 3600
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
}

/**
 * 从播放 uri 提取在线歌曲 ID（网易云代理 mp3 直链无法直接带 id，
 * 因此在线歌曲播放时我们会把 id 存进 SharedPreferences，由 [lookupOnlineSongId] 读取）。
 * 返回 null 表示本地歌曲。
 */
private fun extractOnlineSongId(context: Context, uri: Uri): Long? = runCatching {
    com.toolbox.allinone.media.MusicApiClient.songIdForUrl(context, uri.toString())
}.getOrDefault(null)

// ===== 播放队列面板 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(
    queue: List<QueueSong>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Keep callback/data snapshots current while a long-press drag pointerInput is active.
    val latestQueue by rememberUpdatedState(queue)
    val latestOnMove by rememberUpdatedState(onMove)
    val listState = rememberLazyListState()
    var draggedUri by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // 「移除」二次确认：点击先标记待移除并显示「撤销」，3 秒后才真正移除
    var pendingRemoveUri by remember { mutableStateOf<String?>(null) }
    var confirmClearQueue by remember { mutableStateOf(false) }
    LaunchedEffect(pendingRemoveUri) {
        val uri = pendingRemoveUri ?: return@LaunchedEffect
        delay(3000)
        val currentIndex = latestQueue.indexOfFirst { it.uri == uri }
        if (pendingRemoveUri == uri && currentIndex >= 0) {
            pendingRemoveUri = null
            onRemove(currentIndex)
        }
    }
    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 40.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("播放队列", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { confirmClearQueue = true }, enabled = queue.isNotEmpty()) { Text("清空并停止") }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (queue.isEmpty()) "当前没有队列（单曲播放模式）" else "共 ${queue.size} 首 · 点击切换 · 长按拖动排序，也可使用箭头微调",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            if (queue.isEmpty()) {
                Text(
                    "在音乐库点「播放全部」或搜索页直接播放可建立队列",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    itemsIndexed(queue, key = { _, song -> song.uri }) { index, song ->
                        val active = index == currentIndex
                        val isDragging = draggedUri == song.uri
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    shadowElevation = if (isDragging) 12.dp.toPx() else 0f
                                    alpha = if (isDragging) 0.94f else 1f
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                        else -> Color.Transparent
                                    }
                                )
                                .pointerInput(song.uri) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggedUri = song.uri
                                            dragOffsetY = 0f
                                            pendingRemoveUri = null
                                        },
                                        onDragEnd = {
                                            draggedUri = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggedUri = null
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            if (draggedUri != song.uri) return@detectDragGesturesAfterLongPress
                                            val visibleItems = listState.layoutInfo.visibleItemsInfo
                                            val ownItem = visibleItems.firstOrNull { it.key == song.uri } ?: return@detectDragGesturesAfterLongPress
                                            dragOffsetY += amount.y
                                            val draggedCenter = ownItem.offset + dragOffsetY + ownItem.size / 2f
                                            val targetItem = visibleItems
                                                .filter { it.key != song.uri }
                                                .minByOrNull { item ->
                                                    kotlin.math.abs(draggedCenter - (item.offset + item.size / 2f))
                                                } ?: return@detectDragGesturesAfterLongPress
                                            val currentItems = latestQueue
                                            val from = currentItems.indexOfFirst { it.uri == song.uri }
                                            val targetUri = targetItem.key as? String
                                            val to = currentItems.indexOfFirst { it.uri == targetUri }
                                            val targetCenter = targetItem.offset + targetItem.size / 2f
                                            if (from >= 0 && to >= 0 && from != to &&
                                                kotlin.math.abs(draggedCenter - targetCenter) <= targetItem.size * 0.62f
                                            ) {
                                                // Keep the dragged row visually under the finger after the list reorders.
                                                dragOffsetY += (ownItem.offset - targetItem.offset).toFloat()
                                                latestOnMove(from, to)
                                            }
                                        },
                                    )
                                }
                                .clickable { onSelect(index) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SongCoverImage(
                                uri = Uri.parse(song.uri),
                                coverUrl = song.coverUrl,
                                size = 44.dp,
                                title = song.title,
                                artist = song.artist,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    if (song.artist.isNotBlank()) song.artist else "本地音乐",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (active) {
                                Text("播放中", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Icon(
                                Icons.Default.DragIndicator,
                                contentDescription = "长按拖动排序",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.padding(horizontal = 2.dp).size(18.dp),
                            )
                            // Arrow controls remain as a precise and accessible alternative to drag.
                            if (index > 0) {
                                IconButton(onClick = { onMove(index, index - 1) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.KeyboardArrowUp, "上移", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (index < queue.lastIndex) {
                                IconButton(onClick = { onMove(index, index + 1) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.KeyboardArrowDown, "下移", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (pendingRemoveUri == song.uri) {
                                TextButton(onClick = { pendingRemoveUri = null }) {
                                    Text("撤销", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            } else {
                                IconButton(onClick = { pendingRemoveUri = song.uri }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Close, "移除", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("关闭") }
        }
    }
    if (confirmClearQueue) {
        AlertDialog(
            onDismissRequest = { confirmClearQueue = false },
            title = { Text("清空播放队列？") },
            text = { Text("将停止当前播放，并清除队列及已保存的续播位置。") },
            confirmButton = { TextButton(onClick = { confirmClearQueue = false; onClear() }) { Text("清空并停止") } },
            dismissButton = { TextButton(onClick = { confirmClearQueue = false }) { Text("取消") } },
        )
    }
}
