package com.toolbox.allinone.media.videotools

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback
import com.arthenica.ffmpegkit.StatisticsCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Local-only video processing. FFmpeg reads a private cache copy and writes another private
 * cache file; the UI then hands the result to the system document picker. No upload, no URL
 * resolver, no bundled media source.
 *
 * Compression follows the 暖纸-style plan pipeline:
 * source probe -> encoder probe -> plan (short-edge scale / fps / CRF or bitrate / audio /
 * optional two-pass) -> FFmpeg arguments -> byte/time progress -> size comparison.
 */
object VideoToolkitEngine {

    enum class Operation(
        val label: String,
        val description: String,
        val extension: String,
        val mime: String,
    ) {
        COMPRESS("压缩", "按短边缩放，H.264/H.265/VP9 可选，支持质量、码率和目标大小", "mp4", "video/mp4"),
        TRIM("裁剪", "按起止时间截取一段", "mp4", "video/mp4"),
        SPEED("变速", "0.5x / 1.5x / 2x，音调不变", "mp4", "video/mp4"),
        FRAME("抽帧", "导出指定时间点的一帧图片", "jpg", "image/jpeg"),
        AUDIO("提取音频", "从视频提取 AAC / MP3 / WAV / FLAC，支持码率、采样率、声道与响度标准化", "m4a", "audio/mp4"),
        MUTE("静音", "移除音轨，画面不重新编码", "mp4", "video/mp4"),
        ROTATE("旋转", "顺时针旋转 90° / 180° / 270°", "mp4", "video/mp4"),
        GIF("转 GIF", "480p、10fps 的循环动图", "gif", "image/gif"),
        BRIGHTEN("提亮", "提升画面亮度与阴影细节（FFmpeg eq 滤镜）", "mp4", "video/mp4"),
        CONTRAST("对比度", "增强画面明暗对比（FFmpeg eq 滤镜）", "mp4", "video/mp4"),
        DENOISE("降噪", "hqdn3d 时域/空域降噪，减轻暗光噪点", "mp4", "video/mp4"),
        REVERSE("倒放", "视频与音频倒放（短片段效果最佳）", "mp4", "video/mp4"),
        TEXT("文字水印", "叠加标题或字幕文字，可选位置、字号、颜色与半透明底", "mp4", "video/mp4"),
        LOGO("图片水印", "把 PNG/JPG 标志叠到视频画面，支持位置、大小与透明度", "mp4", "video/mp4"),
        BGM("背景音乐", "添加本地音乐，可调音量并选择保留原声混音或替换原声", "mp4", "video/mp4"),
    }

    /** Preset strengths shared by the picture-effect operations. */
    enum class EffectLevel(val label: String, val strength: Float) {
        LIGHT("轻度", 0.5f),
        STANDARD("标准", 1.0f),
        STRONG("强力", 1.5f),
    }

    enum class Resolution(val label: String, val maxShortEdge: Int?) {
        SOURCE("原始", null),
        P2160("4K", 2160),
        P1440("2K", 1440),
        P1080("1080P", 1080),
        P720("720P", 720),
        P480("480P", 480),
        P360("360P", 360),
    }

    enum class CompressPreset(
        val label: String,
        val quality: Int,
        val resolution: Resolution,
    ) {
        LIGHT("轻度", 78, Resolution.SOURCE),
        STANDARD("标准", 60, Resolution.P1080),
        STRONG("强力", 42, Resolution.P720),
        EXTREME("极限", 25, Resolution.P480),
    }

    enum class CodecFamily(
        val label: String,
        val extension: String,
        val mime: String,
        val encoderCandidates: List<String>,
        val bitrateEfficiency: Double,
    ) {
        H264(
            "H.264", "mp4", "video/mp4",
            listOf("libx264", "libopenh264", "h264_mediacodec", "mpeg4"), 1.0,
        ),
        H265(
            "H.265", "mp4", "video/mp4",
            listOf("libx265", "libkvazaar", "hevc_mediacodec"), 0.65,
        ),
        VP9(
            "VP9", "webm", "video/webm",
            listOf("libvpx-vp9"), 0.72,
        );

        val copyableAudio: Set<String>
            get() = if (this == VP9) {
                setOf("opus", "vorbis")
            } else {
                setOf("aac", "mp3", "ac3", "eac3", "alac", "mp2")
            }

        val audioCandidates: List<String>
            get() = if (this == VP9) {
                listOf("libopus", "opus", "libvorbis", "vorbis")
            } else {
                listOf("aac", "libfdk_aac")
            }

        fun encoderIn(available: Set<String>): String? =
            encoderCandidates.firstOrNull { it in available }
    }

    enum class RateMode(val label: String) {
        QUALITY("质量"),
        BITRATE("码率"),
        TARGET_SIZE("大小"),
    }

    enum class AudioMode(val label: String) {
        ORIGINAL("原声"),
        COMPRESS("压缩"),
        MUTE("静音"),
    }

    enum class FrameRateOption(val label: String, val fps: Int?) {
        SOURCE("原始", null),
        FPS60("60", 60),
        FPS30("30", 30),
        FPS24("24", 24),
        FPS15("15", 15),
    }

    enum class EncodeSpeed(
        val label: String,
        val x26xPreset: String,
        val kvazaarPreset: String,
        val vpxCpuUsed: Int,
    ) {
        FAST("快", "veryfast", "superfast", 5),
        BALANCED("均衡", "medium", "medium", 3),
        SLOW("慢", "slow", "slow", 1),
    }

    enum class Speed(val label: String, val factor: Double) {
        HALF("0.5x", 0.5),
        ONE_HALF("1.5x", 1.5),
        DOUBLE("2x", 2.0),
    }

    enum class Rotation(val label: String, val filter: String) {
        R90("90°", "transpose=1"),
        R180("180°", "hflip,vflip"),
        R270("270°", "transpose=2"),
    }

    enum class OverlayPosition(val label: String) {
        TOP_LEFT("左上"),
        TOP_RIGHT("右上"),
        CENTER("居中"),
        BOTTOM_LEFT("左下"),
        BOTTOM_CENTER("底部居中"),
        BOTTOM_RIGHT("右下"),
    }

    enum class TextSize(val label: String, val fraction: Float) {
        SMALL("小", 0.032f),
        MEDIUM("中", 0.046f),
        LARGE("大", 0.064f),
    }

    enum class TextColor(val label: String, val argb: Int) {
        WHITE("白色", 0xFFFFFFFF.toInt()),
        YELLOW("黄色", 0xFFFFEB3B.toInt()),
        BLACK("黑色", 0xFF111111.toInt()),
    }

    enum class LogoScale(val label: String, val fraction: Float) {
        SMALL("小", 0.12f),
        MEDIUM("中", 0.18f),
        LARGE("大", 0.26f),
    }

    enum class ExtractKind {
        COPY,
        LOSSY,
        LOSSLESS,
    }

    enum class ExtractFormat(
        val label: String,
        val extension: String,
        val mime: String,
        val kind: ExtractKind,
    ) {
        COPY("原样", "m4a", "audio/mp4", ExtractKind.COPY),
        M4A("M4A", "m4a", "audio/mp4", ExtractKind.LOSSY),
        MP3("MP3", "mp3", "audio/mpeg", ExtractKind.LOSSY),
        WAV("WAV", "wav", "audio/wav", ExtractKind.LOSSLESS),
        FLAC("FLAC", "flac", "audio/flac", ExtractKind.LOSSLESS),
    }

    data class ExtractSettings(
        val format: ExtractFormat = ExtractFormat.M4A,
        val bitrateKbps: Int = 192,
        val sampleRate: Int? = null,
        val channels: Int? = null,
        val normalizeLoudness: Boolean = false,
    )

    private enum class CompressPass {
        SINGLE,
        FIRST,
        SECOND,
    }

    data class Metadata(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotation: Int,
        val fps: Double,
        val videoCodec: String,
        val audioCodec: String,
        val audioBitrateKbps: Int,
        val bitrate: Long,
        val hasAudio: Boolean,
        val mime: String,
    )

    data class CompressSettings(
        val preset: CompressPreset = CompressPreset.STANDARD,
        val codec: CodecFamily = CodecFamily.H264,
        val resolution: Resolution = preset.resolution,
        val frameRate: FrameRateOption = FrameRateOption.SOURCE,
        val audio: AudioMode = AudioMode.COMPRESS,
        val audioBitrateKbps: Int = 128,
        val rateMode: RateMode = RateMode.QUALITY,
        val quality: Int = preset.quality,
        val videoBitrateKbps: Int = 4000,
        val targetSizeMb: Float = 20f,
        val speed: EncodeSpeed = EncodeSpeed.BALANCED,
    )

    data class CompressPlan(
        val codec: CodecFamily,
        val encoder: String,
        val width: Int,
        val height: Int,
        val fps: Double,
        val rescaled: Boolean,
        val resampled: Boolean,
        val rateMode: RateMode,
        val quality: Int,
        val crf: Int?,
        val videoBitrateKbps: Int,
        val twoPass: Boolean,
        val audioEncoder: String?,
        val audioBitrateKbps: Int,
        val copyAudio: Boolean,
        val speed: EncodeSpeed,
        val startMs: Long,
        val endMs: Long,
    ) {
        val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1L)
        val durationSeconds: Double get() = durationMs / 1000.0
        val passCount: Int get() = if (twoPass) 2 else 1
        val audioActive: Boolean get() = copyAudio || audioEncoder != null
        val estimatedBytes: Long
            get() {
                val audioKbps = if (audioActive) audioBitrateKbps else 0
                return (((videoBitrateKbps + audioKbps) * 1000.0 / 8.0) * durationSeconds * 1.02)
                    .toLong()
                    .coerceAtLeast(1L)
            }
    }

    private data class AudioPlan(
        val encoder: String?,
        val bitrateKbps: Int,
        val copy: Boolean,
    )

    data class PreparedVideo(
        val file: File,
        val displayName: String,
        val metadata: Metadata,
    )

    data class PreparedImage(val file: File, val displayName: String)

    data class PreparedBgm(val file: File, val displayName: String, val durationMs: Long)

    data class Request(
        val operation: Operation,
        val compress: CompressSettings = CompressSettings(),
        val extract: ExtractSettings = ExtractSettings(),
        val startMs: Long = 0L,
        val endMs: Long = 0L,
        val speed: Speed = Speed.DOUBLE,
        val frameMs: Long = 0L,
        val rotation: Rotation = Rotation.R90,
        val effectLevel: EffectLevel = EffectLevel.STANDARD,
        val text: String = "",
        val textPosition: OverlayPosition = OverlayPosition.BOTTOM_CENTER,
        val textSize: TextSize = TextSize.MEDIUM,
        val textColor: TextColor = TextColor.WHITE,
        val textBackground: Boolean = true,
        val logoFile: File? = null,
        val logoPosition: OverlayPosition = OverlayPosition.TOP_RIGHT,
        val logoScale: LogoScale = LogoScale.MEDIUM,
        val logoOpacity: Float = 0.85f,
        val bgmFile: File? = null,
        val bgmVolume: Float = 0.35f,
        val bgmKeepOriginal: Boolean = true,
    ) {
        fun outputFileName(
            timestamp: Long = System.currentTimeMillis(),
            audioCodec: String = "",
        ): String {
            val suffix = when (operation) {
                Operation.COMPRESS -> "compress_${compress.codec.name.lowercase(Locale.US)}"
                Operation.TRIM -> "trimmed"
                Operation.SPEED -> "speed_${speed.label.removeSuffix("x")}x"
                Operation.FRAME -> "frame"
                Operation.AUDIO -> "audio_${extract.format.name.lowercase(Locale.US)}"
                Operation.MUTE -> "muted"
                Operation.ROTATE -> "rotated_${rotation.label.removeSuffix("°")}"
                Operation.GIF -> "animated"
                Operation.BRIGHTEN -> "brighten_${effectLevel.name.lowercase(Locale.US)}"
                Operation.CONTRAST -> "contrast_${effectLevel.name.lowercase(Locale.US)}"
                Operation.DENOISE -> "denoise_${effectLevel.name.lowercase(Locale.US)}"
                Operation.REVERSE -> "reversed"
                Operation.TEXT -> "text_overlay"
                Operation.LOGO -> "logo_overlay"
                Operation.BGM -> "bgm"
            }
            val extension = when (operation) {
                Operation.COMPRESS -> compress.codec.extension
                Operation.AUDIO -> extractExtension(extract.format, audioCodec)
                else -> operation.extension
            }
            return "QfVideo_${suffix}_$timestamp.$extension"
        }
    }

    @Volatile
    private var cachedEncoders: Set<String>? = null

    suspend fun prepare(context: Context, uri: Uri): PreparedVideo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(resolver, uri) ?: "video.mp4"
        val extension = displayName.substringAfterLast('.', "mp4")
            .lowercase(Locale.US)
            .filter { it.isLetterOrDigit() }
            .take(8)
            .ifBlank { "mp4" }
        val cacheDir = File(context.cacheDir, "video_toolkit").apply { mkdirs() }
        val input = File(cacheDir, "input_${System.currentTimeMillis()}.$extension")
        try {
            resolver.openInputStream(uri)?.use { source ->
                input.outputStream().use { target ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        if (read > 0) target.write(buffer, 0, read)
                    }
                }
            } ?: error("无法读取所选视频")
            require(input.length() > 0L) { "所选视频是空文件" }
            PreparedVideo(input, displayName, readMetadata(input))
        } catch (error: Throwable) {
            input.delete()
            throw error
        }
    }

    suspend fun process(
        input: PreparedVideo,
        request: Request,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (request.operation == Operation.COMPRESS) {
            processCompress(input, request, onProgress)
        } else if (request.operation == Operation.AUDIO) {
            processExtractAudio(input, request, onProgress)
        } else {
            processLegacy(input, request, onProgress)
        }
    }

    fun deletePrepared(input: PreparedVideo?) {
        runCatching { input?.file?.delete() }
    }

    suspend fun prepareLogo(context: Context, uri: Uri): PreparedImage = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(resolver, uri) ?: "logo.png"
        val extension = displayName.substringAfterLast('.', "png").lowercase(Locale.US)
            .filter { it.isLetterOrDigit() }.take(8).ifBlank { "png" }
        val dir = File(context.cacheDir, "video_toolkit").apply { mkdirs() }
        val file = File(dir, "logo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$extension")
        try {
            resolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取水印图片")
            require(file.length() > 0L) { "水印图片是空文件" }
            require(file.length() <= 30L * 1024L * 1024L) { "水印图片超过 30 MB" }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法识别图片，请选择 PNG 或 JPG 水印" }
            PreparedImage(file, displayName)
        } catch (error: Throwable) {
            file.delete()
            throw error
        }
    }

    suspend fun prepareBgm(context: Context, uri: Uri): PreparedBgm = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(resolver, uri) ?: "bgm.mp3"
        val extension = displayName.substringAfterLast('.', "mp3").lowercase(Locale.US)
            .filter { it.isLetterOrDigit() }.take(8).ifBlank { "mp3" }
        val dir = File(context.cacheDir, "video_toolkit").apply { mkdirs() }
        val file = File(dir, "bgm_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$extension")
        var retriever: MediaMetadataRetriever? = null
        try {
            resolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取背景音乐")
            require(file.length() > 0L) { "背景音乐是空文件" }
            require(file.length() <= 100L * 1024L * 1024L) { "背景音乐超过 100 MB，请选择较短的音频" }
            val loader = MediaMetadataRetriever()
            retriever = loader
            loader.setDataSource(file.absolutePath)
            val durationMs = loader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            require(durationMs > 0L) { "无法读取背景音乐时长，请换一个音频文件" }
            PreparedBgm(file, displayName, durationMs)
        } catch (error: Throwable) {
            file.delete()
            throw error
        } finally {
            runCatching { retriever?.release() }
        }
    }

    fun deleteAsset(file: File?) {
        runCatching { file?.delete() }
    }

    /** Preview a plan without running FFmpeg. Uses the cached probe or all candidates. */
    fun previewPlan(input: PreparedVideo, settings: CompressSettings): CompressPlan {
        val available = cachedEncoders ?: allKnownEncoders()
        return buildPlan(input, settings, available, strict = false)
    }

    private suspend fun processCompress(
        input: PreparedVideo,
        request: Request,
        onProgress: (Float) -> Unit,
    ): File {
        val available = probeEncoders()
        val plan = buildPlan(input, request.compress, available, strict = true)
        val output = File(
            input.file.parentFile,
            "output_${UUID.randomUUID()}.${plan.codec.extension}",
        )
        output.delete()

        val requiredBytes = max(plan.estimatedBytes * 2L, 64L * 1024L * 1024L)
        val usable = output.parentFile?.usableSpace ?: 0L
        require(usable <= 0L || usable > requiredBytes) {
            "缓存空间不足，至少需要 ${formatBytes(requiredBytes)} 可用空间"
        }

        val passDir = File(input.file.parentFile, "pass_${UUID.randomUUID()}").apply { mkdirs() }
        val passLogPrefix = File(passDir, "stats").absolutePath
        val passes = if (plan.twoPass) {
            listOf(CompressPass.FIRST, CompressPass.SECOND)
        } else {
            listOf(CompressPass.SINGLE)
        }

        try {
            passes.forEachIndexed { index, pass ->
                val arguments = buildCompressArguments(input, output, plan, pass, passLogPrefix)
                val session = executeCompressPass(arguments, plan, pass, output) { fraction ->
                    onProgress(((index + fraction) / passes.size).coerceIn(0f, 0.99f))
                }
                val returnCode = session.returnCode
                if (returnCode?.isValueCancel == true) {
                    throw kotlinx.coroutines.CancellationException("视频压缩已取消")
                }
                if (returnCode?.isValueSuccess != true) {
                    error(extractError(session))
                }
            }
            require(output.isFile && output.length() > 0L) { "FFmpeg 没有生成有效文件" }
            onProgress(1f)
            return output
        } catch (error: Throwable) {
            output.delete()
            throw error
        } finally {
            passDir.deleteRecursively()
        }
    }

    private suspend fun processExtractAudio(
        input: PreparedVideo,
        request: Request,
        onProgress: (Float) -> Unit,
    ): File {
        val metadata = input.metadata
        require(metadata.hasAudio) { "这个视频没有音轨，无法提取音频" }
        val extension = extractExtension(request.extract.format, metadata.audioCodec)
        val output = File(
            input.file.parentFile,
            "output_${UUID.randomUUID()}.$extension",
        )
        output.delete()
        val command = buildExtractAudioCommand(input, request, output)
        val expectedMs = (request.endMs - request.startMs)
            .takeIf { it > 100L }
            ?: metadata.durationMs.coerceAtLeast(100L)
        val session = executeLegacyFfmpeg(command, expectedMs, onProgress)
        val returnCode = session.returnCode
        if (returnCode?.isValueCancel == true) {
            output.delete()
            throw kotlinx.coroutines.CancellationException("音频提取已取消")
        }
        if (returnCode?.isValueSuccess != true) {
            output.delete()
            val detail = session.output.orEmpty()
                .lineSequence()
                .map { it.trim() }
                .lastOrNull { it.isNotBlank() }
            error(detail ?: "音频提取失败（返回码 $returnCode）")
        }
        require(output.isFile && output.length() > 0L) { "FFmpeg 没有生成有效音频" }
        onProgress(1f)
        return output
    }

    private suspend fun processLegacy(
        input: PreparedVideo,
        request: Request,
        onProgress: (Float) -> Unit,
    ): File {
        val output = File(
            input.file.parentFile,
            "output_${System.currentTimeMillis()}.${request.operation.extension}",
        )
        output.delete()
        val expectedMs = expectedDurationMs(input.metadata.durationMs, request)
        val textOverlay = if (request.operation == Operation.TEXT) renderTextOverlay(input, request) else null
        try {
            val command = when (request.operation) {
                Operation.TEXT, Operation.LOGO, Operation.BGM ->
                    buildOverlayCommand(input, request, output, textOverlay)
                else -> buildLegacyCommand(input, request, output)
            }
            val session = executeLegacyFfmpeg(command, expectedMs, onProgress)
            val returnCode = session.returnCode
            if (returnCode?.isValueCancel == true) {
                output.delete()
                throw kotlinx.coroutines.CancellationException("视频处理已取消")
            }
            if (returnCode?.isValueSuccess != true) {
                output.delete()
                val detail = session.output.orEmpty()
                    .lineSequence().map { it.trim() }.lastOrNull { it.isNotBlank() }
                error(detail ?: "FFmpeg 处理失败（返回码 $returnCode），请换一种操作或检查视频编码。")
            }
            require(output.isFile && output.length() > 0L) { "FFmpeg 没有生成有效文件" }
            onProgress(1f)
            return output
        } finally {
            runCatching { textOverlay?.delete() }
        }
    }

    // -------------------------------------------------------------------------
    // Plan
    // -------------------------------------------------------------------------

    private fun buildPlan(
        input: PreparedVideo,
        settings: CompressSettings,
        available: Set<String>,
        strict: Boolean,
    ): CompressPlan {
        val metadata = input.metadata
        require(metadata.durationMs > 100L) { "视频时长过短" }
        val encoder = settings.codec.encoderIn(available)
            ?: if (strict) {
                error("当前 FFmpeg 构建不支持 ${settings.codec.label} 编码，请改选 H.264")
            } else {
                settings.codec.encoderCandidates.first()
            }

        val startMs = 0L
        val endMs = metadata.durationMs.coerceAtLeast(101L)
        val (targetWidth, targetHeight) = scaledSize(
            metadata.width,
            metadata.height,
            settings.resolution.maxShortEdge,
        )
        val sourceFps = metadata.fps.takeIf { it > 0.01 } ?: 30.0
        val targetFps = settings.frameRate.fps?.toDouble() ?: sourceFps
        val resampled = settings.frameRate.fps != null && kotlin.math.abs(targetFps - sourceFps) > 0.01

        val audioPlan = buildAudioPlan(metadata, settings)
        val durationSeconds = (endMs - startMs).coerceAtLeast(1L) / 1000.0
        val crf = if (settings.rateMode == RateMode.QUALITY) {
            crfFor(encoder, settings.quality)
        } else {
            null
        }

        val qualityBitrate = (
            targetWidth.toDouble() * targetHeight.toDouble() * targetFps *
                qualityBitrateFactor(settings.quality) * settings.codec.bitrateEfficiency / 1000.0
            ).roundToInt()

        val videoBitrate = when (settings.rateMode) {
            RateMode.QUALITY -> qualityBitrate
            RateMode.BITRATE -> settings.videoBitrateKbps
            RateMode.TARGET_SIZE -> {
                val totalKbps = settings.targetSizeMb * 1048576.0 * 8.0 / 1.02 / 1000.0
                val audioKbps = if (audioPlan.copy || audioPlan.encoder != null) audioPlan.bitrateKbps else 0
                ((totalKbps - audioKbps * durationSeconds) / durationSeconds).roundToInt()
            }
        }.coerceIn(200, 40000)

        val twoPass = settings.rateMode == RateMode.TARGET_SIZE &&
            encoder in setOf("libx264", "libx265", "libvpx-vp9")

        return CompressPlan(
            codec = settings.codec,
            encoder = encoder,
            width = targetWidth,
            height = targetHeight,
            fps = targetFps,
            rescaled = targetWidth != metadata.width || targetHeight != metadata.height,
            resampled = resampled,
            rateMode = settings.rateMode,
            quality = settings.quality.coerceIn(0, 100),
            crf = crf,
            videoBitrateKbps = videoBitrate,
            twoPass = twoPass,
            audioEncoder = audioPlan.encoder,
            audioBitrateKbps = audioPlan.bitrateKbps,
            copyAudio = audioPlan.copy,
            speed = settings.speed,
            startMs = startMs,
            endMs = endMs,
        )
    }

    private fun buildAudioPlan(metadata: Metadata, settings: CompressSettings): AudioPlan {
        if (!metadata.hasAudio || settings.audio == AudioMode.MUTE) {
            return AudioPlan(null, 0, false)
        }
        val sourceCodec = metadata.audioCodec.lowercase(Locale.US)
        if (settings.audio == AudioMode.ORIGINAL &&
            sourceCodec.isNotBlank() &&
            sourceCodec in settings.codec.copyableAudio
        ) {
            return AudioPlan(
                encoder = null,
                bitrateKbps = metadata.audioBitrateKbps.takeIf { it > 0 } ?: 128,
                copy = true,
            )
        }
        val availableAudio = cachedEncoders.orEmpty()
        val audioEncoder = settings.codec.audioCandidates.firstOrNull { it in availableAudio }
            ?: settings.codec.audioCandidates.first()
        return AudioPlan(
            encoder = audioEncoder,
            bitrateKbps = settings.audioBitrateKbps.coerceIn(32, 320),
            copy = false,
        )
    }

    private fun qualityBitrateFactor(quality: Int): Double {
        val q = quality.coerceIn(0, 100) / 100.0
        return q.pow(1.6) * 0.115 + 0.02
    }

    private fun crfFor(encoder: String, quality: Int): Int? {
        val range = when (encoder) {
            "libx264" -> 16 to 34
            "libx265" -> 18 to 36
            "libvpx-vp9" -> 22 to 46
            else -> return null
        }
        val q = quality.coerceIn(0, 100) / 100.0
        return (range.second - q * (range.second - range.first)).roundToInt()
    }

    private fun scaledSize(width: Int, height: Int, maxShortEdge: Int?): Pair<Int, Int> {
        val sourceWidth = width.takeIf { it > 0 } ?: 1280
        val sourceHeight = height.takeIf { it > 0 } ?: 720
        val shortEdge = min(sourceWidth, sourceHeight)
        val scale = if (maxShortEdge == null || shortEdge <= maxShortEdge) {
            1.0
        } else {
            maxShortEdge.toDouble() / shortEdge.toDouble()
        }
        fun even(value: Int): Int = max(value - value % 2, 2)
        return even((sourceWidth * scale).roundToInt()) to even((sourceHeight * scale).roundToInt())
    }

    // -------------------------------------------------------------------------
    // Encoder probing
    // -------------------------------------------------------------------------

    private fun probeEncoders(): Set<String> {
        cachedEncoders?.let { return it }
        val output = runCatching {
            FFmpegKit.execute("-hide_banner -encoders").output
        }.getOrNull().orEmpty()
        val found = allKnownEncoders().filterTo(mutableSetOf()) { output.contains(it) }
        val result = if (found.isEmpty()) setOf("mpeg4", "aac") else found + "aac"
        cachedEncoders = result
        return result
    }

    private fun allKnownEncoders(): Set<String> =
        CodecFamily.entries.flatMap { it.encoderCandidates + it.audioCandidates }.toSet() + "aac"

    // -------------------------------------------------------------------------
    // FFmpeg arguments
    // -------------------------------------------------------------------------

    private fun buildCompressArguments(
        input: PreparedVideo,
        output: File,
        plan: CompressPlan,
        pass: CompressPass,
        passLogPrefix: String,
    ): Array<String> {
        val args = mutableListOf<String>()
        args += listOf("-nostdin", "-hide_banner", "-y")
        if (plan.startMs > 0L) {
            args += listOf("-ss", seconds(plan.startMs))
        }
        args += listOf("-i", input.file.absolutePath)
        args += listOf("-t", seconds(plan.durationMs))
        args += listOf("-map", "0:v:0")
        args += listOf("-vf", videoFilter(plan))
        args += codecArguments(plan)
        if (plan.twoPass) {
            args += listOf("-pass", if (pass == CompressPass.FIRST) "1" else "2")
            args += listOf("-passlogfile", passLogPrefix)
        }
        if (pass == CompressPass.FIRST) {
            args += listOf("-an", "-f", "null", "/dev/null")
        } else {
            when {
                plan.copyAudio -> args += listOf("-map", "0:a:0?", "-c:a", "copy")
                plan.audioEncoder != null -> args += listOf(
                    "-map", "0:a:0?",
                    "-c:a", plan.audioEncoder,
                    "-b:a", "${plan.audioBitrateKbps}k",
                )
                else -> args += "-an"
            }
            args += listOf("-map_metadata", "0")
            if (plan.codec.extension == "mp4") {
                args += listOf("-movflags", "+faststart")
            }
            args += output.absolutePath
        }
        return args.toTypedArray()
    }

    private fun videoFilter(plan: CompressPlan): String {
        val filters = mutableListOf<String>()
        if (plan.rescaled) {
            filters += "scale=${plan.width}:${plan.height}:flags=lanczos"
        }
        if (plan.resampled) {
            filters += "fps=${decimal(plan.fps)}"
        }
        filters += "setsar=1"
        filters += "format=yuv420p"
        return filters.joinToString(",")
    }

    private fun codecArguments(plan: CompressPlan): List<String> {
        val args = mutableListOf("-c:v", plan.encoder)
        when (plan.encoder) {
            "libx264", "libx265" -> {
                args += listOf("-preset", plan.speed.x26xPreset)
                if (plan.rateMode == RateMode.QUALITY && plan.crf != null) {
                    args += listOf("-crf", plan.crf.toString())
                } else {
                    args += listOf("-b:v", "${plan.videoBitrateKbps}k")
                }
                if (plan.encoder == "libx265") {
                    args += listOf("-x265-params", "log-level=error")
                }
            }
            "libvpx-vp9" -> {
                args += listOf("-row-mt", "1", "-deadline", "good")
                args += listOf("-cpu-used", plan.speed.vpxCpuUsed.toString())
                if (plan.rateMode == RateMode.QUALITY && plan.crf != null) {
                    args += listOf("-crf", plan.crf.toString(), "-b:v", "0")
                } else {
                    args += listOf("-b:v", "${plan.videoBitrateKbps}k")
                }
            }
            "libkvazaar" -> {
                args += listOf("-kvazaar-params", "preset=${plan.speed.kvazaarPreset}")
                args += listOf("-b:v", "${plan.videoBitrateKbps}k")
            }
            else -> args += listOf("-b:v", "${plan.videoBitrateKbps}k")
        }
        args += listOf("-g", (plan.fps * 2.0).roundToInt().coerceAtLeast(1).toString())
        return args
    }

    // -------------------------------------------------------------------------
    // Execution
    // -------------------------------------------------------------------------

    private suspend fun executeCompressPass(
        arguments: Array<String>,
        plan: CompressPlan,
        pass: CompressPass,
        output: File,
        onFraction: (Float) -> Unit,
    ): FFmpegSession = suspendCancellableCoroutine { continuation ->
        val activeSession = AtomicReference<FFmpegSession?>(null)
        continuation.invokeOnCancellation {
            activeSession.get()?.let { session ->
                runCatching { FFmpegKit.cancel(session.sessionId) }
            }
        }
        val completeCallback = FFmpegSessionCompleteCallback { session ->
            if (continuation.isActive) continuation.resume(session)
        }
        val statisticsCallback = StatisticsCallback { statistics ->
            val byTime = (statistics.time / plan.durationMs.toDouble()).toFloat()
            val byBytes = if (pass == CompressPass.FIRST) {
                0f
            } else {
                (output.length().toDouble() / plan.estimatedBytes.toDouble()).toFloat()
            }
            val fraction = max(byTime, byBytes).coerceIn(0f, 0.99f)
            onFraction(fraction)
        }
        try {
            val session = FFmpegKit.executeWithArgumentsAsync(
                arguments,
                completeCallback,
                null,
                statisticsCallback,
            )
            activeSession.set(session)
            if (!continuation.isActive) {
                runCatching { FFmpegKit.cancel(session.sessionId) }
            }
        } catch (error: Throwable) {
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }

    private fun extractError(session: FFmpegSession): String {
        val lastLine = session.output.orEmpty()
            .lineSequence()
            .map { it.trim() }
            .lastOrNull { it.isNotBlank() }
        return lastLine ?: "视频压缩失败（返回码 ${session.returnCode}）"
    }

    // -------------------------------------------------------------------------
    // Legacy operations: trim / speed / frame / mute / rotate / gif
    // -------------------------------------------------------------------------

    private fun buildExtractAudioCommand(
        input: PreparedVideo,
        request: Request,
        output: File,
    ): String {
        val settings = request.extract
        val source = quote(input.file.absolutePath)
        val target = quote(output.absolutePath)
        val totalMs = input.metadata.durationMs.coerceAtLeast(100L)
        val startMs = request.startMs.coerceIn(0L, (totalMs - 100L).coerceAtLeast(0L))
        val endMs = request.endMs.coerceIn(startMs + 100L, totalMs.coerceAtLeast(startMs + 100L))
        val clipMs = (endMs - startMs).coerceAtLeast(100L)
        val args = StringBuilder("-y -hide_banner")
        if (startMs > 0L) args.append(" -ss ${seconds(startMs)}")
        args.append(" -i $source -t ${seconds(clipMs)} -map 0:a:0 -vn")
        when (settings.format) {
            ExtractFormat.COPY -> {
                // Keep the original codec; the container extension was chosen from the codec.
                args.append(" -c:a copy")
            }
            ExtractFormat.M4A -> args.append(" -c:a aac -b:a ${settings.bitrateKbps.coerceIn(64, 320)}k")
            ExtractFormat.MP3 -> args.append(" -c:a libmp3lame -b:a ${settings.bitrateKbps.coerceIn(64, 320)}k")
            ExtractFormat.WAV -> args.append(" -c:a pcm_s16le")
            ExtractFormat.FLAC -> args.append(" -c:a flac")
        }
        if (settings.format != ExtractFormat.COPY) {
            settings.sampleRate?.let { args.append(" -ar $it") }
            settings.channels?.let { args.append(" -ac $it") }
            if (settings.normalizeLoudness) {
                args.append(" -af loudnorm=I=-16:TP=-1.5:LRA=11")
            }
        }
        if (settings.format == ExtractFormat.M4A) {
            args.append(" -movflags +faststart")
        }
        args.append(" -map_metadata 0 $target")
        return args.toString()
    }

    fun extractExtension(format: ExtractFormat, audioCodec: String): String {
        if (format != ExtractFormat.COPY) return format.extension
        return when (audioCodec.lowercase(Locale.US)) {
            "aac", "alac" -> "m4a"
            "mp3" -> "mp3"
            "opus" -> "opus"
            "vorbis" -> "ogg"
            "flac" -> "flac"
            "pcm_s16le", "pcm_s24le", "pcm_s32le", "pcm_f32le" -> "wav"
            "ac3", "eac3" -> "mka"
            else -> "m4a"
        }
    }

    /** FFmpeg video filter for the picture-effect operations; shared with unit tests. */
    fun effectFilter(operation: Operation, level: EffectLevel): String {
        val strength = level.strength.toDouble()
        return when (operation) {
            Operation.BRIGHTEN -> "eq=brightness=${decimal(0.16 * strength)}"
            Operation.CONTRAST -> "eq=contrast=${decimal(1.0 + 0.30 * strength)}"
            Operation.DENOISE -> {
                val spatial = decimal(strength)
                val temporal = decimal(3.0 * strength)
                "hqdn3d=$spatial:$spatial:$temporal:$temporal"
            }
            else -> error("该操作没有可用的画面滤镜")
        }
    }

    private fun buildLegacyCommand(input: PreparedVideo, request: Request, output: File): String {
        val source = quote(input.file.absolutePath)
        val target = quote(output.absolutePath)
        val base = "-y -hide_banner -i $source"
        val videoCodec = "-c:v mpeg4 -q:v 4"
        val audioCodec = "-c:a aac -b:a 128k"
        return when (request.operation) {
            Operation.COMPRESS -> error("压缩操作走独立链路")
            Operation.AUDIO -> error("音频提取走独立链路")
            Operation.TRIM -> {
                val start = request.startMs.coerceIn(0L, (input.metadata.durationMs - 100L).coerceAtLeast(0L))
                val end = request.endMs.coerceIn(start + 100L, input.metadata.durationMs.coerceAtLeast(start + 100L))
                val durationSeconds = ((end - start).coerceAtLeast(100L)) / 1000.0
                "-y -hide_banner -ss ${seconds(start)} -i $source -t ${decimal(durationSeconds)} " +
                    "$videoCodec $audioCodec -movflags +faststart $target"
            }
            Operation.SPEED -> {
                val factor = request.speed.factor
                if (input.metadata.hasAudio) {
                    "$base -filter_complex \"[0:v]setpts=PTS/$factor[v];[0:a]atempo=$factor[a]\" " +
                        "-map \"[v]\" -map \"[a]\" $videoCodec $audioCodec -movflags +faststart $target"
                } else {
                    "$base -vf setpts=PTS/$factor -an $videoCodec -movflags +faststart $target"
                }
            }
            Operation.FRAME -> {
                val at = request.frameMs.coerceIn(0L, input.metadata.durationMs.coerceAtLeast(0L))
                "-y -hide_banner -ss ${seconds(at)} -i $source -frames:v 1 -q:v 2 $target"
            }
            Operation.MUTE -> "$base -map 0:v:0 -an -c:v copy -movflags +faststart $target"
            Operation.ROTATE -> "$base -vf ${request.rotation.filter} $videoCodec $audioCodec -movflags +faststart $target"
            Operation.GIF -> "$base -vf \"fps=10,scale=480:-2:flags=lanczos\" -an -loop 0 $target"
            Operation.BRIGHTEN, Operation.CONTRAST, Operation.DENOISE ->
                "$base -vf \"${effectFilter(request.operation, request.effectLevel)}\" $videoCodec $audioCodec -movflags +faststart $target"
            Operation.REVERSE -> if (input.metadata.hasAudio) {
                "$base -vf reverse -af areverse $videoCodec $audioCodec -movflags +faststart $target"
            } else {
                "$base -vf reverse -an $videoCodec -movflags +faststart $target"
            }
            Operation.TEXT, Operation.LOGO, Operation.BGM -> error("叠加操作走独立链路")
        }
    }

    internal fun overlayPosition(position: OverlayPosition): String = when (position) {
        OverlayPosition.TOP_LEFT -> "x=main_w*0.045:y=main_h*0.045"
        OverlayPosition.TOP_RIGHT -> "x=main_w-overlay_w-main_w*0.045:y=main_h*0.045"
        OverlayPosition.CENTER -> "x=(main_w-overlay_w)/2:y=(main_h-overlay_h)/2"
        OverlayPosition.BOTTOM_LEFT -> "x=main_w*0.045:y=main_h-overlay_h-main_h*0.060"
        OverlayPosition.BOTTOM_CENTER -> "x=(main_w-overlay_w)/2:y=main_h-overlay_h-main_h*0.080"
        OverlayPosition.BOTTOM_RIGHT -> "x=main_w-overlay_w-main_w*0.045:y=main_h-overlay_h-main_h*0.060"
    }

    private fun displayWidth(metadata: Metadata): Int {
        val rotation = ((metadata.rotation % 360) + 360) % 360
        return if (rotation == 90 || rotation == 270) metadata.height else metadata.width
    }

    /** 生成文字/图片水印/背景音乐叠加的 FFmpeg 命令；单独暴露为 internal 便于单测。 */
    internal fun buildOverlayCommand(
        input: PreparedVideo,
        request: Request,
        output: File,
        textOverlay: File? = null,
    ): String {
        val source = quote(input.file.absolutePath)
        val target = quote(output.absolutePath)
        val videoCodec = "-c:v mpeg4 -q:v 4"
        val audioCodec = "-c:a aac -b:a 128k"
        return when (request.operation) {
            Operation.TEXT -> {
                require(request.text.isNotBlank()) { "请输入要叠加的文字" }
                val overlay = textOverlay ?: error("文字图层尚未生成")
                val position = overlayPosition(request.textPosition)
                "-y -hide_banner -i $source -i ${quote(overlay.absolutePath)} " +
                    "-filter_complex \"[0:v][1:v]overlay=$position[vout]\" " +
                    "-map \"[vout]\" -map 0:a? $videoCodec $audioCodec -movflags +faststart $target"
            }
            Operation.LOGO -> {
                val logo = request.logoFile ?: error("请先选择水印图片")
                val targetWidth = (displayWidth(input.metadata) * request.logoScale.fraction).roundToInt().coerceAtLeast(24)
                val opacity = decimal(request.logoOpacity.coerceIn(0.1f, 1f).toDouble())
                val position = overlayPosition(request.logoPosition)
                val filter = "[1:v]scale=$targetWidth:-2,format=rgba,colorchannelmixer=aa=$opacity[logo];" +
                    "[0:v][logo]overlay=$position[vout]"
                "-y -hide_banner -i $source -i ${quote(logo.absolutePath)} " +
                    "-filter_complex \"$filter\" -map \"[vout]\" -map 0:a? " +
                    "$videoCodec $audioCodec -movflags +faststart $target"
            }
            Operation.BGM -> {
                val bgm = request.bgmFile ?: error("请先选择背景音乐")
                val volume = decimal(request.bgmVolume.coerceIn(0.05f, 1f).toDouble())
                val keepOriginal = request.bgmKeepOriginal && input.metadata.hasAudio
                val audioFilter = if (keepOriginal) {
                    "[1:a]volume=$volume,aresample=44100[bgm];" +
                        "[0:a][bgm]amix=inputs=2:duration=first:dropout_transition=2[aout]"
                } else {
                    "[1:a]volume=$volume,aresample=44100[aout]"
                }
                "-y -hide_banner -i $source -stream_loop -1 -i ${quote(bgm.absolutePath)} " +
                    "-filter_complex \"$audioFilter\" -map 0:v:0 -map \"[aout]\" " +
                    "-c:v copy $audioCodec -shortest -movflags +faststart $target"
            }
            else -> error("该操作不走叠加命令")
        }
    }

    private fun renderTextOverlay(input: PreparedVideo, request: Request): File {
        val width = displayWidth(input.metadata).coerceAtLeast(320)
        val fontSize = (width * request.textSize.fraction).coerceIn(18f, 220f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = request.textColor.argb
            textSize = fontSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(fontSize * 0.08f, 0f, fontSize * 0.05f, android.graphics.Color.BLACK)
        }
        val lines = wrapOverlayText(request.text.trim(), paint, width * 0.86f - fontSize * 1.2f, 3)
        val lineHeight = fontSize * 1.32f
        val padX = fontSize * 0.55f
        val padY = fontSize * 0.35f
        val maxLineWidth = lines.maxOfOrNull { paint.measureText(it) } ?: fontSize
        val bitmapWidth = ceil(maxLineWidth + padX * 2f).toInt().coerceAtLeast(1)
        val bitmapHeight = ceil(lines.size * lineHeight + padY * 2f + fontSize * 0.2f).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            if (request.textBackground) {
                val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88000000.toInt() }
                val radius = fontSize * 0.35f
                canvas.drawRoundRect(RectF(0f, 0f, bitmapWidth.toFloat(), bitmapHeight.toFloat()), radius, radius, background)
            }
            val baseline = -paint.fontMetrics.ascent
            lines.forEachIndexed { index, line ->
                canvas.drawText(line, padX, padY + baseline + index * lineHeight, paint)
            }
            val file = File(input.file.parentFile, "text_${UUID.randomUUID()}.png")
            file.outputStream().use { output ->
                require(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "文字图层生成失败" }
            }
            return file
        } finally {
            bitmap.recycle()
        }
    }

    private fun wrapOverlayText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val result = mutableListOf<String>()
        val paragraphs = text.replace("\r", "").split('\n')
        for (paragraph in paragraphs) {
            if (result.size >= maxLines) break
            if (paragraph.isBlank()) {
                result += " "
                continue
            }
            val line = StringBuilder()
            for (character in paragraph) {
                val candidate = line.toString() + character
                if (line.isNotEmpty() && paint.measureText(candidate) > maxWidth) {
                    result += line.toString()
                    if (result.size >= maxLines) break
                    line.setLength(0)
                }
                line.append(character)
            }
            if (result.size < maxLines && line.isNotEmpty()) result += line.toString()
        }
        if (result.isEmpty()) result += ""
        return result.take(maxLines)
    }

    private fun expectedDurationMs(durationMs: Long, request: Request): Long = when (request.operation) {
        Operation.TRIM -> (request.endMs - request.startMs).coerceAtLeast(100L)
        Operation.SPEED -> (durationMs / request.speed.factor).toLong().coerceAtLeast(100L)
        Operation.FRAME -> 1L
        else -> durationMs.coerceAtLeast(100L)
    }

    private suspend fun executeLegacyFfmpeg(
        command: String,
        expectedMs: Long,
        onProgress: (Float) -> Unit,
    ): FFmpegSession = suspendCancellableCoroutine { continuation ->
        val activeSession = AtomicReference<FFmpegSession?>(null)
        continuation.invokeOnCancellation {
            activeSession.get()?.let { session ->
                runCatching { FFmpegKit.cancel(session.sessionId) }
            }
        }
        try {
            val session = FFmpegKit.executeAsync(
                command,
                { completed ->
                    if (continuation.isActive) continuation.resume(completed)
                },
                null,
                { statistics ->
                    if (expectedMs > 0L) {
                        val fraction = (statistics.time / expectedMs.toDouble())
                            .toFloat()
                            .coerceIn(0f, 0.99f)
                        onProgress(fraction)
                    }
                },
            )
            activeSession.set(session)
            if (!continuation.isActive) {
                runCatching { FFmpegKit.cancel(session.sessionId) }
            }
        } catch (error: Throwable) {
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }

    // -------------------------------------------------------------------------
    // Metadata
    // -------------------------------------------------------------------------

    private fun readMetadata(file: File): Metadata {
        val retriever = MediaMetadataRetriever()
        var extractor: MediaExtractor? = null
        var fps = 0.0
        var videoCodec = ""
        var audioCodec = ""
        var audioBitrateKbps = 0
        var extractorHasAudio = false
        try {
            retriever.setDataSource(file.absolutePath)
            extractor = MediaExtractor()
            extractor.setDataSource(file.absolutePath)
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                when {
                    mime.startsWith("video/") -> {
                        videoCodec = mime
                        fps = format.floatValue(MediaFormat.KEY_FRAME_RATE)?.toDouble() ?: fps
                    }
                    mime.startsWith("audio/") -> {
                        extractorHasAudio = true
                        audioCodec = mapAudioCodec(mime)
                        val bitrate = format.intValue(MediaFormat.KEY_BIT_RATE) ?: 0
                        if (bitrate > 0) audioBitrateKbps = bitrate / 1000
                    }
                }
            }
        } catch (_: Throwable) {
            // MediaExtractor is best-effort; MediaMetadataRetriever remains the fallback.
        } finally {
            runCatching { extractor?.release() }
        }

        fun value(key: Int): String? = runCatching { retriever.extractMetadata(key) }.getOrNull()
        val durationMs = value(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val width = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val height = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rotation = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val bitrate = value(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
        val hasAudio = extractorHasAudio || value(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        val mime = value(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
        retriever.release()

        return Metadata(
            durationMs = durationMs,
            width = width,
            height = height,
            rotation = rotation,
            fps = if (fps > 0.01) fps else 30.0,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            audioBitrateKbps = audioBitrateKbps.takeIf { it > 0 } ?: 128,
            bitrate = bitrate,
            hasAudio = hasAudio,
            mime = mime,
        )
    }

    private fun MediaFormat.floatValue(key: String): Float? {
        if (!containsKey(key)) return null
        return runCatching { getFloat(key) }.getOrElse {
            runCatching { getInteger(key).toFloat() }.getOrNull()
        }
    }

    private fun MediaFormat.intValue(key: String): Int? {
        if (!containsKey(key)) return null
        return runCatching { getInteger(key) }.getOrElse {
            runCatching { getFloat(key).toInt() }.getOrNull()
        }
    }

    private fun mapAudioCodec(mime: String): String {
        val lower = mime.lowercase(Locale.US)
        return when {
            "mp4a" in lower -> "aac"
            "mpeg" in lower -> "mp3"
            "eac3" in lower -> "eac3"
            "ac3" in lower -> "ac3"
            "alac" in lower -> "alac"
            "opus" in lower -> "opus"
            "vorbis" in lower -> "vorbis"
            else -> lower.substringAfterLast('/')
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    // -------------------------------------------------------------------------
    // Formatting
    // -------------------------------------------------------------------------

    private fun seconds(milliseconds: Long): String = decimal(milliseconds / 1000.0)

    private fun decimal(value: Double): String =
        String.format(Locale.US, "%.3f", value)

    private fun quote(path: String): String = "\"${path.replace("\\", "\\\\").replace("\"", "\\\"")}\""

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }
}
