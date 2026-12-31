package com.toolbox.allinone.filetools

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MtStyleAssetsTest {
    @Test
    fun localFolderShortcutsContainRootInternalAndCommonFolders() {
        val list = localStorageFolderShortcuts("/storage/emulated/0/")
        assertEquals(8, list.size)
        assertEquals("根目录", list[0].title)
        assertEquals("/", list[0].path)
        assertEquals("内部存储", list[1].title)
        assertEquals("/storage/emulated/0", list[1].path)
        assertEquals(LocalFolderKind.DOWNLOAD, list[2].kind)
        assertEquals("/storage/emulated/0/Download", list[2].path)
        assertTrue(list.all { it.id.isNotBlank() && it.badge.isNotBlank() })
        assertEquals(list.size, list.map { it.id }.distinct().size)
        assertEquals(LocalFolderKind.VIDEO, list.last().kind)
    }

    @Test
    fun storageStatsClampAndFormat() {
        assertEquals(0f, storageUsedFraction(0L, 0L), 0.0001f)
        assertEquals(0f, storageUsedFraction(100L, 200L), 0.0001f)
        assertEquals(1f, storageUsedFraction(100L, -5L), 0.0001f)
        val half = storageUsedFraction(1024L * 1024 * 1024, 512L * 1024 * 1024)
        assertEquals(0.5f, half, 0.0001f)
        val text = storageSummaryText(128L * 1024 * 1024 * 1024, 41_800_000_000L)
        assertTrue(text.contains("已用"))
        assertTrue(text.contains("共"))
        assertTrue(text.contains("可用"))
        assertTrue(storageSummaryText(0L, 0L).contains("无法读取"))
    }

    @Test
    fun mtPaletteMatchesLightAndDarkTokens() {
        val light = mtPalette(false)
        val dark = mtPalette(true)
        assertEquals(Color(0xFF303030), light.topBar)
        assertEquals(Color(0xFFFAFAFA), light.paper)
        assertEquals(Color(0xFF1E88E5), light.accent)
        assertTrue(dark.dark)
        assertEquals(Color(0xFF121212), dark.paper)
        assertEquals(Color(0xFF64B5F6), dark.accent)
    }

    @Test
    fun apkEntryKindsHaveBadgeGlyphAndColor() {
        for (kind in ApkEntryKind.entries) {
            assertTrue(apkKindBadge(kind).isNotBlank())
            assertTrue(apkKindGlyph(kind).name.isNotBlank())
        }
        assertEquals("SO", apkKindBadge(ApkEntryKind.NATIVE_LIB))
        assertEquals(MtColors.Red, apkKindColor(ApkEntryKind.SIGNATURE))
    }
}
