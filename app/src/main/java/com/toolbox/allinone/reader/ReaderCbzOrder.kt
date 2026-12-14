package com.toolbox.allinone.reader

/**
 * CBZ 页名自然排序：page-2 排在 page-10 前面；数字段按数值比，其余按大小写不敏感字典序。
 *
 * 纯 Kotlin，方便 JVM 单元测试；不依赖 Android。
 */
internal object ReaderCbzOrder : Comparator<String> {
    override fun compare(left: String, right: String): Int {
        var i = 0
        var j = 0
        while (i < left.length && j < right.length) {
            val a = left[i]
            val b = right[j]
            if (a.isDigit() && b.isDigit()) {
                var endA = i
                while (endA < left.length && left[endA].isDigit()) endA++
                var endB = j
                while (endB < right.length && right[endB].isDigit()) endB++
                val numberA = left.substring(i, endA).trimStart('0').ifEmpty { "0" }
                val numberB = right.substring(j, endB).trimStart('0').ifEmpty { "0" }
                if (numberA.length != numberB.length) return numberA.length - numberB.length
                val numeric = numberA.compareTo(numberB)
                if (numeric != 0) return numeric
                i = endA
                j = endB
            } else {
                val charCompare = a.lowercaseChar().compareTo(b.lowercaseChar())
                if (charCompare != 0) return charCompare
                i++
                j++
            }
        }
        return (left.length - i) - (right.length - j)
    }
}
