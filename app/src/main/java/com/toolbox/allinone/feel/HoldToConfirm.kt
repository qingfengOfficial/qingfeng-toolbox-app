package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * 长按确认：用于不可撤销的破坏性操作（清空日志、删除全部等）。
 *
 * 手感约束（gestures / apple-design / emil-design-eng）：
 * - 按住期间进度按真实时间线性推进（[LinearEasing]），不拿缓动曲线骗人；
 * - 填充条只改 `graphicsLayer.scaleX`，不在每帧触发布局；颜色阈值用 [derivedStateOf]，
 *   文字只在跨过 45% 阈值时重组一次；
 * - 计时协程挂在 pointerInput 的 [coroutineScope] 内，禁用、离场或手势重启会随之取消，
 *   不会在按钮已消失/禁用后仍触发确认；
 * - 不足 [FeelSpec.HOLD_EARLY_MS] 松手瞬时归零；超过后 160ms 强 ease-out 回位；
 *   关闭动效时直接回到 0，但按住时长不变；
 * - 补 Button 角色与 `onLongClick` 语义，TalkBack 可直接触发确认。
 */
@Composable
fun HoldToConfirmButton(
    label: String,
    modifier: Modifier = Modifier,
    holdMs: Int = FeelSpec.HOLD_MS,
    enabled: Boolean = true,
    onConfirm: () -> Unit,
) {
    val cfg = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val progress = remember { Animatable(0f) }
    var fired by remember { mutableStateOf(false) }
    val filledInk by remember { derivedStateOf { progress.value > 0.45f } }

    val shape = RoundedCornerShape(14.dp)
    val base = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
    val fill = MaterialTheme.colorScheme.error.copy(alpha = 0.9f)
    val textColor = if (filledInk) Color.White else MaterialTheme.colorScheme.onErrorContainer

    // 禁用时清掉残留进度与已触发标记，避免禁用瞬间旧计时仍在跑。
    LaunchedEffect(enabled) {
        if (!enabled) {
            progress.snapTo(0f)
            fired = false
        }
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .clip(shape)
            .background(base)
            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), shape)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "$label，长按确认"
                if (!enabled) disabled()
                onLongClick(label = "长按确认") {
                    if (!enabled || fired) {
                        false
                    } else {
                        fired = true
                        currentOnConfirm()
                        true
                    }
                }
            }
            .pointerInput(enabled, holdMs) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        fired = false
                        progress.snapTo(0f)
                        val startedAt = System.nanoTime()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        coroutineScope {
                            val fillJob = launch {
                                // 功能计时不随动效倍率缩放；进度条必须如实反映剩余时间。
                                progress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = holdMs.coerceAtLeast(1),
                                        easing = LinearEasing,
                                    ),
                                )
                                if (progress.value >= 0.999f && !fired) {
                                    fired = true
                                    currentOnConfirm()
                                }
                            }
                            tryAwaitRelease()
                            fillJob.cancel()
                            if (!fired) {
                                val elapsedMs = ((System.nanoTime() - startedAt) / 1_000_000L).toInt()
                                if (!cfg.enabled || elapsedMs < FeelSpec.HOLD_EARLY_MS) {
                                    progress.snapTo(0f)
                                } else {
                                    progress.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(
                                            durationMillis = cfg.ms(FeelSpec.HOLD_RELEASE_MS),
                                            easing = FeelSpec.strongEaseOut,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = progress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(fill),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
        )
    }
}
