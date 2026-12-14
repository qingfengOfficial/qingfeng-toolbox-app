package com.toolbox.allinone.reader

fun main() {
    check(ReaderEpubPathResolver.normalizeArchiveEntry("META-INF/container.xml") == "META-INF/container.xml")
    check(ReaderEpubPathResolver.normalizeArchiveEntry("OEBPS\\Text\\chapter.xhtml") == "OEBPS/Text/chapter.xhtml")
    check(ReaderEpubPathResolver.normalizeArchiveEntry("../../outside.txt") == null)
    check(ReaderEpubPathResolver.normalizeArchiveEntry("/absolute/file.txt") == null)
    check(ReaderEpubPathResolver.normalizeArchiveEntry("C:\\outside.txt") == null)
    check(ReaderEpubPathResolver.normalizeArchiveEntry("../nul\u0000.txt") == null)
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "../Images/p.png") == "OEBPS/Images/p.png")
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "./Images/p%20one.png?download=1#x") == "OEBPS/Text/Images/p one.png")
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "../../../../secret.txt") == null)
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "/OEBPS/Images/p.png") == "OEBPS/Images/p.png")
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "https://example.com/image.png") == null)
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "#fragment") == null)
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "data:image/png;base64,AA==") == null)
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "%2e%2e/%2e%2e/%2e%2e/secret.txt") == null)
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "bad%00name.png") == null)
    check(ReaderEpubPathResolver.resolvePackageReference("OEBPS/Text", "chapter+one.xhtml") == "OEBPS/Text/chapter+one.xhtml")
    println("16/16 EPUB path resolver JVM smoke checks passed")
}
