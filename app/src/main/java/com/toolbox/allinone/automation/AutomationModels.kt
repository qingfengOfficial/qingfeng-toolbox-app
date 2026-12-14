package com.toolbox.allinone.automation

/** A local automation rule. Day values are Monday=1 ... Sunday=7. Empty means one-shot. */
data class AutomationRule(
    val id: Long,
    val name: String,
    val enabled: Boolean = true,
    val hour: Int = 9,
    val minute: Int = 0,
    val repeatDays: Set<Int> = emptySet(),
    val action: AutomationAction = AutomationAction.Notify,
    val message: String = "清风工具箱提醒",
    val route: String = "",
    val lastRunAt: Long = 0L,
) {
    fun normalized(): AutomationRule = copy(
        name = name.trim().ifBlank { "未命名规则" }.take(40),
        hour = hour.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59),
        repeatDays = repeatDays.filter { it in 1..7 }.toSet(),
        message = message.trim().ifBlank { "清风工具箱提醒" }.take(240),
        route = AutomationRoutes.normalize(route),
    )
}

enum class AutomationAction(val label: String) {
    Notify("发送通知"),
    NotifyAndOpen("通知并打开功能"),
}

object AutomationRoutes {
    private val allowed = setOf(
        "home", "weather", "clock", "calendar", "tools", "statistics", "favorites",
        "tool_calc", "tool_converter", "tool_currency", "tool_text", "tool_memo",
        "tool_qrcode", "tool_random", "tool_password", "compass", "tool_level",
        "tool_flash", "tool_magnifier", "tool_infrared", "tool_color", "tool_icons",
        "tool_device", "tool_speed", "tool_health", "tool_index", "file_tools",
        "file_share", "file_cleaner", "file_insights", "conversion_tasks", "theme_studio",
        "notification_center", "permission_center", "system_logs", "automation",
        "life_tools", "life_wish_capsule", "life_decision", "life_weekly_review",
        "life_growth_tree", "life_timeline"
    )

    fun normalize(route: String): String = route.trim().takeIf { it in allowed }.orEmpty()
    fun all(): List<String> = allowed.sorted()
}
