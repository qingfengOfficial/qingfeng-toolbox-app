package com.toolbox.allinone.media

import com.toolbox.allinone.media.onlinecinema.CinemaStreamVia
import com.toolbox.allinone.media.onlinecinema.extractCinemaIframes
import com.toolbox.allinone.media.onlinecinema.extractCinemaStreamCandidates
import com.toolbox.allinone.media.onlinecinema.isDirectCinemaStreamUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CinemaVoyageAdapterTest {
    @Test
    fun parsesVoyageCmsPlayLinesWithFragmentAndProtocolFallback() {
        val playFrom = "线路A\$\$\$线路B\$\$\$"
        val playUrl = "第1集\$https://a.example.com/1.m3u8#第2集\$//cdn2.example.com/2.m3u8#乱码段\$\$\$超清\$//cdn.example.com/live.m3u8"
        val parsed = parseAppleCmsPlayLines(playFrom, playUrl)
        assertEquals(2, parsed.size)
        assertEquals("线路A", parsed[0].name)
        assertEquals(2, parsed[0].episodes.size)
        assertEquals("https://a.example.com/1.m3u8", parsed[0].episodes[0].url)
        assertEquals("第2集", parsed[0].episodes[1].title)
        assertEquals("https://cdn2.example.com/2.m3u8", parsed[0].episodes[1].url)
        assertEquals("https://cdn.example.com/live.m3u8", parsed[1].episodes[0].url)
    }

    @Test
    fun deduplicatesRepeatedLineNamesAndDefaultsSingleEpisodeToFeature() {
        val parsed = parseAppleCmsPlayLines("A\$\$\$A", "正片\$https://x.example.com/1.mp4\$\$\$正片\$https://y.example.com/2.mp4")
        assertEquals(2, parsed.size)
        assertEquals("A 2", parsed[1].name)
        assertEquals("正片", parsed[0].episodes[0].title)
    }

    @Test
    fun extractsAbsoluteRelativeIframeAndSkipsAds() {
        val html = """
            <video src="https://play.example.com/main.m3u8?token=1"></video>
            <script>var url = "/hls/rel.mp4?sign=abc"; player_url: 'https://ads.example.com/preroll.mp4';</script>
            <iframe src="//frame.example.com/embed/1"></iframe>
        """.trimIndent()
        val candidates = extractCinemaStreamCandidates(html, "https://page.example.com/watch/1")
        assertEquals(listOf("https://play.example.com/main.m3u8?token=1", "https://page.example.com/hls/rel.mp4?sign=abc"), candidates.map { it.url })
        assertTrue(candidates.all { it.via == CinemaStreamVia.PAGE })
        assertEquals(listOf("https://frame.example.com/embed/1"), extractCinemaIframes(html, "https://page.example.com/watch/1"))
    }

    @Test
    fun directUrlDetectionMatchesMediaExtensions() {
        assertTrue(isDirectCinemaStreamUrl("https://cdn.example.com/a/b.m3u8?t=1"))
        assertTrue(isDirectCinemaStreamUrl("https://cdn.example.com/a/b.mp4"))
        assertFalse(isDirectCinemaStreamUrl("https://site.example.com/play/123.html"))
        assertFalse(isDirectCinemaStreamUrl("ftp://cdn.example.com/a.mp4"))
    }
}
