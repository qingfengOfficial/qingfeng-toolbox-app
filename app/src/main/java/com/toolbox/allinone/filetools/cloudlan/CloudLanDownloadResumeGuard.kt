package com.toolbox.allinone.filetools.cloudlan

/** Pure response checks for byte-range downloads; usable from standalone JVM smoke tests. */
internal object CloudLanDownloadResumeGuard {
    data class ContentRange(val start: Long, val end: Long, val total: Long)

    fun parseContentRange(value: String?): ContentRange {
        val match = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+)$", RegexOption.IGNORE_CASE)
            .matchEntire(value?.trim().orEmpty())
            ?: throw IllegalStateException("远端未返回有效的 Content-Range")
        val start = match.groupValues[1].toLongOrNull()
            ?: throw IllegalStateException("Content-Range 起始位置无效")
        val end = match.groupValues[2].toLongOrNull()
            ?: throw IllegalStateException("Content-Range 结束位置无效")
        val total = match.groupValues[3].toLongOrNull()
            ?: throw IllegalStateException("Content-Range 文件总长度无效")
        if (start < 0L || end < start || total <= end) {
            throw IllegalStateException("Content-Range 范围不合法")
        }
        return ContentRange(start, end, total)
    }

    fun validatePartialResponse(
        statusCode: Int,
        contentRangeHeader: String?,
        requestedOffset: Long,
        expectedTotalBytes: Long,
        responseLength: Long,
    ) {
        if (statusCode != 206) throw IllegalStateException("续传请求应返回 HTTP 206，实际为 $statusCode")
        val range = parseContentRange(contentRangeHeader)
        if (range.start != requestedOffset) {
            throw IllegalStateException("续传起点不匹配：请求 $requestedOffset，远端 ${range.start}")
        }
        if (range.total != expectedTotalBytes || range.end != expectedTotalBytes - 1L) {
            throw IllegalStateException("远端文件长度或范围已变化，请刷新目录后重试")
        }
        val expectedResponseBytes = expectedTotalBytes - requestedOffset
        if (responseLength >= 0L && responseLength != expectedResponseBytes) {
            throw IllegalStateException("续传响应长度不匹配：应为 $expectedResponseBytes，实际为 $responseLength")
        }
    }

    fun validateFullResponse(statusCode: Int, expectedTotalBytes: Long, responseLength: Long) {
        if (statusCode != 200) throw IllegalStateException("完整下载应返回 HTTP 200，实际为 $statusCode")
        if (responseLength >= 0L && responseLength != expectedTotalBytes) {
            throw IllegalStateException("文件大小已变化：目录记录 $expectedTotalBytes 字节，远端响应 $responseLength 字节")
        }
    }

    fun validateStoredPrefix(prefixBytes: Long, expectedTotalBytes: Long) {
        if (prefixBytes < 0L || prefixBytes > expectedTotalBytes) {
            throw IllegalStateException("本地续传检查点长度异常，已要求重新下载")
        }
    }
}
