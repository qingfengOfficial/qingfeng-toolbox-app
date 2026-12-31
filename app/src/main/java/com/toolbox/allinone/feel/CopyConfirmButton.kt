package com.toolbox.allinone.feel

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton
import com.toolbox.allinone.ui.theme.QfOutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton
import kotlinx.coroutines.delay

enum class QfCopyButtonStyle { Filled, Outlined, Text }

/**
 * 复制成功变形（FeelCurve MCP `copy-confirmation`，默认预设：holdMs 1200 / morphMs 280 / icon 20dp）。
 *
 * - [onCopy] 返回 true 才进入已复制态；抛异常或返回 false 时立即恢复原图标，不伪装成功；
 * - 连续点击会以最后一次点击重新计时，只在计时结束后恢复一次；
 * - 关闭动效时跳过变形动画，仍保留 1200ms 对勾停留；按钮可用 Enter / 空格触发，最小高度 44dp。
 */
@Composable
fun QfCopyConfirmButton(
    text: String,
    onCopy: () -> Boolean,
    modifier: Modifier = Modifier,
    copiedText: String = "已复制",
    enabled: Boolean = true,
    style: QfCopyButtonStyle = QfCopyButtonStyle.Outlined,
    holdMs: Int = 1200,
) {
    val feel = rememberFeelConfig()
    val latestOnCopy by rememberUpdatedState(onCopy)
    var copied by remember { mutableStateOf(false) }
    var copySequence by remember { mutableIntStateOf(0) }

    LaunchedEffect(copySequence) {
        if (copySequence == 0) return@LaunchedEffect
        delay(holdMs.toLong().coerceAtLeast(1L))
        copied = false
    }

    val morphMs = if (feel.enabled) feel.ms(280) else 0
    val content: @Composable RowScope.() -> Unit = {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                (fadeIn(tween(morphMs)) + scaleIn(initialScale = 0.86f, animationSpec = tween(morphMs))) togetherWith
                    (fadeOut(tween(if (morphMs == 0) 0 else 180)) +
                        scaleOut(targetScale = 0.86f, animationSpec = tween(if (morphMs == 0) 0 else 180)))
            },
            label = "copyConfirmIcon",
        ) { done ->
            Icon(
                imageVector = if (done) Icons.Default.Check else Icons.Default.ContentCopy,
                contentDescription = if (done) copiedText else text,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                fadeIn(tween(morphMs)) togetherWith fadeOut(tween(if (morphMs == 0) 0 else 180))
            },
            label = "copyConfirmLabel",
        ) { done ->
            Text(
                text = if (done) copiedText else text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    val handleClick: () -> Unit = {
        val success = runCatching { latestOnCopy() }.getOrDefault(false)
        copied = success
        copySequence += 1
    }
    val buttonModifier = modifier.heightIn(min = 44.dp)
    when (style) {
        QfCopyButtonStyle.Filled -> QfButton(
            onClick = handleClick,
            modifier = buttonModifier,
            enabled = enabled,
            content = content,
        )
        QfCopyButtonStyle.Outlined -> QfOutlinedButton(
            onClick = handleClick,
            modifier = buttonModifier,
            enabled = enabled,
            content = content,
        )
        QfCopyButtonStyle.Text -> QfTextButton(
            onClick = handleClick,
            modifier = buttonModifier,
            enabled = enabled,
            content = content,
        )
    }
}
