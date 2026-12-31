package com.toolbox.allinone.filetools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkInspectorTest {
    @Test
    fun classifiesCommonApkEntries() {
        assertEquals(ApkEntryKind.MANIFEST, ApkInspector.classifyEntry("AndroidManifest.xml"))
        assertEquals(ApkEntryKind.DEX, ApkInspector.classifyEntry("classes.dex"))
        assertEquals(ApkEntryKind.DEX, ApkInspector.classifyEntry("classes2.dex"))
        assertEquals(ApkEntryKind.NATIVE_LIB, ApkInspector.classifyEntry("lib/arm64-v8a/libfoo.so"))
        assertEquals(ApkEntryKind.RESOURCE, ApkInspector.classifyEntry("resources.arsc"))
        assertEquals(ApkEntryKind.SIGNATURE, ApkInspector.classifyEntry("META-INF/CERT.RSA"))
        assertEquals(ApkEntryKind.SIGNATURE, ApkInspector.classifyEntry("META-INF/MANIFEST.MF"))
        assertEquals(ApkEntryKind.ASSET, ApkInspector.classifyEntry("assets/music_recognize/afp.wasm"))
        assertEquals(ApkEntryKind.OTHER, ApkInspector.classifyEntry("res/drawable/icon.png"))
    }

    @Test
    fun extractsAbiAndSortsByImportance() {
        assertEquals("arm64-v8a", ApkInspector.abiOf("lib/arm64-v8a/libfoo.so"))
        assertEquals("x86_64", ApkInspector.abiOf("lib/x86_64/libbar.so"))
        assertNull(ApkInspector.abiOf("assets/foo.so"))
        assertNull(ApkInspector.abiOf("lib/foo.so"))
        val ranks = ApkEntryKind.entries.map { ApkInspector.sortRank(it) }
        assertEquals(ranks.sorted(), ranks)
    }

    @Test
    fun formatsBytesAndHashesSha256() {
        assertEquals("0 B", ApkInspector.formatBytes(0))
        assertEquals("1023 B", ApkInspector.formatBytes(1023))
        assertEquals("1.0 KB", ApkInspector.formatBytes(1024))
        assertEquals("1.5 MB", ApkInspector.formatBytes(1536 * 1024))
        assertEquals(64, ApkInspector.sha256Hex("abc".toByteArray()).length)
        assertTrue(ApkInspector.sha256Hex("abc".toByteArray()).startsWith("ba7816bf8f01cfea"))
    }
}
