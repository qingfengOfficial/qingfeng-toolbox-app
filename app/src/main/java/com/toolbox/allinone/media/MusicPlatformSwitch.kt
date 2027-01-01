package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.ThemeStyle

/**
 * 统一的「音源平台切换」按钮：带主题色浅底、描边、双向切换图标和下拉箭头，
 * 用在发现页搜索条与独立搜索页，替换此前几乎隐形的纯文字下拉入口。
 */
@Composable
internal fun MusicPlatformSwitchButton(
    platform: MusicSourceStore.SearchPlatform,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val style = LocalThemeStyle.current
    val dark = LocalThemeDark.current
    // 形状/底色/描边按全局主题风格切换：iOS 与液态玻璃走胶囊与中性玻璃，暖纸柔和圆角，原生/Google 各自保持语言。
    val shape = when (style) {
        ThemeStyle.IOS, ThemeStyle.GLASS, ThemeStyle.GOOGLE -> RoundedCornerShape(50)
        ThemeStyle.VOYAGE -> RoundedCornerShape(14.dp)
        ThemeStyle.NATIVE -> RoundedCornerShape(14.dp)
    }
    val container = when (style) {
        ThemeStyle.IOS -> scheme.surfaceVariant.copy(alpha = 0.62f)
        ThemeStyle.GLASS -> scheme.surface.copy(alpha = if (dark) 0.42f else 0.64f)
        ThemeStyle.VOYAGE -> scheme.primary.copy(alpha = 0.11f)
        ThemeStyle.GOOGLE -> scheme.secondaryContainer.copy(alpha = 0.85f)
        ThemeStyle.NATIVE -> scheme.primary.copy(alpha = 0.13f)
    }
    val borderColor = when (style) {
        ThemeStyle.IOS -> scheme.outlineVariant.copy(alpha = 0.35f)
        ThemeStyle.GLASS -> scheme.primary.copy(alpha = 0.42f)
        ThemeStyle.VOYAGE -> scheme.primary.copy(alpha = 0.42f)
        ThemeStyle.GOOGLE -> scheme.outlineVariant.copy(alpha = 0.35f)
        ThemeStyle.NATIVE -> scheme.primary.copy(alpha = 0.42f)
    }
    val accent = when (style) {
        ThemeStyle.GOOGLE -> scheme.onSecondaryContainer
        ThemeStyle.IOS -> scheme.primary
        else -> scheme.primary
    }
    Surface(
        onClick = onClick,
        shape = shape,
        color = container,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = if (style == ThemeStyle.GLASS) 3.dp else 0.dp,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp).then(if (compact) Modifier.padding(vertical = 6.dp) else Modifier.padding(vertical = 8.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                Icons.Default.SwapHoriz,
                contentDescription = "切换音乐平台",
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                "平台",
                color = if (style == ThemeStyle.GOOGLE) scheme.onSecondaryContainer.copy(alpha = 0.72f) else scheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                platform.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
            )
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
