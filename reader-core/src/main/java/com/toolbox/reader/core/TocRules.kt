package com.toolbox.reader.core

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** Legado `TxtTocRule` 的最小可移植形态（去掉 Room 实体与界面字段）。 */
data class TocRule(
    val id: Int,
    val enable: Boolean,
    val name: String,
    val rule: String,
    val serialNumber: Int = 0,
)

/**
 * Legado 内置 TXT 目录规则。
 *
 * 数据来自 Legado `app/src/main/assets/defaultData/txtTocRule.json`，
 * 以资源文件形式随模块分发，避免把 26 条正则硬编码进 Kotlin（`$`、反斜杠转义极易写错）。
 */
object LegadoTocRules {

    private val gson = Gson()
    private val listType = object : TypeToken<List<TocRule>>() {}.type

    fun parse(json: String): List<TocRule> {
        val rules: List<TocRule> = gson.fromJson(json, listType) ?: emptyList()
        return rules.filter { it.rule.isNotBlank() }.sortedBy { it.serialNumber }
    }

    fun enabled(json: String): List<TocRule> = parse(json).filter { it.enable }
}
