package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

object QfModalEntranceDefaults {
    /** 官方遮罩淡入 180ms（80..400），linear。 */
    const val OverlayMs: Int = 180

    /** 官方面板进入 220ms（120..480），cubic-bezier(.2, .8, .2, 1)。 */
    const val PanelMs: Int = 220

    /** 官方关闭反向 150ms（80..360）。 */
    const val CloseMs: Int = 150

    /** 官方面板上移距离 8dp（4..24）。 */
    val Offset: Dp = 8.dp

    /** 官方面板起始缩放 0.98（0.9..1）。 */
    const val Scale: Float = 0.98f

    /** 官方遮罩 rgba(7, 8, 10, 0.62)；0x9E = round(0.62 × 255)。 */
    val Scrim: Color = Color(0x9E07080A)
}

/** 面板曲线 cubic-bezier(.2, .8, .2, 1)。 */
private val ModalEntranceEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/**
 * FeelCurve `modal-entrance`「遮罩淡入 + 面板缩放上移」。
 *
 * 官方行为：遮罩 180ms 线性淡入到 rgba(7, 8, 10, 0.62)；面板从 opacity 0、
 * translateY 8dp、scale 0.98 进入，220ms cubic-bezier(.2,.8,.2,1) 到 opacity 1、
 * 0dp、scale 1；关闭时 150ms 反向退出，退出完成后才回调 [onCloseComplete]。
 * 减少动效时直接落位且不播放退场。
 *
 * 集成说明：
 * - 自绘遮罩时请给 [modifier] 传入 fillMaxSize，并可按需传 [onScrimClick]；
 * - Compose `Dialog` 已有平台遮罩，本组件提供 `showScrim = false` 复用其面板动效，
 *   避免两层遮罩叠加变黑；Dialog 的防误触属性与返回键仍由调用方控制；
 * - 面板首帧请求焦点（[requestInitialFocus]），并保留键盘可聚焦容器。
 */
@Composable
fun QfModalEntrance(
    open: Boolean,
    onCloseComplete: () -> Unit = {},
    modifier: Modifier = Modifier,
    overlayMs: Int = QfModalEntranceDefaults.OverlayMs,
    panelMs: Int = QfModalEntranceDefaults.PanelMs,
    closeMs: Int = QfModalEntranceDefaults.CloseMs,
    offset: Dp = QfModalEntranceDefaults.Offset,
    scale: Float = QfModalEntranceDefaults.Scale,
    scrim: Color = QfModalEntranceDefaults.Scrim,
    showScrim: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    onScrimClick: (() -> Unit)? = null,
    requestInitialFocus: Boolean = true,
    content: @Composable () -> Unit,
) {
    val feel = rememberFeelConfig()
    val overlayProgress = remember { Animatable(0f) }
    val panelProgress = remember { Animatable(0f) }
    val offsetPx = with(LocalDensity.current) { offset.toPx() }
    val latestOnCloseComplete by rememberUpdatedState(onCloseComplete)
    val focusRequester = remember { FocusRequester() }
    val scrimInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(open, feel.enabled, feel.scale, overlayMs, panelMs, closeMs) {
        if (!feel.enabled) {
            val target = if (open) 1f else 0f
            overlayProgress.snapTo(target)
            panelProgress.snapTo(target)
            if (!open) latestOnCloseComplete()
            return@LaunchedEffect
        }
        if (open) {
            // 遮罩线性淡入与面板缓动并行；分别使用官方时长
            launch {
                overlayProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(feel.ms(overlayMs), easing = LinearEasing),
                )
            }
            panelProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(feel.ms(panelMs), easing = ModalEntranceEase),
            )
        } else {
            launch {
                overlayProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(feel.ms(closeMs), easing = LinearEasing),
                )
            }
            panelProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(feel.ms(closeMs), easing = ModalEntranceEase),
            )
            latestOnCloseComplete()
        }
    }

    LaunchedEffect(open, requestInitialFocus) {
        if (open && requestInitialFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Box(modifier = modifier, contentAlignment = contentAlignment) {
        if (showScrim) {
            val scrimModifier = Modifier
                .matchParentSize()
                .background(scrim.copy(alpha = scrim.alpha * overlayProgress.value.coerceIn(0f, 1f)))
                .then(
                    if (open && onScrimClick != null) {
                        Modifier.clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = onScrimClick,
                        )
                    } else {
                        Modifier
                    }
                )
            Box(modifier = scrimModifier)
        }
        Box(
            modifier = Modifier
                .focusRequester(focusRequester)
                .focusable()
                .graphicsLayer {
                    val p = panelProgress.value.coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * offsetPx
                    val s = scale + (1f - scale) * p
                    scaleX = s
                    scaleY = s
                }
        ) {
            content()
        }
    }
}
