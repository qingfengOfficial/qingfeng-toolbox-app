package com.toolbox.allinone.media

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Round14：音乐模块"真磨砂玻璃"底层能力（零第三方依赖）。
 *
 * 原理（自研 mini-haze）：
 * 1. 页面内容 Column 用 musicBackdropSource 把自己的绘制记录进一块 GraphicsLayer；
 * 2. 悬浮件（顶栏/导航胶囊/Mini Player）在 clip 之后、玻璃底色之前，用 musicGlassSurface
 *    把同一块 layer 按坐标差平移后带 BlurEffect 重绘一遍 —— 等效"模糊透出背后内容"；
 * 3. RenderEffect 需 API 31+；29/30 自动降级为原有半透明渐变表现（不画模糊层）。
 *
 * 这是 MusicGlass.kt 头注悬置多年的"玻璃三要素"第二要素（背景模糊）的落地，
 * 不引入 dev.chrisbanes.haze：其新版以 Kotlin 2.x 编译，与本工程 Kotlin 1.9.20 元数据不兼容。
 */
class MusicBackdrop internal constructor(
    internal val layer: GraphicsLayer,
) {
    internal var sourcePos by mutableStateOf(IntOffset.Zero)
}

/** 由 MusicHomeScreen 按当前主题提供；native 主题或低版本系统下为 null，各悬浮件自动跳过。 */
val LocalMusicBackdrop = staticCompositionLocalOf<MusicBackdrop?> { null }

internal fun backdropCompatible(): Boolean = Build.VERSION.SDK_INT >= 31

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun rememberMusicBackdrop(radiusDp: Float = 40f): MusicBackdrop {
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val radiusPx = remember(density) { with(density) { radiusDp.dp.toPx() } }
    LaunchedEffect(layer, radiusPx) {
        layer.renderEffect = if (backdropCompatible()) BlurEffect(radiusPx, radiusPx) else null
    }
    return remember(layer) { MusicBackdrop(layer) }
}

/** 挂在内容源（页面滚动 Column）上：记录 + 正常绘制。backdrop 为 null 时零开销透传。 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.musicBackdropSource(backdrop: MusicBackdrop?): Modifier {
    if (backdrop == null) return this
    return this
        .onGloballyPositioned { coords -> backdrop.sourcePos = offsetOf(coords.positionInRoot()) }
        .drawWithContent {
            // 只把内容记录进 layer（供悬浮件 musicGlassSurface 采样做磨砂），
            // 屏幕本体画清晰内容——绝不能 drawLayer 画回带 BlurEffect 的整层（会全屏模糊）。
            backdrop.layer.record { this@drawWithContent.drawContent() }
            this@drawWithContent.drawContent()
        }
}

/**
 * 挂在悬浮件上，插入位置：.shadow(...) 之后、.clip(shape) 之后、.background(barBrush) 之前。
 * 先按自身形状裁剪，再把"身后背景"平移对齐后带模糊重绘，形成磨砂透光；
 * 随后 drawContent() 继续绘制链上后续的半透明玻璃底色、亮边与内容。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.musicGlassSurface(shape: Shape): Modifier {
    val backdrop = LocalMusicBackdrop.current
    var pos by remember { mutableStateOf(IntOffset.Zero) }
    if (backdrop == null || !backdropCompatible()) return this
    val layer = backdrop.layer
    return this
        .clip(shape)
        .onGloballyPositioned { coords -> pos = offsetOf(coords.positionInRoot()) }
        .drawWithContent {
            val src = backdrop.sourcePos
            drawLayerAt(layer, src.x - pos.x, src.y - pos.y)
            drawContent()
        }
}

/** 平移 (dx,dy) 后绘制记录层（layer 内容以 source 节点原点记录，需按全局坐标差对齐） */
@OptIn(ExperimentalComposeUiApi::class)
private fun DrawScope.drawLayerAt(layer: GraphicsLayer, dx: Int, dy: Int) {
    translate(dx.toFloat(), dy.toFloat()) { drawLayer(layer) }
}

private fun offsetOf(o: Offset): IntOffset = IntOffset(o.x.toInt(), o.y.toInt())
