package com.toolbox.allinone.filetools.cloud

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Native client for the Yunshu E32 API. This is intentionally separate from LAN Share:
 * LAN Share remains peer-to-peer, while this repository stores files in the signed-in user's
 * personal cloud-drive space. The server's HTTPS certificate is always validated by OkHttp.
 */
class CloudDriveRepository(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("qf_cloud_drive", Context.MODE_PRIVATE)
    private val securePrefs = app.getSharedPreferences("qf_cloud_drive_secure", Context.MODE_PRIVATE)
    private val cookieJar = EncryptedYunshuCookieJar(securePrefs)
    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    data class Entry(
        val id: String,
        val name: String,
        val kind: String,
        val parent: String,
        val size: Long,
        val mime: String,
        val modified: String,
        val hasContent: Boolean,
        val etag: String,
        val trashed: Boolean,
    ) {
        val isFolder: Boolean get() = kind == "folder"
    }

    data class Space(
        val user: String,
        val role: String,
        val usedBytes: Long,
        val quotaBytes: Long,
        val maxFileBytes: Long,
    ) {
        val usedRatio: Float get() = if (quotaBytes <= 0L) 0f else (usedBytes.toDouble() / quotaBytes).toFloat().coerceIn(0f, 1f)
    }

    data class Session(val authenticated: Boolean, val user: String, val role: String)

    fun savedBaseUrl(): String = prefs.getString("base_url", "").orEmpty()

    fun saveBaseUrl(value: String) {
        val normalized = validateBaseUrl(value)
        prefs.edit().putString("base_url", normalized).apply()
    }

    suspend fun login(baseUrl: String, email: String, password: String): Session = withContext(Dispatchers.IO) {
        val normalized = validateBaseUrl(baseUrl)
        prefs.edit().putString("base_url", normalized).apply()
        val body = JSONObject().put("email", email.trim()).put("password", password)
        jsonRequest("POST", "/auth/login", body, authenticated = false)
        val session = sessionInternal()
        if (!session.authenticated) throw IOException("登录响应成功，但服务端没有建立有效会话")
        session
    }

    suspend fun session(): Session = withContext(Dispatchers.IO) { sessionInternal() }

    private fun sessionInternal(): Session {
        val obj = jsonRequestBlocking("GET", "/auth/session", null, authenticated = false)
        return Session(
            authenticated = obj.optBoolean("authenticated", false),
            user = obj.optString("user"),
            role = obj.optString("role"),
        )
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        runCatching { jsonRequestBlocking("POST", "/auth/logout", JSONObject(), authenticated = true) }
        cookieJar.clear()
        Unit
    }

    suspend fun space(): Space = withContext(Dispatchers.IO) {
        val obj = jsonRequestBlocking("GET", "/me", null, authenticated = true)
        Space(
            user = obj.optString("user"),
            role = obj.optString("role"),
            usedBytes = obj.optLong("used"),
            quotaBytes = obj.optLong("quota"),
            maxFileBytes = obj.optLong("maxFile"),
        )
    }

    suspend fun listFiles(): List<Entry> = withContext(Dispatchers.IO) {
        val arr = JSONArray(rawRequestBlocking("GET", "/files", null, authenticated = true))
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                if (item.optBoolean("trashed", false)) continue
                add(item.toEntry())
            }
        }
    }

    suspend fun createFolder(name: String, parent: String): Entry = withContext(Dispatchers.IO) {
        val cleanName = safeRemoteName(name)
        require(cleanName.isNotBlank()) { "文件夹名称不能为空" }
        val now = java.time.Instant.now().toString()
        val id = newFileId()
        val payload = JSONObject()
            .put("id", id)
            .put("name", cleanName)
            .put("kind", "folder")
            .put("parent", parent.ifBlank { "root" })
            .put("size", 0)
            .put("created", now)
            .put("modified", now)
        jsonRequestBlocking("POST", "/files", payload, authenticated = true).toEntry()
    }

    suspend fun rename(entry: Entry, newName: String): Entry = withContext(Dispatchers.IO) {
        val cleanName = safeRemoteName(newName)
        require(cleanName.isNotBlank()) { "名称不能为空" }
        val payload = JSONObject().put("name", cleanName)
        val headers = if (entry.etag.isNotBlank()) mapOf("If-Match" to entry.etag) else emptyMap()
        jsonRequestBlocking("PATCH", "/files/${entry.id}", payload, authenticated = true, extraHeaders = headers).toEntry()
    }

    suspend fun move(entry: Entry, parent: String): Entry = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("parent", parent)
        val headers = if (entry.etag.isNotBlank()) mapOf("If-Match" to entry.etag) else emptyMap()
        jsonRequestBlocking("PATCH", "/files/${entry.id}", payload, authenticated = true, extraHeaders = headers).toEntry()
    }

    suspend fun delete(entry: Entry) = withContext(Dispatchers.IO) {
        // E32 DELETE is permanent and recursively removes folder contents. The screen must ask
        // for explicit confirmation before invoking this method.
        rawRequestBlocking("DELETE", "/files/${entry.id}", null, authenticated = true)
        Unit
    }

    suspend fun uploadUri(
        uri: Uri,
        parent: String,
        onProgress: (sentBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): Entry = withContext(Dispatchers.IO) {
        val resolver = app.contentResolver
        val displayName = queryDisplayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "upload.bin"
        val mime = resolver.getType(uri)?.take(128) ?: "application/octet-stream"
        val size = querySize(uri) ?: throw IOException("无法读取文件大小；请从系统文件选择器重新选择该文件")
        if (size < 0L) throw IOException("文件大小无效")
        val name = safeRemoteName(displayName).ifBlank { "upload.bin" }
        val fingerprint = hashUri(uri)
        val pendingDigest = MessageDigest.getInstance("SHA-256").digest((uri.toString() + "|" + size + "|" + fingerprint + "|" + parent).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val pendingKey = "pending_$pendingDigest"
        var itemId = prefs.getString(pendingKey, null)
        if (!itemId.isNullOrBlank()) {
            // A local retry marker can outlive a remote deletion or an account switch.
            // Reuse it only while that target still exists in the currently signed-in space.
            val stillExists = listFiles().any { it.id == itemId }
            if (!stillExists) {
                prefs.edit().remove(pendingKey).apply()
                itemId = null
            }
        }
        if (itemId.isNullOrBlank()) {
            val newId = newFileId()
            val now = java.time.Instant.now().toString()
            val create = JSONObject()
                .put("id", newId)
                .put("name", name)
                .put("kind", "file")
                .put("parent", parent.ifBlank { "root" })
                .put("size", size)
                .put("mime", mime)
                .put("created", now)
                .put("modified", now)
            jsonRequestBlocking("POST", "/files", create, authenticated = true)
            itemId = newId
            prefs.edit().putString(pendingKey, itemId).apply()
        }

        // Same-content shortcut is scoped by E32 to the signed-in account's personal space.
        val dedupe = jsonRequestBlocking(
            "POST", "/uploads/check",
            JSONObject().put("sha256", fingerprint).put("targetId", itemId),
            authenticated = true,
        )
        if (dedupe.optBoolean("deduped", false)) {
            prefs.edit().remove(pendingKey).apply()
            val result = listFiles().firstOrNull { it.id == itemId }
                ?: throw IOException("秒传成功，但云端文件列表暂未返回该文件")
            onProgress(size, size)
            return@withContext result
        }

        val chunkSize = 8 * 1024 * 1024
        val partCount = maxOf(1, ((size + chunkSize - 1) / chunkSize).toInt())
        val uploadSession = jsonRequestBlocking(
            "POST", "/files/$itemId/uploads",
            JSONObject().put("size", size).put("parts", partCount).put("mime", mime).put("fingerprint", fingerprint),
            authenticated = true,
        )
        val uploadId = uploadSession.optString("uploadId").ifBlank { itemId!! }
        val received = uploadSession.optJSONArray("received") ?: JSONArray()
        val completedParts = HashSet<Int>()
        for (i in 0 until received.length()) completedParts += received.optInt(i, -1)
        var sent = completedParts.sumOf { index ->
            if (index in 0 until partCount) minOf(chunkSize.toLong(), (size - index.toLong() * chunkSize).coerceAtLeast(0L)) else 0L
        }
        onProgress(sent.coerceAtMost(size), size)

        resolver.openInputStream(uri)?.use { input ->
            for (part in 0 until partCount) {
                val partLength = minOf(chunkSize.toLong(), (size - part.toLong() * chunkSize).coerceAtLeast(0L)).toInt()
                val bytes = readChunk(input, partLength)
                if (part !in completedParts) {
                    val request = Request.Builder()
                        .url(apiUrl("/uploads/$uploadId/parts/$part"))
                        .header("Origin", originHeader())
                        .header("Content-Type", "application/octet-stream")
                        .put(bytes.toRequestBody("application/octet-stream".toMediaType()))
                        .build()
                    executeChecked(request)
                    sent += bytes.size
                    onProgress(sent.coerceAtMost(size), size)
                }
            }
        } ?: throw IOException("无法读取所选文件")

        jsonRequestBlocking("POST", "/uploads/$uploadId/complete", JSONObject(), authenticated = true)
        prefs.edit().remove(pendingKey).apply()
        listFiles().firstOrNull { it.id == itemId }
            ?: throw IOException("上传完成，但未能刷新云端文件列表")
    }

    /**
     * Creates/reuses an E30 persistent download job, fetches missing byte ranges, fsyncs each
     * range locally, and only then acknowledges it to the server. The staged file survives app
     * process restarts; the server keeps download jobs for its configured retention window.
     */
    suspend fun downloadToDownloads(
        entry: Entry,
        onProgress: (receivedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): Uri = withContext(Dispatchers.IO) {
        if (!entry.isFolder && !entry.hasContent) throw IOException("该文件尚未完成上传，无法下载")
        val pendingKey = "download_job_${entry.id}"
        var jobId = prefs.getString(pendingKey, null)
        var job = if (!jobId.isNullOrBlank()) {
            runCatching { jsonRequestBlocking("GET", "/downloads/$jobId", null, authenticated = true) }.getOrNull()
        } else null
        if (job == null) {
            job = jsonRequestBlocking(
                "POST", "/downloads",
                JSONObject().put("ids", JSONArray().put(entry.id)).put("name", entry.name),
                authenticated = true,
            )
            jobId = job.optString("id")
            if (jobId.isNullOrBlank()) throw IOException("云端没有返回下载任务编号")
            prefs.edit().putString(pendingKey, jobId).apply()
        }
        val id = jobId!!
        var status = job.optString("status")
        var pollCount = 0
        while (status == "queued" || status == "preparing") {
            if (pollCount++ >= 120) throw IOException("云端文件仍在准备，请稍后重试；下载任务已保留")
            delay(500)
            job = jsonRequestBlocking("GET", "/downloads/$id", null, authenticated = true)
            status = job.optString("status")
            if (status == "failed") throw IOException(job.optString("error").ifBlank { "云端准备下载失败" })
        }
        if (status == "paused") {
            job = jsonRequestBlocking("PATCH", "/downloads/$id", JSONObject().put("action", "resume"), authenticated = true)
        }
        var total = (job ?: JSONObject()).optLong("totalBytes").coerceAtLeast(0L)
        val stageDir = File(app.filesDir, "yunshu_downloads").apply { mkdirs() }
        var staged = File(stageDir, "$id.part")
        // A server job can outlive a local app-data cleanup. Never trust acknowledged server
        // ranges when the corresponding local staging file is missing.
        if (!staged.exists()) {
            runCatching { jsonRequestBlocking("DELETE", "/downloads/$id", null, authenticated = true) }
            job = jsonRequestBlocking(
                "POST", "/downloads",
                JSONObject().put("ids", JSONArray().put(entry.id)).put("name", entry.name),
                authenticated = true,
            )
            val replacementId = job.optString("id").ifBlank { throw IOException("无法重建下载任务") }
            prefs.edit().putString(pendingKey, replacementId).apply()
            jobId = replacementId
            staged = File(stageDir, "$replacementId.part")
            status = job.optString("status")
            pollCount = 0
            while (status == "queued" || status == "preparing") {
                if (pollCount++ >= 120) throw IOException("云端文件仍在准备，请稍后重试；下载任务已保留")
                delay(500)
                job = jsonRequestBlocking("GET", "/downloads/$replacementId", null, authenticated = true)
                status = job.optString("status")
                if (status == "failed") throw IOException(job.optString("error").ifBlank { "云端准备下载失败" })
            }
            if (status == "paused") job = jsonRequestBlocking("PATCH", "/downloads/$replacementId", JSONObject().put("action", "resume"), authenticated = true)
            total = (job ?: JSONObject()).optLong("totalBytes").coerceAtLeast(0L)
        }
        val finalJobId = jobId!!
        RandomAccessFile(staged, "rw").use { file ->
            file.setLength(total)
            var latest = jsonRequestBlocking("GET", "/downloads/$finalJobId", null, authenticated = true)
            var ranges = readRanges(latest.optJSONArray("ranges"))
            var received = coveredBytes(ranges)
            onProgress(received, total)
            if (total == 0L) {
                val request = Request.Builder().url(apiUrl("/downloads/$finalJobId/content")).get().build()
                val token = executeDownloadChunk(request, file, 0L, -1L, verifyRange = false)
                jsonRequestBlocking("PATCH", "/downloads/$finalJobId", JSONObject().put("action", "ack").put("token", token), authenticated = true)
            } else {
                val chunk = 8L * 1024L * 1024L
                var start = 0L
                while (start < total) {
                    val end = minOf(total - 1L, start + chunk - 1L)
                    if (!isCovered(ranges, start, end)) {
                        val request = Request.Builder()
                            .url(apiUrl("/downloads/$finalJobId/content"))
                            .header("Range", "bytes=$start-$end")
                            .get()
                            .build()
                        val token = executeDownloadChunk(request, file, start, end, verifyRange = true)
                        latest = jsonRequestBlocking(
                            "PATCH", "/downloads/$finalJobId",
                            JSONObject().put("action", "ack").put("token", token),
                            authenticated = true,
                        )
                        ranges = readRanges(latest.optJSONArray("ranges"))
                        received = coveredBytes(ranges)
                        onProgress(received.coerceAtMost(total), total)
                    }
                    start = end + 1L
                }
            }
            file.fd.sync()
        }

        val outputName = if (entry.isFolder && !entry.name.endsWith(".zip", ignoreCase = true)) "${entry.name}.zip" else entry.name
        val outputMime = if (entry.isFolder) "application/zip" else entry.mime.ifBlank { "application/octet-stream" }
        val expectedSha = (job ?: JSONObject()).optString("sha256")
        if (expectedSha.matches(Regex("[0-9a-fA-F]{64}")) && hashFile(staged).equals(expectedSha, ignoreCase = true).not()) {
            throw IOException("下载文件完整性校验失败；云端任务和本地暂存文件已保留，请重试下载")
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeRemoteName(outputName).ifBlank { "download.bin" })
            put(MediaStore.MediaColumns.MIME_TYPE, outputMime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/清风工具箱/files")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val outputUri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("无法在系统下载目录创建文件")
        try {
            app.contentResolver.openOutputStream(outputUri, "w")?.use { output -> staged.inputStream().use { it.copyTo(output) } }
                ?: throw IOException("无法写入下载文件")
            val publish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            app.contentResolver.update(outputUri, publish, null, null)
            staged.delete()
            prefs.edit().remove(pendingKey).apply()
            outputUri
        } catch (failure: Exception) {
            app.contentResolver.delete(outputUri, null, null)
            throw failure
        }
    }

    private fun executeDownloadChunk(request: Request, file: RandomAccessFile, start: Long, end: Long, verifyRange: Boolean): String {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException(errorMessage(response))
            if (verifyRange && response.code != 206) throw IOException("服务器未返回预期的分段响应（HTTP ${response.code}）")
            val bytes = response.body?.bytes() ?: ByteArray(0)
            val expected = if (end >= start) end - start + 1L else 0L
            if (bytes.size.toLong() != expected) throw IOException("下载分片长度不匹配：${bytes.size}/$expected")
            val contentRange = response.header("Content-Range")
            if (verifyRange && contentRange != null && !contentRange.startsWith("bytes $start-$end/")) {
                throw IOException("下载分片区间校验失败")
            }
            val ack = response.header("X-Download-Ack-Token").orEmpty()
            if (ack.isBlank()) throw IOException("服务器没有返回下载确认凭据")
            file.seek(start)
            file.write(bytes)
            file.fd.sync()
            return ack
        }
    }

    private fun jsonRequest(
        method: String,
        path: String,
        payload: JSONObject?,
        authenticated: Boolean,
    ): JSONObject = jsonRequestBlocking(method, path, payload, authenticated)

    private fun jsonRequestBlocking(
        method: String,
        path: String,
        payload: JSONObject?,
        authenticated: Boolean,
        extraHeaders: Map<String, String> = emptyMap(),
    ): JSONObject {
        val raw = rawRequestBlocking(method, path, payload, authenticated, extraHeaders)
        if (raw.isBlank()) return JSONObject()
        return runCatching { JSONObject(raw) }.getOrElse { throw IOException("服务端返回了无法解析的 JSON") }
    }

    private fun rawRequestBlocking(
        method: String,
        path: String,
        payload: JSONObject?,
        authenticated: Boolean,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String {
        val builder = Request.Builder().url(apiUrl(path)).header("Accept", "application/json")
        if (method in setOf("POST", "PATCH", "PUT", "DELETE")) builder.header("Origin", originHeader())
        extraHeaders.forEach { (key, value) -> builder.header(key, value) }
        val requestBody = payload?.toString()?.toRequestBody("application/json; charset=utf-8".toMediaType())
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(requestBody ?: "{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
            "PATCH" -> builder.patch(requestBody ?: "{}".toRequestBody("application/json; charset=utf-8".toMediaType()))
            "DELETE" -> builder.delete(requestBody)
            else -> throw IllegalArgumentException("Unsupported HTTP method: $method")
        }
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 204) throw IOException(errorMessage(response))
            return response.body?.string().orEmpty()
        }
    }

    private fun executeChecked(request: Request) {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 204) throw IOException(errorMessage(response))
        }
    }

    private fun errorMessage(response: okhttp3.Response): String {
        val raw = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
        val message = runCatching { JSONObject(raw).optString("error") }.getOrDefault("")
        return "云枢请求失败（HTTP ${response.code}）：${message.ifBlank { response.message.ifBlank { "请检查网络和账号权限" } }}"
    }

    private fun apiUrl(path: String): String = savedBaseUrl().trimEnd('/') + (if (path.startsWith('/')) path else "/$path")

    private fun originHeader(): String {
        val url = apiUrl("/").toHttpUrl()
        // HttpUrl.host omits IPv6 brackets; Origin authority must put them back.
        val host = if (url.host.contains(':')) "[${url.host}]" else url.host
        val defaultPort = (url.scheme == "https" && url.port == 443) || (url.scheme == "http" && url.port == 80)
        return "${url.scheme}://$host" + if (defaultPort) "" else ":${url.port}"
    }

    private fun validateBaseUrl(value: String): String {
        val raw = value.trim().trimEnd('/')
        val url = try { raw.toHttpUrl() } catch (_: Exception) { throw IllegalArgumentException("请输入有效的云枢地址，例如 https://drive.example.com") }
        require(url.scheme == "https") { "云盘登录与文件传输必须使用 HTTPS，避免账号和文件内容被窃听" }
        require(url.host.isNotBlank() && url.username.isEmpty() && url.password.isEmpty()) { "云枢地址格式不安全" }
        require(url.encodedPath == "/" && url.query == null && url.fragment == null) { "当前仅支持部署在域名根路径的云枢 API 地址" }
        return raw
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        }
    }.getOrNull()

    private fun querySize(uri: Uri): Long? {
        val fromQuery = runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(cursor.getColumnIndexOrThrow(OpenableColumns.SIZE)).takeIf { it >= 0L } else null
            }
        }.getOrNull()
        if (fromQuery != null) return fromQuery
        return runCatching { app.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length.takeIf { length -> length >= 0L } } }.getOrNull()
    }

    private fun hashFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun hashUri(uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
        app.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        } ?: throw IOException("无法读取待上传文件")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun readChunk(input: InputStream, length: Int): ByteArray {
        if (length == 0) return ByteArray(0)
        val out = ByteArrayOutputStream(length)
        val buffer = ByteArray(minOf(128 * 1024, length))
        var remaining = length
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read < 0) throw IOException("源文件读取提前结束，无法完成分片上传")
            if (read == 0) continue
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private fun JSONObject.toEntry(): Entry = Entry(
        id = optString("id"),
        name = optString("name"),
        kind = optString("kind", "file"),
        parent = optString("parent", "root"),
        size = optLong("size"),
        mime = optString("mime", "application/octet-stream"),
        modified = optString("modified"),
        hasContent = optBoolean("hasContent", false),
        etag = optString("etag"),
        trashed = optBoolean("trashed", false),
    )

    private fun readRanges(array: JSONArray?): List<Pair<Long, Long>> = buildList {
        if (array == null) return@buildList
        for (i in 0 until array.length()) {
            val range = array.optJSONArray(i) ?: continue
            if (range.length() < 2) continue
            val start = range.optLong(0, -1L)
            val end = range.optLong(1, -1L)
            if (start >= 0L && end >= start) add(start to end)
        }
    }

    private fun coveredBytes(ranges: List<Pair<Long, Long>>): Long = ranges.sumOf { (start, end) -> end - start + 1L }

    private fun isCovered(ranges: List<Pair<Long, Long>>, start: Long, end: Long): Boolean =
        ranges.any { (a, b) -> a <= start && b >= end }

    private fun safeRemoteName(value: String): String = value
        .filterNot { it.code < 32 || it == '/' || it == '\\' }
        .trim()
        .take(255)

    private fun newFileId(): String = "f" + UUID.randomUUID().toString().replace("-", "")

    /** Android Keystore-backed AES-GCM storage for the HttpOnly Yunshu session cookie. */
    private class EncryptedYunshuCookieJar(private val prefs: android.content.SharedPreferences) : CookieJar {
        @Volatile private var cached: Cookie? = null

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val session = cookies.firstOrNull { it.name == COOKIE_NAME } ?: return
            cached = session
            val value = JSONObject()
                .put("name", session.name)
                .put("value", session.value)
                .put("domain", session.domain)
                .put("path", session.path)
                .put("expiresAt", session.expiresAt)
                .put("secure", session.secure)
                .put("httpOnly", session.httpOnly)
                .put("hostOnly", session.hostOnly)
                .toString()
            runCatching { encrypt(value) }.onSuccess { prefs.edit().putString(COOKIE_KEY, it).apply() }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val cookie = cached ?: runCatching {
                val decrypted = prefs.getString(COOKIE_KEY, null)?.let(::decrypt) ?: return emptyList()
                val obj = JSONObject(decrypted)
                val builder = Cookie.Builder()
                    .name(obj.getString("name"))
                    .value(obj.getString("value"))
                    .path(obj.optString("path", "/"))
                    .expiresAt(obj.optLong("expiresAt", Long.MAX_VALUE))
                val domain = obj.getString("domain")
                if (obj.optBoolean("hostOnly", true)) builder.hostOnlyDomain(domain) else builder.domain(domain)
                if (obj.optBoolean("secure")) builder.secure()
                if (obj.optBoolean("httpOnly")) builder.httpOnly()
                builder.build()
            }.getOrNull() ?: return emptyList()
            if (cookie.expiresAt <= System.currentTimeMillis()) {
                clear()
                return emptyList()
            }
            return if (cookie.matches(url)) listOf(cookie) else emptyList()
        }

        fun clear() {
            cached = null
            prefs.edit().remove(COOKIE_KEY).apply()
        }

        private fun encrypt(plain: String): String {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getKey())
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
        }

        private fun decrypt(encoded: String): String {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            require(combined.size > GCM_IV_LENGTH) { "Invalid encrypted session value" }
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val cipherText = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(128, iv))
            return String(cipher.doFinal(cipherText), Charsets.UTF_8)
        }

        private fun getKey(): SecretKey {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            return generator.generateKey()
        }

        companion object {
            private const val COOKIE_NAME = "yunshu_sid"
            private const val COOKIE_KEY = "session_cookie_aes_gcm"
            private const val KEY_ALIAS = "qf_yunshu_session_v1"
            private const val GCM_IV_LENGTH = 12
        }
    }
}
