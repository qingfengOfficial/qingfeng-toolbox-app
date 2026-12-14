import com.toolbox.allinone.reader.ReaderCrossChapterSelection
import com.toolbox.allinone.reader.ReaderTextAnchor

fun main() {
    var passed = 0
    fun check(name: String, ok: Boolean) {
        check(ok) { "FAIL: $name" }
        println("PASS $name")
        passed++
    }
    val forward = ReaderCrossChapterSelection(ReaderTextAnchor(1, 3), ReaderTextAnchor(3, 2))
    check("cross chapter ordering", forward.start.chapterIndex == 1 && forward.end.chapterIndex == 3)
    check("first chapter projection", forward.localRange(1, 12) == 3..11)
    check("middle chapter projection", forward.localRange(2, 7) == 0..6)
    check("last chapter projection", forward.localRange(3, 9) == 0..2)
    check("outside chapter projection", forward.localRange(4, 4) == null)
    val text = ReaderCrossChapterSelection.selectedText(forward, chapterText = { index -> mapOf(1 to "0123456789AB", 2 to "middle", 3 to "XYZabc")[index] })
    check("cross chapter text reconstruction", text == "3456789AB\nmiddle\nXYZ")
    check("reverse gesture normalizes chapter order", ReaderCrossChapterSelection(ReaderTextAnchor(3, 2), ReaderTextAnchor(1, 3)).start == forward.start)
    check("same chapter range", ReaderCrossChapterSelection(ReaderTextAnchor(2, 2), ReaderTextAnchor(2, 5)).localRange(2, 10) == 2..5)
    check("reverse same chapter range", ReaderCrossChapterSelection(ReaderTextAnchor(2, 8), ReaderTextAnchor(2, 4)).localRange(2, 10) == 4..8)
    check("empty chapter is not projectable", forward.localRange(2, 0) == null)
    check("missing chapter prevents false quote", ReaderCrossChapterSelection.selectedText(forward, chapterText = { if (it == 2) "ok" else null }).isEmpty())
    val tooWide = ReaderCrossChapterSelection(ReaderTextAnchor(0, 0), ReaderTextAnchor(64, 1))
    check("bounded chapter span", ReaderCrossChapterSelection.selectedText(tooWide, chapterText = { "x" }).isEmpty())
    val capped = ReaderCrossChapterSelection.selectedText(forward, chapterText = { "1234567890" }, maxChars = 8)
    check("selected text bounded by max chars", capped.length <= 8)
    check("UTF-16 offset accepted for surrogate pair index", ReaderCrossChapterSelection(ReaderTextAnchor(0, 1), ReaderTextAnchor(0, 2)).localRange(0, 4) == 1..2)
    println("$passed/14 cross chapter selection JVM checks passed")
}
