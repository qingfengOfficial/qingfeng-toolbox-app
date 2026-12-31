package com.toolbox.allinone.life

import android.content.Context
import com.nlf.calendar.Solar
import java.time.LocalDate
import org.json.JSONObject

data class NajiaLine(
    /** 0 = 初爻，5 = 上爻，与 bopo/najia 的数组下标一致。 */
    val position: Int,
    val raw: Int,
    val isYang: Boolean,
    val moving: Boolean,
    val qin: String,
    val ganZhi: String,
    val wuXing: String,
    val god: String,
    val shiYing: String,
    val hidden: String?,
    val bianQin: String?,
    val bianGanZhi: String?,
)

data class NajiaChart(
    val params: List<Int>,
    val mark: String,
    val name: String,
    val gong: String,
    val type: String,
    val shi: Int,
    val ying: Int,
    val dayGanZhi: String,
    val xunKong: String,
    val god6: List<String>,
    val lines: List<NajiaLine>,
    val bianName: String?,
    val bianMark: String?,
    val bianGong: String?,
    val bianType: String?,
    val bianLines: List<Pair<String, String>>,
    val hideName: String?,
    val hiddenSeats: List<Int>,
    val guaci: String?,
    val bianGuaci: String?,
)

/**
 * R79：bopo/najia 2.0.1（MIT）六爻纳甲排盘算法的 Kotlin 逐函数移植。
 *
 * 上游仓库为 Python 实现（najia/const.py、najia/utils.py、najia/najia.py）；
 * 本文件保留其卦码方向、寻世诀、认宫诀、纳甲表、六亲五行索引与变卦规则，
 * 仅把日期干支交给工程已有 cn.6tail:lunar，并把结果整理为 Android 页面可直接展示的数据类。
 * 输入编码沿用上游：1 少阳、2 少阴、3 老阳（动）、4 老阴（动）。
 */
object NajiaEngine {
    private val SHEN6 = listOf("青龙", "朱雀", "勾陈", "螣蛇", "白虎", "玄武")
    private val QING6 = listOf("兄弟", "父母", "官鬼", "妻财", "子孙")
    private val XING5 = listOf("木", "火", "土", "金", "水")

    /** 每一卦的内卦纳甲、外卦纳甲；字符串首字为天干，后三字为三爻地支。 */
    private val NAJIA = arrayOf(
        arrayOf("甲子寅辰", "壬午申戌"), // 乾
        arrayOf("丁巳卯丑", "丁亥酉未"), // 兑
        arrayOf("己卯丑亥", "己酉未巳"), // 离
        arrayOf("庚子寅辰", "庚午申戌"), // 震
        arrayOf("辛丑亥酉", "辛未巳卯"), // 巽
        arrayOf("戊寅辰午", "戊申戌子"), // 坎
        arrayOf("丙辰午申", "丙戌子寅"), // 艮
        arrayOf("乙未巳卯", "癸丑亥酉"), // 坤
    )

    private val GONG8 = listOf("乾", "兑", "离", "震", "巽", "坎", "艮", "坤")
    private val GUA5 = intArrayOf(3, 3, 1, 0, 0, 4, 2, 2)
    private val GANS = listOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
    private val ZHIS = listOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")
    private val ZHI5 = intArrayOf(4, 2, 0, 0, 2, 1, 1, 2, 3, 3, 2, 4)

    /** 天干/地支下标：ZHIS/GANS 是字符串列表，这里把单个 Char 转成字符串再查（原来的 indexOf(Char) 编译不过）。 */
    private fun ganIndex(c: Char?): Int = if (c == null) -1 else GANS.indexOf(c.toString())
    private fun zhiIndex(c: Char?): Int = if (c == null) -1 else ZHIS.indexOf(c.toString())
    private val KONG = listOf("子丑", "寅卯", "辰巳", "午未", "申酉", "戌亥")
    private val YAOS = listOf("111", "110", "101", "100", "011", "010", "001", "000")
    private val LIUHE = listOf("否", "困", "旅", "豫", "节", "贲", "复", "泰")

    private val GUA64 = mapOf(
        "111111" to "乾为天", "011111" to "天风姤", "001111" to "天山遁", "000111" to "天地否",
        "000011" to "风地观", "000001" to "山地剥", "000101" to "火地晋", "111101" to "火天大有",
        "110110" to "兑为泽", "010110" to "泽水困", "000110" to "泽地萃", "001110" to "泽山咸",
        "001010" to "水山蹇", "001000" to "地山谦", "001100" to "雷山小过", "110100" to "雷泽归妹",
        "101101" to "离为火", "001101" to "火山旅", "011101" to "火风鼎", "010101" to "火水未济",
        "010001" to "山水蒙", "010011" to "风水涣", "010111" to "天水讼", "101111" to "天火同人",
        "100100" to "震为雷", "000100" to "雷地豫", "010100" to "雷水解", "011100" to "雷风恒",
        "011000" to "地风升", "011010" to "水风井", "011110" to "泽风大过", "100110" to "泽雷随",
        "011011" to "巽为风", "111011" to "风天小畜", "101011" to "风火家人", "100011" to "风雷益",
        "100111" to "天雷无妄", "100101" to "火雷噬嗑", "100001" to "山雷颐", "011001" to "山风蛊",
        "010010" to "坎为水", "110010" to "水泽节", "100010" to "水雷屯", "101010" to "水火既济",
        "101110" to "泽火革", "101100" to "雷火丰", "101000" to "地火明夷", "010000" to "地水师",
        "001001" to "艮为山", "101001" to "山火贲", "111001" to "山天大畜", "110001" to "山泽损",
        "110101" to "火泽睽", "110111" to "天泽履", "110011" to "风泽中孚", "001011" to "风山渐",
        "000000" to "坤为地", "100000" to "地雷复", "110000" to "地泽临", "111000" to "地天泰",
        "111100" to "雷天大壮", "111110" to "泽天夬", "111010" to "水天需", "000010" to "水地比",
    )

    private data class HiddenInfo(
        val name: String,
        val mark: String,
        val qin6: List<String>,
        val qinx: List<String>,
        val seats: List<Int>,
    )

    private data class TransformInfo(
        val name: String,
        val mark: String,
        val qin6: List<String>,
        val qinx: List<String>,
        val gong: String,
        val type: String,
    )

    @Volatile private var guaciCache: JSONObject? = null

    private fun loadGuaci(context: Context): JSONObject {
        guaciCache?.let { return it }
        synchronized(this) {
            guaciCache?.let { return it }
            val obj = runCatching {
                val text = context.applicationContext.assets.open("life/najia_guaci.json")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                JSONObject(text)
            }.getOrElse { JSONObject() }
            guaciCache = obj
            return obj
        }
    }

    fun compile(context: Context, paramsIn: List<Int>, date: LocalDate = LocalDate.now()): NajiaChart {
        require(paramsIn.size == 6) { "六爻需要 6 个爻值" }
        val params = paramsIn.map { it.coerceIn(1, 4) }
        val lunar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth).lunar
        val dayGz = lunar.getDayInGanZhi().takeIf { it.length >= 2 } ?: "甲子"
        val xunKong = lunar.getDayXunKong().takeIf { it.isNotBlank() } ?: xKong(dayGz)
        val god6 = getGod6(dayGz)

        val mark = params.joinToString("") { (it % 2).toString() }
        val shiYao = setShiYao(mark)
        val shi = shiYao[0]
        val ying = shiYao[1]
        val gongIndex = palace(mark, shi)
        val gong = GONG8[gongIndex]
        val name = GUA64[mark] ?: error("未知卦码 $mark")
        val guaElement = XING5[GUA5[gongIndex]]
        val gz6 = getNajia(mark)
        val qin6 = gz6.map { getQin6(guaElement, XING5[ZHI5[zhiIndex(it[1])]]) }
        val qinx = gz6.map { gz5x(it) }
        val dong = params.indices.filter { params[it] > 2 }
        val hidden = hidden(gongIndex, qin6)
        val transform = transform(params, gongIndex)
        val guaciObj = loadGuaci(context)
        val guaci = guaciObj.optString(name).ifBlank { null }
        val bianGuaci = transform?.let { guaciObj.optString(it.name).ifBlank { null } }

        val lines = (0 until 6).map { i ->
            val raw = params[i]
            val markYang = mark[i] == '1'
            val moving = raw > 2
            val gz = gz6[i]
            val bian = transform
            NajiaLine(
                position = i,
                raw = raw,
                isYang = markYang,
                moving = moving,
                qin = qin6[i],
                ganZhi = gz,
                wuXing = qinx[i],
                god = god6[i],
                shiYing = when (i + 1) {
                    shi -> "世"
                    ying -> "应"
                    else -> ""
                },
                hidden = if (hidden != null && i in hidden.seats) "${hidden.qin6[i]} ${hidden.qinx[i]}" else null,
                bianQin = if (bian != null && moving) "${bian.qin6[i]} ${bian.qinx[i]}" else null,
                bianGanZhi = if (bian != null && moving) getNajia(bian.mark)[i] else null,
            )
        }

        return NajiaChart(
            params = params,
            mark = mark,
            name = name,
            gong = gong,
            type = getType(mark),
            shi = shi,
            ying = ying,
            dayGanZhi = dayGz,
            xunKong = xunKong,
            god6 = god6,
            lines = lines,
            bianName = transform?.name,
            bianMark = transform?.mark,
            bianGong = transform?.gong,
            bianType = transform?.type,
            bianLines = transform?.let { t ->
                val bq = getNajia(t.mark)
                (0 until 6).map { i -> bq[i] to "${t.qin6[i]} ${t.qinx[i]}" }
            } ?: emptyList(),
            hideName = hidden?.name,
            hiddenSeats = hidden?.seats ?: emptyList(),
            guaci = guaci,
            bianGuaci = bianGuaci,
        )
    }

    private fun gz5x(gz: String): String {
        val zhi = gz.getOrNull(1) ?: return gz
        val zm = zhiIndex(zhi)
        return if (zm >= 0) gz + XING5[ZHI5[zm]] else gz
    }

    private fun getGod6(dayGz: String): List<String> {
        val gm = ganIndex(dayGz.getOrNull(0) ?: return SHEN6)
        var num = Math.ceil((gm + 1) / 2.0).toInt() - 7
        if (gm == 4) num = -4
        if (gm == 5) num = -3
        if (gm > 5) num += 1
        val start = ((num % 6) + 6) % 6
        return SHEN6.drop(start) + SHEN6.take(start)
    }

    private fun xKong(dayGz: String): String {
        val gm = ganIndex(dayGz.getOrNull(0))
        var zm = zhiIndex(dayGz.getOrNull(1))
        if (gm < 0 || zm < 0) return ""
        if (gm == zm || zm < gm) zm += 12
        val xk = (zm - gm) / 2 - 1
        return KONG.getOrElse(xk) { "" }
    }

    /** 寻世诀：天同二世天变五，地同四世地变初；本宫六世三世异，人同游魂人变归。返回 [世, 应, 归魂/游魂标记]。 */
    private fun setShiYao(symbol: String): IntArray {
        val wai = symbol.substring(3, 6)
        val nei = symbol.substring(0, 3)
        fun shiy(shi: Int, index: Int = shi): IntArray {
            val ying = if (shi > 3) shi - 3 else shi + 3
            return intArrayOf(shi, ying, index)
        }
        if (wai[2] == nei[2]) {
            if (wai[1] != nei[1] && wai[0] != nei[0]) return shiy(2)
        } else {
            if (wai[1] == nei[1] && wai[0] == nei[0]) return shiy(5)
        }
        if (wai[1] == nei[1]) {
            if (wai[0] != nei[0] && wai[2] != nei[2]) return shiy(4, 6)
        } else {
            if (wai[0] == nei[0] && wai[2] == nei[2]) return shiy(3, 6)
        }
        if (wai[0] == nei[0]) {
            if (wai[1] != nei[1] && wai[2] != nei[2]) return shiy(4)
        } else {
            if (wai[1] == nei[1] && wai[2] == nei[2]) return shiy(1)
        }
        if (wai == nei) return shiy(6)
        return shiy(3)
    }

    private fun soul(symbol: String): String {
        val wai = symbol.substring(3, 6)
        val nei = symbol.substring(0, 3)
        return when {
            wai[1] == nei[1] && wai[0] != nei[0] && wai[2] != nei[2] -> "游魂"
            wai[1] != nei[1] && wai[0] == nei[0] && wai[2] == nei[2] -> "归魂"
            else -> ""
        }
    }

    private fun attack(symbol: String): Boolean {
        val wai = symbol.substring(3, 6)
        val nei = symbol.substring(0, 3)
        if (wai == nei) return true
        return setOf(nei, wai).all { it == "100" || it == "111" }
    }

    private fun unite(symbol: String): Boolean {
        val name = GUA64[symbol] ?: return false
        return LIUHE.any { name.contains(it) }
    }

    private fun getType(symbol: String): String {
        soul(symbol).takeIf { it.isNotEmpty() }?.let { return it }
        if (attack(symbol)) return "六冲"
        if (unite(symbol)) return "六合"
        return ""
    }

    /** 认宫诀：一二三六外卦宫，四五游魂内变更；若问归魂何所取，归魂内卦是本宫。 */
    private fun palace(symbol: String, index: Int): Int {
        val wai = symbol.substring(3, 6)
        val nei = symbol.substring(0, 3)
        val hun = soul(symbol)
        if (hun == "归魂") return YAOS.indexOf(nei)
        if (index in listOf(1, 2, 3, 6)) return YAOS.indexOf(wai)
        val flipped = nei.map { if (it == '1') '0' else '1' }.joinToString("")
        return YAOS.indexOf(flipped)
    }

    private fun getNajia(symbol: String): List<String> {
        val waiStr = symbol.substring(3, 6)
        val neiStr = symbol.substring(0, 3)
        val nei = YAOS.indexOf(neiStr)
        val wai = YAOS.indexOf(waiStr)
        require(nei >= 0 && wai >= 0) { "未知卦码 $symbol" }
        val neiRaw = NAJIA[nei][0]
        val waiRaw = NAJIA[wai][1]
        val ngz = neiRaw.substring(1).map { "${neiRaw[0]}$it" }
        val wgz = waiRaw.substring(1).map { "${waiRaw[0]}$it" }
        return ngz + wgz
    }

    private fun getQin6(wangElement: String, itemElement: String): String {
        val w1 = XING5.indexOf(wangElement)
        val w2 = XING5.indexOf(itemElement)
        if (w1 < 0 || w2 < 0) return ""
        var ws = w1 - w2
        if (ws < 0) ws += 5
        return QING6[ws]
    }

    private fun hidden(gong: Int, qins: List<String>): HiddenInfo? {
        if (qins.distinct().size >= 5) return null
        val mark = YAOS[gong] + YAOS[gong]
        val all = getNajia(mark)
        val qin6 = all.map { getQin6(XING5[GUA5[gong]], XING5[ZHI5[zhiIndex(it[1])]]) }
        val qinx = all.map { gz5x(it) }
        val seats = QING6.filter { it !in qins }.mapNotNull { missing ->
            val idx = qin6.indexOf(missing)
            if (idx >= 0) qin6.indexOf(missing) else null
        }.distinct().filter { it in 0 until 6 }.sorted()
        return HiddenInfo(GUA64[mark] ?: "", mark, qin6, qinx, seats)
    }

    private fun transform(params: List<Int>, gong: Int): TransformInfo? {
        if (params.none { it == 3 || it == 4 }) return null
        val mark = params.joinToString("") { if (it == 1 || it == 4) "1" else "0" }
        val gz6 = getNajia(mark)
        val qin6 = gz6.map { getQin6(XING5[GUA5[gong]], XING5[ZHI5[zhiIndex(it[1])]]) }
        val qinx = gz6.map { gz5x(it) }
        val bianGong = palace(mark, setShiYao(mark)[0])
        return TransformInfo(
            name = GUA64[mark] ?: error("未知变卦 $mark"),
            mark = mark,
            qin6 = qin6,
            qinx = qinx,
            gong = GONG8[bianGong],
            type = getType(mark),
        )
    }
}