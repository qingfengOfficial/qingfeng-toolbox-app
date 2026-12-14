package com.toolbox.allinone.reader

fun main() {
    check(ReaderSelectionMath.pagePoint(1, 450f, 1_000, 5) == ReaderSelectionMath.PagePoint(1, 450f))
    check(ReaderSelectionMath.pagePoint(1, -50f, 1_000, 5) == ReaderSelectionMath.PagePoint(0, 950f))
    check(ReaderSelectionMath.pagePoint(1, 1_150f, 1_000, 5) == ReaderSelectionMath.PagePoint(2, 150f))
    check(ReaderSelectionMath.pagePoint(4, 900f, 1_000, 5) == ReaderSelectionMath.PagePoint(4, 900f))
    check(ReaderSelectionMath.pagePoint(0, Float.NaN, 1_000, 5) == null)
    check(ReaderSelectionMath.pagePoint(0, 0f, 0, 5) == null)
    check(ReaderSelectionMath.pagePoint(0, 0f, 100, 0) == null)

    check(ReaderSelectionMath.range(20, 24, 2) == 20..25)
    check(ReaderSelectionMath.range(20, 12, 3) == 12..20)
    check(ReaderSelectionMath.range(20, 20, 0) == null)
    check(ReaderSelectionMath.range(-1, 20, 1) == null)
    check(ReaderSelectionMath.range(20, Int.MAX_VALUE, 12) == 20..Int.MAX_VALUE)

    check(ReaderSelectionMath.edgeDirection(5f, 1_000f, 44f) == -1)
    check(ReaderSelectionMath.edgeDirection(996f, 1_000f, 44f) == 1)
    check(ReaderSelectionMath.edgeDirection(500f, 1_000f, 44f) == 0)
    check(ReaderSelectionMath.edgeDirection(Float.NaN, 1_000f, 44f) == 0)
    check(ReaderSelectionMath.autoScrollDelta(1, 16, 2f) > 0f)
    check(ReaderSelectionMath.autoScrollDelta(-1, 16, 2f) < 0f)
    check(ReaderSelectionMath.autoScrollDelta(0, 16, 2f) == 0f)

    println("19/19 Round115 reader selection geometry smoke assertions passed")
}
