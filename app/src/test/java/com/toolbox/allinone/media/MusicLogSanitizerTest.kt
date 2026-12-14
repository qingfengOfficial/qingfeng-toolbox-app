package com.toolbox.allinone.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM coverage for log redaction: URLs keep origin and parameter names, secret values are removed.
 */
class MusicLogSanitizerTest {

    @Test
    fun urlKeepsOriginAndQueryNamesButDropsValues() {
        val output = MusicLogSanitizer.sanitize(
            "GET https://api.example.com/v1/song/123?token=secret&id=42",
        )
        assertTrue(output.contains("https://api.example.com/<redacted-path:3>"))
        assertTrue(output.contains("keys=token,id"))
        assertFalse(output.contains("secret"))
        assertFalse(output.contains("42"))
    }

    @Test
    fun authorizationHeaderIsRedacted() {
        val output = MusicLogSanitizer.sanitize("Authorization: Bearer abc.def.ghi")
        assertEquals("Authorization: <redacted>", output)
    }

    @Test
    fun tokenKeyValueIsRedacted() {
        val output = MusicLogSanitizer.sanitize("token=abc123&uid=7")
        assertFalse(output.contains("abc123"))
        assertTrue(output.contains("uid=7"))
    }

    @Test
    fun cookieHeaderIsRedacted() {
        val output = MusicLogSanitizer.sanitize("Cookie: SESSION=abc123; Path=/")
        assertFalse(output.contains("SESSION"))
        assertTrue(output.contains("Cookie:"))
    }

    @Test
    fun lineBreaksCannotForgeLogEntries() {
        val output = MusicLogSanitizer.sanitize("line1\nline2\tline3")
        assertFalse(output.contains('\n'))
        assertFalse(output.contains('\t'))
        assertTrue(output.contains("line1 line2 line3"))
    }

    @Test
    fun standaloneBearerTokenIsRedacted() {
        val output = MusicLogSanitizer.sanitize("Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig")
        assertEquals("Bearer <redacted>", output)
    }
}
