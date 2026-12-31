package com.toolbox.allinone.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 听歌识曲结果。字段来自网易云 audio/match 返回的 song 对象。
 * 识别只上传 6 秒音频的声学指纹（rawdata，约 1.6–2KB Base64），不上传原始录音。
 */
data class RecognizedSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val coverUrl: String,
    val startTimeMs: Long = 0L,
    val albumId: Long = 0L,
    val artistIds: List<Long> = emptyList(),
    val score: Int = 0,
) {
    fun toOnlineSong(): OnlineSong = OnlineSong(
        id = id,
        title = title,
        artist = artist.ifBlank { "未知歌手" },
        album = album,
        durationMs = durationMs,
        coverUrl = coverUrl,
        songUrl = null,
        platformTag = "网易云",
        albumId = albumId,
        artistIds = artistIds,
    )
}

/**
 * 网易云听歌识曲客户端（afp.wasm 指纹由 WebView 本地计算，这里只负责上传指纹与解析结果）。
 * 与 NcmDirectClient 独立：不依赖登录 Cookie，使用公开的 audio/match 接口。
 */
object MusicRecognizer {
    const val MATCH_URL = "https://interface.music.163.com/api/music/audio/match"
    const val SAMPLE_RATE = 48_000
    const val RECORD_SECONDS = 6
    const val TARGET_SAMPLES = SAMPLE_RATE * RECORD_SECONDS
    private const val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=UTF-8"
    private const val UA =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/102.0.0.0 Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /** 构造 x-www-form-urlencoded 请求体（抽成纯函数便于 JVM 单测）。 */
    fun buildFormBody(fingerprint: String, sessionId: String = UUID.randomUUID().toString()): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        return listOf(
            "sessionId" to sessionId,
            "algorithmCode" to "shazam_v2",
            "duration" to RECORD_SECONDS.toString(),
            "rawdata" to fingerprint,
            "times" to "2",
            "decrypt" to "1",
        ).joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
    }

    /** 调用网易云识曲接口；指纹为空/网络异常时返回失败。 */
    suspend fun matchFingerprint(fingerprint: String): Result<List<RecognizedSong>> = withContext(Dispatchers.IO) {
        runCatching {
            require(fingerprint.isNotBlank()) { "指纹为空，请重新录制" }
            val request = Request.Builder()
                .url(MATCH_URL)
                .header("Accept", "*/*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Origin", "chrome-extension://pgphbbekcgpfaekhcbjamjjkegcclhhd")
                .header("User-Agent", UA)
                .post(buildFormBody(fingerprint).toRequestBody(FORM_MEDIA_TYPE.toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("识曲服务返回 HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) error("识曲服务返回空响应")
                parseMatchResponse(body)
            }
        }
    }

    /** 解析 audio/match JSON；无结果返回空列表。抽成纯函数便于单测。 */
    fun parseMatchResponse(json: String): List<RecognizedSong> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        val results = data.optJSONArray("result") ?: return emptyList()
        val out = ArrayList<RecognizedSong>(results.length())
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val song = item.optJSONObject("song") ?: continue
            val id = song.optLong("id")
            val title = song.optString("name").takeIf { it.isNotBlank() } ?: continue
            val artists = song.optJSONArray("artists")
            val artistNames = ArrayList<String>()
            val artistIds = ArrayList<Long>()
            if (artists != null) {
                for (j in 0 until artists.length()) {
                    val artist = artists.optJSONObject(j) ?: continue
                    val name = artist.optString("name").takeIf { it.isNotBlank() }
                    if (name != null) artistNames += name
                    val aid = artist.optLong("id")
                    if (aid > 0) artistIds += aid
                }
            }
            val album = song.optJSONObject("album")
            val albumName = album?.optString("name").orEmpty()
            val cover = normalizeCoverUrl(album?.optString("picUrl").orEmpty().ifBlank { album?.optString("blurPicUrl").orEmpty() })
            val duration = song.optLong("duration").takeIf { it > 0 }
                ?: song.optJSONObject("hMusic")?.optLong("playTime")?.takeIf { it > 0 }
                ?: 0L
            out += RecognizedSong(
                id = id,
                title = title,
                artist = artistNames.joinToString(" / ").ifBlank { "未知歌手" },
                album = albumName,
                durationMs = duration,
                coverUrl = cover,
                startTimeMs = item.optLong("startTime"),
                albumId = album?.optLong("id") ?: 0L,
                artistIds = artistIds,
                score = song.optInt("score"),
            )
        }
        // 同一首歌只保留匹配度最高的一条（不同时间段可能重复命中）。
        return out.distinctBy { it.id }.sortedByDescending { it.score }
    }

    private fun normalizeCoverUrl(url: String): String = when {
        url.isBlank() -> ""
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> url
    }
}

/**
 * 麦克风 6 秒 PCM16 采集。默认 48kHz 单声道；设备不支持 48kHz 时降级 44.1kHz 并线性重采样到 48kHz，
 * 保证送入 afp.wasm 的样本率恒为 48kHz。不落盘、不保存录音。
 */
object MicPcmRecorder {
    private const val FALLBACK_RATE = 44_100

    @SuppressLint("MissingPermission")
    suspend fun recordSixSeconds(
        onProgress: (Float) -> Unit = {},
        onAmplitude: (Float) -> Unit = {},
    ): ByteArray = withContext(Dispatchers.IO) {
        val rate = if (canInit(MusicRecognizer.SAMPLE_RATE)) MusicRecognizer.SAMPLE_RATE else FALLBACK_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = if (minBuf > 0) maxOf(minBuf * 2, 8192) else 16384
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            error("麦克风初始化失败，可能被其他应用占用或设备不支持录音")
        }
        val out = ByteArrayOutputStream(bufferSize * 4)
        val shortBuf = ShortArray(2048)
        val byteBuf = ByteArray(shortBuf.size * 2)
        var smoothed = 0f
        try {
            recorder.startRecording()
            val totalMs = recordMsFor()
            val start = System.currentTimeMillis()
            var lastProgressNotify = -1
            var lastAmpNotify = 0L
            while (currentCoroutineContext().isActive) {
                val elapsed = System.currentTimeMillis() - start
                if (elapsed >= totalMs) break
                val n = recorder.read(shortBuf, 0, shortBuf.size)
                if (n <= 0) {
                    if (n == AudioRecord.ERROR_INVALID_OPERATION || n == AudioRecord.ERROR_BAD_VALUE) {
                        error("读取麦克风失败（$n）")
                    }
                    continue
                }
                var sumSq = 0.0
                for (i in 0 until n) {
                    val s = shortBuf[i]
                    sumSq += s.toDouble() * s.toDouble()
                    byteBuf[i * 2] = (s.toInt() and 0xFF).toByte()
                    byteBuf[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
                }
                out.write(byteBuf, 0, n * 2)
                val rms = kotlin.math.sqrt(sumSq / n).toFloat() / 32768f
                smoothed = smoothed * 0.55f + (rms * 7f).coerceIn(0f, 1f) * 0.45f
                val now = System.currentTimeMillis()
                if (now - lastAmpNotify >= 40) {
                    lastAmpNotify = now
                    onAmplitude(smoothed)
                }
                val progress = ((now - start).toFloat() / RECORD_SECONDS_MS).coerceIn(0f, 1f)
                val pct = (progress * 100).toInt()
                if (pct != lastProgressNotify) {
                    lastProgressNotify = pct
                    onProgress(progress)
                }
                // 48kHz 下约 6s 即 288000 样本；多录 0.4s 防调度抖动，最终截断到精确 6s。
                val targetBytes = targetInputBytes(rate)
                if (out.size() >= targetBytes) break
            }
            onProgress(1f)
            val raw = out.toByteArray()
            if (raw.size < 2) error("没有录到声音，请重试")
            resamplePcm16To48k(raw, rate)
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }
    }

    private val RECORD_SECONDS_MS get() = MusicRecognizer.RECORD_SECONDS * 1000L

    private fun recordMsFor(): Long = RECORD_SECONDS_MS + 450L

    private fun targetInputBytes(rate: Int): Int {
        val samples = ((RECORD_SECONDS_MS + 450L) * rate / 1000L).toInt()
        return samples * 2
    }

    @SuppressLint("MissingPermission")
    private fun canInit(rate: Int): Boolean {
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false
        val r = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, 8192),
            )
        }.getOrNull() ?: return false
        val ok = r.state == AudioRecord.STATE_INITIALIZED
        runCatching { r.release() }
        return ok
    }

    /**
     * PCM16 重采样到 48kHz 并裁成恰好 288000 样本（6 秒）。不足补零，保证 wasm 索引不越界。
     * 纯函数，便于单测。
     */
    fun resamplePcm16To48k(pcm: ByteArray, sourceRate: Int): ByteArray {
        val inSamples = pcm.size / 2
        val target = ByteArray(MusicRecognizer.TARGET_SAMPLES * 2)
        if (inSamples <= 0) return target
        fun sampleAt(index: Int): Float {
            val i = index.coerceIn(0, inSamples - 1)
            val lo = pcm[i * 2].toInt() and 0xFF
            val hi = pcm[i * 2 + 1].toInt()
            return ((hi shl 8) or lo).toShort().toFloat()
        }
        for (i in 0 until MusicRecognizer.TARGET_SAMPLES) {
            val srcPos: Float = if (sourceRate == MusicRecognizer.SAMPLE_RATE) {
                i.toFloat()
            } else {
                i.toFloat() * sourceRate.toFloat() / MusicRecognizer.SAMPLE_RATE.toFloat()
            }
            val idx = srcPos.toInt()
            if (idx >= inSamples) {
                // 采样不足：尾部补零
                target[i * 2] = 0
                target[i * 2 + 1] = 0
                continue
            }
            val v: Float = if (sourceRate == MusicRecognizer.SAMPLE_RATE || idx + 1 >= inSamples) {
                sampleAt(idx)
            } else {
                val frac = srcPos - idx
                sampleAt(idx) * (1f - frac) + sampleAt(idx + 1) * frac
            }
            val s = v.roundToInt().coerceIn(-32768, 32767)
            target[i * 2] = (s and 0xFF).toByte()
            target[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return target
    }

    /** 返回给 UI 的简易音量条数据：从 PCM16 计算样本绝对值峰值（0..1）。 */
    fun pcmPeak(pcm: ByteArray): Float {
        if (pcm.size < 2) return 0f
        var peak = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val s = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toInt()
            peak = maxOf(peak, abs(s))
            i += 2
        }
        return (peak / 32768f).coerceIn(0f, 1f)
    }
}