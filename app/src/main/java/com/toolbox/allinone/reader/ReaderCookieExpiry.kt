package com.toolbox.allinone.reader

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** JVM-only Set-Cookie date helpers. Max-Age always takes precedence over Expires. */
internal object ReaderCookieExpiry {
    fun hasMaxAge(header: String): Boolean =
        Regex("(?i)(?:^|;)\\s*max-age\\s*=").containsMatchIn(header)

    fun maxAgeFromExpires(header: String, nowMillis: Long = System.currentTimeMillis()): Long? {
        val value = Regex("(?i)(?:^|;)\\s*expires\\s*=\\s*([^;]+)").find(header)
            ?.groupValues?.getOrNull(1)?.trim()?.trim('"', '\'') ?: return null
        val expiresAt = parseDate(value) ?: return null
        return ((expiresAt - nowMillis) / 1000L).coerceAtLeast(0L)
    }

    private fun parseDate(value: String): Long? =
        runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(value, DateTimeFormatter.ofPattern("EEE, dd-MMM-yyyy HH:mm:ss z", Locale.US)).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(value, DateTimeFormatter.ofPattern("EEEE, dd-MMM-yyyy HH:mm:ss z", Locale.US)).toInstant().toEpochMilli() }.getOrNull()
}
