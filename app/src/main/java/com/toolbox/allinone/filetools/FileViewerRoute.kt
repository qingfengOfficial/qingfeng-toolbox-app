package com.toolbox.allinone.filetools

import android.net.Uri
import android.util.Base64

object FileViewerRoute {
    const val pattern = "file_preview/{payload}"
    const val legacyPattern = "file_viewer/{payload}"
    private const val routePrefix = "file_preview/"

    fun create(uri: Uri): String = routePrefix + Base64.encodeToString(
        uri.toString().toByteArray(Charsets.UTF_8),
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
    )

    fun decode(payload: String): Uri? = runCatching {
        Uri.parse(String(Base64.decode(payload, Base64.URL_SAFE), Charsets.UTF_8))
    }.getOrNull()
}
