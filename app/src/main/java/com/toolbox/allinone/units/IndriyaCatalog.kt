package com.toolbox.allinone.units

import tech.units.indriya.unit.Units
import javax.measure.MetricPrefix
import javax.measure.Quantity
import javax.measure.Unit

data class IndriyaUnitEntry(
    val name: String,
    val factor: Double,
)

data class IndriyaUnitCategory(
    val name: String,
    val entries: List<IndriyaUnitEntry>,
)

/**
 * R76 / 开源清单 #41：单位换算增强。
 * 直接依赖 JSR-385 unit-api 2.2 + Indriya 2.2.4（BSD-3-Clause），用其 SI 单位注册表与 UnitConverter
 * 计算转换系数，补充电学、磁学、放射性、光学、压力与 SI 前缀类别；温度偏移由原换算器单独处理。
 */
object IndriyaCatalog {
    private fun <Q : Quantity<Q>> entry(name: String, unit: Unit<Q>, base: Unit<Q>): IndriyaUnitEntry {
        val factor = unit.getConverterTo(base).convert(1.0).toDouble()
        return IndriyaUnitEntry(name, factor)
    }

    fun categories(): List<IndriyaUnitCategory> = listOf(
        IndriyaUnitCategory(
            "电流（SI）",
            listOf(
                entry("微安 μA", MetricPrefix.MICRO(Units.AMPERE), Units.AMPERE),
                entry("毫安 mA", MetricPrefix.MILLI(Units.AMPERE), Units.AMPERE),
                entry("安培 A", Units.AMPERE, Units.AMPERE),
                entry("千安 kA", MetricPrefix.KILO(Units.AMPERE), Units.AMPERE),
            ),
        ),
        IndriyaUnitCategory(
            "电压（SI）",
            listOf(
                entry("微伏 μV", MetricPrefix.MICRO(Units.VOLT), Units.VOLT),
                entry("毫伏 mV", MetricPrefix.MILLI(Units.VOLT), Units.VOLT),
                entry("伏特 V", Units.VOLT, Units.VOLT),
                entry("千伏 kV", MetricPrefix.KILO(Units.VOLT), Units.VOLT),
                entry("兆伏 MV", MetricPrefix.MEGA(Units.VOLT), Units.VOLT),
            ),
        ),
        IndriyaUnitCategory(
            "电阻（SI）",
            listOf(
                entry("毫欧 mΩ", MetricPrefix.MILLI(Units.OHM), Units.OHM),
                entry("欧姆 Ω", Units.OHM, Units.OHM),
                entry("千欧 kΩ", MetricPrefix.KILO(Units.OHM), Units.OHM),
                entry("兆欧 MΩ", MetricPrefix.MEGA(Units.OHM), Units.OHM),
            ),
        ),
        IndriyaUnitCategory(
            "电导（SI）",
            listOf(
                entry("微西 μS", MetricPrefix.MICRO(Units.SIEMENS), Units.SIEMENS),
                entry("毫西 mS", MetricPrefix.MILLI(Units.SIEMENS), Units.SIEMENS),
                entry("西门子 S", Units.SIEMENS, Units.SIEMENS),
                entry("千西 kS", MetricPrefix.KILO(Units.SIEMENS), Units.SIEMENS),
            ),
        ),
        IndriyaUnitCategory(
            "电荷（SI）",
            listOf(
                entry("纳库 nC", MetricPrefix.NANO(Units.COULOMB), Units.COULOMB),
                entry("微库 μC", MetricPrefix.MICRO(Units.COULOMB), Units.COULOMB),
                entry("毫库 mC", MetricPrefix.MILLI(Units.COULOMB), Units.COULOMB),
                entry("库仑 C", Units.COULOMB, Units.COULOMB),
            ),
        ),
        IndriyaUnitCategory(
            "电容（SI）",
            listOf(
                entry("皮法 pF", MetricPrefix.PICO(Units.FARAD), Units.FARAD),
                entry("纳法 nF", MetricPrefix.NANO(Units.FARAD), Units.FARAD),
                entry("微法 μF", MetricPrefix.MICRO(Units.FARAD), Units.FARAD),
                entry("毫法 mF", MetricPrefix.MILLI(Units.FARAD), Units.FARAD),
                entry("法拉 F", Units.FARAD, Units.FARAD),
            ),
        ),
        IndriyaUnitCategory(
            "电感（SI）",
            listOf(
                entry("纳亨 nH", MetricPrefix.NANO(Units.HENRY), Units.HENRY),
                entry("微亨 μH", MetricPrefix.MICRO(Units.HENRY), Units.HENRY),
                entry("毫亨 mH", MetricPrefix.MILLI(Units.HENRY), Units.HENRY),
                entry("亨利 H", Units.HENRY, Units.HENRY),
            ),
        ),
        IndriyaUnitCategory(
            "磁通量（SI）",
            listOf(
                entry("微韦 μWb", MetricPrefix.MICRO(Units.WEBER), Units.WEBER),
                entry("毫韦 mWb", MetricPrefix.MILLI(Units.WEBER), Units.WEBER),
                entry("韦伯 Wb", Units.WEBER, Units.WEBER),
            ),
        ),
        IndriyaUnitCategory(
            "磁感应强度（SI）",
            listOf(
                entry("纳特 nT", MetricPrefix.NANO(Units.TESLA), Units.TESLA),
                entry("微特 μT", MetricPrefix.MICRO(Units.TESLA), Units.TESLA),
                entry("毫特 mT", MetricPrefix.MILLI(Units.TESLA), Units.TESLA),
                entry("特斯拉 T", Units.TESLA, Units.TESLA),
            ),
        ),
        IndriyaUnitCategory(
            "放射性活度（SI）",
            listOf(
                entry("贝可 Bq", Units.BECQUEREL, Units.BECQUEREL),
                entry("千贝可 kBq", MetricPrefix.KILO(Units.BECQUEREL), Units.BECQUEREL),
                entry("兆贝可 MBq", MetricPrefix.MEGA(Units.BECQUEREL), Units.BECQUEREL),
                entry("吉贝可 GBq", MetricPrefix.GIGA(Units.BECQUEREL), Units.BECQUEREL),
            ),
        ),
        IndriyaUnitCategory(
            "吸收剂量（SI）",
            listOf(
                entry("微戈瑞 μGy", MetricPrefix.MICRO(Units.GRAY), Units.GRAY),
                entry("毫戈瑞 mGy", MetricPrefix.MILLI(Units.GRAY), Units.GRAY),
                entry("戈瑞 Gy", Units.GRAY, Units.GRAY),
            ),
        ),
        IndriyaUnitCategory(
            "等效剂量（SI）",
            listOf(
                entry("微希沃 μSv", MetricPrefix.MICRO(Units.SIEVERT), Units.SIEVERT),
                entry("毫希沃 mSv", MetricPrefix.MILLI(Units.SIEVERT), Units.SIEVERT),
                entry("希沃特 Sv", Units.SIEVERT, Units.SIEVERT),
            ),
        ),
        IndriyaUnitCategory(
            "压力（SI）",
            listOf(
                entry("帕 Pa", Units.PASCAL, Units.PASCAL),
                entry("千帕 kPa", MetricPrefix.KILO(Units.PASCAL), Units.PASCAL),
                entry("兆帕 MPa", MetricPrefix.MEGA(Units.PASCAL), Units.PASCAL),
                entry("吉帕 GPa", MetricPrefix.GIGA(Units.PASCAL), Units.PASCAL),
            ),
        ),
        IndriyaUnitCategory(
            "质量（SI 扩展）",
            listOf(
                entry("微克 μg", MetricPrefix.MICRO(Units.GRAM), Units.GRAM),
                entry("毫克 mg", MetricPrefix.MILLI(Units.GRAM), Units.GRAM),
                entry("克 g", Units.GRAM, Units.GRAM),
                entry("千克 kg", Units.KILOGRAM, Units.GRAM),
                entry("吨 t", MetricPrefix.KILO(Units.KILOGRAM), Units.GRAM),
            ),
        ),
        IndriyaUnitCategory(
            "时间（SI 扩展）",
            listOf(
                entry("纳秒 ns", MetricPrefix.NANO(Units.SECOND), Units.SECOND),
                entry("微秒 μs", MetricPrefix.MICRO(Units.SECOND), Units.SECOND),
                entry("毫秒 ms", MetricPrefix.MILLI(Units.SECOND), Units.SECOND),
                entry("秒 s", Units.SECOND, Units.SECOND),
                entry("分钟 min", Units.MINUTE, Units.SECOND),
            ),
        ),
        IndriyaUnitCategory(
            "发光强度（SI）",
            listOf(
                entry("毫坎德拉 mcd", MetricPrefix.MILLI(Units.CANDELA), Units.CANDELA),
                entry("坎德拉 cd", Units.CANDELA, Units.CANDELA),
            ),
        ),
        IndriyaUnitCategory(
            "光通量（SI）",
            listOf(
                entry("毫流明 mlm", MetricPrefix.MILLI(Units.LUMEN), Units.LUMEN),
                entry("流明 lm", Units.LUMEN, Units.LUMEN),
            ),
        ),
        IndriyaUnitCategory(
            "光照度（SI）",
            listOf(
                entry("勒克斯 lx", Units.LUX, Units.LUX),
                entry("千勒克斯 klx", MetricPrefix.KILO(Units.LUX), Units.LUX),
            ),
        ),
    )
}