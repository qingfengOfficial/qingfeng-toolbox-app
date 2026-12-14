package com.toolbox.allinone.media

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale

/**
 * 读取本地音频的“真实技术参数”和常见标签。
 *
 * MediaStore 只给标题/歌手/专辑/时长/大小，播放页要显示码率、采样率、声道、
 * 编码、文件大小和年份/曲风/曲目号/作曲时，需要 MediaExtractor + 标签兜底。
 * 只对 content/file 读取，不对 http(s) 发起额外网络请求。
 */
object AudioTechnicalInfoReader {
    private const val MAX_TAG_BYTES = 512 * 1024

    fun canRead(context: Context, uri: Uri): Boolean = when (uri.scheme?.lowercase(Locale.ROOT)) {
        "content", "file", null -> true
        else -> false
    }

    fun read(context: Context, uri: Uri): AudioTechnicalInfo {
        if (!canRead(context, uri)) return AudioTechnicalInfo()
        val fromExtractor = readFormat(context, uri)
        val size = runCatching { fileSize(context, uri) }.getOrDefault(0L)
        return fromExtractor.copy(fileSizeBytes = if (size > 0L) size else fromExtractor.fileSizeBytes)
    }

    fun readTags(context: Context, uri: Uri): MusicTagInfo {
        if (!canRead(context, uri)) return MusicTagInfo()
        val retriever = MediaMetadataRetriever()
        val common = try {
            retriever.setDataSource(context, uri)
            fun meta(key: Int): String = runCatching { retriever.extractMetadata(key) }.getOrNull().orEmpty()
            MusicTagInfo(
                albumArtist = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) meta(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST) else "",
                year = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) meta(MediaMetadataRetriever.METADATA_KEY_YEAR) else "",
                genre = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) meta(MediaMetadataRetriever.METADATA_KEY_GENRE) else "",
                composer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) meta(MediaMetadataRetriever.METADATA_KEY_COMPOSER) else "",
                trackNumber = "",
            )
        } catch (_: Throwable) {
            MusicTagInfo()
        } finally {
            runCatching { retriever.release() }
        }
        val raw = runCatching { readRawTags(context, uri) }.getOrDefault(MusicTagInfo())
        return MusicTagInfo(
            albumArtist = common.albumArtist.ifBlank { raw.albumArtist },
            year = common.year.ifBlank { raw.year },
            genre = common.genre.ifBlank { raw.genre },
            trackNumber = raw.trackNumber,
            composer = common.composer.ifBlank { raw.composer },
        )
    }

    private fun readFormat(context: Context, uri: Uri): AudioTechnicalInfo {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            val index = (0 until extractor.trackCount).firstOrNull { i ->
                val mime = runCatching { extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) }.getOrNull()
                mime?.startsWith("audio/", ignoreCase = true) == true
            } ?: return AudioTechnicalInfo()
            val format = extractor.getTrackFormat(index)
            fun int(key: String): Int = runCatching { format.getInteger(key) }.getOrNull() ?: 0
            AudioTechnicalInfo(
                bitrateKbps = (int(MediaFormat.KEY_BIT_RATE) / 1000).takeIf { it > 0 } ?: 0,
                sampleRateHz = int(MediaFormat.KEY_SAMPLE_RATE),
                channels = int(MediaFormat.KEY_CHANNEL_COUNT),
                bitDepth = int("bits-per-sample"),
                codec = codecLabel(format.getString(MediaFormat.KEY_MIME).orEmpty()),
            )
        } catch (_: Throwable) {
            AudioTechnicalInfo()
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun fileSize(context: Context, uri: Uri): Long {
        val afd = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r") }.getOrNull()
        val afdLength = runCatching { afd?.use { it.length } }.getOrNull() ?: 0L
        if (afdLength > 0L) return afdLength
        val projection = arrayOf(OpenableColumns.SIZE)
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val column = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (column >= 0 && !cursor.isNull(column)) size = cursor.getLong(column)
                }
            }
        }
        return size
    }

    private fun codecLabel(mime: String): String = when (mime.lowercase(Locale.ROOT)) {
        "audio/mpeg" -> "MP3"
        "audio/mp4", "audio/mp4a-latm", "audio/aac", "audio/aac-adts" -> "AAC"
        "audio/flac", "audio/x-flac" -> "FLAC"
        "audio/ogg", "audio/vorbis" -> "Vorbis"
        "audio/opus" -> "Opus"
        "audio/raw", "audio/pcm" -> "PCM"
        "audio/x-wav", "audio/wav" -> "WAV"
        "audio/amr", "audio/3gpp" -> "AMR"
        else -> mime.substringAfter('/', "").uppercase(Locale.ROOT)
    }

    /**
     * 只解析 ID3v2 / FLAC Vorbis Comment 的少量文本标签；失败一律返回空，
     * 不能让一次标签解析失败影响播放页。
     */
    private fun readRawTags(context: Context, uri: Uri): MusicTagInfo {
        val stream = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull() ?: return MusicTagInfo()
        return stream.use {
            val head = ByteArray(10)
            if (!readFully(it, head)) return@use MusicTagInfo()
            when {
                head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte() -> readId3(it, head)
                head[0] == 'f'.code.toByte() && head[1] == 'L'.code.toByte() && head[2] == 'a'.code.toByte() && head[3] == 'C'.code.toByte() -> readFlac(it)
                else -> MusicTagInfo()
            }
        }
    }

    private fun readId3(stream: InputStream, header: ByteArray): MusicTagInfo {
        val version = header[3].toInt() and 0xFF
        val tagSize = syncSafe(header, 6)
        if (tagSize <= 0 || tagSize > MAX_TAG_BYTES) return MusicTagInfo()
        val body = ByteArray(tagSize)
        if (!readFully(stream, body)) return MusicTagInfo()
        var pos = 0
        var albumArtist = ""
        var year = ""
        var genre = ""
        var track = ""
        var composer = ""
        while (pos + 10 <= body.size) {
            val id = String(body, pos, 4, Charsets.ISO_8859_1)
            if (!id.all { it.isLetterOrDigit() }) break
            val frameSize = if (version >= 4) syncSafe(body, pos + 4) else beInt(body, pos + 4)
            if (frameSize <= 0 || frameSize > body.size - pos - 10) break
            val data = body.copyOfRange(pos + 10, pos + 10 + frameSize)
            val text = decodeId3Text(data)
            when (id) {
                "TPE2" -> albumArtist = text
                "TYER", "TDRC", "TDRL" -> year = text.take(4)
                "TCON" -> genre = text
                "TRCK" -> track = text
                "TCOM" -> composer = text
            }
            pos += 10 + frameSize
        }
        return MusicTagInfo(albumArtist, year, genre, track, composer)
    }

    private fun readFlac(stream: InputStream): MusicTagInfo {
        var albumArtist = ""
        var year = ""
        var genre = ""
        var track = ""
        var composer = ""
        var blockHeader = ByteArray(4)
        var consumed = 0
        while (consumed < MAX_TAG_BYTES && readFully(stream, blockHeader)) {
            val last = (blockHeader[0].toInt() and 0x80) != 0
            val type = blockHeader[0].toInt() and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)
            consumed += 4 + length
            if (length < 0 || length > MAX_TAG_BYTES) break
            val body = ByteArray(length)
            if (!readFully(stream, body)) break
            if (type == 4) {
                val comment = parseVorbisComment(body)
                albumArtist = comment["albumartist"].orEmpty()
                year = comment["date"].orEmpty().take(4).ifBlank { comment["year"].orEmpty() }
                genre = comment["genre"].orEmpty()
                track = comment["tracknumber"].orEmpty()
                composer = comment["composer"].orEmpty()
            }
            if (last) break
        }
        return MusicTagInfo(albumArtist, year, genre, track, composer)
    }

    private fun parseVorbisComment(data: ByteArray): Map<String, String> {
        if (data.size < 8) return emptyMap()
        val out = linkedMapOf<String, String>()
        var pos = 0
        val vendorLength = leInt(data, pos).coerceAtLeast(0)
        if (vendorLength > data.size - 4) return emptyMap()
        pos += 4 + vendorLength
        if (pos + 4 > data.size) return emptyMap()
        val count = leInt(data, pos).coerceIn(0, 64)
        pos += 4
        repeat(count) {
            if (pos + 4 > data.size) return out
            val length = leInt(data, pos).coerceAtLeast(0)
            pos += 4
            if (pos + length > data.size) return out
            val line = String(data, pos, length, Charsets.UTF_8)
            pos += length
            val split = line.indexOf('=')
            if (split > 0) out[line.substring(0, split).lowercase(Locale.ROOT)] = line.substring(split + 1)
        }
        return out
    }

    private fun decodeId3Text(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val charset = when (data[0].toInt() and 0xFF) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        return runCatching {
            String(data, 1, data.size - 1, charset)
                .trim('\u0000', ' ', '\uFEFF')
                .replace("\r", " ")
                .replace("\n", " ")
                .trim()
        }.getOrDefault("")
    }

    private fun syncSafe(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)

    private fun beInt(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)

    private fun leInt(data: ByteArray, offset: Int): Int =
        (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)

    private fun readFully(stream: InputStream, target: ByteArray): Boolean {
        var offset = 0
        while (offset < target.size) {
            val read = stream.read(target, offset, target.size - offset)
            if (read <= 0) return false
            offset += read
        }
        return true
    }
}
