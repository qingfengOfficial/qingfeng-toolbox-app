package com.toolbox.allinone.clock

data class AlarmItem(
    val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val enabled: Boolean = true,
    val repeatDays: List<Int> = emptyList(), // 1=周一..7=周日, empty=一次
    val vibrate: Boolean = true,
    val ringtone: String = "默认",
    val snoozeMinutes: Int = 5
) {
    val repeatText: String
        get() = when {
            repeatDays.isEmpty() -> "一次"
            repeatDays.toSet() == setOf(1, 2, 3, 4, 5) -> "工作日"
            repeatDays.toSet() == setOf(6, 7) -> "周末"
            repeatDays.toSet() == setOf(1, 2, 3, 4, 5, 6, 7) -> "每天"
            else -> {
                val names = mapOf(1 to "周一", 2 to "周二", 3 to "周三", 4 to "周四", 5 to "周五", 6 to "周六", 7 to "周日")
                repeatDays.sorted().mapNotNull { names[it] }.joinToString(" ")
            }
        }

    val timeText: String get() = "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}
