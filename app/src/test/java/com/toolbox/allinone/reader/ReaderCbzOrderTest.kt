package com.toolbox.allinone.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderCbzOrderTest {
    @Test
    fun pageNumbersSortNaturally() {
        val names = listOf(
            "chapter/page-10.jpg",
            "chapter/page-2.jpg",
            "chapter/page-1.jpg",
            "chapter/page-20.jpg",
        )
        assertEquals(
            listOf(
                "chapter/page-1.jpg",
                "chapter/page-2.jpg",
                "chapter/page-10.jpg",
                "chapter/page-20.jpg",
            ),
            names.sortedWith(ReaderCbzOrder),
        )
    }

    @Test
    fun leadingZerosAndCaseAreStable() {
        val names = listOf("PAGE-010.JPG", "page-002.jpg", "page-1.jpg")
        assertEquals(
            listOf("page-1.jpg", "page-002.jpg", "PAGE-010.JPG"),
            names.sortedWith(ReaderCbzOrder),
        )
    }

    @Test
    fun multiNumberNamesCompareEachRun() {
        val names = listOf("v2/page-10.png", "v10/page-1.png", "v2/page-2.png")
        assertEquals(
            listOf("v2/page-2.png", "v2/page-10.png", "v10/page-1.png"),
            names.sortedWith(ReaderCbzOrder),
        )
    }

    @Test
    fun equalNumbersFallBackToLexicalTail() {
        assertTrue(ReaderCbzOrder.compare("page-1-a.jpg", "page-1-b.jpg") < 0)
        assertEquals(0, ReaderCbzOrder.compare("Page-01.jpg", "page-1.JPG"))
    }
}
