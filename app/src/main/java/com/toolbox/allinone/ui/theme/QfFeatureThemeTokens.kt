package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp

/**
 * 功能自有主题的 Material Shapes：由功能自己的风格与圆角尺度生成。
 *
 * 功能模块（音乐 / 视频 / 阅读 / 影厅）只覆写 ColorScheme 是不够的：
 * MaterialTheme 的 shapes / typography 仍会继承全局主题，导致全局 iOS/玻璃/暖纸的圆角与字阶
 * 渗进功能页面。统一通过本函数生成 Shapes，iOS/玻璃使用 G2 连续圆角，其余走圆角。
 */
fun qfShapesForStyle(style: ThemeStyle, scale: QfShapeScale): Shapes {
    fun shape(dp: Dp) = if (style == ThemeStyle.IOS || style == ThemeStyle.GLASS) {
        QfContinuousShape(dp)
    } else {
        RoundedCornerShape(dp)
    }
    return Shapes(
        extraSmall = shape(scale.extraSmall),
        small = shape(scale.small),
        medium = shape(scale.medium),
        large = shape(scale.large),
        extraLarge = shape(scale.extraLarge),
    )
}
