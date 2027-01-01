package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalThemeDark
import kotlinx.coroutines.delay
import kotlin.math.min

/**
 * FeelCurve `skeleton-shimmer`「骨架屏流光」。
 *
 * 官方默认值：duration 1400ms（800..2400）、stagger 90ms（0..200）、
 * sheen 0.08（0.03..0.2，乘 tone.sheenScale 后上限 0.6）、radius 6dp（2..14）、
 * unifiedSweep=false；扫光为 200% 宽渐变从 200% 0 线性无限移动到 -200% 0，
 * 每块延迟 index × stagger。关闭应用动效时只保留静态占位，不播放扫光。
 */
enum class QfSkeletonTone {
    DARK,
    LIGHT,
}

private data class QfSkeletonPalette(
    val surface: Color,
    val border: Color,
    val block: Color,
    val sheenScale: Float,
)

private fun skeletonPalette(tone: QfSkeletonTone): QfSkeletonPalette = when (tone) {
    QfSkeletonTone.DARK -> QfSkeletonPalette(
        surface = Color(0xFF12151A),
        border = Color(0x14EDEEF0),
        block = Color(0x0FFFFFFF),
        sheenScale = 1f,
    )
    QfSkeletonTone.LIGHT -> QfSkeletonPalette(
        surface = Color(0xFFFFFFFF),
        border = Color(0x1A090B10),
        block = Color(0x17090B10),
        sheenScale = 2f,
    )
}

@Composable
fun QfSkeletonShimmer(
    modifier: Modifier = Modifier,
    durationMs: Int = 1400,
    staggerMs: Int = 90,
    sheen: Float = 0.08f,
    radius: Dp = 6.dp,
    tone: QfSkeletonTone = QfSkeletonTone.DARK,
    unifiedSweep: Boolean = false,
    label: String = "内容加载中",
) {
    val motionEnabled = LocalMotionEnabled.current
    val palette = skeletonPalette(tone)
    val safeDuration = durationMs.coerceIn(800, 2400)
    val safeStagger = staggerMs.coerceIn(0, 200)
    val safeSheen = sheen.coerceIn(0.03f, 0.2f)
    val safeRadius = radius.coerceIn(2.dp, 14.dp)
    val sheenColor = Color.White.copy(alpha = min(0.6f, safeSheen * palette.sheenScale))
    val unifiedProgress = remember { Animatable(0f) }

    LaunchedEffect(motionEnabled, safeDuration, unifiedSweep) {
        if (!motionEnabled || !unifiedSweep) {
            unifiedProgress.snapTo(0f)
            return@LaunchedEffect
        }
        while (true) {
            unifiedProgress.snapTo(0f)
            unifiedProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = safeDuration, easing = LinearEasing),
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .semantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            }
            .padding(12.dp),
    ) {
        val density = LocalDensity.current
        val rawCardWidthPx = constraints.maxWidth.toFloat()
        val cardWidthPx = if (rawCardWidthPx.isFinite() && rawCardWidthPx > 0f) rawCardWidthPx else 1f
        val insetPx = with(density) { 12.dp.toPx() }
        val footerLinesLeftPx = with(density) { 50.dp.toPx() }
        val hidden = Modifier.clearAndSetSemantics {}

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(
                modifier = Modifier.fillMaxWidth().height(96.dp).then(hidden),
                shape = RoundedCornerShape(safeRadius + 4.dp),
                blockColor = palette.block,
                sheenColor = sheenColor,
                index = 0,
                durationMs = safeDuration,
                staggerMs = safeStagger,
                motionEnabled = motionEnabled,
                unifiedSweep = unifiedSweep,
                unifiedProgress = { unifiedProgress.value },
                unifiedLeftPx = insetPx,
                cardWidthPx = cardWidthPx,
            )
            SkeletonBlock(
                modifier = Modifier.fillMaxWidth(0.62f).height(16.dp).then(hidden),
                shape = RoundedCornerShape(safeRadius),
                blockColor = palette.block,
                sheenColor = sheenColor,
                index = 1,
                durationMs = safeDuration,
                staggerMs = safeStagger,
                motionEnabled = motionEnabled,
                unifiedSweep = unifiedSweep,
                unifiedProgress = { unifiedProgress.value },
                unifiedLeftPx = insetPx,
                cardWidthPx = cardWidthPx,
            )
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1f, 0.92f, 0.68f).forEachIndexed { lineIndex, fraction ->
                    SkeletonBlock(
                        modifier = Modifier.fillMaxWidth(fraction).height(14.dp).then(hidden),
                        shape = RoundedCornerShape(safeRadius),
                        blockColor = palette.block,
                        sheenColor = sheenColor,
                        index = lineIndex + 2,
                        durationMs = safeDuration,
                        staggerMs = safeStagger,
                        motionEnabled = motionEnabled,
                        unifiedSweep = unifiedSweep,
                        unifiedProgress = { unifiedProgress.value },
                        unifiedLeftPx = insetPx,
                        cardWidthPx = cardWidthPx,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkeletonBlock(
                    modifier = Modifier.size(28.dp).then(hidden),
                    shape = RoundedCornerShape(14.dp),
                    blockColor = palette.block,
                    sheenColor = sheenColor,
                    index = 5,
                    durationMs = safeDuration,
                    staggerMs = safeStagger,
                    motionEnabled = motionEnabled,
                    unifiedSweep = unifiedSweep,
                    unifiedProgress = { unifiedProgress.value },
                    unifiedLeftPx = insetPx,
                    cardWidthPx = cardWidthPx,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SkeletonBlock(
                        modifier = Modifier.fillMaxWidth(0.54f).height(12.dp).then(hidden),
                        shape = RoundedCornerShape(safeRadius),
                        blockColor = palette.block,
                        sheenColor = sheenColor,
                        index = 6,
                        durationMs = safeDuration,
                        staggerMs = safeStagger,
                        motionEnabled = motionEnabled,
                        unifiedSweep = unifiedSweep,
                        unifiedProgress = { unifiedProgress.value },
                        unifiedLeftPx = footerLinesLeftPx,
                        cardWidthPx = cardWidthPx,
                    )
                    SkeletonBlock(
                        modifier = Modifier.fillMaxWidth(0.36f).height(10.dp).then(hidden),
                        shape = RoundedCornerShape(safeRadius),
                        blockColor = palette.block,
                        sheenColor = sheenColor,
                        index = 7,
                        durationMs = safeDuration,
                        staggerMs = safeStagger,
                        motionEnabled = motionEnabled,
                        unifiedSweep = unifiedSweep,
                        unifiedProgress = { unifiedProgress.value },
                        unifiedLeftPx = footerLinesLeftPx,
                        cardWidthPx = cardWidthPx,
                    )
                }
            }
        }
    }
}

/**
 * 云枢网盘目录加载占位：与 `CloudEntryRow` 同尺寸（70dp 行高、42dp 图标块、两行文字、
 * 尾部两个操作占位），复用官方 skeleton-shimmer 的 tone / 扫光参数与逐块错开节奏。
 */
@Composable
fun QfSkeletonFileList(
    modifier: Modifier = Modifier,
    count: Int = 5,
    durationMs: Int = 1400,
    staggerMs: Int = 90,
    sheen: Float = 0.08f,
    label: String = "正在加载文件列表",
) {
    val motionEnabled = LocalMotionEnabled.current
    val tone = if (LocalThemeDark.current) QfSkeletonTone.DARK else QfSkeletonTone.LIGHT
    val palette = skeletonPalette(tone)
    val safeDuration = durationMs.coerceIn(800, 2400)
    val safeStagger = staggerMs.coerceIn(0, 200)
    val safeSheen = sheen.coerceIn(0.03f, 0.2f)
    val sheenColor = Color.White.copy(alpha = min(0.6f, safeSheen * palette.sheenScale))
    val rows = count.coerceIn(1, 8)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            },
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(rows) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(70.dp).clearAndSetSemantics {},
                shape = RoundedCornerShape(17.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SkeletonBlock(
                        modifier = Modifier.size(42.dp),
                        shape = RoundedCornerShape(13.dp),
                        blockColor = palette.block,
                        sheenColor = sheenColor,
                        index = 0,
                        durationMs = safeDuration,
                        staggerMs = safeStagger,
                        motionEnabled = motionEnabled,
                        unifiedSweep = false,
                        unifiedProgress = { 0f },
                        unifiedLeftPx = 0f,
                        cardWidthPx = 1f,
                    )
                    Column(
                        modifier = Modifier.weight(1f).padding(horizontal = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        SkeletonBlock(
                            modifier = Modifier.fillMaxWidth(0.64f).height(14.dp),
                            shape = RoundedCornerShape(6.dp),
                            blockColor = palette.block,
                            sheenColor = sheenColor,
                            index = 1,
                            durationMs = safeDuration,
                            staggerMs = safeStagger,
                            motionEnabled = motionEnabled,
                            unifiedSweep = false,
                            unifiedProgress = { 0f },
                            unifiedLeftPx = 0f,
                            cardWidthPx = 1f,
                        )
                        SkeletonBlock(
                            modifier = Modifier.fillMaxWidth(0.42f).height(10.dp),
                            shape = RoundedCornerShape(6.dp),
                            blockColor = palette.block,
                            sheenColor = sheenColor,
                            index = 2,
                            durationMs = safeDuration,
                            staggerMs = safeStagger,
                            motionEnabled = motionEnabled,
                            unifiedSweep = false,
                            unifiedProgress = { 0f },
                            unifiedLeftPx = 0f,
                            cardWidthPx = 1f,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SkeletonBlock(
                            modifier = Modifier.size(24.dp),
                            shape = RoundedCornerShape(12.dp),
                            blockColor = palette.block,
                            sheenColor = sheenColor,
                            index = 3,
                            durationMs = safeDuration,
                            staggerMs = safeStagger,
                            motionEnabled = motionEnabled,
                            unifiedSweep = false,
                            unifiedProgress = { 0f },
                            unifiedLeftPx = 0f,
                            cardWidthPx = 1f,
                        )
                        SkeletonBlock(
                            modifier = Modifier.size(24.dp),
                            shape = RoundedCornerShape(12.dp),
                            blockColor = palette.block,
                            sheenColor = sheenColor,
                            index = 4,
                            durationMs = safeDuration,
                            staggerMs = safeStagger,
                            motionEnabled = motionEnabled,
                            unifiedSweep = false,
                            unifiedProgress = { 0f },
                            unifiedLeftPx = 0f,
                            cardWidthPx = 1f,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkeletonBlock(
    modifier: Modifier,
    shape: RoundedCornerShape,
    blockColor: Color,
    sheenColor: Color,
    index: Int,
    durationMs: Int,
    staggerMs: Int,
    motionEnabled: Boolean,
    unifiedSweep: Boolean,
    unifiedProgress: () -> Float,
    unifiedLeftPx: Float,
    cardWidthPx: Float,
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(motionEnabled, durationMs, staggerMs, index, unifiedSweep) {
        if (!motionEnabled || unifiedSweep) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        val delayMs = (index.coerceAtLeast(0) * staggerMs).toLong()
        if (delayMs > 0L) delay(delayMs)
        while (true) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
        }
    }

    Box(modifier = modifier.clip(shape).background(blockColor)) {
        Box(
            modifier = Modifier.matchParentSize().drawBehind {
                if (!motionEnabled) return@drawBehind
                val blockWidth = size.width
                val blockHeight = size.height
                if (blockWidth <= 0f || blockHeight <= 0f) return@drawBehind
                if (unifiedSweep) {
                    val cardWidth = cardWidthPx.coerceAtLeast(1f)
                    val globalCenter = cardWidth * (2f * unifiedProgress() - 0.5f)
                    val localCenter = globalCenter - unifiedLeftPx
                    val halfBand = cardWidth / 2f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
                            startX = localCenter - halfBand,
                            endX = localCenter + halfBand,
                        ),
                        size = this.size,
                    )
                } else {
                    val center = -blockWidth + 4f * blockWidth * progress.value
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
                            startX = center - blockWidth,
                            endX = center + blockWidth,
                        ),
                        size = this.size,
                    )
                }
            },
        )
    }
}
