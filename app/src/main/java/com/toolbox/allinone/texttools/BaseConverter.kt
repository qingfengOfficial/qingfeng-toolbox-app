package com.toolbox.allinone.texttools

import java.math.BigInteger

/**
 * Arbitrary-precision radix conversion for bases 2..36.
 * Keeps the same "return a readable message string" contract as the other text tools.
 */
object BaseConverter {
    val presets = listOf(2, 8, 10, 16, 32, 36)

    fun convert(raw: String, fromBase: Int, toBase: Int): String {
        if (fromBase !in 2..36 || toBase !in 2..36) return "进制需在 2–36 之间"
        var value = raw.trim().replace(" ", "").replace("_", "")
        if (value.isEmpty()) return "请输入要转换的数字"
        var negative = false
        if (value.startsWith("-")) {
            negative = true
            value = value.substring(1)
        } else if (value.startsWith("+")) {
            value = value.substring(1)
        }
        val lower = value.lowercase()
        value = when {
            fromBase == 16 && lower.startsWith("0x") -> value.substring(2)
            fromBase == 2 && lower.startsWith("0b") -> value.substring(2)
            fromBase == 8 && lower.startsWith("0o") -> value.substring(2)
            fromBase == 10 && lower.startsWith("0d") -> value.substring(2)
            else -> value
        }
        if (value.isEmpty()) return "请输入要转换的数字"
        for (ch in value) {
            val digit = Character.digit(ch, fromBase)
            if (digit < 0) return "字符“$ch”不属于 $fromBase 进制"
        }
        val number = BigInteger(value, fromBase).let { if (negative) it.negate() else it }
        return number.toString(toBase).uppercase()
    }
}