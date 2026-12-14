package com.toolbox.allinone.imageviewer

import android.net.Uri
import android.util.Base64

object ImageViewerRoute {
    const val pattern = "image_viewer/{payload}"
    private const val prefix = "image_viewer/"

    fun create(uri: Uri): String = prefix + Base64.encodeToString(
        uri.toString().toByteArray(Charsets.UTF_8),
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )

    fun decode(payload: String): Uri? = runCatching {
        Uri.parse(String(Base64.decode(payload, Base64.URL_SAFE), Charsets.UTF_8))
    }.getOrNull()
}
