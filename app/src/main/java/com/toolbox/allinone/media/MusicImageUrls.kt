package com.toolbox.allinone.media

/**
 * Normalize image endpoints returned by the different music providers.
 *
 * Netease responses mix `http://`, `https://` and sometimes protocol-relative URLs. The app
 * allows cleartext today, but several launchers / CDN nodes reject plain HTTP images; using one
 * canonical HTTPS URL also makes the disk-cover cache key stable across API responses.
 */
internal fun normalizeMusicImageUrl(raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return ""
    return when {
        value.startsWith("//") -> "https:$value"
        value.startsWith("http://") -> "https://${value.removePrefix("http://")}"
        else -> value
    }
}
