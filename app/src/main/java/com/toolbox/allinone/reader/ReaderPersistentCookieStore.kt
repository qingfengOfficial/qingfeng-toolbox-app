package com.toolbox.allinone.reader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.CookieStore
import java.net.HttpCookie
import java.net.URI
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64

/** Source-scoped CookieStore. Cookies are persisted per book source and never shared with music. */
class ReaderPersistentCookieStore(context: Context, private val sourceId: String) : CookieStore {
    private val prefs = context.applicationContext.getSharedPreferences("reader_source_cookies_v1", Context.MODE_PRIVATE)
    private val storageKey = "source_${sha256(sourceId)}"
    private val lock = Any()
    private val entries = mutableListOf<Entry>()
    private data class Entry(val uri: URI, val cookie: HttpCookie, val expiresAt: Long?, val hostOnly: Boolean)

    init { restore() }

    val cookieManager: CookieManager = CookieManager(this, CookiePolicy.ACCEPT_ORIGINAL_SERVER)

    /** Parse every response hop explicitly so Expires-only cookies are not discarded by HttpCookie. */
    fun receiveResponse(uri: URI?, headers: Map<String?, List<String>?>) {
        if (uri == null) return
        val values = headers.entries
            .filter { it.key.equals("Set-Cookie", true) || it.key.equals("Set-Cookie2", true) }
            .flatMap { it.value.orEmpty() }
        values.forEach { header ->
            val parsed = runCatching { HttpCookie.parse(header) }.getOrDefault(emptyList())
            parsed.forEach { cookie ->
                if (!ReaderCookieExpiry.hasMaxAge(header)) {
                    ReaderCookieExpiry.maxAgeFromExpires(header)?.let { cookie.maxAge = it }
                }
                add(uri, cookie)
            }
        }
    }

    override fun add(uri: URI?, cookie: HttpCookie?) {
        if (uri == null || cookie == null || cookie.name.isBlank()) return
        synchronized(lock) {
            pruneLocked()
            val normalized = cookie.clone() as HttpCookie
            val hostOnly = normalized.domain.isNullOrBlank()
            if (hostOnly) normalized.domain = uri.host
            val domain = normalized.domain?.trimStart('.')?.lowercase().orEmpty()
            val requestHost = uri.host.lowercase()
            if (domain.isBlank() || !(requestHost == domain || requestHost.endsWith(".$domain"))) return
            entries.removeAll { sameCookie(it.cookie, normalized) }
            if (!normalized.hasExpired()) {
                val expiresAt = normalized.maxAge.takeIf { it >= 0 }?.let { System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(it) }
                entries += Entry(uri, normalized, expiresAt, hostOnly)
            }
            persistLocked()
        }
    }

    override fun get(uri: URI?): MutableList<HttpCookie> {
        if (uri == null) return mutableListOf()
        synchronized(lock) {
            pruneLocked()
            val host = uri.host?.lowercase().orEmpty()
            val path = uri.path?.ifBlank { "/" } ?: "/"
            return entries.filter { entry ->
                val cookie = entry.cookie
                val domain = cookie.domain?.trimStart('.')?.lowercase().orEmpty()
                val pathMatch = cookie.path.isNullOrBlank() || path == cookie.path ||
                    (path.startsWith(cookie.path!!) && (cookie.path!!.endsWith("/") || path.getOrNull(cookie.path!!.length) == '/'))
                val secureMatch = !cookie.secure || uri.scheme.equals("https", true)
                val domainMatch = domain.isNotBlank() && if (entry.hostOnly) host == domain else (host == domain || host.endsWith(".$domain"))
                domainMatch && pathMatch && secureMatch && !cookie.hasExpired()
            }.map { it.cookie.clone() as HttpCookie }.toMutableList()
        }
    }

    override fun getCookies(): MutableList<HttpCookie> = synchronized(lock) {
        pruneLocked(); entries.map { it.cookie.clone() as HttpCookie }.toMutableList()
    }

    override fun getURIs(): MutableList<URI> = synchronized(lock) {
        pruneLocked(); entries.map { it.uri }.distinct().toMutableList()
    }

    override fun remove(uri: URI?, cookie: HttpCookie?): Boolean {
        if (cookie == null) return false
        synchronized(lock) {
            val removed = entries.removeAll { sameCookie(it.cookie, cookie) }
            if (removed) persistLocked()
            return removed
        }
    }

    override fun removeAll(): Boolean = synchronized(lock) {
        val changed = entries.isNotEmpty()
        entries.clear(); prefs.edit().remove(storageKey).apply(); changed
    }

    fun cookieCount(): Int = getCookies().size

    /** Non-reversible change token; cookie values are never exposed to logs or UI. */
    fun sessionFingerprint(): String {
        val material = getCookies().map { "${it.name}|${it.domain}|${it.path}|${it.value}" }.sorted().joinToString("\n")
        return java.security.MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun hasPersistentSession(): Boolean = getCookies().any { it.maxAge >= 0L }

    private fun restore() = synchronized(lock) {
        val encoded = prefs.getString(storageKey, null)
        val raw = encoded?.let { stored ->
            runCatching { String(decryptCookieJar(Base64.decode(stored, Base64.NO_WRAP)), Charsets.UTF_8) }.getOrNull()
                ?: stored.takeIf { it.trimStart().startsWith("[") } // migrate legacy plaintext jars if present
        } ?: "[]"
        runCatching {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val uri = runCatching { URI(item.optString("uri")) }.getOrNull() ?: continue
                val cookie = HttpCookie(item.optString("name"), item.optString("value"))
                cookie.domain = item.optString("domain").takeIf(String::isNotBlank)
                cookie.path = item.optString("path", "/").ifBlank { "/" }
                val expiresAt = item.optLong("expiresAt", 0L).takeIf { it > 0L }
                cookie.maxAge = if (expiresAt != null) ((expiresAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L) else item.optLong("maxAge", -1L)
                cookie.secure = item.optBoolean("secure")
                cookie.isHttpOnly = item.optBoolean("httpOnly")
                cookie.version = item.optInt("version", 0)
                val hostOnly = item.optBoolean("hostOnly", false)
                if (!cookie.hasExpired() && (expiresAt == null || expiresAt > System.currentTimeMillis())) entries += Entry(uri, cookie, expiresAt, hostOnly)
            }
        }
        pruneLocked(); persistLocked()
    }

    private fun pruneLocked() {
        val now = System.currentTimeMillis()
        if (entries.removeAll { it.cookie.hasExpired() || (it.expiresAt != null && it.expiresAt <= now) }) persistLocked()
    }

    private fun persistLocked() {
        val json = JSONArray()
        entries.takeLast(MAX_COOKIES).forEach { entry ->
            val c = entry.cookie
            json.put(JSONObject()
                .put("uri", entry.uri.toString()).put("name", c.name).put("value", c.value)
                .put("domain", c.domain ?: "").put("path", c.path ?: "/").put("maxAge", c.maxAge)
                .put("secure", c.secure).put("httpOnly", c.isHttpOnly).put("version", c.version)
                .put("expiresAt", entry.expiresAt ?: JSONObject.NULL)
                .put("hostOnly", entry.hostOnly))
        }
        val encrypted = runCatching { encryptCookieJar(json.toString().toByteArray(Charsets.UTF_8)) }.getOrNull() ?: return
        prefs.edit().putString(storageKey, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    private fun encryptCookieJar(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, cookieKey())
        cipher.updateAAD(sourceId.toByteArray(Charsets.UTF_8))
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun decryptCookieJar(payload: ByteArray): ByteArray {
        require(payload.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, cookieKey(), GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        cipher.updateAAD(sourceId.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(payload.copyOfRange(12, payload.size))
    }

    private fun cookieKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(COOKIE_KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(COOKIE_KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun sameCookie(a: HttpCookie, b: HttpCookie): Boolean =
        a.name.equals(b.name, true) && a.domain.equals(b.domain, true) && (a.path ?: "/") == (b.path ?: "/")

    private fun sha256(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }

    companion object {
        private const val MAX_COOKIES = 300
        private const val COOKIE_KEY_ALIAS = "qf-reader-cookie-aes-gcm-v1"
    }
}

/** Optional, opt-in encrypted local storage for source login fields; never stores plain passwords. */
class ReaderSourceCredentialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("reader_source_credentials_v1", Context.MODE_PRIVATE)

    @Synchronized fun save(sourceId: String, values: Map<String, String>) {
        val payload = JSONObject().apply { values.entries.take(64).forEach { (k, v) -> if (k.isNotBlank()) put(k.take(80), v.take(2048)) } }.toString()
        val encrypted = encrypt(payload.toByteArray(Charsets.UTF_8), sourceId) ?: return
        prefs.edit().putString("cred_${digest(sourceId)}", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    @Synchronized fun load(sourceId: String): Map<String, String> {
        val encoded = prefs.getString("cred_${digest(sourceId)}", null) ?: return emptyMap()
        val bytes = runCatching { Base64.decode(encoded, Base64.NO_WRAP) }.getOrNull() ?: return emptyMap()
        val plain = decrypt(bytes, sourceId) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(String(plain, Charsets.UTF_8)); buildMap {
                json.keys().forEach { key -> put(key, json.optString(key).take(2048)) }
            }
        }.getOrDefault(emptyMap())
    }

    @Synchronized fun remove(sourceId: String) { prefs.edit().remove("cred_${digest(sourceId)}").apply() }

    private fun encrypt(plain: ByteArray, sourceId: String): ByteArray? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getKey())
        cipher.updateAAD(sourceId.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plain)
        cipher.iv + encrypted
    }.getOrNull()

    private fun decrypt(payload: ByteArray, sourceId: String): ByteArray? = runCatching {
        require(payload.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        cipher.updateAAD(sourceId.toByteArray(Charsets.UTF_8))
        cipher.doFinal(payload.copyOfRange(12, payload.size))
    }.getOrNull()

    private fun getKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun digest(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }

    companion object { private const val KEY_ALIAS = "qf-reader-login-aes-gcm-v1" }
}
