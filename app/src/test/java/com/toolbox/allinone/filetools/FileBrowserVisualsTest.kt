package com.toolbox.allinone.filetools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileBrowserVisualsTest {

    @Test
    fun classifiesCommonFileTypesByExtension() {
        assertEquals(BrowserFileCategory.DIRECTORY, classifyBrowserFile("Download", isDir = true))
        assertEquals(BrowserFileCategory.IMAGE, classifyBrowserFile("IMG_001.JPG", isDir = false))
        assertEquals(BrowserFileCategory.VIDEO, classifyBrowserFile("movie.mkv", isDir = false))
        assertEquals(BrowserFileCategory.AUDIO, classifyBrowserFile("song.flac", isDir = false))
        assertEquals(BrowserFileCategory.ARCHIVE, classifyBrowserFile("backup.tar.gz", isDir = false))
        assertEquals(BrowserFileCategory.APK, classifyBrowserFile("app-release.apk", isDir = false))
        assertEquals(BrowserFileCategory.DOCUMENT, classifyBrowserFile("说明.pdf", isDir = false))
        assertEquals(BrowserFileCategory.CODE, classifyBrowserFile("Screen.kt", isDir = false))
        assertEquals(BrowserFileCategory.FONT, classifyBrowserFile("font.woff2", isDir = false))
        assertEquals(BrowserFileCategory.OTHER, classifyBrowserFile("no_extension", isDir = false))
        assertEquals(BrowserFileCategory.OTHER, classifyBrowserFile(null, isDir = false))
    }

    @Test
    fun bookmarksRoundTripSanitizesAndDeduplicates() {
        val encoded = encodeBrowserBookmarks(
            listOf(
                BrowserBookmark("file:///storage/emulated/0/Download", "下载\t目录\n名"),
                BrowserBookmark("file:///storage/emulated/0/Download", "重复项"),
                BrowserBookmark("content://tree/primary%3ADocuments", "   "),
                BrowserBookmark("", "空地址"),
            )
        )
        val lines = encoded.lines()
        assertEquals(2, lines.size)
        assertEquals("file:///storage/emulated/0/Download\t下载 目录 名", lines[0])
        assertEquals("content://tree/primary%3ADocuments\t未命名目录", lines[1])

        val decoded = decodeBrowserBookmarks(encoded)
        assertEquals(2, decoded.size)
        assertEquals("下载 目录 名", decoded[0].name)
        assertEquals("未命名目录", decoded[1].name)
    }

    @Test
    fun bookmarksDecodeRejectsMalformedAndCapsSize() {
        assertTrue(decodeBrowserBookmarks(null).isEmpty())
        assertTrue(decodeBrowserBookmarks("").isEmpty())
        assertTrue(decodeBrowserBookmarks("no-tab-line").isEmpty())
        assertEquals("未命名目录", decodeBrowserBookmarks("file:///a\t").first().name)

        val many = (1..80).joinToString("\n") { "file:///dir$it\t目录$it" }
        assertEquals(50, decodeBrowserBookmarks(many).size)
    }

    @Test
    fun bottomInsetCyclesAndLabels() {
        assertEquals(listOf(0, 8, 16, 24), BrowserBottomInsetOptions)
        assertEquals(8, cycleBrowserBottomInset(0))
        assertEquals(16, cycleBrowserBottomInset(8))
        assertEquals(24, cycleBrowserBottomInset(16))
        assertEquals(0, cycleBrowserBottomInset(24))
        assertEquals(0, cycleBrowserBottomInset(999))
        assertEquals("无留白", browserBottomInsetLabel(0))
        assertEquals("加宽 16dp", browserBottomInsetLabel(16))
        assertNull(BrowserBottomInsetOptions.firstOrNull { it < 0 })
    }
}