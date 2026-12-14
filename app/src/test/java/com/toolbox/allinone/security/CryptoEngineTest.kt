package com.toolbox.allinone.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class CryptoEngineTest {

    @Test
    fun hashMatchesKnownVectors() {
        assertEquals(
            "900150983cd24fb0d6963f7d28e17f72",
            CryptoEngine.digest("abc", CryptoEngine.hashAlgorithmById("MD5")!!, upperCase = false),
        )
        assertEquals(
            "a9993e364706816aba3e25717850c26c9cd0d89d",
            CryptoEngine.digest("abc", CryptoEngine.hashAlgorithmById("SHA1")!!, upperCase = false),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            CryptoEngine.digest("abc", CryptoEngine.hashAlgorithmById("SHA256")!!, upperCase = false),
        )
        assertEquals(
            "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a" +
                "2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f",
            CryptoEngine.digest("abc", CryptoEngine.hashAlgorithmById("SHA512")!!, upperCase = false),
        )
    }

    @Test
    fun hmacMatchesRfc4231Case2() {
        val hmac = CryptoEngine.digest(
            "what do ya want for nothing?",
            CryptoEngine.hashAlgorithmById("HMACSHA256")!!,
            key = "Jefe",
            upperCase = false,
        )
        assertEquals("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843", hmac)
    }

    @Test
    fun pbkdf2MatchesKnownVector() {
        val key = CryptoEngine.deriveKey("password", "salt".toByteArray(Charsets.UTF_8), 1, 32)
        assertEquals(
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            CryptoEngine.toHex(key),
        )
    }

    @Test
    fun everyAlgorithmRoundTrips() {
        val plain = "清风工具箱 · 本地加密 2026\n第二行 with ASCII & 中文"
        CryptoEngine.algorithms.forEach { algorithm ->
            val envelope = CryptoEngine.encrypt(plain, "correct horse battery staple", algorithm, iterations = 10_000)
            assertTrue("信封应带 QFC1 头：$envelope", envelope.startsWith("QFC1."))
            assertEquals("${algorithm.label} 往返失败", plain, CryptoEngine.decrypt(envelope, "correct horse battery staple"))
        }
    }

    @Test
    fun wrongPassphraseFailsCleanly() {
        val envelope = CryptoEngine.encrypt("secret", "right-pass", CryptoEngine.algorithms.first())
        val failure = runCatching { CryptoEngine.decrypt(envelope, "wrong-pass") }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("口令不正确或密文已损坏，无法解密", failure?.message)
    }

    @Test
    fun tamperedGcmPayloadIsRejected() {
        val envelope = CryptoEngine.encrypt("payload", "pass", CryptoEngine.algorithmById("AESGCM")!!)
        val parts = envelope.split('.').toMutableList()
        val bytes = CryptoEngine.decodeBase64(parts[5])
        bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 0x01).toByte()
        parts[5] = CryptoEngine.encodeBase64(bytes, urlSafe = true)
        val tampered = parts.joinToString(".")
        assertNotEquals(envelope, tampered)
        val failure = runCatching { CryptoEngine.decrypt(tampered, "pass") }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun envelopeRejectsMalformedInput() {
        assertTrue(runCatching { CryptoEngine.parse("hello") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { CryptoEngine.parse("QFC9.AESGCM.10000.aaaa.bbbb.cccc") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { CryptoEngine.parse("QFC1.NOPE.10000.aaaa.bbbb.cccc") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { CryptoEngine.parse("QFC1.AESGCM.99999999.aaaa.bbbb.cccc") }.exceptionOrNull() is IllegalArgumentException)
        val badIv = "QFC1.AESGCM.10000.${CryptoEngine.encodeBase64(ByteArray(16), true)}." +
            "${CryptoEngine.encodeBase64(ByteArray(4), true)}.${CryptoEngine.encodeBase64(byteArrayOf(1), true)}"
        assertTrue(runCatching { CryptoEngine.parse(badIv) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun base64AndHexRoundTrip() {
        val original = "清风工具箱 QF-2026".toByteArray(Charsets.UTF_8)
        val standard = CryptoEngine.encodeBase64(original)
        val urlSafe = CryptoEngine.encodeBase64(original, urlSafe = true)
        assertTrue(CryptoEngine.decodeBase64(standard).contentEquals(original))
        assertTrue(CryptoEngine.decodeBase64(urlSafe).contentEquals(original))
        // 不接受点号之外的分隔符，也不应静默返回空
        assertTrue(runCatching { CryptoEngine.decodeBase64("!!not-base64!!") }.exceptionOrNull() is IllegalArgumentException)

        val hex = CryptoEngine.toHex(original)
        assertTrue(CryptoEngine.fromHex(hex).contentEquals(original))
        assertTrue(CryptoEngine.fromHex(hex.uppercase()).contentEquals(original))
        assertTrue(runCatching { CryptoEngine.fromHex("abc") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { CryptoEngine.fromHex("zz") }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun fileDigestsStreamMatchesByteVectors() {
        val result = CryptoEngine.fileDigests(ByteArrayInputStream("abc".toByteArray(Charsets.UTF_8)), "abc.txt")
        assertEquals(3L, result.bytes)
        assertEquals("900150983cd24fb0d6963f7d28e17f72", result.md5)
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", result.sha1)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.sha256)
        assertTrue(result.sha512.startsWith("ddaf35a193617aba"))
        assertTrue(result.elapsedMs >= 0L)
        assertFalse(result.name.isBlank())
    }

    @Test
    fun emptyInputsAreRejected() {
        assertTrue(
            runCatching { CryptoEngine.encrypt("", "pass", CryptoEngine.algorithms.first()) }
                .exceptionOrNull() is IllegalArgumentException,
        )
        assertTrue(
            runCatching { CryptoEngine.encrypt("text", "", CryptoEngine.algorithms.first()) }
                .exceptionOrNull() is IllegalArgumentException,
        )
        assertTrue(
            runCatching {
                CryptoEngine.digest("text", CryptoEngine.hashAlgorithmById("HMACSHA256")!!, key = "")
            }.exceptionOrNull() is IllegalArgumentException,
        )
    }

    @Test
    fun identifyHashGuessesByShape() {
        // 32 位 hex -> MD5，64 位 -> SHA-256，128 位 -> SHA-512
        assertEquals("MD5", CryptoEngine.identifyHash("900150983cd24fb0d6963f7d28e17f72").first().algorithm)
        assertEquals("SHA-256", CryptoEngine.identifyHash("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad").first().algorithm)
        assertEquals("SHA-1", CryptoEngine.identifyHash("a9993e364706816aba3e25717850c26c9cd0d89d").first().algorithm)
        assertEquals("SHA-512", CryptoEngine.identifyHash("ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f").first().algorithm)
        assertEquals("bcrypt", CryptoEngine.identifyHash("\$2b\$10\$abcdefghijklmnopqrstuv").first().algorithm)
        assertEquals("Argon2", CryptoEngine.identifyHash("\$argon2id\$v=19\$m=65536,t=3,p=4\$c2FsdA\$aGFzaA").first().algorithm)
        assertTrue(CryptoEngine.identifyHash("这不是哈希").isEmpty())
        assertTrue(CryptoEngine.identifyHash("").isEmpty())
        // 纯 hex 不应被误报成 Base64 的 SHA-384
        assertEquals(1, CryptoEngine.identifyHash("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad").size)
    }

    @Test
    fun fileEncryptionRoundTripsAcrossChunks() {
        val plain = ByteArray(7_000) { index -> (index % 251).toByte() }
        val encrypted = java.io.ByteArrayOutputStream()
        val written = CryptoEngine.encryptFile(
            java.io.ByteArrayInputStream(plain), encrypted, "file-pass",
            iterations = 10_000, chunkSize = 4_096,
        )
        assertEquals(plain.size.toLong(), written)
        val payload = encrypted.toByteArray()
        assertTrue("QFF1 文件头", payload.size > 40 && String(payload, 0, 4, Charsets.US_ASCII) == "QFF1")

        val decrypted = java.io.ByteArrayOutputStream()
        val read = CryptoEngine.decryptFile(java.io.ByteArrayInputStream(payload), decrypted, "file-pass")
        assertEquals(plain.size.toLong(), read)
        assertTrue(decrypted.toByteArray().contentEquals(plain))
    }

    @Test
    fun fileEncryptionRejectsWrongPassphraseAndTamper() {
        val plain = "清风工具箱 文件加密测试".toByteArray(Charsets.UTF_8)
        val encrypted = java.io.ByteArrayOutputStream()
        CryptoEngine.encryptFile(
            java.io.ByteArrayInputStream(plain), encrypted, "right",
            iterations = 10_000, chunkSize = 4_096,
        )
        val payload = encrypted.toByteArray()

        val wrongPass = runCatching {
            CryptoEngine.decryptFile(java.io.ByteArrayInputStream(payload), java.io.ByteArrayOutputStream(), "wrong")
        }.exceptionOrNull()
        assertTrue(wrongPass is IllegalArgumentException)
        assertEquals("口令不正确或文件已损坏，无法解密", wrongPass?.message)

        // 改坏最后一块的密文（长度字段固定，直接翻转倒数第一个字节）
        val tampered = payload.copyOf()
        tampered[tampered.size - 1] = (tampered[tampered.size - 1].toInt() xor 0x01).toByte()
        val tamperFailure = runCatching {
            CryptoEngine.decryptFile(java.io.ByteArrayInputStream(tampered), java.io.ByteArrayOutputStream(), "right")
        }.exceptionOrNull()
        assertTrue(tamperFailure is IllegalArgumentException)

        val badMagic = payload.copyOf()
        badMagic[0] = 'X'.code.toByte()
        val magicFailure = runCatching {
            CryptoEngine.decryptFile(java.io.ByteArrayInputStream(badMagic), java.io.ByteArrayOutputStream(), "right")
        }.exceptionOrNull()
        assertTrue(magicFailure is IllegalArgumentException)
        assertTrue(magicFailure?.message.orEmpty().contains("QFF1"))
    }
}
