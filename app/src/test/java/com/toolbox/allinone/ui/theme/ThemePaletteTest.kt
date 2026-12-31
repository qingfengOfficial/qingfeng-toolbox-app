package com.toolbox.allinone.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {

    @Test
    fun paletteHasFifteenStandardAndThreeSoftPresets() {
        assertEquals(18, ThemePresets.size)
        assertEquals(15, themePresetsFor(ThemePaletteGroup.STANDARD).size)
        assertEquals(3, themePresetsFor(ThemePaletteGroup.SOFT).size)
        assertEquals("标准配色", ThemePaletteGroup.STANDARD.label)
        assertEquals("柔和取色", ThemePaletteGroup.SOFT.label)
    }

    @Test
    fun paletteIdsAndNamesAreUniqueAndLegacyPresetsRemain() {
        assertEquals(18, ThemePresets.map { it.id }.toSet().size)
        assertEquals(18, ThemePresets.map { it.name }.toSet().size)
        val legacyIds = listOf("cyan", "blue", "green", "purple", "orange", "red", "pink", "slate")
        legacyIds.forEach { id ->
            assertTrue("缺少旧版配色 id: $id", ThemePresets.any { it.id == id })
        }
        assertTrue(ThemePresets.first { it.id == "cyan" }.name == "清风青")
    }

    @Test
    fun softPalettesUseLowSaturationColors() {
        themePresetsFor(ThemePaletteGroup.SOFT).forEach { preset ->
            val alpha = preset.color.alpha
            val green = preset.color.green
            val red = preset.color.red
            val blue = preset.color.blue
            assertEquals(1f, alpha, 0.001f)
            val max = maxOf(red, green, blue)
            val min = minOf(red, green, blue)
            val saturation = if (max <= 0f) 0f else (max - min) / max
            assertTrue("${preset.name} 应为低饱和色", saturation < 0.42f)
        }
    }
}