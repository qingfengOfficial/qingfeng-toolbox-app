package com.toolbox.allinone.filetools

import com.github.f4b6a3.ulid.UlidCreator
import com.github.f4b6a3.uuid.UuidCreator
import com.github.junrar.Archive
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.UUID

class GithubPortLibrariesTest {
    @Test
    fun uuidCreatorProducesV4AndOrderedV7() {
        val v4 = UuidCreator.getRandomBased()
        val v7a = UuidCreator.getTimeOrderedEpoch()
        Thread.sleep(5)
        val v7b = UuidCreator.getTimeOrderedEpoch()
        assertEquals(4, v4.version())
        assertEquals(7, v7a.version())
        assertTrue(v7a.toString() < v7b.toString())
        assertEquals(v4, UUID.fromString(v4.toString()))
    }

    @Test
    fun ulidCreatorProducesOrdered26CharIds() {
        val first = UlidCreator.getMonotonicUlid().toString()
        Thread.sleep(5)
        val second = UlidCreator.getMonotonicUlid().toString()
        assertEquals(26, first.length)
        assertTrue(first.all { it in "0123456789ABCDEFGHJKMNPQRSTVWXYZ" })
        assertTrue(first < second)
    }

    @Test
    fun chardetAssistsGb18030Decoding() {
        val source = "中文编码测试这是一段很长的中文文本用于字符集检测"
        val decoded = FileTextDecoder.decode(source.toByteArray(Charset.forName("GB18030")))
        assertEquals("GB18030", decoded.encoding)
        assertEquals(source, decoded.text)
    }

    @Test
    fun junrarOpensHeaderEncryptedArchiveWithConstructorPassword() {
        val bytes = javaClass.classLoader!!.getResourceAsStream("junrar/rar4-encrypted-junrar.rar")!!.use { it.readBytes() }
        Archive(ByteArrayInputStream(bytes), "junrar").use { archive ->
            assertTrue(archive.isEncrypted)
            val header = archive.fileHeaders.single()
            assertEquals("file1.txt", header.fileName)
            val text = archive.getInputStream(header).use { it.readBytes().toString(Charsets.UTF_8) }
            assertEquals("file1\n", text)
        }
    }

    @Test
    fun zip4jCreatesAes256ZipAndRejectsWrongPassword() {
        val dir = File(System.getProperty("java.io.tmpdir"), "qf-zip4j-test-${System.nanoTime()}").apply { mkdirs() }
        try {
            val zipFile = File(dir, "aes.zip")
            val payload = "hello 清风".toByteArray(Charsets.UTF_8)
            ZipFile(zipFile, "secret123".toCharArray()).addStream(
                ByteArrayInputStream(payload),
                ZipParameters().apply {
                    fileNameInZip = "sub/hello.txt"
                    setEncryptFiles(true)
                    setEncryptionMethod(EncryptionMethod.AES)
                    setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256)
                }
            )
            val check = ZipFile(zipFile)
            assertTrue(check.isValidZipFile)
            assertTrue(check.isEncrypted)
            assertEquals("sub/hello.txt", check.fileHeaders.single().fileName)

            val wrong = ZipFile(zipFile, "wrong".toCharArray())
            assertThrows(Exception::class.java) {
                wrong.getInputStream(wrong.fileHeaders.single()).use { it.readBytes() }
            }

            val ok = ZipFile(zipFile, "secret123".toCharArray())
            val out = ByteArrayOutputStream()
            ok.getInputStream(ok.fileHeaders.single()).use { it.copyTo(out) }
            assertTrue(payload.contentEquals(out.toByteArray()))
        } finally {
            dir.deleteRecursively()
        }
    }
}