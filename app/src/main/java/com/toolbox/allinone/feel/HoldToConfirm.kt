package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * 长按确认：用于不可撤销的破坏性操作（清空日志、删除全部等）。
 *
 * 手感取自 ui-moments 的 hold-confirm：按下即开始填充（1.1s 填满，cb(.45,0,.6,1)），
 * 松手早于 240ms 直接回位算取消；填满才真正执行，按下瞬间给一次触觉。
 * 关闭动效时进度瞬间到位，但仍然必须按住到时间，不会变成单击。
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
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    var fired by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(14.dp)
    val base = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
    val fill = MaterialTheme.colorScheme.error.copy(alpha = 0.9f)
    val textColor = if (progress.value > 0.45f) Color.White else MaterialTheme.colorScheme.onErrorContainer

    Box(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(base)
            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), shape)
            .pointerInput(enabled, holdMs) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        fired = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val job = scope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = if (cfg.enabled) cfg.ms(holdMs) else holdMs,
                                    easing = FeelSpec.holdEase,
                                ),
                            )
                            if (progress.value >= 0.999f && !fired) {
                                fired = true
                                onConfirm()
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                        if (!fired) {
                            progress.animateTo(0f, cfg.tween(FeelSpec.HOLD_EARLY_MS, FeelSpec.smoothEase))
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (progress.value > 0.001f) {
            Box(
                Modifier
                    .matchParentSize()
                    .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(fill),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
        )
    }
}