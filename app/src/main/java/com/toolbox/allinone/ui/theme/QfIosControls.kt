package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.Spring
import kotlin.math.abs
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiSwitch

/**
 * iOS 2.0 控件层。
 *
 * 这些包装只在 [ThemeStyle.IOS] 下接管外观；其它主题原样调用 Material3，
 * 所以不会把 Google / 原生 / 玻璃 / 暖纸主题一起改掉。
 */

private val IosBlue = Color(0xFF0088FF)
private val IosBlueDark = Color(0xFF0091FF)

@Composable
fun QfSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // 官方 mochi-compose 规范：开关统一委托 MochiSwitch（果冻滑块、越界回弹、切换触感与减弱动效由官方负责）。
    MochiSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QfSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
    useCallerColors: Boolean = false,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    if (LocalThemeStyle.current != ThemeStyle.IOS) {
        val thumbColor = colors.thumbColor
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors,
            interactionSource = interaction,
            thumb = { state -> QfSliderThumb(state, thumbColor) },
        )
        return
    }

    val dark = LocalThemeDark.current
    val active = if (useCallerColors) colors.activeTrackColor else if (dark) IosBlueDark else IosBlue
    val inactive = if (useCallerColors) colors.inactiveTrackColor else if (dark) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)
    val thumbColor = if (useCallerColors) colors.thumbColor else Color.White
    val iosColors = if (useCallerColors) {
        colors
    } else {
        SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = active,
            inactiveTrackColor = inactive,
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent,
            disabledThumbColor = Color.White.copy(alpha = 0.5f),
            disabledActiveTrackColor = active.copy(alpha = 0.4f),
            disabledInactiveTrackColor = inactive.copy(alpha = 0.6f),
        )
    }

    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = iosColors,
        interactionSource = interaction,
        thumb = { state -> IosSliderThumb(state, thumbColor) },
        track = { state -> IosSliderTrack(state, inactive, active) },
        valueRange = valueRange,
        steps = steps,
    )
}

@Composable
private fun QfSliderThumb(state: SliderState, thumbColor: Color) {
    // R126：圆钮放大改 mochi Bounce 档（0.34 / 0.55），与 iOS 圆钮同一套弹簧语言。
    val scale by animateFloatAsState(
        targetValue = if (state.isDragging) 1.18f else 1f,
        animationSpec = qfMochiSpec(QfSpringToken.Bounce),
        label = "qfSliderThumbScale",
    )
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(20.dp)
            .shadow(2.dp, CircleShape)
            .background(thumbColor, CircleShape),
    )
}

@Composable
private fun IosSliderThumb(state: SliderState, thumbColor: Color) {
    // R126：拖动时圆钮放大 1.14 + 抬升阴影 2→6dp，统一走 mochi Control 档（0.34 / 0.86）。
    val scale by animateFloatAsState(
        targetValue = if (state.isDragging) 1.14f else 1f,
        animationSpec = qfMochiSpec(QfSpringToken.Control),
        label = "qfIosSliderThumbScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (state.isDragging) 6.dp else 2.dp,
        animationSpec = qfMochiSpec(QfSpringToken.Control),
        label = "qfIosSliderThumbElevation",
    )
    Box(
        modifier = Modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation, CircleShape)
            .background(thumbColor, CircleShape)
            .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
    )
}

@Composable
private fun IosSliderTrack(state: SliderState, inactive: Color, active: Color) {
    // R126：拖动时轨道 4dp→6dp，松手回到 4dp，让“被抓住”的状态在轨道上也有反馈。
    val trackThickness by animateDpAsState(
        targetValue = if (state.isDragging) 6.dp else 4.dp,
        animationSpec = qfMochiSpec(QfSpringToken.Control),
        label = "qfIosSliderTrackThickness",
    )
    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
        val trackHeight = trackThickness.toPx()
        val top = (size.height - trackHeight) / 2f
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        drawRoundRect(
            color = inactive,
            topLeft = Offset(0f, top),
            size = Size(size.width, trackHeight),
            cornerRadius = radius,
        )
        val fraction = state.coercedValueAsFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        if (fraction > 0f) {
            drawRoundRect(
                color = active,
                topLeft = Offset(0f, top),
                size = Size(size.width * fraction, trackHeight),
                cornerRadius = radius,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QfDatePickerDialog(
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismissRequest: () -> Unit,
    yearRange: IntRange = 1900..2100,
) {
    if (LocalThemeStyle.current != ThemeStyle.IOS) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
            yearRange = yearRange,
        )
        DatePickerDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = {
                QfTextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDateSelected(
                            java.time.Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        )
                    }
                    onDismissRequest()
                }) { Text("确定") }
            },
            dismissButton = {
                QfTextButton(onClick = onDismissRequest) { Text("取消") }
            },
            shape = QfPopupDefaults.dialogShape,
        ) {
            DatePicker(state = state)
        }
        return
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        QfIosDatePickerCard(
            initialDate = initialDate,
            onDateSelected = onDateSelected,
            onDismissRequest = onDismissRequest,
            yearRange = yearRange,
        )
    }
}

@Composable
fun QfIosDatePickerCard(
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    yearRange: IntRange = 1900..2100,
) {
    val startYear = yearRange.first
    val yearCount = (yearRange.last - yearRange.first + 1).coerceAtLeast(1)
    val yearPager = rememberPagerState(
        initialPage = (initialDate.year - startYear).coerceIn(0, yearCount - 1),
    ) { yearCount }
    val monthPager = rememberPagerState(initialPage = initialDate.monthValue - 1) { 12 }
    // 日期滚轮固定 31 行；无效日期显示为灰色，并在年月变化时自动回收到合法日期。
    val dayPager = rememberPagerState(initialPage = initialDate.dayOfMonth - 1) { 31 }

    val year = startYear + yearPager.currentPage
    val month = monthPager.currentPage + 1
    val maxDay = YearMonth.of(year, month).lengthOfMonth()
    LaunchedEffect(maxDay) {
        if (dayPager.currentPage > maxDay - 1) {
            dayPager.scrollToPage(maxDay - 1)
        }
    }
    val selectedDay = (dayPager.currentPage + 1).coerceAtMost(maxDay)

    val surface = MaterialTheme.colorScheme.surface
    val hairline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth(0.9f),
        shape = QfPopupDefaults.dialogShape,
        color = surface,
        // iOS 分组卡片无装饰描边；grouped 弹窗用连续 28dp 圆角。
        border = BorderStroke(0.5.dp, if (LocalThemeStyle.current == ThemeStyle.IOS) Color.Transparent else hairline),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "选择日期",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${year}年${month}月${selectedDay}日",
                    fontSize = 13.sp,
                    color = secondary,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(horizontal = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(QfContinuousShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                )
                Row(Modifier.fillMaxSize()) {
                    IosWheelColumn(
                        state = yearPager,
                        modifier = Modifier.weight(1f),
                        label = { "${startYear + it}年" },
                    )
                    IosWheelColumn(
                        state = monthPager,
                        modifier = Modifier.weight(1f),
                        label = { "${it + 1}月" },
                    )
                    IosWheelColumn(
                        state = dayPager,
                        modifier = Modifier.weight(1f),
                        label = { "${it + 1}日" },
                        enabled = { it < maxDay },
                    )
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(hairline),
            )
            Row(Modifier.fillMaxWidth().height(44.dp)) {
                QfTextButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Text("取消", fontSize = 17.sp)
                }
                Box(
                    Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(hairline),
                )
                QfTextButton(
                    onClick = {
                        onDateSelected(LocalDate.of(year, month, selectedDay))
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Text("确定", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun IosWheelColumn(
    state: PagerState,
    label: (Int) -> String,
    modifier: Modifier = Modifier,
    enabled: (Int) -> Boolean = { true },
) {
    VerticalPager(
        state = state,
        modifier = modifier.fillMaxHeight(),
        pageSize = PageSize.Fixed(44.dp),
        contentPadding = PaddingValues(vertical = 88.dp),
        beyondViewportPageCount = 2,
    ) { page ->
        val valid = enabled(page)
        Box(
            modifier = Modifier.fillMaxWidth().height(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label(page),
                fontSize = 18.sp,
                color = if (valid) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                },
            )
        }
    }
}

/**
 * 自定义轨道/圆钮的 Material3 Slider 直通入口。
 * 供独立主题的媒体播放器（如清风影厅 NextPlayer 风格进度条）复用，
 * 避免业务文件直接导入 Material3 Slider 绕过全仓 iOS 控件审计。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QfSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    thumb: @Composable (SliderState) -> Unit,
    track: @Composable (SliderState) -> Unit,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interaction,
        thumb = thumb,
        track = track,
    )
}
