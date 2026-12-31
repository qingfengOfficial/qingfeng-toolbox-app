package com.toolbox.allinone.filetools

import com.drew.imaging.ImageMetadataReader
import com.drew.metadata.Tag
import com.drew.metadata.xmp.XmpDirectory
import java.io.ByteArrayInputStream
import java.io.InputStream

data class ImageMetadataItem(
    val directory: String,
    val tagName: String,
    val value: String,
)

data class ImageMetadataSummary(
    val format: String,
    val colorSpace: String,
    val iccDescription: String,
    val directoryCount: Int,
    val totalTags: Int,
    val hasXmp: Boolean,
    val hasIptc: Boolean,
    val hasIcc: Boolean,
    val items: List<ImageMetadataItem>,
    val truncated: Boolean,
)

/**
 * 读取图片里的 EXIF、XMP、IPTC、ICC 等元数据，用于图片信息页的只读补充展示。
 * 纯 JVM 实现，不依赖 Android 框架。
 */
object ImageMetadataExtractor {
    const val MAX_ITEMS = 80
    const val MAX_VALUE_LENGTH = 180

    private val excludedDirectories = setOf("File", "Huffman")

    private data class ScoredItem(
        val priority: Int,
        val item: ImageMetadataItem,
    )

    fun extract(bytes: ByteArray): ImageMetadataSummary {
        if (bytes.isEmpty()) throw IllegalArgumentException("图片数据为空")
        val metadata = try {
            ImageMetadataReader.readMetadata(ByteArrayInputStream(bytes))
        } catch (e: Exception) {
            throw IllegalArgumentException("无法解析图片元数据", e)
        }

        val rawItems = mutableListOf<ScoredItem>()
        var format = ""
        var colorSpace = ""
        var iccDescription = ""
        var hasXmp = false
        var hasIptc = false
        var hasIcc = false
        var activeDirectories = 0
        var totalTags = 0

        for (directory in metadata.directories) {
            val rawName = directory.name ?: continue
            if (rawName in excludedDirectories) continue
            val displayName = displayDirectory(rawName)
            if (directory is XmpDirectory) {
                val props = directory.xmpProperties.orEmpty().entries.sortedBy { it.key }
                var added = 0
                for ((key, rawValue) in props) {
                    val value = sanitize(rawValue)
                    if (value.isEmpty()) continue
                    hasXmp = true
                    rawItems += ScoredItem(priorityOf(rawName), ImageMetadataItem(displayName, key, value))
                    totalTags++
                    added++
                }
                if (added > 0) activeDirectories++
                continue
            }

            var added = 0
            for (tag in directory.tags) {
                val value = sanitize(tag.description)
                if (value.isEmpty()) continue
                val tagName = safeTagName(tag)
                if (rawName == "File Type" && tagName == "Detected File Type Name") {
                    format = value
                }
                if (tagName == "Color Space") {
                    if (colorSpace.isEmpty()) colorSpace = value
                }
                if (rawName == "ICC Profile" && tagName == "Profile Description") {
                    iccDescription = value
                }
                rawItems += ScoredItem(priorityOf(rawName), ImageMetadataItem(displayName, tagName, value))
                totalTags++
                added++
            }
            if (added > 0) {
                activeDirectories++
                if (rawName == "ICC Profile") hasIcc = true
                if (rawName.startsWith("IPTC")) hasIptc = true
            }
        }

        // ICC 色彩空间比 EXIF 的 Color Space 更准确，先读 ICC 的值。
        val iccColorSpace = rawItems.firstOrNull {
            it.item.directory == displayDirectory("ICC Profile") && it.item.tagName == "Color Space"
        }?.item?.value
        if (!iccColorSpace.isNullOrBlank()) colorSpace = iccColorSpace

        val sorted = rawItems.sortedBy { it.priority }
        val items = sorted.take(MAX_ITEMS).map { it.item }

        return ImageMetadataSummary(
            format = format.ifBlank { "未知" },
            colorSpace = colorSpace,
            iccDescription = iccDescription,
            directoryCount = activeDirectories,
            totalTags = totalTags,
            hasXmp = hasXmp,
            hasIptc = hasIptc,
            hasIcc = hasIcc,
            items = items,
            truncated = totalTags > items.size,
        )
    }

    fun extract(input: InputStream): ImageMetadataSummary = extract(input.readBytes())

    private fun priorityOf(rawDirectory: String): Int = when (rawDirectory) {
        "XMP" -> 0
        "IPTC" -> 1
        "ICC Profile" -> 2
        "Exif IFD0", "Exif SubIFD", "Exif GPS", "GPS" -> 3
        "File Type", "JpegComment", "JPEG", "PNG-IHDR", "PNG-tEXt", "WebP", "GIF", "BMP" -> 4
        else -> 5
    }

    private fun displayDirectory(rawName: String): String = when (rawName) {
        "Exif IFD0" -> "EXIF 主图"
        "Exif SubIFD" -> "EXIF 子项"
        "Exif Thumbnail" -> "EXIF 缩略图"
        "Exif GPS", "GPS" -> "GPS"
        "JpegComment" -> "JPEG 注释"
        "File Type" -> "文件类型"
        "ICC Profile" -> "ICC 色彩配置"
        "JFIF" -> "JFIF"
        "JPEG" -> "JPEG 帧信息"
        "PNG-IHDR" -> "PNG 头信息"
        "PNG-tEXt" -> "PNG 文本"
        else -> rawName
    }

    private fun safeTagName(tag: Tag): String = try {
        tag.tagName?.takeIf { it.isNotBlank() } ?: "#${tag.tagTypeHex}"
    } catch (e: Exception) {
        "#${tag.tagType}"
    }

    private fun sanitize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val collapsed = raw.replace(Regex("\\s+"), " ").trim()
        return if (collapsed.length > MAX_VALUE_LENGTH) {
            collapsed.take(MAX_VALUE_LENGTH).trimEnd() + "…"
        } else {
            collapsed
        }
    }
}
