package com.toolbox.allinone.filetools

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MtFileBrowserUiTest {
    @Test
    fun storageShortFormatsCommonSizes() {
        assertEquals("0B", mtStorageShort(0L))
        assertEquals("512B", mtStorageShort(512L))
        assertEquals("1K", mtStorageShort(1024L))
        assertEquals("1.0M", mtStorageShort(1024L * 1024L))
        assertEquals("1.00G", mtStorageShort(1024L * 1024L * 1024L))
    }

    @Test
    fun fileVisualMatchesMtTypeTiles() {
        assertEquals(Color(0xFF252525), mtFileVisual("Download", true).tile)
        assertEquals(Color(0xFF3F5FB0), mtFileVisual("notes.txt", false).tile)
        assertEquals(Color(0xFF7B5448), mtFileVisual("backup.zip", false).tile)
        assertEquals(Color(0xFF2E7D32), mtFileVisual("app.apk", false).tile)
        assertEquals(Color(0xFF7B3FA0), mtFileVisual("cover.PNG", false).tile)
        assertEquals(Color(0xFF00838F), mtFileVisual("song.flac", false).tile)
        assertEquals(Color(0xFF616161), mtFileVisual("unknown.xyz", false).tile)
        assertNotNull(mtFileVisual("notes.txt", false).icon)
    }

    @Test
    fun timeTextHandlesUnknownTimestamp() {
        assertEquals("时间未知", mtTimeText(0L))
    }

    @Test
    fun paneTitleAndSummaryHandleNullDirectory() {
        val empty = PaneState(root = null, current = null)
        assertEquals("存储根目录", mtPaneTitle(empty))
        assertEquals("文件夹: 0 文件: 0", mtPaneSummary(empty, 0L, 0L))
        assertEquals("文件夹: 0 文件: 0 储存: 1.00G/2.00G", mtPaneSummary(empty, 2L * 1024 * 1024 * 1024, 1024L * 1024 * 1024))
    }
}
