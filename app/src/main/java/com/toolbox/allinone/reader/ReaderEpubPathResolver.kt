package com.toolbox.allinone.reader

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Pure path handling for EPUB ZIP members and publication-relative references. */
internal object ReaderEpubPathResolver {
    /** Reject absolute and traversal paths in archive member names before they enter any cache. */
    fun normalizeArchiveEntry(raw: String): String? {
        val path = raw.replace('\\', '/')
        if (path.startsWith('/') || Regex("^[A-Za-z]:").containsMatchIn(path) || path.indexOf('\u0000') >= 0) return null
        val parts = path.split('/').filter { it.isNotBlank() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null
        return parts.joinToString("/")
    }

    /** Resolve an EPUB-relative reference without permitting it to escape the publication root. */
    fun resolvePackageReference(baseDirectory: String, reference: String): String? {
        val raw = reference.trim()
        if (raw.isBlank() || raw.startsWith("#") || raw.startsWith("data:", true)) return null
        val parsed = runCatching { URI(raw) }.getOrNull() ?: return null
        if (parsed.isAbsolute || parsed.rawAuthority != null) return null
        val path = parsed.rawPath.orEmpty().takeIf(String::isNotBlank) ?: return null
        val decoded = runCatching { URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") }.getOrDefault(path)
        if (decoded.indexOf('\u0000') >= 0) return null
        val segments = if (decoded.startsWith('/')) mutableListOf() else {
            baseDirectory.split('/').filter(String::isNotBlank).toMutableList()
        }
        decoded.replace('\\', '/').split('/').forEach { segment ->
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isEmpty()) return null else segments.removeAt(segments.lastIndex)
                else -> segments += segment
            }
        }
        return segments.takeIf { it.isNotEmpty() }?.joinToString("/")
    }
    /** Stable key shared by the EPUB spine parser and reading-screen anchor dispatcher. */
    fun anchorKey(packagePath: String, fragment: String): String =
        packagePath.replace('\\', '/') + "#" + fragment

    /** Internal links never leave the reader process and cannot be interpreted as external URLs. */
    fun internalAnchorUri(packagePath: String, fragment: String): String {
        val key = anchorKey(packagePath, fragment)
        val encoded = URLEncoder.encode(key, StandardCharsets.UTF_8.name()).replace("+", "%20")
        return "qfreader://anchor/$encoded"
    }

    fun decodeInternalAnchorUri(raw: String): String? {
        val parsed = runCatching { URI(raw) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("qfreader", true) || !parsed.host.equals("anchor", true)) return null
        val encoded = parsed.rawPath?.removePrefix("/")?.takeIf(String::isNotBlank) ?: return null
        return runCatching { URLDecoder.decode(encoded, StandardCharsets.UTF_8.name()) }
            .getOrNull()?.takeIf { it.isNotBlank() && it.length <= 2048 && !it.contains('\u0000') }
    }

}
