package com.toolbox.allinone.devtools

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.net.URI

data class ApiVariable(
    val key: String,
    val value: String = "",
    val enabled: Boolean = true,
)

data class ApiEnvironment(
    val name: String = "默认环境",
    val variables: List<ApiVariable> = emptyList(),
)

data class ApiResolvedSpec(
    val spec: ApiRequestSpec,
    val unresolved: List<String> = emptyList(),
)

/**
 * Resolves `{{key}}` placeholders in the URL, header values and body. It is a
 * single-pass, local-only substitution: no nested variables, no defaults, and
 * unresolved names are preserved so the UI can refuse to send them.
 */
object ApiEnvResolver {
    private val PLACEHOLDER = Regex("""\{\{\s*([A-Za-z0-9_.-]+)\s*}}""")

    fun resolve(spec: ApiRequestSpec, environment: ApiEnvironment): ApiResolvedSpec {
        val variables = environment.variables
            .filter { it.enabled && it.key.isNotBlank() }
            .associate { it.key.trim() to it.value }
        val unresolved = linkedSetOf<String>()

        fun apply(text: String): String = PLACEHOLDER.replace(text) { match ->
            val key = match.groupValues[1]
            val value = variables[key]
            if (value == null) {
                unresolved += key
                match.value
            } else {
                value
            }
        }

        return ApiResolvedSpec(
            spec = spec.copy(
                url = apply(spec.url),
                headers = spec.headers.map { it.copy(value = apply(it.value)) },
                body = apply(spec.body),
            ),
            unresolved = unresolved.toList(),
        )
    }
}

object ApiEnvironmentStore {
    private const val PREFS = "api_debugger_environment_v1"
    private const val KEY = "environment"
    private val gson = Gson()

    fun defaultEnvironment(): ApiEnvironment = ApiEnvironment(
        name = "默认环境",
        variables = listOf(ApiVariable("baseUrl", "https://httpbin.org")),
    )

    fun load(context: Context): ApiEnvironment {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
            ?: return defaultEnvironment()
        return runCatching {
            val parsed = gson.fromJson(raw, ApiEnvironment::class.java)
            ApiEnvironment(
                name = parsed.name.ifBlank { "默认环境" },
                variables = parsed.variables.filter { it.key.isNotBlank() },
            )
        }.getOrDefault(defaultEnvironment())
    }

    fun save(context: Context, environment: ApiEnvironment) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, gson.toJson(environment))
            .apply()
    }
}

data class ApiSavedRequest(
    val id: Long,
    val name: String,
    val spec: ApiRequestSpec,
)

data class ApiCollectionAddResult(
    val saved: List<ApiSavedRequest>,
    val dropped: Int = 0,
)

object ApiRequestCollectionStore {
    private const val PREFS = "api_debugger_collection_v1"
    private const val KEY = "requests"
    private const val MAX_REQUESTS = 100
    private val gson = Gson()

    fun load(context: Context): List<ApiSavedRequest> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
            ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<ApiSavedRequest>>() {}.type
            gson.fromJson<List<ApiSavedRequest>>(raw, type).orEmpty()
                .filter { it.spec.url.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun addAll(
        context: Context,
        specs: List<ApiRequestSpec>,
        names: List<String> = emptyList(),
    ): ApiCollectionAddResult {
        if (specs.isEmpty()) return ApiCollectionAddResult(emptyList())
        val existing = load(context)
        val baseId = existing.maxOfOrNull { it.id } ?: 0L
        val added = specs.mapIndexed { index, spec ->
            val provided = names.getOrNull(index)?.trim()?.takeIf { it.isNotBlank() }
            ApiSavedRequest(
                id = baseId + index + 1,
                name = (provided ?: defaultName(spec, index)).take(120),
                spec = spec,
            )
        }
        val combined = added + existing
        val kept = combined.take(MAX_REQUESTS)
        save(context, kept)
        return ApiCollectionAddResult(
            saved = added.take(MAX_REQUESTS),
            dropped = (combined.size - kept.size).coerceAtLeast(0),
        )
    }

    fun remove(context: Context, id: Long): List<ApiSavedRequest> {
        val next = load(context).filterNot { it.id == id }
        save(context, next)
        return next
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }

    private fun save(context: Context, requests: List<ApiSavedRequest>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, gson.toJson(requests))
            .apply()
    }

    private fun defaultName(spec: ApiRequestSpec, index: Int): String {
        val path = runCatching { URI(spec.url).path }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != "/" }
        val suffix = path ?: spec.url
        return "${spec.method.uppercase()} ${suffix.ifBlank { "请求 ${index + 1}" }}"
    }
}
