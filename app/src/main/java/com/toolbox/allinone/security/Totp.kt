package com.toolbox.allinone.security

import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.util.Locale
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpAccount(
    val id: String = UUID.randomUUID().toString(),
    val issuer: String = "",
    val account: String = "",
    val secret: String = "",
    val algorithm: String = "SHA1",
    val digits: Int = 6,
    val period: Int = 30,
    val createdAt: Long = System.currentTimeMillis(),
)

object Totp {
    private const val BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** RFC 4648 Base32 decode; spaces, hyphens and padding are ignored. */
    fun decodeBase32(input: String): ByteArray {
        val clean = input.uppercase(Locale.ROOT).replace(Regex("[^A-Z2-7]"), "")
        val output = ByteArrayOutputStream()
        var buffer = 0L
        var bits = 0
        for (char in clean) {
            val value = BASE32.indexOf(char)
            if (value < 0) continue
            buffer = (buffer shl 5) or value.toLong()
            bits += 5
            if (bits >= 8) {
                bits -= 8
                output.write(((buffer shr bits) and 0xFF).toInt())
                buffer = if (bits == 0) 0 else buffer and ((1L shl bits) - 1L)
            }
        }
        return output.toByteArray()
    }

    /** Generate a TOTP code for the given wall-clock time (milliseconds). */
    fun generate(
        secret: String,
        timeMillis: Long = System.currentTimeMillis(),
        digits: Int = 6,
        period: Int = 30,
        algorithm: String = "SHA1",
    ): String {
        if (secret.isBlank()) return ""
        val safeDigits = if (digits == 8) 8 else 6
        val safePeriod = if (period == 60) 60 else 30
        val counter = timeMillis / 1000L / safePeriod
        val key = decodeBase32(secret)
        if (key.isEmpty()) return ""
        val macName = when (algorithm.uppercase(Locale.ROOT)) {
            "SHA256" -> "HmacSHA256"
            "SHA512" -> "HmacSHA512"
            else -> "HmacSHA1"
        }
        val mac = Mac.getInstance(macName)
        mac.init(SecretKeySpec(key, macName))
        val hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array())
        val offset = hash.last().toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val divisor = 10.0.pow(safeDigits).toInt()
        return (binary % divisor).toString().padStart(safeDigits, '0')
    }

    fun remainingSeconds(period: Int, timeMillis: Long = System.currentTimeMillis()): Int {
        val safePeriod = if (period == 60) 60 else 30
        val seconds = (timeMillis / 1000L) % safePeriod
        return (safePeriod - seconds).toInt().coerceIn(1, safePeriod)
    }

    /** Parse otpauth://totp/Issuer:Account?secret=...&issuer=...&algorithm=SHA1&digits=6&period=30. */
    fun parseUri(raw: String): TotpAccount? {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("otpauth", true) || !uri.host.equals("totp", true)) return null
        val query = parseQuery(uri.rawQuery)
        val secret = query["secret"]?.trim().orEmpty()
        if (secret.isBlank()) return null
        val label = uri.rawPath.orEmpty().removePrefix("/").let { URLDecoder.decode(it, "UTF-8") }
        val labelIssuer = label.substringBefore(':', "").trim()
        val labelAccount = if (label.contains(':')) label.substringAfter(':').trim() else label.trim()
        val issuer = query["issuer"]?.trim().takeUnless { it.isNullOrBlank() } ?: labelIssuer
        val algorithm = query["algorithm"]?.uppercase(Locale.ROOT)
            ?.takeIf { it in setOf("SHA1", "SHA256", "SHA512") } ?: "SHA1"
        val digits = query["digits"]?.toIntOrNull()?.takeIf { it == 6 || it == 8 } ?: 6
        val period = query["period"]?.toIntOrNull()?.takeIf { it == 30 || it == 60 } ?: 30
        return TotpAccount(
            issuer = issuer.take(80),
            account = labelAccount.take(120),
            secret = secret,
            algorithm = algorithm,
            digits = digits,
            period = period,
        )
    }

    private fun parseQuery(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split('&').mapNotNull { part ->
            val key = part.substringBefore('=', "").trim()
            if (key.isBlank()) null else key to URLDecoder.decode(part.substringAfter('=', ""), "UTF-8")
        }.toMap()
    }
}
