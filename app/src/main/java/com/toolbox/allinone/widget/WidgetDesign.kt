package com.toolbox.allinone.widget

/**
 * 清风桌面小组件统一设计令牌。
 *
 * 由于当前工程采用 RemoteViews 运行时渲染，这里使用原生 px/dp/sp 数值与颜色值，
 * 避免引入另一套 Glance/Compose 运行时。设计层和数据层仍保持独立。
 */
object WidgetDesign {
    const val CARD_RADIUS_DP = 22
    const val CARD_PADDING_COMPACT_DP = 16
    const val CARD_PADDING_SMALL_DP = 14
    const val CARD_PADDING_WIDE_DP = 18
    const val ICON_SIZE_COMPACT_DP = 32
    const val ICON_SIZE_SMALL_DP = 28
    const val PRIMARY_TEXT_COMPACT_SP = 34f
    const val PRIMARY_TEXT_SMALL_SP = 28f
    const val PRIMARY_TEXT_WIDE_SP = 38f
    const val SECONDARY_TEXT_SP = 12f
    const val TERTIARY_TEXT_SP = 11f

    // iOS 系统组件色板：标签黑、次级灰、系统蓝，浅色底接近 systemGroupedBackground。
    const val TEXT_PRIMARY_LIGHT = 0xFF1C1C1E.toInt()
    const val TEXT_SECONDARY_LIGHT = 0xFF6E6E73.toInt()
    const val ACCENT_LIGHT = 0xFF007AFF.toInt()
    const val SURFACE_LIGHT = 0xFFF7F7FA.toInt()
    const val BORDER_LIGHT = 0x14000000

    // 深色对应 iOS label / secondaryLabel / systemBlue 与 systemBackground。
    const val TEXT_PRIMARY_DARK = 0xFFFFFFFF.toInt()
    const val TEXT_SECONDARY_DARK = 0xFFEBEBF5.toInt()
    const val ACCENT_DARK = 0xFF0A84FF.toInt()
    const val SURFACE_DARK = 0xFF1C1C1E.toInt()
    const val BORDER_DARK = 0x1FFFFFFF

    const val GREEN = 0xFF34C759.toInt()
    const val BLUE = 0xFF007AFF.toInt()
    const val RED = 0xFFFF3B30.toInt()
    const val DOT_INACTIVE_LIGHT = 0xFFE5E5EA.toInt()
    const val DOT_INACTIVE_DARK = 0xFF3A3A3C.toInt()
}
