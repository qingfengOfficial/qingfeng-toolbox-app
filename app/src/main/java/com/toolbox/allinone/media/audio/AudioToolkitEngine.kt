package com.toolbox.allinone.media.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * R66：音频工具箱（独立于视频处理）。
 *
 * 参考 EpMedia（MIT）与 RxFFmpeg 的音频功能清单与 FFmpeg 参数配方，使用工程现有 ffmpeg-kit-full
 * 重新实现为 Compose 页面，不引入第二个 FFmpeg，不复制上游源码。
 * 音频只读取应用私有缓存副本，输出写入缓存文件，由用户通过系统文档选择器保存；不上传、不覆盖原文件。
 */
object AudioToolkitEngine {

    enum class Operation(
        val label: String,
        val description: String,
        val suffix: String,
        val multiInput: Boolean = false,
    ) {
        CONVERT("格式转换", "MP3 / M4A / AAC / FLAC / WAV / OGG 互相转换，可选码率与采样率", "converted"),
        COMPRESS("压缩", "降低码率以减小体积，适合语音、播客与有声书", "compressed"),
        TRIM("裁剪", "按开始与结束时间截取片段，自动重新编码保证首尾干净", "trimmed"),
        SPEED("变速", "0.5x–2.0x 变速不变调（FFmpeg atempo 滤镜）", "speed"),
        REVERSE("倒放", "将整段音频从尾到头倒序播放（FFmpeg areverse 滤镜）", "reversed"),
        FADE("淡入淡出", "开头渐入、结尾渐出，可调淡入淡出时长", "faded"),
        MERGE("合并", "把多个音频按选择顺序首尾拼接为一个文件", "merged", multiInput = true),
        MIX("混音", "把多个音频同时叠加混合为一段（类似多轨混音）", "mixed", multiInput = true),
    }

    enum class AudioFormat(
        val label: String,
        val extension: String,
        val mime: String,
        val lossless: Boolean = false,
    ) {
        MP3("MP3", "mp3", "audio/mpeg"),
        M4A("M4A", "m4a", "audio/mp4"),
        AAC("AAC", "aac", "audio/aac"),
        FLAC("FLAC", "flac", "audio/flac", true),
        WAV("WAV", "wav", "audio/wav", true),
        OGG("OGG", "ogg", "audio/ogg"),
    }

    enum class Bitrate(val label: String, val kbps: Int) {
        K64("64 kbps", 64),
        K96("96 kbps", 96),
        K128("128 kbps", 128),
        K192("192 kbps", 192),
        K256("256 kbps", 256),
        K320("320 kbps", 320),
    }

    enum class Speed(val label: String, val factor: Double) {
        HALF("0.5x", 0.5),
        X075("0.75x", 0.75),
        X125("1.25x", 1.25),
        X150("1.5x", 1.5),
        DOUBLE("2.0x", 2.0),
    }

    val fadeOptionsMs: List<Int> = listOf(1000, 2000, 3000, 5000)

    data class SampleRate(val label: String, val hz: Int?)

    data class Request(
        val operation: Operation = Operation.CONVERT,
        val format: AudioFormat = AudioFormat.MP3,
        val bitrateKbps: Int = 192,
        val sampleRateHz: Int? = null,
        val startMs: Long = 0L,
        val endMs: Long = 0L,
        val speedFactor: Double = 1.0,
        val fadeMs: Int = 2000,
        val totalDurationMs: Long = 0L,
    ) {
        fun outputFileName(inputName: String): String {
            val base = inputName.substringBeforeLast('.').ifBlank { "audio" }
                .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(48)
            return "${base}_${operation.suffix}.${format.extension}"
        }
    }

    data class PreparedAudio(
        val file: File,
        val displayName: String,
        val durationMs: Long,
        val sizeBytes: Long,
    )

    val sampleRates = listOf(
        SampleRate("自动", null),
        SampleRate("22.05 kHz", 22050),
        SampleRate("44.1 kHz", 44100),
        SampleRate("48 kHz", 48000),
    )

    suspend fun prepare(context: Context, uri: Uri): PreparedAudio = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val dir = File(app.cacheDir, "audio_toolkit").apply { mkdirs() }
        val displayName = queryDisplayName(app, uri) ?: "audio_${System.currentTimeMillis()}"
        val target = File(dir, "input_${UUID.randomUUID()}.audio")
        val input = app.contentResolver.openInputStream(uri) ?: error("无法读取所选音频")
        input.use { source ->
            target.outputStream().use { sink -> source.copyTo(sink) }
        }
        require(target.length() > 0L) { "所选文件为空" }
        val duration = readDurationMs(target)
        PreparedAudio(target, displayName, duration, target.length())
    }

    fun cleanup(prepared: PreparedAudio) {
        runCatching { prepared.file.delete() }
    }

    /** 生成 FFmpeg 参数列表；单独暴露为 internal 便于 JVM 单测验证裁剪/变速/合并/编码配方。 */
    internal fun buildArguments(inputs: List<File>, output: File, request: Request): List<String> {
        require(inputs.isNotEmpty()) { "至少需要一个音频文件" }
        if (request.operation.multiInput) require(inputs.size >= 2) { "该操作至少需要两个音频文件" }
        require(request.bitrateKbps in 32..320) { "码率需在 32–320 kbps 之间" }
        val rate = request.sampleRateHz
        require(rate == null || rate in 8000..96000) { "采样率超出支持范围" }
        val args = mutableListOf("-y", "-hide_banner", "-loglevel", "error")
        when (request.operation) {
            Operation.TRIM -> {
                require(request.endMs > request.startMs) { "结束时间必须晚于开始时间" }
                args += listOf("-ss", seconds(request.startMs), "-to", seconds(request.endMs), "-i", inputs.first().absolutePath)
            }
            Operation.SPEED -> {
                require(request.speedFactor in 0.5..2.0) { "变速范围需在 0.5x–2.0x 之间" }
                args += listOf("-i", inputs.first().absolutePath, "-af", "atempo=${String.format(Locale.US, "%.2f", request.speedFactor)}")
            }
            Operation.REVERSE -> {
                args += listOf("-i", inputs.first().absolutePath, "-af", "areverse")
            }
            Operation.FADE -> {
                val total = request.totalDurationMs
                require(total > 0L) { "缺少音频时长，无法生成淡入淡出" }
                require(request.fadeMs in 200..10000) { "淡入淡出时长需在 0.2–10 秒之间" }
                val fade = minOf(request.fadeMs.toLong(), (total / 2).coerceAtLeast(200L))
                val outStart = (total - fade).coerceAtLeast(0L)
                args += listOf(
                    "-i", inputs.first().absolutePath,
                    "-af", "afade=t=in:st=0:d=${seconds(fade)},afade=t=out:st=${seconds(outStart)}:d=${seconds(fade)}",
                )
            }
            Operation.MERGE, Operation.MIX -> {
                inputs.forEach { args += listOf("-i", it.absolutePath) }
                // concat/amix 滤镜要求输入采样格式/声道布局一致；先统一为 44.1kHz 双声道浮点。
                val chain = buildString {
                    inputs.indices.forEach { index ->
                        append("[$index:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo[a$index];")
                    }
                    inputs.indices.forEach { index -> append("[a$index]") }
                    if (request.operation == Operation.MERGE) {
                        append("concat=n=${inputs.size}:v=0:a=1[out]")
                    } else {
                        append("amix=inputs=${inputs.size}:duration=longest:dropout_transition=2[out]")
                    }
                }
                args += listOf("-filter_complex", chain, "-map", "[out]")
            }
            Operation.CONVERT, Operation.COMPRESS -> {
                args += listOf("-i", inputs.first().absolutePath)
            }
        }
        args += codecArguments(request.format, request.bitrateKbps, rate)
        args += listOf("-vn", output.absolutePath)
        return args
    }

    private fun codecArguments(format: AudioFormat, bitrateKbps: Int, sampleRateHz: Int?): List<String> = buildList {
        when (format) {
            AudioFormat.MP3 -> addAll(listOf("-c:a", "libmp3lame", "-b:a", "${bitrateKbps}k"))
            AudioFormat.M4A -> addAll(listOf("-c:a", "aac", "-b:a", "${bitrateKbps}k", "-movflags", "+faststart"))
            AudioFormat.AAC -> addAll(listOf("-c:a", "aac", "-b:a", "${bitrateKbps}k", "-f", "adts"))
            AudioFormat.FLAC -> addAll(listOf("-c:a", "flac"))
            AudioFormat.WAV -> addAll(listOf("-c:a", "pcm_s16le"))
            AudioFormat.OGG -> addAll(listOf("-c:a", "libvorbis", "-b:a", "${bitrateKbps}k"))
        }
        if (sampleRateHz != null) addAll(listOf("-ar", sampleRateHz.toString()))
    }

    fun expectedDurationMs(inputs: List<PreparedAudio>, request: Request): Long {
        val first = inputs.firstOrNull()?.durationMs?.coerceAtLeast(0L) ?: 0L
        return when (request.operation) {
            Operation.TRIM -> (request.endMs - request.startMs).coerceAtLeast(100L)
            Operation.SPEED -> (first / request.speedFactor.coerceAtLeast(0.1)).toLong().coerceAtLeast(100L)
            Operation.MERGE -> inputs.sumOf { it.durationMs.coerceAtLeast(0L) }.coerceAtLeast(100L)
            Operation.MIX -> inputs.maxOfOrNull { it.durationMs.coerceAtLeast(0L) }?.coerceAtLeast(100L) ?: 100L
            else -> first.coerceAtLeast(100L)
        }
    }

    suspend fun process(
        inputs: List<PreparedAudio>,
        request: Request,
        onProgress: (Float) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        require(inputs.isNotEmpty()) { "请先选择音频文件" }
        val first = inputs.first()
        val output = File(first.file.parentFile, "output_${UUID.randomUUID()}.${request.format.extension}")
        output.delete()
        val args = buildArguments(inputs.map { it.file }, output, request)
        val expectedMs = expectedDurationMs(inputs, request)
        val session = execute(args, expectedMs, onProgress)
        val code = session.returnCode
        if (code?.isValueCancel == true) {
            output.delete()
            throw kotlinx.coroutines.CancellationException("音频处理已取消")
        }
        if (code?.isValueSuccess != true) {
            output.delete()
            val detail = session.output.orEmpty().lineSequence().map { it.trim() }.lastOrNull { it.isNotBlank() }
            error(detail ?: "音频处理失败（返回码 $code），请换一种输出格式或检查音频文件")
        }
        require(output.isFile && output.length() > 0L) { "FFmpeg 没有生成有效音频文件" }
        onProgress(1f)
        output
    }

    private suspend fun execute(
        arguments: List<String>,
        expectedMs: Long,
        onProgress: (Float) -> Unit,
    ): FFmpegSession = suspendCancellableCoroutine { continuation ->
        val active = AtomicReference<FFmpegSession?>(null)
        continuation.invokeOnCancellation {
            active.get()?.let { runCatching { FFmpegKit.cancel(it.sessionId) } }
        }
        try {
            val session = FFmpegKit.executeWithArgumentsAsync(
                arguments.toTypedArray(),
                { completed -> if (continuation.isActive) continuation.resume(completed) },
                null,
                { statistics ->
                    if (expectedMs > 0L) {
                        val fraction = (statistics.time / expectedMs.toDouble()).toFloat().coerceIn(0f, 0.99f)
                        onProgress(fraction)
                    }
                },
            )
            active.set(session)
            if (!continuation.isActive) runCatching { FFmpegKit.cancel(session.sessionId) }
        } catch (error: Throwable) {
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }

    private fun seconds(ms: Long): String = String.format(Locale.US, "%.3f", ms.coerceAtLeast(0L) / 1000.0)

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    private fun readDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
