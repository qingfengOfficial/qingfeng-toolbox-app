package com.toolbox.allinone.feel

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.QfButton as Button

/**
 * FeelCurve「expandable-status-pill」的 Compose 适配。
 *
 * 收起为 148×48dp 的未读胶囊，展开到 width×142dp，圆角 24dp：
 * 标题行显示未读数量和 +/−；展开后一次显示一条未读消息，点「标为已读」后
 * 由调用方移除或标记该条，数量随之递减；读完后显示「全部已读」与「收起」。
 * 官方 240ms 宽度/高度过渡、Escape 收起并把焦点还给触发按钮、live region 播报均保留。
 * 为了 Android 触控可达性，官方 46px 的标题按钮高度扩展为 48dp。
 */
private val QfStatusPillEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

@Composable
fun QfExpandableStatusPill(
    messages: List<String>,
    onReadFirst: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 244.dp,
    durationMs: Int = 240,
) {
    val motionEnabled = LocalMotionEnabled.current
    val ms = if (motionEnabled) durationMs.coerceIn(80, 800) else 0
    val safeWidth = width.coerceIn(200.dp, 320.dp)
    var open by remember { mutableStateOf(false) }
    val triggerFocusRequester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val remaining = messages.size

    val widthSpec = if (ms > 0) tween<Dp>(ms, easing = QfStatusPillEase) else snap<Dp>()
    val heightSpec = if (ms > 0) tween<Dp>(ms, easing = QfStatusPillEase) else snap<Dp>()
    val animatedWidth by animateDpAsState(
        targetValue = if (open) safeWidth else 148.dp,
        animationSpec = widthSpec,
        label = "qfStatusPillWidth",
    )
    val animatedHeight by animateDpAsState(
        targetValue = if (open) 142.dp else 48.dp,
        animationSpec = heightSpec,
        label = "qfStatusPillHeight",
    )

    fun closePill() {
        open = false
        runCatching { triggerFocusRequester.requestFocus() }
    }

    val contentVisible = open || animatedHeight > 48.dp

    Surface(
        modifier = modifier
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && open) {
                    closePill()
                    true
                } else {
                    false
                }
            }
            .width(animatedWidth)
            .height(animatedHeight),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 1.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .focusRequester(triggerFocusRequester)
                    .clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = { open = !open },
                    )
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (open) "已展开" else "已收起"
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (remaining > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "未读",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    remaining.toString(),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (open) "−" else "+",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (contentVisible) {
                val contentModifier = if (open) Modifier else Modifier.clearAndSetSemantics { }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(contentModifier)
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    )
                    Text(
                        text = messages.firstOrNull() ?: "全部已读",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = {
                            if (remaining == 0) closePill() else onReadFirst()
                        },
                        enabled = open,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text(
                            if (remaining == 0) "收起" else "标为已读",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
