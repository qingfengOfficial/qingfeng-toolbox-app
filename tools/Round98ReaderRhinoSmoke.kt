package com.toolbox.allinone.reader

/** JVM-only smoke checks for Reader Rhino source/book-session isolation. */
fun main() {
    val sourceA = ReaderRhinoEngine()
    val sourceB = ReaderRhinoEngine()
    val checks = mutableListOf<Pair<String, Boolean>>()
    try {
        checks += "standalone expression JS + key binding" to (sourceA.evaluate("'ok-' + key", key = "reader") == "ok-reader")
        sourceA.put("probe", "plain-text")
        checks += "java.put/getString string bridge" to (sourceA.evaluate("java.getString('probe')") == "plain-text")
        checks += "source session isolation" to (sourceB.get("probe") == null)
        checks += "JSON object return" to (sourceA.evaluate("({name:'book', count:2})") == "{\"name\":\"book\",\"count\":2}")
        checks += "Reader bridge injection" to (sourceA.evaluate("typeof java.getString === 'function'") == "true")
        checks += "loopback AJAX denied" to (sourceA.ajax("http://127.0.0.1/") == null)
        checks += "uppercase @JS prefix is stripped and executed" to (sourceA.applyJsRule("@JS: result.toUpperCase()", result = "reader") == "READER")
        checks += "uppercase XML JS wrapper is stripped" to (sourceA.stripJsPrefix("<JS> result + '-ok' </JS>") == "result + '-ok'")
        checks += "GBK AJAX response charset is respected" to (sourceA.decodeReaderResponse("中文书源".toByteArray(java.nio.charset.Charset.forName("GBK")), "text/html; charset=GBK") == "中文书源")
        checks += "UTF-8 BOM is removed before decoding" to (sourceA.decodeReaderResponse(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "hello".toByteArray(), "text/plain") == "hello")

        sourceA.activateBookSession("book-A")
        sourceA.put("bookOnly", "A-value")
        checks += "book A stores its own variables" to (sourceA.get("bookOnly") == "A-value")
        sourceA.activateBookSession("book-B")
        checks += "book B cannot read book A variables" to (sourceA.get("bookOnly") == null)
        sourceA.put("bookOnly", "B-value")
        sourceA.activateBookSession("book-A")
        checks += "switching back restores book A variables" to (sourceA.get("bookOnly") == "A-value")
        sourceA.activateBookSession("search-row")
        sourceA.put("rowSeed", "seed-value")
        sourceA.rekeyActiveBookSession("book-C")
        checks += "search row variables migrate to canonical book session" to (sourceA.get("rowSeed") == "seed-value")
        sourceA.deactivateBookSession()
        sourceA.put("sourceFallback", "source-value")
        sourceA.activateBookSession("book-C")
        checks += "source fallback is visible without merging book values" to (sourceA.get("sourceFallback") == "source-value" && sourceA.get("bookOnly") == null)
        sourceA.deactivateBookSession()
        sourceA.setCookie("https://example.test", "sid=abc")
        sourceA.put("transientSearch", "discard-me")
        sourceA.clearSourceSession()
        checks += "new search clears transient state but preserves cookie jar" to (sourceA.get("transientSearch") == null && sourceA.getCookie("https://example.test") == "sid=abc")
        sourceA.activateBookSession("book-B")
        checks += "cookie jar remains source scoped across books" to (sourceA.getCookie("https://example.test") == "sid=abc")
        checks += "cookie jar does not cross source instances" to (sourceB.getCookie("https://example.test").isBlank())
    } finally {
        sourceA.close()
        sourceB.close()
    }
    checks.forEach { (name, ok) -> println("${if (ok) "PASS" else "FAIL"} $name") }
    check(checks.all { it.second }) { "${checks.count { it.second }}/${checks.size} Reader Rhino JVM smoke assertions passed" }
    println("${checks.size}/${checks.size} Reader Rhino JVM smoke checks passed")
}
