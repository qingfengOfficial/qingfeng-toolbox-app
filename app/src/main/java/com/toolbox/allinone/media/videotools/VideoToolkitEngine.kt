package com.toolbox.allinone.media.videotools

import android.content.ContentResolver
import android.content.Context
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Local-only video processing. FFmpeg reads a private cache copy and writes another private
 * cache file; the UI then hands the result to the system document picker. No upload, no URL
 * resolver, no bundled media source.
 *
 * Compression follows the Voyage-style plan pipeline:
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

    data class Request(
        val operation: Operation,
        val compress: CompressSettings = CompressSettings(),
        val extract: ExtractSettings = ExtractSettings(),
        val startMs: Long = 0L,
        val endMs: Long = 0L,
        val speed: Speed = Speed.DOUBLE,
        val frameMs: Long = 0L,
        val rotation: Rotation = Rotation.R90,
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
        val command = buildLegacyCommand(input, request, output)
        val session = executeLegacyFfmpeg(command, expectedMs, onProgress)
        val returnCode = session.returnCode
        if (returnCode?.isValueCancel == true) {
            output.delete()
            throw kotlinx.coroutines.CancellationException("视频处理已取消")
        }
        if (returnCode?.isValueSuccess != true) {
            output.delete()
            error("FFmpeg 处理失败（返回码 $returnCode），请换一种操作或检查视频编码。")
        }
        require(output.isFile && output.length() > 0L) { "FFmpeg 没有生成有效文件" }
        onProgress(1f)
        return output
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
        }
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
