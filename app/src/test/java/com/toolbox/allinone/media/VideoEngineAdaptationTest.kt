package com.toolbox.allinone.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEngineAdaptationTest {
    private fun line(name: String, first: String) = VideoCmsLine(
        name = name,
        episodes = listOf(VideoCmsEpisode(1, "第1集", first)),
    )

    @Test
    fun parsesTwelveLinesAndPrioritizes4k() {
        val playFrom = (1..12).joinToString("$$$") { "线路$it" }
        val playUrl = (1..12).joinToString("$$$") { i ->
            if (i == 12) "第1集\$https://cdn.example.com/4k-2.mp4"
            else "第1集\$https://cdn.example.com/line-$i.mp4"
        }
        val parsed = parseAppleCmsPlayLines(playFrom, playUrl)
        assertEquals(12, parsed.size)
        assertEquals(3, videoLineQualityRank("真4K·蓝光"))
        assertEquals(2, videoLineQualityRank("1080P"))
    }

    @Test
    fun mergesLinesAcrossSourcesAndDeduplicates() {
        val merged = mergeVideoLines(
            listOf(
                line("1080P", "https://a.example.com/1.mp4"),
                line("4K", "https://b.example.com/1.mp4"),
                line("4K", "https://b.example.com/1.mp4"),
            )
        )
        assertEquals(2, merged.size)
        assertEquals("4K", merged.first().name)
    }

    @Test
    fun mergeSearchEntriesKeepsCrossSourceLinesAndRanksRelevance() {
        fun entry(title: String, source: String, url: String) = VideoEntry(
            id = "$source:$url",
            title = title,
            url = url,
            sourceId = source,
            sourceLabel = source,
            cmsSeriesTitle = title,
            cmsLines = listOf(line("线路", url)),
        )
        val raw = listOf(
            entry("纳斯卡：全速狂飙 第一季", "s1", "https://a/1.mp4"),
            entry("狂飙", "s1", "https://b/1.mp4"),
            entry("狂飙", "s2", "https://c/4k-1.mp4"),
        )
        val merged = mergeVideoSearchEntries(raw, "狂飙")
        assertEquals(2, merged.size)
        assertEquals("狂飙", merged.first().title)
        assertEquals(2, merged.first().cmsLines.size)
        assertTrue(merged.first().sourceCount == 2)
    }
}
