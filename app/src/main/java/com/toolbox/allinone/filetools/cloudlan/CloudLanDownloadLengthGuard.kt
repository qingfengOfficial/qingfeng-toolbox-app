package com.toolbox.allinone.filetools.cloudlan

/** Pure length-consistency checks shared by the HTTP client and JVM smoke tests. */
internal object CloudLanDownloadLengthGuard {
    fun validateMetadata(expectedBytes: Long, responseLength: Long) {
        if (expectedBytes >= 0L && responseLength >= 0L && responseLength != expectedBytes) {
            throw IllegalStateException(
                "文件大小已变化：目录记录 ${expectedBytes} 字节，远端响应 ${responseLength} 字节，请刷新目录后重试"
            )
        }
    }

    fun validateReceived(expectedBytes: Long, responseLength: Long, receivedBytes: Long) {
        if (expectedBytes >= 0L && receivedBytes != expectedBytes) {
            throw IllegalStateException(
                "文件传输不完整：应接收 ${expectedBytes} 字节，实际接收 ${receivedBytes} 字节"
            )
        }
        if (responseLength >= 0L && receivedBytes != responseLength) {
            throw IllegalStateException(
                "HTTP 数据长度不匹配：声明 ${responseLength} 字节，实际接收 ${receivedBytes} 字节"
            )
        }
    }
}
