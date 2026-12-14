package com.toolbox.allinone.statistics

data class StatisticsCapability(
    val id: String,
    val title: String,
    val supported: Boolean,
    val description: String
)

val statisticsCapabilities = listOf(
    StatisticsCapability("steps", "健康/活动", true, "来自本地计步记录"),
    StatisticsCapability("life_tools", "生活工具", true, "来自工具使用与生活记录"),
    StatisticsCapability("memo", "备忘录", true, "来自备忘录创建/修改记录"),
    StatisticsCapability("mood", "情绪热力", true, "存在情绪记录时自动出现"),
    StatisticsCapability("gaokao", "高考备考", false, "待高考业务数据表接入"),
    StatisticsCapability("time_budget", "时间开销", false, "待时间开销结构化记录接入"),
    StatisticsCapability("expense", "消费分布", false, "待消费结构化记录接入")
)
