package com.toolbox.allinone.reader

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Pure SAF relative-path and tree-boundary checks, intentionally independent of Android APIs. */
internal object ReaderSafAssetPath {
    fun isWithinTree(rootDocumentId: String, sourceDocumentId: String): Boolean {
        val root = rootDocumentId.trimEnd('/')
        val source = sourceDocumentId.trimEnd('/')
        if (root.isBlank() || source.isBlank() || source == root) return false
        return source.startsWith("$root/")
    }

    fun resolveRelativePath(baseSegments: List<String>, reference: String): String? {
        val raw = reference.trim()
        if (raw.isBlank() || raw.startsWith("#") || raw.startsWith("//")) return null
        val parsed = runCatching { URI(raw) }.getOrNull() ?: return null
        if (parsed.isAbsolute || parsed.rawAuthority != null) return null
        val rawPath = parsed.rawPath?.takeIf(String::isNotBlank) ?: return null
        val decoded = runCatching {
            URLDecoder.decode(rawPath.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        }.getOrDefault(rawPath).replace('\\', '/')
        if (decoded.startsWith('/') || decoded.indexOf('\u0000') >= 0) return null
        val segments = baseSegments.toMutableList()
        if (segments.any { it.isBlank() || it == "." || it == ".." || it.contains(':') || it.contains('\u0000') }) return null
        decoded.split('/').forEach { segment ->
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isEmpty()) return null else segments.removeAt(segments.lastIndex)
                else -> {
                    if (segment == "." || segment == ".." || segment.contains(':') || segment.contains('\u0000')) return null
                    segments += segment
                }
            }
        }
        return segments.takeIf { it.isNotEmpty() }?.joinToString("/")
    }
}
