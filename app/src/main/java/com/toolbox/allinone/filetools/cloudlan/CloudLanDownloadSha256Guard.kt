package com.toolbox.allinone.filetools.cloudlan

import java.io.InputStream
import java.security.MessageDigest

/** Validates a SHA-256 digest advertised by the trusted, certificate-pinned peer. */
internal object CloudLanDownloadSha256Guard {
    fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        input.use { stream ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun validate(expectedHex: String, actualHex: String) {
        val expected = expectedHex.trim().lowercase()
        val actual = actualHex.trim().lowercase()
        require(expected.matches(Regex("[a-f0-9]{64}"))) { "远端 SHA-256 校验值格式无效" }
        require(actual.matches(Regex("[a-f0-9]{64}"))) { "本地 SHA-256 计算结果无效" }
        if (!MessageDigestCompat.constantTimeEquals(expected, actual)) {
            throw IllegalStateException("文件 SHA-256 校验失败：文件内容可能已变化或传输损坏")
        }
    }
}

private object MessageDigestCompat {
    fun constantTimeEquals(left: String, right: String): Boolean {
        var diff = left.length xor right.length
        val size = minOf(left.length, right.length)
        for (index in 0 until size) diff = diff or (left[index].code xor right[index].code)
        return diff == 0
    }
}
