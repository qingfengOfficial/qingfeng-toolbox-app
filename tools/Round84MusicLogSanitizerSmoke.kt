package com.toolbox.allinone.media

fun main() {
    val cases = listOf(
        "Authorization: Bearer TOPSECRET" to "TOPSECRET",
        "authorization=Basic TOPSECRET2" to "TOPSECRET2",
        "api_key=KEYSECRET token=TOKENSECRET" to "KEYSECRET",
        "fetch https://example.test/path/secret?token=URLSECRET&sig=SIGSECRET" to "URLSECRET",
        "Cookie: sid=COOKIESECRET; other=HIDDEN" to "COOKIESECRET",
        "line1\nline2" to "\n",
    )
    cases.forEach { (input, secret) ->
        val output = MusicLogSanitizer.sanitize(input)
        check(!output.contains(secret)) { "sensitive value leaked: $output" }
        println("PASS | $output")
    }
}
