package com.toolbox.allinone.feel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.QfSplitMenuItem
import kotlin.math.roundToInt

/**
 * FeelCurve `split-save`（官方默认：位移 16px / 时长 320ms）：
 * 分区保存按钮：主键直接保存；右侧箭头展开另存/应用选项，选择后收起并把焦点归还箭头；
 * 每次保存后下方结果标签从下向上滑入显示「已保存 · N」或「副本 · N」。
 *
 * - 两键之间留 2dp 缝，左键圆角 14/3/3/14，右键圆角 3/14/14/3；
 * - 菜单使用 `AnimatedVisibility` 从 -travel 处上移淡入，Escape 收起并归还焦点；
 * - 选中项或主键保存时计数 +1，结果 `Animatable` 从 +travel 处滑入并重新播放；
 * - 关闭动效时所有位移与时长归零，只保留状态切换与可点击性。
 */
@Composable
fun QfSplitSaveButton(
    label: String,
    onSave: () -> Unit,
    menuItems: List<QfSplitMenuItem>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    travel: Dp = 16.dp,
    durationMs: Int = 320,
    primaryResultLabel: String = "已保存",
    secondaryResultLabel: String = "副本",
    moreDescription: String = "其他操作",
) {
    val motionEnabled = LocalMotionEnabled.current
    val ms = if (motionEnabled) durationMs.coerceIn(100, 1200) else 0
    val travelDp = travel.coerceIn(6.dp, 30.dp)
    val travelPx = with(LocalDensity.current) { travelDp.toPx() }
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val mainShape = RoundedCornerShape(topStart = 14.dp, topEnd = 3.dp, bottomEnd = 3.dp, bottomStart = 14.dp)
    val arrowShape = RoundedCornerShape(topStart = 3.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 3.dp)
    val menuShape = RoundedCornerShape(14.dp)
    val arrowFocusRequester = remember { FocusRequester() }
    val mainInteraction = remember { MutableInteractionSource() }
    val arrowInteraction = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    var expanded by remember { mutableStateOf(false) }
    var count by remember { mutableIntStateOf(0) }
    var lastWasSecondary by remember { mutableStateOf(false) }
    var mainFocused by remember { mutableStateOf(false) }
    var arrowFocused by remember { mutableStateOf(false) }
    val outputAnim = remember { Animatable(0f) }
    val arrowEnabled = enabled && menuItems.isNotEmpty()

    fun closeAndFocusArrow() {
        expanded = false
        runCatching { arrowFocusRequester.requestFocus() }
    }

    LaunchedEffect(count, motionEnabled, ms) {
        if (count == 0) return@LaunchedEffect
        outputAnim.snapTo(0f)
        if (motionEnabled) {
            outputAnim.animateTo(1f, tween(durationMillis = ms, easing = FastOutSlowInEasing))
        } else {
            outputAnim.snapTo(1f)
        }
    }

    Column(
        modifier = modifier.onPreviewKeyEvent { event ->
            if (expanded && event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                closeAndFocusArrow()
                true
            } else {
                false
            }
        },
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .height(48.dp)
                    .alpha(if (enabled) 1f else 0.45f)
                    .clip(mainShape)
                    .background(accent)
                    .then(if (mainFocused) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, mainShape) else Modifier)
                    .onFocusChanged { mainFocused = it.isFocused }
                    .clickable(
                        interactionSource = mainInteraction,
                        indication = indication,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = {
                            if (expanded) closeAndFocusArrow()
                            count += 1
                            lastWasSecondary = false
                            onSave()
                        },
                    )
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = onAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(48.dp)
                    .alpha(if (arrowEnabled) 1f else 0.45f)
                    .focusRequester(arrowFocusRequester)
                    .clip(arrowShape)
                    .background(accent)
                    .then(if (arrowFocused) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, arrowShape) else Modifier)
                    .onFocusChanged { arrowFocused = it.isFocused }
                    .clickable(
                        interactionSource = arrowInteraction,
                        indication = indication,
                        enabled = arrowEnabled,
                        role = Role.Button,
                        onClick = { expanded = !expanded },
                    )
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = moreDescription
                        stateDescription = if (expanded) "已展开" else "已收起"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = onAccent,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (motionEnabled) {
                fadeIn(tween(durationMillis = ms)) + slideInVertically(
                    animationSpec = tween(durationMillis = ms, easing = FastOutSlowInEasing),
                    initialOffsetY = { -travelPx.roundToInt() },
                )
            } else {
                fadeIn(tween(durationMillis = 0))
            },
            exit = if (motionEnabled) {
                fadeOut(tween(durationMillis = ms)) + slideOutVertically(
                    animationSpec = tween(durationMillis = ms, easing = FastOutSlowInEasing),
                    targetOffsetY = { -travelPx.roundToInt() },
                )
            } else {
                fadeOut(tween(durationMillis = 0))
            },
        ) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                menuItems.forEach { item ->
                    val itemInteraction = remember(item) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .widthIn(min = 176.dp)
                            .height(44.dp)
                            .alpha(if (item.enabled) 1f else 0.45f)
                            .clip(menuShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, outline.copy(alpha = 0.55f), menuShape)
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = indication,
                                enabled = item.enabled,
                                role = Role.Button,
                                onClick = {
                                    closeAndFocusArrow()
                                    count += 1
                                    lastWasSecondary = true
                                    item.onClick()
                                },
                            )
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.label,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (count > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${if (lastWasSecondary) secondaryResultLabel else primaryResultLabel} · $count",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .graphicsLayer {
                        val progress = outputAnim.value
                        translationY = (1f - progress) * travelPx
                        alpha = progress
                    }
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
    }
}
