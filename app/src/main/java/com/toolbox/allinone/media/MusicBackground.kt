package com.toolbox.allinone.media

/**
 * R97：后台播放（music_background_*）纯模型。
 *
 * 20 条中文文案与参考 1.1.5 的 `music_background_*` 语义一一对应；状态判定为纯 Kotlin/JVM
 * 逻辑，系统查询与设置页跳转在 [MusicBackgroundController] / [MusicBackgroundSheet] 中完成。
 */
object MusicBackgroundText {
    const val AUTOSTART = "自启动"
    const val AUTOSTART_DESC = "为本应用开启自启动"
    const val BATTERY_OPT = "忽略电池优化"
    const val BATTERY_OPT_OFF = "点按允许，减少后台播放被系统中断"
    const val BATTERY_OPT_ON = "已允许"
    const val BLOCKED_TEXT = "系统未允许播放服务在前台运行。后台播放可以继续，暂停或缓冲时应用可能被系统冻结。"
    const val CHANNEL_TEXT = "「%1\$s」通知已关闭，通知栏与锁屏不显示播放控制。"
    const val DETAILS = "应用详情"
    const val DETAILS_DESC = "允许本应用在后台运行"
    const val NOTIFICATIONS = "播放通知"
    const val NOTIFICATIONS_OFF = "点按开启，通知栏与锁屏显示播放控制"
    const val NOTIFICATIONS_ON = "已开启"
    const val OK = "后台播放正常"
    const val OK_TEXT = "播放时通知栏与锁屏显示播放控制，切到后台后继续播放。"
    const val POWER = "省电策略"
    const val POWER_DESC = "在应用详情中选择「无限制」"
    const val RESTRICTED = "后台播放受限"
    const val RESTRICTED_DESC = "后台播放可能被系统中断，点按查看设置方法"
    const val STEPS = "所需设置"
    const val TITLE = "后台播放"

    // 清风自有操作文案（不属于参考 20 条）。
    const val REFRESH = "刷新状态"
    const val CLOSE = "关闭"
    const val CHANNEL_NAME = "音乐播放"
}

data class MusicBackgroundState(
    val notificationsEnabled: Boolean = true,
    val channelEnabled: Boolean = true,
    val ignoringBatteryOptimizations: Boolean = false,
    val backgroundRestricted: Boolean = false,
)

object MusicBackgroundRules {
    /** 后台播放健康：通知总开关、播放通道、电池优化白名单与系统后台限制均正常。 */
    fun isHealthy(state: MusicBackgroundState): Boolean =
        state.notificationsEnabled &&
            state.channelEnabled &&
            state.ignoringBatteryOptimizations &&
            !state.backgroundRestricted

    fun statusLabel(state: MusicBackgroundState): String =
        if (isHealthy(state)) MusicBackgroundText.OK else MusicBackgroundText.RESTRICTED

    fun statusText(state: MusicBackgroundState): String =
        if (isHealthy(state)) MusicBackgroundText.OK_TEXT else MusicBackgroundText.RESTRICTED_DESC

    fun notificationLabel(enabled: Boolean): String =
        if (enabled) MusicBackgroundText.NOTIFICATIONS_ON else MusicBackgroundText.NOTIFICATIONS_OFF

    fun batteryOptLabel(enabled: Boolean): String =
        if (enabled) MusicBackgroundText.BATTERY_OPT_ON else MusicBackgroundText.BATTERY_OPT_OFF

    fun channelText(channelName: String = MusicBackgroundText.CHANNEL_NAME): String =
        MusicBackgroundText.CHANNEL_TEXT.replace("%1\$s", channelName)

    /** 实际需要用户处理的设置项（用于面板「所需设置」摘要）。 */
    fun pendingSteps(state: MusicBackgroundState): List<String> = buildList {
        if (!state.notificationsEnabled || !state.channelEnabled) add(MusicBackgroundText.NOTIFICATIONS)
        if (!state.ignoringBatteryOptimizations) add(MusicBackgroundText.BATTERY_OPT)
        if (state.backgroundRestricted) add(MusicBackgroundText.POWER)
    }

    fun overviewText(state: MusicBackgroundState): String {
        val pending = pendingSteps(state)
        return if (pending.isEmpty()) MusicBackgroundText.OK_TEXT
        else MusicBackgroundText.RESTRICTED_DESC
    }
}
