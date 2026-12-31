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

import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.feel.BurstStar
import com.toolbox.allinone.feel.FeelPlayButton
import com.toolbox.allinone.feel.feelPress
import com.toolbox.allinone.feel.rememberFeelConfig
import androidx.compose.foundation.BorderStroke
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfShape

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
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboardManager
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.animation.qfAlbumPresence
import com.toolbox.allinone.ui.theme.LocalThemeDark
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import androidx.documentfile.provider.DocumentFile
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.core.permission.PermissionCenter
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
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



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
 * 网易云风格音乐播放器：旋转封面 + 模糊背景 + 播放模式 + 喜欢 + 睡眠定时 + 歌词面板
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
    var showQueues by remember { mutableStateOf(false) }
    var queueNotice by remember { mutableStateOf<String?>(null) }
    var queuesState by remember {
        mutableStateOf(
            MusicQueueStore.load(
                context,
                container.media.state.value.queue,
                container.media.state.value.queueIndex,
            )
        )
    }
    var showTrackInfo by remember { mutableStateOf(false) }
    var lyricInfo by remember { mutableStateOf(LyricInfo()) }
    LaunchedEffect(state.uri) { lyricInfo = LyricInfo() }
    // 当前播放队列变化（切歌/排序/移除/追加）实时同步进当前播放列表；空队列不覆盖已保存列表。
    // 只在播放器队列变化时触发：切换列表时先改 activeId 再 setQueue，回调看到的就是目标列表。
    LaunchedEffect(state.queue, state.queueIndex) {
        if (state.queue.isEmpty()) return@LaunchedEffect
        val synced = MusicQueues.syncActive(queuesState, state.queue, state.queueIndex)
        if (synced != queuesState) {
            queuesState = synced
            MusicQueueStore.save(context, synced)
        }
    }
    // 【通知权限入口】Android 13+ 在「更多」面板请求通知权限；拒绝过/已授权跳应用设置页
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // 用户拒绝授权时引导去系统设置页手动开启（通知权限拒绝后系统不再弹框）
        if (!granted && Build.VERSION.SDK_INT >= 33 && !PermissionCenter.notificationsAllowed(context)) {
            PermissionCenter.openNotificationSettings(context)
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
    var downloadQuality by rememberSaveable { mutableStateOf("320k") }
    // 歌词下载勾选：默认不勾；勾选后音频下载成功再另存同名 .lrc
    var downloadLyric by rememberSaveable { mutableStateOf(false) }
    // 下载操作提示：本地状态（state.errorMessage 是只读播放状态，不能直接赋值）
    var downloadMessage by remember { mutableStateOf<String?>(null) }
    // 【全局睡眠定时】状态在 MusicSleepTimer 单例，离开播放页/进后台仍继续计时。
    val sleepActiveMinutes by MusicSleepTimer.activeMinutes.collectAsStateWithLifecycle()
    val sleepStatus by MusicSleepTimer.status.collectAsStateWithLifecycle()
    val sleepWarningMinutes by MusicSleepTimer.warningMinutes.collectAsStateWithLifecycle()
    var sleepConfig by remember { mutableStateOf(MusicSleepStore.load(context)) }
    LaunchedEffect(sleepWarningMinutes) {
        val minutes = sleepWarningMinutes ?: return@LaunchedEffect
        val warningText = MusicSleepText.warning(minutes)
        downloadMessage = warningText
        kotlinx.coroutines.delay(3500)
        if (downloadMessage == warningText) downloadMessage = null
    }
    // 播放器不依赖 route 参数：uri 优先取路由传入（FilePreview 场景），否则取播放器全局状态（音乐列表场景）
    val effectiveUri = uri ?: state.uri
    var qualityName by rememberSaveable(effectiveUri) { mutableStateOf(MusicPlaybackPreferences.qualityName(context)) }
    var sourceName by rememberSaveable(effectiveUri) { mutableStateOf(MusicPlaybackPreferences.sourceName(context)) }
    var networkMode by rememberSaveable { mutableStateOf(MusicPlaybackPreferences.networkMode(context)) }
    // 音源/音质切换反馈：独立面板内显示进度与结果，同时用更醒目的 PlayerToast 提示
    var showSourceQuality by remember { mutableStateOf(false) }
    var switchingKind by remember { mutableStateOf<String?>(null) }
    var switchNotice by remember { mutableStateOf<String?>(null) }
    var switchNoticeError by remember { mutableStateOf(false) }
    fun currentOnlineSongId(): Long? {
        state.queue.getOrNull(state.queueIndex)?.onlineSongId?.takeIf { it > 0L }?.let { return it }
        val uriNow = state.uri ?: return null
        return MusicApiClient.songIdForUrl(context, uriNow.toString()) ?: extractOnlineSongId(context, uriNow)
    }
    LaunchedEffect(effectiveUri, state.playbackGeneration, state.queueIndex) {
        mediaSwitchSequence.incrementAndGet()
        qualityName = MusicPlaybackPreferences.qualityName(context)
        if (effectiveUri != null && state.uri != effectiveUri) {
            val name = runCatching { effectiveUri.lastPathSegment.orEmpty() }.getOrDefault("媒体文件")
            val mime = context.contentResolver.getType(effectiveUri).orEmpty()
            container.media.setMedia(effectiveUri.toString(), name, mime)
        }
    }
    // 真正切歌（队列位置变化）才清空切换提示；同一首歌切换音源/音质导致的 generation 变化不清空。
    LaunchedEffect(state.queueIndex) {
        switchingKind = null
        switchNotice = null
        switchNoticeError = false
        sourceName = MusicPlaybackPreferences.sourceName(context)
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
    /** 开始/重新定时：保存配置到本机并启动计时，提示预计停止时刻。 */
    fun startSleep(config: MusicSleepConfig) {
        val safe = MusicSleepStore.save(context, config)
        sleepConfig = safe
        MusicSleepTimer.start(context, container.media, safe)
        val message = MusicSleep.endAtLabel(MusicSleepTimer.status.value.endAtMs)
        downloadMessage = message
        scope.launch {
            kotlinx.coroutines.delay(2500)
            if (downloadMessage == message) downloadMessage = null
        }
    }
    /** 快捷档位：0 取消，>0 沿用当前渐弱/提醒配置启动定时。 */
    fun applySleep(minutes: Int) {
        if (minutes <= 0) {
            MusicSleepTimer.cancel(container.media)
            downloadMessage = "已取消睡眠定时"
            scope.launch {
                kotlinx.coroutines.delay(2500)
                downloadMessage = null
            }
        } else {
            startSleep(MusicSleepConfig(minutes, sleepConfig.fadeSeconds, sleepConfig.warnMinutes))
        }
    }
    /** 延长 N 分钟：仅定时进行中有效，提示新的停止时刻。 */
    fun extendSleep(minutes: Int) {
        if (MusicSleepTimer.extend(container.media, minutes)) {
            val message = MusicSleep.endAtLabel(MusicSleepTimer.status.value.endAtMs)
            downloadMessage = message
            scope.launch {
                kotlinx.coroutines.delay(2500)
                if (downloadMessage == message) downloadMessage = null
            }
        }
    }
    // ===== 播放列表（多播放队列）=====
    fun saveQueueProfiles(next: MusicQueuesState) {
        val safe = MusicQueues.sanitize(next)
        queuesState = safe
        MusicQueueStore.save(context, safe)
    }
    fun showQueueNotice(message: String) {
        queueNotice = message
        downloadMessage = message
        scope.launch {
            kotlinx.coroutines.delay(2600)
            if (downloadMessage == message) downloadMessage = null
        }
    }
    /** 把播放器当前队列同步回当前列表并落盘，返回同步后的状态。 */
    fun syncedQueueProfiles(): MusicQueuesState {
        val current = queuesState
        val synced = if (state.queue.isNotEmpty()) {
            MusicQueues.syncActive(current, state.queue, state.queueIndex)
        } else {
            current
        }
        if (synced != current) {
            queuesState = synced
            MusicQueueStore.save(context, synced)
        }
        return synced
    }
    /** 把指定播放列表载入播放器；空列表调用 stop 清空当前播放队列。 */
    fun loadQueueProfile(target: MusicQueueProfile, autoPlay: Boolean) {
        if (target.songs.isEmpty()) {
            container.media.stop()
            return
        }
        val index = target.currentIndex.coerceIn(0, target.songs.lastIndex)
        val first = target.songs[index]
        val source = first.playbackSource.takeIf { it.isNotBlank() }
        val quality = first.playbackQuality.takeIf { it.isNotBlank() }
        container.media.setQueue(
            queue = target.songs,
            startIndex = index,
            playbackSource = source,
            playbackQuality = quality,
        )
        if (autoPlay) container.media.play()
    }
    fun switchQueueProfile(id: String) {
        val current = syncedQueueProfiles()
        val target = current.queue(id) ?: return
        if (current.activeId == id) return
        val next = MusicQueues.switchTo(current, id)
        saveQueueProfiles(next)
        loadQueueProfile(target, autoPlay = true)
        showQueueNotice(MusicQueuesText.switched(target.name))
    }
    fun createBlankQueueProfile() {
        val current = syncedQueueProfiles()
        if (current.queues.size >= MusicQueues.MAX_QUEUES) {
            showQueueNotice(MusicQueuesText.full(MusicQueues.MAX_QUEUES))
            return
        }
        val next = MusicQueues.addBlank(
            state = current,
            id = MusicQueueStore.newId(),
            now = System.currentTimeMillis(),
            activate = true,
        )
        if (next == current) {
            showQueueNotice(MusicQueuesText.full(MusicQueues.MAX_QUEUES))
            return
        }
        saveQueueProfiles(next)
        container.media.stop()
        val created = next.active
        showQueueNotice(
            created?.let { MusicQueuesText.created(it.name) }
                ?: MusicQueuesText.created(MusicQueuesText.DEFAULT)
        )
    }
    fun copyCurrentQueueProfile() {
        val current = syncedQueueProfiles()
        if (current.queues.size >= MusicQueues.MAX_QUEUES) {
            showQueueNotice(MusicQueuesText.full(MusicQueues.MAX_QUEUES))
            return
        }
        val source = current.active ?: return
        val next = MusicQueues.addCopy(
            state = current,
            sourceId = source.id,
            id = MusicQueueStore.newId(),
            now = System.currentTimeMillis(),
            activate = false,
        )
        if (next == current) {
            showQueueNotice(MusicQueuesText.full(MusicQueues.MAX_QUEUES))
            return
        }
        saveQueueProfiles(next)
        val created = next.queues.lastOrNull { queue -> current.queue(queue.id) == null }
        showQueueNotice(
            created?.let { MusicQueuesText.created(it.name) }
                ?: MusicQueuesText.created(MusicQueuesText.DEFAULT)
        )
    }
    fun playInNewQueueProfile() {
        val current = syncedQueueProfiles()
        if (current.queues.size >= MusicQueues.MAX_QUEUES) {
            showQueueNotice(MusicQueuesText.full(MusicQueues.MAX_QUEUES))
            return
        }
        val source = current.active ?: return
        if (source.songs.isEmpty()) {
            showQueueNotice(MusicQueuesText.EMPTY_QUEUE)
            return
        }
        val next = MusicQueues.addCopy(
            state = current,
            sourceId = source.id,
            id = MusicQueueStore.newId(),
            now = System.currentTimeMillis(),
            activate = true,
        )
        if (next == current) {
            showQueueNotice(MusicQueuesText.full(MusicQueues.MAX_QUEUES))
            return
        }
        saveQueueProfiles(next)
        val target = next.active
        if (target != null) {
            loadQueueProfile(target, autoPlay = true)
            showQueueNotice(MusicQueuesText.switched(target.name))
        }
    }
    fun renameQueueProfile(id: String, name: String) {
        val current = syncedQueueProfiles()
        val next = MusicQueues.rename(current, id, name, System.currentTimeMillis())
        if (next == current) return
        saveQueueProfiles(next)
        showQueueNotice(MusicQueuesText.RENAMED)
    }
    fun deleteQueueProfile(id: String) {
        val current = syncedQueueProfiles()
        if (current.queues.size <= 1) {
            showQueueNotice(MusicQueuesText.LAST)
            return
        }
        val wasActive = current.activeId == id
        val next = MusicQueues.delete(current, id)
        if (next == current) return
        saveQueueProfiles(next)
        if (wasActive) {
            val target = next.active
            if (target != null) loadQueueProfile(target, autoPlay = state.isPlaying)
        }
        showQueueNotice(MusicQueuesText.DELETED)
    }
    // 播放页下载：用当前歌曲的 songId 弹音质选择窗（本地文件不提供下载）
    fun requestDownload() {
        // 【下载通知权限】Android 13+ 未授权时先弹系统框（拒绝不拦截，仅影响下载完成通知；永久拒绝时不再重复打扰）
        if (Build.VERSION.SDK_INT >= 33 && !PermissionCenter.notificationsAllowed(context) &&
            !PermissionCenter.isPermanentlyDenied(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            PermissionCenter.markPermissionRequested(context, Manifest.permission.POST_NOTIFICATIONS)
            downloadPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val songId = currentOnlineSongId()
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
    fun doDownload(songId: Long, title: String, artist: String, quality: String, alsoLyric: Boolean) {
        val song = OnlineSong(
            id = songId,
            title = title,
            artist = artist,
            album = downloadTargetAlbum,
            durationMs = state.durationMs,
            coverUrl = downloadTargetCover,
            songUrl = null,
        )
        scope.launch {
            downloadMessage = "正在下载《$title》…"
            val outcome = MusicPlaylistDownload.download(
                context = context,
                song = song,
                quality = quality,
                directoryUri = null,
                alsoLyric = alsoLyric,
            )
            downloadMessage = when (outcome.status) {
                MusicPlaylistDownload.Status.COMPLETED ->
                    "《$title》${outcome.detail.ifBlank { "已保存到 清风工具箱/music" }}"
                MusicPlaylistDownload.Status.ALREADY_RUNNING -> "《$title》正在下载中…"
                MusicPlaylistDownload.Status.FAILED -> "《$title》下载失败：${outcome.detail.ifBlank { "未知错误" }}"
            }
            kotlinx.coroutines.delay(3200)
            downloadMessage = null
        }
    }

    // 唱片旋转：播放时匀速推进（20s/圈），暂停时协程退出、角度冻结（不归零、不耗电）
    // 替代原 rememberInfiniteTransition 永动方案（暂停时仍每帧求值，纯耗电）
    val spinState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.isPlaying) {
        if (state.isPlaying) {
            var lastFrameNanos = 0L
            while (isActive) {
                val frameNanos = withFrameNanos { it }
                if (lastFrameNanos != 0L) {
                    val deltaSeconds = (frameNanos - lastFrameNanos).coerceAtLeast(0L) / 1_000_000_000.0
                    spinState.floatValue = ((spinState.floatValue + (360.0 / 20.0 * deltaSeconds)) % 360.0).toFloat()
                }
                lastFrameNanos = frameNanos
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
    // 保留 State 而不要在根作用域解包：进度插值只让进度条小组件重组，不带动整页
    val animatedProgressState = animateFloatAsState(progress, label = "playerProgress")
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
        PlayerBackdrop(coverColors = coverColors, voyage = voyagePlayer)

        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val chromeBg = if (voyagePlayer) MusicVoyage.Cream.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.08f)
            val chromeTint = if (voyagePlayer) MusicVoyage.Cream.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.9f)
            Row(
                modifier = Modifier.fillMaxWidth().height(52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左右工具区等宽，标题保持屏幕几何居中；歌曲信息与分享不挤压标题。
                Box(Modifier.width(104.dp), contentAlignment = Alignment.CenterStart) {
                    PlayerCircleIconButton(
                        icon = Icons.Default.KeyboardArrowDown,
                        description = "收起",
                        background = chromeBg,
                        tint = chromeTint,
                        iconSize = 24.dp,
                        onClick = { navController.popBackStack() },
                    )
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isVideo) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.isPlaying) (if (voyagePlayer) MusicVoyage.ClayLight else Color.White)
                                    else playerMuted.copy(alpha = 0.38f)
                                )
                        )
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        if (isVideo) "视频播放" else if (voyagePlayer) "正在聆听" else "正在播放",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        fontFamily = if (voyagePlayer) MusicVoyage.DisplayFamily else FontFamily.Default,
                        color = playerMuted,
                    )
                }
                Row(
                    Modifier.width(104.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerCircleIconButton(
                        icon = Icons.Default.Info,
                        description = "歌曲信息",
                        background = chromeBg,
                        tint = chromeTint,
                        onClick = { showTrackInfo = true },
                    )
                    PlayerCircleIconButton(
                        icon = Icons.Default.Share,
                        description = "分享",
                        background = chromeBg,
                        tint = chromeTint,
                        onClick = { shareNowPlayingTrack(context, state, isVideo = isVideo) },
                    )
                }
            }

            if (isVideo) {
                VideoSection(state, container, { animatedProgressState.value }, navController, context)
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
                    animatedProgress = { animatedProgressState.value },
                    coverColors = coverColors,
                    onCoverExtracted = { extractedCoverColors = it },
                    spinAngle = { spinState.floatValue },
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
                    onShare = { shareNowPlayingTrack(context, state) },
                        onShowAdjust = { showAdjust = true },
                        onShowSourceQuality = { showSourceQuality = true },
                    )
                    }
                }
            }

            // 自动重取链由 Repository 内部完成，这里只展示最终错误（成功则自然恢复播放）
            state.errorMessage?.let { err -> PlayerToast(err, error = true, ink = playerInk, voyage = voyagePlayer) }
            downloadMessage?.let { msg ->
            PlayerToast(
                msg,
                error = msg.contains("失败") || msg.contains("不能切换"),
                ink = playerInk,
                voyage = voyagePlayer,
            )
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
                onTogglePlay = { if (state.isPlaying) container.media.pause() else container.media.play() },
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
        MusicQueuePanelSheet(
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
            onOpenQueues = {
                showQueue = false
                queueNotice = null
                showQueues = true
            },
            onDismiss = { showQueue = false }
        )
    }
    if (showQueues) {
        MusicQueuesSheet(
            state = queuesState,
            currentQueueCount = state.queue.size,
            notice = queueNotice,
            onSwitch = { id -> switchQueueProfile(id) },
            onCreateBlank = { createBlankQueueProfile() },
            onCreateCopy = { copyCurrentQueueProfile() },
            onPlayNew = { playInNewQueueProfile() },
            onRename = { id, name -> renameQueueProfile(id, name) },
            onDelete = { id -> deleteQueueProfile(id) },
            onDismiss = {
                showQueues = false
                queueNotice = null
            },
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

    // ── 播放页下载：共享 MusicDownloadDialog（固定保存到 Download/清风工具箱/music） ──
    if (downloadTargetId != 0L) {
        MusicDownloadDialog(
            title = downloadTargetTitle,
            subtitle = listOf(downloadTargetArtist, downloadTargetAlbum).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "在线歌曲" },
            initialQuality = downloadQuality,
            initialLyric = downloadLyric,
            onDismiss = { downloadTargetId = 0L },
            onConfirm = { quality, alsoLyric ->
                val id = downloadTargetId
                val title = downloadTargetTitle
                val artist = downloadTargetArtist
                downloadQuality = quality
                downloadLyric = alsoLyric
                downloadTargetId = 0L
                if (id != 0L) doDownload(id, title, artist, quality, alsoLyric)
            },
        )
    }
    if (showTimer) {
        MusicSleepSheet(
            status = sleepStatus,
            initialConfig = sleepConfig,
            onStart = { config ->
                showTimer = false
                startSleep(config)
            },
            onExtend = { minutes -> extendSleep(minutes) },
            onRestart = {
                showTimer = false
                startSleep(sleepConfig)
            },
            onCancel = {
                showTimer = false
                applySleep(0)
            },
            onDismiss = { showTimer = false },
        )
    }
    fun publishSwitchNotice(message: String, isError: Boolean, durationMs: Long = 4200L) {
        switchNotice = message
        switchNoticeError = isError
        downloadMessage = message
        scope.launch {
            kotlinx.coroutines.delay(durationMs)
            if (downloadMessage == message) downloadMessage = null
        }
    }
    fun switchQuality(name: String) {
        val songId = currentOnlineSongId()
        if (songId == null) {
            publishSwitchNotice("当前是本地文件或无法识别在线歌曲，不能切换音质", true)
        } else {
            val previousQuality = qualityName
            qualityName = name
            MusicLog.i("play", "用户切换音质 song=$songId from=$previousQuality to=$name source=$sourceName br=${MusicPlaybackPreferences.effectiveBr(context, name)}")
            switchingKind = "音质"
            switchNotice = "正在切换音质：${MusicPlaybackPreferences.qualityDisplayName(name)}…"
            switchNoticeError = false
            downloadMessage = switchNotice
            val br = MusicPlaybackPreferences.effectiveBr(context, name)
            val switchToken = mediaSwitchSequence.incrementAndGet()
            val targetUri = state.uri?.toString().orEmpty()
            val targetGeneration = state.playbackGeneration
            scope.launch {
                // 保持用户所选音源重新取链，并把实际命中的来源/音质写入播放状态。
                // 强制刷新与普通取链使用独立请求去重键，不能 join 到旧缓存请求。
                val resolved = try {
                    MusicApiClient.resolveUrlAnySource(songId, br, sourceName, bypassCache = true)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                val latest = container.media.state.value
                if (mediaSwitchSequence.get() != switchToken || latest.uri?.toString() != targetUri ||
                    latest.playbackGeneration != targetGeneration
                ) return@launch
                switchingKind = null
                if (resolved != null) {
                    MusicPlaybackPreferences.saveQuality(context, name)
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
                    val actualLabel = MusicPlaybackPreferences.qualityDisplayName(resolved.quality)
                    val requestedLabel = MusicPlaybackPreferences.qualityDisplayName(name)
                    val switchMessage = when {
                        name == MusicPlaybackPreferences.AUTO -> "已切换音质：$actualLabel（自动策略）"
                        MusicPlaybackPreferences.isQualityDowngraded(name, resolved.quality) ->
                            "已切换音质：$actualLabel（所选 $requestedLabel 当前音源不提供，已自动取可用档位）"
                        else -> "已切换音质：$actualLabel"
                    }
                    MusicLog.i("play", "切换音质成功 song=$songId requested=$name actual=${resolved.quality} source=${resolved.source} urlChanged=${resolved.url != targetUri}")
                    publishSwitchNotice(switchMessage, false, 4500)
                } else {
                    if (qualityName == name) qualityName = previousQuality
                    MusicLog.w("play", "切换音质失败 song=$songId requested=$name source=$sourceName")
                    publishSwitchNotice(
                        "切换音质失败：暂时无法获取「${MusicPlaybackPreferences.qualityDisplayName(name)}」的播放地址，已保持原音质与当前播放",
                        true,
                        5000,
                    )
                }
            }
        }
    }
    fun switchSource(name: String) {
        val songId = currentOnlineSongId()
        if (songId == null) {
            publishSwitchNotice("当前是本地文件或无法识别在线歌曲，不能切换音源", true)
        } else {
            val previousSource = sourceName
            sourceName = name
            switchingKind = "音源"
            switchNotice = "正在切换音源：${MusicPlaybackPreferences.sourceDisplayName(name)}…"
            switchNoticeError = false
            downloadMessage = switchNotice
            // 历史播放/恢复队列可能没有歌曲元信息缓存；切平台前用当前播放信息补齐。
            MusicApiClient.rememberCatalogSongMeta(
                context = context,
                songId = songId,
                title = state.title,
                artist = state.artist,
                album = state.album,
                durationMs = state.durationMs,
                coverUrl = state.coverUrl,
            )
            val br = MusicPlaybackPreferences.effectiveBr(context, qualityName)
            val switchToken = mediaSwitchSequence.incrementAndGet()
            val targetUri = state.uri?.toString().orEmpty()
            val targetGeneration = state.playbackGeneration
            scope.launch {
                // 切源强制刷新：旧歌曲的慢结果不得覆盖用户已经切换的新歌曲。
                val resolved = try {
                    MusicApiClient.resolveUrlAnySource(songId, br, name, bypassCache = true)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                val latest = container.media.state.value
                if (mediaSwitchSequence.get() != switchToken || latest.uri?.toString() != targetUri ||
                    latest.playbackGeneration != targetGeneration
                ) return@launch
                switchingKind = null
                if (resolved != null) {
                    MusicPlaybackPreferences.saveSource(context, name)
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
                    val actualLabel = MusicPlaybackResolver.platformLabel(resolved.source)
                    val requestedLabel = MusicPlaybackPreferences.sourceDisplayName(name)
                    val baseMessage = when {
                        name == MusicPlaybackPreferences.AUTO -> "已切换音源：$actualLabel（自动择优）"
                        name == MusicPlaybackPreferences.JS -> "已切换音源：$actualLabel（JS 音源）"
                        actualLabel == MusicPlaybackResolver.platformLabel(name) -> "已切换音源：$actualLabel"
                        else -> "已切换音源：$requestedLabel → 实际命中 $actualLabel（该平台无完整版，已取同曲）"
                    }
                    val qualityNote = if (
                        qualityName != MusicPlaybackPreferences.AUTO &&
                        MusicPlaybackPreferences.isQualityDowngraded(qualityName, resolved.quality)
                    ) {
                        " · 实际音质 ${MusicPlaybackPreferences.qualityDisplayName(resolved.quality)}（所选 ${MusicPlaybackPreferences.qualityDisplayName(qualityName)} 不可用）"
                    } else ""
                    publishSwitchNotice(baseMessage + qualityNote, false, 4500)
                } else {
                    if (sourceName == name) sourceName = previousSource
                    publishSwitchNotice(
                        "切换音源失败：《${state.title.ifBlank { "当前歌曲" }}》暂时没有可用的 ${MusicPlaybackPreferences.sourceDisplayName(name)}，已保持 ${MusicPlaybackPreferences.sourceDisplayName(previousSource)} 与当前播放",
                        true,
                        5000,
                    )
                }
            }
        }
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
            onOpenSleepSettings = { showAdjust = false; showTimer = true },
            onQuality = { switchQuality(it) },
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
                // Android 13+ 通知权限：未授权 → 弹系统授权框；已授权/永久拒绝 → 跳系统通知设置页
                if (Build.VERSION.SDK_INT >= 33 && !PermissionCenter.notificationsAllowed(context) &&
                    !PermissionCenter.isPermanentlyDenied(context, Manifest.permission.POST_NOTIFICATIONS)
                ) {
                    PermissionCenter.markPermissionRequested(context, Manifest.permission.POST_NOTIFICATIONS)
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (Build.VERSION.SDK_INT >= 33) {
                    PermissionCenter.openNotificationSettings(context)
                } else {
                    PermissionCenter.openNotificationSettings(context)
                }
            },
            onSource = { switchSource(it) },
            onOpenSourceQuality = { showAdjust = false; showSourceQuality = true },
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
    if (showSourceQuality) {
        val onlineNow = state.uri?.scheme?.let { it == "http" || it == "https" } == true
        val actualSourceLabel = if (!onlineNow) "本地文件" else state.playbackSource.takeIf { it.isNotBlank() }
            ?.let { MusicPlaybackResolver.platformLabel(it) } ?: "在线音源"
        val actualQualityLabel = if (!onlineNow) "本地音频" else state.playbackQuality.ifBlank { "未知" }
        MusicSourceQualitySheet(
            currentSource = sourceName,
            currentQuality = qualityName,
            actualSource = actualSourceLabel,
            actualQuality = actualQualityLabel,
            isLocal = !onlineNow,
            switchingKind = switchingKind,
            notice = switchNotice,
            noticeError = switchNoticeError,
            onSource = { name -> switchSource(name) },
            onQuality = { name -> switchQuality(name) },
            onDismiss = { showSourceQuality = false },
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
    }.let { if (isOnline) MusicPlaybackPreferences.qualityDisplayName(it) else it }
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
                    MochiChip(
                        label = label,
                        selected = section == id,
                        onClick = { section = id },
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
                        TrackInfoRow("请求音质", MusicPlaybackPreferences.qualityDisplayName(state.requestedQuality.ifBlank { "未记录" }))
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
                    MochiTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "标题",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editArtist,
                        onValueChange = { editArtist = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "歌手",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editAlbum,
                        onValueChange = { editAlbum = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "专辑",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editAlbumArtist,
                        onValueChange = { editAlbumArtist = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "专辑艺术家",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editYear,
                        onValueChange = { editYear = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "年份",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editGenre,
                        onValueChange = { editGenre = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "曲风",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editTrackNumber,
                        onValueChange = { editTrackNumber = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "曲目编号",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editComposer,
                        onValueChange = { editComposer = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "作曲",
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
    animatedProgress: () -> Float,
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
        VideoProgressSlider(
            progress = animatedProgress,
            onValueChange = { container.media.seekTo((it * state.durationMs).toLong()) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = SLIDER_HORIZONTAL_PADDING),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // Round12：时间标签统一白字体系（播放器背景写死深色，与系统主题无关）
            Text(formatMs(state.positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = SecondaryTextAlpha))
            Text(formatMs(state.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = SecondaryTextAlpha))
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
        val backSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val fwdSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        IconButton(
            onClick = { container.media.seekTo(state.positionMs - 10_000L) },
            interactionSource = backSource,
            modifier = Modifier.size(50.dp).feelPress(backSource),
        ) {
            Icon(Icons.Default.FastRewind, "后退10秒", modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(26.dp))
        FeelPlayButton(
            isPlaying = state.isPlaying,
            onClick = { container.media.toggle() },
            size = 66.dp,
            background = MaterialTheme.colorScheme.primary,
            tint = MaterialTheme.colorScheme.onPrimary,
            iconSize = 34.dp,
        )
        Spacer(Modifier.width(26.dp))
        IconButton(
            onClick = { container.media.seekTo(state.positionMs + 10_000L) },
            interactionSource = fwdSource,
            modifier = Modifier.size(50.dp).feelPress(fwdSource),
        ) {
            Icon(Icons.Default.FastForward, "前进10秒", modifier = Modifier.size(28.dp))
        }
    }
    Spacer(Modifier.height(20.dp))
}

/** 分享当前歌曲：在线歌曲分享文字+播放地址；本地歌曲同时附加带读取授权的音频文件，避免接收方打不开。 */
private fun shareNowPlayingTrack(context: Context, state: MediaPlaybackState, isVideo: Boolean = false) {
    val title = state.title.ifBlank { "未命名音乐" }
    val artist = state.artist.ifBlank { "未知歌手" }
    val uri = state.uri
    val online = uri?.scheme.equals("http", ignoreCase = true) || uri?.scheme.equals("https", ignoreCase = true)
    val isVideoShare = isVideo || state.mimeType.startsWith("video/", ignoreCase = true) || state.mimeType.startsWith("video", ignoreCase = true)
    val kindLabel = if (isVideoShare) "视频" else "歌曲"
    val shareText = buildString {
        append("《").append(title).append("》 - ").append(artist)
        state.playbackSource.takeIf { it.isNotBlank() }?.let { append("\n来源：").append(it) }
        if (online && uri != null) append("\n").append(uri.toString())
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_SUBJECT, "分享${kindLabel}：$title")
        putExtra(Intent.EXTRA_TEXT, shareText)
        if (online || uri == null) {
            type = "text/plain"
        } else {
            val mime = state.mimeType.takeIf { it.isNotBlank() && !it.endsWith("/*") } ?: if (isVideoShare) "video/*" else "audio/*"
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri(kindLabel, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    runCatching { context.startActivity(Intent.createChooser(send, "分享${kindLabel}")) }
}

// ===== 音频区：旋转封面 + 控制 =====
@Composable
private fun AudioSection(
    state: com.toolbox.allinone.media.MediaPlaybackState,
    container: com.toolbox.allinone.core.AppContainer,
    animatedProgress: () -> Float,
    coverColors: Pair<Color, Color>,
    /** 封面加载完成后回传采样到的真实主色/辅色（供背景/进度条换色） */
    onCoverExtracted: (Pair<Color, Color>) -> Unit = {},
    spinAngle: () -> Float,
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
    onShowAdjust: () -> Unit,
    onShowSourceQuality: () -> Unit = {},
) {
    val context = LocalContext.current
    var coverBitmap by remember(state.uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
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
                        com.toolbox.allinone.media.MusicApiClient.coverUrlFor(context, target.toString(), state.title, state.artist)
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

    // 主题令牌：编辑风暖纸墨色 / 其他样式沿用主色
    val voyageAudio = MusicThemeState.isVoyage()
    val ink = if (voyageAudio) MusicVoyage.Cream else Color.White
    val mutedInk = if (voyageAudio) MusicVoyage.CreamMuted else Color.White.copy(alpha = 0.68f)
    val accent = if (voyageAudio) MusicVoyage.ClayLight else MaterialTheme.colorScheme.primary
    val onAccent = if (voyageAudio) Color(0xFF21100B) else MaterialTheme.colorScheme.onPrimary
    val tileBg = if (voyageAudio) MusicVoyage.Cream.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.07f)
    val tileLine = if (voyageAudio) MusicVoyage.Cream.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.10f)
    val coverSize = (LocalConfiguration.current.screenWidthDp.dp - 96.dp).coerceIn(188.dp, 272.dp)
    val discPeek = 50.dp
    val discSize = coverSize * 0.90f
    val sleeveScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.972f,
        animationSpec = tween(320),
        label = "sleeveScale",
    )
    val discOut by animateDpAsState(
        targetValue = if (state.isPlaying) 8.dp else 0.dp,
        animationSpec = tween(340),
        label = "discOut",
    )

    // ── 封面舞台：圆角方形封套 + 右侧探出的旋转黑胶盘 ──
    Box(
        modifier = Modifier.width(coverSize + discPeek).height(coverSize),
        contentAlignment = Alignment.Center,
    ) {
        // 黑胶盘：藏在封套后方，播放时从右侧探出并随 spinAngle 旋转，暂停冻结在当前角度
        MusicVoyageVinylDisc(
            discSize = discSize,
            rotationZ = spinAngle(),
            coverColors = coverColors,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = coverSize + discPeek + discOut - discSize),
        )

        // 封套本体：承载原有手势（左右滑进度 / 左侧竖滑亮度 / 右侧竖滑音量）
        MusicVoyageAlbumSleeve(
            coverSize = coverSize,
            sleeveScale = sleeveScale,
            coverColors = coverColors,
            modifier = Modifier
                .align(Alignment.CenterStart)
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
        ) {
            val cover = coverBitmap
            Crossfade(targetState = cover, animationSpec = tween(450), label = "coverFade") { current ->
                if (current != null) {
                    Image(
                        bitmap = current.asImageBitmap(),
                        contentDescription = "专辑封面",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else if (voyageAudio) {
                    MusicVoyageCoverArt(
                        seed = state.coverUrl.ifBlank {
                            state.uri?.toString().orEmpty().ifBlank { "${state.title}|${state.artist}" }
                        },
                        title = state.title,
                        modifier = Modifier.fillMaxSize(),
                        corner = 34.dp,
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().shimmer(true),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = ink.copy(alpha = 0.78f),
                            modifier = Modifier.size(64.dp),
                        )
                    }
                }
            }
            // 顶部微光 + 底部暗角，让封面更有层次；不拦截触摸
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.10f),
                            0.34f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.34f),
                        )
                    )
            )
            // 封面左下角：播放中显示律动条
            if (state.isPlaying) {
                Canvas(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                        .size(width = 24.dp, height = 16.dp),
                ) {
                    val phase = spinAngle()
                    val barWidth = 3.dp.toPx()
                    val gap = 3.dp.toPx()
                    repeat(4) { i ->
                        val h = (5f + 4f * (sin(phase / 11f + i * 1.4f) * 0.5f + 0.5f)).dp.toPx()
                            .coerceAtMost(size.height)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.92f),
                            topLeft = Offset(i * (barWidth + gap), size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                        )
                    }
                }
            }
        }
    }

    if (gestureFeedback != null) {
        Spacer(Modifier.height(8.dp))
        GestureFeedbackPanel(gestureFeedback)
    }

    Spacer(Modifier.height(18.dp))
    Text(
        text = state.title.ifBlank { "未命名音乐" },
        style = MaterialTheme.typography.titleLarge,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = if (voyageAudio) MusicVoyage.DisplayFamily else FontFamily.Default,
        color = ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
    )
    Spacer(Modifier.height(5.dp))
    val infoLine = buildString {
        if (state.artist.isNotBlank()) append(state.artist)
        if (state.album.isNotBlank()) append(if (isNotEmpty()) " · " else "").append(state.album)
    }
    Text(
        text = infoLine.ifBlank { "本地音乐" },
        style = MaterialTheme.typography.bodyMedium,
        fontSize = 13.sp,
        color = mutedInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(9.dp))
    // 短强调线：整页视觉重心的锚点
    Box(
        Modifier
            .width(18.dp)
            .height(2.dp)
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.85f))
    )

    // 元信息胶囊：在线音源/音质 + 倍速合并到同一行，主题自适应
    val metaChips = mutableListOf<Pair<String, Boolean>>()
    val isOnlineTrack = state.uri?.scheme == "http" || state.uri?.scheme == "https"
    if (isOnlineTrack) {
        // 标签唯一可信来源：播放状态里记录的“实际命中”音源/音质（取链结果写入）。
        // 仅在旧数据/未记录时才回退到 URL 反查推断；不再优先展示用户偏好（偏好≠实际出声来源）。
        val sourceLabel = state.playbackSource.takeIf { it.isNotBlank() }
            ?: state.uri?.let { MusicApiClient.sourceLabelForUrl(context, it.toString()) }
            ?: "在线音源"
        metaChips += sourceLabel to (state.phase == MusicPlaybackPhase.PLAYING)
        // 只展示取链实际写入的音质；拿不到就不摆“自动音质”这种伪标签。
        // 统一转成“高品 192k / 极高 320k / 无损 FLAC”这类可读档位，而不是裸的 192k/flac。
        state.playbackQuality.takeIf { it.isNotBlank() }?.let {
            metaChips += MusicPlaybackPreferences.qualityDisplayName(it) to false
        }
    }
    if (state.speed != 1f) {
        metaChips += String.format(Locale.getDefault(), "%.1fx", state.speed) to true
    }
    if (metaChips.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            metaChips.forEach { (text, emphasized) ->
                PlayerMetaChip(
                    text = text,
                    emphasized = emphasized,
                    mutedInk = mutedInk,
                    accent = accent,
                    surface = tileBg,
                    line = tileLine,
                )
            }
            if (isOnlineTrack) {
                Surface(
                    onClick = onShowSourceQuality,
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Tune, null, tint = accent, modifier = Modifier.size(13.dp))
                        Text(
                            "切换音源/音质",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                        )
                    }
                }
            }
        }
    }

    // 阶段提示只在非播放/暂停的异常态出现，常规播放不再常驻“正在播放/已暂停”胶囊
    val showPhase = state.phase == MusicPlaybackPhase.PREPARING ||
        state.phase == MusicPlaybackPhase.BUFFERING ||
        state.phase == MusicPlaybackPhase.COMPLETED ||
        state.phase == MusicPlaybackPhase.ERROR
    if (showPhase) {
        Spacer(Modifier.height(8.dp))
        val phaseText = when (state.phase) {
            MusicPlaybackPhase.PREPARING -> "准备播放"
            MusicPlaybackPhase.BUFFERING -> "缓冲中"
            MusicPlaybackPhase.COMPLETED -> "播放完成"
            MusicPlaybackPhase.ERROR -> "播放失败"
            else -> ""
        }
        val phaseColor = if (state.phase == MusicPlaybackPhase.ERROR) MaterialTheme.colorScheme.error else mutedInk
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.phase == MusicPlaybackPhase.PREPARING || state.phase == MusicPlaybackPhase.BUFFERING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(11.dp),
                    strokeWidth = 1.5.dp,
                    color = accent,
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(phaseText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, letterSpacing = 1.sp, color = phaseColor)
        }
    }
    if (state.phase == MusicPlaybackPhase.ERROR && isOnlineTrack) {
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

    Spacer(Modifier.height(10.dp))
    if (voyageAudio) {
        MusicVoyageControlDeck(
            progress = animatedProgress,
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            isPlaying = state.isPlaying,
            modeIndex = playMode.ordinal,
            favorite = favorite,
            onProgressChange = { value ->
                if (state.durationMs > 0L) {
                    container.media.seekTo((value.coerceIn(0f, 1f) * state.durationMs).toLong())
                }
            },
            onModeClick = onModeClick,
            onPrevious = {
                if (state.queue.size > 1) container.media.skipToPrevious() else container.media.seekTo(0L)
            },
            onTogglePlay = { container.media.toggle() },
            onNext = {
                if (!MusicOnlineQueueCoordinator.requestNext(context, container.media)) {
                    container.media.skipToNext()
                }
            },
            onToggleFavorite = onToggleFavorite,
        )
        Spacer(Modifier.height(10.dp))
        MusicVoyageActionDock(
            actions = listOf(
                MusicVoyageAction(
                    key = "lyrics",
                    icon = Icons.Default.Notes,
                    label = "歌词",
                    onClick = onShowLyrics,
                ),
                MusicVoyageAction(
                    key = "timer",
                    icon = Icons.Default.Bedtime,
                    label = if (sleepActiveMinutes > 0) "定时 $sleepActiveMinutes" else "定时",
                    active = sleepActiveMinutes > 0,
                    onClick = onShowTimer,
                ),
                MusicVoyageAction(
                    key = "queue",
                    icon = Icons.Default.QueueMusic,
                    label = if (state.queue.isEmpty()) "队列" else "队列 ${state.queue.size}",
                    active = state.queue.isNotEmpty(),
                    onClick = onShowQueue,
                ),
                MusicVoyageAction(
                    key = "more",
                    icon = Icons.Default.MoreVert,
                    label = "更多",
                    onClick = onShowAdjust,
                ),
            ),
        )
    } else {
    Spacer(Modifier.height(8.dp))
    if (state.durationMs > 0L) {
        // 进度条左右留 SLIDER_HORIZONTAL_PADDING（≥ EDGE_GESTURE_WIDTH + 8dp），
        // 避开边缘手势条（音量/亮度）的触发区，确保 thumb 全程可拖
        // 【视觉】进度条跟随主题强调色（编辑风陶土 / 其他样式主色），未激活轨半透明墨色
        AudioProgressSlider(
            progress = animatedProgress,
            onValueChange = { container.media.seekTo((it * state.durationMs).toLong()) },
            accent = accent,
            ink = ink,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SLIDER_HORIZONTAL_PADDING),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SLIDER_HORIZONTAL_PADDING),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                formatMs(state.positionMs),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink.copy(alpha = 0.86f),
            )
            Text(
                "-${formatMs((state.durationMs - state.positionMs).coerceAtLeast(0L))}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                color = mutedInk,
            )
        }
    } else {
        Text("准备播放…", style = MaterialTheme.typography.labelMedium, color = mutedInk.copy(alpha = 0.72f))
    }

    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        val modeSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val prevSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val nextSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        IconButton(onClick = onModeClick, interactionSource = modeSource, modifier = Modifier.size(44.dp).feelPress(modeSource)) {
            val icon = when (playMode) {
                PlayMode.SEQUENCE -> Icons.Default.Repeat
                PlayMode.SINGLE -> Icons.Default.RepeatOne
                PlayMode.SHUFFLE -> Icons.Default.Shuffle
            }
            Icon(icon, "播放模式", tint = if (playMode == PlayMode.SEQUENCE) mutedInk.copy(alpha = 0.78f) else accent, modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = {
            // 已有 Media3 队列直接上一首；单曲在线/本地则回到当前曲起点。
            if (state.queue.size > 1) container.media.skipToPrevious()
            else container.media.seekTo(0L)
        }, interactionSource = prevSource, modifier = Modifier.size(52.dp).feelPress(prevSource)) {
            Icon(Icons.Default.SkipPrevious, "上一首", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(36.dp))
        }
        Box(
            modifier = Modifier.shadow(
                elevation = 20.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = accent.copy(alpha = 0.50f),
                spotColor = accent.copy(alpha = 0.60f),
            )
        ) {
            FeelPlayButton(
                isPlaying = state.isPlaying,
                onClick = { container.media.toggle() },
                size = 68.dp,
                background = accent,
                tint = onAccent,
                iconSize = 36.dp,
            )
        }
        IconButton(onClick = {
            // 在线音乐：队列尚未补入下一首时现场取链；本地媒体继续走原生队列。
            if (!MusicOnlineQueueCoordinator.requestNext(context, container.media)) {
                container.media.skipToNext()
            }
        }, interactionSource = nextSource, modifier = Modifier.size(52.dp).feelPress(nextSource)) {
            Icon(Icons.Default.SkipNext, "下一首", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(36.dp))
        }
        BurstStar(
            selected = favorite,
            onToggle = onToggleFavorite,
            tint = accent,
            iconSize = 24.dp,
            boxSize = 46.dp,
            iconSelected = Icons.Default.Favorite,
            iconUnselected = Icons.Default.FavoriteBorder,
            idleTint = mutedInk.copy(alpha = 0.82f),
        )
    }

    Spacer(Modifier.height(8.dp))
    // 操作区收进一整条胶囊玻璃坞：不再是四个方块卡片，各按钮内部透明、仅激活项带圆润胶囊底色。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(tileBg)
            .border(0.7.dp, tileLine, RoundedCornerShape(28.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PlayerActionTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Notes,
                label = "歌词",
                mutedInk = mutedInk,
                accent = accent,
                surface = Color.Transparent,
                line = Color.Transparent,
            ) { onShowLyrics() }
            PlayerActionTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Bedtime,
                label = if (sleepActiveMinutes > 0) "定时 $sleepActiveMinutes" else "定时",
                mutedInk = mutedInk,
                accent = accent,
                surface = Color.Transparent,
                line = Color.Transparent,
                active = sleepActiveMinutes > 0,
            ) { onShowTimer() }
            PlayerActionTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.QueueMusic,
                label = if (state.queue.isEmpty()) "队列" else "队列 ${state.queue.size}",
                mutedInk = mutedInk,
                accent = accent,
                surface = Color.Transparent,
                line = Color.Transparent,
            ) { onShowQueue() }
            PlayerActionTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.MoreVert,
                label = "更多",
                mutedInk = mutedInk,
                accent = accent,
                surface = Color.Transparent,
                line = Color.Transparent,
            ) { onShowAdjust() }
        }
    }

    }
    Spacer(Modifier.height(6.dp))
}

// 播放页全屏分层环境光：封面色主辅光晕 + 编辑风同心细线 + 上下暗角（替代固定像素光晕）
/** 进度条单独成组件：每帧读进度只在滑块内部重组，不带动播放页根布局。 */
@Composable
private fun VideoProgressSlider(
    progress: () -> Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    QfSlider(value = progress(), onValueChange = onValueChange, modifier = modifier)
}

@Composable
private fun AudioProgressSlider(
    progress: () -> Float,
    onValueChange: (Float) -> Unit,
    accent: Color,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    QfSlider(
        value = progress(),
        onValueChange = onValueChange,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = accent,
            activeTrackColor = accent,
            inactiveTrackColor = ink.copy(alpha = 0.16f),
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent,
        ),
        useCallerColors = true,
    )
}

@Composable
private fun PlayerBackdrop(coverColors: Pair<Color, Color>, voyage: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(coverColors.first.copy(alpha = if (voyage) 0.30f else 0.34f), Color.Transparent),
                center = Offset(w * 0.18f, h * 0.08f),
                radius = w * 1.08f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(coverColors.second.copy(alpha = 0.20f), Color.Transparent),
                center = Offset(w * 0.90f, h * 0.45f),
                radius = w * 0.85f,
            )
        )
        if (voyage) {
            val c = Offset(w * 0.5f, h * 0.30f)
            listOf(0.66f, 0.84f, 1.02f).forEach { f ->
                drawCircle(
                    color = MusicVoyage.Cream.copy(alpha = 0.032f),
                    radius = w * f,
                    center = c,
                    style = Stroke(1.dp.toPx()),
                )
            }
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
}

// ===== 歌词页（全屏内嵌，左滑/右滑切换，替代原底部弹窗） =====
@Composable
private fun LyricsPage(
    state: MediaPlaybackState,
    audioUri: Uri,
    reloadTick: Int = 0,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit = {},
    onBack: () -> Unit,
    onInfo: (LyricInfo) -> Unit = {},
    onMatched: (OnlineSong) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lyricMotionEnabled = LocalMotionEnabled.current
    val lyricMotionScale = LocalMotionScale.current
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var translations by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var lyricStyle by remember { mutableStateOf(MusicLyricsStore.load(context)) }
    var showLyricsStyleSheet by remember { mutableStateOf(false) }
    var showRomanization by remember(audioUri) { mutableStateOf(lyricStyle.showRomanization) }
    var showTranslations by remember(audioUri) { mutableStateOf(lyricStyle.showTranslation) }
    val clipboard = LocalClipboardManager.current
    var lyricTypeface by remember { mutableStateOf<android.graphics.Typeface?>(null) }
    LaunchedEffect(lyricStyle.font, lyricStyle.customFontPath) {
        lyricTypeface = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            MusicLyricsFontStore.resolveTypeface(lyricStyle)
        }
    }
    val lyricFontFamily = remember(lyricTypeface, lyricStyle.font) {
        lyricTypeface?.let { FontFamily(it) } ?: when (lyricStyle.font) {
            MusicLyricsFont.MONO -> FontFamily.Monospace
            MusicLyricsFont.SERIF -> FontFamily.Serif
            else -> FontFamily.Default
        }
    }
    fun applyLyricStyle(next: MusicLyricsStyle) {
        val saved = MusicLyricsStore.save(context, next)
        lyricStyle = saved
        showTranslations = saved.showTranslation
        showRomanization = saved.showRomanization
    }
    val lyricFontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            scope.launch {
                val result = MusicLyricsFontStore.importFont(context, picked)
                if (result.ok) {
                    applyLyricStyle(
                        lyricStyle.copy(
                            font = MusicLyricsFont.CUSTOM,
                            customFontPath = result.path,
                            customFontName = result.name,
                        )
                    )
                }
                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val lyricStyleWeight: FontWeight = when (lyricStyle.weight) {
        MusicLyricsWeight.REGULAR -> FontWeight.Normal
        MusicLyricsWeight.MEDIUM -> FontWeight.Medium
        MusicLyricsWeight.BOLD -> FontWeight.Bold
        MusicLyricsWeight.BLACK -> FontWeight.Black
    }
    val lyricInactiveWeight: FontWeight = when (lyricStyle.weight) {
        MusicLyricsWeight.REGULAR -> FontWeight.Normal
        MusicLyricsWeight.MEDIUM, MusicLyricsWeight.BOLD -> FontWeight.Medium
        MusicLyricsWeight.BLACK -> FontWeight.Bold
    }
    val lyricActiveSize = MusicLyricsRules.activeFontSize(lyricStyle).sp
    val lyricInactiveSize = MusicLyricsRules.inactiveFontSize(lyricStyle).sp
    val lyricActiveLineHeight = MusicLyricsRules.lineHeightSp(lyricStyle, MusicLyricsRules.activeFontSize(lyricStyle)).sp
    val lyricInactiveLineHeight = MusicLyricsRules.lineHeightSp(lyricStyle, MusicLyricsRules.inactiveFontSize(lyricStyle)).sp
    val lyricLetterSpacing = lyricStyle.letterSpacing.sp
    val lyricTransActiveSize = lyricStyle.translationSize.sp
    val lyricTransInactiveSize = (lyricStyle.translationSize - 2).coerceAtLeast(9).sp
    val lyricPhoneticActiveSize = lyricStyle.phoneticSize.sp
    val lyricPhoneticInactiveSize = (lyricStyle.phoneticSize - 1).coerceAtLeast(8).sp
    var lyricInfo by remember(audioUri) { mutableStateOf(LyricInfo()) }
    val trackKey = remember(audioUri, state.title, state.artist) {
        lyricsTrackKey(audioUri.toString(), state.title, state.artist)
    }
    var offsetSettings by remember { mutableStateOf(LyricsOffsetStore.load(context)) }
    var showOffsetDialog by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var showClearOffsetsConfirm by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val trackOffsetMs = offsetSettings.trackOffset(trackKey)
    val globalOffsetMs = offsetSettings.globalMs.coerceIn(-LyricsOffsetSettings.MAX_OFFSET_MS, LyricsOffsetSettings.MAX_OFFSET_MS)
    val lyricOffsetMs = offsetSettings.effectiveOffset(trackKey)
    fun persistOffsetSettings(next: LyricsOffsetSettings) {
        val safe = next.sanitized()
        offsetSettings = safe
        LyricsOffsetStore.save(context, safe)
    }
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
    // R81 / 参考版：导入前先校验能否识别出歌词行，无法识别时保留原绑定并提示。
    val lyricPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            scope.launch {
                val imported = LyricTransfer.readImport(context, picked)
                if (!imported.ok) {
                    Toast.makeText(context, MusicLyricsText.IMPORT_EMPTY, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        picked, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                MusicLyricBinding.bind(context, audioUri, picked)
                lyricRetryTick++
                Toast.makeText(context, MusicLyricsText.IMPORTED, Toast.LENGTH_SHORT).show()
            }
        }
    }
    // R81 / 参考版：把当前歌词导出为 UTF-8 LRC（SAF 选择保存位置，文件名取歌名）。
    var pendingExportText by remember { mutableStateOf<String?>(null) }
    val lyricExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { target ->
        val text = pendingExportText
        pendingExportText = null
        if (target != null && text != null) {
            scope.launch {
                val ok = LyricTransfer.writeExport(context, target, text)
                Toast.makeText(
                    context,
                    if (ok) MusicLyricsText.EXPORTED else LyricTransfer.EXPORT_FAILED,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    val requestExportLyrics: () -> Unit = {
        val lrc = LyricTransfer.buildLrc(lyrics)
        if (lrc.isBlank()) {
            Toast.makeText(context, MusicLyricsText.EXPORT_EMPTY, Toast.LENGTH_SHORT).show()
        } else {
            pendingExportText = lrc
            lyricExporter.launch(LyricTransfer.suggestedFileName(state.title))
        }
    }
    val listState = rememberLazyListState()
    val lyricsListDragged by listState.interactionSource.collectIsDraggedAsState()
    var followPlayback by remember(audioUri) { mutableStateOf(true) }
    val palette = remember(state.uri?.toString(), state.coverUrl) {
        musicAccentPalette(state.coverUrl.ifBlank { state.uri?.toString().orEmpty() })
    }
    val lyricBaseColor: Color = when (lyricStyle.colorSource) {
        MusicLyricsColorSource.WHITE -> Color.White
        MusicLyricsColorSource.ARTWORK -> palette.first.let { accent ->
            Color(
                red = accent.red * 0.45f + 0.55f,
                green = accent.green * 0.45f + 0.55f,
                blue = accent.blue * 0.45f + 0.55f,
            )
        }
        MusicLyricsColorSource.CUSTOM -> Color(lyricStyle.customColorArgb)
    }
    val lyricKaraokeColor: Color = Color(lyricStyle.karaokeColorArgb)
    val lyricGlow: Shadow? = if (lyricStyle.glowEnabled) {
        Shadow(
            color = lyricBaseColor.copy(alpha = 0.75f),
            offset = Offset.Zero,
            blurRadius = 22f,
        )
    } else {
        null
    }
    val lyricOffsetSummary = "${LyricsOffsetText.TRACKS} ${formatLyricsOffsetLabel(trackOffsetMs)} · ${LyricsOffsetText.GLOBAL} ${formatLyricsOffsetLabel(globalOffsetMs)}"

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

    // R98：把当前歌词同步给状态栏歌词通知（未偏移原文；是否应用歌词偏移由通知器按设置处理）
    LaunchedEffect(lyrics, audioUri, state.title, state.artist) {
        if (lyrics.isNotEmpty()) MusicStatusLyricRuntime.updateLyrics(audioUri.toString(), lyrics)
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
    val copyLyrics: () -> Unit = {
        val text = displayedLyrics.joinToString("\n") { line ->
            buildString {
                append(line.text)
                if (showTranslations) {
                    (line.translation ?: translations[line.timeMs])?.takeIf { it.isNotBlank() }?.let {
                        append("\n")
                        append(it)
                    }
                }
                if (showRomanization) {
                    line.romanization?.takeIf { it.isNotBlank() }?.let {
                        append("\n")
                        append(it)
                    }
                }
            }
        }
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "已复制歌词", Toast.LENGTH_SHORT).show()
    }

    // Repository position remains the authoritative anchor, but it is fed into a monotonic
    // smooth clock: the 500 ms repository tick only nudges small drift instead of resetting
    // the animation position (which made the karaoke wipe visibly stutter/back-jump).
    val wordProgressState = remember(state.uri) { mutableLongStateOf(state.positionMs.coerceAtLeast(0L)) }
    val lyricClock = remember(state.uri) { LyricPlaybackClock() }
    val lyricDurationState = rememberUpdatedState(state.durationMs)
    val hasWordTiming = remember(displayedLyrics) { displayedLyrics.any { it.words.isNotEmpty() } }
    LaunchedEffect(state.uri) {
        val now = SystemClock.elapsedRealtime()
        lyricClock.reset(state.positionMs, now, state.isPlaying, state.speed)
        wordProgressState.longValue = state.positionMs.coerceAtLeast(0L)
    }
    LaunchedEffect(state.uri, state.positionMs, state.isPlaying, state.speed) {
        val now = SystemClock.elapsedRealtime()
        val snapped = lyricClock.sync(state.positionMs, now, state.isPlaying, state.speed)
        if (snapped || !state.isPlaying) {
            val clamped = clampLyricPosition(lyricClock.positionAt(now), lyricDurationState.value)
            if (wordProgressState.longValue != clamped) {
                wordProgressState.longValue = clamped
            }
        }
    }
    LaunchedEffect(state.uri, state.isPlaying, hasWordTiming) {
        if (!state.isPlaying) return@LaunchedEffect
        // YRC/QRC word highlighting follows the actual Compose frame clock (60/90/120 Hz
        // according to the display); plain LRC only changes by line and stays at 10 Hz.
        while (isActive) {
            // 用与仓库进度相同的 elapsedRealtime 时钟采样帧回调，避免两套时钟基准不一致；
            // 位置只在绘制前写入一次，且相同值不重复触发状态失效。
            val frameNowMs = if (hasWordTiming) {
                withFrameNanos { SystemClock.elapsedRealtimeNanos() / 1_000_000L }
            } else {
                delay(100L)
                SystemClock.elapsedRealtime()
            }
            val clamped = clampLyricPosition(lyricClock.positionAt(frameNowMs), lyricDurationState.value)
            if (wordProgressState.longValue != clamped) {
                wordProgressState.longValue = clamped
            }
        }
    }

    // 进度每帧更新，但 activeIndex 只在换行时变化；用派生状态避免根作用域每帧重组
    val activeIndex by remember(displayedLyrics) {
        derivedStateOf {
            if (displayedLyrics.isEmpty()) -1 else LyricParser.activeIndex(displayedLyrics, wordProgressState.longValue)
        }
    }
    // Manual lyric browsing temporarily takes ownership of the list. Playback updates no longer
    // yank the reader back to the active line until the user explicitly resumes follow mode.
    LaunchedEffect(lyricsListDragged) {
        if (lyricsListDragged) followPlayback = false
    }
    LaunchedEffect(activeIndex, followPlayback, lyricStyle.anchor, lyricStyle.scrollDurationMs) {
        if (followPlayback && activeIndex >= 0) {
            val target = (activeIndex - lyricStyle.anchor).coerceAtLeast(0)
            if (lyricStyle.scrollDurationMs <= 0) {
                listState.scrollToItem(target)
            } else {
                listState.animateScrollToItem(target)
            }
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
        // R103 景深模糊：两团封面配色光斑按设置半径实时模糊，关闭时保持清晰光斑。
        Box(
            Modifier
                .fillMaxSize()
        ) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-56).dp, y = (-36).dp)
                    .size(250.dp)
                    .background(palette.first.copy(alpha = 0.34f), CircleShape)
                    .then(if (lyricStyle.blurEnabled) Modifier.blur(lyricStyle.blurStrength.dp) else Modifier)
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 64.dp, y = 72.dp)
                    .size(280.dp)
                    .background(palette.second.copy(alpha = 0.30f), CircleShape)
                    .then(if (lyricStyle.blurEnabled) Modifier.blur(lyricStyle.blurStrength.dp) else Modifier)
            )
        }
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
                    Icon(
                        Icons.Default.KeyboardArrowLeft,
                        MusicLyricsText.BACK_TO_ARTWORK,
                        tint = Color.White.copy(alpha = 0.84f),
                    )
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        MusicLyricsText.TITLE,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        state.title.ifBlank { "未命名" },
                        color = Color.White.copy(alpha = 0.54f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (lyricStyle.simplePage) {
                    IconButton(onClick = onTogglePlay) {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            "播放/暂停",
                            tint = Color.White.copy(alpha = 0.88f),
                        )
                    }
                } else {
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
                            onClick = { applyLyricStyle(lyricStyle.copy(showTranslation = !showTranslations)) },
                            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                        ) {
                            Text(if (showTranslations) "译文开" else "译文关", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (displayedLyrics.any { !it.romanization.isNullOrBlank() }) {
                        TextButton(
                            onClick = { applyLyricStyle(lyricStyle.copy(showRomanization = !showRomanization)) },
                            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                        ) {
                            Text(if (showRomanization) "罗马音开" else "罗马音关", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    LyricClockText(
                        progress = wordProgressState,
                        color = Color.White.copy(alpha = 0.54f),
                        modifier = Modifier.padding(end = 2.dp),
                    )
                }
                IconButton(onClick = { showLyricsStyleSheet = true }) {
                    Icon(
                        Icons.Default.Tune,
                        MusicLyricsText.STYLE,
                        tint = if (lyricStyle.simplePage) Color.White.copy(alpha = 0.64f) else palette.first,
                    )
                }
            }

            if (displayedLyrics.isNotEmpty() && !lyricStyle.simplePage) {
                // 歌词快捷自定义：字号 A-/A+ 与逐字播放颜色色点，直接生效并持久化到歌词样式。
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                applyLyricStyle(
                                    lyricStyle.copy(
                                        fontSize = (lyricStyle.fontSize - 1)
                                            .coerceAtLeast(MusicLyricsRules.MIN_FONT_SIZE)
                                    )
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text("A-", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) }
                    Text(
                        "字号 ${lyricStyle.fontSize}",
                        color = Color.White.copy(alpha = 0.64f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                applyLyricStyle(
                                    lyricStyle.copy(
                                        fontSize = (lyricStyle.fontSize + 1)
                                            .coerceAtMost(MusicLyricsRules.MAX_FONT_SIZE)
                                    )
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text("A+", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.width(6.dp))
                    MusicLyricsRules.KARAOKE_COLORS.forEach { argb ->
                        val selected = lyricStyle.karaokeColorArgb == argb
                        Box(
                            Modifier
                                .padding(horizontal = 2.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                                    shape = CircleShape,
                                )
                                .clickable { applyLyricStyle(lyricStyle.copy(karaokeColorArgb = argb)) }
                        )
                    }
                }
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
                        onClick = { persistOffsetSettings(offsetSettings.adjustTrack(trackKey, -LyricsOffsetSettings.STEP_MS)) },
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                    ) { Text("-0.2s", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall) }
                    Text(
                        formatLyricsOffsetSigned(lyricOffsetMs),
                        color = palette.first,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    TextButton(
                        onClick = { persistOffsetSettings(offsetSettings.adjustTrack(trackKey, LyricsOffsetSettings.STEP_MS)) },
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                    ) { Text("+0.2s", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall) }
                    if (trackOffsetMs != 0) {
                        TextButton(
                            onClick = { persistOffsetSettings(offsetSettings.clearTrack(trackKey)) },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                        ) { Text(LyricsOffsetText.RESET, color = palette.first, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${LyricsOffsetText.TRACKS} ${formatLyricsOffsetLabel(trackOffsetMs)} · ${LyricsOffsetText.GLOBAL} ${formatLyricsOffsetLabel(globalOffsetMs)}",
                        color = Color.White.copy(alpha = 0.46f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TextButton(
                        onClick = { showOffsetDialog = true },
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                    ) { Text(LyricsOffsetText.SETTINGS, color = palette.first, style = MaterialTheme.typography.labelSmall) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = requestExportLyrics,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) { Text(MusicLyricsText.EXPORT, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall) }
                }
            }

            if (!lyricStyle.simplePage && state.durationMs > 0L) {
                LinearProgressIndicator(
                    progress = { com.toolbox.allinone.ui.animation.safeProgress(wordProgressState.longValue.toFloat() / state.durationMs) },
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
                            MusicLyricsText.EMPTY,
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
                        TextButton(
                            onClick = requestExportLyrics,
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.62f)),
                        ) {
                            Text(MusicLyricsText.EXPORT, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        // 【视觉】歌词上下渐隐（景深感）：只影响绘制，不影响点词跳转；R103 可关闭
                        modifier = Modifier.fillMaxWidth().weight(1f).then(
                            if (lyricStyle.fadeEnabled) Modifier.verticalFadeMask() else Modifier
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        itemsIndexed(
                            items = displayedLyrics,
                            key = { index, line -> "lyric:$index:${line.timeMs}:${line.text.hashCode()}" },
                        ) { index, line ->
                            val active = index == activeIndex
                            // R72：当前歌词行放大/淡入遵循应用动效开关；关闭动效时直接切到终值。
                            val scale by animateFloatAsState(
                                targetValue = if (active) 1f else 0.94f,
                                animationSpec = if (lyricMotionEnabled) {
                                    spring(dampingRatio = 0.82f, stiffness = 380f)
                                } else {
                                    snap()
                                },
                                label = "lyricScale",
                            )
                            val alpha by animateFloatAsState(
                                targetValue = if (active) 1f else 0.42f,
                                animationSpec = if (lyricMotionEnabled) {
                                    tween(
                                        if (lyricStyle.scrollDurationMs > 0) lyricStyle.scrollDurationMs.coerceAtLeast(1)
                                        else (180f * lyricMotionScale).toInt().coerceAtLeast(1)
                                    )
                                } else {
                                    snap()
                                },
                                label = "lyricAlpha",
                            )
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
                                    val karaokeText = remember(line.words) { line.words.joinToString("") { it.text } }
                                    KaraokeWipeText(
                                        text = karaokeText,
                                        words = line.words,
                                        progress = wordProgressState,
                                        baseColor = lyricBaseColor.copy(alpha = 0.38f),
                                        sungColor = lyricKaraokeColor,
                                        fontSize = lyricActiveSize,
                                        fontWeight = lyricStyleWeight,
                                        fontFamily = lyricFontFamily,
                                        lineHeight = lyricActiveLineHeight,
                                        letterSpacing = lyricLetterSpacing,
                                        shadow = lyricGlow,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    Text(
                                        line.text,
                                        fontSize = if (active) lyricActiveSize else lyricInactiveSize,
                                        fontWeight = if (active) lyricStyleWeight else lyricInactiveWeight,
                                        fontFamily = lyricFontFamily,
                                        lineHeight = if (active) lyricActiveLineHeight else lyricInactiveLineHeight,
                                        letterSpacing = lyricLetterSpacing,
                                        style = TextStyle(shadow = lyricGlow),
                                        color = if (active) lyricBaseColor else lyricBaseColor.copy(alpha = 0.58f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (showTranslations) {
                                    (line.translation ?: translations[line.timeMs])?.takeIf { it.isNotBlank() }?.let { trans ->
                                        Text(
                                            trans,
                                            fontSize = if (active) lyricTransActiveSize else lyricTransInactiveSize,
                                            fontFamily = lyricFontFamily,
                                            color = lyricBaseColor.copy(alpha = if (active) 0.66f else 0.40f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        )
                                    }
                                }
                                // 罗马音是独立开关，即使关闭译文也要继续显示
                                if (showRomanization) {
                                    line.romanization?.takeIf { it.isNotBlank() }?.let { roman ->
                                        val timedRomanization = line.romanizationWords
                                        if (active && timedRomanization.isNotEmpty()) {
                                            val romanText = remember(timedRomanization) { timedRomanization.joinToString("") { it.text } }
                                            KaraokeWipeText(
                                                text = romanText,
                                                words = timedRomanization,
                                                progress = wordProgressState,
                                                baseColor = lyricBaseColor.copy(alpha = 0.32f),
                                                sungColor = lyricBaseColor.copy(alpha = 0.82f),
                                                fontSize = lyricPhoneticActiveSize,
                                                fontWeight = FontWeight.Normal,
                                                fontFamily = lyricFontFamily,
                                                letterSpacing = lyricLetterSpacing,
                                                modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                                            )
                                        } else {
                                            Text(
                                                roman,
                                                fontSize = if (active) lyricPhoneticActiveSize else lyricPhoneticInactiveSize,
                                                fontFamily = lyricFontFamily,
                                                color = lyricBaseColor.copy(alpha = if (active) 0.56f else 0.32f),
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
    if (showOffsetDialog) {
        LyricsOffsetSettingsDialog(
            settings = offsetSettings,
            trackKey = trackKey,
            onSettingsChange = { persistOffsetSettings(it) },
            onRequestClearAll = { showClearOffsetsConfirm = true },
            onDismiss = { showOffsetDialog = false },
        )
    }
    if (showClearOffsetsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearOffsetsConfirm = false },
            title = { Text(LyricsOffsetText.CLEAR_CONFIRM) },
            text = { Text(LyricsOffsetText.CLEAR_HINT) },
            confirmButton = {
                TextButton(onClick = {
                    persistOffsetSettings(offsetSettings.clearAllTracks())
                    showClearOffsetsConfirm = false
                }) { Text(LyricsOffsetText.CLEAR_ACTION) }
            },
            dismissButton = {
                TextButton(onClick = { showClearOffsetsConfirm = false }) { Text(LyricsOffsetText.CANCEL) }
            },
        )
    }
    if (showLyricsStyleSheet) {
        MusicLyricsSheet(
            style = lyricStyle,
            offsetSummary = lyricOffsetSummary,
            onStyleChange = { applyLyricStyle(it) },
            onImportFont = {
                lyricFontPicker.launch(arrayOf("font/*", "application/octet-stream", "*/*"))
            },
            onDeleteFont = {
                MusicLyricsFontStore.deleteFont(lyricStyle.customFontPath)
                applyLyricStyle(
                    lyricStyle.copy(
                        font = MusicLyricsFont.SYSTEM,
                        customFontPath = "",
                        customFontName = "",
                    )
                )
            },
            onOpenOffset = {
                showLyricsStyleSheet = false
                showOffsetDialog = true
            },
            onCopyLyrics = copyLyrics,
            onExportLyrics = requestExportLyrics,
            onImportLyrics = {
                lyricPicker.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            },
            onDismiss = { showLyricsStyleSheet = false },
        )
    }
}

@Composable
private fun LyricsOffsetSettingsDialog(
    settings: LyricsOffsetSettings,
    trackKey: String,
    onSettingsChange: (LyricsOffsetSettings) -> Unit,
    onRequestClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val trackMs = settings.trackOffset(trackKey)
    val globalMs = settings.globalMs.coerceIn(-LyricsOffsetSettings.MAX_OFFSET_MS, LyricsOffsetSettings.MAX_OFFSET_MS)
    val effectiveMs = settings.effectiveOffset(trackKey)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(LyricsOffsetText.TRACK) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    LyricsOffsetText.STEP_HINT,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LyricsOffsetAdjustBlock(
                    label = LyricsOffsetText.GLOBAL,
                    valueText = formatLyricsOffsetLabel(globalMs),
                    canReset = globalMs != 0,
                    onMinus = { onSettingsChange(settings.adjustGlobal(-LyricsOffsetSettings.STEP_MS)) },
                    onPlus = { onSettingsChange(settings.adjustGlobal(LyricsOffsetSettings.STEP_MS)) },
                    onReset = { onSettingsChange(settings.withGlobal(0)) },
                )
                LyricsOffsetAdjustBlock(
                    label = LyricsOffsetText.TRACKS,
                    valueText = formatLyricsOffsetLabel(trackMs),
                    canReset = trackMs != 0,
                    onMinus = { onSettingsChange(settings.adjustTrack(trackKey, -LyricsOffsetSettings.STEP_MS)) },
                    onPlus = { onSettingsChange(settings.adjustTrack(trackKey, LyricsOffsetSettings.STEP_MS)) },
                    onReset = { onSettingsChange(settings.clearTrack(trackKey)) },
                )
                Text(
                    "${LyricsOffsetText.TRACKS} · ${formatLyricsOffsetTracksCount(settings.adjustedTrackCount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "本曲生效偏移：${formatLyricsOffsetLabel(effectiveMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = onRequestClearAll,
                    enabled = settings.adjustedTrackCount > 0,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                ) { Text(LyricsOffsetText.CLEAR) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(LyricsOffsetText.DONE) }
        },
    )
}

@Composable
private fun LyricsOffsetAdjustBlock(
    label: String,
    valueText: String,
    canReset: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onReset: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                onClick = onMinus,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) { Text("-0.2s") }
            TextButton(
                onClick = onPlus,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) { Text("+0.2s") }
            if (canReset) {
                TextButton(
                    onClick = onReset,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) { Text(LyricsOffsetText.RESET) }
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
    onOpenSleepSettings: () -> Unit,
    onOpenSourceQuality: () -> Unit,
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
            Text("倍速播放与睡眠定时", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            QfSlider(
                value = currentSpeed,
                onValueChange = onSpeed,
                onValueChangeFinished = { onSpeedFinished(currentSpeed) },
                valueRange = 0.5f..3f,
                steps = 9,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            SpeedDetentTicks(currentSpeed)
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0.5x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("1.0x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("2.0x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("3.0x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(22.dp))
            Text("音源与音质", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = QfShape.medium,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(QfShape.medium)
                    .clickable(onClick = onOpenSourceQuality),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${MusicPlaybackPreferences.sourceDisplayName(currentSource)} · ${MusicPlaybackPreferences.qualityDisplayName(currentQuality)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "点此打开音源/音质面板：整行选择卡、切换进度与失败原因都会明确显示",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Default.KeyboardArrowRight, "切换音源与音质", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "此处只显示已保存的偏好；当前实际出声的音源/音质以播放页胶囊和切换面板顶部为准。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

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
            Text(MusicSleepText.TITLE, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            val sleepOptions = listOf(0) + MusicSleep.DURATION_OPTIONS.take(5)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sleepOptions.chunked(3).forEach { rowOptions ->
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowOptions.forEach { minutes ->
                            val label = if (minutes == 0) MusicSleepText.WARN_OFF_SHORT else "${minutes}分"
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
            TextButton(onClick = onOpenSleepSettings, modifier = Modifier.align(Alignment.End)) { Text(MusicSleepText.MORE) }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("关闭") }
        }
    }
}
@Composable
private fun LyricClockText(
    progress: State<Long>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    // 派生到“秒”粒度：进度每帧变化但时钟文本每秒才重组一次
    val label by remember { derivedStateOf { formatMs(progress.value) } }
    Text(label, color = color, style = MaterialTheme.typography.labelSmall, modifier = modifier)
}

private fun clampLyricPosition(positionMs: Long, durationMs: Long): Long {
    val safe = positionMs.coerceAtLeast(0L)
    return if (durationMs > 0L) safe.coerceAtMost(durationMs) else safe
}

/**
 * 逐字歌词：Text 只排版一次，进度每帧只在绘制阶段读取。
 * 在文字上方用 clipRect + drawText 叠一层亮色，按词内时间线性推进擦除位置，
 * 不重建 AnnotatedString、不触发重组与重排，帧率跟随屏幕刷新。
 */
@Composable
private fun KaraokeWipeText(
    text: String,
    words: List<LyricWord>,
    progress: State<Long>,
    baseColor: Color,
    sungColor: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
    fontFamily: FontFamily? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    shadow: Shadow? = null,
) {
    // 用普通数组持有排版结果，避免 onTextLayout 回写 State 触发额外重组
    val layoutHolder = remember(text) { arrayOfNulls<TextLayoutResult>(1) }
    val wordRanges = remember(words, text) {
        var cursor = 0
        words.map { word ->
            val start = cursor
            cursor += word.text.length
            Triple(start, cursor, word)
        }
    }
    val totalLength = text.length
    Text(
        text = text,
        color = baseColor,
        fontSize = fontSize,
        fontWeight = fontWeight,
        textAlign = textAlign,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
        style = TextStyle(fontFamily = fontFamily, shadow = shadow),
        onTextLayout = { result -> layoutHolder[0] = result },
        modifier = modifier.drawWithContent {
            drawContent()
            val result = layoutHolder[0] ?: return@drawWithContent
            if (totalLength <= 0 || result.lineCount <= 0) return@drawWithContent
            val now = progress.value
            // 扫过的字符位置（浮点）：词结束后停在词尾，词与词之间的空隙不提前推进
            var charPos = 0f
            for ((start, end, word) in wordRanges) {
                val wordStart = word.startMs
                val wordEnd = wordStart + word.durationMs.coerceAtLeast(1L)
                when {
                    now >= wordEnd -> charPos = end.toFloat()
                    now >= wordStart -> {
                        val fraction = ((now - wordStart).toFloat() / (wordEnd - wordStart).toFloat()).coerceIn(0f, 1f)
                        charPos = start + (end - start) * fraction
                        break
                    }
                    else -> break
                }
            }
            if (charPos <= 0f) return@drawWithContent
            val clamped = charPos.coerceIn(0f, totalLength.toFloat())
            val lastIndex = (totalLength - 1).coerceAtLeast(0)
            val charIndex = clamped.toInt().coerceIn(0, lastIndex)
            val lineCount = result.lineCount
            val completed = clamped >= totalLength.toFloat()
            val currentLine = if (completed) {
                lineCount - 1
            } else {
                result.getLineForOffset(charIndex).coerceIn(0, lineCount - 1)
            }
            for (line in 0..currentLine) {
                val top = result.getLineTop(line)
                val bottom = result.getLineBottom(line)
                val left = result.getLineLeft(line)
                val right = result.getLineRight(line)
                val sweepX = if (completed || line < currentLine) {
                    right
                } else {
                    val box = result.getBoundingBox(charIndex)
                    val frac = clamped - charIndex.toFloat()
                    (box.left + (box.right - box.left) * frac).coerceIn(left, right)
                }
                if (sweepX > left) {
                    clipRect(left = left, top = top, right = sweepX, bottom = bottom) {
                        drawText(result, color = sungColor)
                    }
                }
            }
        },
    )
}

@Composable
private fun PlayerMetaChip(
    text: String,
    emphasized: Boolean,
    mutedInk: Color,
    accent: Color,
    surface: Color,
    line: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (emphasized) accent.copy(alpha = 0.15f) else surface)
            .border(
                width = 0.7.dp,
                color = if (emphasized) accent.copy(alpha = 0.32f) else line,
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
            color = if (emphasized) accent else mutedInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerActionTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    mutedInk: Color,
    accent: Color,
    surface: Color,
    line: Color,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val tileShape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(tileShape)
            .background(if (active) accent.copy(alpha = 0.16f) else surface)
            .border(0.7.dp, if (active) accent.copy(alpha = 0.34f) else line, tileShape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon, null,
            modifier = Modifier.size(20.dp),
            tint = if (active) accent else mutedInk.copy(alpha = 0.92f),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) accent else mutedInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerCircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    background: Color,
    tint: Color,
    iconSize: androidx.compose.ui.unit.Dp = 18.dp,
    onClick: () -> Unit,
) {
    // 48dp 触控热区 + 38dp 圆形视觉；用 Box.clickable 避免 M3 IconButton 最小尺寸覆盖导致顶部按钮被挤压/点不到。
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, modifier = Modifier.size(iconSize), tint = tint)
        }
    }
}

@Composable
private fun PlayerToast(text: String, error: Boolean, ink: Color, voyage: Boolean) {
    val bg = if (error) MaterialTheme.colorScheme.error.copy(alpha = 0.20f)
    else if (voyage) MusicVoyage.Cream.copy(alpha = 0.10f)
    else Color.White.copy(alpha = 0.10f)
    val border = if (error) MaterialTheme.colorScheme.error.copy(alpha = 0.40f)
    else if (voyage) MusicVoyage.Cream.copy(alpha = 0.16f)
    else Color.White.copy(alpha = 0.14f)
    Box(
        modifier = Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(0.7.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text,
            color = if (error) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.88f),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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

/**
 * 手势反馈浮层：图标 + 标签 + 百分比 + 16 格刻度条。
 * 刻度用 ζ0.42 / 650 的弹簧跟随（略过冲后落定），与全局按压回弹同一套手感；
 * 亮度、音量、进度三种手势共用这一条，靠 label 区分。
 */
@Composable
private fun GestureFeedbackPanel(fb: GestureFeedback) {
    val feel = rememberFeelConfig()
    val shown by animateFloatAsState(
        targetValue = fb.progress.coerceIn(0f, 1f),
        animationSpec = if (feel.enabled) spring(dampingRatio = 0.42f, stiffness = 650f) else tween(0),
        label = "gestureFeedbackProgress",
    )
    val tickCount = 16
    val lit = (shown * tickCount).roundToInt().coerceIn(0, tickCount)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = when (fb.type) {
                    2 -> Icons.Default.Brightness6
                    3 -> Icons.Default.VolumeUp
                    else -> Icons.Default.DragIndicator
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(fb.label, color = Color.White, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(6.dp))
            Text(fb.detail, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.width(136.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(tickCount) { i ->
                val active = i < lit
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (active) 12.dp else 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = if (active) 0.95f else 0.25f))
                )
            }
        }
    }
}


/**
 * 倍速滑块的 11 个卡位刻度：0.5x–3.0x 每 0.25x 一格。
 * 当前落点那一格用 spring（ζ0.42 / 650）从 6dp 弹到 14dp 并换主题色，
 * 让"吸附到档位"这件事看得见（滑块本身 steps=9 已经是吸附的）。
 */
@Composable
private fun SpeedDetentTicks(value: Float) {
    val feel = rememberFeelConfig()
    val count = 11
    val activeIndex = ((value - 0.5f) / 0.25f).roundToInt().coerceIn(0, count - 1)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val active = i == activeIndex
            val h by animateDpAsState(
                targetValue = if (active) 14.dp else 6.dp,
                animationSpec = if (feel.enabled) spring(dampingRatio = 0.42f, stiffness = 650f) else tween(0),
                label = "speedDetentTick",
            )
            Box(
                modifier = Modifier
                    .width(if (active) 4.dp else 3.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
            )
        }
    }
}
