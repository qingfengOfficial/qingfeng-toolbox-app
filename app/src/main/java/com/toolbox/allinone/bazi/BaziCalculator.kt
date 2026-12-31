package com.toolbox.allinone.bazi

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nlf.calendar.Solar
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.roundToLong

data class SolarTerm(
    val year: Int,
    val index: Int,
    val epochSecond: Long,
) {
    val instant: Instant get() = Instant.ofEpochSecond(epochSecond)
}

data class BaziCity(
    val id: Int,
    val provinceId: Int,
    val name: String,
    val longitude: Double,
    val latitude: Double,
)

data class BaziPillar(
    val stemIndex: Int,
    val branchIndex: Int,
    val stem: String,
    val branch: String,
    val naYin: String,
) {
    val text: String get() = stem + branch
}

data class BaziAnnual(
    val year: Int,
    val age: Int,
    val pillar: BaziPillar,
    val tenGod: String,
)

data class BaziLuckCycle(
    val index: Int,
    val startAge: Int,
    val endAge: Int,
    val startYear: Int,
    val endYear: Int,
    val pillar: BaziPillar,
    val tenGod: String,
    val annuals: List<BaziAnnual>,
)

data class BaziChenggu(
    val gender: String,
    val lunarYearGanZhi: String,
    val lunarDateLabel: String,
    val isLeapMonth: Boolean,
    val lunarMonth: Int,
    val lunarDay: Int,
    val hourBranchName: String,
    val yearQian: Int,
    val monthQian: Int,
    val dayQian: Int,
    val hourQian: Int,
    val totalQian: Int,
    val weightLabel: String,
    val malePoem: String,
    val femalePoem: String,
)

data class BaziResult(
    val localDateTime: LocalDateTime,
    val trueSolarDateTime: LocalDateTime,
    val zoneId: ZoneId,
    val city: BaziCity?,
    val yearPillar: BaziPillar,
    val monthPillar: BaziPillar,
    val dayPillar: BaziPillar,
    val hourPillar: BaziPillar,
    val dayMaster: String,
    val dayMasterElement: String,
    val zodiac: String,
    val monthTermName: String,
    val monthOrder: Int,
    val elementCounts: List<Int>,
    val tenGods: List<String>,
    val tiaoHouUse: String,
    val tiaoHouText: String,
    val dayHourGeneral: String,
    val dayHourSpecific: String,
    val dayHourPoem: List<String>,
    val dayHourClosing: List<String>,
    val luckDirection: String = "顺排",
    val luckStartAge: Int = 0,
    val luckStartMonths: Int = 0,
    val luckCycles: List<BaziLuckCycle> = emptyList(),
    val chenggu: BaziChenggu? = null,
)

/**
 * 四柱排盘。节气时刻来自 assets/bazi/solar_terms.tsv（1900–2100，12 个“节”），
 * 古籍数据来自 公开古籍数据资源（公开古籍 + MIT/WTFPL 数据表）。
 *
 * 计算口径：
 * - 年柱以立春为界；月柱以十二节为界；日柱以当地民用日 00:00 为界；
 * - 23:00–23:59 按当日日柱计算（不采用“晚子时换日”流派）；
 * - 真太阳时只做经度差校正，不含均时差；不校正时按设备时区。
 */
class BaziEngine private constructor(
    private val terms: List<SolarTerm>,
    val cities: List<BaziCity>,
    private val classics: JsonObject,
) {
    companion object {
        private val GAN = arrayOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
        private val ZHI = arrayOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")
        private val ZODIAC = arrayOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")
        private val ELEMENTS = arrayOf("木", "火", "土", "金", "水")
        private val STEM_ELEMENT = intArrayOf(0, 0, 1, 1, 2, 2, 3, 3, 4, 4)
        private val BRANCH_ELEMENT = intArrayOf(4, 2, 0, 0, 2, 1, 1, 2, 3, 3, 2, 4)
        private val TERM_NAMES = arrayOf("立春", "惊蛰", "清明", "立夏", "芒种", "小暑", "立秋", "白露", "寒露", "立冬", "大雪", "小寒")
        private val TERM_BRANCHES = intArrayOf(2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 0, 1)

        fun load(context: Context): BaziEngine {
            val termList = context.assets.open("bazi/solar_terms.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line ->
                    val p = line.split('\t')
                    val year = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                    val index = p.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
                    val epoch = p.getOrNull(2)?.toLongOrNull() ?: return@mapNotNull null
                    SolarTerm(year, index, epoch)
                }.toList()
            }.sortedBy { it.epochSecond }
            val cityList = context.assets.open("bazi/cities.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line ->
                    val p = line.split('\t')
                    val id = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                    val province = p.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
                    val name = p.getOrNull(2)?.trim().orEmpty()
                    val lon = p.getOrNull(3)?.toDoubleOrNull() ?: return@mapNotNull null
                    val lat = p.getOrNull(4)?.toDoubleOrNull() ?: return@mapNotNull null
                    if (name.isBlank()) null else BaziCity(id, province, name, lon, lat)
                }.toList()
            }
            val classicsJson = context.assets.open("bazi/classics.json").bufferedReader(Charsets.UTF_8).use { reader ->
                JsonParser.parseString(reader.readText()).asJsonObject
            }
            return BaziEngine(termList, cityList, classicsJson)
        }
    }

    fun calculate(
        date: LocalDate,
        time: LocalTime,
        zoneId: ZoneId,
        city: BaziCity?,
        useTrueSolarTime: Boolean,
        gender: String = "男",
    ): BaziResult? {
        val local = LocalDateTime.of(date, time)
        val zoneOffsetSeconds = zoneId.rules.getOffset(local).totalSeconds
        val standardMeridian = zoneOffsetSeconds / 3600.0 * 15.0
        val correctionMinutes = if (useTrueSolarTime && city != null) {
            ((city.longitude - standardMeridian) * 4.0).roundToLong()
        } else 0L
        val trueSolar = local.plusMinutes(correctionMinutes)
        val birthInstant = trueSolar.atZone(zoneId).toInstant()

        val yearLiChun = terms.firstOrNull { it.year == trueSolar.year && it.index == 0 } ?: return null
        val pillarYear = if (birthInstant < yearLiChun.instant) trueSolar.year - 1 else trueSolar.year
        if (pillarYear !in 1899..2100) return null

        val latestTerm = terms.lastOrNull { it.epochSecond <= birthInstant.epochSecond } ?: return null
        val monthBranch = TERM_BRANCHES.getOrElse(latestTerm.index) { 2 }
        val monthOrder = (monthBranch - 2 + 12) % 12
        val yearStem = floorMod(pillarYear - 4, 10)
        val yearBranch = floorMod(pillarYear - 4, 12)
        val monthStem = ((yearStem % 5) * 2 + 2 + monthOrder) % 10

        val jdn = julianDayNumber(trueSolar.toLocalDate())
        val dayOffset = jdn - 11L
        val dayStem = floorModLong(dayOffset, 10)
        val dayBranch = floorModLong(dayOffset, 12)
        val hourBranch = if (trueSolar.hour == 23) 0 else (trueSolar.hour + 1) / 2
        val hourStem = ((dayStem % 5) * 2 + hourBranch) % 10

        val yearPillar = pillar(yearStem, yearBranch)
        val monthPillar = pillar(monthStem, monthBranch)
        val dayPillar = pillar(dayStem, dayBranch)
        val hourPillar = pillar(hourStem, hourBranch)

        val tiaoHou = classics.getAsJsonObject("tiaohou")
            ?.getAsJsonObject(GAN[dayStem])
            ?.getAsJsonObject(ZHI[monthBranch])
        val dayHour = classics.getAsJsonObject("dayHour")?.getAsJsonObject(GAN[dayStem] + ZHI[hourBranch])
        val dayHourGeneral = dayHour?.get("general")?.asString.orEmpty()
        val dayHourSpecific = dayHour?.getAsJsonObject("days")?.get(dayPillar.text)?.asString.orEmpty()
        val dayHourPoem = dayHour?.getAsJsonArray("poem")?.map { it.asString }.orEmpty()
        val dayHourClosing = dayHour?.getAsJsonArray("closing")?.map { it.asString }.orEmpty()

        val counts = IntArray(5)
        listOf(yearStem, monthStem, dayStem, hourStem).forEach { counts[STEM_ELEMENT[it]]++ }
        listOf(yearBranch, monthBranch, dayBranch, hourBranch).forEach { counts[BRANCH_ELEMENT[it]]++ }

        // 大运：阳年男、阴年女顺排；阴年男、阳年女逆排。
        // 起运按“三天折一年”的常用口径：出生时刻到最近一个节令的天数 × 4 个月。
        val yangYear = yearStem % 2 == 0
        val forward = (yangYear && gender != "女") || (!yangYear && gender == "女")
        val direction = if (forward) 1 else -1
        val boundary = if (forward) {
            terms.firstOrNull { it.epochSecond > birthInstant.epochSecond }
        } else {
            terms.lastOrNull { it.epochSecond <= birthInstant.epochSecond }
        }
        val daysToBoundary = boundary?.let {
            abs(it.epochSecond - birthInstant.epochSecond) / 86_400.0
        } ?: 0.0
        val startMonthsTotal = (daysToBoundary * 4.0).roundToLong().toInt()
        val luckStartAge = startMonthsTotal / 12
        val luckStartMonths = startMonthsTotal % 12
        val luckCycles = (0 until 8).map { index ->
            val cycleStem = floorMod(monthStem + direction * (index + 1), 10)
            val cycleBranch = floorMod(monthBranch + direction * (index + 1), 12)
            val cyclePillar = pillar(cycleStem, cycleBranch)
            val cycleStartAge = luckStartAge + index * 10
            val cycleStartYear = local.year + cycleStartAge
            val annuals = (0 until 10).map { offset ->
                val annualYear = cycleStartYear + offset
                val annualStem = floorMod(annualYear - 4, 10)
                val annualBranch = floorMod(annualYear - 4, 12)
                BaziAnnual(
                    year = annualYear,
                    age = annualYear - local.year,
                    pillar = pillar(annualStem, annualBranch),
                    tenGod = tenGod(dayStem, annualStem),
                )
            }
            BaziLuckCycle(
                index = index + 1,
                startAge = cycleStartAge,
                endAge = cycleStartAge + 9,
                startYear = cycleStartYear,
                endYear = cycleStartYear + 9,
                pillar = cyclePillar,
                tenGod = tenGod(dayStem, cycleStem),
                annuals = annuals,
            )
        }

        val chenggu = runCatching {
            val lunar = Solar.fromYmdHms(
                trueSolar.year, trueSolar.monthValue, trueSolar.dayOfMonth,
                trueSolar.hour, trueSolar.minute, trueSolar.second,
            ).lunar
            val cg = classics.getAsJsonObject("chenggu") ?: return@runCatching null
            val lunarMonth = abs(lunar.month)
            val lunarDay = lunar.day
            val yearQian = cg.getAsJsonArray("year").get(floorMod(lunar.year - 4, 60)).asInt
            val monthQian = cg.getAsJsonArray("month").get((lunarMonth - 1).coerceIn(0, 11)).asInt
            val dayQian = cg.getAsJsonArray("day").get((lunarDay - 1).coerceIn(0, 29)).asInt
            val hourQian = cg.getAsJsonArray("hour").get(hourBranch.coerceIn(0, 11)).asInt
            val totalQian = yearQian + monthQian + dayQian + hourQian
            BaziChenggu(
                gender = gender,
                lunarYearGanZhi = lunar.yearInGanZhi,
                lunarDateLabel = "${lunar.yearInGanZhi}年${lunar.monthInChinese}月${lunar.dayInChinese}",
                isLeapMonth = lunar.month < 0,
                lunarMonth = lunarMonth,
                lunarDay = lunarDay,
                hourBranchName = ZHI[hourBranch.coerceIn(0, 11)],
                yearQian = yearQian,
                monthQian = monthQian,
                dayQian = dayQian,
                hourQian = hourQian,
                totalQian = totalQian,
                weightLabel = qianLabel(totalQian),
                malePoem = cg.getAsJsonObject("male")?.get(totalQian.toString())?.asString.orEmpty(),
                femalePoem = cg.getAsJsonObject("female")?.get(totalQian.toString())?.asString.orEmpty(),
            )
        }.getOrNull()

        return BaziResult(
            localDateTime = local,
            trueSolarDateTime = trueSolar,
            zoneId = zoneId,
            city = city,
            yearPillar = yearPillar,
            monthPillar = monthPillar,
            dayPillar = dayPillar,
            hourPillar = hourPillar,
            dayMaster = GAN[dayStem],
            dayMasterElement = ELEMENTS[STEM_ELEMENT[dayStem]],
            zodiac = ZODIAC[yearBranch],
            monthTermName = TERM_NAMES.getOrElse(latestTerm.index) { "立春" },
            monthOrder = monthOrder,
            elementCounts = counts.toList(),
            tenGods = listOf(
                tenGod(dayStem, yearStem),
                tenGod(dayStem, monthStem),
                "日主",
                tenGod(dayStem, hourStem),
            ),
            tiaoHouUse = tiaoHou?.get("use")?.asString.orEmpty(),
            tiaoHouText = tiaoHou?.get("text")?.asString.orEmpty(),
            dayHourGeneral = dayHourGeneral,
            dayHourSpecific = dayHourSpecific,
            dayHourPoem = dayHourPoem,
            dayHourClosing = dayHourClosing,
            luckDirection = if (forward) "顺排" else "逆排",
            luckStartAge = luckStartAge,
            luckStartMonths = luckStartMonths,
            luckCycles = luckCycles,
            chenggu = chenggu,
        )
    }

    private fun pillar(stemIndex: Int, branchIndex: Int): BaziPillar {
        val key = GAN[stemIndex] + ZHI[branchIndex]
        val naYin = classics.getAsJsonObject("nayin")
            ?.getAsJsonObject(key)
            ?.get("name")
            ?.asString
            .orEmpty()
        return BaziPillar(stemIndex, branchIndex, GAN[stemIndex], ZHI[branchIndex], naYin)
    }

    private fun tenGod(dayStem: Int, otherStem: Int): String {
        val dayElement = STEM_ELEMENT[dayStem]
        val otherElement = STEM_ELEMENT[otherStem]
        val samePolarity = dayStem % 2 == otherStem % 2
        return when {
            dayElement == otherElement -> if (samePolarity) "比肩" else "劫财"
            (dayElement + 1) % 5 == otherElement -> if (samePolarity) "食神" else "伤官"
            (dayElement + 2) % 5 == otherElement -> if (samePolarity) "偏财" else "正财"
            (otherElement + 2) % 5 == dayElement -> if (samePolarity) "七杀" else "正官"
            (otherElement + 1) % 5 == dayElement -> if (samePolarity) "偏印" else "正印"
            else -> "—"
        }
    }

    private fun julianDayNumber(date: LocalDate): Long {
        val a = (14 - date.monthValue) / 12
        val y = date.year + 4800 - a
        val m = date.monthValue + 12 * a - 3
        return date.dayOfMonth.toLong() + (153L * m + 2) / 5 + 365L * y + y / 4 - y / 100 + y / 400 - 32045
    }

    private fun floorMod(value: Int, modulus: Int): Int = ((value % modulus) + modulus) % modulus
    private fun floorModLong(value: Long, modulus: Int): Int {
        val m = modulus.toLong()
        return (((value % m) + m) % m).toInt()
    }

    private fun qianLabel(qian: Int): String {
        val liang = qian / 10
        val remainder = qian % 10
        return when {
            liang <= 0 -> "${remainder}钱"
            remainder == 0 -> "${liang}两"
            else -> "${liang}两${remainder}钱"
        }
    }

    fun elementName(index: Int): String = ELEMENTS.getOrElse(index) { "—" }
    fun branchElementName(branchIndex: Int): String = ELEMENTS.getOrElse(BRANCH_ELEMENT.getOrElse(branchIndex) { 0 }) { "—" }
    fun gan(index: Int): String = GAN.getOrElse(index) { "—" }
    fun zhi(index: Int): String = ZHI.getOrElse(index) { "—" }
}
