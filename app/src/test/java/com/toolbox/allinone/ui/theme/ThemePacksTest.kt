package com.toolbox.allinone.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePacksTest {

    @Test
    fun packsAreUniqueAndHaveTwelveCuratedCombos() {
        assertEquals(12, ThemePacks.all.size)
        assertEquals(ThemePacks.all.size, ThemePacks.all.map { it.id }.toSet().size)
        assertEquals(ThemePacks.all.size, ThemePacks.all.map { it.name }.toSet().size)
        ThemePacks.all.forEach { pack ->
            assertEquals("引用了不存在的 id: ${pack.id}", pack, ThemePacks.byId(pack.id))
            assertTrue("副标题不能为空", pack.subtitle.isNotBlank())
        }
    }

    @Test
    fun packValuesStayInsideThemeProfileCodecWhitelist() {
        val styles = setOf("native", "glass", "ios", "voyage", "google")
        val modes = setOf("system", "on", "off")
        val navStyles = setOf("native", "glass", "capsule", "glass_capsule")
        val shapes = setOf("standard", "rounded", "square")
        val fonts = setOf("default", "sans", "serif", "mono")
        val presetIds = ThemePresets.map { it.id }.toSet()
        ThemePacks.all.forEach { pack ->
            assertTrue("${pack.id} 风格非法", pack.style in styles)
            assertTrue("${pack.id} 模式非法", pack.mode in modes)
            assertTrue("${pack.id} 导航非法", pack.navStyle in navStyles)
            assertTrue("${pack.id} 圆角非法", pack.shape in shapes)
            assertTrue("${pack.id} 字体非法", pack.fontFamily in fonts)
            assertEquals("${pack.id} 配色来源非法", "preset", pack.colorSource)
            assertTrue("${pack.id} 配色不存在: ${pack.accent}", pack.accent in presetIds)
            assertTrue("${pack.id} 玻璃强度越界", pack.glassStrength in 0f..2f)
            assertTrue("${pack.id} 动效速度越界", pack.motionScale in 0.7f..1.3f)
            assertTrue("${pack.id} 字体缩放越界", pack.fontScale in 0.85f..1.35f)
            assertEquals("${pack.id} 预览色必须不透明", 0xFF000000L, pack.previewPrimary and 0xFF000000L)
            assertEquals("${pack.id} 预览底色必须不透明", 0xFF000000L, pack.previewBackground and 0xFF000000L)
        }
    }

    @Test
    fun darkAndLightPacksAreBothOffered() {
        assertTrue(ThemePacks.all.any { it.mode == "on" })
        assertTrue(ThemePacks.all.any { it.mode == "off" })
        assertEquals(1, ThemePacks.all.count { it.amoled })
        assertNotNull(ThemePacks.byId("aurora_glass"))
        assertNotNull(ThemePacks.byId("paper_day"))
        assertNotNull(ThemePacks.byId("sakura_glass"))
        assertNotNull(ThemePacks.byId("ocean_ios"))
        assertNotNull(ThemePacks.byId("amber_google"))
        assertNotNull(ThemePacks.byId("violet_native"))
    }
}