package com.toolbox.allinone.filetools.panresolver

import java.net.URLEncoder

/** URI contract used to pass share links to the embedded YunX resolver Activity. */
object YunXCompanionContract {
    const val PACKAGE_NAME = "com.toolbox.allinone"

    fun buildResolveUri(rawInput: String, extractionCode: String? = null): String {
        val input = rawInput.trim()
        require(input.isNotEmpty()) { "分享内容不能为空" }
        val encodedInput = URLEncoder.encode(input, Charsets.UTF_8.name())
        val code = extractionCode?.trim().orEmpty()
        val suffix = if (code.isBlank()) "" else "&pwd=${URLEncoder.encode(code, Charsets.UTF_8.name())}"
        return "yunx://resolve?url=$encodedInput$suffix"
    }
}
