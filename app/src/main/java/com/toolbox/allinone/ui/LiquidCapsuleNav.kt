package com.toolbox.allinone.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.core.androidUiProfile
import com.toolbox.allinone.ui.theme.LocalGlassStrength
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.LocalHapticEnabled
import com.toolbox.allinone.ui.theme.LocalQfHazeState
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfVoyagePalette
import com.toolbox.allinone.ui.theme.QfContinuousShape
import com.toolbox.allinone.ui.theme.QfGlassGrade
import com.toolbox.allinone.ui.theme.QfShapes26
import com.toolbox.allinone.ui.theme.qfGlassBaseColor
import com.toolbox.allinone.ui.theme.qfGlassHairlineColor
import com.toolbox.allinone.ui.theme.LocalGlassScheme
import com.toolbox.allinone.ui.theme.qfGlassSchemeSpec
import com.toolbox.allinone.ui.theme.qfGlassSpec
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.QfMochiMotion
import com.toolbox.allinone.ui.theme.QfSpringToken
import kotlin.math.abs
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.highlight.Highlight
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.platform.LocalDensity

/**
 * 独立悬浮的液态玻璃胶囊导航：自身只占实际 tab 宽度，父级透明区域不会形成白色方框。
 */
@Composable
fun LiquidCapsuleNav(
    tabs: List<Screen>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** R75 #27：backdrop 液态玻璃（真实模糊 + 镜面高光）；为空时回退 Haze。 */
    backdrop: LayerBackdrop? = null,
) {
    if (tabs.isEmpty()) return

    val isDark = LocalThemeDark.current
    val style = LocalThemeStyle.current
    val isVoyage = style == ThemeStyle.VOYAGE
    val isIos = style == ThemeStyle.IOS
    val isGoogle = style == ThemeStyle.GOOGLE
    // R125：iOS 26 的悬浮 Tab Bar 与液态玻璃共用中性玻璃浮层（不再用品牌色折射斑）。
    val glassChrome = !isVoyage && !isGoogle
    val motionEnabled = LocalMotionEnabled.current
    val hapticEnabled = LocalHapticEnabled.current
    val haptics = LocalHapticFeedback.current
    val hazeState = LocalQfHazeState.current
    val profile = androidUiProfile()
    val blurAvailable = profile.hasBlurRenderEffect
    val glassStrength = LocalGlassStrength.current.coerceIn(0.6f, 1.4f)
    val navSpec = qfGlassSpec(QfGlassGrade.REGULAR)
    val schemeSpec = qfGlassSchemeSpec(LocalGlassScheme.current, isDark)
    val density = LocalDensity.current
    val backdropBlurPx = with(density) { navSpec.blurRadius.toPx() }.coerceIn(6f, 140f)
    val useBackdrop = glassChrome && backdrop != null && blurAvailable
    // 小屏（320dp 宽）/5 个自定义 Tab 时按可用宽度收缩单格，避免胶囊导航超出屏幕。
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val tabW = ((screenWidthDp - 24) / tabs.size.coerceAtLeast(1)).coerceIn(48, 64).dp
    val barHeight = 58.dp
    val hPad = 6.dp
    val vPad = 5.dp
    val iconSize = 24.dp
    val fontSize = 11.sp
    // iOS 26 Tab Bar / 液态玻璃导航都是悬浮玻璃胶囊；Google 保持 28dp 圆角矩形。
    val shape: Shape = if (isIos) QfShapes26.capsule else RoundedCornerShape(
        when {
            isGoogle -> 28.dp
            else -> 25.dp
        }
    )
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }
    val hasSelection = selectedIndex >= 0
    val indicatorIndex = selectedIndex.coerceAtLeast(0)
    val motionScale = LocalMotionScale.current
    // R126：选中指示块改 Animatable + mochi Pop 弹簧（0.36 / 0.78），连续切换 Tab 时继承当前速度。
    val indicatorOffset = remember { Animatable((tabW * indicatorIndex).value) }
    // tabW 随屏宽/标签数变化，必须参与 key，否则横竖屏/折叠屏切换后指示块仍停在旧宽度位置。
    LaunchedEffect(indicatorIndex, motionEnabled, motionScale, tabW) {
        val target = (tabW * indicatorIndex).value
        if (motionEnabled) {
            indicatorOffset.animateTo(target, QfMochiMotion.spec(QfSpringToken.Pop, motionScale))
        } else {
            indicatorOffset.snapTo(target)
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val glassFill = qfGlassBaseColor(isDark).copy(alpha = navSpec.surfaceAlpha.coerceIn(0.20f, 0.96f))
    Box(
        modifier = modifier
            .width(tabW * tabs.size + hPad * 2)
            .height(barHeight)
            .shadow(
                elevation = when {
                    isVoyage -> 4.dp
                    isGoogle -> 3.dp
                    glassChrome -> navSpec.shadowElevation
                    isDark -> 12.dp
                    else -> 10.dp
                },
                shape = shape,
                clip = false,
                // 浮层阴影是允许的层次；玻璃浮层的阴影用中性黑，不用强调色染色。
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.32f else 0.16f),
            )
            .clip(shape)
            // R75 #27：backdrop 读取 NavHost 内容层做真实模糊 + 高光；不可用时回退 Haze。
            .then(
                if (useBackdrop) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop!!,
                        shape = { shape },
                        effects = { blur(backdropBlurPx) },
                        highlight = { Highlight.Default },
                        onDrawSurface = {
                            // 先铺当前玻璃子方案的中性染色层（清透/雾面/液态/深雾 遮盖度不同）。
                            drawRect(color = glassFill)
                            // 玻璃本体以当前主题主色染色（随主题色实时变化），再叠中性高光保留液态玻璃质感。
                            drawRect(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        primary.copy(alpha = if (isDark) 0.30f else 0.20f),
                                        primary.copy(alpha = if (isDark) 0.12f else 0.07f),
                                        primary.copy(alpha = if (isDark) 0.20f else 0.12f),
                                    )
                                )
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (isDark) 0.08f else 0.22f),
                                        Color.Transparent,
                                        Color.White.copy(alpha = if (isDark) 0.02f else 0.06f),
                                    )
                                )
                            )
                        },
                    )
                } else if (glassChrome && hazeState != null) {
                    Modifier.hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = Color.Transparent,
                            tints = emptyList(),
                            blurRadius = if (blurAvailable) navSpec.blurRadius else 0.dp,
                            noiseFactor = schemeSpec.noiseFactor,
                        ),
                    )
                } else Modifier
            )
            .then(
                if (useBackdrop) Modifier else Modifier.background(
                    brush = when {
                        isVoyage -> Brush.verticalGradient(
                            listOf(
                                QfVoyagePalette.raised(isDark),
                                QfVoyagePalette.card(isDark),
                            )
                        )
                        isIos -> Brush.verticalGradient(
                            listOf(
                                qfGlassBaseColor(isDark).copy(alpha = navSpec.surfaceAlpha),
                                qfGlassBaseColor(isDark).copy(alpha = navSpec.surfaceAlpha),
                            )
                        )
                        isGoogle -> Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainer,
                                MaterialTheme.colorScheme.surfaceContainer,
                            )
                        )
                        else -> glassBrush(isDark, blurAvailable, glassStrength, primary)
                    }
                )
            )
            .then(
                when {
                    isVoyage -> Modifier.border(
                        1.dp,
                        QfVoyagePalette.line(isDark).copy(alpha = 0.72f),
                        shape,
                    )
                    isIos -> Modifier.border(
                        0.75.dp,
                        tintedGlass(
                            qfGlassHairlineColor(QfGlassGrade.REGULAR, isDark),
                            primary,
                            if (isDark) 0.42f else 0.34f,
                        ),
                        shape,
                    )
                    isGoogle -> Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f),
                        shape,
                    )
                    // 玻璃边光：白色高光 + 主题主色折射，随当前主题色一起变化。
                    else -> Modifier.border(
                        width = 0.9.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.40f else 0.92f),
                                primary.copy(alpha = if (isDark) 0.62f else 0.46f),
                                Color.White.copy(alpha = if (isDark) 0.16f else 0.42f),
                                primary.copy(alpha = if (isDark) 0.38f else 0.28f),
                            )
                        ),
                        shape = shape,
                    )
                }
            )
    ) {
        // 液态玻璃光学层：环境折光斑、跟随选中项的流动镜面高光、底部反射月牙与内沿细高光。
        if (glassChrome) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val strength = glassStrength.coerceIn(0.6f, 1.35f)
                val topAlpha = (if (isDark) 0.20f else 0.55f) * strength
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = topAlpha.coerceIn(0f, 0.85f)), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.02f),
                        radius = w * 0.44f,
                    ),
                    radius = w * 0.44f,
                    center = Offset(w * 0.15f, h * 0.02f),
                )
                // 镜面高光跟随当前选中的 Tab 平滑滑动，形成“液体被推着走”的折射感。
                val lensCenter = Offset((indicatorOffset.value.dp + hPad + tabW / 2).toPx(), h * 0.14f)
                val lensRadius = tabW.toPx() * 1.02f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = if (isDark) 0.28f else 0.16f),
                            primary.copy(alpha = if (isDark) 0.08f else 0.04f),
                            Color.Transparent,
                        ),
                        center = lensCenter,
                        radius = lensRadius,
                    ),
                    radius = lensRadius,
                    center = lensCenter,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.17f else 0.48f),
                            Color.White.copy(alpha = if (isDark) 0.05f else 0.10f),
                            Color.Transparent,
                        ),
                        center = lensCenter,
                        radius = lensRadius,
                    ),
                    radius = lensRadius,
                    center = lensCenter,
                )
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, h * 0.98f),
                        radius = h * 0.32f,
                    ),
                    topLeft = Offset(w * 0.18f, h * 0.80f),
                    size = Size(w * 0.64f, h * 0.34f),
                )
            }
            Box(
                Modifier
                    .matchParentSize()
                    .padding(1.25.dp)
                    .border(
                        0.6.dp,
                        Color.White.copy(alpha = if (isDark) 0.18f else 0.55f),
                        RoundedCornerShape(23.5.dp),
                    )
            )
        }
        val indicatorWidth = if (isGoogle) (tabW - 8.dp).coerceAtLeast(40.dp) else tabW - hPad * 2
        // 指示器必须居中在 tabW 的格子内：Row 有 hPad 左内边距，指示器相对行首还有 (tabW - indicatorWidth) / 2 的居中偏移。
        // 之前只加了 hPad，少算居中偏移，导致选中胶囊相对图标/文字左偏（暖纸最明显）。
        val indicatorStartX = hPad + (tabW - indicatorWidth) / 2
        Box(
            modifier = Modifier
                .offset(
                    x = indicatorStartX,
                    // Google/M3 的选中指示器只托住图标，不包住文字；其余主题保留整格胶囊。
                    y = if (isGoogle) 4.dp else 0.dp,
                )
                .width(indicatorWidth)
                .then(
                    if (isGoogle) {
                        Modifier.height(32.dp)
                    } else {
                        Modifier.fillMaxHeight().padding(vertical = vPad)
                    }
                )
                // 位移与速度拉伸放到绘制层：快速滑动时沿运动轴拉长、垂直轴略收窄；静止时正好压在原位。
                .graphicsLayer {
                    // 固定壳层页面被移出底部导航时（例如用户在自定义 Tab 里移除设置），
                    // 没有选中项，隐藏指示块而不是错误地停在第 1 项。
                    alpha = if (hasSelection) 1f else 0f
                    translationX = if (hasSelection) indicatorOffset.value * this.density else 0f
                    val stretch = if (hasSelection) (abs(indicatorOffset.velocity) / 900f).coerceIn(0f, 0.14f) else 0f
                    scaleX = 1f + stretch
                    scaleY = 1f - stretch * 0.12f
                }
                .clip(if (isGoogle) RoundedCornerShape(16.dp) else RoundedCornerShape(21.dp))
                .background(
                    brush = when {
                        isVoyage -> SolidColor(QfVoyagePalette.accent(isDark))
                        // iOS tab bar 没有 Material 的选中色块：选中态由系统蓝图标 + 文字表达。
                        isIos -> SolidColor(Color.Transparent)
                        isGoogle -> SolidColor(MaterialTheme.colorScheme.secondaryContainer)
                        // 选中指示块在 secondaryContainer 基础上混入当前主题主色，随主题色一起变化。
                        isDark -> SolidColor(tintedGlass(MaterialTheme.colorScheme.secondaryContainer, primary, 0.22f))
                        else -> SolidColor(tintedGlass(MaterialTheme.colorScheme.secondaryContainer, primary, 0.12f))
                    }
                )
                .then(
                    if (!isVoyage && !isIos && !isGoogle) {
                        Modifier.border(
                            0.7.dp,
                            Color.White.copy(alpha = if (isDark) 0.16f else 0.62f),
                            RoundedCornerShape(21.dp)
                        )
                    } else Modifier
                )
        ) {
            if (glassChrome) {
                // 选中胶囊自身的镜面顶光与底部冷色反光，让“透镜”与外壳有材质区分。
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.74f)
                        .height(4.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (isDark) 0.30f else 0.90f),
                                    Color.Transparent,
                                )
                            ),
                            RoundedCornerShape(50),
                        )
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.58f)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (isDark) 0.18f else 0.55f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
            }
        }

        // 玻璃外壳顶部的一条细高光：增强悬浮质感，不拦截任何输入。
        if (!isVoyage && !isIos) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 1.dp)
                    .width((tabW * tabs.size + hPad * 2) - 40.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (isDark) 0.26f else 0.80f),
                                Color.Transparent,
                            )
                        )
                    )
            )
        }

        // 与选中指示块使用同一水平内边距 hPad：既保证图标/指示器对齐，
        // 也避免 Row 宽度小于胶囊外框导致左右边缘（尤其最后一格右侧）出现点不到的空白死区。
        Row(Modifier.fillMaxHeight().padding(horizontal = hPad)) {
            tabs.forEach { tab ->
                val selected = tab.route == currentRoute
                val interaction = remember(tab.route) { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.10f else 1f,
                    animationSpec = if (motionEnabled) QfMochiMotion.spec(QfSpringToken.Bounce, motionScale) else snap(),
                    label = "capsuleNavIconScale"
                )
                val labelAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.84f,
                    animationSpec = if (motionEnabled) androidx.compose.animation.core.tween(150) else snap(),
                    label = "capsuleNavLabelAlpha"
                )
                // 点按整格时轻微压缩，松开用回弹弹簧复位，给底部菜单更明确的触感反馈。
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed && motionEnabled) 0.93f else 1f,
                    animationSpec = if (motionEnabled) {
                        QfMochiMotion.spec(
                            if (pressed) QfSpringToken.PressDown else QfSpringToken.PressRelease,
                            motionScale,
                        )
                    } else snap(),
                    label = "capsuleNavPressScale"
                )
                // 选中图标轻微上抬，呼应「菜单项被托起」的层次；Google 已有独立指示胶囊，不再上抬。
                val iconLift by animateFloatAsState(
                    targetValue = if (selected && !isGoogle && !isIos) 1f else 0f,
                    animationSpec = if (motionEnabled) QfMochiMotion.spec(QfSpringToken.Bounce, motionScale) else snap(),
                    label = "capsuleNavIconLift"
                )
                val tintTarget = when {
                    isVoyage && selected -> QfVoyagePalette.Cream
                    isVoyage -> QfVoyagePalette.muted(isDark)
                    isIos && selected -> MaterialTheme.colorScheme.primary
                    isIos -> MaterialTheme.colorScheme.onSurfaceVariant
                    isGoogle && selected -> MaterialTheme.colorScheme.onSecondaryContainer
                    isGoogle -> MaterialTheme.colorScheme.onSurfaceVariant
                    selected -> Color(if (isDark) 0xFFFFFFFFL else 0xFF16181C).copy(alpha = 0.98f)
                    else -> Color(if (isDark) 0xFFFFFFFFL else 0xFF16181C).copy(alpha = 0.82f)
                }
                val tint by animateColorAsState(
                    targetValue = tintTarget,
                    animationSpec = if (motionEnabled) androidx.compose.animation.core.tween(160) else snap(),
                    label = "capsuleNavTint"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (isGoogle && selected) MaterialTheme.colorScheme.onSurface else tintTarget,
                    animationSpec = if (motionEnabled) androidx.compose.animation.core.tween(160) else snap(),
                    label = "capsuleNavLabelColor"
                )
                Column(
                    modifier = Modifier
                        .width(tabW)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                        ) {
                            if (!selected) {
                                if (motionEnabled && hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNavigate(tab.route)
                            }
                        }
                        .semantics { this.selected = selected },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        tab.icon,
                        contentDescription = tab.title,
                        tint = tint,
                        modifier = Modifier.size(iconSize).graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                            translationY = -1.5f * this.density * iconLift
                        }
                    )
                    Text(
                        text = tab.title,
                        // 选中指示器只包图标后，文字回到表面色，避免文字也泡在浅紫容器里。
                        color = labelColor,
                        fontSize = fontSize,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer { alpha = labelAlpha },
                    )
                }
            }
        }
    }
}

private fun glassBrush(isDark: Boolean, blurAvailable: Boolean, strength: Float, tint: Color): Brush {
    // 有真实模糊时降低底色遮盖，让背后滚动内容透出来；无模糊设备提高不透明度保证图标识读。
    // 在浅色白系 / 深色 #1C1C1E 系的中性玻璃底中混入当前主题主色，使胶囊颜色随主题色变化。
    val base = if (blurAvailable) 0.62f else 0.92f
    val adopted = (base + (strength - 1f) * 0.08f).coerceIn(0.68f, 0.96f)
    val mix = if (blurAvailable) (if (isDark) 0.28f else 0.16f) else (if (isDark) 0.36f else 0.24f)
    return if (isDark) {
        Brush.verticalGradient(
            listOf(
                tintedGlass(Color(0xFF2C2C2E), tint, mix).copy(alpha = adopted),
                tintedGlass(Color(0xFF1C1C1E), tint, mix * 0.85f).copy(alpha = (adopted - 0.03f).coerceAtLeast(0.64f)),
                tintedGlass(Color(0xFF141416), tint, mix * 0.70f).copy(alpha = (adopted - 0.06f).coerceAtLeast(0.60f)),
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                tintedGlass(Color(0xFFFFFFFF), tint, mix).copy(alpha = adopted),
                tintedGlass(Color(0xFFF7F7F9), tint, mix * 0.90f).copy(alpha = (adopted - 0.03f).coerceAtLeast(0.64f)),
                tintedGlass(Color(0xFFEEEEF2), tint, mix * 0.78f).copy(alpha = (adopted - 0.06f).coerceAtLeast(0.60f)),
            )
        )
    }
}

private fun tintedGlass(base: Color, tint: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = base.red + (tint.red - base.red) * f,
        green = base.green + (tint.green - base.green) * f,
        blue = base.blue + (tint.blue - base.blue) * f,
        alpha = 1f,
    )
}
