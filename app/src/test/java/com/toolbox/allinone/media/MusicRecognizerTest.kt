package com.toolbox.allinone.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicRecognizerTest {
    @Test
    fun buildFormBodyEncodesFingerprintAndFixedFields() {
        val body = MusicRecognizer.buildFormBody("ab+cd/ef==", "sid-1")
        assertTrue(body.contains("sessionId=sid-1"))
        assertTrue(body.contains("algorithmCode=shazam_v2"))
        assertTrue(body.contains("duration=6"))
        assertTrue(body.contains("rawdata=ab%2Bcd%2Fef%3D%3D"))
        assertTrue(body.contains("times=2"))
        assertTrue(body.contains("decrypt=1"))
    }

    @Test
    fun parseMatchResponseReadsSongArtistsAndNormalizesCover() {
        val json = """
            {"code":200,"data":{"result":[
              {"startTime":4500,"song":{"id":1914659931,"score":80,"name":"Komplexe","duration":138080,
                "artists":[{"name":"雄之助"}],"album":{"id":139341891,"name":"Komplexe","picUrl":"http://p1.music.126.net/a.jpg"}}},
              {"startTime":0,"song":{"id":42,"score":61,"name":"Second","duration":1000,
                "artists":[{"name":"A"},{"name":"B"}],"album":{"id":7,"name":"Album","blurPicUrl":"https://p2.music.126.net/b.jpg"}}}
            ]}}
        """.trimIndent()
        val songs = MusicRecognizer.parseMatchResponse(json)
        assertEquals(2, songs.size)
        val first = songs[0]
        assertEquals("Komplexe", first.title)
        assertEquals("雄之助", first.artist)
        assertEquals(80, first.score)
        assertEquals("https://p1.music.126.net/a.jpg", first.coverUrl)
        assertEquals(138080L, first.durationMs)
        assertEquals(139341891L, first.albumId)
        assertEquals(4500L, first.startTimeMs)
        val second = songs[1]
        assertEquals("A / B", second.artist)
        assertEquals("https://p2.music.126.net/b.jpg", second.coverUrl)
        val online = first.toOnlineSong()
        assertEquals(1914659931L, online.id)
        assertEquals("Komplexe", online.title)
        assertEquals("雄之助", online.artist)
    }

    @Test
    fun parseMatchResponseHandlesInvalidOrEmptyPayload() {
        assertTrue(MusicRecognizer.parseMatchResponse("not json").isEmpty())
        assertTrue(MusicRecognizer.parseMatchResponse("{}").isEmpty())
        assertTrue(MusicRecognizer.parseMatchResponse("""{"data":{"result":[]}}""").isEmpty())
    }

    @Test
    fun resamplePcm16To48kAlwaysProducesSixSecondTarget() {
        val empty = MicPcmRecorder.resamplePcm16To48k(ByteArray(0), 48000)
        assertEquals(MusicRecognizer.TARGET_SAMPLES * 2, empty.size)
        assertTrue(empty.all { it == 0.toByte() })
        // 44.1k 输入 1 秒：应重采样到 48000 样本，尾部补零到 6 秒目标
        val pcm = ByteArray(44100 * 2)
        for (i in 0 until 44100) {
            val v = (kotlin.math.sin(i / 20.0) * 12000).toInt()
            pcm[i * 2] = (v and 0xFF).toByte()
            pcm[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
        }
        val out = MicPcmRecorder.resamplePcm16To48k(pcm, 44100)
        assertEquals(MusicRecognizer.TARGET_SAMPLES * 2, out.size)
        assertTrue(MicPcmRecorder.pcmPeak(out) > 0.2f)
        // 48k 输入原样长度也应补零到目标长度且保留峰值
        val out48 = MicPcmRecorder.resamplePcm16To48k(pcm, 48000)
        assertEquals(MusicRecognizer.TARGET_SAMPLES * 2, out48.size)
        assertTrue(MicPcmRecorder.pcmPeak(out48) > 0.2f)
        assertFalse(MicPcmRecorder.pcmPeak(ByteArray(0)) > 0f)
    }
}
