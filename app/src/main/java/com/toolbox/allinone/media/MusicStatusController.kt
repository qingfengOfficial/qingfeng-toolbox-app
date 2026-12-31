package com.toolbox.allinone.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.toolbox.allinone.R
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

enum class SuperLyricProbeStatus {
    CONNECTED,
    MISSING,
    OUTDATED,
    UNSUPPORTED,
}

data class SuperLyricProbe(
    val status: SuperLyricProbeStatus,
    val apiVersion: Int = 0,
)

/**
 * R98：SuperLyric 服务探测（只读，不绑定/不伪造连接）。
 *
 * 约束禁止新增依赖与 AIDL，因此仅通过反射 `android.os.ServiceManager.getService` 判断
 * `super_lyric.v4` / 旧 `super_lyric` 服务是否注册；`super_lyric.v4` 对应接口版本 4。
 * 不向第三方服务发布歌词，也不复制 SuperLyricApi 代码。
 */
object MusicStatusController {
    private const val SUPER_LYRIC_PACKAGE = "com.hchen.superlyric"
    private const val SERVICE_V4 = "super_lyric.v4"
    private const val SERVICE_LEGACY = "super_lyric"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun probeSuperLyric(context: Context? = null): SuperLyricProbe {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return SuperLyricProbe(SuperLyricProbeStatus.UNSUPPORTED)
        }
        if (binderServiceExists(SERVICE_V4)) {
            return SuperLyricProbe(SuperLyricProbeStatus.CONNECTED, apiVersion = 4)
        }
        val legacy = binderServiceExists(SERVICE_LEGACY)
        val installed = context != null && packageInstalled(context, SUPER_LYRIC_PACKAGE)
        return if (legacy || installed) {
            SuperLyricProbe(SuperLyricProbeStatus.OUTDATED, apiVersion = 0)
        } else {
            SuperLyricProbe(SuperLyricProbeStatus.MISSING)
        }
    }

    fun probeStatusText(probe: SuperLyricProbe): String = when (probe.status) {
        SuperLyricProbeStatus.CONNECTED -> MusicStatusRules.connectedText(probe.apiVersion)
        SuperLyricProbeStatus.MISSING -> MusicStatusText.LYRICS_MISSING
        SuperLyricProbeStatus.OUTDATED -> MusicStatusText.LYRICS_OUTDATED
        SuperLyricProbeStatus.UNSUPPORTED -> MusicStatusText.LYRICS_UNSUPPORTED
    }

    private fun binderServiceExists(name: String): Boolean = runCatching {
        val manager = Class.forName("android.os.ServiceManager")
        val getService = manager.getMethod("getService", String::class.java)
        getService.invoke(null, name) != null
    }.getOrDefault(false)

    private fun packageInstalled(context: Context, packageName: String): Boolean = runCatching {
        context.applicationContext.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)

    /** 应用设置并立即刷新状态栏通知；开启时后台补取当前歌曲歌词。 */
    fun applySettings(context: Context, settings: MusicStatusSettings): MusicStatusSettings {
        val appContext = context.applicationContext
        val saved = MusicStatusStore.save(appContext, settings)
        val state = runCatching { AppContainer.from(appContext).media.state.value }.getOrNull()
        if (state != null) {
            MusicStatusNotifier.update(
                appContext,
                uri = state.uri?.toString().orEmpty(),
                title = state.title,
                artist = state.artist,
                album = state.album,
                playing = state.isPlaying,
                positionMs = state.positionMs,
            )
            if (saved.enabled) {
                val uri = state.uri?.toString().orEmpty()
                scope.launch {
                    MusicStatusLyricRuntime.loadForTrack(appContext, uri, state.title, state.artist)
                }
            }
        } else if (!saved.enabled) {
            MusicStatusNotifier.cancel(appContext)
        }
        return saved
    }

    fun resetSettings(context: Context): MusicStatusSettings =
        applySettings(context, MusicStatusStore.DEFAULTS)
}

/** R98：当前歌曲歌词的内存缓存（供状态栏歌词通知读取，不落盘、不上传）。 */
object MusicStatusLyricRuntime {
    @Volatile private var currentUri: String = ""
    @Volatile private var lines: List<LyricLine> = emptyList()
    @Volatile var isShowing: Boolean = false

    fun updateLyrics(uri: String, lines: List<LyricLine>) {
        if (uri.isBlank()) return
        currentUri = uri
        this.lines = lines
    }

    fun linesFor(uri: String): List<LyricLine> =
        if (uri.isNotBlank() && uri == currentUri) lines else emptyList()

    fun hasLines(uri: String): Boolean = uri.isNotBlank() && uri == currentUri && lines.isNotEmpty()

    fun clear() {
        currentUri = ""
        lines = emptyList()
    }

    suspend fun loadForTrack(context: Context, uri: String, title: String, artist: String) {
        if (uri.isBlank() || hasLines(uri)) return
        val songId = runCatching { MusicApiClient.songIdForUrl(context.applicationContext, uri) }.getOrNull()
            ?: return
        val payload = MusicLyricsCache.get(songId)
            ?: runCatching { MusicApiClient.lyricDetailedAny(songId) }.getOrNull()?.also {
                MusicLyricsCache.put(songId, it)
            }
            ?: return
        val merged = runCatching {
            LyricParser.parseMerged(
                yrc = payload.yrc,
                lrc = payload.lrc,
                translatedLrc = payload.translation,
                romanizedLrc = payload.roman,
            )
        }.getOrDefault(emptyList())
        if (merged.isNotEmpty()) updateLyrics(uri, merged)
    }
}

/** R98：独立常驻状态栏歌词通知（与播放控制通知分离，通道 music_status_lyric，ID 1002）。 */
object MusicStatusNotifier {
    const val CHANNEL_ID = "music_status_lyric"
    const val NOTIFICATION_ID = 1002
    @Volatile private var lastSignature: String? = null

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(CHANNEL_ID, MusicStatusText.CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW)
        channel.description = "在状态栏显示当前歌词"
        channel.setShowBadge(false)
        runCatching { manager.createNotificationChannel(channel) }
    }

    fun update(
        context: Context,
        uri: String,
        title: String,
        artist: String,
        album: String,
        playing: Boolean,
        positionMs: Long,
    ) {
        val appContext = context.applicationContext
        val settings = MusicStatusStore.load(appContext)
        if (!settings.enabled) {
            cancel(appContext)
            return
        }
        val lines = MusicStatusLyricRuntime.linesFor(uri)
        val offsetMs = if (settings.followOffset) {
            runCatching { LyricsOffsetStore.load(appContext).effectiveOffset(lyricsTrackKey(uri, title, artist)) }
                .getOrDefault(0)
        } else {
            0
        }
        val text = MusicStatusRules.statusBarText(
            settings = settings,
            title = title,
            album = album,
            lines = lines,
            positionMs = positionMs,
            isCasting = false,
            offsetMs = offsetMs,
        )
        if (text.isNullOrBlank()) {
            cancel(appContext)
            return
        }
        val notificationTitle = MusicStatusRules.notificationTitle(settings, title, album)
        val signature = "$uri|$notificationTitle|$text|$artist|$playing"
        if (signature == lastSignature) return
        ensureChannel(appContext)
        val contentIntent = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, com.toolbox.allinone.MainActivity::class.java)
                .putExtra("com.toolbox.allinone.widget.ROUTE", "media_player"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notify_music)
            .setContentTitle(notificationTitle)
            .setContentText(text)
            .setSubText(artist.takeIf { it.isNotBlank() })
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val posted = runCatching {
            manager?.notify(NOTIFICATION_ID, builder.build())
            manager != null
        }.getOrDefault(false)
        if (posted) {
            lastSignature = signature
            MusicStatusLyricRuntime.isShowing = true
        }
    }

    fun cancel(context: Context) {
        val manager = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        runCatching { manager?.cancel(NOTIFICATION_ID) }
        lastSignature = null
        MusicStatusLyricRuntime.isShowing = false
    }
}
