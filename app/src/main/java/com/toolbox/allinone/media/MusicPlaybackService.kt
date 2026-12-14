package com.toolbox.allinone.media
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.IBinder
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.toolbox.allinone.R
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 音乐播放前台服务 + MediaSession。
 *
 * 【为什么要补】原实现只有普通 `notify()`，播放时进程仍是普通后台优先级：
 * - 锁屏 / 切后台随时被系统回收，音乐放着放着就断了
 * - 没有 MediaSession → 蓝牙线控、系统媒体中心、Android Auto、耳机按键、媒体恢复全部不可用
 * - Android 14+ 对 FGS 强校验 `foregroundServiceType`，不声明 `mediaPlayback` 时 `startForeground` 直接抛异常
 *
 * 【设计】服务本身不维护播放状态 —— 播放状态只有一份（[com.toolbox.allinone.data.media.MediaPlaybackRepository]），
 * 这里只负责：① 以前台服务保活进程 ② 挂一个 MediaSessionCompat 把控制权交给系统媒体中心。
 * 系统回调统一转发回 `AppContainer.from(this).media`，与通知栏按钮、小组件走同一条路径。
 */
class MusicPlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "media_playback"
        const val NOTIFICATION_ID = 1001
        private const val ACTION_PLAY = "com.toolbox.allinone.media.ACTION_PLAY"
        private const val ACTION_STOP = "com.toolbox.allinone.media.ACTION_STOP"
        private const val SESSION_TAG = "QFMusic"

        /** 供通知栏 MediaStyle 绑定；由 onCreate 写入、onDestroy 清空。 */
        @Volatile
        var sessionToken: MediaSessionCompat.Token? = null

        /** 当前 MediaSession 实例（供静态方法同步 Metadata 给系统媒体中心/锁屏）。 */
        @Volatile
        var currentSession: MediaSessionCompat? = null
        /** 最近一次 setMetadata 的歌曲签名（title|artist）：播停切换时签名相同 → 不重设 metadata，
         *  避免把带封面 metadata 覆盖成无封面基础版（这是"播放无封面、暂停有封面"的根因）。 */
        @Volatile
        private var lastMetaKey: String = ""
        /** 最近一次成功加载的封面（切歌/播停切换时复用，堵死"无封面窗口"）。 */
        @Volatile
        private var lastCover: android.graphics.Bitmap? = null
        /** 系统媒体中心 playbackState 同步：播放/暂停状态 + 进度 + 可用操作。
         *  由 MediaPlaybackRepository.publish() 每 500ms 调用（位置变化驱动），
         *  无 session 时（前台服务未起/已销毁）静默跳过，不抛异常。
         *  注意：这里【绝不能】setMetadata——setMetadata 是整体替换，500ms 覆盖会把
         *  postNotification 设的完整元数据（标题/歌手/专辑/封面）清掉，导致播放时无封面。 */
        fun syncPlaybackState(isPlaying: Boolean, positionMs: Long, durationMs: Long) {
            val s = currentSession ?: return
            runCatching {
                val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
                val actions = PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_STOP
                s.setPlaybackState(
                    PlaybackStateCompat.Builder()
                        .setActions(actions)
                        .setState(state, positionMs.coerceAtLeast(0L), 1f)
                        .build()
                )
            }
        }

        /** 启动前台保活。只在真正出声时调用；系统拒绝后台启动时降级为普通播放，不崩。 */
        fun start(context: Context) {
            val intent = Intent(context.applicationContext, MusicPlaybackService::class.java).setAction(ACTION_PLAY)
            runCatching { ContextCompat.startForegroundService(context.applicationContext, intent) }
                .onFailure {
                    MusicLog.e("player", "启动播放前台服务失败: ${it.javaClass.simpleName}: ${it.message}")
                }
        }

        /** 停止前台保活并撤下通知（用户主动停止播放时调用，暂停不需要调）。 */
        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, MusicPlaybackService::class.java).setAction(ACTION_STOP)
            runCatching { context.applicationContext.startService(intent) }
        }

        /** 封面异步加载协程作用域：IO 线程拉封面，不阻塞主线程/通知线程。 */
        private val coverScope = CoroutineScope(Dispatchers.IO)
        /** 封面代次计数器：每次通知刷新 +1，旧任务完成后发现代次过期则丢弃（防切歌竞态）。 */
        @Volatile
        private var coverGeneration = 0L
        /** 由 [MediaSessionNotifier] 调用：刷新前台通知内容。封面异步加载后自动带图。 */
        fun postNotification(context: Context, title: String, artist: String, isPlaying: Boolean) {
            // Android 13+ 通知权限：无权限时静默跳过（播放不受影响，仅无通知栏控制入口）
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val appCtx = context.applicationContext
            // 【切歌判定】签名相同 = 播停切换：不重设 metadata、不重拉封面，复用 lastCover。
            // 关键：播停切换若重设「无封面基础版」metadata，会把带封面 metadata 覆盖掉——
            // 这就是"暂停有封面、播放没封面"的根因（dumpsys 实证暂停态 size=4 含封面）。
            val metaKey = "$title|$artist"
            val sameSong = lastMetaKey == metaKey && metaKey.isNotBlank()
            if (!sameSong) {
                lastMetaKey = metaKey
                lastCover = null // 切歌：旧封面作废，等待本次异步加载
            }
            // 通知：切歌先发无封面版（弱网也不干等）；播停切换直接复用最近封面（有则带图）
            val cachedCover = if (sameSong) lastCover else null
            runCatching { nm.notify(NOTIFICATION_ID, buildNotification(appCtx, title, artist, isPlaying, cachedCover)) }
            if (sameSong) {
                // 播停切换：metadata 保持带封面不动（仅 playbackState 由 syncPlaybackState 更新）
                return
            }
            // 【切歌】立即同步基础 metadata（标题/歌手/时长/专辑；封面异步拉到后补 bitmap）
            runCatching {
                val st = AppContainer.from(appCtx).media.state.value
                val metaBuilder = android.support.v4.media.MediaMetadataCompat.Builder()
                    .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_TITLE, title)
                    .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
                    .putLong(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_DURATION, st?.durationMs ?: 0L)
                st?.album?.takeIf { it.isNotBlank() }?.let {
                    metaBuilder.putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ALBUM, it)
                }
                currentSession?.setMetadata(metaBuilder.build())
            }
            // 异步拉封面（IO 线程，走 fetchCoverPublic 的本地内嵌/网络/磁盘缓存）→ 带图重发
            val generation = ++coverGeneration
            coverScope.launch {
                val cover = runCatching {
                    val st = AppContainer.from(appCtx).media.state.value
                    fetchCoverPublic(appCtx, st.uri, st.coverUrl.takeIf { it.isNotBlank() })
                }.getOrNull()
                // 任务过期（切歌/停止后旧封面不该覆盖新通知）→ 丢弃
                if (cover == null || generation != coverGeneration) return@launch
                // 缓存封面：后续播停切换直接复用，不再走"无封面基础版覆盖"窗口
                lastCover = cover
                // The music widget reads only the local cover cache; refresh after this async
                // fetch so the artwork appears without making widget rendering perform network IO.
                runCatching { com.toolbox.allinone.widget.WidgetRefresh.music(appCtx) }
                if (android.os.Build.VERSION.SDK_INT >= 33 &&
                    appCtx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    return@launch
                }
                runCatching { nm.notify(NOTIFICATION_ID, buildNotification(appCtx, title, artist, isPlaying, cover)) }
                // 【系统媒体中心/锁屏同步】通知栏封面与 MediaSession Metadata 封面一致
                runCatching {
                    val st = AppContainer.from(appCtx).media.state.value
                    val metaBuilder = android.support.v4.media.MediaMetadataCompat.Builder()
                        .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_TITLE, title)
                        .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
                        .putLong(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_DURATION, st?.durationMs ?: 0L)
                    st?.album?.takeIf { it.isNotBlank() }?.let {
                        metaBuilder.putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ALBUM, it)
                    }
                    metaBuilder.putBitmap(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ALBUM_ART, cover)
                    currentSession?.setMetadata(metaBuilder.build())
                }
            }
        }

        fun cancelNotification(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.cancel(NOTIFICATION_ID) }
        }

        /** 通知渠道必须在服务与通知两处都能确保存在（服务可能早于 MediaSessionNotifier 创建）。 */
        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(CHANNEL_ID, "音乐播放", NotificationManager.IMPORTANCE_LOW)
            channel.description = "正在播放的音乐控制"
            runCatching { nm.createNotificationChannel(channel) }
        }

        internal fun buildNotification(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            cover: Bitmap? = null,
        ): Notification {
            ensureChannel(context)
            val contentIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, com.toolbox.allinone.MainActivity::class.java)
                    // 【点通知 → 播放器页】携带路由参数，MainActivity.onNewIntent 解析后跳转到当前播放歌曲的播放界面
                    .putExtra("com.toolbox.allinone.widget.ROUTE", "media_player"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notify_music)
                .setContentTitle(title.ifBlank { "正在播放" })
                .setContentText(artist.ifBlank { "未知歌手" })
                .setContentIntent(contentIntent)
                .setOngoing(isPlaying)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(action(context, R.drawable.ic_media_prev, "上一首", "prev"))
                .addAction(
                    action(
                        context,
                        if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play,
                        if (isPlaying) "暂停" else "播放",
                        if (isPlaying) "pause" else "play"
                    )
                )
                .addAction(action(context, R.drawable.ic_media_next, "下一首", "next"))
            // 第二行小字：专辑 · 音质（从播放状态读，避免改通知签名扩散调用点）
            val st = runCatching { AppContainer.from(context).media.state.value }.getOrNull()
            val subText = buildString {
                st?.album?.takeIf { it.isNotBlank() }?.let { append(it) }
                st?.playbackQuality?.takeIf { it.isNotBlank() }?.let {
                    if (isNotEmpty()) append(" · ")
                    append(it)
                }
            }
            if (subText.isNotEmpty()) builder.setSubText(subText)
            // 封面：异步加载成功后 setLargeIcon（右侧缩略图），失败/无封面则保持无图
            if (cover != null) {
                builder.setLargeIcon(cover)
            }
            // 有 MediaSession 时挂 MediaStyle：锁屏 / 系统媒体中心 / 蓝牙线控都能接管
            sessionToken?.let { token ->
                builder.setStyle(
                    androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(token)
                        .setShowActionsInCompactView(0, 1, 2)
                )
            }
            return builder.build()
        }

        private fun action(context: Context, icon: Int, label: String, act: String): NotificationCompat.Action {
            val intent = Intent(context, MediaControlReceiver::class.java).apply {
                setAction("com.toolbox.allinone.MEDIA_" + act.uppercase())
                putExtra("action", act)
            }
            val pi = PendingIntent.getBroadcast(
                context, act.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Action(icon, label, pi)
        }
    }

    private var session: MediaSessionCompat? = null

    /**
     * 耳机拔出/蓝牙断开自动暂停。ExoPlayer 自己只处理音频焦点（来电、导航播报），
     * 不会处理 ACTION_AUDIO_BECOMING_NOISY；不补这个接收器时，拔耳机后声音会从外放继续放。
     */
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                runCatching { media().pause() }
            }
        }
    }

    private fun media() = AppContainer.from(this).media

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure {
            MusicLog.w("player", "耳机拔出暂停接收器注册失败: ${it.javaClass.simpleName}: ${it.message}")
        }
        runCatching {
            val s = MediaSessionCompat(this, SESSION_TAG)
            s.setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    runCatching { media().play() }
                }

                override fun onPause() {
                    runCatching { media().pause() }
                }

                override fun onSkipToNext() {
                    runCatching { media().skipToNext() }
                }

                override fun onSkipToPrevious() {
                    runCatching { media().skipToPrevious() }
                }

                override fun onStop() {
                    runCatching { media().stop() }
                }
            })
            s.isActive = true
            session = s
            sessionToken = s.sessionToken
            currentSession = s
        }.onFailure {
            MusicLog.e("player", "MediaSession 创建失败: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return START_NOT_STICKY
        }
        val st = runCatching { media().state.value }.getOrNull()
        val notification = buildNotification(
            this,
            st?.title.orEmpty(),
            st?.artist.orEmpty(),
            st?.isPlaying ?: false,
        )
        runCatching {
            // minSdk=29，直接带 mediaPlayback 类型（Android 14+ 强校验，缺类型会抛 SecurityException）
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        }.onFailure {
            // Android 12+ 后台启动 FGS 受限时不能崩：退化为普通播放（少一层保活，但功能照常）
            MusicLog.e("player", "startForeground 失败: ${it.javaClass.simpleName}: ${it.message}")
            runCatching { stopSelf() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(noisyReceiver) }
        runCatching { session?.isActive = false }
        runCatching { session?.release() }
        session = null
        sessionToken = null
        currentSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
