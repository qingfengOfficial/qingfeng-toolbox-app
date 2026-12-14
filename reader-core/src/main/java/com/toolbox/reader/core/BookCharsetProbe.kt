package com.toolbox.reader.core

import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 本地书籍编码探测。
 *
 * 行为对齐 Legado 的 `EncodingDetect`（BOM 优先、UTF-8 严格校验、GB18030 兜底），
 * 但去掉了 icu4j 依赖，改为纯 JDK 解码器判定，便于在 :reader-core 中独立测试与复用。
 */
object BookCharsetProbe {

    data class Detection(val charset: Charset, val bomBytes: Int)

    private val GB18030: Charset = runCatching { Charset.forName("GB18030") }
        .getOrElse { Charset.forName("GBK") }

    fun detect(sample: ByteArray): Detection {
        if (sample.isEmpty()) return Detection(Charsets.UTF_8, 0)

        // 1. BOM 优先：UTF-8 / UTF-16LE / UTF-16BE
        when {
            sample.size >= 3 && sample[0] == 0xEF.toByte() &&
                sample[1] == 0xBB.toByte() && sample[2] == 0xBF.toByte() ->
                return Detection(Charsets.UTF_8, 3)
            sample.size >= 2 && sample[0] == 0xFF.toByte() && sample[1] == 0xFE.toByte() ->
                return Detection(Charset.forName("UTF-16LE"), 2)
            sample.size >= 2 && sample[0] == 0xFE.toByte() && sample[1] == 0xFF.toByte() ->
                return Detection(Charset.forName("UTF-16BE"), 2)
        }

        // 2. 无 BOM 的 UTF-16：零字节占比明显偏高（中文小说 UTF-16 文本也会出现该特征）
        val probe = sample.copyOf(minOf(sample.size, 8192))
        if (probe.size >= 64) {
            val evenZero = probe.indices.count { it % 2 == 0 && probe[it] == 0.toByte() }
            val oddZero = probe.indices.count { it % 2 == 1 && probe[it] == 0.toByte() }
            val half = probe.size / 2
            if (oddZero > half / 3 && evenZero * 6 < oddZero) return Detection(Charset.forName("UTF-16LE"), 0)
            if (evenZero > half / 3 && oddZero * 6 < evenZero) return Detection(Charset.forName("UTF-16BE"), 0)
        }

        // 3. UTF-8 严格校验：能完整解码即视为 UTF-8。
        // 采样窗口可能正好切在多字节字符中间，末尾最多回退 3 字节再判定，
        // 否则一本 UTF-8 书会被误判成 GB18030（表现为满屏乱码）。
        if (isStrictUtf8AllowingTruncatedTail(probe)) return Detection(Charsets.UTF_8, 0)

        // 4. 中文常见编码兜底
        return Detection(GB18030, 0)
    }

    /** 解码整段字节，自动跳过 BOM。 */
    fun decode(bytes: ByteArray, detection: Detection = detect(bytes)): String {
        val body = if (detection.bomBytes in 1..bytes.size) {
            bytes.copyOfRange(detection.bomBytes, bytes.size)
        } else {
            bytes
        }
        return String(body, detection.charset)
    }

    private fun isStrictUtf8AllowingTruncatedTail(bytes: ByteArray): Boolean {
        for (tail in 0..minOf(MAX_TRUNCATED_TAIL, bytes.size)) {
            if (isStrictUtf8(bytes.copyOf(bytes.size - tail))) return true
        }
        return false
    }

    private fun isStrictUtf8(bytes: ByteArray): Boolean {
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(java.nio.ByteBuffer.wrap(bytes))
            true
        } catch (_: Exception) {
            false
        }
    }

    /** UTF-8 单个字符最多 4 字节，末尾最多丢掉 3 字节即可对齐字符边界。 */
    private const val MAX_TRUNCATED_TAIL = 3
}
