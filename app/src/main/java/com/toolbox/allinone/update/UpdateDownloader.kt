package com.toolbox.allinone.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import com.toolbox.allinone.core.AppVersion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 应用内更新下载界面状态。 */
enum class UpdateDownloadStatus {
    IDLE,
    PREPARING,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    READY,
    FAILED,
}

data class UpdateDownloadUiState(
    val status: UpdateDownloadStatus = UpdateDownloadStatus.IDLE,
    val fileName: String = "",
    val bytes: Long = 0L,
    val totalBytes: Long? = null,
    val speedBytesPerSec: Long = 0L,
    val sourceLabel: String = "",
    val sourceIndex: Int = 0,
    val sourceCount: Int = 0,
    val accelerated: Boolean = true,
    val message: String? = null,
    val notice: String? = null,
) {
    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { (bytes.toFloat() / it).coerceIn(0f, 1f) }
}

data class UpdateDownloadOutcome(
    val file: File,
    val sourceLabel: String,
    val bytes: Long,
    val accelerated: Boolean,
)

class UpdateDownloadException(message: String) : Exception(message)

fun formatUpdateBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (index == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", value, units[index])
}

/**
 * 应用内更新下载器：
 * - 先公开 GitHub 加速前缀，再 GitHub 官方直连；某条线路失败自动切换；
 * - 支持 Range 断点续传，暂停/关闭弹窗保留 .part 文件；
 * - 下载完成前校验包名、版本、大小与签名证书，防止代理返回网页或错误/篡改包。
 */
object UpdateDownloader {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val CONTENT_RANGE = Regex("bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)", RegexOption.IGNORE_CASE)
    private val UNSAFE_FILE_CHARS = Regex("[^A-Za-z0-9._-]")
    private val WHITESPACE = Regex("\\s+")

    fun safeApkName(info: UpdateInfo): String {
        val raw = info.downloadFileName?.takeIf { it.isNotBlank() }
            ?: info.downloadUrl?.substringAfterLast('/')?.substringBefore('?')?.takeIf { it.isNotBlank() }
            ?: "qingfeng-kit-v${info.version}.apk"
        val cleaned = raw.replace(UNSAFE_FILE_CHARS, "_").trim('_', '.').ifBlank { "qingfeng-kit-update.apk" }
        val withExt = if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned else "$cleaned.apk"
        return withExt.take(96)
    }

    fun updateDir(context: Context): File = File(context.filesDir, "updates")

    fun targetFile(context: Context, info: UpdateInfo): File = File(updateDir(context), safeApkName(info))

    fun partFile(context: Context, info: UpdateInfo): File = File(updateDir(context), "${safeApkName(info)}.part")

    fun partialBytes(context: Context, info: UpdateInfo): Long =
        partFile(context, info).let { if (it.exists() && it.isFile) it.length() else 0L }

    fun clearDownloads(context: Context, info: UpdateInfo) {
        runCatching { targetFile(context, info).delete() }
        runCatching { partFile(context, info).delete() }
    }

    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (UpdateDownloadUiState) -> Unit,
    ): UpdateDownloadOutcome = withContext(Dispatchers.IO) {
        if (info.downloadUrl.isNullOrBlank()) throw UpdateDownloadException("该版本未提供 APK 安装包")
        // R110：先并发探活所有加速线路，按最快优先下载（探活结果缓存 10 分钟）。
        onProgress(
            UpdateDownloadUiState(
                status = UpdateDownloadStatus.PREPARING,
                fileName = safeApkName(info),
                bytes = partialBytes(context, info),
                totalBytes = info.downloadSizeBytes?.takeIf { it > 0L },
                message = "正在探测加速线路，选最快的一条…",
            )
        )
        // 下载前弹窗展示每条加速地址的真实延迟，自动选择最低延迟线路后继续（探活结果同时写入缓存）。
        val rawDownload = info.downloadUrl.orEmpty()
        val probedRoutes = try {
            GithubAccelProbeHub.probeWithDialog(
                rawUrl = rawDownload,
                title = "软件更新加速线路",
                subtitle = "下载 v${info.version} 前探测各加速地址延迟，自动选择最低延迟线路",
            )
        } catch (cancelled: GithubAccelProbeCancelledException) {
            throw UpdateDownloadException("已取消更新下载")
        }
        val sources = probedRoutes.map {
            UpdateDownloadSource(
                label = if (it.usable) "${it.label} · ${it.latencyMs}ms" else it.label,
                url = it.url,
                accelerated = it.accelerated,
            )
        }.ifEmpty { Updater.downloadSources(info) }
        if (sources.isEmpty()) throw UpdateDownloadException("没有可用的下载线路")
        val dir = updateDir(context).apply { if (!exists()) mkdirs() }
        if (!dir.isDirectory) throw UpdateDownloadException("无法创建更新缓存目录，请检查存储空间")
        val fileName = safeApkName(info)
        val finalFile = File(dir, fileName)
        val partFile = File(dir, "$fileName.part")

        // 已下载并通过校验的同一版本：直接进入安装态，不重复消耗流量
        if (finalFile.exists()) {
            val verify = UpdateApkVerifier.verify(context, finalFile, info)
            if (verify.ok) {
                val bytes = finalFile.length()
                onProgress(
                    UpdateDownloadUiState(
                        status = UpdateDownloadStatus.READY,
                        fileName = fileName,
                        bytes = bytes,
                        totalBytes = info.downloadSizeBytes?.takeIf { it > 0L } ?: bytes,
                        sourceLabel = "本地已下载",
                        sourceCount = sources.size,
                        accelerated = true,
                        message = "安装包校验通过",
                    )
                )
                return@withContext UpdateDownloadOutcome(finalFile, "本地已下载", bytes, accelerated = true)
            }
            runCatching { finalFile.delete() }
        }

        // 只保留当前目标的 APK 与断点，避免旧版本文件长期占用存储
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.name != fileName && file.name != "$fileName.part" &&
                    (file.name.endsWith(".apk", ignoreCase = true) || file.name.endsWith(".part", ignoreCase = true))
                ) {
                    file.delete()
                }
            }
        }

        var lastFailure: String? = null
        var succeeded: UpdateDownloadSource? = null
        var succeededIndex = 0
        for ((index, source) in sources.withIndex()) {
            currentCoroutineContext().ensureActive()
            val existing = if (partFile.exists() && partFile.isFile) partFile.length() else 0L
            val expectedSize = info.downloadSizeBytes?.takeIf { it > 0L }
            if (expectedSize != null && existing > expectedSize) {
                runCatching { partFile.delete() }
            } else if (expectedSize != null && existing == expectedSize) {
                succeeded = source
                succeededIndex = index
                break
            }
            try {
                fetchIntoPart(
                    info = info,
                    source = source,
                    sourceIndex = index,
                    sourceCount = sources.size,
                    fileName = fileName,
                    partFile = partFile,
                    onProgress = onProgress,
                )
                succeeded = source
                succeededIndex = index
                break
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                lastFailure = "${source.label}：${friendlyError(error)}"
            }
        }
        currentCoroutineContext().ensureActive()

        val chosen = succeeded
        if (chosen == null) {
            val retained = if (partFile.exists()) partFile.length() else 0L
            val reason = lastFailure?.takeIf { it.isNotBlank() } ?: "所有线路均不可用"
            throw UpdateDownloadException(
                if (retained > 0L) "下载失败（已保留 ${formatUpdateBytes(retained)} 断点）：$reason" else "下载失败：$reason"
            )
        }

        val received = if (partFile.exists()) partFile.length() else 0L
        onProgress(
            UpdateDownloadUiState(
                status = UpdateDownloadStatus.VERIFYING,
                fileName = fileName,
                bytes = received,
                totalBytes = info.downloadSizeBytes?.takeIf { it > 0L } ?: received,
                sourceLabel = chosen.label,
                sourceIndex = succeededIndex,
                sourceCount = sources.size,
                accelerated = chosen.accelerated,
                message = "正在校验安装包签名与版本…",
            )
        )

        val verify = UpdateApkVerifier.verify(context, partFile, info)
        if (!verify.ok) {
            // 验签失败的文件不再保留，重试时从 0 开始下载
            runCatching { partFile.delete() }
            throw UpdateDownloadException(verify.message)
        }
        if (finalFile.exists()) runCatching { finalFile.delete() }
        if (!partFile.renameTo(finalFile)) {
            try {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            } catch (error: Exception) {
                throw UpdateDownloadException("无法保存安装包：${error.message ?: "存储空间不足"}")
            }
        }
        val bytes = finalFile.length()
        onProgress(
            UpdateDownloadUiState(
                status = UpdateDownloadStatus.READY,
                fileName = fileName,
                bytes = bytes,
                totalBytes = info.downloadSizeBytes?.takeIf { it > 0L } ?: bytes,
                sourceLabel = chosen.label,
                sourceIndex = succeededIndex,
                sourceCount = sources.size,
                accelerated = chosen.accelerated,
                message = "安装包校验通过",
            )
        )
        UpdateDownloadOutcome(finalFile, chosen.label, bytes, chosen.accelerated)
    }

    private suspend fun fetchIntoPart(
        info: UpdateInfo,
        source: UpdateDownloadSource,
        sourceIndex: Int,
        sourceCount: Int,
        fileName: String,
        partFile: File,
        onProgress: (UpdateDownloadUiState) -> Unit,
    ) {
        var existing = if (partFile.exists() && partFile.isFile) partFile.length() else 0L
        val expectedSize = info.downloadSizeBytes?.takeIf { it > 0L }
        if (expectedSize != null && existing > expectedSize) {
            runCatching { partFile.delete() }
            existing = 0L
        }

        val requestBuilder = Request.Builder()
            .url(source.url)
            .header("User-Agent", "QingfengToolbox-Android/${AppVersion.NAME}")
            .header("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
        if (existing > 0L) requestBuilder.header("Range", "bytes=$existing-")
        val response = awaitResponse(client, requestBuilder.get().build())

        response.use { resp ->
            if (resp.code != 200 && resp.code != 206) {
                val hint = runCatching { resp.body?.string()?.take(80) }.getOrNull()
                    ?.replace(WHITESPACE, " ")?.trim()
                throw IOException("HTTP ${resp.code}${if (!hint.isNullOrBlank()) " $hint" else ""}")
            }
            val contentType = resp.header("Content-Type")?.lowercase(Locale.ROOT).orEmpty()
            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                throw IOException("线路返回的是网页或错误信息，不是 APK")
            }
            val body = resp.body ?: throw IOException("响应内容为空")
            val append = resp.code == 206
            val contentRange = resp.header("Content-Range")
            val rangeStart = parseContentRangeStart(contentRange)
            val rangeTotal = parseContentRangeTotal(contentRange)
            if (append && existing > 0L && rangeStart == null) {
                throw IOException("服务器未返回断点范围")
            }
            if (append && existing > 0L && rangeStart != null && rangeStart != existing) {
                throw IOException("断点位置不匹配（服务器从 $rangeStart 开始）")
            }
            val serverTotal = if (append) rangeTotal else body.contentLength().takeIf { it > 0L }
            val total = info.downloadSizeBytes?.takeIf { it > 0L } ?: serverTotal
            var written = if (append) existing else 0L
            if (expectedSize != null && written > expectedSize) {
                throw IOException("本地断点超出安装包大小")
            }

            onProgress(
                UpdateDownloadUiState(
                    status = UpdateDownloadStatus.DOWNLOADING,
                    fileName = fileName,
                    bytes = written,
                    totalBytes = total,
                    speedBytesPerSec = 0L,
                    sourceLabel = source.label,
                    sourceIndex = sourceIndex,
                    sourceCount = sourceCount,
                    accelerated = source.accelerated,
                )
            )

            val job = currentCoroutineContext()[Job]
            val closeOnCancel = job?.invokeOnCompletion {
                // 暂停或关闭弹窗时关闭响应流，让阻塞读尽快退出
                runCatching { body.close() }
            }
            try {
                FileOutputStream(partFile, append).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var windowStart = SystemClock.elapsedRealtime()
                        var windowBytes = 0L
                        var speed = 0L
                        var lastNotify = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            output.write(buffer, 0, read)
                            written += read
                            windowBytes += read
                            if (expectedSize != null && written > expectedSize) {
                                throw IOException("下载内容超过预期大小（$written/$expectedSize 字节）")
                            }
                            val now = SystemClock.elapsedRealtime()
                            if (now - windowStart >= 900L) {
                                val elapsed = (now - windowStart).coerceAtLeast(1L)
                                val instant = windowBytes * 1000L / elapsed
                                speed = if (speed == 0L) instant else (speed * 2L + instant) / 3L
                                windowBytes = 0L
                                windowStart = now
                            }
                            if (now - lastNotify >= 180L) {
                                lastNotify = now
                                onProgress(
                                    UpdateDownloadUiState(
                                        status = UpdateDownloadStatus.DOWNLOADING,
                                        fileName = fileName,
                                        bytes = written,
                                        totalBytes = total,
                                        speedBytesPerSec = speed,
                                        sourceLabel = source.label,
                                        sourceIndex = sourceIndex,
                                        sourceCount = sourceCount,
                                        accelerated = source.accelerated,
                                    )
                                )
                            }
                        }
                        output.flush()
                        onProgress(
                            UpdateDownloadUiState(
                                status = UpdateDownloadStatus.DOWNLOADING,
                                fileName = fileName,
                                bytes = written,
                                totalBytes = total,
                                speedBytesPerSec = speed,
                                sourceLabel = source.label,
                                sourceIndex = sourceIndex,
                                sourceCount = sourceCount,
                                accelerated = source.accelerated,
                            )
                        )
                    }
                }
            } finally {
                closeOnCancel?.dispose()
            }
            val requiredTotal = expectedSize ?: serverTotal
            if (requiredTotal != null && written != requiredTotal) {
                throw IOException("下载未完成（$written/$requiredTotal 字节）")
            }
        }
    }

    private suspend fun awaitResponse(client: OkHttpClient, request: Request): Response =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) continuation.resume(response) else runCatching { response.close() }
                }
            })
        }

    private fun parseContentRangeStart(header: String?): Long? =
        header?.let { CONTENT_RANGE.find(it)?.groupValues?.getOrNull(1)?.toLongOrNull() }

    private fun parseContentRangeTotal(header: String?): Long? =
        header?.let { CONTENT_RANGE.find(it)?.groupValues?.getOrNull(3)?.toLongOrNull() }

    private fun friendlyError(error: Exception): String = when (error) {
        is SocketTimeoutException -> "连接超时"
        is UnknownHostException -> "域名无法解析"
        else -> error.message?.replace(WHITESPACE, " ")?.trim()?.takeIf { it.isNotBlank() }?.take(140)
            ?: error.javaClass.simpleName
    }
}

/** 安装前校验：包名、版本名、versionCode、大小与签名证书；全部通过才允许交给系统安装器。 */
object UpdateApkVerifier {
    data class Result(val ok: Boolean, val message: String)

    fun verify(context: Context, file: File, info: UpdateInfo): Result {
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            return Result(false, "安装包文件不存在或为空")
        }
        val expectedSize = info.downloadSizeBytes?.takeIf { it > 0L }
        if (expectedSize != null && file.length() != expectedSize) {
            return Result(false, "安装包大小不一致（${file.length()}/$expectedSize 字节），请重试")
        }
        val pm = context.packageManager
        val archive = packageArchiveInfo(pm, file)
            ?: return Result(false, "下载的文件不是有效 APK")
        if (archive.packageName != context.packageName) {
            return Result(false, "安装包包名不匹配（${archive.packageName ?: "未知"}）")
        }
        val archiveVersion = archive.versionName?.trim().orEmpty()
        if (archiveVersion.isBlank() || Updater.compareVersion(archiveVersion, info.version) != 0) {
            return Result(false, "安装包版本不匹配（安装包 v${archiveVersion.ifBlank { "未知" }}，应为 v${info.version}）")
        }
        val installed = runCatching { installedPackageInfo(pm, context.packageName) }.getOrNull()
            ?: return Result(false, "无法读取当前应用版本信息")
        if (archive.longVersionCode <= installed.longVersionCode) {
            return Result(false, "安装包 versionCode（${archive.longVersionCode}）未高于当前版本（${installed.longVersionCode}）")
        }
        val archiveSigners = signerDigests(archive)
        val installedSigners = signerDigests(installed)
        if (archiveSigners.isEmpty() || installedSigners.isEmpty()) {
            return Result(false, "无法读取安装包签名，已阻止安装")
        }
        if (archiveSigners != installedSigners) {
            return Result(false, "安装包签名与当前应用不一致，已阻止安装")
        }
        return Result(true, "校验通过")
    }

    @Suppress("DEPRECATION")
    private fun packageArchiveInfo(pm: PackageManager, file: File): PackageInfo? =
        pm.getPackageArchiveInfo(
            file.absolutePath,
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES,
        )

    @Suppress("DEPRECATION")
    private fun installedPackageInfo(pm: PackageManager, packageName: String): PackageInfo =
        pm.getPackageInfo(
            packageName,
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES,
        )

    @Suppress("DEPRECATION")
    private fun signerDigests(info: PackageInfo): Set<String> {
        val signing = info.signingInfo
        val signers = signing?.apkContentsSigners?.takeIf { it.isNotEmpty() } ?: signing?.signingCertificateHistory
        if (!signers.isNullOrEmpty()) return signers.map { sha256Hex(it.toByteArray()) }.toSet()
        val legacy = info.signatures
        return legacy?.map { sha256Hex(it.toByteArray()) }?.toSet().orEmpty()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * 更新弹窗的下载状态控制器：负责暂停、续传、放弃、安装权限申请与返回后自动继续安装。
 * 关闭弹窗会取消协程但保留断点文件；重新打开同一版本会从断点继续。
 */
class UpdateDownloadController(context: Context) {
    private val appContext: Context = context.applicationContext ?: context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(UpdateDownloadUiState())
    val state: StateFlow<UpdateDownloadUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var runId = 0
    private var pausedByUser = false
    private var awaitingInstallPermission = false
    private var readyFile: File? = null

    fun start(info: UpdateInfo) {
        if (info.downloadUrl.isNullOrBlank()) return
        if (job?.isActive == true) return
        val id = ++runId
        pausedByUser = false
        awaitingInstallPermission = false
        readyFile = null
        val fileName = UpdateDownloader.safeApkName(info)
        val sources = Updater.downloadSources(info)
        val existing = UpdateDownloader.partialBytes(appContext, info)
        _state.value = UpdateDownloadUiState(
            status = UpdateDownloadStatus.PREPARING,
            fileName = fileName,
            bytes = existing,
            totalBytes = info.downloadSizeBytes?.takeIf { it > 0L },
            sourceCount = sources.size,
            message = if (existing > 0L) "发现 ${formatUpdateBytes(existing)} 断点，正在探测最快线路后续传…" else "正在探测加速线路，选最快的一条…",
        )
        job = scope.launch {
            try {
                val outcome = UpdateDownloader.download(appContext, info) { progress ->
                    if (id == runId) _state.value = progress.copy(notice = null)
                }
                if (id != runId) return@launch
                readyFile = outcome.file
                _state.value = UpdateDownloadUiState(
                    status = UpdateDownloadStatus.READY,
                    fileName = outcome.file.name,
                    bytes = outcome.bytes,
                    totalBytes = info.downloadSizeBytes?.takeIf { it > 0L } ?: outcome.bytes,
                    sourceLabel = outcome.sourceLabel,
                    sourceCount = sources.size,
                    accelerated = outcome.accelerated,
                    message = "安装包校验通过",
                )
            } catch (cancelled: CancellationException) {
                if (id == runId) {
                    val previous = _state.value
                    _state.value = if (pausedByUser) {
                        previous.copy(
                            status = UpdateDownloadStatus.PAUSED,
                            speedBytesPerSec = 0L,
                            message = "已暂停，已下载部分会保留",
                        )
                    } else {
                        previous.copy(status = UpdateDownloadStatus.IDLE, speedBytesPerSec = 0L)
                    }
                }
            } catch (error: Exception) {
                if (id != runId) return@launch
                val retained = UpdateDownloader.partialBytes(appContext, info)
                _state.value = _state.value.copy(
                    status = UpdateDownloadStatus.FAILED,
                    bytes = retained,
                    speedBytesPerSec = 0L,
                    message = error.message?.takeIf { it.isNotBlank() } ?: "下载失败，请重试",
                )
            }
        }
    }

    fun pause() {
        if (job?.isActive != true) return
        pausedByUser = true
        job?.cancel()
    }

    fun discard(info: UpdateInfo) {
        runId++
        pausedByUser = false
        awaitingInstallPermission = false
        readyFile = null
        val old = job
        job = null
        old?.cancel()
        val fileName = UpdateDownloader.safeApkName(info)
        val sources = Updater.downloadSources(info)
        _state.value = UpdateDownloadUiState(
            status = UpdateDownloadStatus.IDLE,
            fileName = fileName,
            totalBytes = info.downloadSizeBytes?.takeIf { it > 0L },
            sourceCount = sources.size,
        )
        scope.launch {
            old?.join()
            withContext(Dispatchers.IO) { UpdateDownloader.clearDownloads(appContext, info) }
        }
    }

    fun requestInstall() {
        val file = readyFile
        if (file == null || !file.exists()) {
            readyFile = null
            _state.value = _state.value.copy(
                status = UpdateDownloadStatus.FAILED,
                message = "安装包文件已丢失，请重新下载",
            )
            return
        }
        if (!canRequestPackageInstalls(appContext)) {
            awaitingInstallPermission = true
            _state.value = _state.value.copy(notice = "请允许本应用安装未知应用，返回后会自动继续安装")
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            val opened = runCatching { appContext.startActivity(intent) }.isSuccess
            if (!opened) {
                awaitingInstallPermission = false
                _state.value = _state.value.copy(notice = "无法打开系统授权页，请在系统设置中允许本应用安装未知应用")
            }
            return
        }
        launchInstaller(file)
    }

    /** Activity 回到前台时调用：用户刚在系统设置里授权后，自动继续打开安装程序。 */
    fun onHostResume() {
        if (!awaitingInstallPermission) return
        if (!canRequestPackageInstalls(appContext)) return
        awaitingInstallPermission = false
        val file = readyFile
        if (file != null && file.exists()) launchInstaller(file)
    }

    private fun launchInstaller(file: File) {
        val result = runCatching {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }
        _state.value = if (result.isSuccess) {
            _state.value.copy(notice = "已打开系统安装程序，请确认更新")
        } else {
            _state.value.copy(notice = "无法打开系统安装程序：${result.exceptionOrNull()?.message ?: "未知错误"}")
        }
    }

    private fun canRequestPackageInstalls(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun dispose() {
        runId++
        pausedByUser = false
        job?.cancel()
        job = null
        scope.cancel()
    }
}