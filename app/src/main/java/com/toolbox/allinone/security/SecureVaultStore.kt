package com.toolbox.allinone.security

import android.content.Context
import com.toolbox.allinone.lifetools.LocalSecretBox
import org.json.JSONObject

/** Local-only secret storage. Values are AES/GCM encrypted with AndroidKeyStore. */
object SecureVaultStore {
    private val mutationLock = Any()
    private const val PREFS = "qf_secret_vault"
    private const val VALUES = "values"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun put(context: Context, key: String, value: String) = synchronized(mutationLock) {
        require(key.isNotBlank()) { "保险库键名不能为空" }
        val p = prefs(context)
        val raw = p.getString(VALUES, "{}")
        val obj = runCatching { JSONObject(raw) }.getOrElse {
            // Do not overwrite a corrupt vault silently: surface it rather than discarding
            // unrelated encrypted credentials during a read-modify-write operation.
            throw IllegalStateException("本地加密保险库数据异常，拒绝覆盖已有数据", it)
        }
        obj.put(key, LocalSecretBox.encrypt(value))
        p.edit().putString(VALUES, obj.toString()).apply()
    }

    fun get(context: Context, key: String): String? = synchronized(mutationLock) {
        val p = prefs(context)
        val cipher = runCatching { JSONObject(p.getString(VALUES, "{}")) .optString(key, "") }.getOrDefault("")
        if (cipher.isBlank()) return@synchronized null
        runCatching { LocalSecretBox.decrypt(cipher) }
            .onFailure {
                // Decryption errors are logged; credentials are never silently rewritten or discarded.
                com.toolbox.allinone.core.AppLogger.e(context, "SecureVault", "解密失败 key=$key", it)
            }
            .getOrNull()
    }

    fun remove(context: Context, key: String) = synchronized(mutationLock) {
        val p = prefs(context)
        val raw = p.getString(VALUES, "{}")
        val obj = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalStateException("本地加密保险库数据异常，拒绝覆盖已有数据", it)
        }
        obj.remove(key)
        p.edit().putString(VALUES, obj.toString()).apply()
    }

    fun keys(context: Context): Set<String> = synchronized(mutationLock) {
        val p = prefs(context)
        runCatching {
            val obj = JSONObject(p.getString(VALUES, "{}"))
            obj.keys().asSequence().toSet()
        }.getOrDefault(emptySet())
    }

    fun migratePlaintext(context: Context, legacyKey: String, secureKey: String = legacyKey): Boolean {
        val prefs = context.applicationContext.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        val existing = get(context, secureKey)
        if (!existing.isNullOrBlank()) return true
        val plain = prefs.getString(legacyKey, "")?.trim().orEmpty()
        if (plain.isBlank()) return false
        put(context, secureKey, plain)
        prefs.edit().remove(legacyKey).apply()
        return true
    }
}
