package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.LocalThemeDark

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** 音乐模块各 tab 的顶部副标题文案 */
internal fun musicTopBarSubtitle(tab: MusicNavTab): String = when (tab) {
    MusicNavTab.DISCOVER -> "今日音乐推荐"
    MusicNavTab.PLAYLIST -> "我的歌单收藏"
    MusicNavTab.LOCAL -> "本地下载歌曲"
    MusicNavTab.CLOUD -> "已收藏歌曲"
    MusicNavTab.MINE -> "个人信息与设置"
}

/**
 * 音乐模块统一悬浮顶栏（round10s 重写：Box + glassBrush 玻璃结构，对照主界面 LiquidCapsuleNav）。
 * 悬浮在内容之上：标题 + 副标题，右侧音源生态入口。
 * 深色=半透明深蓝灰玻璃，浅色=不透明浅灰渐变；零实色块，杜绝黑边/白块。
 */
@Composable
fun MusicTopBar(
    tab: MusicNavTab,
    onOpenEcosystem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = LocalThemeDark.current
    val isNative = MusicThemeState.isNative()
    val isIos = MusicThemeState.isIos()
    val isVoyage = MusicThemeState.isVoyage()
    val shape = when {
        isVoyage -> RoundedCornerShape(18.dp)
        isNative -> RoundedCornerShape(18.dp)
        isIos -> MobiGlass.iosShape()
        else -> RoundedCornerShape(30.dp)
    }
    val sliderColor = when {
        isVoyage -> MusicVoyage.Clay
        isNative -> MaterialTheme.colorScheme.secondaryContainer
        isIos -> MobiGlass.iosSlider(isDark)
        else -> MobiGlass.slider(isDark)
    }
    val barBrush: androidx.compose.ui.graphics.Brush = when {
        isVoyage -> MusicVoyage.panelBrush(isDark)
        isNative -> androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surface)
        isIos -> MobiGlass.iosBrush(isDark)
        else -> MobiGlass.glassBrush(isDark)
    }
    val titleInk = if (isVoyage) MusicVoyage.ink(isDark) else MaterialTheme.colorScheme.onSurface
    val subtitleInk = if (isVoyage) MusicVoyage.muted(isDark) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f)

    Box(
        modifier = modifier
            .then(
                when {
                    isVoyage -> Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    isNative -> Modifier.fillMaxWidth()
                    else -> Modifier.width((LocalConfiguration.current.screenWidthDp.dp - 48.dp).coerceAtMost(360.dp))
                }
            )
            .height(58.dp)
            .shadow(
                // Round12：4dp 轻投影（与底部导航统一玻璃材质）
                elevation = if (isVoyage) 2.dp else 4.dp,
                shape = shape,
                clip = false,
                ambientColor = if (isVoyage) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f)
                    else if (isIos) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.28f) else MobiGlass.shadowAmbient(isDark),
                spotColor = if (isVoyage) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.10f)
                    else if (isIos) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.32f) else MobiGlass.shadowSpot(isDark),
            )
            .clip(shape)
            .musicGlassSurface(shape)
            .then(
                if (isVoyage) Modifier.border(1.dp, MusicVoyage.line(isDark), shape) else Modifier
            )
            .background(barBrush)
    ) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = if (isVoyage) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(if (isVoyage) 12.dp else 16.dp),
                color = sliderColor,
                modifier = Modifier.size(if (isVoyage) 34.dp else 36.dp),
            ) {
                Icon(
                    Icons.Default.MusicNote,
                    null,
                    tint = if (isVoyage) MusicVoyage.Cream else MobiGlass.iconTint(isDark, true),
                    modifier = Modifier.size(19.dp).padding(1.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.titleMedium,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isVoyage) MusicVoyage.DisplayFamily else FontFamily.Default,
                    color = titleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (isVoyage) "VOYAGE · ${musicTopBarSubtitle(tab)}" else musicTopBarSubtitle(tab),
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleInk,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(12.dp))
            Surface(
                onClick = onOpenEcosystem,
                shape = RoundedCornerShape(50),
                color = if (isVoyage) Color.Transparent else sliderColor,
                border = if (isVoyage) androidx.compose.foundation.BorderStroke(1.dp, MusicVoyage.line(isDark)) else null,
            ) {
                Row(
                    // Round14：触控高度扩到 44dp（与发现页平台芯片同标准），内容垂直居中不改视觉重心
                    Modifier
                        .height(44.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Default.Language,
                        null,
                        Modifier.size(15.dp),
                        tint = if (isVoyage) MusicVoyage.accent(isDark) else MobiGlass.iconTint(isDark, true),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "音源",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isVoyage) MusicVoyage.ink(isDark) else MobiGlass.iconTint(isDark, true),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}