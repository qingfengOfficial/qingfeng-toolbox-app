package com.toolbox.allinone.imageviewer

/**
 * 图片查看的纯逻辑：比例、长图判定、文件名清洗、相册重名编号、索引循环、MIME 推断。
 * 不依赖 Android 框架，便于 JVM 单测。
 */
object ImageMeta {

    private val invalidChars = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    private val imageExtensions = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg"
    )

    fun isImageExtension(extension: String): Boolean =
        extension.trim().trimStart('.').lowercase() in imageExtensions

    fun isImageName(name: String?): Boolean =
        name != null && isImageExtension(extensionOf(name))

    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) return ""
        return name.substring(dot + 1).lowercase()
    }

    fun baseName(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0) name else name.substring(0, dot)
    }

    /** 4:3 / 16:9 这种最简比；比值过于极端时退回小数表示。 */
    fun aspectLabel(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return "未知"
        val g = gcd(width, height)
        val a = width / g
        val b = height / g
        if (a > 40 || b > 40) return String.format("%.2f:1", width.toFloat() / height.toFloat())
        return "$a:$b"
    }

    fun isLongImage(width: Int, height: Int): Boolean =
        width > 0 && height > 0 && height.toFloat() / width.toFloat() >= 3f

    fun isPanorama(width: Int, height: Int): Boolean =
        width > 0 && height > 0 && width.toFloat() / height.toFloat() >= 3f

    fun megapixels(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return "未知"
        val mp = width.toDouble() * height.toDouble() / 1_000_000.0
        return String.format("%.1f MP", mp)
    }

    /** 去掉路径分隔符与非法字符，保留扩展名；空名回落到 fallback。 */
    fun sanitizeName(name: String, fallback: String = "图片"): String {
        val cleaned = name.replace(invalidChars, "_").trim().trimStart('.')
        if (cleaned.isBlank()) return fallback
        return cleaned.take(96)
    }

    /** 存相册用文件名：attempt 0 原名，之后追加 -1、-2。 */
    fun galleryFileName(base: String, extension: String, attempt: Int): String {
        val safeBase = sanitizeName(base)
        val safeExt = sanitizeName(extension, fallback = "").lowercase().replace(".", "")
        val suffix = if (attempt <= 0) "" else "-$attempt"
        return if (safeExt.isBlank()) "$safeBase$suffix" else "$safeBase$suffix.$safeExt"
    }

    /** 前后翻页，越界循环。 */
    fun nextIndex(current: Int, delta: Int, size: Int): Int {
        if (size <= 0) return 0
        val raw = (current + delta) % size
        return if (raw < 0) raw + size else raw
    }

    fun mimeOf(extension: String): String = when (extension.trim().trimStart('.').lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "heic", "heif" -> "image/heic"
        "avif" -> "image/avif"
        "svg" -> "image/svg+xml"
        else -> "image/*"
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = if (a < 0) -a else a
        var y = if (b < 0) -b else b
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0) 1 else x
    }
}
