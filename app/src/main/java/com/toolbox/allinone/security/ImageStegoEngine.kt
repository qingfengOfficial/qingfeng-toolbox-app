package com.toolbox.allinone.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.IOException

/**
 * R67：图片 LSB 隐写（参考 CryptX 的图片隐写能力方向，自研实现，不复制上游源码）。
 *
 * 文字按 UTF-8 编码，写入 PNG 解码后每个像素 R/G/B 通道的最低有效位；Alpha 不改动。
 * 头部固定 10 字节：魔数 `QFLSB1` + 4 字节大端长度。输出必须保存为 PNG 等无损格式，
 * JPEG 重新压缩会破坏最低位数据。本工具用于轻度隐藏，不等同于加密，敏感内容请先 AES 加密。
 */
object ImageStegoEngine {

    private val MAGIC = "QFLSB1".toByteArray(Charsets.US_ASCII)
    private const val HEADER_SIZE = 10
    private val CHANNEL_SHIFTS = intArrayOf(16, 8, 0)

    /** 单张图片最多处理 800 万像素，避免解码后 ARGB 位图占用过多内存。 */
    const val MAX_PIXELS = 8_000_000

    fun capacityBytes(pixelCount: Int): Int = ((pixelCount.toLong() * 3L) / 8L).toInt() - HEADER_SIZE

    fun payloadBytes(text: String): ByteArray = text.toByteArray(Charsets.UTF_8)

    /** 纯像素数组实现，便于 JVM 单测；不修改入参。 */
    internal fun embedPixels(source: IntArray, text: String): IntArray {
        require(text.isNotEmpty()) { "请输入要隐藏的文字" }
        val payload = payloadBytes(text)
        val capacity = capacityBytes(source.size)
        require(capacity >= 4) { "图片尺寸太小，无法隐藏数据" }
        require(payload.size <= capacity) {
            "文字太长：当前图片最多隐藏 $capacity 字节，超出 ${payload.size - capacity} 字节"
        }
        val header = ByteArray(HEADER_SIZE)
        MAGIC.copyInto(header, 0)
        header[6] = ((payload.size ushr 24) and 0xFF).toByte()
        header[7] = ((payload.size ushr 16) and 0xFF).toByte()
        header[8] = ((payload.size ushr 8) and 0xFF).toByte()
        header[9] = (payload.size and 0xFF).toByte()
        val combined = header + payload
        val totalBits = combined.size * 8
        val out = source.copyOf()
        var bitIndex = 0
        var pixelIndex = 0
        while (pixelIndex < out.size && bitIndex < totalBits) {
            var color = out[pixelIndex]
            for (shift in CHANNEL_SHIFTS) {
                if (bitIndex >= totalBits) break
                val bit = (combined[bitIndex ushr 3].toInt() ushr (7 - (bitIndex and 7))) and 1
                color = (color and (0xFF shl shift).inv()) or (bit shl shift)
                bitIndex++
            }
            out[pixelIndex] = color
            pixelIndex++
        }
        return out
    }

    internal fun extractPixels(source: IntArray): String {
        val capacity = capacityBytes(source.size)
        require(capacity >= 1) { "图片尺寸太小，无法读取隐写数据" }
        val totalBits = source.size.toLong() * 3L
        require(HEADER_SIZE * 8L <= totalBits) { "图片尺寸太小，无法读取隐写数据" }

        fun bitAt(index: Int): Int {
            val pixel = source[index / 3]
            val shift = CHANNEL_SHIFTS[index % 3]
            return (pixel ushr shift) and 1
        }

        fun byteAt(byteIndex: Int): Int {
            var value = 0
            val base = byteIndex * 8
            for (offset in 0 until 8) value = (value shl 1) or bitAt(base + offset)
            return value
        }

        val header = ByteArray(HEADER_SIZE) { byteAt(it).toByte() }
        if (!header.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw IllegalArgumentException("未发现清风隐写数据，或图片已被压缩/编辑破坏")
        }
        val length = ((header[6].toInt() and 0xFF) shl 24) or
            ((header[7].toInt() and 0xFF) shl 16) or
            ((header[8].toInt() and 0xFF) shl 8) or
            (header[9].toInt() and 0xFF)
        require(length in 1..capacity) { "隐写数据长度异常，图片可能已被裁剪或压缩" }
        val payload = ByteArray(length) { byteAt(HEADER_SIZE + it).toByte() }
        val text = String(payload, Charsets.UTF_8)
        require(text.isNotEmpty()) { "隐藏内容为空" }
        return text
    }

    fun loadBitmap(context: Context, uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val pixels = info.size.width.toLong() * info.size.height.toLong()
            if (pixels > MAX_PIXELS) {
                throw IllegalArgumentException("图片超过 800 万像素，请先缩小后再试")
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    fun embedBitmap(source: Bitmap, text: String): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val embedded = embedPixels(pixels, text)
        return Bitmap.createBitmap(embedded, width, height, Bitmap.Config.ARGB_8888)
    }

    @Throws(IOException::class)
    fun savePng(context: Context, bitmap: Bitmap, uri: Uri) {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("无法打开目标文件")
        stream.use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw IOException("保存 PNG 失败，请检查存储空间")
            }
        }
    }
}
