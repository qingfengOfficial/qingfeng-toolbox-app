package com.toolbox.allinone.media

import java.net.URI

/** Pure Kotlin log redaction shared by Logcat and persistent music diagnostics. */
internal object MusicLogSanitizer {
    /** URLs retain only origin, path segment count and query parameter names. */
    private fun safeUrl(raw: String): String {
        var candidate = raw
        val suffix = StringBuilder()
        while (candidate.isNotEmpty() && candidate.last() in ").,;]}") {
            suffix.append(candidate.last())
            candidate = candidate.dropLast(1)
        }
        val parsed = runCatching { URI(candidate) }.getOrNull()
        val scheme = parsed?.scheme ?: "url"
        val host = parsed?.host ?: "unknown"
        val segments = parsed?.rawPath.orEmpty().split('/').count { it.isNotBlank() }
        val keys = parsed?.rawQuery.orEmpty().split('&')
            .mapNotNull { part -> part.substringBefore('=').takeIf { it.isNotBlank() } }
            .distinct().take(8)
        val queryInfo = if (keys.isEmpty()) "" else "?keys=${keys.joinToString(",")}"
        return "$scheme://$host/<redacted-path:$segments>$queryInfo${suffix.reverse()}"
    }

    fun sanitize(input: String): String {
        // Keep each event on one physical line so source/title text cannot forge entries.
        var output = input.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ')
        // Authorization uses a scheme followed by a credential; redact the whole credential first.
        output = Regex("(?i)(authorization\\s*[:=]\\s*)(?:Bearer|Basic)\\s+[^\\s,;]+")
            .replace(output) { it.groupValues[1] + "<redacted>" }
        // Sanitize absolute URLs before key/value processing; retain names, never values.
        output = Regex("(?i)https?://[^\\s\\\"'<>]+")
            .replace(output) { safeUrl(it.value) }
        val secretKey = "(?:access[_-]?token|refresh[_-]?token|token|api[_-]?key|key|sign|signature|sig|eid|secret|authorization|proxy-authorization|cookie|set-cookie|password|passwd|session)"
        // 键名必须从词边界开始，避免 eid 命中 sourceId 后缀（此前把 sourceId=... 整段误脱敏成 <redacted>）。
        val keyValue = Regex("(?i)(?<![A-Za-z0-9_])([\\\"']?$secretKey[\\\"']?\\s*[:=]\\s*[\\\"']?)([^\\\"'\\s,;&}]+)")
        output = keyValue.replace(output) { it.groupValues[1] + "<redacted>" }
        output = Regex("(?i)\\b(Bearer|Basic)\\s+[A-Za-z0-9._~+/=-]+")
            .replace(output) { "${it.groupValues[1]} <redacted>" }
        output = Regex("(?i)(cookie\\s*:\\s*)[^\\r\\n]+")
            .replace(output) { it.groupValues[1] + "<redacted>" }
        return output
    }
}
