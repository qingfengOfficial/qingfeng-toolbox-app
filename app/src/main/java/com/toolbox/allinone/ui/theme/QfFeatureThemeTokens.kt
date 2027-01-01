package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes

/**
 * 功能自有主题的 Material Shapes：由功能自己的风格与圆角尺度生成。
 *
 * 功能模块（音乐 / 视频 / 阅读 / 影厅）只覆写 ColorScheme 是不够的：
 * MaterialTheme 的 shapes / typography 仍会继承全局主题，导致全局 iOS/玻璃/暖纸的圆角与字阶
 * 渗进功能页面。统一通过本函数生成 Shapes；Material `Shapes` 只接受 CornerBasedShape，
 * 这里按其圆角尺度生成 RoundedCornerShape（自绘 G2 连续圆角仍由功能内 QfContinuousShape 提供）。
 */
fun qfShapesForStyle(style: ThemeStyle, scale: QfShapeScale): Shapes {
    return Shapes(
        extraSmall = RoundedCornerShape(scale.extraSmall),
        small = RoundedCornerShape(scale.small),
        medium = RoundedCornerShape(scale.medium),
        large = RoundedCornerShape(scale.large),
        extraLarge = RoundedCornerShape(scale.extraLarge),
    )
}
