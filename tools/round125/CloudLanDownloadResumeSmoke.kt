package com.toolbox.allinone.filetools.cloudlan

import java.io.File

fun main() {
    var passed = 0
    fun pass(name: String, block: () -> Unit) {
        block()
        println("PASS: $name")
        passed++
    }
    fun fail(name: String, block: () -> Unit) {
        check(runCatching(block).isFailure) { "Expected failure: $name" }
        println("PASS: $name")
        passed++
    }

    pass("valid byte range is parsed") {
        val range = CloudLanDownloadResumeGuard.parseContentRange("bytes 128-255/256")
        check(range.start == 128L && range.end == 255L && range.total == 256L)
    }
    pass("partial response requires exact requested offset and total") {
        CloudLanDownloadResumeGuard.validatePartialResponse(206, "bytes 128-255/256", 128L, 256L, 128L)
    }
    pass("full response accepts exact known length") {
        CloudLanDownloadResumeGuard.validateFullResponse(200, 256L, 256L)
    }
    fail("malformed Content-Range is rejected") {
        CloudLanDownloadResumeGuard.parseContentRange("bytes 128-255/*")
    }
    fail("partial response with wrong start is rejected") {
        CloudLanDownloadResumeGuard.validatePartialResponse(206, "bytes 127-255/256", 128L, 256L, 129L)
    }
    fail("partial response with changed total is rejected") {
        CloudLanDownloadResumeGuard.validatePartialResponse(206, "bytes 128-255/300", 128L, 256L, 128L)
    }
    fail("range status other than 206 is rejected") {
        CloudLanDownloadResumeGuard.validatePartialResponse(200, "bytes 128-255/256", 128L, 256L, 128L)
    }
    fail("full response with changed length is rejected") {
        CloudLanDownloadResumeGuard.validateFullResponse(200, 256L, 255L)
    }

    val root = java.nio.file.Files.createTempDirectory("qf-cloudlan-resume-").toFile()
    try {
        val store = CloudLanDownloadResumeStore(root)
        val key = "192.168.1.10:4567|certificate-pin|node-abc"
        val digest = "a".repeat(64)
        val checkpoint = store.open(key, 256L, 1234L)
        checkpoint.dataFile.writeBytes(ByteArray(128) { it.toByte() })
        store.recordDigest(checkpoint, digest)
        pass("checkpoint stores only app-private transfer metadata and digest") {
            check(checkpoint.metadataFile.isFile)
            val metadataText = checkpoint.metadataFile.readText()
            check(metadataText.contains(digest))
            check(!metadataText.contains("certificate-pin"))
            check(!metadataText.contains("token"))
        }
        pass("matching checkpoint survives store recreation") {
            val restarted = CloudLanDownloadResumeStore(root)
            check(restarted.resumableBytes(key, 256L, 1234L) == 128L)
            val reopened = restarted.open(key, 256L, 1234L)
            check(reopened.sha256 == digest)
        }
        pass("modified-time mismatch invalidates stale checkpoint") {
            check(store.resumableBytes(key, 256L, 9999L) == 0L)
            store.open(key, 256L, 9999L)
            check(!checkpoint.dataFile.exists())
        }
        pass("checkpoint is isolated by peer and node identity") {
            val other = store.open("192.168.1.11:4567|certificate-pin|node-abc", 256L, 1234L)
            check(other.dataFile != checkpoint.dataFile)
        }
        pass("store trims older checkpoints before adding a sixth") {
            val bounded = CloudLanDownloadResumeStore(root)
            repeat(5) { index ->
                val item = bounded.open("peer-$index|node", 32L, index.toLong())
                item.dataFile.writeBytes(ByteArray(8) { index.toByte() })
                bounded.recordDigest(item, "b".repeat(64))
            }
            val next = bounded.open("peer-new|node", 32L, 99L)
            next.dataFile.writeBytes(ByteArray(8) { 99 })
            bounded.recordDigest(next, "c".repeat(64))
            val metadataCount = root.listFiles { file -> file.name.endsWith(".meta") }?.size ?: 0
            check(metadataCount == 5) { "expected 5 checkpoints, got $metadataCount" }
        }
    } finally {
        root.deleteRecursively()
    }
    println("RESULT: $passed/13 Kotlin/JVM resume checks passed")
}
