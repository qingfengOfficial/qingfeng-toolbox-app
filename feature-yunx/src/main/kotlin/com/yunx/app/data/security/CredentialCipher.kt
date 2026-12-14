/*
 * YunX (云析) - A network drive share-link parser and high-speed downloader for Android.
 * Copyright (C) 2026 CYQawa
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.yunx.app.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.yunx.app.R
import com.yunx.app.util.AppStrings
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Field-level credential protection for account tokens, cookies and persisted request headers. */
internal interface CredentialCipher {
    fun encrypt(plaintext: String, purpose: String): String
    fun decrypt(stored: String, purpose: String): String
    fun isEncrypted(stored: String): Boolean
}

/**
 * Android Keystore AES-256-GCM implementation.
 *
 * v2 keys are generated once and never silently deleted/replaced. Existing v1 records remain
 * readable with their historical key (read-only); successful reads are rewrapped as v2 by DAO
 * decorators. If Android invalidates a key, the original ciphertext is retained and the account
 * is reported as unavailable rather than clearing or overwriting user data.
 */
internal class AndroidKeystoreCredentialCipher : CredentialCipher {

    override fun encrypt(plaintext: String, purpose: String): String {
        if (plaintext.isEmpty()) return plaintext
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, currentKey())
        cipher.updateAAD(purpose.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return "$V2_PREFIX:${Base64.encodeToString(cipher.iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
    }

    override fun isEncrypted(stored: String): Boolean =
        stored.startsWith("$V1_PREFIX:") || stored.startsWith("$V2_PREFIX:")

    override fun decrypt(stored: String, purpose: String): String {
        if (!isEncrypted(stored)) return stored
        val parts = stored.split(':', limit = 4)
        require(parts.size == 4 && parts[0] == "yunx" && (parts[1] == "v1" || parts[1] == "v2")) {
            "Unsupported encrypted credential format"
        }
        val iv = Base64.decode(parts[2], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[3], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val key = if (parts[1] == "v1") legacyKeyReadOnly() else currentKey()
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(purpose.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
    }

    @Synchronized
    private fun currentKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(V2_KEY_ALIAS, null) as? SecretKey)?.let { return it }
        // Do not delete/recreate on errors. Only the explicit "alias absent" path generates a key.
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                V2_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    /** Historical key is deliberately read-only; never regenerate it if missing. */
    private fun legacyKeyReadOnly(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        return keyStore.getKey(V1_KEY_ALIAS, null) as? SecretKey
            ?: throw IllegalStateException(AppStrings.get(R.string.em_credential_legacy_key_missing))
    }

    companion object {
        private const val KEYSTORE = "AndroidKeyStore"
        private const val V1_KEY_ALIAS = "yunx.account.credentials.v1"
        private const val V2_KEY_ALIAS = "qf.yunx.credentials.aesgcm.v2"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val V1_PREFIX = "yunx:v1"
        private const val V2_PREFIX = "yunx:v2"

        /** One process-wide instance shared by Room, download headers and preferences. */
        val shared: CredentialCipher by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            AndroidKeystoreCredentialCipher()
        }
    }
}
