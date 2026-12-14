import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlAxis
import io.legado.app.feature.reader.core.transition.ioscurl.gesture.CurlPan
import io.legado.app.feature.reader.core.transition.ioscurl.gesture.CurlRecognition
import io.legado.app.feature.reader.core.transition.ioscurl.gesture.CurlTouch
import io.legado.app.feature.reader.core.transition.ioscurl.gesture.CurlTouchKind
import io.legado.app.feature.reader.core.transition.ioscurl.model.CurlPoint
import com.toolbox.allinone.reader.ReaderCurlTouchGate

private fun check(name: String, ok: Boolean) {
    check(ok) { "FAILED: $name" }
    println("PASS: $name")
}

private fun pan(allowForward: Boolean = true, allowReverse: Boolean = true) =
    CurlPan(360.0, 740.0, CurlAxis.Horizontal).apply {
        incomingForward = allowForward
        incomingReverse = allowReverse
        sloppiness = 1.0
    }

private fun send(p: CurlPan, kind: CurlTouchKind, pointer: Int, x: Double, y: Double, t: Double) =
    p.event(CurlTouch(kind, pointer, CurlPoint(x, y), t))

fun main() {
    val next = pan()
    send(next, CurlTouchKind.Down, 47, 330.0, 360.0, 1.000)
    val nextMove = send(next, CurlTouchKind.Move, 47, 300.0, 360.0, 1.060)
    check("right-to-left drag recognizes NEXT", nextMove.commandBegin && nextMove.beginDirection == 0)
    val nextEnd = send(next, CurlTouchKind.Up, 47, 70.0, 360.0, 1.220)
    check("NEXT release commits on target side", nextEnd.state == CurlRecognition.Ended && nextEnd.end.direction == 0)

    val previous = pan()
    send(previous, CurlTouchKind.Down, 9, 30.0, 360.0, 2.000)
    val previousMove = send(previous, CurlTouchKind.Move, 9, 65.0, 360.0, 2.060)
    check("left-to-right drag recognizes PREVIOUS", previousMove.commandBegin && previousMove.beginDirection == 1)
    val previousEnd = send(previous, CurlTouchKind.Up, 9, 300.0, 360.0, 2.220)
    check("PREVIOUS release commits on target side", previousEnd.state == CurlRecognition.Ended && previousEnd.end.direction == 1)

    val unavailable = pan(allowForward = false)
    send(unavailable, CurlTouchKind.Down, 5, 330.0, 360.0, 3.000)
    val unavailableMove = send(unavailable, CurlTouchKind.Move, 5, 300.0, 360.0, 3.060)
    check("missing next page rejects curl before begin", unavailableMove.state == CurlRecognition.Failed && !unavailableMove.commandBegin)

    val wrongPointer = pan()
    send(wrongPointer, CurlTouchKind.Down, 77, 330.0, 360.0, 4.000)
    val mismatched = send(wrongPointer, CurlTouchKind.Move, 78, 280.0, 360.0, 4.080)
    check("non-tracked pointer cannot move page", !mismatched.commandBegin && mismatched.translation.x == 0.0)

    check(
        "vertical-dominant movement is withheld before curl recognition",
        !ReaderCurlTouchGate.shouldFeedCurl(-30f, 60f, alreadyRecognized = false),
    )
    check(
        "horizontal-dominant movement enters curl recognition",
        ReaderCurlTouchGate.shouldFeedCurl(-60f, 20f, alreadyRecognized = false),
    )
    check(
        "recognized curl keeps receiving samples through release",
        ReaderCurlTouchGate.shouldFeedCurl(-10f, 45f, alreadyRecognized = true),
    )

    val cancelled = pan()
    send(cancelled, CurlTouchKind.Down, 18, 330.0, 360.0, 6.000)
    send(cancelled, CurlTouchKind.Move, 18, 300.0, 360.0, 6.060)
    val cancel = send(cancelled, CurlTouchKind.Cancel, 18, 300.0, 360.0, 6.080)
    check("cancelled curl never recommends commit", cancel.state == CurlRecognition.Cancelled)
}
