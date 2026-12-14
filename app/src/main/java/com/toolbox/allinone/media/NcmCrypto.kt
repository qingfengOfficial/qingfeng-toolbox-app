package com.toolbox.allinone.media

import java.math.BigInteger
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 网易云音乐 API 加密原语（weapi + linuxapi），纯 JDK 实现，零依赖。
 *
 * 算法与 NeteaseCloudMusicApi 同款：
 * - weapi   : AES-128-CBC(密钥 0CoJUm6Qyw8W8jud, IV=全0) 加密明文 → 随机16字节secKey AES-CBC 加密 → RSA 公钥加密 secKey
 * - linuxapi: 包裹 {method,url,params} 整体 AES-128-ECB(密钥 e82ckenh8dichen8, 零填充) → base64 进 eparams
 *
 * 注：沙箱出口 IP 会被网易云风控（weapi 空 body / linuxapi code:400），
 * 手机端真实网络（家庭/移动宽带）无此问题，直连可用。
 */
object NcmCrypto {

    // weapi 固定 AES 密钥（网易云前端常量）
    private val WEApiAesKey = "0CoJUm6Qyw8W8jud".toByteArray(Charsets.UTF_8)
    private val WEApiIv = ByteArray(16) // 全 0

    // linuxapi 固定 AES 密钥（Linux 客户端常量）
    private val LinuxApiKey = "e82ckenh8dichen8".toByteArray(Charsets.UTF_8)

    // weapi RSA 公钥（网易云前端常量，1024 位）
    private val WEApiModulus = BigInteger(
        "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b7251" +
            "52b3ab17a876aea8a5aa76d2e417629ec4ee341f56135fccf695280104e0312e" +
            "cbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b424d" +
            "813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7",
        16
    )
    private const val WEApiPublicExponent = 65537

    private val random = java.security.SecureRandom()

    private fun aesCbcEncrypt(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    private fun aesEcbEncryptZeroPad(data: ByteArray, key: ByteArray): ByteArray {
        val padded = data.copyOf(((data.size + 15) / 16) * 16) // 零填充（NeteaseCloudMusicApi Buffer.alloc 行为）
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        return cipher.doFinal(padded)
    }

    private fun rsaEncrypt(data: ByteArray): String {
        // 手动 PKCS#1 v1.5 型填充：0x00 0x02 || PS(非零随机) || 0x00 || data，与 JSEncrypt 一致
        val modBits = WEApiModulus.bitLength() // 1024
        val k = (modBits + 7) / 8 // 128 字节
        require(data.size <= k - 11) { "secKey too long for RSA" }
        val padLen = k - 3 - data.size
        val ps = ByteArray(padLen)
        for (i in ps.indices) {
            var v: Int
            do { v = random.nextInt(256) } while (v == 0)
            ps[i] = v.toByte()
        }
        val block = ByteArray(k).also {
            it[0] = 0x00; it[1] = 0x02
            ps.copyInto(it, 2)
            it[2 + padLen] = 0x00
            data.copyInto(it, 3 + padLen)
        }
        val m = BigInteger(1, block)
        val c = m.modPow(BigInteger.valueOf(WEApiPublicExponent.toLong()), WEApiModulus)
        var out = c.toByteArray()
        // BigInteger.toByteArray 可能带符号位前缀（129 字节，out[0]==0），去掉
        if (out.size > k) {
            if (out.size == k + 1 && out[0] == 0.toByte()) out = out.copyOfRange(1, out.size)
            else error("RSA output too large")
        }
        // 保证输出正好 128 字节（前面补 0）
        return if (out.size == k) out.toHex()
        else ByteArray(k - out.size) { 0 }.toHex() + out.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    /** weapi 表单参数（params + encSecKey） */
    fun weapiParams(payload: Map<String, Any?>): Map<String, String> {
        val text = buildJson(payload).toByteArray(Charsets.UTF_8)
        val first = aesCbcEncrypt(text, WEApiAesKey, WEApiIv)
        val secKey = ByteArray(16).also { random.nextBytes(it) }
        val params = aesCbcEncrypt(first, secKey, WEApiIv)
        return mapOf(
            "params" to Base64.getEncoder().encodeToString(params),
            "encSecKey" to rsaEncrypt(secKey),
        )
    }

    /** linuxapi 表单参数（eparams） */
    fun linuxapiParams(method: String, url: String, params: Map<String, Any?>): Map<String, String> {
        val payload = mapOf("method" to method, "url" to url, "params" to params)
        val text = buildJson(payload).toByteArray(Charsets.UTF_8)
        val enc = aesEcbEncryptZeroPad(text, LinuxApiKey)
        return mapOf("eparams" to Base64.getEncoder().encodeToString(enc))
    }

    /** 极简 JSON 序列化（零依赖，够用即可：数字/字符串/布尔/null/数组/对象） */
    private fun buildJson(value: Any?): String = when (value) {
        null -> "null"
        is String -> "\"" + value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t") + "\""
        is Boolean -> value.toString()
        is Int, is Long -> value.toString()
        is Double -> value.toString()
        is Float -> value.toString()
        is Array<*> -> value.joinToString(prefix = "[", postfix = "]") { buildJson(it) }
        is List<*> -> value.joinToString(prefix = "[", postfix = "]") { buildJson(it) }
        is Map<*, *> -> value.entries.joinToString(prefix = "{", postfix = "}") { (k, v) ->
            buildJson(k.toString()) + ":" + buildJson(v)
        }
        else -> "\"" + value.toString().replace("\"", "\\\"") + "\""
    }

    /** MD5 十六进制（LX 脚本 utils.crypto.md5 用，UTF-8 编码）。 */
    fun md5Hex(input: String): String {
        val md = java.security.MessageDigest.getInstance("MD5")
        val digest = md.digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }
}
