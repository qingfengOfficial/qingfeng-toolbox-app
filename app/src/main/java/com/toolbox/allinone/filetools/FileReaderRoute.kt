package com.toolbox.allinone.filetools

import android.net.Uri
import android.util.Base64

/** Explicit reader entry route; FilePreviewScreen supplies the actual reader UI. */
object FileReaderRoute {
    private const val prefix = "file_reader/"
    val pattern: String = "${prefix}{payload}"

    fun create(uri: Uri): String = prefix + Base64.encodeToString(
        uri.toString().toByteArray(Charsets.UTF_8),
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
    )

    fun decode(payload: String): Uri? = runCatching {
        Uri.parse(String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8))
    }.getOrNull()
}
