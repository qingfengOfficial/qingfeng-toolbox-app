package com.toolbox.allinone.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageStegoEngineTest {

    private fun pixels(count: Int): IntArray = IntArray(count) { index ->
        (0xFF shl 24) or ((index * 37 + 11) and 0xFFFFFF)
    }

    @Test
    fun roundTripHidesAndExtractsUtf8Text() {
        val source = pixels(600)
        val message = "清风工具箱 R67 图片隐写：你好，世界 🌿"
        val embedded = ImageStegoEngine.embedPixels(source, message)
        assertEquals(message, ImageStegoEngine.extractPixels(embedded))
    }

    @Test
    fun embeddingOnlyTouchesLowestRgbBitsAndKeepsAlpha() {
        val source = pixels(600)
        val embedded = ImageStegoEngine.embedPixels(source, "hello")
        for (index in source.indices) {
            val before = source[index]
            val after = embedded[index]
            assertEquals(0xFF, (after ushr 24) and 0xFF)
            for (shift in intArrayOf(16, 8, 0)) {
                val delta = ((after ushr shift) and 0xFF) - ((before ushr shift) and 0xFF)
                assertTrue("channel delta $delta out of range", delta in -1..1)
            }
        }
    }

    @Test
    fun rejectsTextLongerThanCapacity() {
        val source = pixels(120)
        val capacity = ImageStegoEngine.capacityBytes(source.size)
        assertTrue(capacity > 0)
        val error = assertThrows(IllegalArgumentException::class.java) {
            ImageStegoEngine.embedPixels(source, "长".repeat(capacity + 2))
        }
        assertTrue(error.message.orEmpty().contains("文字太长"))
    }

    @Test
    fun extractionRejectsPlainImageAndCorruptedHeader() {
        val plain = pixels(600)
        assertThrows(IllegalArgumentException::class.java) { ImageStegoEngine.extractPixels(plain) }

        val embedded = ImageStegoEngine.embedPixels(plain, "hidden")
        val corrupted = embedded.copyOf()
        corrupted[0] = corrupted[0] xor 1
        assertThrows(IllegalArgumentException::class.java) { ImageStegoEngine.extractPixels(corrupted) }
    }

    @Test
    fun tinyImageReportsCapacityError() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            ImageStegoEngine.embedPixels(IntArray(8), "x")
        }
        assertTrue(error.message.orEmpty().contains("尺寸太小"))
    }
}
