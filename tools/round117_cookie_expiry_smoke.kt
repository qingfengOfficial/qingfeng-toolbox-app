package com.toolbox.allinone.reader

import java.time.Instant

fun main() {
    var passed = 0
    fun check(name: String, actual: Boolean) {
        check(actual) { "FAIL: $name" }
        println("PASS $name")
        passed++
    }
    val now = Instant.parse("2026-11-22T00:00:00Z").toEpochMilli()
    check(
        "RFC 1123 Expires is converted to remaining max-age",
        ReaderCookieExpiry.maxAgeFromExpires("SID=abc; Expires=Tue, 24 Nov 2026 00:00:00 GMT; Path=/", now) == 172800L,
    )
    check(
        "legacy hyphenated Expires date is supported",
        ReaderCookieExpiry.maxAgeFromExpires("SID=abc; Expires=Tue, 24-Nov-2026 00:00:00 GMT; Path=/", now) == 172800L,
    )
    check(
        "expired Expires value produces zero lifetime",
        ReaderCookieExpiry.maxAgeFromExpires("SID=abc; Expires=Sat, 21 Nov 2026 00:00:00 GMT", now) == 0L,
    )
    check("Max-Age is detected to take precedence", ReaderCookieExpiry.hasMaxAge("SID=abc; Max-Age=3600; Expires=Tue, 24 Nov 2026 00:00:00 GMT"))
    check("Expires-only headers are recognized", !ReaderCookieExpiry.hasMaxAge("SID=abc; Expires=Tue, 24 Nov 2026 00:00:00 GMT"))
    check("session cookie without expiry remains session scoped", ReaderCookieExpiry.maxAgeFromExpires("SID=abc; Path=/", now) == null)
    println("$passed/6 cookie expiry JVM checks passed")
}
