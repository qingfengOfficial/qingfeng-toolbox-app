package com.toolbox.allinone.texttools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BaseConverterTest {
    @Test
    fun convertsAcrossCommonBasesAndPreservesSign() {
        assertEquals("11111111", BaseConverter.convert("255", 10, 2))
        assertEquals("FF", BaseConverter.convert("377", 8, 16))
        assertEquals("-777", BaseConverter.convert("-511", 10, 8))
        assertEquals("1010", BaseConverter.convert("0xA", 16, 2))
    }

    @Test
    fun supportsLargeNumbersBeyondLongRange() {
        assertEquals("1267650600228229401496703205376", BaseConverter.convert("1" + "0".repeat(100), 2, 10))
    }

    @Test
    fun reportsInvalidDigitsAndEmptyInput() {
        assertTrue(BaseConverter.convert("102", 2, 10).startsWith("字符"))
        assertTrue(BaseConverter.convert("  ", 10, 16).startsWith("请输入"))
        assertTrue(BaseConverter.convert("10", 1, 16).startsWith("进制"))
    }
}
