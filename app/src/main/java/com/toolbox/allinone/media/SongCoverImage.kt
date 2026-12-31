package com.toolbox.allinone.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayOutputStream
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.Semaphore
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.security.MessageDigest

/**
 * 歌曲封面缩略图：本地 uri 优先读内嵌封面（AudioMetadataExtractor），
 * 其次网络 coverUrl 下载（HttpURLConnection，零新依赖），
 * 都没有则显示音符占位图标。带进程级内存缓存。
 */
private const val MAX_COVER_CACHE_ENTRIES = 96
private const val MAX_COVER_MEMORY_BYTES = 24L * 1024L * 1024L
private const val MAX_COVER_DOWNLOAD_BYTES = 5 * 1024 * 1024
private const val MAX_COVER_DECODE_PIXELS = 100_000_000L

private val coverCache = Collections.synchronizedMap(object : LinkedHashMap<String, Bitmap>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
        size > MAX_COVER_CACHE_ENTRIES
})

/** 同 URL 的多个列表项共享同一次下载/解码，避免快速滚动时重复占用带宽和 CPU。 */
private val inFlightRemoteCovers = ConcurrentHashMap<String, CompletableFuture<Bitmap?>>()
private val coverDownloadSemaphore = Semaphore(3)

private fun cachedCover(key: String): Bitmap? = coverCache[key]

private fun cacheCover(key: String, bitmap: Bitmap) {
    synchronized(coverCache) {
        coverCache[key] = bitmap
        var totalBytes = coverCache.values.sumOf { it.allocationByteCount.toLong() }
        if (totalBytes <= MAX_COVER_MEMORY_BYTES) return

        val iterator = coverCache.entries.iterator()
        while (totalBytes > MAX_COVER_MEMORY_BYTES && coverCache.size > 1 && iterator.hasNext()) {
            val entry = iterator.next()
            totalBytes -= entry.value.allocationByteCount.toLong()
            iterator.remove()
        }
    }
}

private fun diskCacheName(coverUrl: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(coverUrl.toByteArray(Charsets.UTF_8))
    return digest.take(16).joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}

/** 供播放器等外部组件复用的封面加载（同缓存），先本地内嵌、再网络 URL。 */
fun fetchCoverPublic(context: Context, uri: Uri?, coverUrl: String?): Bitmap? =
    fetchCover(context, uri, coverUrl)

/** Read an already cached cover without network access; safe for widget refresh/preview paths. */
fun loadCoverCachedPublic(context: Context, uri: Uri?, coverUrl: String?): Bitmap? {
    val sourceKey = uri?.let { "uri:${it}" } ?: coverUrl?.takeIf { it.isNotBlank() } ?: return null
    val widgetKey = "widget_cover:$sourceKey:${coverUrl.orEmpty()}"
    cachedCover(widgetKey)?.let { return it }

    val localSource = if (uri != null) {
        cachedCover(sourceKey) ?: AudioMetadataExtractor.readEmbeddedCover(context, uri)?.also {
            cacheCover(sourceKey, it)
        }
    } else null
    val remoteCacheSource = coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
        cachedCover(url) ?: diskCover(context, url)?.also { cacheCover(url, it) }
    }
    // Online tracks can expose a stream URI without embedded art; fall back to an already-cached
    // cover URL, but deliberately never fetch a new network image from a widget refresh.
    val source = localSource ?: remoteCacheSource ?: return null

    // RemoteViews sends the bitmap across Binder. Cap the desktop/preview copy at 256px so a
    // large embedded 720px cover cannot dominate the widget transaction or repeated refreshes.
    val maxEdge = 256
    val edge = maxOf(source.width, source.height)
    val widgetBitmap = if (edge <= maxEdge) source else {
        val ratio = maxEdge.toFloat() / edge.toFloat()
        Bitmap.createScaledBitmap(
            source,
            (source.width * ratio).toInt().coerceAtLeast(1),
            (source.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
    cacheCover(widgetKey, widgetBitmap)
    return widgetBitmap
}

/** 封面磁盘缓存目录：App 私有 cacheDir/cover_cache（Android 15+ 公共目录 File 读写受分区存储限制，
 *  无 MANAGE_EXTERNAL_STORAGE 时读自己写的文件也会 EACCES；私有目录读写稳定，仅牺牲 shell 可读）。 */
private fun coverCacheDir(context: Context): File {
    val dir = File(context.cacheDir, "cover_cache")
    if (!dir.exists()) dir.mkdirs()
    return dir
}

/** 按 URL 取磁盘缓存（无则 null）。 */
private fun diskCover(context: Context, coverUrl: String): Bitmap? {
    val file = File(coverCacheDir(context), "${diskCacheName(coverUrl)}.img")
    if (!file.exists() || file.length() == 0L) return null
    return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
}

/** 写磁盘缓存：临时文件完成后原子替换，避免进程中断留下半张图片。 */
private fun saveDiskCover(context: Context, coverUrl: String, bmp: Bitmap) {
    runCatching {
        val dir = coverCacheDir(context)
        val fileName = diskCacheName(coverUrl)
        val out = File(dir, "$fileName.img")
        val temp = File(dir, "$fileName.tmp")
        FileOutputStream(temp).use { stream ->
            check(bmp.compress(Bitmap.CompressFormat.JPEG, 85, stream)) { "封面缓存压缩失败" }
            stream.flush()
        }
        if (out.exists()) out.delete()
        if (!temp.renameTo(out)) {
            temp.delete()
            return@runCatching
        }

        // 写入后再淘汰，保证总文件数严格不超过 300（旧版会短暂达到 301）。
        val files = dir.listFiles()
            ?.filter { it.isFile && it.extension == "img" }
            ?.sortedBy { it.lastModified() }
            ?.toMutableList() ?: mutableListOf()
        while (files.size > 300) {
            files.removeAt(0).delete()
        }
    }
}

/** 有上限的流读取：拒绝超大 Content-Length，也防止服务端省略长度后无限灌入内存。 */
private fun readCoverBytes(input: java.io.InputStream, expectedLength: Long): ByteArray? {
    if (expectedLength > MAX_COVER_DOWNLOAD_BYTES) return null
    val initialCapacity = if (expectedLength in 1..MAX_COVER_DOWNLOAD_BYTES.toLong()) {
        expectedLength.toInt()
    } else 16 * 1024
    val output = ByteArrayOutputStream(initialCapacity)
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        total += count
        if (total > MAX_COVER_DOWNLOAD_BYTES) return null
        output.write(buffer, 0, count)
    }
    return output.toByteArray().takeIf { it.isNotEmpty() }
}

private fun downloadCover(context: Context, coverUrl: String): Bitmap? {
    if (!MusicNetworkPolicy.canUseOnline(context)) return null
    val parsedUrl = runCatching { URL(coverUrl) }.getOrNull() ?: return null
    if (parsedUrl.protocol != "http" && parsedUrl.protocol != "https") return null

    val connection = runCatching { parsedUrl.openConnection() as HttpURLConnection }.getOrNull() ?: return null
    coverDownloadSemaphore.acquire()
    try {
        connection.apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            instanceFollowRedirects = true
            useCaches = true
            setRequestProperty("User-Agent", "Mozilla/5.0")
            setRequestProperty("Accept", "image/avif,image/webp,image/png,image/jpeg,*/*;q=0.8")
        }
        if (connection.responseCode !in 200..299) return null
        val bytes = connection.inputStream.use { readCoverBytes(it, connection.contentLengthLong) } ?: return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        if (bounds.outWidth.toLong() * bounds.outHeight.toLong() > MAX_COVER_DECODE_PIXELS) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val edge = maxOf(decoded.width, decoded.height)
        if (edge <= 256) return decoded
        val ratio = 256f / edge.toFloat()
        return Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * ratio).toInt().coerceAtLeast(1),
            (decoded.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    } finally {
        connection.disconnect()
        coverDownloadSemaphore.release()
    }
}

/** Remote cover requests are coalesced by URL; all callers are expected to be on an IO dispatcher. */
private fun fetchRemoteCover(context: Context, coverUrl: String): Bitmap? {
    cachedCover(coverUrl)?.let { return it }

    // Register before disk lookup so concurrent rows do not decode the same cached file repeatedly.
    val pending = CompletableFuture<Bitmap?>()
    val existing = inFlightRemoteCovers.putIfAbsent(coverUrl, pending)
    if (existing != null) {
        return try {
            existing.get(15, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (_: ExecutionException) {
            null
        } catch (_: TimeoutException) {
            null
        }
    }

    try {
        // Another request may have filled the memory cache between the first lookup and registration.
        cachedCover(coverUrl)?.let { pending.complete(it); return it }
        diskCover(context, coverUrl)?.let { diskBitmap ->
            cacheCover(coverUrl, diskBitmap)
            pending.complete(diskBitmap)
            return diskBitmap
        }
        if (!MusicNetworkPolicy.canUseOnline(context)) {
            pending.complete(null)
            return null
        }
        val bitmap = downloadCover(context, coverUrl)
        if (bitmap != null) {
            cacheCover(coverUrl, bitmap)
            saveDiskCover(context, coverUrl, bitmap)
        }
        pending.complete(bitmap)
        return bitmap
    } catch (failure: Throwable) {
        pending.complete(null)
        if (failure is InterruptedException) Thread.currentThread().interrupt()
        return null
    } finally {
        inFlightRemoteCovers.remove(coverUrl, pending)
    }
}

private fun fetchCover(context: Context, uri: Uri?, coverUrl: String?): Bitmap? {
    // 1) 本地内嵌封面：先查内存 LRU，再解析文件；调用方需在 IO 线程执行。
    if (uri != null) {
        val key = "uri:${uri}"
        cachedCover(key)?.let { return it }
        AudioMetadataExtractor.readEmbeddedCover(context, uri)?.let { bitmap ->
            cacheCover(key, bitmap)
            return bitmap
        }
    }
    // 2) 网络封面：磁盘/内存缓存优先，同 URL 并发请求只执行一次网络和图片解码。
    if (!coverUrl.isNullOrBlank()) return fetchRemoteCover(context, coverUrl)
    return null
}

/**
 * 歌曲封面组件（列表用）：显示真实封面，无封面显示音符占位。
 * @param uri 本地音频 uri（读内嵌封面）
 * @param coverUrl 网络封面地址（在线歌曲）
 * @param size 正方形边长
 * @param title/artist 本地歌曲封面补全（无内嵌封面时按歌手|标题网络搜）
 */
@Composable
fun SongCoverImage(
    uri: Uri? = null,
    coverUrl: String? = null,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier,
    title: String? = null,
    artist: String? = null,
    corner: Dp = 10.dp,
) {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    var bitmap by remember(uri, coverUrl, title, artist) { mutableStateOf<Bitmap?>(null) }
    // 内存、磁盘、内嵌封面与网络回退统一经过 fetchCover，避免未命中时重复读两次磁盘。
    LaunchedEffect(uri, coverUrl, title, artist) {
        if (inspection) return@LaunchedEffect
        // 本地内嵌封面/网络 coverUrl/「歌手|标题」封面补全全部属于磁盘或网络 IO，
        // 统一包在 Dispatchers.IO（补全路径里的 LocalCoverResolver.coverFor 同样是网络请求，
        // 同步执行会抛 NetworkOnMainThreadException）。
        bitmap = withContext(Dispatchers.IO) {
            fetchCover(context, uri, coverUrl) ?: run {
                // 封面补全：本地无内嵌封面/在线 coverUrl 为空或加载失败时，只要给了歌曲信息就按「歌手|标题」跨平台搜封面
                if (!title.isNullOrBlank() && (uri != null || coverUrl.isNullOrBlank())) {
                    val net = runCatching {
                        LocalCoverResolver.coverFor(context, title, artist ?: "")
                    }.getOrNull()
                    net?.let { fetchCover(context, null, it) }
                } else if (!title.isNullOrBlank() && coverUrl != null) {
                    // 在线 coverUrl 存在但下载失败（酷狗接口失效等）：同样用歌名跨平台补一张
                    val net = runCatching {
                        LocalCoverResolver.coverFor(context, title, artist ?: "")
                    }.getOrNull()
                    net?.let { fetchCover(context, null, it) }
                } else {
                    null
                }
            }
        }
    }
    val voyage = MusicThemeState.isVoyage()
    val fallbackSeed = coverUrl?.takeIf { it.isNotBlank() }
        ?: uri?.toString()?.takeIf { it.isNotBlank() }
        ?: "${title.orEmpty()}|${artist.orEmpty()}"
    val coverShape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(coverShape)
            .then(
                if (voyage && bitmap == null) Modifier
                else Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    // 小尺寸列表封面使用静态占位，避免快速滚动时为每一行创建常驻循环动画。
                    // 大尺寸封面仍保留轻量 shimmer，兼顾视觉反馈与列表帧时间。
                    .shimmer(bitmap == null && size >= 96.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                // TODO: 无障碍文案应抽到 strings.xml（项目暂无字符串资源约定，先保留中文硬编码）
                contentDescription = "封面",
                modifier = Modifier.size(size).clip(coverShape),
                contentScale = ContentScale.Crop
            )
        } else if (voyage) {
            // 暖纸：无封面时用稳定的编辑风封面艺术兜底，避免灰紫占位块破坏纸面质感。
            MusicVoyageCoverArt(
                seed = fallbackSeed,
                title = title.orEmpty(),
                modifier = Modifier.fillMaxSize(),
                corner = corner,
            )
        } else {
            Icon(
                Icons.Default.MusicNote,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}