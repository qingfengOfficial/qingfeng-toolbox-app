package com.toolbox.allinone.filetools.panresolver

import com.yunx.app.data.network.ShareLinkParser
import com.yunx.app.data.network.SharePlatform

/** Cloud-drive source recognition is delegated to YunX's parser to prevent UI/parser drift. */
enum class PanPlatform(val displayName: String) {
    QUARK("夸克网盘"),
    UC("UC 网盘"),
    XUNLEI("迅雷网盘"),
    BAIDU("百度网盘"),
    C139("和彩云"),
    PAN123("123 云盘"),
    PAN115("115 网盘"),
    GUANGYA("光鸭云盘"),
    ILANZOU("蓝奏云优享版"),
    LANZOU("蓝奏云"),
}

data class DetectedPanShare(
    val platform: PanPlatform,
    val url: String,
    val extractionCode: String? = null,
)

/**
 * Share-format recognition remains delegated to YunX, the single source of truth for supported
 * share formats and extraction-code parsing. The detector is used by entry points and tests;
 * actual parsing stays inside the embedded YunX resolver workflow.
 */
object PanShareDetector {
    private val urlPattern = Regex("""https?://[^\s]+""", RegexOption.IGNORE_CASE)

    fun detect(input: String): DetectedPanShare? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val parsed = ShareLinkParser.parse(trimmed) ?: return null
        val platform = when (parsed.platform) {
            SharePlatform.QUARK -> PanPlatform.QUARK
            SharePlatform.UC -> PanPlatform.UC
            SharePlatform.XUNLEI -> PanPlatform.XUNLEI
            SharePlatform.BAIDU -> PanPlatform.BAIDU
            SharePlatform.C139 -> PanPlatform.C139
            SharePlatform.PAN123 -> PanPlatform.PAN123
            SharePlatform.PAN115 -> PanPlatform.PAN115
            SharePlatform.GUANGYA -> PanPlatform.GUANGYA
            SharePlatform.ILANZOU -> PanPlatform.ILANZOU
            SharePlatform.LANZOU -> PanPlatform.LANZOU
            SharePlatform.GITHUB -> return null
        }
        val url = urlPattern.find(trimmed)?.value
            ?.trimEnd('。', '，', ',', '；', ';', ')', ']', '}', '"', '\'')
            ?: return null

        return DetectedPanShare(platform, url, parsed.pwd)
    }
}
