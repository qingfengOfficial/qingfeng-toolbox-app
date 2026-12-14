package com.toolbox.allinone.core

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 持久化 SAF Uri 权限。
 *
 * 部分只读 provider 在同时申请 READ|WRITE 时会直接抛 SecurityException，
 * 导致连读权限都没有落下；这里按“原始 flags → 仅读 → 仅写”降级重试。
 */
object UriPermissionSupport {
    fun persist(context: Context, uri: Uri, requestedFlags: Int): Boolean {
        if (requestedFlags == 0) return false
        val read = requestedFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION
        val write = requestedFlags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val attempts = listOf(requestedFlags, read, write).filter { it != 0 }.distinct()
        for (flags in attempts) {
            if (runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }.isSuccess) {
                return true
            }
        }
        return false
    }
}
