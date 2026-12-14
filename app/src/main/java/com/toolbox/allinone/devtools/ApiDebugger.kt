package com.toolbox.allinone.devtools

import android.content.Context
import com.google.gson.Gson
import com.toolbox.allinone.core.AppVersion
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import okio.Buffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ApiHeader(val name: String, val value: String)

data class ApiRequestSpec(
    val method: String,
    val url: String,
    val headers: List<ApiHeader>,
    val body: String,
    val timeoutSeconds: Int = 15,
)

data class ApiResponseSnapshot(
    val statusCode: Int,
    val statusMessage: String,
    val protocol: String,
    val durationMs: Long,
    val headers: List<ApiHeader>,
    val body: String,
    val bodyTruncated: Boolean,
    val contentLength: Long,
    val contentType: String,
)

sealed interface ApiCallResult {
    data class Success(val response: ApiResponseSnapshot) : ApiCallResult
    data class Failure(val message: String, val durationMs: Long) : ApiCallResult
}

data class ApiHistoryEntry(
    val id: Long,
    val method: String,
    val url: String,
    val status: Int?,
    val durationMs: Long,
    val timestamp: Long,
    val error: String? = null,
)

object ApiDebugger {
    private const val MAX_BODY_BYTES = 512_000L
    private val gson = Gson()

    suspend fun execute(spec: ApiRequestSpec): ApiCallResult = withContext(Dispatchers.IO) {
        val started = System.nanoTime()
        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(spec.timeoutSeconds.coerceIn(3, 60).toLong(), TimeUnit.SECONDS)
                .readTimeout(spec.timeoutSeconds.coerceIn(3, 60).toLong(), TimeUnit.SECONDS)
                .writeTimeout(spec.timeoutSeconds.coerceIn(3, 60).toLong(), TimeUnit.SECONDS)
                .followRedirects(true)
                .build()

            val request = Request.Builder().url(spec.url.trim())
            spec.headers.forEach { header ->
                if (header.name.isNotBlank()) request.addHeader(header.name.trim(), header.value)
            }

            val contentType = spec.headers.firstOrNull { it.name.equals("Content-Type", true) }
                ?.value?.toMediaTypeOrNull()
            val requestBody = spec.body.toRequestBody(contentType)
            when (spec.method.uppercase()) {
                "GET" -> request.get()
                "HEAD" -> request.head()
                "DELETE" -> if (spec.body.isBlank()) request.delete() else request.delete(requestBody)
                "POST" -> request.post(requestBody)
                "PUT" -> request.put(requestBody)
                "PATCH" -> request.patch(requestBody)
                else -> request.method(spec.method.uppercase(), requestBody)
            }

            client.newCall(request.build()).execute().use { response ->
                val duration = (System.nanoTime() - started) / 1_000_000
                val body = response.body
                val mediaType = body?.contentType()?.toString().orEmpty()
                var truncated = false
                val text = if (body == null) {
                    ""
                } else if (!isTextual(mediaType)) {
                    val length = body.contentLength()
                    "<二进制响应${if (length >= 0) "，$length 字节" else ""}${if (mediaType.isNotBlank()) "，$mediaType" else ""}>"
                } else {
                    val limited = readLimited(body)
                    truncated = limited.second
                    limited.first
                }
                ApiCallResult.Success(
                    ApiResponseSnapshot(
                        statusCode = response.code,
                        statusMessage = response.message,
                        protocol = response.protocol.toString(),
                        durationMs = duration,
                        headers = response.headers.map { ApiHeader(it.first, it.second) }.take(100),
                        body = text,
                        bodyTruncated = truncated,
                        contentLength = body?.contentLength() ?: -1L,
                        contentType = mediaType,
                    )
                )
            }
        } catch (t: Throwable) {
            ApiCallResult.Failure(
                message = t.message?.takeIf { it.isNotBlank() } ?: t::class.java.simpleName,
                durationMs = (System.nanoTime() - started) / 1_000_000,
            )
        }
    }

    fun prettyJson(raw: String): String? {
        if (raw.isBlank()) return null
        return runCatching {
            GsonBuilder().setPrettyPrinting().create().toJson(JsonParser.parseString(raw))
        }.getOrNull()
    }

    private fun isTextual(contentType: String): Boolean {
        if (contentType.isBlank()) return true
        val lower = contentType.lowercase()
        return lower.startsWith("text/") ||
            "json" in lower ||
            "xml" in lower ||
            "javascript" in lower ||
            "x-www-form-urlencoded" in lower ||
            "graphql" in lower
    }

    private fun readLimited(body: ResponseBody): Pair<String, Boolean> {
        val source = body.source()
        val buffer = Buffer()
        var total = 0L
        while (total < MAX_BODY_BYTES) {
            val read = source.read(buffer, minOf(8_192L, MAX_BODY_BYTES - total))
            if (read <= 0L) break
            total += read
        }
        val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        return buffer.readString(charset) to (body.contentLength() > MAX_BODY_BYTES || body.contentLength() < 0 && total >= MAX_BODY_BYTES)
    }
}

enum class ApiImportFormat(val label: String) {
    CURL("cURL"),
    POSTMAN("Postman"),
    OPENAPI("OpenAPI"),
    HAR("HAR"),
}

data class ApiImportResult(
    val requests: List<ApiRequestSpec>,
    val warnings: List<String> = emptyList(),
    val names: List<String> = emptyList(),
)

/**
 * Pure parsing/serialization helpers for request descriptions. They never execute a
 * command, read a local file, or send a request; the UI still requires an explicit
 * "发送请求" tap after importing.
 */
object ApiImportExport {
    private const val MAX_TEXT = 1_000_000
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private const val METHOD_NAMES = "GET POST PUT PATCH DELETE HEAD OPTIONS"

    fun parse(format: ApiImportFormat, raw: String): ApiImportResult {
        require(raw.length <= MAX_TEXT) { "导入文本超过 1 MiB 限制。" }
        return when (format) {
            ApiImportFormat.CURL -> parseCurl(raw)
            ApiImportFormat.POSTMAN -> parsePostman(raw)
            ApiImportFormat.OPENAPI -> parseOpenApi(raw)
            ApiImportFormat.HAR -> parseHar(raw)
        }
    }

    fun toCurl(spec: ApiRequestSpec): String {
        val method = spec.method.trim().uppercase().ifBlank { "GET" }
        val commands = mutableListOf("curl")
        if (method != "GET" || spec.body.isNotBlank()) commands += "-X ${shellQuote(method)}"
        commands += shellQuote(spec.url.trim())
        spec.headers.filter { it.name.isNotBlank() }.forEach { header ->
            commands += "-H ${shellQuote("${header.name.trim()}: ${header.value}")}"
        }
        if (spec.body.isNotBlank()) commands += "--data-raw ${shellQuote(spec.body)}"
        return commands.joinToString(" \\\n  ")
    }

    fun toHar(spec: ApiRequestSpec): String {
        val request = JsonObject().apply {
            addProperty("method", spec.method.trim().uppercase().ifBlank { "GET" })
            addProperty("url", spec.url.trim())
            add("headers", JsonArray().apply {
                spec.headers.filter { it.name.isNotBlank() }.forEach { header ->
                    add(JsonObject().apply {
                        addProperty("name", header.name.trim())
                        addProperty("value", header.value)
                    })
                }
            })
            if (spec.body.isNotBlank()) {
                add("postData", JsonObject().apply {
                    addProperty("mimeType", contentTypeOf(spec))
                    addProperty("text", spec.body)
                })
            }
        }
        val response = JsonObject().apply {
            addProperty("status", 0)
            addProperty("statusText", "")
            addProperty("httpVersion", "")
            add("headers", JsonArray())
            add("cookies", JsonArray())
            add("content", JsonObject().apply {
                addProperty("size", 0)
                addProperty("mimeType", "")
                addProperty("text", "")
            })
            addProperty("redirectURL", "")
            addProperty("headersSize", -1)
            addProperty("bodySize", -1)
        }
        val entry = JsonObject().apply {
            addProperty("startedDateTime", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date()))
            addProperty("time", 0)
            add("request", request)
            add("response", response)
            add("cache", JsonObject())
            add("timings", JsonObject().apply {
                addProperty("send", 0)
                addProperty("wait", 0)
                addProperty("receive", 0)
            })
        }
        return gson.toJson(JsonObject().apply {
            add("log", JsonObject().apply {
                addProperty("version", "1.2")
                add("creator", JsonObject().apply {
                    addProperty("name", "清风工具箱 API 调试器")
                    addProperty("version", AppVersion.NAME)
                })
                add("entries", JsonArray().apply { add(entry) })
            })
        })
    }

    private fun parseCurl(raw: String): ApiImportResult {
        val normalized = raw.replace("\r\n", "\n").replace("\\\n", " ").trim()
        require(normalized.startsWith("curl", ignoreCase = true)) { "cURL 文本必须以 curl 开头。" }
        val tokens = shellSplit(normalized).drop(1)
        var method: String? = null
        var url: String? = null
        var basicAuth: String? = null
        var cookie: String? = null
        var userAgent: String? = null
        val headers = mutableListOf<ApiHeader>()
        val bodyParts = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var index = 0
        fun nextValue(flag: String): String {
            index++
            return tokens.getOrNull(index) ?: error("$flag 缺少参数。")
        }
        while (index < tokens.size) {
            val token = tokens[index]
            when {
                token == "-X" || token == "--request" -> method = nextValue(token)
                token.startsWith("--request=") -> method = token.substringAfter('=')
                token == "-H" || token == "--header" -> {
                    val header = nextValue(token)
                    val split = header.indexOf(':')
                    require(split > 0) { "请求头格式应为 Name: Value：$header" }
                    headers += ApiHeader(header.substring(0, split).trim(), header.substring(split + 1).trim())
                }
                token == "-d" || token == "--data" || token == "--data-raw" ||
                    token == "--data-binary" || token == "--data-urlencode" -> bodyParts += nextValue(token)
                token.startsWith("--data-raw=") || token.startsWith("--data=") -> bodyParts += token.substringAfter('=')
                token == "-u" || token == "--user" -> basicAuth = nextValue(token)
                token == "-A" || token == "--user-agent" -> userAgent = nextValue(token)
                token == "-b" || token == "--cookie" -> cookie = nextValue(token)
                token == "--url" -> url = nextValue(token)
                token == "-k" || token == "--insecure" -> warnings += "已忽略 $token（不校验证书）"
                token == "--compressed" || token == "-L" || token == "--location" -> Unit
                token.startsWith("--cert") || token.startsWith("--key") || token.startsWith("--proxy") -> {
                    warnings += "已忽略不支持的参数 $token"
                    if (!token.contains('=') && tokens.getOrNull(index + 1)?.startsWith("-") == false) index++
                }
                token.startsWith("-") -> warnings += "已忽略参数 $token"
                url == null -> url = token
                else -> warnings += "已忽略多余位置参数 $token"
            }
            index++
        }
        val finalUrl = url?.trim().orEmpty()
        require(finalUrl.startsWith("http://") || finalUrl.startsWith("https://")) {
            "cURL 中缺少有效的 HTTP(S) URL。"
        }
        basicAuth?.takeIf { it.isNotBlank() }?.let {
            headers += ApiHeader(
                "Authorization",
                "Basic " + java.util.Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8)),
            )
        }
        cookie?.takeIf { it.isNotBlank() }?.let { headers += ApiHeader("Cookie", it) }
        userAgent?.takeIf { it.isNotBlank() }?.let { headers += ApiHeader("User-Agent", it) }
        val body = bodyParts.joinToString("&")
        val finalMethod = method?.trim()?.uppercase()?.takeIf { it in METHOD_NAMES.split(' ') }
            ?: if (body.isBlank()) "GET" else "POST"
        return ApiImportResult(
            requests = listOf(ApiRequestSpec(finalMethod, finalUrl, dedupeHeaders(headers), body)),
            warnings = warnings.distinct(),
            names = listOf("cURL 请求"),
        )
    }

    private fun parsePostman(raw: String): ApiImportResult {
        val root = parseObject(raw, "Postman Collection")
        val requests = mutableListOf<ApiRequestSpec>()
        val names = mutableListOf<String>()
        fun walk(items: JsonArray?) {
            if (items == null || requests.size >= 50) return
            items.forEach { element ->
                if (requests.size >= 50) return@forEach
                val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                item.getAsJsonObject("request")?.let { request ->
                    runCatching { parsePostmanRequest(request) }.getOrNull()?.let { spec ->
                        requests += spec
                        names += item.stringOrNull("name")?.trim().orEmpty()
                            .ifBlank { "Postman ${requests.size}" }
                    }
                }
                walk(item.getAsJsonArray("item"))
            }
        }
        walk(root.getAsJsonArray("item"))
        require(requests.isNotEmpty()) { "Postman Collection 中没有可导入的 request。" }
        return ApiImportResult(requests, names = names)
    }

    private fun parsePostmanRequest(request: JsonObject): ApiRequestSpec {
        val method = request.stringOrNull("method")?.uppercase() ?: "GET"
        val urlElement = request.get("url")
        val url = when {
            urlElement == null || urlElement.isJsonNull -> ""
            urlElement.isJsonPrimitive -> urlElement.asString
            urlElement.isJsonObject -> {
                val obj = urlElement.asJsonObject
                obj.stringOrNull("raw") ?: buildString {
                    val protocol = obj.stringOrNull("protocol") ?: "https"
                    append(protocol).append("://")
                    append(obj.getAsJsonArray("host")?.joinToString(".") { it.asString }.orEmpty())
                    append(obj.getAsJsonArray("path")?.joinToString("/") { it.asString }?.let { "/$it" }.orEmpty())
                }
            }
            else -> ""
        }.trim()
        require(url.startsWith("http://") || url.startsWith("https://")) { "Postman request 的 url.raw 不是 HTTP(S) 地址。" }
        val headers = mutableListOf<ApiHeader>()
        request.getAsJsonArray("header")?.forEach { element ->
            val header = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            if (header.get("disabled")?.takeIf { it.isJsonPrimitive }?.asBoolean == true) return@forEach
            val name = header.stringOrNull("key").orEmpty()
            if (name.isNotBlank()) headers += ApiHeader(name, header.stringOrNull("value").orEmpty())
        }
        request.getAsJsonObject("auth")?.let { auth -> applyPostmanAuth(auth, headers) }
        val body = request.getAsJsonObject("body")?.let(::postmanBody).orEmpty()
        return ApiRequestSpec(method, url, dedupeHeaders(headers), body)
    }

    private fun applyPostmanAuth(auth: JsonObject, headers: MutableList<ApiHeader>) {
        when (auth.stringOrNull("type")?.lowercase()) {
            "bearer" -> auth.getAsJsonArray("bearer")?.firstString("token")?.let {
                headers += ApiHeader("Authorization", "Bearer $it")
            }
            "basic" -> {
                val user = auth.getAsJsonArray("basic")?.firstString("username").orEmpty()
                val pass = auth.getAsJsonArray("basic")?.firstString("password").orEmpty()
                if (user.isNotBlank()) {
                    headers += ApiHeader(
                        "Authorization",
                        "Basic " + java.util.Base64.getEncoder().encodeToString("$user:$pass".toByteArray(Charsets.UTF_8)),
                    )
                }
            }
        }
    }

    private fun postmanBody(body: JsonObject): String {
        val mode = body.stringOrNull("mode").orEmpty()
        return when (mode) {
            "raw" -> body.stringOrNull("raw").orEmpty()
            "urlencoded", "formdata" -> {
                val array = body.getAsJsonArray(mode) ?: return ""
                array.mapNotNull { element ->
                    val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    if (item.get("disabled")?.takeIf { it.isJsonPrimitive }?.asBoolean == true) return@mapNotNull null
                    val key = item.stringOrNull("key").orEmpty()
                    if (key.isBlank()) null else "$key=${item.stringOrNull("value").orEmpty()}"
                }.joinToString("&")
            }
            else -> ""
        }
    }

    private fun parseOpenApi(raw: String): ApiImportResult {
        val root = parseObject(raw, "OpenAPI/Swagger JSON")
        require(root.has("openapi") || root.has("swagger")) {
            "不是 OpenAPI/Swagger JSON；本轮不支持 YAML，请先转成 JSON。"
        }
        val base = openApiBaseUrl(root)
        val paths = root.getAsJsonObject("paths")
        require(paths != null && paths.size() > 0) { "OpenAPI 文档中没有 paths。" }
        val requests = mutableListOf<ApiRequestSpec>()
        val names = mutableListOf<String>()
        paths.entrySet().forEach { (path, pathElement) ->
            if (requests.size >= 50) return@forEach
            val pathObject = pathElement.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            METHOD_NAMES.split(' ').forEach methodLoop@{ method ->
                if (requests.size >= 50) return@methodLoop
                val operation = pathObject.getAsJsonObject(method.lowercase()) ?: return@methodLoop
                runCatching { parseOpenApiOperation(root, base, path, method, pathObject, operation) }
                    .getOrNull()?.let { spec ->
                        requests += spec
                        names += operation.stringOrNull("summary")?.trim().orEmpty()
                            .ifBlank { operation.stringOrNull("operationId")?.trim().orEmpty() }
                            .ifBlank { "$method $path" }
                    }
            }
        }
        require(requests.isNotEmpty()) { "OpenAPI 文档中没有可导入的 operation。" }
        return ApiImportResult(requests, names = names)
    }

    private fun openApiBaseUrl(root: JsonObject): String {
        val server = root.getAsJsonArray("servers")?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
        val fromServer = server?.stringOrNull("url").orEmpty().trimEnd('/')
        if (fromServer.startsWith("http://") || fromServer.startsWith("https://")) return fromServer
        val scheme = root.getAsJsonArray("schemes")?.firstOrNull()?.takeIf { it.isJsonPrimitive }?.asString ?: "https"
        val host = root.stringOrNull("host").orEmpty()
        val basePath = root.stringOrNull("basePath").orEmpty().trimEnd('/')
        require(host.isNotBlank()) { "OpenAPI 缺少 servers[0].url 或 Swagger host。" }
        return "$scheme://$host$basePath"
    }

    private fun parseOpenApiOperation(
        root: JsonObject,
        base: String,
        path: String,
        method: String,
        pathObject: JsonObject,
        operation: JsonObject,
    ): ApiRequestSpec {
        val parameters = mutableListOf<JsonObject>()
        pathObject.getAsJsonArray("parameters")?.forEach { if (it.isJsonObject) parameters += it.asJsonObject }
        operation.getAsJsonArray("parameters")?.forEach { if (it.isJsonObject) parameters += it.asJsonObject }
        val headers = mutableListOf<ApiHeader>()
        val query = mutableListOf<String>()
        var resolvedPath = path
        parameters.forEach { parameter ->
            val name = parameter.stringOrNull("name").orEmpty()
            val location = parameter.stringOrNull("in").orEmpty()
            val value = parameter.stringOrNull("example")
                ?: parameter.getAsJsonObject("schema")?.stringOrNull("example")
                ?: parameter.getAsJsonObject("schema")?.stringOrNull("default")
                ?: parameter.stringOrNull("default")
                ?: ""
            when (location) {
                "path" -> if (name.isNotBlank()) resolvedPath = resolvedPath.replace("{$name}", value.ifBlank { "{$name}" })
                "query" -> if (name.isNotBlank() && value.isNotBlank()) query += "$name=${urlEncode(value)}"
                "header" -> if (name.isNotBlank()) headers += ApiHeader(name, value)
            }
        }
        val body = mutableListOf<String>()
        val requestBody = operation.getAsJsonObject("requestBody")
        val content = requestBody?.getAsJsonObject("content")
        val media = content?.entrySet()?.firstOrNull()
        if (media != null) {
            val mediaType = media.key
            val mediaObject = media.value.takeIf { it.isJsonObject }?.asJsonObject
            val example = mediaObject?.get("example") ?: mediaObject?.getAsJsonObject("schema")?.get("example")
            if (example != null) body += exampleToString(example)
            headers += ApiHeader("Content-Type", mediaType)
        } else {
            parameters.firstOrNull { it.stringOrNull("in") == "body" }?.let { parameter ->
                val example = parameter.getAsJsonObject("schema")?.get("example")
                if (example != null) body += exampleToString(example)
                root.getAsJsonArray("consumes")?.firstOrNull()?.takeIf { it.isJsonPrimitive }?.asString?.let {
                    headers += ApiHeader("Content-Type", it)
                }
            }
        }
        val url = base.trimEnd('/') + resolvedPath + if (query.isEmpty()) "" else "?${query.joinToString("&")}"
        require(url.startsWith("http://") || url.startsWith("https://")) { "OpenAPI operation 生成的不是 HTTP(S) 地址。" }
        return ApiRequestSpec(method.uppercase(), url, dedupeHeaders(headers), body.joinToString(""))
    }

    private fun parseHar(raw: String): ApiImportResult {
        val root = parseObject(raw, "HAR")
        val entries = root.getAsJsonObject("log")?.getAsJsonArray("entries")
        require(entries != null && entries.size() > 0) { "HAR 中没有 log.entries。" }
        val request = entries.first().takeIf { it.isJsonObject }?.asJsonObject
            ?.getAsJsonObject("request")
            ?: error("HAR entry 缺少 request。")
        val url = request.stringOrNull("url").orEmpty().trim()
        require(url.startsWith("http://") || url.startsWith("https://")) { "HAR request.url 不是 HTTP(S) 地址。" }
        val method = request.stringOrNull("method")?.uppercase() ?: "GET"
        val headers = mutableListOf<ApiHeader>()
        request.getAsJsonArray("headers")?.forEach { element ->
            val header = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val name = header.stringOrNull("name").orEmpty()
            if (name.isNotBlank() && !name.startsWith(":")) {
                headers += ApiHeader(name, header.stringOrNull("value").orEmpty())
            }
        }
        val body = request.getAsJsonObject("postData")?.stringOrNull("text").orEmpty()
        return ApiImportResult(
            requests = listOf(ApiRequestSpec(method, url, dedupeHeaders(headers), body)),
            names = listOf("HAR 请求"),
        )
    }

    private fun parseObject(raw: String, label: String): JsonObject {
        require(raw.isNotBlank()) { "$label 文本为空。" }
        val element = runCatching { JsonParser.parseString(raw) }
            .getOrElse { error("$label JSON 解析失败：${it.message ?: "格式错误"}") }
        require(element.isJsonObject) { "$label 顶层必须是 JSON 对象。" }
        return element.asJsonObject
    }

    private fun shellSplit(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var escaped = false
        fun flush() {
            if (current.isNotEmpty()) {
                result += current.toString()
                current.clear()
            }
        }
        input.forEach { char ->
            if (escaped) {
                current.append(char)
                escaped = false
                return@forEach
            }
            if (char == '\\' && quote != '\'') {
                escaped = true
                return@forEach
            }
            if (quote != null) {
                if (char == quote) quote = null else current.append(char)
                return@forEach
            }
            when {
                char == '\'' || char == '"' -> quote = char
                char.isWhitespace() -> flush()
                else -> current.append(char)
            }
        }
        require(quote == null) { "cURL 引号未闭合。" }
        require(!escaped) { "cURL 末尾存在未完成的转义。" }
        flush()
        return result
    }

    private fun shellQuote(value: String): String {
        if (value.isEmpty()) return "''"
        if (value.none { it.isWhitespace() || it in "'\"\\$`" }) return value
        return "'" + value.replace("'", "'\\''") + "'"
    }

    private fun dedupeHeaders(headers: List<ApiHeader>): List<ApiHeader> {
        val seen = mutableSetOf<String>()
        return headers.filter { header ->
            header.name.isNotBlank() && seen.add(header.name.trim().lowercase())
        }
    }

    private fun contentTypeOf(spec: ApiRequestSpec): String =
        spec.headers.firstOrNull { it.name.equals("Content-Type", true) }?.value.orEmpty()

    private fun JsonObject.stringOrNull(name: String): String? {
        val value = get(name) ?: return null
        return if (value.isJsonPrimitive) value.asString else null
    }

    private fun JsonArray.firstString(key: String): String? =
        firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject?.stringOrNull(key)

    private fun exampleToString(element: JsonElement): String =
        if (element.isJsonPrimitive) element.asString else gson.toJson(element)

    private fun urlEncode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
}

object ApiHistoryStore {
    private const val PREFS = "api_debug_history"
    private const val KEY = "entries"
    private const val LIMIT = 30
    private val gson = Gson()

    fun load(context: Context): List<ApiHistoryEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<ApiHistoryEntry>>() {}.type
            gson.fromJson<List<ApiHistoryEntry>>(raw, type).orEmpty()
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, entry: ApiHistoryEntry) {
        val next = (listOf(entry) + load(context)).take(LIMIT)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, gson.toJson(next))
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
