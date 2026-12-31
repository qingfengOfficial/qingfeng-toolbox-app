package com.toolbox.allinone.filetools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalThemeDark

/**
 * MT 管理器风格的本地视觉令牌（仅借鉴暗色顶栏 / 浅色纸面 / 单强调色 / 深色图标底托的布局语言）。
 * 不使用 MT 管理器的源码、图标、Logo 或品牌素材。
 */
data class MtPalette(
    val dark: Boolean,
    val topBar: Color,
    val onTopBar: Color,
    val topBarSub: Color,
    val paper: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val divider: Color,
    val accent: Color,
    val accentSoft: Color,
    val tile: Color,
    val tileGlyph: Color,
    val bottomBar: Color,
)

object MtColors {
    val Blue = Color(0xFF1E88E5)
    val Green = Color(0xFF43A047)
    val Orange = Color(0xFFFB8C00)
    val Purple = Color(0xFF8E24AA)
    val Red = Color(0xFFE53935)
    val Teal = Color(0xFF00897B)
    val Grey = Color(0xFF757575)
    val Yellow = Color(0xFFF9A825)
}

fun mtPalette(dark: Boolean): MtPalette = if (dark) {
    MtPalette(
        dark = true,
        topBar = Color(0xFF1F1F1F),
        onTopBar = Color(0xFFFFFFFF),
        topBarSub = Color(0xFFA6A6A6),
        paper = Color(0xFF121212),
        surface = Color(0xFF1C1C1C),
        ink = Color(0xFFEDEDED),
        muted = Color(0xFF9A9A9A),
        divider = Color(0xFF2C2C2C),
        accent = Color(0xFF64B5F6),
        accentSoft = Color(0xFF13324A),
        tile = Color(0xFF303030),
        tileGlyph = Color(0xFFEDEDED),
        bottomBar = Color(0xFF1A1A1A),
    )
} else {
    MtPalette(
        dark = false,
        topBar = Color(0xFF303030),
        onTopBar = Color(0xFFFFFFFF),
        topBarSub = Color(0xFFBDBDBD),
        paper = Color(0xFFFAFAFA),
        surface = Color(0xFFFAFAFA),
        ink = Color(0xFF1F1F1F),
        muted = Color(0xFF757575),
        divider = Color(0xFFE6E6E6),
        accent = Color(0xFF1E88E5),
        accentSoft = Color(0xFFE3F2FD),
        tile = Color(0xFF252525),
        tileGlyph = Color(0xFFFFFFFF),
        bottomBar = Color(0xFFFAFAFA),
    )
}

@Composable
fun rememberMtPalette(): MtPalette {
    val dark = LocalThemeDark.current
    return remember(dark) { mtPalette(dark) }
}

/** 暗色顶栏：返回 + 大标题 + 一行摘要 + 右侧动作图标，仿 MT 主界面信息层级。 */
@Composable
fun MtTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val p = rememberMtPalette()
    Surface(modifier.fillMaxWidth(), color = p.topBar, contentColor = p.onTopBar, shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(58.dp).padding(start = 2.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = p.onTopBar, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f).padding(start = 2.dp, end = 6.dp)) {
                Text(
                    title,
                    color = p.onTopBar,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    color = p.topBarSub,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions()
        }
    }
}

/** MT 文件列表的深色圆角图标底托 + 右下角彩色类型角标。 */
@Composable
fun MtIconTile(
    glyph: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    badgeText: String? = null,
    badgeColor: Color = MtColors.Blue,
    glyphTint: Color? = null,
) {
    val p = rememberMtPalette()
    Box(modifier.size(size)) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .size(size - 4.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(p.tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(glyph, null, tint = glyphTint ?: p.tileGlyph, modifier = Modifier.size(size * 0.48f))
        }
        if (!badgeText.isNullOrBlank()) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(if (badgeText.length > 1) 22.dp else 18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    badgeText,
                    color = Color.White,
                    fontSize = if (badgeText.length > 1) 8.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 主题色小字分组标题，对应 MT 设置/信息页的分组标签。 */
@Composable
fun MtSectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    val p = rememberMtPalette()
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = p.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun MtDivider(modifier: Modifier = Modifier, insetStart: Dp = 16.dp) {
    val p = rememberMtPalette()
    Box(modifier.fillMaxWidth().padding(start = insetStart).height(0.6.dp).background(p.divider))
}

/** 扁平键值行：左侧灰色标签，右侧近黑值；支持等宽字体展示签名/哈希。 */
@Composable
fun MtInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    valueColor: Color? = null,
) {
    val p = rememberMtPalette()
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = p.muted, fontSize = 13.sp, modifier = Modifier.width(88.dp).padding(top = 1.dp))
        Text(
            value,
            color = valueColor ?: p.ink,
            fontSize = if (mono) 12.sp else 14.sp,
            lineHeight = if (mono) 17.sp else 20.sp,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 扁平小标题 + 说明行（设置/信息项风格）。 */
@Composable
fun MtPreferenceRow(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = rememberMtPalette()
    val base = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Row(base.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (summary.isNotBlank()) {
                Text(summary, color = p.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

/** 底部等距图标工具栏（无文字标签），对应 MT 主界面底部工具栏。 */
data class MtBarAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun MtBottomBar(actions: List<MtBarAction>, modifier: Modifier = Modifier) {
    val p = rememberMtPalette()
    Surface(modifier.fillMaxWidth(), color = p.bottomBar, shadowElevation = 8.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(54.dp)) {
            actions.forEach { action ->
                val tint = when {
                    !action.enabled -> p.muted.copy(alpha = 0.35f)
                    action.active -> p.accent
                    else -> p.ink
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = action.enabled, onClick = action.onClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(action.icon, contentDescription = action.label, tint = tint, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/** 棱角较小的 MT 风格按钮：主操作实心强调色，次操作细描边。 */
@Composable
fun MtButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
) {
    val p = rememberMtPalette()
    val bg = when {
        !enabled -> p.divider
        filled -> p.accent
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> p.muted
        filled -> Color.White
        else -> p.accent
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(4.dp),
        color = bg,
        border = if (filled) null else BorderStroke(1.dp, if (enabled) p.accent else p.divider),
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}
