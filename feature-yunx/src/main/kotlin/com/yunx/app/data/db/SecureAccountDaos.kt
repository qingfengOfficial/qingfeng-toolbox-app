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

package com.yunx.app.data.db

import android.util.Log
import com.yunx.app.data.security.CredentialCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * DAO decorators: entities are exposed as plaintext in memory while secret fields are stored as
 * AES-GCM ciphertext protected by Android Keystore. Legacy plaintext and v1 ciphertext are
 * upgraded on read without deleting records; all new upserts are encrypted before Room writes.
 * Keystore failures are isolated to the affected row and never trigger destructive recovery.
 *
 * Cryptographic work runs on Dispatchers.IO to avoid blocking Room callers or the UI thread.
 *
 * 稳定性说明：单条失败只返回 null、**绝不删凭证**（见 [decryptOrNull]）——删数据换不来任何好处，
 * 却可能一次抖动就清空用户账号。
 */
internal object SecureAccountDaos {
    private const val TAG = "YunX"

    fun quark(raw: QuarkAccountDao, cipher: CredentialCipher): QuarkAccountDao = object : QuarkAccountDao {
        override fun observeAccount(): Flow<QuarkAccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptQuark(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: QuarkAccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(cookie = seal(account.cookie, "quark.cookie", cipher))) }
        override suspend fun getAccount(): QuarkAccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptQuark(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<QuarkAccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptQuark(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<QuarkAccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptQuark(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun uc(raw: UCAccountDao, cipher: CredentialCipher): UCAccountDao = object : UCAccountDao {
        override fun observeAccount(): Flow<UCAccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptUc(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: UCAccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(cookie = seal(account.cookie, "uc.cookie", cipher))) }
        override suspend fun getAccount(): UCAccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptUc(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<UCAccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptUc(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<UCAccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptUc(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun baidu(raw: BaiduAccountDao, cipher: CredentialCipher): BaiduAccountDao = object : BaiduAccountDao {
        override fun observeAccount(): Flow<BaiduAccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptBaidu(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: BaiduAccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(cookie = seal(account.cookie, "baidu.cookie", cipher))) }
        override suspend fun getAccount(): BaiduAccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptBaidu(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<BaiduAccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptBaidu(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<BaiduAccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptBaidu(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun c139(raw: C139AccountDao, cipher: CredentialCipher): C139AccountDao = object : C139AccountDao {
        override fun observeAccount(): Flow<C139AccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptC139(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: C139AccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(cookie = seal(account.cookie, "c139.cookie", cipher), authorization = seal(account.authorization, "c139.authorization", cipher))) }
        override suspend fun getAccount(): C139AccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptC139(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<C139AccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptC139(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<C139AccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptC139(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun pan123(raw: Pan123AccountDao, cipher: CredentialCipher): Pan123AccountDao = object : Pan123AccountDao {
        override fun observeAccount(): Flow<Pan123AccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptPan123(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: Pan123AccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(accessToken = seal(account.accessToken, "pan123.accessToken", cipher))) }
        override suspend fun getAccount(): Pan123AccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptPan123(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<Pan123AccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptPan123(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<Pan123AccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { runCatching { decryptPan123(raw, cipher, it) }.getOrNull() }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun pan115(raw: Pan115AccountDao, cipher: CredentialCipher): Pan115AccountDao = object : Pan115AccountDao {
        override fun observeAccount(): Flow<Pan115AccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptPan115(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: Pan115AccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(cookie = seal(account.cookie, "pan115.cookie", cipher))) }
        override suspend fun getAccount(): Pan115AccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptPan115(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<Pan115AccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptPan115(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<Pan115AccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptPan115(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun guangya(raw: GuangYaAccountDao, cipher: CredentialCipher): GuangYaAccountDao = object : GuangYaAccountDao {
        override fun observeAccount(): Flow<GuangYaAccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptGuangYa(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: GuangYaAccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(accessToken = seal(account.accessToken, "guangya.accessToken", cipher), refreshToken = seal(account.refreshToken, "guangya.refreshToken", cipher), deviceId = seal(account.deviceId, "guangya.deviceId", cipher), deviceSign = seal(account.deviceSign, "guangya.deviceSign", cipher))) }
        override suspend fun getAccount(): GuangYaAccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptGuangYa(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<GuangYaAccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptGuangYa(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<GuangYaAccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptGuangYa(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun ilanzou(raw: ILanzouAccountDao, cipher: CredentialCipher): ILanzouAccountDao = object : ILanzouAccountDao {
        override fun observeAccount(): Flow<ILanzouAccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptILanzou(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: ILanzouAccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(appToken = seal(account.appToken, "ilanzou.appToken", cipher), password = seal(account.password, "ilanzou.password", cipher))) }
        override suspend fun getAccount(): ILanzouAccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptILanzou(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<ILanzouAccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptILanzou(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<ILanzouAccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptILanzou(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun lanzou(raw: LanzouAccountDao, cipher: CredentialCipher): LanzouAccountDao = object : LanzouAccountDao {
        override fun observeAccount(): Flow<LanzouAccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptLanzou(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: LanzouAccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(cookie = seal(account.cookie, "lanzou.cookie", cipher))) }
        override suspend fun getAccount(): LanzouAccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptLanzou(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<LanzouAccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptLanzou(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<LanzouAccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptLanzou(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    fun xunlei(raw: XunleiAccountDao, cipher: CredentialCipher): XunleiAccountDao = object : XunleiAccountDao {
        override fun observeAccount(): Flow<XunleiAccountEntity?> = raw.observeAccount().map { value ->
            // 单条失败只让这次 emit 为 null，**不能让 Flow 终止**（见 decryptOrNull）
            value?.let { decryptOrNull { decryptXunlei(raw, cipher, it) } }
        }.catch { emit(null) }
        override suspend fun upsert(account: XunleiAccountEntity) = withContext(Dispatchers.IO) { raw.upsert(account.copy(accessToken = seal(account.accessToken, "xunlei.accessToken", cipher), refreshToken = seal(account.refreshToken, "xunlei.refreshToken", cipher), deviceId = seal(account.deviceId, "xunlei.deviceId", cipher), captchaToken = seal(account.captchaToken, "xunlei.captchaToken", cipher))) }
        override suspend fun getAccount(): XunleiAccountEntity? = decryptOrNull {
            raw.getAccount()?.let { decryptXunlei(raw, cipher, it) }
        }
        override fun observeAccounts(): Flow<List<XunleiAccountEntity>> = raw.observeAccounts().map { list ->
            // 逐条兜住：坏的这一条跳过，同平台其他账号照常显示，也不能让 Flow 终止（见 decryptOrNull）
            list.mapNotNull { decryptOrNull { decryptXunlei(raw, cipher, it) } }
        }.catch { emit(emptyList()) }
        override suspend fun getAccounts(): List<XunleiAccountEntity> = decryptOrNull {
            // ★ 逐行兜住：多账号下某一条读不出来只跳过那一条，不能把同平台其他账号一起丢掉
            raw.getAccounts().mapNotNull { decryptOrNull { decryptXunlei(raw, cipher, it) } }
        } ?: emptyList()
        override suspend fun setPrimary(id: String) = raw.setPrimary(id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clear() = raw.clear()
    }

    // ---------- 明文内存视图 + Keystore 加密落库 ----------

    private fun seal(value: String, purpose: String, cipher: CredentialCipher): String {
        if (value.isBlank()) return value
        if (value.startsWith("yunx:v2:")) return value
        val plaintext = if (cipher.isEncrypted(value)) cipher.decrypt(value, purpose) else value
        return cipher.encrypt(plaintext, purpose)
    }

    private fun unseal(value: String, purpose: String, cipher: CredentialCipher): String =
        if (value.isBlank()) value else cipher.decrypt(value, purpose)

    private fun needsRewrap(value: String): Boolean =
        value.isNotBlank() && !value.startsWith("yunx:v2:")

    private suspend fun decryptQuark(raw: QuarkAccountDao, cipher: CredentialCipher, stored: QuarkAccountEntity): QuarkAccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(cookie = unseal(stored.cookie, "quark.cookie", cipher))
        if (needsRewrap(stored.cookie)) raw.upsert(stored.copy(cookie = seal(plain.cookie, "quark.cookie", cipher)))
        plain
    }

    private suspend fun decryptUc(raw: UCAccountDao, cipher: CredentialCipher, stored: UCAccountEntity): UCAccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(cookie = unseal(stored.cookie, "uc.cookie", cipher))
        if (needsRewrap(stored.cookie)) raw.upsert(stored.copy(cookie = seal(plain.cookie, "uc.cookie", cipher)))
        plain
    }

    private suspend fun decryptBaidu(raw: BaiduAccountDao, cipher: CredentialCipher, stored: BaiduAccountEntity): BaiduAccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(cookie = unseal(stored.cookie, "baidu.cookie", cipher))
        if (needsRewrap(stored.cookie)) raw.upsert(stored.copy(cookie = seal(plain.cookie, "baidu.cookie", cipher)))
        plain
    }

    private suspend fun decryptC139(raw: C139AccountDao, cipher: CredentialCipher, stored: C139AccountEntity): C139AccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(cookie = unseal(stored.cookie, "c139.cookie", cipher), authorization = unseal(stored.authorization, "c139.authorization", cipher))
        if (needsRewrap(stored.cookie) || needsRewrap(stored.authorization)) {
            raw.upsert(stored.copy(cookie = seal(plain.cookie, "c139.cookie", cipher), authorization = seal(plain.authorization, "c139.authorization", cipher)))
        }
        plain
    }

    private suspend fun decryptPan123(raw: Pan123AccountDao, cipher: CredentialCipher, stored: Pan123AccountEntity): Pan123AccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(accessToken = unseal(stored.accessToken, "pan123.accessToken", cipher))
        if (needsRewrap(stored.accessToken)) raw.upsert(stored.copy(accessToken = seal(plain.accessToken, "pan123.accessToken", cipher)))
        plain
    }

    private suspend fun decryptPan115(raw: Pan115AccountDao, cipher: CredentialCipher, stored: Pan115AccountEntity): Pan115AccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(cookie = unseal(stored.cookie, "pan115.cookie", cipher))
        if (needsRewrap(stored.cookie)) raw.upsert(stored.copy(cookie = seal(plain.cookie, "pan115.cookie", cipher)))
        plain
    }

    private suspend fun decryptGuangYa(raw: GuangYaAccountDao, cipher: CredentialCipher, stored: GuangYaAccountEntity): GuangYaAccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(accessToken = unseal(stored.accessToken, "guangya.accessToken", cipher), refreshToken = unseal(stored.refreshToken, "guangya.refreshToken", cipher), deviceId = unseal(stored.deviceId, "guangya.deviceId", cipher), deviceSign = unseal(stored.deviceSign, "guangya.deviceSign", cipher))
        if (listOf(stored.accessToken, stored.refreshToken, stored.deviceId, stored.deviceSign).any(::needsRewrap)) {
            raw.upsert(stored.copy(accessToken = seal(plain.accessToken, "guangya.accessToken", cipher), refreshToken = seal(plain.refreshToken, "guangya.refreshToken", cipher), deviceId = seal(plain.deviceId, "guangya.deviceId", cipher), deviceSign = seal(plain.deviceSign, "guangya.deviceSign", cipher)))
        }
        plain
    }

    private suspend fun decryptILanzou(raw: ILanzouAccountDao, cipher: CredentialCipher, stored: ILanzouAccountEntity): ILanzouAccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(appToken = unseal(stored.appToken, "ilanzou.appToken", cipher), password = unseal(stored.password, "ilanzou.password", cipher))
        if (needsRewrap(stored.appToken) || needsRewrap(stored.password)) raw.upsert(stored.copy(appToken = seal(plain.appToken, "ilanzou.appToken", cipher), password = seal(plain.password, "ilanzou.password", cipher)))
        plain
    }

    private suspend fun decryptLanzou(raw: LanzouAccountDao, cipher: CredentialCipher, stored: LanzouAccountEntity): LanzouAccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(cookie = unseal(stored.cookie, "lanzou.cookie", cipher))
        if (needsRewrap(stored.cookie)) raw.upsert(stored.copy(cookie = seal(plain.cookie, "lanzou.cookie", cipher)))
        plain
    }

    private suspend fun decryptXunlei(raw: XunleiAccountDao, cipher: CredentialCipher, stored: XunleiAccountEntity): XunleiAccountEntity = withContext(Dispatchers.IO) {
        val plain = stored.copy(accessToken = unseal(stored.accessToken, "xunlei.accessToken", cipher), refreshToken = unseal(stored.refreshToken, "xunlei.refreshToken", cipher), deviceId = unseal(stored.deviceId, "xunlei.deviceId", cipher), captchaToken = unseal(stored.captchaToken, "xunlei.captchaToken", cipher))
        if (listOf(stored.accessToken, stored.refreshToken, stored.deviceId, stored.captchaToken).any(::needsRewrap)) {
            raw.upsert(stored.copy(accessToken = seal(plain.accessToken, "xunlei.accessToken", cipher), refreshToken = seal(plain.refreshToken, "xunlei.refreshToken", cipher), deviceId = seal(plain.deviceId, "xunlei.deviceId", cipher), captchaToken = seal(plain.captchaToken, "xunlei.captchaToken", cipher)))
        }
        plain
    }

    /** Video platform cookies share the same field-level encrypted storage policy. */
    fun videoAccount(raw: VideoAccountDao, cipher: CredentialCipher): VideoAccountDao = object : VideoAccountDao {
        override fun observeAccounts(): Flow<List<VideoAccountEntity>> = raw.observeAccounts().map { list ->
            list.mapNotNull { decryptOrNull { decryptVideoAccount(raw, cipher, it) } }
        }.catch { emit(emptyList()) }

        override suspend fun getAccounts(): List<VideoAccountEntity> = decryptOrNull {
            raw.getAccounts().mapNotNull { decryptOrNull { decryptVideoAccount(raw, cipher, it) } }
        } ?: emptyList()

        override fun observeAccountsOf(platform: String): Flow<List<VideoAccountEntity>> =
            raw.observeAccountsOf(platform).map { list ->
                list.mapNotNull { decryptOrNull { decryptVideoAccount(raw, cipher, it) } }
            }.catch { emit(emptyList()) }

        override suspend fun getActive(platform: String): VideoAccountEntity? = decryptOrNull {
            raw.getActive(platform)?.let { decryptVideoAccount(raw, cipher, it) }
        }

        override suspend fun countOf(platform: String): Int = raw.countOf(platform)
        override suspend fun upsert(account: VideoAccountEntity) = withContext(Dispatchers.IO) {
            raw.upsert(account.copy(cookie = seal(account.cookie, "video.cookie", cipher)))
        }
        override suspend fun setPrimary(platform: String, id: String) = raw.setPrimary(platform, id)
        override suspend fun updateRemark(id: String, remark: String) = raw.updateRemark(id, remark)
        override suspend fun deleteById(id: String) = raw.deleteById(id)
        override suspend fun clearPlatform(platform: String) = raw.clearPlatform(platform)
    }

    private suspend fun decryptVideoAccount(raw: VideoAccountDao, cipher: CredentialCipher, stored: VideoAccountEntity): VideoAccountEntity = withContext(Dispatchers.IO) {
        if (stored.cookie.isBlank()) return@withContext stored
        val plain = stored.copy(cookie = unseal(stored.cookie, "video.cookie", cipher))
        if (needsRewrap(stored.cookie)) raw.upsert(stored.copy(cookie = seal(plain.cookie, "video.cookie", cipher)))
        plain
    }

    // ---------- 异常兜底 ----------

    /**
     * 单条凭证读取；失败只返回 null 并记日志，**绝不抛给调用方**。
     *
     * ★ 为什么不删任何凭证（2026-10「划掉后台后账号全丢」事故的收尾修复）：老实现在密钥永久失效时
     *   清库、在其他解密异常时静默清库，于是 Keystore 的一次抖动就能把用户的全部账号不可逆地清掉。
     *   解密失败一律只返回 null —— 界面表现就是「未登录」，用户重新登录即可，而 `upsert` 会
     *   **覆盖同一个主键**（见 `resolveAccountSlot`），残留行既不会堆积、也不会挡住下一次登录。
     * ★ 为什么不把异常交给 Flow 的 `catch` 去兜：`Flow.catch` 会**终止**这条流，长驻订阅
     *   （MainScreen 的 stateIn）之后再也收不到值 —— 一次抖动就会让界面**整个会话**停在未登录/空列表。
     *   所以单条读取失败必须在这里就地消化成 null，让这条流继续活着。
     */
    private suspend fun <T> decryptOrNull(block: suspend () -> T?): T? =
        try {
            block()
        } catch (error: kotlinx.coroutines.CancellationException) {
            // 协程取消不是「解密失败」：原样抛出，否则会把取消吞掉
            throw error
        } catch (error: Throwable) {
            Log.w(TAG, "凭证读取失败（本次按未登录处理，数据原样保留）：${error.message}")
            null
        }
}
