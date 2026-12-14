package com.toolbox.allinone.security

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 本机加密与哈希：全部走 JDK/Android 自带的 `javax.crypto`、`java.security`，不联网、不引第三方库。
 *
 * 功能组合参考 PersonX-46/CryptX（MIT）：对称加解密、哈希、HMAC、Base64/Hex、文件哈希；
 * 代码自写，未复制其实现。密文用自描述信封，解密时不需要用户重新选算法。
 */
object CryptoEngine {

    /** 密钥派生迭代次数：手机端约几十毫秒，兼顾口令强度与响应。 */
    const val DEFAULT_ITERATIONS = 120_000
    const val MAX_INPUT_CHARS = 400_000

    data class Algorithm(
        val id: String,
        val label: String,
        val transformation: String,
        val keyBytes: Int,
        val ivBytes: Int,
        val legacy: Boolean,
        val authenticated: Boolean,
        val note: String,
    )

    val algorithms: List<Algorithm> = listOf(
        Algorithm(
            id = "AESGCM",
            label = "AES-256-GCM",
            transformation = "AES/GCM/NoPadding",
            keyBytes = 32,
            ivBytes = 12,
            legacy = false,
            authenticated = true,
            note = "带完整性校验，篡改密文会直接失败；默认推荐。",
        ),
        Algorithm(
            id = "AESCBC",
            label = "AES-256-CBC",
            transformation = "AES/CBC/PKCS5Padding",
            keyBytes = 32,
            ivBytes = 16,
            legacy = false,
            authenticated = false,
            note = "兼容老系统；没有完整性校验，密文被改动可能解出乱码。",
        ),
        Algorithm(
            id = "DESEDE",
            label = "3DES",
            transformation = "DESede/CBC/PKCS5Padding",
            keyBytes = 24,
            ivBytes = 8,
            legacy = true,
            authenticated = false,
            note = "旧算法，只用于兼容旧数据，不建议新数据使用。",
        ),
        Algorithm(
            id = "DES",
            label = "DES",
            transformation = "DES/CBC/PKCS5Padding",
            keyBytes = 8,
            ivBytes = 8,
            legacy = true,
            authenticated = false,
            note = "旧算法，强度不足，只做兼容与教学演示。",
        ),
        Algorithm(
            id = "BLOWFISH",
            label = "Blowfish",
            transformation = "Blowfish/CBC/PKCS5Padding",
            keyBytes = 16,
            ivBytes = 8,
            legacy = true,
            authenticated = false,
            note = "旧算法，只做兼容；新数据请用 AES-GCM。",
        ),
    )

    data class HashAlgorithm(val id: String, val label: String, val jcaName: String)

    val hashAlgorithms: List<HashAlgorithm> = listOf(
        HashAlgorithm("MD5", "MD5", "MD5"),
        HashAlgorithm("SHA1", "SHA-1", "SHA-1"),
        HashAlgorithm("SHA256", "SHA-256", "SHA-256"),
        HashAlgorithm("SHA512", "SHA-512", "SHA-512"),
        HashAlgorithm("HMACSHA256", "HMAC-SHA256", "HmacSHA256"),
    )

    data class Envelope(
        val algorithm: Algorithm,
        val iterations: Int,
        val salt: ByteArray,
        val iv: ByteArray,
        val payload: ByteArray,
    )

    data class FileDigests(
        val name: String,
        val bytes: Long,
        val elapsedMs: Long,
        val md5: String,
        val sha1: String,
        val sha256: String,
        val sha512: String,
    )

    /** 哈希类型猜测：只按长度/字符集/前缀给可能性，不宣称“识别成功”。 */
    data class HashGuess(val algorithm: String, val bits: Int, val note: String)

    /** 文件加密格式：4 字节 magic + 版本 + salt + 迭代 + 分块大小 + 若干 [iv|长度|密文]。 */
    private const val FILE_MAGIC = "QFF1"
    private const val FILE_VERSION = 1
    const val FILE_CHUNK_BYTES = 256 * 1024

    private const val ENVELOPE_PREFIX = "QFC1"
    private val random = SecureRandom()

    fun algorithmById(id: String): Algorithm? = algorithms.firstOrNull { it.id.equals(id, true) }

    fun hashAlgorithmById(id: String): HashAlgorithm? = hashAlgorithms.firstOrNull { it.id.equals(id, true) }

    /** 加密文本并返回单行信封：`QFC1.<算法>.<迭代>.<salt>.<iv>.<密文>`，各段 base64url。 */
    fun encrypt(
        plainText: String,
        passphrase: String,
        algorithm: Algorithm,
        iterations: Int = DEFAULT_ITERATIONS,
    ): String {
        require(plainText.isNotEmpty()) { "要加密的内容为空" }
        require(plainText.length <= MAX_INPUT_CHARS) { "内容超过 $MAX_INPUT_CHARS 字上限" }
        require(passphrase.isNotEmpty()) { "口令不能为空" }
        require(iterations in 10_000..1_000_000) { "迭代次数超出范围" }

        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(algorithm.ivBytes).also(random::nextBytes)
        val key = deriveKey(passphrase, salt, iterations, algorithm.keyBytes)
        val cipher = Cipher.getInstance(algorithm.transformation)
        if (algorithm.authenticated) {
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, keyAlgorithm(algorithm)), GCMParameterSpec(128, iv))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, keyAlgorithm(algorithm)), IvParameterSpec(iv))
        }
        val payload = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return listOf(
            ENVELOPE_PREFIX,
            algorithm.id,
            iterations.toString(),
            encodeBase64(salt, urlSafe = true),
            encodeBase64(iv, urlSafe = true),
            encodeBase64(payload, urlSafe = true),
        ).joinToString(".")
    }

    /** 解密信封。口令错误或密文被篡改统一报“口令不正确或密文已损坏”，不返回半截明文。 */
    fun decrypt(envelopeText: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "口令不能为空" }
        val envelope = parse(envelopeText)
        val key = deriveKey(passphrase, envelope.salt, envelope.iterations, envelope.algorithm.keyBytes)
        val plain = runCatching {
            val cipher = Cipher.getInstance(envelope.algorithm.transformation)
            if (envelope.algorithm.authenticated) {
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    SecretKeySpec(key, keyAlgorithm(envelope.algorithm)),
                    GCMParameterSpec(128, envelope.iv),
                )
            } else {
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    SecretKeySpec(key, keyAlgorithm(envelope.algorithm)),
                    IvParameterSpec(envelope.iv),
                )
            }
            cipher.doFinal(envelope.payload)
        }.getOrElse {
            throw IllegalArgumentException("口令不正确或密文已损坏，无法解密")
        }
        val text = runCatching { String(plain, Charsets.UTF_8) }.getOrNull()
            ?: throw IllegalArgumentException("解密结果不是有效文本")
        // 可打印性粗检：避免把二进制噪声当正文显示。
        val suspicious = text.count { it.code < 0x20 && it != '\n' && it != '\r' && it != '\t' }
        require(suspicious <= text.length / 10) { "解密结果不像文本，可能口令或算法不匹配" }
        return text
    }

    fun parse(envelopeText: String): Envelope {
        val trimmed = envelopeText.trim()
        require(trimmed.isNotEmpty()) { "密文为空" }
        val parts = trimmed.split('.')
        require(parts.size == 6) { "密文格式不是 QFC1 信封（应为 6 段，以点分隔）" }
        require(parts[0].equals(ENVELOPE_PREFIX, true)) { "不认识的密文头，应形如 QFC1.<算法>.<迭代>.<salt>.<iv>.<密文>" }
        val algorithm = algorithmById(parts[1]) ?: throw IllegalArgumentException("不支持的算法：${parts[1]}")
        val iterations = parts[2].toIntOrNull()?.takeIf { it in 10_000..1_000_000 }
            ?: throw IllegalArgumentException("迭代次数无效：${parts[2]}")
        val salt = decodeBase64(parts[3], "salt")
        val iv = decodeBase64(parts[4], "iv")
        val payload = decodeBase64(parts[5], "密文")
        require(salt.size >= 8) { "salt 太短，密文已损坏" }
        require(iv.size == algorithm.ivBytes) { "${algorithm.label} 的 iv 应为 ${algorithm.ivBytes} 字节，实际 ${iv.size}" }
        require(payload.isNotEmpty()) { "密文内容为空" }
        return Envelope(algorithm, iterations, salt, iv, payload)
    }

    /** 哈希文本；HMAC 需要 key。非 HMAC 算法忽略 key。 */
    fun digest(text: String, algorithm: HashAlgorithm, key: String = "", upperCase: Boolean = true): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val hex = if (algorithm.jcaName.startsWith("Hmac")) {
            require(key.isNotEmpty()) { "HMAC 需要填写密钥" }
            val mac = Mac.getInstance(algorithm.jcaName)
            mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), algorithm.jcaName))
            mac.doFinal(bytes).hexString()
        } else {
            MessageDigest.getInstance(algorithm.jcaName).digest(bytes).hexString()
        }
        return if (upperCase) hex.uppercase(Locale.ROOT) else hex
    }

    /** 流式计算文件摘要：一次读取同时喂四个摘要，避免多次打开与整包进内存。 */
    fun fileDigests(stream: InputStream, name: String = "文件"): FileDigests {
        val started = System.nanoTime()
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val sha512 = MessageDigest.getInstance("SHA-512")
        var total = 0L
        val buffer = ByteArray(64 * 1024)
        stream.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                total += read
                md5.update(buffer, 0, read)
                sha1.update(buffer, 0, read)
                sha256.update(buffer, 0, read)
                sha512.update(buffer, 0, read)
            }
        }
        return FileDigests(
            name = name,
            bytes = total,
            elapsedMs = (System.nanoTime() - started) / 1_000_000,
            md5 = md5.digest().hexString(),
            sha1 = sha1.digest().hexString(),
            sha256 = sha256.digest().hexString(),
            sha512 = sha512.digest().hexString(),
        )
    }

    fun encodeBase64(bytes: ByteArray, urlSafe: Boolean = false): String {
        val encoder = if (urlSafe) Base64.getUrlEncoder().withoutPadding() else Base64.getEncoder()
        return encoder.encodeToString(bytes)
    }

    fun decodeBase64(value: String, field: String = "内容"): ByteArray {
        val cleaned = value.filterNot { it.isWhitespace() }
        require(cleaned.isNotEmpty()) { "$field 为空" }
        val bytes = runCatching { Base64.getUrlDecoder().decode(cleaned) }
            .recoverCatching { Base64.getDecoder().decode(padBase64(cleaned)) }
            .getOrElse { throw IllegalArgumentException("$field 不是有效的 Base64") }
        require(bytes.isNotEmpty()) { "$field 解码为空" }
        return bytes
    }

    fun toHex(bytes: ByteArray): String = bytes.hexString()

    fun fromHex(value: String): ByteArray {
        val cleaned = value.filterNot { it.isWhitespace() }
        require(cleaned.isNotEmpty()) { "Hex 内容为空" }
        require(cleaned.all { it.isHexDigit() }) { "Hex 含非法字符" }
        require(cleaned.length % 2 == 0) { "Hex 长度必须是偶数（每字节两位）" }
        val out = ByteArray(cleaned.length / 2)
        for (index in out.indices) {
            val high = cleaned[index * 2].hexValue()
            val low = cleaned[index * 2 + 1].hexValue()
            out[index] = ((high shl 4) or low).toByte()
        }
        return out
    }

    /**
     * 按字符串形态猜哈希类型：16 进制按位数，Base64 按解码后字节数，bcrypt/Argon2 按前缀。
     * 结果只是“可能是”，不做校验；同一段可能同时是 MD5 的 hex 与别的编码，所以返回列表。
     */
    fun identifyHash(raw: String): List<HashGuess> {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return emptyList()
        val guesses = ArrayList<HashGuess>()

        if (cleaned.startsWith("\$2a\$") || cleaned.startsWith("\$2b\$") || cleaned.startsWith("\$2y\$")) {
            guesses += HashGuess("bcrypt", 0, "bcrypt 口令哈希（带版本与 cost，无法还原原文）")
        } else if (cleaned.startsWith("\$argon2")) {
            guesses += HashGuess("Argon2", 0, "Argon2 口令哈希（带参数，无法还原原文）")
        } else if (cleaned.startsWith("\$6\$")) {
            guesses += HashGuess("SHA-512 crypt", 0, "Unix SHA-512 crypt 口令哈希")
        } else if (cleaned.startsWith("\$1\$")) {
            guesses += HashGuess("MD5 crypt", 0, "Unix MD5 crypt 口令哈希（旧格式）")
        }

        val looksHex = cleaned.all { it.isHexDigit() }
        if (looksHex) {
            val table = mapOf(
                8 to Triple("CRC32", 32, "8 位十六进制，常见于 CRC32 校验和"),
                32 to Triple("MD5", 128, "32 位十六进制，最常见是 MD5"),
                40 to Triple("SHA-1", 160, "40 位十六进制，最常见是 SHA-1"),
                56 to Triple("SHA-224", 224, "56 位十六进制，可能是 SHA-224"),
                64 to Triple("SHA-256", 256, "64 位十六进制，最常见是 SHA-256"),
                96 to Triple("SHA-384", 384, "96 位十六进制，常见于 SHA-384"),
                128 to Triple("SHA-512", 512, "128 位十六进制，最常见是 SHA-512"),
            )
            table[cleaned.length]?.let { (name, bits, note) -> guesses += HashGuess(name, bits, note) }
        }

        // 纯 16 进制且已命中上表时不再做 Base64 猜测，避免把 64 位 hex 误报成 48 字节的 SHA-384。
        if (guesses.isEmpty() || !looksHex) {
            val bytes = runCatching { decodeBase64(cleaned) }.getOrNull()
            if (bytes != null) {
                val table = mapOf(
                    16 to Triple("MD5", 128, "Base64 编码的 16 字节摘要，可能是 MD5"),
                    20 to Triple("SHA-1", 160, "Base64 编码的 20 字节摘要，可能是 SHA-1"),
                    28 to Triple("SHA-224", 224, "Base64 编码的 28 字节摘要，可能是 SHA-224"),
                    32 to Triple("SHA-256", 256, "Base64 编码的 32 字节摘要，可能是 SHA-256"),
                    48 to Triple("SHA-384", 384, "Base64 编码的 48 字节摘要，可能是 SHA-384"),
                    64 to Triple("SHA-512", 512, "Base64 编码的 64 字节摘要，可能是 SHA-512"),
                )
                table[bytes.size]?.let { (name, bits, note) -> guesses += HashGuess(name, bits, note) }
            }
        }
        return guesses.distinctBy { it.algorithm }
    }

    /**
     * 流式加密文件：AES-256-GCM + PBKDF2 派生，每 256 KB 一个独立块（各自带 iv 与认证标签），
     * 不把整个文件读进内存。返回处理的明文字节数。
     */
    fun encryptFile(
        input: InputStream,
        output: OutputStream,
        passphrase: String,
        iterations: Int = DEFAULT_ITERATIONS,
        chunkSize: Int = FILE_CHUNK_BYTES,
        onProgress: ((processed: Long) -> Unit)? = null,
    ): Long {
        require(passphrase.isNotEmpty()) { "口令不能为空" }
        require(iterations in 10_000..1_000_000) { "迭代次数超出范围" }
        require(chunkSize in 4 * 1024..4 * 1024 * 1024) { "分块大小应在 4 KB–4 MB" }
        val salt = ByteArray(16).also(random::nextBytes)
        val key = deriveKey(passphrase, salt, iterations, 32)
        val data = DataOutputStream(BufferedOutputStream(output, 64 * 1024))
        data.write(FILE_MAGIC.toByteArray(Charsets.US_ASCII))
        data.writeByte(FILE_VERSION)
        data.write(salt)
        data.writeInt(iterations)
        data.writeInt(chunkSize)
        var total = 0L
        val buffer = ByteArray(chunkSize)
        var reported = 0L
        while (true) {
            val read = readFully(input, buffer)
            if (read <= 0) break
            val iv = ByteArray(12).also(random::nextBytes)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            val payload = cipher.doFinal(buffer, 0, read)
            data.write(iv)
            data.writeInt(payload.size)
            data.write(payload)
            total += read
            if (total - reported >= 1024 * 1024) {
                reported = total
                onProgress?.invoke(total)
            }
        }
        data.flush()
        onProgress?.invoke(total)
        return total
    }

    /** 解密 [encryptFile] 产物；口令错或任意块被改都会抛错，调用方应丢弃已写出的半成品。 */
    fun decryptFile(
        input: InputStream,
        output: OutputStream,
        passphrase: String,
        onProgress: ((processed: Long) -> Unit)? = null,
    ): Long {
        require(passphrase.isNotEmpty()) { "口令不能为空" }
        val data = DataInputStream(BufferedInputStream(input, 64 * 1024))
        val out = BufferedOutputStream(output, 64 * 1024)
        try {
            val magic = ByteArray(4)
            data.readFully(magic)
            require(String(magic, Charsets.US_ASCII) == FILE_MAGIC) { "不是 QFF1 加密文件，或文件头已损坏" }
            val version = data.readUnsignedByte()
            require(version == FILE_VERSION) { "不支持的 QFF1 版本：$version" }
            val salt = ByteArray(16).also { data.readFully(it) }
            val iterations = data.readInt()
            require(iterations in 10_000..1_000_000) { "文件里的迭代次数无效，可能已损坏" }
            val chunkSize = data.readInt()
            require(chunkSize in 4 * 1024..4 * 1024 * 1024) { "文件里的分块大小无效，可能已损坏" }
            val key = deriveKey(passphrase, salt, iterations, 32)
            var total = 0L
            var reported = 0L
            while (true) {
                val iv = ByteArray(12)
                val head = data.read(iv)
                if (head < 0) break
                if (head < iv.size) data.readFully(iv, head, iv.size - head)
                val length = data.readInt()
                require(length in 16..chunkSize + 1024) { "密文块长度异常，文件可能已损坏" }
                val payload = ByteArray(length).also { data.readFully(it) }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
                val plain = runCatching { cipher.doFinal(payload) }.getOrElse {
                    throw IllegalArgumentException("口令不正确或文件已损坏，无法解密")
                }
                out.write(plain)
                total += plain.size
                if (total - reported >= 1024 * 1024) {
                    reported = total
                    onProgress?.invoke(total)
                }
            }
            out.flush()
            onProgress?.invoke(total)
            return total
        } finally {
            runCatching { out.flush() }
        }
    }

    /** 大小与耗时的人类可读格式，界面与报告共用。 */
    fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    private fun keyAlgorithm(algorithm: Algorithm): String = when (algorithm.id) {
        "DESEDE" -> "DESede"
        "DES" -> "DES"
        "BLOWFISH" -> "Blowfish"
        else -> "AES"
    }

    /** PBKDF2-HMAC-SHA256；internal 便于 JVM 单测用 RFC 向量校验，界面不直接调用。 */
    internal fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int, keyBytes: Int): ByteArray {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, keyBytes * 8)
        return try {
            factory.generateSecret(spec).encoded.copyOf(keyBytes)
        } catch (failure: Exception) {
            throw IllegalArgumentException("当前设备不支持 PBKDF2-HMAC-SHA256：${failure.message ?: "未知错误"}")
        } finally {
            spec.clearPassword()
        }
    }

    private fun padBase64(value: String): String = when (value.length % 4) {
        0 -> value
        2 -> "$value=="
        3 -> "$value="
        else -> value
    }

    /** 读满 buffer 或读到 EOF；返回实际字节数，0 表示已到末尾。 */
    private fun readFully(input: InputStream, buffer: ByteArray): Int {
        var filled = 0
        while (filled < buffer.size) {
            val read = input.read(buffer, filled, buffer.size - filled)
            if (read < 0) break
            filled += read
        }
        return filled
    }

    private fun ByteArray.hexString(): String = joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private fun Char.hexValue(): Int = when (this) {
        in '0'..'9' -> this - '0'
        in 'a'..'f' -> this - 'a' + 10
        else -> this - 'A' + 10
    }
}
