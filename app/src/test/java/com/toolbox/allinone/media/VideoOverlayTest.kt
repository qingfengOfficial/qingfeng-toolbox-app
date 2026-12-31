package com.toolbox.allinone.media

import com.toolbox.allinone.media.videotools.VideoToolkitEngine
import java.io.File
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoOverlayTest {

    private fun metadata(
        width: Int = 1920,
        height: Int = 1080,
        rotation: Int = 0,
        hasAudio: Boolean = true,
    ) = VideoToolkitEngine.Metadata(
        durationMs = 10_000L,
        width = width,
        height = height,
        rotation = rotation,
        fps = 30.0,
        videoCodec = "avc",
        audioCodec = if (hasAudio) "aac" else "",
        audioBitrateKbps = if (hasAudio) 128 else 0,
        bitrate = 2_000_000L,
        hasAudio = hasAudio,
        mime = "video/mp4",
    )

    private fun video(rotation: Int = 0, hasAudio: Boolean = true) = VideoToolkitEngine.PreparedVideo(
        file = File("/cache/input.mp4"),
        displayName = "input.mp4",
        metadata = metadata(rotation = rotation, hasAudio = hasAudio),
    )

    @Test
    fun textWatermarkOverlaysRenderedLayerAndKeepsOptionalAudio() {
        val command = VideoToolkitEngine.buildOverlayCommand(
            video(),
            VideoToolkitEngine.Request(
                operation = VideoToolkitEngine.Operation.TEXT,
                text = "标题",
                textPosition = VideoToolkitEngine.OverlayPosition.BOTTOM_CENTER,
            ),
            File("/cache/out.mp4"),
            File("/cache/text.png"),
        )
        assertTrue(command.contains("-i \"/cache/input.mp4\" -i \"/cache/text.png\""))
        assertTrue(command.contains("[0:v][1:v]overlay=x=(main_w-overlay_w)/2:y=main_h-overlay_h-main_h*0.080[vout]"))
        assertTrue(command.contains("-map \"[vout]\" -map 0:a? -c:v mpeg4 -q:v 4 -c:a aac -b:a 128k"))
    }

    @Test
    fun blankTextWatermarkIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            VideoToolkitEngine.buildOverlayCommand(
                video(),
                VideoToolkitEngine.Request(operation = VideoToolkitEngine.Operation.TEXT, text = " "),
                File("/cache/out.mp4"),
                File("/cache/text.png"),
            )
        }
    }

    @Test
    fun logoWatermarkScalesToDisplayWidthAppliesOpacityAndCornerPosition() {
        val command = VideoToolkitEngine.buildOverlayCommand(
            video(),
            VideoToolkitEngine.Request(
                operation = VideoToolkitEngine.Operation.LOGO,
                logoFile = File("/cache/logo.png"),
                logoPosition = VideoToolkitEngine.OverlayPosition.TOP_RIGHT,
                logoScale = VideoToolkitEngine.LogoScale.MEDIUM,
                logoOpacity = 0.85f,
            ),
            File("/cache/out.mp4"),
        )
        assertTrue(command.contains("[1:v]scale=346:-2,format=rgba,colorchannelmixer=aa=0.850[logo]"))
        assertTrue(command.contains("[0:v][logo]overlay=x=main_w-overlay_w-main_w*0.045:y=main_h*0.045[vout]"))
    }

    @Test
    fun rotatedVideoUsesSwappedWidthForLogoScale() {
        val command = VideoToolkitEngine.buildOverlayCommand(
            video(rotation = 90),
            VideoToolkitEngine.Request(
                operation = VideoToolkitEngine.Operation.LOGO,
                logoFile = File("/cache/logo.png"),
                logoScale = VideoToolkitEngine.LogoScale.MEDIUM,
            ),
            File("/cache/out.mp4"),
        )
        assertTrue(command.contains("[1:v]scale=194:-2"))
    }

    @Test
    fun bgmLoopsAndMixesWithOriginalAudioWhenRequested() {
        val command = VideoToolkitEngine.buildOverlayCommand(
            video(),
            VideoToolkitEngine.Request(
                operation = VideoToolkitEngine.Operation.BGM,
                bgmFile = File("/cache/bgm.mp3"),
                bgmVolume = 0.35f,
                bgmKeepOriginal = true,
            ),
            File("/cache/out.mp4"),
        )
        assertTrue(command.contains("-i \"/cache/input.mp4\" -stream_loop -1 -i \"/cache/bgm.mp3\""))
        assertTrue(command.contains("[1:a]volume=0.350,aresample=44100[bgm];[0:a][bgm]amix=inputs=2:duration=first:dropout_transition=2[aout]"))
        assertTrue(command.contains("-map 0:v:0 -map \"[aout]\" -c:v copy -c:a aac -b:a 128k -shortest"))
    }

    @Test
    fun silentVideoOrReplacedAudioUsesBgmOnly() {
        val silent = VideoToolkitEngine.buildOverlayCommand(
            video(hasAudio = false),
            VideoToolkitEngine.Request(
                operation = VideoToolkitEngine.Operation.BGM,
                bgmFile = File("/cache/bgm.mp3"),
                bgmKeepOriginal = true,
            ),
            File("/cache/out.mp4"),
        )
        assertTrue(silent.contains("[1:a]volume=0.350,aresample=44100[aout]"))
        assertTrue(!silent.contains("amix="))

        val replaced = VideoToolkitEngine.buildOverlayCommand(
            video(),
            VideoToolkitEngine.Request(
                operation = VideoToolkitEngine.Operation.BGM,
                bgmFile = File("/cache/bgm.mp3"),
                bgmKeepOriginal = false,
            ),
            File("/cache/out.mp4"),
        )
        assertTrue(replaced.contains("[1:a]volume=0.350,aresample=44100[aout]"))
    }
}
