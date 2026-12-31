package com.toolbox.allinone.ui.animation

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.LocalThemeDark
import androidx.compose.ui.res.integerResource
import com.toolbox.allinone.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material3.MaterialTheme

/** 进度值消毒：NaN/±∞ → 0f，再夹到 [0,1]。
 * 注意：coerceIn 对 NaN 无效（NaN.coerceIn(0f,1f)=NaN），而 Compose 进度条语义节点
 * 遇到 NaN 直接抛 IllegalArgumentException: current must not be NaN（无障碍扫描时引爆）。
 * 竞态场景：if (durationMs > 0) 包裹的进度 lambda，换歌瞬间 durationMs 变 0 但 lambda 未重组 → 0/0=NaN。
 */
fun safeProgress(value: Float): Float = if (value.isNaN() || value.isInfinite()) 0f else value.coerceIn(0f, 1f)

fun slideFadeEnter(): EnterTransition = slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(330, easing = FastOutSlowInEasing)) + fadeIn(tween(280))
fun slideFadeExit(): ExitTransition = slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = tween(280, easing = FastOutSlowInEasing)) + fadeOut(tween(220))
fun slideFadePopEnter(): EnterTransition = slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(330, easing = FastOutSlowInEasing)) + fadeIn(tween(280))
fun slideFadePopExit(): ExitTransition = slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(280, easing = FastOutSlowInEasing)) + fadeOut(tween(220))

fun screenEnter(route: String?): EnterTransition =
    fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
        slideInVertically(initialOffsetY = { it / 18 }, animationSpec = tween(360, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = 0.985f, animationSpec = tween(360, easing = FastOutSlowInEasing))

fun screenExit(route: String?): ExitTransition =
    fadeOut(tween(150, easing = FastOutLinearInEasing)) +
        slideOutVertically(targetOffsetY = { -it / 28 }, animationSpec = tween(260, easing = FastOutSlowInEasing)) +
        scaleOut(targetScale = 0.992f, animationSpec = tween(260, easing = FastOutSlowInEasing))

fun popScreenEnter(route: String?): EnterTransition =
    fadeIn(tween(190, easing = LinearOutSlowInEasing)) +
        slideInVertically(initialOffsetY = { -it / 18 }, animationSpec = tween(360, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = 0.985f, animationSpec = tween(360, easing = FastOutSlowInEasing))

fun popScreenExit(route: String?): ExitTransition =
    fadeOut(tween(150, easing = FastOutLinearInEasing)) +
        slideOutVertically(targetOffsetY = { it / 28 }, animationSpec = tween(260, easing = FastOutSlowInEasing)) +
        scaleOut(targetScale = 0.992f, animationSpec = tween(260, easing = FastOutSlowInEasing))

@Composable
fun AnimatedItemVisibility(index: Int, content: @Composable () -> Unit) {
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceAtLeast(0.7f)
    if (!motionEnabled) {
        content()
        return
    }
    val motion = com.toolbox.allinone.ui.theme.qfMotionLanguage()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val staggerLimit = integerResource(R.integer.qf_item_stagger_limit)
    // 只编排首屏；后面的项直接显示，避免长列表滚动时反复入场造成掉帧。
    if (index > staggerLimit) {
        content()
        return
    }
    var visible by remember { mutableStateOf(false) }
    val itemDuration = (motion.itemEnterMs * motionScale).toInt().coerceAtLeast(80)
    val itemOffset = with(density) { (motion.enterOffsetY * motionScale).roundToPx() }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(staggerLimit) * motion.itemStaggerMs * motionScale).toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(itemDuration, easing = motion.enterEasing())) +
            slideInVertically(
                initialOffsetY = { itemOffset },
                animationSpec = spring(
                    dampingRatio = motion.springDamping,
                    stiffness = motion.springStiffness,
                ),
            ) +
            scaleIn(
                initialScale = motion.enterScale,
                animationSpec = motion.revealSpring(),
            ),
        exit = fadeOut(motion.itemExitSpec()) +
            scaleOut(
                targetScale = 0.985f,
                animationSpec = motion.itemExitSpec(),
            ),
    ) { content() }
}

@Composable
fun Modifier.pulsing(enabled: Boolean = true): Modifier {
    // Disable both the animation object and its frame loop when either setting is off.
    if (!enabled || !LocalMotionEnabled.current) return this
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(0.97f, 1.03f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulseScale")
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun Modifier.breathing(): Modifier {
    if (!LocalMotionEnabled.current) return this
    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val animatedAlpha by infiniteTransition.animateFloat(0.65f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "breathAlpha")
    return this.graphicsLayer { alpha = animatedAlpha }
}

@Composable
fun animateIntAsState(targetValue: Int): androidx.compose.runtime.State<Int> = animateIntAsState(targetValue, tween(600, easing = FastOutSlowInEasing), label = "countUp")

@Composable
fun animateFloatAsState(targetValue: Float): androidx.compose.runtime.State<Float> = androidx.compose.animation.core.animateFloatAsState(targetValue, tween(340, easing = FastOutSlowInEasing), label = "springFloat")

/**
 * 旋转入场过渡。EnterTransition 无旋转原语，用 scale+fade 近似实现。
 * initialAngle 保留以兼容调用方签名。
 */
fun rotateIn(
    initialAngle: Float = -7f,
    animationSpec: FiniteAnimationSpec<Float> = tween(400)
): EnterTransition = fadeIn(animationSpec) + scaleIn(
    initialScale = 0.92f,
    animationSpec = animationSpec
)

fun qfMotionDuration(base: Int, scale: Float): Int = (base * scale.coerceIn(0.7f, 1.35f)).toInt().coerceAtLeast(80)

@Composable
fun QfLoadingPulse(modifier: Modifier = Modifier) {
    if (!LocalMotionEnabled.current) {
        Box(modifier)
        return
    }
    val transition = rememberInfiniteTransition(label = "qfLoadingPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "loadingAlpha"
    )
    val scale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "loadingScale"
    )
    Box(modifier.graphicsLayer(alpha = alpha, scaleX = scale, scaleY = scale))
}

@Composable
fun QfSuccessPulse(visible: Boolean, modifier: Modifier = Modifier) {
    if (!LocalMotionEnabled.current) {
        if (visible) Box(modifier)
        return
    }
    val successDuration = integerResource(R.integer.qf_success_ms)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(successDuration)) + scaleIn(initialScale = 0.82f, animationSpec = tween(successDuration, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween((successDuration * 0.8f).toInt().coerceAtLeast(80))) + scaleOut(targetScale = 1.08f, animationSpec = tween((successDuration * 0.8f).toInt().coerceAtLeast(80)))
    ) { Box(modifier) }
}

@Composable
fun QfAnimatedProgress(
    progress: Float,
    modifier: Modifier = Modifier
) {
    if (!LocalMotionEnabled.current) {
        com.toolbox.allinone.ui.theme.QfLinearProgressIndicator(progress = { safeProgress(progress) }, modifier = modifier)
        return
    }
    val value by animateFloatAsState(
        targetValue = safeProgress(progress),
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "qfProgress"
    )
    com.toolbox.allinone.ui.theme.QfLinearProgressIndicator(
        progress = { value },
        modifier = modifier
    )
}


/** Lightweight shimmer placeholder for image/network-backed content. */
@Composable
fun QfShimmerBlock(
    modifier: Modifier = Modifier,
    baseColor: Color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
    highlightColor: Color = androidx.compose.material3.MaterialTheme.colorScheme.surface
) {
    if (!LocalMotionEnabled.current) {
        Box(modifier.background(baseColor))
        return
    }
    val transition = rememberInfiniteTransition(label = "qfShimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "qfShimmerProgress"
    )
    // Read the animated value in the draw phase: shimmer should invalidate drawing,
    // not recompose its parent subtree every frame.
    Box(
        modifier.drawBehind {
            val startX = progress * size.width
            drawRect(
                Brush.linearGradient(
                    colors = listOf(baseColor, highlightColor.copy(alpha = 0.9f), baseColor),
                    start = androidx.compose.ui.geometry.Offset(startX, 0f),
                    end = androidx.compose.ui.geometry.Offset(startX + size.width * 0.7f, size.height)
                )
            )
        }
    )
}

/** Three-dot loading indicator with no layout changes while animating. */
@Composable
fun QfLoadingDots(
    modifier: Modifier = Modifier,
    dotColor: Color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
    dotSize: androidx.compose.ui.unit.Dp = 6.dp
) {
    if (!LocalMotionEnabled.current) {
        androidx.compose.foundation.layout.Row(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
            repeat(3) { Box(Modifier.size(dotSize).background(dotColor, androidx.compose.foundation.shape.CircleShape)) }
        }
        return
    }
    val transition = rememberInfiniteTransition(label = "qfLoadingDots")
    androidx.compose.foundation.layout.Row(
        modifier = modifier,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val scale by transition.animateFloat(
                initialValue = 0.65f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(480, delayMillis = index * 120, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "qfLoadingDot$index"
            )
            Box(
                Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(dotColor, androidx.compose.foundation.shape.CircleShape)
            )
        }
    }
}

/**
 * 播放器封面的主题签名动效：
 * - 暖纸：缓慢呼吸 + 墨色柔光；
 * - 玻璃：呼吸 + 斜向扫光，像光穿过玻璃；
 * - iOS / 原生：只保留极轻的呼吸，不做持续抢注意力效果。
 *
 * 只在 [isPlaying] 时创建无限动画；暂停/关闭动效直接返回原 Modifier，不消耗帧。
 */
@Composable
fun Modifier.qfAlbumPresence(isPlaying: Boolean, accent: Color): Modifier {
    if (!isPlaying || !LocalMotionEnabled.current) return this
    val motion = com.toolbox.allinone.ui.theme.qfMotionLanguage()
    val transition = rememberInfiniteTransition(label = "qfAlbumPresence")
    val breath by transition.animateFloat(
        initialValue = 1f,
        targetValue = motion.albumBreathScale,
        animationSpec = infiniteRepeatable(
            animation = tween(motion.albumBreathMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "albumBreath",
    )
    val glow by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((motion.albumBreathMs * 0.72f).toInt(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "albumGlow",
    )
    val sweep by transition.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween((motion.albumBreathMs * 1.35f).toInt(), easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "albumSweep",
    )
    var result = this
        .graphicsLayer {
            scaleX = breath
            scaleY = breath
        }
        .drawBehind {
            val radius = size.minDimension * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = motion.albumGlowAlpha * glow), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
    if (motion.flavor == com.toolbox.allinone.ui.theme.QfMotionFlavor.GLASS) {
        result = result.drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
                    start = androidx.compose.ui.geometry.Offset(size.width * (sweep - 0.35f), 0f),
                    end = androidx.compose.ui.geometry.Offset(size.width * (sweep + 0.35f), size.height),
                ),
            )
        }
    }
    return result
}

/**
 * 路由级主题签名层，只画不拦截输入：
 * - 暖纸：一次很轻的“墨晕展开”，让页面像落在纸上；
 * - 玻璃：一条斜向高光扫过，像新页面从玻璃后推到前面；
 * - iOS / 原生：不额外叠加，交给系统式转场。
 *
 * 动画结束即透明；关闭动效或系统动画缩放为 0 时不创建任何动画。
 */
@Composable
fun QfRouteSignatureOverlay(trigger: Any?, modifier: Modifier = Modifier) {
    if (!LocalMotionEnabled.current) return
    val motion = com.toolbox.allinone.ui.theme.qfMotionLanguage()
    if (motion.flavor != com.toolbox.allinone.ui.theme.QfMotionFlavor.PAPER &&
        motion.flavor != com.toolbox.allinone.ui.theme.QfMotionFlavor.GLASS
    ) return
    val ink = MaterialTheme.colorScheme.primary
    val dark = LocalThemeDark.current
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (motion.flavor == com.toolbox.allinone.ui.theme.QfMotionFlavor.PAPER) 760 else 560,
                easing = LinearEasing,
            ),
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val p = progress.value
                if (p >= 0.999f) return@drawBehind
                if (motion.flavor == com.toolbox.allinone.ui.theme.QfMotionFlavor.PAPER) {
                    val radius = size.maxDimension * (0.22f + 0.52f * p)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ink.copy(alpha = (if (dark) 0.16f else 0.10f) * (1f - p)),
                                Color.Transparent,
                            ),
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.30f),
                            radius = radius,
                        ),
                        radius = radius,
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.30f),
                    )
                } else {
                    val sweep = p * 1.8f - 0.5f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (dark) 0.14f else 0.24f),
                                Color.Transparent,
                            ),
                            start = androidx.compose.ui.geometry.Offset(size.width * (sweep - 0.22f), 0f),
                            end = androidx.compose.ui.geometry.Offset(size.width * (sweep + 0.22f), size.height),
                        ),
                    )
                }
            }
    )
}
