package com.toolbox.allinone.filetools.cloudlan

fun main() {
    var passed = 0
    fun expectPass(name: String, block: () -> Unit) {
        block()
        println("PASS: $name")
        passed++
    }
    fun expectFail(name: String, block: () -> Unit) {
        val failed = runCatching(block).isFailure
        check(failed) { "Expected failure: $name" }
        println("PASS: $name")
        passed++
    }

    expectPass("matching directory and HTTP sizes") {
        CloudLanDownloadLengthGuard.validateMetadata(128L, 128L)
        CloudLanDownloadLengthGuard.validateReceived(128L, 128L, 128L)
    }
    expectPass("zero-byte file") {
        CloudLanDownloadLengthGuard.validateMetadata(0L, 0L)
        CloudLanDownloadLengthGuard.validateReceived(0L, 0L, 0L)
    }
    expectPass("unknown provider size with known HTTP length") {
        CloudLanDownloadLengthGuard.validateMetadata(-1L, 64L)
        CloudLanDownloadLengthGuard.validateReceived(-1L, 64L, 64L)
    }
    expectPass("unknown directory and HTTP lengths") {
        CloudLanDownloadLengthGuard.validateMetadata(-1L, -1L)
        CloudLanDownloadLengthGuard.validateReceived(-1L, -1L, 37L)
    }
    expectFail("file changed after directory listing") {
        CloudLanDownloadLengthGuard.validateMetadata(100L, 120L)
    }
    expectFail("truncated stream against directory metadata") {
        CloudLanDownloadLengthGuard.validateReceived(100L, -1L, 99L)
    }
    expectFail("truncated stream against HTTP response length") {
        CloudLanDownloadLengthGuard.validateReceived(-1L, 100L, 99L)
    }
    expectFail("oversized stream") {
        CloudLanDownloadLengthGuard.validateReceived(100L, 100L, 101L)
    }
    println("RESULT: $passed/8 Kotlin/JVM checks passed")
}
