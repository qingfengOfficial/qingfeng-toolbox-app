package com.toolbox.allinone.filetools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageMetadataExtractorTest {

    private fun resourceBytes(name: String): ByteArray =
        requireNotNull(javaClass.classLoader?.getResourceAsStream(name)) { "missing $name" }.use { it.readBytes() }

    @Test
    fun jpegMetadataIncludesExifXmpAndComment() {
        val summary = ImageMetadataExtractor.extract(resourceBytes("metadata/sample.jpg"))
        assertEquals("JPEG", summary.format)
        assertTrue(summary.hasXmp)
        assertFalse(summary.hasIptc)
        assertFalse(summary.hasIcc)
        assertTrue("directories=${summary.directoryCount}", summary.directoryCount >= 5)
        assertTrue("tags=${summary.totalTags}", summary.totalTags >= 15)
        assertEquals(summary.totalTags, summary.items.size)
        assertFalse(summary.truncated)

        assertTrue(summary.items.any { it.directory == "XMP" && it.tagName == "xmp:CreatorTool" && it.value == "Qf XMP Tool" })
        assertTrue(summary.items.any { it.directory == "XMP" && it.tagName == "dc:description[1]" && it.value == "Qf XMP Description" })
        assertTrue(summary.items.any { it.tagName == "JPEG Comment" && it.value == "Qf metadata sample" })
        assertTrue(summary.items.any { it.directory == "EXIF 主图" && it.tagName == "Make" && it.value == "QfCam" })
        assertTrue(summary.items.any { it.tagName == "Image Description" && it.value == "Qingfeng sample" })
        assertEquals("XMP", summary.items.first().directory)
        assertTrue(summary.items.none { it.directory == "文件" || it.directory == "JPEG 编码表" })
        assertTrue(summary.items.all { !it.value.contains('\n') && it.value.length <= ImageMetadataExtractor.MAX_VALUE_LENGTH + 1 })
    }

    @Test
    fun pngTextValuesAreSanitizedAndTruncated() {
        val summary = ImageMetadataExtractor.extract(resourceBytes("metadata/sample.png"))
        assertEquals("PNG", summary.format)
        assertFalse(summary.hasXmp)
        assertFalse(summary.hasIptc)
        assertFalse(summary.hasIcc)
        assertTrue(summary.directoryCount >= 3)
        val comment = summary.items.firstOrNull { it.directory == "PNG 文本" && it.value.contains("Comment:") }
        assertEquals("Comment: line one line two", comment?.value)
        val longItem = summary.items.firstOrNull { it.directory == "PNG 文本" && it.value.startsWith("Long:") }
        assertTrue(longItem != null)
        assertTrue(longItem!!.value.endsWith("…"))
        assertEquals(ImageMetadataExtractor.MAX_VALUE_LENGTH + 1, longItem.value.length)
    }

    @Test
    fun emptyAndInvalidDataThrowReadableErrors() {
        val empty = assertThrows(IllegalArgumentException::class.java) { ImageMetadataExtractor.extract(ByteArray(0)) }
        assertEquals("图片数据为空", empty.message)
        val bad = assertThrows(IllegalArgumentException::class.java) {
            ImageMetadataExtractor.extract(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
        }
        assertEquals("无法解析图片元数据", bad.message)
        val streamSummary = ImageMetadataExtractor.extract(resourceBytes("metadata/sample.jpg").inputStream())
        assertEquals("JPEG", streamSummary.format)
    }
}
