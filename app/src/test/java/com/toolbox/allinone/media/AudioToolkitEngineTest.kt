package com.toolbox.allinone.media

import com.toolbox.allinone.media.audio.AudioToolkitEngine
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioToolkitEngineTest {

    private val inputA = File("/cache/a.mp3")
    private val inputB = File("/cache/b.m4a")
    private val output = File("/cache/out.mp3")

    @Test
    fun convertUsesSelectedEncoderAndBitrate() {
        val args = AudioToolkitEngine.buildArguments(
            listOf(inputA),
            output,
            AudioToolkitEngine.Request(
                operation = AudioToolkitEngine.Operation.CONVERT,
                format = AudioToolkitEngine.AudioFormat.M4A,
                bitrateKbps = 192,
                sampleRateHz = 44100,
            ),
        )
        assertTrue(args.containsAll(listOf("-i", inputA.absolutePath)))
        assertTrue(args.containsAll(listOf("-c:a", "aac", "-b:a", "192k", "-ar", "44100")))
        assertEquals(output.absolutePath, args.last())
    }

    @Test
    fun compressSupportsLosslessFormatsWithoutBitrate() {
        val flac = AudioToolkitEngine.buildArguments(
            listOf(inputA),
            File("/cache/out.flac"),
            AudioToolkitEngine.Request(
                operation = AudioToolkitEngine.Operation.COMPRESS,
                format = AudioToolkitEngine.AudioFormat.FLAC,
            ),
        )
        assertTrue(flac.containsAll(listOf("-c:a", "flac")))
        assertTrue(flac.none { it == "-b:a" })
    }

    @Test
    fun trimUsesInputSeekWindow() {
        val args = AudioToolkitEngine.buildArguments(
            listOf(inputA),
            output,
            AudioToolkitEngine.Request(
                operation = AudioToolkitEngine.Operation.TRIM,
                format = AudioToolkitEngine.AudioFormat.MP3,
                startMs = 1500,
                endMs = 4250,
            ),
        )
        val ss = args.indexOf("-ss")
        val to = args.indexOf("-to")
        assertTrue(ss >= 0 && to > ss)
        assertEquals("1.500", args[ss + 1])
        assertEquals("4.250", args[to + 1])
        assertTrue(args.indexOf("-i") > to)
    }

    @Test
    fun speedUsesAtempoFilter() {
        val args = AudioToolkitEngine.buildArguments(
            listOf(inputA),
            output,
            AudioToolkitEngine.Request(
                operation = AudioToolkitEngine.Operation.SPEED,
                speedFactor = 1.5,
            ),
        )
        val filter = args.indexOf("-af")
        assertTrue(filter >= 0)
        assertEquals("atempo=1.50", args[filter + 1])
    }

    @Test
    fun mergeNormalizesInputsAndConcatenates() {
        val args = AudioToolkitEngine.buildArguments(
            listOf(inputA, inputB),
            output,
            AudioToolkitEngine.Request(
                operation = AudioToolkitEngine.Operation.MERGE,
                format = AudioToolkitEngine.AudioFormat.OGG,
            ),
        )
        assertEquals(2, args.count { it == "-i" })
        val filter = args[args.indexOf("-filter_complex") + 1]
        assertTrue(filter.contains("[0:a]aresample=44100"))
        assertTrue(filter.contains("[1:a]aresample=44100"))
        assertTrue(filter.contains("[a0][a1]concat=n=2:v=0:a=1[out]"))
        assertTrue(args.containsAll(listOf("-map", "[out]", "-c:a", "libvorbis")))
    }

    @Test
    fun mergeRequiresTwoInputsAndTrimValidatesWindow() {
        val mergeError = runCatching {
            AudioToolkitEngine.buildArguments(
                listOf(inputA),
                output,
                AudioToolkitEngine.Request(operation = AudioToolkitEngine.Operation.MERGE),
            )
        }.exceptionOrNull()
        assertTrue(mergeError is IllegalArgumentException)
        val trimError = runCatching {
            AudioToolkitEngine.buildArguments(
                listOf(inputA),
                output,
                AudioToolkitEngine.Request(
                    operation = AudioToolkitEngine.Operation.TRIM,
                    startMs = 3000,
                    endMs = 3000,
                ),
            )
        }.exceptionOrNull()
        assertTrue(trimError is IllegalArgumentException)
    }

    @Test
    fun reverseUsesAreverseFilter() {
        val args = AudioToolkitEngine.buildArguments(
            listOf(inputA),
            output,
            AudioToolkitEngine.Request(operation = AudioToolkitEngine.Operation.REVERSE),
        )
        assertTrue(args.containsAll(listOf("-i", inputA.absolutePath, "-af", "areverse")))
    }

    @Test
    fun fadeUsesInputDurationAndClampsShortAudio() {
        val args = AudioToolkitEngine.buildArguments(
            listOf(inputA),
            output,
            AudioToolkitEngine.Request(
                operation = AudioToolkitEngine.Operation.FADE,
                fadeMs = 2000,
                totalDurationMs = 10000,
            ),
        )
        val filter = args[args.indexOf("-af") + 1]
        assertEquals("afade=t=in:st=0:d=2.000,afade=t=out:st=8.000:d=2.000", filter)

        val shortArgs = AudioToolkitEngine.buildArguments(
            listOf(inputA),
            output,
            AudioToolkitEngine.Request(
                operation = AudioToolkitEngine.Operation.FADE,
                fadeMs = 2000,
                totalDurationMs = 1500,
            ),
        )
        assertEquals(
            "afade=t=in:st=0:d=0.750,afade=t=out:st=0.750:d=0.750",
            shortArgs[shortArgs.indexOf("-af") + 1],
        )
    }

    @Test
    fun mixUsesAmixWithNormalizedInputs() {
        val args = AudioToolkitEngine.buildArguments(
            listOf(inputA, inputB),
            output,
            AudioToolkitEngine.Request(operation = AudioToolkitEngine.Operation.MIX),
        )
        val filter = args[args.indexOf("-filter_complex") + 1]
        assertTrue(filter.contains("[0:a]aresample=44100"))
        assertTrue(filter.contains("[1:a]aresample=44100"))
        assertTrue(filter.contains("amix=inputs=2:duration=longest:dropout_transition=2[out]"))
        assertTrue(args.containsAll(listOf("-map", "[out]")))
        val error = runCatching {
            AudioToolkitEngine.buildArguments(
                listOf(inputA),
                output,
                AudioToolkitEngine.Request(operation = AudioToolkitEngine.Operation.MIX),
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun outputFileNameIsSanitized() {
        val request = AudioToolkitEngine.Request(
            operation = AudioToolkitEngine.Operation.CONVERT,
            format = AudioToolkitEngine.AudioFormat.FLAC,
        )
        assertEquals("我的_歌曲_converted.flac", request.outputFileName("我的 歌曲.mp3"))
        assertTrue(request.outputFileName("a/b:c.mp3").endsWith("_converted.flac"))
    }
}
