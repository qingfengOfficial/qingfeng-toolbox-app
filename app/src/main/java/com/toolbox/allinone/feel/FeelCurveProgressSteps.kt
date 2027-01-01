package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

/**
 * FeelCurve `progress-steps` 的 Compose 适配。
 *
 * 官方默认：4 步、连线 380ms、节点 28px。
 * 已完成节点填充主色并显示勾号，当前节点放大到 1.12 并显示当前序号，未开始节点保持描边；
 * 步骤之间的连线按当前进度等速填充（只改 scaleX/线段终点，无宽度重排）；
 * 提供 44dp 触控节点（可点时走原生按钮语义并带焦点环）、标签单行省略、
 * 可选当前步骤提示与上一步/下一步按钮；读屏按「第 N 步，共 M 步」逐节点朗读。
 */
object QfProgressStepsDefaults {
    const val Steps: Int = 4
    const val LineMs: Int = 380
    val NodeSize: Dp = 28.dp
}

@Composable
fun QfProgressSteps(
    labels: List<String>,
    currentStep: Int,
    modifier: Modifier = Modifier,
    hints: List<String> = emptyList(),
    onStepChange: ((Int) -> Unit)? = null,
    lineMs: Int = QfProgressStepsDefaults.LineMs,
    nodeSize: Dp = QfProgressStepsDefaults.NodeSize,
) {
    if (labels.isEmpty()) return
    val feel = rememberFeelConfig()
    val count = labels.size
    val last = count - 1
    val safeCurrent = currentStep.coerceIn(0, last)
    val safeNode = nodeSize.coerceIn(22.dp, 40.dp)
    val safeRow = maxOf(44.dp, safeNode + 12.dp)
    val safeLine = lineMs.coerceIn(160, 800)
    val animatedStep by animateFloatAsState(
        targetValue = safeCurrent.toFloat(),
        animationSpec = if (feel.enabled) tween(feel.ms(safeLine), easing = LinearEasing) else tween(0),
        label = "progressStepsCurrent",
    )
    val scheme = MaterialTheme.colorScheme
    val trackColor = scheme.outlineVariant.copy(alpha = 0.55f)
    val activeColor = scheme.primary

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(safeRow),
        ) {
            Canvas(Modifier.matchParentSize()) {
                if (count <= 1) return@Canvas
                val cellWidth = size.width / count
                val nodePx = safeNode.toPx()
                val gap = 3.dp.toPx()
                val y = size.height / 2f
                for (index in 0 until last) {
                    val centerLeft = cellWidth * (index + 0.5f)
                    val centerRight = cellWidth * (index + 1.5f)
                    val start = centerLeft + nodePx / 2f + gap
                    val end = centerRight - nodePx / 2f - gap
                    if (end > start) {
                        drawLine(
                            color = trackColor,
                            start = Offset(start, y),
                            end = Offset(end, y),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        val fraction = (animatedStep - index).coerceIn(0f, 1f)
                        if (fraction > 0f) {
                            drawLine(
                                color = activeColor,
                                start = Offset(start, y),
                                end = Offset(start + (end - start) * fraction, y),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                labels.forEachIndexed { index, label ->
                    QfProgressStepNode(
                        modifier = Modifier.weight(1f),
                        index = index,
                        label = label,
                        count = count,
                        done = index < safeCurrent,
                        current = index == safeCurrent,
                        nodeSize = safeNode,
                        rowHeight = safeRow,
                        lineMs = safeLine,
                        feel = feel,
                        onClick = onStepChange?.let { change -> { change(index) } },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (index == safeCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (index == safeCurrent) scheme.onSurface else scheme.onSurfaceVariant,
                )
            }
        }
        hints.getOrNull(safeCurrent)?.takeIf { it.isNotBlank() }?.let { hint ->
            Text(
                text = hint,
                modifier = Modifier.padding(top = 10.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
        }
        if (onStepChange != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = { onStepChange((safeCurrent - 1).coerceAtLeast(0)) },
                    enabled = safeCurrent > 0,
                ) {
                    Text("上一步")
                }
                Text(
                    text = "${safeCurrent + 1}/$count",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Button(
                    onClick = { onStepChange((safeCurrent + 1).coerceAtMost(last)) },
                    enabled = safeCurrent < last,
                ) {
                    Text("下一步")
                }
            }
        }
    }
}

@Composable
private fun QfProgressStepNode(
    modifier: Modifier = Modifier,
    index: Int,
    label: String,
    count: Int,
    done: Boolean,
    current: Boolean,
    nodeSize: Dp,
    rowHeight: Dp,
    lineMs: Int,
    feel: FeelConfig,
    onClick: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val activeColor = scheme.primary
    val inactiveBorder = scheme.outlineVariant
    val moveMs = feel.ms(lineMs).coerceIn(1, 600)
    val colorSpec = if (feel.enabled) tween<Color>(moveMs) else tween<Color>(0)
    val scale by animateFloatAsState(
        targetValue = if (current) 1.12f else 1f,
        animationSpec = if (feel.enabled) tween(moveMs, easing = FastOutSlowInEasing) else tween(0),
        label = "stepNodeScale$index",
    )
    val bg by animateColorAsState(
        targetValue = if (done || current) activeColor else scheme.surfaceVariant.copy(alpha = 0.35f),
        animationSpec = colorSpec,
        label = "stepNodeBg$index",
    )
    val borderColor by animateColorAsState(
        targetValue = if (done || current) activeColor else inactiveBorder,
        animationSpec = colorSpec,
        label = "stepNodeBorder$index",
    )
    val ink = if (done || current) scheme.onPrimary else scheme.onSurfaceVariant
    var focused by remember { mutableStateOf(false) }
    val interactive = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    val state = when {
        done -> "已完成"
        current -> "当前步骤"
        else -> "未开始"
    }
    Box(
        modifier = modifier
            .height(rowHeight)
            .then(interactive)
            .onFocusChanged { focused = it.isFocused }
            .semantics(mergeDescendants = true) {
                contentDescription = "第 ${index + 1} 步，共 $count 步：$label"
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(nodeSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(bg)
                .border(
                    BorderStroke(if (focused) 2.dp else 1.5.dp, if (focused) scheme.onSurface else borderColor),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(nodeSize * 0.5f),
                )
            } else {
                Text(
                    text = "${index + 1}",
                    color = ink,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
