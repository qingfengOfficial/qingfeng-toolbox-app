package com.toolbox.allinone.reader

fun main() {
    fun assertEquals(expected: Any?, actual: Any?, label: String) {
        check(expected == actual) { "$label: expected=$expected actual=$actual" }
        println("PASS $label")
    }

    assertEquals(true, ReaderSafAssetPath.isWithinTree("primary:Books", "primary:Books/Author/index.html"), "SAF document is below selected tree")
    assertEquals(false, ReaderSafAssetPath.isWithinTree("primary:Books", "primary:Music/song.mp3"), "SAF document outside selected tree rejected")
    assertEquals(false, ReaderSafAssetPath.isWithinTree("primary:Books", "primary:Books"), "tree root itself is not treated as file")
    assertEquals("Books/Images/cover+one.jpg", ReaderSafAssetPath.resolveRelativePath(listOf("Books", "Text"), "../Images/cover+one.jpg?size=large"), "relative sibling image path resolved and plus preserved")
    assertEquals("Books/Images/a.png", ReaderSafAssetPath.resolveRelativePath(listOf("Books", "Text"), "%2e%2e/Images/a.png"), "encoded parent segment stays inside granted tree")
    assertEquals(null, ReaderSafAssetPath.resolveRelativePath(listOf("Books"), "../../private.txt"), "path traversal above granted tree rejected")
    assertEquals(null, ReaderSafAssetPath.resolveRelativePath(listOf("Books"), "https://example.com/a.png"), "remote image URI is not resolved as SAF path")
    assertEquals(null, ReaderSafAssetPath.resolveRelativePath(listOf("Books"), "//example.com/a.png"), "network-path reference rejected")
    assertEquals(null, ReaderSafAssetPath.resolveRelativePath(listOf("Books"), "#fragment"), "fragment-only link is not a local image")
    assertEquals(null, ReaderSafAssetPath.resolveRelativePath(listOf("Books"), "%2e%2e/%2e%2e/escape.png"), "encoded traversal rejected")

    val href = "../Text/Chapter%202.xhtml#foot+note"
    val epubTarget = ReaderEpubPathResolver.resolvePackageReference("OEBPS/Notes", href)
    assertEquals("OEBPS/Text/Chapter 2.xhtml", epubTarget, "EPUB relative chapter path decoded")
    val anchorUri = ReaderEpubPathResolver.internalAnchorUri(epubTarget!!, "foot+note")
    assertEquals("OEBPS/Text/Chapter 2.xhtml#foot+note", ReaderEpubPathResolver.decodeInternalAnchorUri(anchorUri), "EPUB internal fragment survives URI roundtrip")
    assertEquals("OEBPS/Text/Chapter 2.xhtml#", ReaderEpubPathResolver.anchorKey(epubTarget, ""), "chapter-start anchor has stable key")
}
