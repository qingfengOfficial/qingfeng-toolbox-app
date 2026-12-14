package com.toolbox.allinone.media.onlinecinema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IptvEpgTest {
    @Test
    fun parsesChannelsProgrammesAndXmltvTime() {
        val xml = """
            <tv>
              <channel id="cctv1"><display-name>央视一套</display-name></channel>
              <programme start="20261207200000 +0800" stop="20261207210000 +0800" channel="cctv1">
                <title>新闻联播</title>
                <desc>测试节目</desc>
              </programme>
              <programme start="20261207210000 +0800" stop="20261207220000 +0800" channel="cctv1">
                <title>晚间新闻</title>
              </programme>
            </tv>
        """.trimIndent()

        val channels = IptvEpg.parse(xml)

        assertEquals(1, channels.size)
        assertEquals("央视一套", channels[0].name)
        assertEquals(2, channels[0].programs.size)
        assertEquals("新闻联播", channels[0].programs[0].title)
        assertEquals(1796644800000L, channels[0].programs[0].startMs)
        assertEquals(1796648400000L, channels[0].programs[0].endMs)
        assertTrue(channels[0].programs[1].startMs > channels[0].programs[0].startMs)
    }

    @Test
    fun ignoresBrokenProgrammeWithoutTitle() {
        val xml = """
            <tv>
              <programme start="20261207200000 +0800" stop="20261207210000 +0800" channel="x"></programme>
              <programme start="bad" stop="20261207210000 +0800" channel="x"><title>坏时间</title></programme>
            </tv>
        """.trimIndent()

        assertTrue(IptvEpg.parse(xml).isEmpty())
    }

    @Test
    fun mergesSameTvgIdLinesIntoSingleChannel() {
        val text = """
            #EXTM3U
            #EXTINF:-1 tvg-id="cctv1" tvg-name="CCTV1" group-title="央视",CCTV1 主线路
            https://example.com/cctv1-a.m3u8
            #EXTINF:-1 tvg-id="cctv1" tvg-name="CCTV1" group-title="央视",CCTV1 备用线路
            https://example.com/cctv1-b.m3u8
        """.trimIndent()

        val channels = OnlineCinemaRepository.parseM3u(text, "p1")

        assertEquals(1, channels.size)
        assertEquals("https://example.com/cctv1-a.m3u8", channels[0].url)
        assertEquals(listOf("https://example.com/cctv1-b.m3u8"), channels[0].backupUrls)
    }
}
