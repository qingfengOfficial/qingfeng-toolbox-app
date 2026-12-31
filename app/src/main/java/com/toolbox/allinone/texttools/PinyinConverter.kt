package com.toolbox.allinone.texttools

import net.sourceforge.pinyin4j.PinyinHelper
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType

enum class PinyinStyle(val label: String) {
    FULL("全拼"),
    TONE_NUMBER("数字声调"),
    TONE_MARK("声调符号"),
    INITIALS("首字母"),
}

enum class PinyinSeparator(val label: String, val value: String) {
    NONE("不分隔", ""),
    SPACE("空格", " "),
    DASH("连字符", "-"),
}

/**
 * 中文转拼音：保留非中文字符与换行，多音字默认取字典中的首个读音。
 * 仅在本机离线运行，不依赖网络。
 */
object PinyinConverter {
    fun convert(
        text: String,
        style: PinyinStyle = PinyinStyle.FULL,
        separator: PinyinSeparator = PinyinSeparator.NONE,
        uppercase: Boolean = false,
    ): String {
        if (text.isEmpty()) return ""
        val format = HanyuPinyinOutputFormat().apply {
            caseType = if (uppercase) HanyuPinyinCaseType.UPPERCASE else HanyuPinyinCaseType.LOWERCASE
            when (style) {
                PinyinStyle.FULL, PinyinStyle.INITIALS -> {
                    toneType = HanyuPinyinToneType.WITHOUT_TONE
                    vCharType = HanyuPinyinVCharType.WITH_U_AND_COLON
                }
                PinyinStyle.TONE_NUMBER -> {
                    toneType = HanyuPinyinToneType.WITH_TONE_NUMBER
                    vCharType = HanyuPinyinVCharType.WITH_V
                }
                PinyinStyle.TONE_MARK -> {
                    toneType = HanyuPinyinToneType.WITH_TONE_MARK
                    vCharType = HanyuPinyinVCharType.WITH_U_UNICODE
                }
            }
        }

        val result = StringBuilder(text.length * 3)
        var previousWasPinyin = false
        for (ch in text) {
            if (ch == '\n' || ch == '\r') {
                result.append(ch)
                previousWasPinyin = false
                continue
            }
            val readings = if (isHan(ch)) {
                runCatching { PinyinHelper.toHanyuPinyinStringArray(ch, format) }.getOrNull()
            } else {
                null
            }
            if (readings.isNullOrEmpty()) {
                result.append(ch)
                previousWasPinyin = false
            } else {
                val syllable = readings[0].let { if (style == PinyinStyle.INITIALS) it.take(1) else it }
                if (previousWasPinyin && separator.value.isNotEmpty()) {
                    result.append(separator.value)
                }
                result.append(syllable)
                previousWasPinyin = true
            }
        }
        return result.toString()
    }

    private fun isHan(ch: Char): Boolean {
        val code = ch.code
        return code in 0x3400..0x4DBF || code in 0x4E00..0x9FFF || code in 0xF900..0xFAFF
    }
}