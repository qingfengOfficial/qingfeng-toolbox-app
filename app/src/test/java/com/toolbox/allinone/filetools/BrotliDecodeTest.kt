package com.toolbox.allinone.filetools

import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.brotli.dec.BrotliInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BrotliDecodeTest {

    private fun resourceBytes(name: String): ByteArray =
        requireNotNull(javaClass.classLoader?.getResourceAsStream(name)) { "missing $name" }.use { it.readBytes() }

    @Test
    fun decompressesSingleBrotliFile() {
        val decoded = BrotliInputStream(resourceBytes("brotli/sample.txt.br").inputStream()).use {
            it.readBytes().toString(Charsets.UTF_8)
        }
        assertEquals("Qingfeng Brotli sample\n第二行：清风工具箱\n", decoded)
    }

    @Test
    fun readsTarInsideBrotliStream() {
        val entries = mutableListOf<String>()
        BrotliInputStream(resourceBytes("brotli/sample.tar.br").inputStream()).use { brotli ->
            TarArchiveInputStream(brotli).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    if (entry.isFile) entries += "${entry.name}=${tar.readBytes().toString(Charsets.UTF_8)}"
                }
            }
        }
        assertEquals(listOf("hello.txt=hello brotli tar"), entries)
    }

    @Test
    fun invalidBrotliDataFailsGracefully() {
        assertThrows(Exception::class.java) {
            BrotliInputStream(byteArrayOf(1, 2, 3, 4, 5, 6).inputStream()).use { it.readBytes() }
        }
    }
}
