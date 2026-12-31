package com.toolbox.allinone.texttools

import org.junit.Assert.assertEquals
import org.junit.Test

class PinyinConverterTest {
    @Test
    fun fullPinyinWithoutToneUsesSeparator() {
        assertEquals(
            "zhong qing yin xing nu: lu:",
            PinyinConverter.convert("重庆银行女绿", PinyinStyle.FULL, PinyinSeparator.SPACE),
        )
        assertEquals(
            "zhongqingyinxingnu:lu:",
            PinyinConverter.convert("重庆银行女绿", PinyinStyle.FULL, PinyinSeparator.NONE),
        )
    }

    @Test
    fun toneNumberAndToneMarkStyles() {
        assertEquals(
            "zhong4-qing4-nv3-lv4",
            PinyinConverter.convert("重庆女绿", PinyinStyle.TONE_NUMBER, PinyinSeparator.DASH),
        )
        assertEquals(
            "zhòng qìng nǚ lǜ",
            PinyinConverter.convert("重庆女绿", PinyinStyle.TONE_MARK, PinyinSeparator.SPACE),
        )
    }

    @Test
    fun initialsUppercaseAndPunctuationPreserved() {
        assertEquals(
            "n h，s j",
            PinyinConverter.convert("你好，世界", PinyinStyle.INITIALS, PinyinSeparator.SPACE),
        )
        assertEquals(
            "N-H",
            PinyinConverter.convert("你好", PinyinStyle.INITIALS, PinyinSeparator.DASH, uppercase = true),
        )
    }

    @Test
    fun nonHanTextAndNewlinesArePreserved() {
        assertEquals(
            "hello qing feng 2026\nni hao",
            PinyinConverter.convert("hello 清风 2026\n你好", PinyinStyle.FULL, PinyinSeparator.SPACE),
        )
        assertEquals("hello\n123", PinyinConverter.convert("hello\n123"))
        assertEquals("", PinyinConverter.convert(""))
    }
}