package com.toolbox.allinone.astronomy

import com.toolbox.allinone.filetools.FileBrowserTools
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.ZoneId

class AstronomyXzTest {
    @Test
    fun astronomySnapshotMatchesKnownValuesForGanzhou() {
        val snapshot = AstronomyCalculator.compute(
            instant = Instant.parse("2026-12-18T04:00:00Z"),
            latitude = 25.83,
            longitude = 114.93,
            locationName = "赣州",
            zone = ZoneId.of("Asia/Shanghai"),
        )
        assertEquals("赣州", snapshot.locationName)
        assertEquals("2026年12月18日", snapshot.dateLabel)
        assertEquals("07:00", snapshot.sunrise)
        assertEquals("17:32", snapshot.sunset)
        assertEquals("06:35", snapshot.civilDawn)
        assertEquals("17:57", snapshot.civilDusk)
        assertEquals(175, snapshot.sunAzimuth)
        assertEquals("南", snapshot.sunDirection)
        assertTrue(snapshot.sunAltitude > 35.0 && snapshot.sunAltitude < 45.0)
        assertEquals("上弦月", snapshot.moonPhaseName)
        assertEquals("渐盈", snapshot.moonTrend)
        assertTrue(snapshot.moonIlluminationPercent in 58..61)
        assertTrue(snapshot.upcomingPhases.isNotEmpty())
        assertEquals("满月", snapshot.upcomingPhases.first().name)
        assertTrue(snapshot.upcomingPhases.first().time.startsWith("12-24"))
    }

    @Test
    fun directionNamesWrapAround() {
        assertEquals("北", AstronomyCalculator.directionName(0.0))
        assertEquals("东", AstronomyCalculator.directionName(90.0))
        assertEquals("南", AstronomyCalculator.directionName(180.0))
        assertEquals("西", AstronomyCalculator.directionName(270.0))
        assertEquals("北", AstronomyCalculator.directionName(359.9))
    }

    @Test
    fun archiveNamesIncludeTarAndCompressedFormats() {
        listOf("a.zip", "a.rar", "a.tar", "a.tar.gz", "a.tgz", "a.tar.xz", "a.txz", "data.gz", "data.xz")
            .forEach { assertTrue(it, FileBrowserTools.isArchiveName(it)) }
        assertFalse(FileBrowserTools.isArchiveName("a.txt"))
        assertFalse(FileBrowserTools.isArchiveName("a.gz.bak"))
    }

    @Test
    fun xzSingleStreamRoundTrips() {
        val payload = "清风工具箱 XZ 压缩测试".repeat(20).toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().also { out ->
            XZCompressorOutputStream(out).use { it.write(payload) }
        }.toByteArray()
        val restored = XZCompressorInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
        assertTrue(payload.contentEquals(restored))
    }

    @Test
    fun tarXzAndTarGzEntriesAreReadable() {
        val payload = "hello tar".toByteArray(Charsets.UTF_8)
        fun buildTar(): ByteArray = ByteArrayOutputStream().also { out ->
            TarArchiveOutputStream(out).use { tar ->
                val entry = TarArchiveEntry("dir/hello.txt").apply { size = payload.size.toLong() }
                tar.putArchiveEntry(entry)
                tar.write(payload)
                tar.closeArchiveEntry()
            }
        }.toByteArray()

        val plainTar = buildTar()
        for ((ext, wrap, unwrap) in listOf(
            Triple(
                ".xz",
                { bytes: ByteArray -> ByteArrayOutputStream().also { o -> XZCompressorOutputStream(o).use { it.write(bytes) } }.toByteArray() },
                { bytes: ByteArray -> XZCompressorInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() } },
            ),
            Triple(
                ".gz",
                { bytes: ByteArray -> ByteArrayOutputStream().also { o -> GzipCompressorOutputStream(o).use { it.write(bytes) } }.toByteArray() },
                { bytes: ByteArray -> GzipCompressorInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() } },
            ),
        )) {
            val archive = wrap(plainTar)
            TarArchiveInputStream(ByteArrayInputStream(unwrap(archive))).use { tar ->
                val entry = tar.nextEntry ?: error("missing entry $ext")
                assertEquals("dir/hello.txt", entry.name)
                assertTrue(payload.contentEquals(tar.readBytes()))
            }
        }
    }
}