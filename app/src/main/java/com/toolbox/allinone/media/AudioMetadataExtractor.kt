package com.toolbox.allinone.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

/**
 * 音频内嵌元数据提取器（零依赖，纯二进制解析）：
 * MP3 ID3v2：APIC 内嵌封面、USLT 内嵌歌词；FLAC：METADATA_BLOCK_PICTURE 封面
 */
object AudioMetadataExtractor {

    // 【安全】畸形文件可在 ID3 头里声明任意大的 tagSize（syncsafe 最大约 256MB）。
    // 旧实现 `ByteArray(tagSize)` 按声明长度一次性分配，喂一个声明 0x7FFFFFFF 的文件就 OOM 崩溃。
    // 现改为：流式逐帧解析（只按单帧长度分配）+ 单帧/单张内嵌图上限 + 帧数上限。
    private const val MAX_TAG_BYTES = 16 * 1024 * 1024      // 愿意遍历的 ID3 tag 上限
    private const val MAX_FRAME_BYTES = 16 * 1024 * 1024    // 单帧 / 单张 FLAC 内嵌图上限
    private const val MAX_FRAMES = 512                      // 帧数上限，防千帧垃圾文件堆积

    fun readEmbeddedCover(context: Context, uri: Uri): Bitmap? = runCatching {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { parseCover(it) }
    }.getOrNull()

    fun readEmbeddedLyrics(context: Context, uri: Uri): String? = runCatching {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { parseLyrics(it) }
    }.getOrNull()

    private fun parseCover(input: java.io.InputStream): Bitmap? {
        val head = ByteArray(10)
        if (input.read(head) != 10) return null
        return when {
            isId3(head) -> {
                val frames = readFrames(input, syncsafe(head, 6))
                for ((id, data) in frames) {
                    if (id == "APIC") return decodeApic(data)?.let { scaleDown(it, 720) }
                }
                null
            }
            isFlac(head) -> readFlacPicture(input)
            else -> null
        }
    }

    private fun parseLyrics(input: java.io.InputStream): String? {
        val head = ByteArray(10)
        if (input.read(head) != 10) return null
        if (!isId3(head)) return null
        val frames = readFrames(input, syncsafe(head, 6))
        for ((id, data) in frames) {
            if (id == "USLT") return decodeLyrics(data)
        }
        return null
    }

    private fun isId3(h: ByteArray) = h[0] == 'I'.code.toByte() && h[1] == 'D'.code.toByte() && h[2] == '3'.code.toByte()
    private fun isFlac(h: ByteArray) = h[0] == 'f'.code.toByte() && h[1] == 'L'.code.toByte() && h[2] == 'a'.code.toByte() && h[3] == 'C'.code.toByte()

    private fun syncsafe(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or (b[off + 3].toInt() and 0x7F)

    /** 流式逐帧解析 ID3v2 tag：不按 tag 总长分配内存，只按单帧长度分配。 */
    private fun readFrames(input: java.io.InputStream, tagSize: Int): List<Pair<String, ByteArray>> {
        val result = mutableListOf<Pair<String, ByteArray>>()
        if (tagSize <= 0) return result
        // 只愿意走 MAX_TAG_BYTES，多出来的直接放弃（真机上正常 tag 远小于此）
        val limit = minOf(tagSize, MAX_TAG_BYTES)
        val header = ByteArray(10)
        var consumed = 0
        while (consumed + 10 <= limit && result.size < MAX_FRAMES) {
            if (!readFully(input, header)) break
            consumed += 10
            val id = String(header, 0, 4, Charsets.ISO_8859_1)
            if (id == "\u0000\u0000\u0000\u0000") break
            // v2.3 帧长为普通 big-endian，最高位置 1 时会变成负数，必须显式判掉
            val size = ((header[4].toInt() and 0xFF) shl 24) or
                ((header[5].toInt() and 0xFF) shl 16) or
                ((header[6].toInt() and 0xFF) shl 8) or (header[7].toInt() and 0xFF)
            if (size <= 0) break                                  // 非法帧长，终止解析
            if (consumed + size > limit) break                    // 帧声明越界 tag 长度，终止
            if (size > MAX_FRAME_BYTES) {                         // 单帧过大：跳过而不是分配
                if (!skipFully(input, size)) break
                consumed += size
                continue
            }
            val data = ByteArray(size)
            if (!readFully(input, data)) break
            consumed += size
            result.add(id to data)
        }
        return result
    }

    /** 读满 buf.length 字节；提前 EOF 返回 false。 */
    private fun readFully(input: java.io.InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val n = input.read(buf, off, buf.size - off)
            if (n <= 0) return false
            off += n
        }
        return true
    }

    /** 跳过 exactly 字节；提前 EOF 返回 false。 */
    private fun skipFully(input: java.io.InputStream, exactly: Int): Boolean {
        var left = exactly.toLong()
        while (left > 0) {
            val n = input.skip(left)
            if (n > 0) { left -= n; continue }
            // skip 可能返回 0，退化为读一个字节推进
            if (input.read() < 0) return false
            left--
        }
        return true
    }

    private fun decodeApic(data: ByteArray): Bitmap? {
        if (data.size < 12) return null
        var idx = 1
        while (idx < data.size && data[idx] != 0.toByte()) idx++
        idx++
        if (idx >= data.size) return null
        idx++
        if (idx + 1 < data.size && data[idx] == 0xFF.toByte() && data[idx + 1] == 0xFE.toByte()) {
            idx += 2
            while (idx + 1 < data.size && !(data[idx] == 0.toByte() && data[idx + 1] == 0.toByte())) idx += 2
            idx += 2
        } else {
            while (idx < data.size && data[idx] != 0.toByte()) idx++
            idx++
        }
        if (idx >= data.size) return null
        val imgBytes = data.copyOfRange(idx, data.size)
        return BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
    }

    private fun decodeLyrics(data: ByteArray): String? {
        if (data.size < 8) return null
        val encoding = data[0].toInt() and 0xFF
        val end = if (encoding == 1 || encoding == 2) {
            var i = 4
            while (i + 1 < data.size && !(data[i] == 0.toByte() && data[i + 1] == 0.toByte())) i += 2
            i + 2
        } else {
            var i = 4
            while (i < data.size && data[i] != 0.toByte()) i++
            i + 1
        }
        if (end >= data.size) return null
        val textBytes = data.copyOfRange(end, data.size)
        val text = when (encoding) {
            0 -> String(textBytes, Charsets.ISO_8859_1)
            1 -> String(textBytes, Charsets.UTF_16)
            2 -> String(textBytes, Charsets.UTF_16BE)
            else -> String(textBytes, Charsets.UTF_8)
        }.trim()
        return text.takeIf { it.isNotBlank() }
    }

    private fun readFlacPicture(input: java.io.InputStream): Bitmap? {
        var last = false
        val header = ByteArray(4)
        while (!last) {
            if (input.read(header) != 4) return null
            last = (header[0].toInt() and 0x80) != 0
            val type = header[0].toInt() and 0x7F
            val len = ((header[1].toInt() and 0xFF) shl 16) or ((header[2].toInt() and 0xFF) shl 8) or (header[3].toInt() and 0xFF)
            if (type == 6) {
                // 【安全】len 为 24-bit（最大 16MB），畸形文件可声明 16MB 内嵌图，同样要设上限
                if (len <= 0 || len > MAX_FRAME_BYTES) return null
                val data = ByteArray(len)
                var read = 0
                while (read < len) {
                    val n = input.read(data, read, len - read)
                    if (n <= 0) return null
                    read += n
                }
                return decodeFlacPicture(data)?.let { scaleDown(it, 720) }
            } else {
                var skipped = 0
                val buf = ByteArray(8192)
                while (skipped < len) {
                    val n = input.read(buf, 0, minOf(8192, len - skipped))
                    if (n <= 0) return null
                    skipped += n
                }
            }
        }
        return null
    }

    private fun decodeFlacPicture(data: ByteArray): Bitmap? {
        if (data.size < 12) return null
        var idx = 4
        val mimeLen = beInt(data, idx); idx += 4
        // 【安全】beInt 高位置 1 时返回负数，必须显式判掉，否则 idx 可能被带偏
        if (mimeLen < 0 || idx + mimeLen > data.size) return null
        idx += mimeLen
        val descLen = beInt(data, idx); idx += 4
        if (descLen < 0 || idx + descLen > data.size) return null
        idx += descLen
        idx += 16
        if (idx + 4 > data.size) return null
        val dataLen = beInt(data, idx); idx += 4
        if (dataLen <= 0 || idx + dataLen > data.size) return null
        return BitmapFactory.decodeByteArray(data, idx, dataLen)
    }

    private fun beInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)

    private fun scaleDown(bmp: Bitmap, maxSize: Int): Bitmap {
        val w = bmp.width; val h = bmp.height
        if (w <= maxSize && h <= maxSize) return bmp
        val ratio = maxSize.toFloat() / maxOf(w, h)
        return Bitmap.createScaledBitmap(bmp, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }
}