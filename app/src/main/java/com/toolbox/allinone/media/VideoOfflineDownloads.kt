package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.offline.DownloadHelper
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.source.MediaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * HLS/DASH 离线缓存。清单与分片交给 Media3 DownloadManager 管理；
 * 队列只保存任务摘要，真正的进度从 DownloadIndex 读回。
 *
 * 缓存放在应用私有目录，不进入 MediaStore；卸载应用会一起删除。
 * 请求头按 manifest 的 origin 注册，分片请求复用同一组头，避免把 token 写进任务 JSON。
 */
internal object VideoOfflineDownloads {
    const val CACHE_DIR = "video_offline"
    const val SCHEME = "offline://"
    private const val MAX_HEADER_ORIGINS = 32

    data class EnqueueResult(
        val offlineId: String,
        val downloadId: Long,
        val title: String,
        val relativePath: String,
    )

    data class State(
        val offlineId: String,
        val state: Int,
        val bytesDownloaded: Long,
        val contentLength: Long,
        val failureReason: Int,
    )

    private val lock = Any()
    private val executor = Executors.newFixedThreadPool(2)
    private val headersByOrigin = ConcurrentHashMap<String, Map<String, String>>()

    @Volatile private var cache: SimpleCache? = null
    @Volatile private var database: StandaloneDatabaseProvider? = null
    @Volatile private var manager: DownloadManager? = null

    fun isManifestUrl(url: String): Boolean = isManifestVideoUrl(url)

    fun offlineIdFor(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        return "v_" + digest.take(16).joinToString("") { "%02x".format(it) }
    }

    fun downloadIdFor(offlineId: String): Long {
        val value = offlineId.hashCode().toLong()
        return if (value > 0L) value else -value
    }

    fun cacheSizeBytes(context: Context): Long {
        // Avoid opening the cache database for users who never enabled offline video.
        return runCatching {
            if (!File(context.applicationContext.filesDir, CACHE_DIR).exists()) 0L
            else cache(context).cacheSpace
        }.getOrDefault(0L)
    }

    fun cache(context: Context): SimpleCache = synchronized(lock) {
        cache ?: SimpleCache(
            File(context.applicationContext.filesDir, CACHE_DIR),
            NoOpCacheEvictor(),
            database(context),
        ).also { cache = it }
    }

    fun downloadManager(context: Context): DownloadManager = synchronized(lock) {
        manager ?: DownloadManager(
            context.applicationContext,
            database(context),
            cache(context),
            resolvingFactory(context),
            executor,
        ).also {
            it.maxParallelDownloads = 2
            it.minRetryCount = 3
            manager = it
        }
    }

    /** 解析清单并交给 DownloadService。必须在主线程调用 DownloadHelper.prepare。 */
    suspend fun enqueue(
        context: Context,
        entry: VideoEntry,
        headersJson: String,
    ): EnqueueResult {
        require(isManifestVideoUrl(entry.url)) { "不是 HLS/DASH 清单地址" }
        require(entry.url.startsWith("https://") || entry.url.startsWith("http://")) {
            "离线缓存只支持 HTTP(S) 清单"
        }
        val headers = parseDownloadHeaders(headersJson).toMap()
        registerHeaders(entry.url, headers)
        val offlineId = offlineIdFor(entry.url)
        val mimeType = manifestMimeType(entry.url)
        val request = withContext(Dispatchers.Main) {
            prepareRequest(context, entry.url, mimeType, headers, offlineId)
        }
        DownloadService.sendAddDownload(
            context,
            VideoOfflineDownloadService::class.java,
            request,
            true,
        )
        return EnqueueResult(
            offlineId = offlineId,
            downloadId = downloadIdFor(offlineId),
            title = entry.title.ifBlank { "未命名视频" }.take(180),
            relativePath = "应用私有缓存 · ${entry.title.ifBlank { "未命名视频" }.take(80)}",
        )
    }

    fun states(context: Context): List<State> = runCatching {
        val downloads = downloadManager(context).downloadIndex.getDownloads()
        downloads.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val item = cursor.download
                    add(
                        State(
                            offlineId = item.request.id,
                            state = item.state,
                            bytesDownloaded = item.getBytesDownloaded().coerceAtLeast(0L),
                            contentLength = item.contentLength.coerceAtLeast(0L),
                            failureReason = item.failureReason,
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    fun remove(context: Context, offlineId: String) {
        DownloadService.sendRemoveDownload(
            context,
            VideoOfflineDownloadService::class.java,
            offlineId,
            false,
        )
    }

    fun removeFromCache(context: Context, offlineId: String) {
        runCatching { downloadManager(context).removeDownload(offlineId) }
    }

    /** Media3 1.5.1 exposes only queue-wide pause/resume, not per-download controls. */
    fun pauseAll(context: Context) {
        runCatching {
            DownloadService.sendPauseDownloads(context, VideoOfflineDownloadService::class.java, false)
        }
    }

    fun resumeAll(context: Context) {
        runCatching {
            DownloadService.sendResumeDownloads(context, VideoOfflineDownloadService::class.java, false)
        }
    }

    fun createMediaSource(context: Context, offlineId: String, headersJson: String): MediaSource? {
        val download = runCatching {
            downloadManager(context).downloadIndex.getDownload(offlineId)
        }.getOrNull() ?: return null
        registerHeaders(download.request.uri.toString(), parseDownloadHeaders(headersJson).toMap())
        return runCatching {
            DownloadHelper.createMediaSource(download.request, cacheDataSourceFactory(context))
        }.getOrNull()
    }

    private suspend fun prepareRequest(
        context: Context,
        url: String,
        mimeType: String,
        headers: Map<String, String>,
        offlineId: String,
    ): DownloadRequest = suspendCancellableCoroutine { continuation ->
        val helper = DownloadHelper.forMediaItem(
            context.applicationContext,
            MediaItem.Builder().setUri(Uri.parse(url)).setMimeType(mimeType).build(),
            DefaultRenderersFactory(context.applicationContext),
            buildHttpFactory(headers),
        )
        var released = false
        fun releaseOnce() {
            if (!released) {
                released = true
                helper.release()
            }
        }
        continuation.invokeOnCancellation { releaseOnce() }
        helper.prepare(object : DownloadHelper.Callback {
            override fun onPrepared(helper: DownloadHelper) {
                runCatching { helper.getDownloadRequest(null).copyWithId(offlineId) }
                    .onSuccess {
                        releaseOnce()
                        if (continuation.isActive) continuation.resume(it)
                    }
                    .onFailure {
                        releaseOnce()
                        if (continuation.isActive) continuation.resumeWithException(it)
                    }
            }

            override fun onPrepareError(helper: DownloadHelper, error: IOException) {
                releaseOnce()
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        })
    }

    private fun database(context: Context): StandaloneDatabaseProvider = synchronized(lock) {
        database ?: StandaloneDatabaseProvider(context.applicationContext).also { database = it }
    }

    private fun buildHttpFactory(headers: Map<String, String>): DataSource.Factory =
        DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(headers)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)

    private fun resolvingFactory(context: Context): DataSource.Factory {
        val base = DefaultDataSource.Factory(context.applicationContext, DefaultHttpDataSource.Factory())
        return ResolvingDataSource.Factory(base) { spec ->
            headersFor(spec.uri).takeIf { it.isNotEmpty() }?.let { spec.withRequestHeaders(it) } ?: spec
        }
    }

    private fun cacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val base = DefaultDataSource.Factory(context.applicationContext, DefaultHttpDataSource.Factory())
        val upstream = ResolvingDataSource.Factory(base) { spec ->
            headersFor(spec.uri).takeIf { it.isNotEmpty() }?.let { spec.withRequestHeaders(it) } ?: spec
        }
        return CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun registerHeaders(url: String, headers: Map<String, String>) {
        if (headers.isEmpty()) return
        val origin = originOf(url) ?: return
        if (headersByOrigin.size >= MAX_HEADER_ORIGINS && !headersByOrigin.containsKey(origin)) {
            headersByOrigin.keys.firstOrNull()?.let(headersByOrigin::remove)
        }
        headersByOrigin[origin] = headers
    }

    private fun headersFor(uri: Uri): Map<String, String> =
        originOf(uri.toString())?.let(headersByOrigin::get).orEmpty()

    private fun originOf(url: String): String? = runCatching {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase() ?: return@runCatching null
        val authority = uri.encodedAuthority ?: return@runCatching null
        "$scheme://$authority"
    }.getOrNull()

    private fun manifestMimeType(url: String): String {
        val extension = Uri.parse(url).lastPathSegment.orEmpty().substringAfterLast('.', "").lowercase()
        return when (extension) {
            "m3u8", "m3u" -> "application/x-mpegURL"
            "mpd" -> "application/dash+xml"
            else -> error("不支持的清单扩展名：$extension")
        }
    }
}
