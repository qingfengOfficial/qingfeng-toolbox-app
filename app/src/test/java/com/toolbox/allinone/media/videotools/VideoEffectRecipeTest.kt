package com.toolbox.allinone.media.videotools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEffectRecipeTest {
    @Test
    fun buildPictureEffectFiltersFromPresetLevel() {
        val standard = VideoToolkitEngine.EffectLevel.STANDARD
        assertEquals("eq=brightness=0.160", VideoToolkitEngine.effectFilter(VideoToolkitEngine.Operation.BRIGHTEN, standard))
        assertEquals("eq=contrast=1.300", VideoToolkitEngine.effectFilter(VideoToolkitEngine.Operation.CONTRAST, standard))
        assertEquals("hqdn3d=1.000:1.000:3.000:3.000", VideoToolkitEngine.effectFilter(VideoToolkitEngine.Operation.DENOISE, standard))
        assertEquals(
            "eq=brightness=0.080",
            VideoToolkitEngine.effectFilter(VideoToolkitEngine.Operation.BRIGHTEN, VideoToolkitEngine.EffectLevel.LIGHT),
        )
    }

    @Test
    fun registersNewOperationsAndOutputNames() {
        val ops = VideoToolkitEngine.Operation.entries.map { it.name }
        assertTrue(ops.containsAll(listOf("BRIGHTEN", "CONTRAST", "DENOISE", "REVERSE")))
        val brighten = VideoToolkitEngine.Request(operation = VideoToolkitEngine.Operation.BRIGHTEN)
        assertTrue(brighten.outputFileName(timestamp = 1L).contains("brighten_standard"))
        val reverse = VideoToolkitEngine.Request(operation = VideoToolkitEngine.Operation.REVERSE)
        assertTrue(reverse.outputFileName(timestamp = 1L).contains("reversed"))
    }
}
