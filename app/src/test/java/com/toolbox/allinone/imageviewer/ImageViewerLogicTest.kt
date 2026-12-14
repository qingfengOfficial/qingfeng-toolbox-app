package com.toolbox.allinone.imageviewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageViewerLogicTest {

    @Test
    fun commonAspectRatiosAreReduced() {
        assertEquals("4:3", ImageMeta.aspectLabel(4032, 3024))
        assertEquals("16:9", ImageMeta.aspectLabel(1920, 1080))
        assertEquals("1:1", ImageMeta.aspectLabel(1000, 1000))
        assertEquals("未知", ImageMeta.aspectLabel(0, 100))
    }

    @Test
    fun extremeAspectFallsBackToDecimal() {
        val label = ImageMeta.aspectLabel(10000, 137)
        assertTrue("应退回小数表示，实际 $label", label.contains(":1") && label.contains("."))
    }

    @Test
    fun longAndPanoramaDetection() {
        assertTrue(ImageMeta.isLongImage(1080, 4000))
        assertFalse(ImageMeta.isLongImage(1080, 1920))
        assertTrue(ImageMeta.isPanorama(4000, 1080))
        assertFalse(ImageMeta.isPanorama(1920, 1080))
        assertFalse(ImageMeta.isLongImage(0, 0))
    }

    @Test
    fun megapixelsRoundsToOneDecimal() {
        assertEquals("12.2 MP", ImageMeta.megapixels(4032, 3024))
        assertEquals("未知", ImageMeta.megapixels(-1, 10))
    }

    @Test
    fun extensionsAndNamesAreRecognized() {
        assertTrue(ImageMeta.isImageExtension("JPG"))
        assertTrue(ImageMeta.isImageExtension(".png"))
        assertTrue(ImageMeta.isImageName("旅行 2026.webp"))
        assertFalse(ImageMeta.isImageName("歌曲.mp3"))
        assertFalse(ImageMeta.isImageName(null))
        assertEquals("jpg", ImageMeta.extensionOf("a.JPG"))
        assertEquals("", ImageMeta.extensionOf("无扩展名"))
        assertEquals("旅行", ImageMeta.baseName("旅行.png"))
    }

    @Test
    fun sanitizeStripsIllegalCharacters() {
        assertEquals("a_b_c_.png", ImageMeta.sanitizeName("a/b:c?.png"))
        assertEquals("图片", ImageMeta.sanitizeName("   "))
        assertEquals("图片", ImageMeta.sanitizeName("...."))
    }

    @Test
    fun galleryNamesAvoidOverwrite() {
        assertEquals("照片.png", ImageMeta.galleryFileName("照片", "png", 0))
        assertEquals("照片-1.png", ImageMeta.galleryFileName("照片", "png", 1))
        assertEquals("照片-3.png", ImageMeta.galleryFileName("照片", ".PNG", 3))
        assertEquals("照片", ImageMeta.galleryFileName("照片", "", 0))
    }

    @Test
    fun indexWrapsAroundBothDirections() {
        assertEquals(1, ImageMeta.nextIndex(0, 1, 3))
        assertEquals(0, ImageMeta.nextIndex(2, 1, 3))
        assertEquals(2, ImageMeta.nextIndex(0, -1, 3))
        assertEquals(0, ImageMeta.nextIndex(0, 0, 0))
        assertEquals(2, ImageMeta.nextIndex(5, 3, 3))
    }

    @Test
    fun mimeMappingCoversCommonFormats() {
        assertEquals("image/jpeg", ImageMeta.mimeOf("JPG"))
        assertEquals("image/png", ImageMeta.mimeOf("png"))
        assertEquals("image/webp", ImageMeta.mimeOf(".webp"))
        assertEquals("image/heic", ImageMeta.mimeOf("heic"))
        assertEquals("image/svg+xml", ImageMeta.mimeOf("svg"))
        assertEquals("image/*", ImageMeta.mimeOf("unknown"))
    }
}
