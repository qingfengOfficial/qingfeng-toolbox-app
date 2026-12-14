package com.toolbox.allinone.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoShortDramaPayloadTest {
    private fun episode(index: Int, url: String = "https://cdn.example.com/$index.m3u8") =
        VideoCmsEpisode(index = index, title = "第${index}集", url = url)

    @Test
    fun roundTripsMultiLinePlaylist() {
        val lines = listOf(
            VideoCmsLine("线路 A", listOf(episode(1), episode(2))),
            VideoCmsLine("线路 B", listOf(episode(1, "https://backup.example.com/1.m3u8"), episode(2))),
        )

        val payload = encodeShortDramaPlaylist(lines, activeLine = 1)
        val decoded = decodeShortDramaPlaylist(payload)

        assertEquals(2, decoded.lines.size)
        assertEquals(1, decoded.activeLine)
        assertEquals("线路 A", decoded.lines[0].name)
        assertEquals("线路 B", decoded.lines[1].name)
        assertEquals(2, decoded.lines[1].episodes.size)
        assertTrue(decoded.lines[1].episodes[0].url.startsWith("https://backup.example.com/"))
    }

    @Test
    fun dropsNonHttpLinksAndEmptyLines() {
        val lines = listOf(
            VideoCmsLine("坏线路", listOf(episode(1, "ftp://example.com/a.mp4"))),
            VideoCmsLine("好线路", listOf(episode(1), episode(2, "/relative/path.mp4"))),
        )

        val decoded = decodeShortDramaPlaylist(encodeShortDramaPlaylist(lines, 0))

        assertEquals(1, decoded.lines.size)
        assertEquals("好线路", decoded.lines[0].name)
        assertEquals(1, decoded.lines[0].episodes.size)
        assertEquals(0, decoded.activeLine)
    }

    @Test
    fun readsLegacyArrayPayload() {
        val legacy = encodeShortDramaPayload(listOf(episode(1), episode(2)))

        val decoded = decodeShortDramaPlaylist(legacy)

        assertEquals(1, decoded.lines.size)
        assertEquals(2, decoded.lines[0].episodes.size)
        assertEquals("线路 1", decoded.lines[0].name)
    }

    @Test
    fun clampsActiveLineIntoRange() {
        val lines = listOf(VideoCmsLine("唯一线路", listOf(episode(1))))

        val decoded = decodeShortDramaPlaylist(encodeShortDramaPlaylist(lines, activeLine = 9))

        assertEquals(0, decoded.activeLine)
    }

    @Test
    fun encodesAndDecodesSeriesTitle() {
        val token = encodeShortDramaTitle("清风短剧 · 第一季")

        assertEquals("清风短剧 · 第一季", String(java.util.Base64.getUrlDecoder().decode(token), Charsets.UTF_8))
    }

    @Test
    fun pageCacheHonoursTtlAndKeys() {
        val source = VideoApiSource(id = "s1", name = "测试接口", kind = "CMS", endpoint = "https://example.com/api.php/provide/vod")
        val filter = CmsBrowseFilter(typeId = "2", sort = "hit")
        val page = CmsBrowsePage(
            entries = listOf(
                VideoEntry(id = "e1", title = "测试影片", url = "https://example.com/1.m3u8"),
            ),
            page = 1,
            pageCount = 3,
            total = 42,
        )
        val key = cmsBrowseCacheKey(source, filter, 1)

        clearCmsBrowseCache()
        cacheCmsBrowsePage(key, page, now = 1_000L)
        assertEquals(page, cachedCmsBrowsePage(key, now = 2_000L))
        assertNull(cachedCmsBrowsePage(key, now = 1_000L + 11 * 60 * 1000L))

        // Empty pages are not cached, and a different filter must not collide.
        cacheCmsBrowsePage(cmsBrowseCacheKey(source, filter, 2), CmsBrowsePage())
        assertNull(cachedCmsBrowsePage(cmsBrowseCacheKey(source, filter, 2)))
        assertNull(cachedCmsBrowsePage(cmsBrowseCacheKey(source, CmsBrowseFilter(typeId = "3"), 1)))
    }
}
