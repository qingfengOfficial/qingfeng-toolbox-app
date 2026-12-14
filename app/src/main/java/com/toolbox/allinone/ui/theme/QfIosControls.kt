package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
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

/**
 * iOS 2.0 控件层。
 *
 * 这些包装只在 [ThemeStyle.IOS] 下接管外观；其它主题原样调用 Material3，
 * 所以不会把 Google / 原生 / 玻璃 / 暖纸主题一起改掉。
 */

private val IosGreen = Color(0xFF34C759)
private val IosGreenDark = Color(0xFF30D158)
private val IosBlue = Color(0xFF007AFF)
private val IosBlueDark = Color(0xFF0A84FF)
private val IosTrackOffLight = Color(0xFFE9E9EA)
private val IosTrackOffDark = Color(0xFF39393D)
private val IosHairlineLight = Color(0x33000000)
private val IosHairlineDark = Color(0x33FFFFFF)

@Composable
fun QfSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    // 带图标 thumb 的开关仍交给 Material，避免吞掉调用方传入的 thumbContent。
    if (LocalThemeStyle.current != ThemeStyle.IOS || thumbContent != null) {
        MaterialSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            thumbContent = thumbContent,
            enabled = enabled,
            colors = colors,
            interactionSource = interaction,
        )
        return
    }

    val dark = LocalThemeDark.current
    val motionEnabled = LocalMotionEnabled.current
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = if (motionEnabled) {
            spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
        } else {
            snap()
        },
        label = "qfIosSwitchKnob",
    )
    val trackColor = when {
        !enabled -> (if (dark) IosTrackOffDark else IosTrackOffLight).copy(alpha = 0.55f)
        checked -> if (dark) IosGreenDark else IosGreen
        else -> if (dark) IosTrackOffDark else IosTrackOffLight
    }
    val borderColor = if (dark) IosHairlineDark else IosHairlineLight
    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            onValueChange = onCheckedChange,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interaction,
            indication = null,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(width = 51.dp, height = 44.dp)
            .then(toggleModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(51.dp)
                .height(31.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(0.5.dp, borderColor, CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = knobOffset, y = 2.dp)
                    .size(27.dp)
                    .shadow(1.5.dp, CircleShape)
                    .background(Color.White, CircleShape)
                    .border(0.5.dp, Color.Black.copy(alpha = 0.06f), CircleShape),
            )
        }
    }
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
private fun IosSliderThumb(state: SliderState, thumbColor: Color) {
    val scale by animateFloatAsState(
        targetValue = if (state.isDragging) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "qfIosSliderThumbScale",
    )
    Box(
        modifier = Modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(2.dp, CircleShape)
            .background(thumbColor, CircleShape)
            .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
    )
}

@Composable
private fun IosSliderTrack(state: SliderState, inactive: Color, active: Color) {
    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
        val trackHeight = 4.dp.toPx()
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
        border = BorderStroke(0.5.dp, hairline),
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
                        .clip(RoundedCornerShape(8.dp))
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
