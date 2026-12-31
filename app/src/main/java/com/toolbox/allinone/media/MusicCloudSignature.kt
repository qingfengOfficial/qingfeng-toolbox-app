package com.toolbox.allinone.media

import android.util.Base64
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * R115：云端音源清单的**分离签名**校验。
 *
 * 为什么需要它：R111 的 `sha256` 只保证「清单里写的哈希」与「下载到的脚本」一致——如果清单仓库本身被改，
 * 攻击者把自己的脚本哈希写进清单，这条链就是自证的。签名把信任根从「GitHub 账号」换成本机内置公钥：
 * 清单 → （签名）→ 脚本 sha256 → 脚本，三段都不可伪造。
 *
 * 设计要点：
 * - 算法用 `SHA256withECDSA`（P-256），Android 平台自带，**不新增任何依赖**（不加 BouncyCastle）；
 * - 公钥以 X.509 SubjectPublicKeyInfo 的 base64 内置，轮换时新键排最前、旧键保留一段过渡期；
 * - 签名文件是同目录的 `<清单>.sig`，内容是 64 行换行的 base64，方便人工贴；
 * - 校验口径：对「清单文本的 UTF-8 字节」验签。仓库文件是无 BOM 的 UTF-8，读取后重新编码字节不变，
 *   所以能与 `openssl dgst -sha256 -sign` 生成的签名对齐（见 `deploy/sign_catalog.sh`）。
 * - 策略是 **fail closed**：远端清单一律要求签名通过，否则整条线路作废，宁可回退到代码内置兜底清单。
 */
object MusicCloudSignature {

    /** 签名文件后缀：`music-sources.json` → `music-sources.json.sig`。 */
    const val SIGNATURE_SUFFIX = ".sig"

    /**
     * 内置公钥（X.509 SPKI，base64 单行）。顺序 = 轮换顺序，第一个为当前主键。
     * 指纹可在面板上显示，便于核对「用的是哪把键」。
     */
    val PUBLIC_KEYS: List<String> = listOf(
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAERfRz5B3O9T7vFO8tMiqvRcvqfs9iv0fM546v" +
            "dnRDE1W5yLX4YhAD19Bk2aBcU8EFCz28Fm3gILRm1NOG0kHhAg==",
    )

    enum class Result {
        /** 签名有效。 */
        SIGNED,

        /** 有签名但验不过：清单被改、签名与清单不配对，或用了未内置的私钥。 */
        BAD_SIGNATURE,

        /** 取不到签名文件（404 / 空）：按 fail closed 处理，不采用该线路。 */
        NO_SIGNATURE,

        /** 内置公钥无法解析（只可能是打包错误）。 */
        NO_KEY,
    }

    /** 逐把内置公钥尝试；任一把通过即视为签名有效。 */
    fun verify(text: String, signatureBase64: String?): Result {
        val signature = signatureBase64?.filterNot { it.isWhitespace() }
        if (signature.isNullOrBlank()) return Result.NO_SIGNATURE
        val signatureBytes = runCatching { Base64.decode(signature, Base64.DEFAULT) }.getOrNull()
            ?: return Result.BAD_SIGNATURE
        if (signatureBytes.isEmpty()) return Result.NO_SIGNATURE
        val keys = PUBLIC_KEYS.mapNotNull { runCatching { publicKeyOf(it) }.getOrNull() }
        if (keys.isEmpty()) return Result.NO_KEY
        val payload = text.toByteArray(Charsets.UTF_8)
        for (key in keys) {
            val ok = runCatching {
                Signature.getInstance("SHA256withECDSA").run {
                    initVerify(key)
                    update(payload)
                    verify(signatureBytes)
                }
            }.getOrDefault(false)
            if (ok) return Result.SIGNED
        }
        return Result.BAD_SIGNATURE
    }

    /** 公钥指纹（SHA-256 前 8 位十六进制）：用于面板显示与「哪把键签的」核对。 */
    fun keyFingerprint(keyBase64: String? = PUBLIC_KEYS.firstOrNull()): String {
        val raw = keyBase64?.filterNot { it.isWhitespace() } ?: return "-"
        val digest = runCatching {
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(Base64.decode(raw, Base64.DEFAULT))
        }.getOrNull() ?: return "-"
        return digest.joinToString("") { "%02x".format(it) }.take(8)
    }

    fun label(result: Result): String = when (result) {
        Result.SIGNED -> "签名有效（key " + keyFingerprint() + "）"
        Result.BAD_SIGNATURE -> "签名校验失败（清单可能被改）"
        Result.NO_SIGNATURE -> "清单未签名（按策略不采用）"
        Result.NO_KEY -> "内置公钥无法解析"
    }

    private fun publicKeyOf(base64: String): PublicKey {
        val bytes = Base64.decode(base64.filterNot { it.isWhitespace() }, Base64.DEFAULT)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
    }
}
