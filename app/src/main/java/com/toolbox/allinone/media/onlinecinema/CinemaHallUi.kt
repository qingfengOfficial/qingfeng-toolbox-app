package com.toolbox.allinone.media.onlinecinema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ButtonDefaults
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import coil.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.toolbox.allinone.R
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.QfShimmerPlaceholder
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.shimmer
import com.valentinilk.shimmer.rememberShimmer
import kotlinx.coroutines.delay
import com.toolbox.allinone.ui.theme.qfClickable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import ui.feice.mochi.basic.MochiTextField


/**
 * 清风影厅视觉系统：流媒体版式（深夜蓝 + 银幕黑 + 电光蓝高亮），
 * 覆盖频道导航、推荐 Hero、3 列海报、直播中心、收藏与影片详情。
 */

enum class CinemaHallTab(val label: String) {
    LIBRARY("推荐"), LIVE("直播"), FAVORITES("收藏")
}

enum class CinemaChannel(
    val label: String,
    val tab: CinemaHallTab,
    val category: CinemaCategory?,
) {
    RECOMMEND("推荐", CinemaHallTab.LIBRARY, CinemaCategory.FEATURE),
    FEATURE("电影", CinemaHallTab.LIBRARY, CinemaCategory.FEATURE),
    TV("剧集", CinemaHallTab.LIBRARY, CinemaCategory.TV),
    ANIMATION("动画", CinemaHallTab.LIBRARY, CinemaCategory.ANIMATION),
    DOCUMENTARY("纪录片", CinemaHallTab.LIBRARY, CinemaCategory.DOCUMENTARY),
    API("接口", CinemaHallTab.LIBRARY, null),
    LIVE("直播", CinemaHallTab.LIVE, null),
    FAVORITES("收藏", CinemaHallTab.FAVORITES, null),
}

fun cinemaColorScheme(isDark: Boolean): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = Color(0xFF6EA8FF),
        onPrimary = Color(0xFF06152E),
        primaryContainer = Color(0xFF17325F),
        onPrimaryContainer = Color(0xFFD6E6FF),
        secondary = Color(0xFF7DD3FC),
        onSecondary = Color(0xFF06232E),
        secondaryContainer = Color(0xFF123B4D),
        onSecondaryContainer = Color(0xFFD5F1FF),
        tertiary = Color(0xFFF5C451),
        onTertiary = Color(0xFF2B1F03),
        tertiaryContainer = Color(0xFF3C2F0D),
        onTertiaryContainer = Color(0xFFFFE08A),
        background = Color(0xFF070B12),
        onBackground = Color(0xFFF3F7FF),
        surface = Color(0xFF111827),
        onSurface = Color(0xFFF3F7FF),
        surfaceVariant = Color(0xFF1A2436),
        onSurfaceVariant = Color(0xFF9DAAC0),
        outline = Color(0xFF7C8DA7),
        outlineVariant = Color(0xFF28354B),
        error = Color(0xFFFF8A80),
        onError = Color(0xFF3B0805),
        errorContainer = Color(0xFF5A1814),
        onErrorContainer = Color(0xFFFFDAD6),
        surfaceTint = Color(0xFF6EA8FF),
        inverseSurface = Color(0xFFF3F7FF),
        inverseOnSurface = Color(0xFF172033),
        inversePrimary = Color(0xFF2563EB),
        surfaceContainerLowest = Color(0xFF05080E),
        surfaceContainerLow = Color(0xFF0D1320),
        surfaceContainer = Color(0xFF131B2B),
        surfaceContainerHigh = Color(0xFF1A2437),
        surfaceContainerHighest = Color(0xFF223048),
        surfaceBright = Color(0xFF2B3B55),
        surfaceDim = Color(0xFF060A11),
        scrim = Color(0xFF000000),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF2563EB),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCE8FF),
        onPrimaryContainer = Color(0xFF0A2A66),
        secondary = Color(0xFF0284C7),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD9F2FF),
        onSecondaryContainer = Color(0xFF062C3D),
        tertiary = Color(0xFFB45309),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFE4B8),
        onTertiaryContainer = Color(0xFF3B2800),
        background = Color(0xFFF4F6FB),
        onBackground = Color(0xFF101828),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF101828),
        surfaceVariant = Color(0xFFE8EDF6),
        onSurfaceVariant = Color(0xFF5C6B84),
        outline = Color(0xFF8493AA),
        outlineVariant = Color(0xFFD5DDEA),
        error = Color(0xFFD92D20),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFEE4E2),
        onErrorContainer = Color(0xFF7A271A),
        surfaceTint = Color(0xFF2563EB),
        inverseSurface = Color(0xFF1D2939),
        inverseOnSurface = Color(0xFFF2F4F7),
        inversePrimary = Color(0xFF9CC0FF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFBFCFE),
        surfaceContainer = Color(0xFFF1F4FA),
        surfaceContainerHigh = Color(0xFFE9EEF7),
        surfaceContainerHighest = Color(0xFFE1E8F3),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFE7ECF4),
        scrim = Color(0xFF000000),
    )
}

internal fun cinemaDateLabel(): String {
    val calendar = Calendar.getInstance()
    val week = when (calendar.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "周一"
        Calendar.TUESDAY -> "周二"
        Calendar.WEDNESDAY -> "周三"
        Calendar.THURSDAY -> "周四"
        Calendar.FRIDAY -> "周五"
        Calendar.SATURDAY -> "周六"
        else -> "周日"
    }
    return "${calendar.get(Calendar.MONTH) + 1}月${calendar.get(Calendar.DAY_OF_MONTH)}日 · $week"
}

private val CinemaInk = Color(0xFFF7FAFF)
private val CinemaDeepInk = Color(0xFF0B1220)
private val CinemaOnline = Color(0xFF34D399)

@Composable
fun CinemaHallMasthead(
    selected: CinemaChannel,
    counts: Map<CinemaChannel, Int>,
    dateLabel: String,
    onSelect: (CinemaChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val libraryCount = counts[CinemaChannel.RECOMMEND] ?: 0
    val liveCount = counts[CinemaChannel.LIVE] ?: 0
    val apiCount = counts[CinemaChannel.API] ?: 0
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(scheme.primary, scheme.secondary))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "清风影厅",
                        color = scheme.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.2.sp,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(7.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = scheme.primary.copy(alpha = 0.14f),
                    ) {
                        Text(
                            "公版 · 接口",
                            color = scheme.primary,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    "$dateLabel · $libraryCount 部影片 · $apiCount 接口 · $liveCount 直播",
                    color = scheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CinemaChannel.entries.forEach { channel ->
                val active = channel == selected
                Column(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .qfClickable { onSelect(channel) }
                        .padding(horizontal = 3.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        channel.label,
                        color = if (active) scheme.onBackground else scheme.onSurfaceVariant,
                        fontSize = if (active) 15.5.sp else 14.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .width(18.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) scheme.primary else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
fun CinemaSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    searching: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = scheme.surfaceVariant.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .padding(start = 14.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (LocalInspectionMode.current) {
                    // 预览/截图环境不挂真实输入控件，避免 layoutlib 为 IME 光标反复布局
                    Text(
                        value.ifBlank { placeholder },
                        color = if (value.isBlank()) scheme.onSurfaceVariant.copy(alpha = 0.78f) else scheme.onSurface,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    if (value.isBlank()) {
                        Text(
                            placeholder,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "清空",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            if (onSearch != null) {
                Spacer(Modifier.width(2.dp))
                Surface(
                    onClick = onSearch,
                    enabled = !searching,
                    shape = CircleShape,
                    color = scheme.primary,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (searching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = scheme.onPrimary,
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "搜索",
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.width(9.dp))
            }
        }
    }
}

@Composable
fun CinemaFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.58f),
        border = if (selected) null else BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            Modifier
                .fillMaxHeight()
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                label,
                color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun CinemaPosterArtwork(
    title: String,
    year: String,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
    showBrand: Boolean = false,
    showTitle: Boolean = false,
) {
    val palettes = listOf(
        listOf(Color(0xFF041826), Color(0xFF0B4F6C), Color(0xFFFFE0A3), Color(0xFF8BE9FD)),
        listOf(Color(0xFF120A2B), Color(0xFF4C1D95), Color(0xFFFDE68A), Color(0xFFC4B5FD)),
        listOf(Color(0xFF031F1B), Color(0xFF0F5C52), Color(0xFFFFE7A8), Color(0xFF86EFAC)),
        listOf(Color(0xFF1B0A15), Color(0xFF6B1E3C), Color(0xFFFFD0A6), Color(0xFFFDA4AF)),
        listOf(Color(0xFF241106), Color(0xFF8A3B12), Color(0xFFFFE4B5), Color(0xFFFDBA74)),
        listOf(Color(0xFF071B3A), Color(0xFF1D4ED8), Color(0xFFFFE9C7), Color(0xFF93C5FD)),
    )
    val hash = title.hashCode()
    val seed = abs(if (hash == Int.MIN_VALUE) 0 else hash)
    val palette = palettes[(seed / 13) % palettes.size]
    val deep = palette[0]
    val mid = palette[1]
    val sun = palette[2]
    val haze = palette[3]
    val scene = (seed / 7 + seed / 17) % 6
    val sunX = 0.60f + (seed % 21) / 100f
    val peakShift = (seed % 17) / 100f
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(deep, mid, mid)))
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            var rng = seed xor 0x5F3759DF
            fun rnd(): Float {
                rng = rng * 1664525 + 1013904223
                return ((rng ushr 8) and 0xFFFF) / 65535f
            }
            val ink = Color(0xFF050912)
            val drawGlow: (Float, Float, Float, Float) -> Unit = { cx, cy, radius, alpha ->
                drawCircle(sun.copy(alpha = alpha * 0.42f), radius = radius * 1.85f, center = Offset(cx, cy))
                drawCircle(sun.copy(alpha = alpha), radius = radius, center = Offset(cx, cy))
                drawCircle(sun.copy(alpha = 0.92f), radius = radius * 0.46f, center = Offset(cx, cy))
            }
            val scatterStars: (Int, Float) -> Unit = { count, maxY ->
                repeat(count) {
                    drawCircle(
                        color = sun.copy(alpha = 0.28f + rnd() * 0.48f),
                        radius = w * (0.0028f + rnd() * 0.0038f),
                        center = Offset(rnd() * w, rnd() * h * maxY),
                    )
                }
            }
            when (scene) {
                0 -> {
                    // 山湖暮色：太阳、三层远山、湖面倒影与松林剪影
                    val horizon = h * 0.60f
                    scatterStars(10, 0.42f)
                    drawGlow(w * sunX, h * 0.30f, w * 0.070f, 0.27f)
                    drawRect(
                        color = haze.copy(alpha = 0.10f),
                        topLeft = Offset(0f, horizon - h * 0.12f),
                        size = androidx.compose.ui.geometry.Size(w, h * 0.12f),
                    )
                    val far = Path().apply {
                        moveTo(0f, horizon)
                        lineTo(w * 0.10f, h * (0.42f - peakShift * 0.15f))
                        lineTo(w * 0.20f, h * 0.49f)
                        lineTo(w * 0.34f, h * (0.35f + peakShift * 0.16f))
                        lineTo(w * 0.47f, h * 0.48f)
                        lineTo(w * 0.61f, h * 0.43f)
                        lineTo(w * 0.76f, h * (0.38f - peakShift * 0.10f))
                        lineTo(w * 0.89f, h * 0.49f)
                        lineTo(w, h * 0.44f)
                        lineTo(w, horizon)
                        close()
                    }
                    drawPath(far, deep.copy(alpha = 0.46f))
                    val midHill = Path().apply {
                        moveTo(0f, horizon)
                        lineTo(w * 0.14f, h * 0.53f)
                        lineTo(w * 0.30f, h * (0.47f + peakShift * 0.10f))
                        lineTo(w * 0.45f, h * 0.56f)
                        lineTo(w * 0.62f, h * 0.50f)
                        lineTo(w * 0.78f, h * 0.56f)
                        lineTo(w * 0.92f, h * 0.49f)
                        lineTo(w, h * 0.53f)
                        lineTo(w, horizon)
                        close()
                    }
                    drawPath(midHill, deep.copy(alpha = 0.78f))
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(mid.copy(alpha = 0.42f), deep.copy(alpha = 0.94f)),
                            startY = horizon,
                            endY = h,
                        ),
                        topLeft = Offset(0f, horizon),
                        size = androidx.compose.ui.geometry.Size(w, h - horizon),
                    )
                    for (i in 0 until 5) {
                        val ly = horizon + h * (0.045f + i * 0.065f)
                        val half = w * (0.15f - i * 0.024f)
                        drawLine(
                            color = sun.copy(alpha = 0.26f - i * 0.04f),
                            start = Offset(w * sunX - half, ly),
                            end = Offset(w * sunX + half, ly),
                            strokeWidth = (1.2f + i * 0.25f).dp.toPx(),
                        )
                    }
                    val pine: (Float, Float, Float, Float, Color) -> Unit = { cx, base, height, half, color ->
                        val tree = Path().apply {
                            moveTo(cx, base - height)
                            lineTo(cx + half, base)
                            lineTo(cx - half, base)
                            close()
                        }
                        drawPath(tree, color)
                    }
                    val nearInk = ink.copy(alpha = 0.92f)
                    pine(w * 0.03f, h, h * 0.42f, w * 0.030f, nearInk)
                    pine(w * 0.085f, h, h * 0.31f, w * 0.024f, nearInk)
                    pine(w * 0.135f, h, h * 0.22f, w * 0.018f, nearInk)
                    pine(w * 0.93f, h, h * 0.36f, w * 0.028f, nearInk)
                    pine(w * 0.985f, h, h * 0.27f, w * 0.022f, nearInk)
                }
                1 -> {
                    // 都会夜景：月光、探照光柱、密集楼群与窗灯
                    scatterStars(18, 0.46f)
                    drawGlow(w * 0.73f, h * 0.26f, w * 0.082f, 0.22f)
                    val beam = Path().apply {
                        moveTo(w * 0.30f, h)
                        lineTo(w * 0.02f, 0f)
                        lineTo(w * 0.17f, 0f)
                        close()
                    }
                    drawPath(beam, haze.copy(alpha = 0.11f))
                    val beam2 = Path().apply {
                        moveTo(w * 0.52f, h)
                        lineTo(w * 0.84f, 0f)
                        lineTo(w * 0.93f, 0f)
                        close()
                    }
                    drawPath(beam2, haze.copy(alpha = 0.08f))
                    var x = 0f
                    var idx = 0
                    while (x < w) {
                        val bw = w * (0.055f + rnd() * 0.06f)
                        val bh = h * (0.26f + rnd() * 0.30f)
                        val top = h - bh
                        val body = if (idx % 3 == 0) deep.copy(alpha = 0.92f) else ink.copy(alpha = 0.86f)
                        drawRect(color = body, topLeft = Offset(x, top), size = androidx.compose.ui.geometry.Size(bw * 1.04f, bh))
                        if (idx % 4 == 1) {
                            drawLine(
                                color = body,
                                start = Offset(x + bw * 0.5f, top),
                                end = Offset(x + bw * 0.5f, top - h * 0.055f),
                                strokeWidth = 1.4.dp.toPx(),
                            )
                        }
                        val cols = 2 + (idx % 2)
                        val rows = (bh / (h * 0.085f)).toInt().coerceAtLeast(2)
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                if (rnd() > 0.46f) {
                                    drawRect(
                                        color = sun.copy(alpha = 0.42f + rnd() * 0.34f),
                                        topLeft = Offset(
                                            x + bw * (0.16f + c * 0.38f),
                                            top + h * 0.035f + r * h * 0.075f,
                                        ),
                                        size = androidx.compose.ui.geometry.Size(w * 0.011f, h * 0.030f),
                                    )
                                }
                            }
                        }
                        x += bw * 0.92f
                        idx++
                    }
                    drawRect(
                        color = ink.copy(alpha = 0.72f),
                        topLeft = Offset(0f, h * 0.89f),
                        size = androidx.compose.ui.geometry.Size(w, h * 0.11f),
                    )
                    for (i in 0 until 9) {
                        drawLine(
                            color = sun.copy(alpha = 0.30f),
                            start = Offset(w * (0.03f + i * 0.115f), h * 0.945f),
                            end = Offset(w * (0.08f + i * 0.115f), h * 0.945f),
                            strokeWidth = 1.6.dp.toPx(),
                        )
                    }
                }
                2 -> {
                    // 海上日出：低垂太阳、海平线、波光与帆船剪影
                    val horizon = h * 0.52f
                    scatterStars(8, 0.30f)
                    drawGlow(w * 0.67f, horizon - h * 0.07f, w * 0.10f, 0.30f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(mid.copy(alpha = 0.65f), deep.copy(alpha = 0.96f)),
                            startY = horizon,
                            endY = h,
                        ),
                        topLeft = Offset(0f, horizon),
                        size = androidx.compose.ui.geometry.Size(w, h - horizon),
                    )
                    for (i in 0 until 7) {
                        val ly = horizon + h * (0.035f + i * 0.068f)
                        val half = w * (0.20f - i * 0.022f)
                        drawLine(
                            color = sun.copy(alpha = 0.30f - i * 0.035f),
                            start = Offset(w * 0.67f - half, ly),
                            end = Offset(w * 0.67f + half, ly),
                            strokeWidth = (1.1f + i * 0.35f).dp.toPx(),
                        )
                    }
                    for (i in 0 until 12) {
                        val wy = horizon + h * (0.04f + rnd() * 0.40f)
                        val wx = rnd() * w * 0.86f
                        val wl = w * (0.04f + rnd() * 0.10f)
                        drawLine(
                            color = haze.copy(alpha = 0.12f + rnd() * 0.10f),
                            start = Offset(wx, wy),
                            end = Offset(wx + wl, wy),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    val boatX = w * 0.28f
                    val boatY = horizon + h * 0.055f
                    val sail = Path().apply {
                        moveTo(boatX, boatY - h * 0.28f)
                        lineTo(boatX + w * 0.115f, boatY - h * 0.035f)
                        lineTo(boatX, boatY - h * 0.035f)
                        close()
                    }
                    drawPath(sail, ink.copy(alpha = 0.88f))
                    val sail2 = Path().apply {
                        moveTo(boatX - w * 0.018f, boatY - h * 0.22f)
                        lineTo(boatX - w * 0.018f, boatY - h * 0.035f)
                        lineTo(boatX - w * 0.085f, boatY - h * 0.035f)
                        close()
                    }
                    drawPath(sail2, ink.copy(alpha = 0.72f))
                    val hull = Path().apply {
                        moveTo(boatX - w * 0.11f, boatY - h * 0.035f)
                        lineTo(boatX + w * 0.135f, boatY - h * 0.035f)
                        lineTo(boatX + w * 0.095f, boatY + h * 0.015f)
                        lineTo(boatX - w * 0.075f, boatY + h * 0.015f)
                        close()
                    }
                    drawPath(hull, ink.copy(alpha = 0.94f))
                    drawLine(
                        color = sun.copy(alpha = 0.18f),
                        start = Offset(boatX - w * 0.07f, boatY + h * 0.055f),
                        end = Offset(boatX + w * 0.10f, boatY + h * 0.055f),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
                3 -> {
                    // 沙丘弯月：星点、金字塔远景与三层流线沙丘
                    scatterStars(22, 0.52f)
                    val moonX = w * 0.70f
                    val moonY = h * 0.26f
                    drawGlow(moonX, moonY, w * 0.075f, 0.20f)
                    drawCircle(color = deep.copy(alpha = 0.94f), radius = w * 0.060f, center = Offset(moonX + w * 0.026f, moonY - h * 0.022f))
                    val pyramid1 = Path().apply {
                        moveTo(w * 0.10f, h * 0.58f)
                        lineTo(w * 0.20f, h * 0.42f)
                        lineTo(w * 0.31f, h * 0.58f)
                        close()
                    }
                    drawPath(pyramid1, deep.copy(alpha = 0.54f))
                    val pyramid2 = Path().apply {
                        moveTo(w * 0.24f, h * 0.58f)
                        lineTo(w * 0.31f, h * 0.47f)
                        lineTo(w * 0.39f, h * 0.58f)
                        close()
                    }
                    drawPath(pyramid2, deep.copy(alpha = 0.42f))
                    val duneFar = Path().apply {
                        moveTo(0f, h * 0.55f)
                        quadraticTo(w * 0.22f, h * 0.43f, w * 0.48f, h * 0.57f)
                        quadraticTo(w * 0.74f, h * 0.68f, w, h * 0.50f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(duneFar, mid.copy(alpha = 0.62f))
                    val duneMid = Path().apply {
                        moveTo(0f, h * 0.70f)
                        quadraticTo(w * 0.28f, h * 0.55f, w * 0.56f, h * 0.72f)
                        quadraticTo(w * 0.82f, h * 0.84f, w, h * 0.66f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(duneMid, deep.copy(alpha = 0.58f))
                    val duneNear = Path().apply {
                        moveTo(0f, h * 0.86f)
                        quadraticTo(w * 0.34f, h * 0.74f, w * 0.64f, h * 0.88f)
                        quadraticTo(w * 0.84f, h * 0.96f, w, h * 0.84f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(duneNear, ink.copy(alpha = 0.88f))
                    drawLine(
                        color = haze.copy(alpha = 0.14f),
                        start = Offset(w * 0.08f, h * 0.69f),
                        end = Offset(w * 0.38f, h * 0.63f),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                    drawLine(
                        color = haze.copy(alpha = 0.10f),
                        start = Offset(w * 0.55f, h * 0.80f),
                        end = Offset(w * 0.86f, h * 0.75f),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                }
                4 -> {
                    // 海岸灯塔：旋转光束、灯塔剪影、松林与夜海
                    val horizon = h * 0.66f
                    scatterStars(20, 0.55f)
                    drawGlow(w * 0.20f, h * 0.25f, w * 0.050f, 0.20f)
                    val lampX = w * 0.76f
                    val lampY = h * 0.36f
                    val beamWide = Path().apply {
                        moveTo(lampX, lampY)
                        lineTo(0f, h * 0.10f)
                        lineTo(0f, h * 0.38f)
                        close()
                    }
                    drawPath(beamWide, sun.copy(alpha = 0.11f))
                    val beamCore = Path().apply {
                        moveTo(lampX, lampY)
                        lineTo(0f, h * 0.20f)
                        lineTo(0f, h * 0.29f)
                        close()
                    }
                    drawPath(beamCore, sun.copy(alpha = 0.12f))
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(mid.copy(alpha = 0.72f), deep.copy(alpha = 0.96f)),
                            startY = horizon,
                            endY = h,
                        ),
                        topLeft = Offset(0f, horizon),
                        size = androidx.compose.ui.geometry.Size(w, h - horizon),
                    )
                    for (i in 0 until 5) {
                        drawLine(
                            color = haze.copy(alpha = 0.14f),
                            start = Offset(w * (0.04f + i * 0.14f), horizon + h * (0.05f + i * 0.045f)),
                            end = Offset(w * (0.20f + i * 0.14f), horizon + h * (0.05f + i * 0.045f)),
                            strokeWidth = 1.2.dp.toPx(),
                        )
                    }
                    val cliff = Path().apply {
                        moveTo(w * 0.58f, h)
                        lineTo(w * 0.64f, h * 0.80f)
                        lineTo(w * 0.74f, h * 0.75f)
                        lineTo(w * 0.86f, h * 0.72f)
                        lineTo(w * 0.94f, h * 0.76f)
                        lineTo(w, h * 0.74f)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(cliff, ink.copy(alpha = 0.92f))
                    val tower = Path().apply {
                        moveTo(lampX - w * 0.026f, lampY + h * 0.03f)
                        lineTo(lampX + w * 0.026f, lampY + h * 0.03f)
                        lineTo(lampX + w * 0.045f, h * 0.77f)
                        lineTo(lampX - w * 0.045f, h * 0.77f)
                        close()
                    }
                    drawPath(tower, haze.copy(alpha = 0.72f))
                    drawRect(color = deep.copy(alpha = 0.62f), topLeft = Offset(lampX - w * 0.040f, lampY + h * 0.15f), size = androidx.compose.ui.geometry.Size(w * 0.080f, h * 0.055f))
                    drawRect(color = deep.copy(alpha = 0.62f), topLeft = Offset(lampX - w * 0.034f, lampY + h * 0.29f), size = androidx.compose.ui.geometry.Size(w * 0.068f, h * 0.055f))
                    drawRect(color = ink.copy(alpha = 0.92f), topLeft = Offset(lampX - w * 0.034f, lampY - h * 0.015f), size = androidx.compose.ui.geometry.Size(w * 0.068f, h * 0.05f))
                    drawCircle(color = sun.copy(alpha = 0.94f), radius = w * 0.017f, center = Offset(lampX, lampY + h * 0.008f))
                    drawCircle(color = sun.copy(alpha = 0.26f), radius = w * 0.045f, center = Offset(lampX, lampY + h * 0.008f))
                    val roof = Path().apply {
                        moveTo(lampX - w * 0.040f, lampY - h * 0.015f)
                        lineTo(lampX, lampY - h * 0.085f)
                        lineTo(lampX + w * 0.040f, lampY - h * 0.015f)
                        close()
                    }
                    drawPath(roof, ink.copy(alpha = 0.94f))
                    val pine: (Float, Float, Float, Float, Color) -> Unit = { cx, base, height, half, color ->
                        val tree = Path().apply {
                            moveTo(cx, base - height)
                            lineTo(cx + half, base)
                            lineTo(cx - half, base)
                            close()
                        }
                        drawPath(tree, color)
                    }
                    pine(w * 0.08f, h * 0.96f, h * 0.34f, w * 0.030f, ink.copy(alpha = 0.90f))
                    pine(w * 0.16f, h * 0.98f, h * 0.24f, w * 0.022f, ink.copy(alpha = 0.84f))
                    pine(w * 0.45f, h * 0.98f, h * 0.20f, w * 0.019f, ink.copy(alpha = 0.80f))
                }
                else -> {
                    // 星环行星：星云、带环行星与卫星
                    scatterStars(42, 0.92f)
                    drawCircle(color = haze.copy(alpha = 0.12f), radius = w * 0.30f, center = Offset(w * 0.24f, h * 0.32f))
                    drawCircle(color = sun.copy(alpha = 0.08f), radius = w * 0.20f, center = Offset(w * 0.78f, h * 0.16f))
                    val cx = w * 0.64f
                    val cy = h * 0.56f
                    val pr = w * 0.235f
                    val ringTop = Offset(cx - pr * 1.55f, cy - pr * 0.36f)
                    val ringSize = androidx.compose.ui.geometry.Size(pr * 3.10f, pr * 0.72f)
                    drawOval(
                        color = sun.copy(alpha = 0.40f),
                        topLeft = ringTop,
                        size = ringSize,
                        style = Stroke(width = 2.0.dp.toPx()),
                    )
                    drawOval(
                        color = haze.copy(alpha = 0.22f),
                        topLeft = Offset(cx - pr * 1.34f, cy - pr * 0.28f),
                        size = androidx.compose.ui.geometry.Size(pr * 2.68f, pr * 0.56f),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    drawCircle(color = mid, radius = pr, center = Offset(cx, cy))
                    drawCircle(color = haze.copy(alpha = 0.30f), radius = pr * 0.80f, center = Offset(cx - pr * 0.12f, cy - pr * 0.10f))
                    drawCircle(color = deep.copy(alpha = 0.62f), radius = pr * 0.86f, center = Offset(cx + pr * 0.42f, cy + pr * 0.22f))
                    drawArc(
                        color = sun.copy(alpha = 0.50f),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = ringTop,
                        size = ringSize,
                        style = Stroke(width = 2.2.dp.toPx()),
                    )
                    drawCircle(color = sun.copy(alpha = 0.80f), radius = pr * 0.09f, center = Offset(w * 0.22f, h * 0.68f))
                    drawCircle(color = sun.copy(alpha = 0.14f), radius = pr * 0.20f, center = Offset(w * 0.22f, h * 0.68f))
                }
            }
            // 镜头暗角与底部压暗
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent, Color.Black.copy(alpha = 0.30f))
                )
            )
        }
        if (showBrand || showTitle) {
            Column(
                Modifier.fillMaxSize().padding(if (dense) 9.dp else 11.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                if (showBrand) {
                    Text(
                        "QINGFENG CINEMA",
                        color = Color.White.copy(alpha = 0.74f),
                        fontSize = if (dense) 5.5.sp else 6.5.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Spacer(Modifier.height(1.dp))
                }
                if (showTitle) {
                    Text(
                        title,
                        color = CinemaInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (dense) 10.5.sp else 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}

@Composable
private fun CinemaPosterBox(
    film: CinemaFilm,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
    showBrand: Boolean = false,
    showTitle: Boolean = false,
) {
    Box(modifier) {
        CinemaPosterArtwork(
            title = film.title,
            year = film.year,
            dense = dense,
            showBrand = showBrand,
            showTitle = showTitle,
            modifier = Modifier.matchParentSize(),
        )
        if (!LocalInspectionMode.current && film.poster.isNotBlank()) {
            AsyncImage(
                model = film.poster,
                contentDescription = film.title,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun CinemaBackdropBox(
    film: CinemaFilm,
    modifier: Modifier = Modifier,
) {
    CinemaPosterBox(
        film = film,
        modifier = modifier,
        dense = true,
        showBrand = false,
        showTitle = false,
    )
}

@Composable
private fun cinemaHeroBackdropScale(): Float {
    if (LocalInspectionMode.current || !LocalMotionEnabled.current) return 1f
    val transition = rememberInfiniteTransition(label = "cinemaHeroKenBurns")
    val scale by transition.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cinemaHeroScale",
    )
    return scale
}

@Composable
fun CinemaFeaturedCard(
    film: CinemaFilm,
    favorite: Boolean,
    resolving: Boolean,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val backdropScale = cinemaHeroBackdropScale()
    Surface(
        onClick = onDetails,
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            CinemaBackdropBox(
                film,
                Modifier.matchParentSize().graphicsLayer {
                    scaleX = backdropScale
                    scaleY = backdropScale
                },
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.08f),
                                Color.Black.copy(alpha = 0.10f),
                                Color.Black.copy(alpha = 0.90f),
                            )
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.46f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            ) {
                Text(
                    "编辑推荐",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Surface(
                onClick = onFavorite,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.44f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (favorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (favorite) "移出片单" else "加入片单",
                        tint = if (favorite) scheme.primary else Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    film.title,
                    color = Color.White,
                    fontSize = 21.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(
                        film.year.takeIf { it.isNotBlank() },
                        if (film.isCmsSource) "在线接口" else "公版 / CC",
                        film.provider.takeIf { it.isNotBlank() },
                    ).filterNotNull().joinToString(" · "),
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (film.description.isNotBlank()) {
                    Text(
                        film.description,
                        color = Color.White.copy(alpha = 0.70f),
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Button(
                        onClick = onPlay,
                        enabled = !resolving,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = CinemaDeepInk,
                            disabledContainerColor = Color.White.copy(alpha = 0.72f),
                            disabledContentColor = CinemaDeepInk,
                        ),
                        modifier = Modifier.height(44.dp),
                    ) {
                        if (resolving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = CinemaDeepInk,
                            )
                        } else {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(3.dp))
                        Text(
                            if (resolving) "取片源…" else "立即播放",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    Surface(
                        onClick = onDetails,
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Box(Modifier.fillMaxHeight().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("详情", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
            if (resolving) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun CinemaFeaturedCarousel(
    films: List<CinemaFilm>,
    favoriteIds: Set<String>,
    resolvingId: String?,
    onPlay: (CinemaFilm) -> Unit,
    onFavorite: (CinemaFilm) -> Unit,
    onDetails: (CinemaFilm) -> Unit,
    modifier: Modifier = Modifier,
    autoAdvance: Boolean = true,
) {
    if (films.isEmpty()) return
    val pages = films.take(5)
    val scheme = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val inspection = LocalInspectionMode.current
    val motionEnabled = LocalMotionEnabled.current
    if (autoAdvance && motionEnabled && pages.size > 1 && !inspection) {
        LaunchedEffect(pagerState, pages.size) {
            while (true) {
                delay(5200)
                if (!pagerState.isScrollInProgress) {
                    pagerState.animateScrollToPage((pagerState.currentPage + 1) % pages.size)
                }
            }
        }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (inspection) {
            val film = pages[pagerState.currentPage.coerceIn(0, pages.lastIndex)]
            CinemaFeaturedCard(
                film = film,
                favorite = film.identifier in favoriteIds,
                resolving = resolvingId == film.identifier,
                onPlay = { onPlay(film) },
                onFavorite = { onFavorite(film) },
                onDetails = { onDetails(film) },
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                pageSpacing = 8.dp,
            ) { page ->
                val film = pages[page]
                CinemaFeaturedCard(
                    film = film,
                    favorite = film.identifier in favoriteIds,
                    resolving = resolvingId == film.identifier,
                    onPlay = { onPlay(film) },
                    onFavorite = { onFavorite(film) },
                    onDetails = { onDetails(film) },
                )
            }
        }
        if (pages.size > 1) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pages.forEachIndexed { index, _ ->
                    val selected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 18.dp else 6.dp,
                        label = "cinemaHeroDotWidth",
                    )
                    Box(
                        Modifier
                            .height(5.dp)
                            .width(dotWidth)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.78f))
                    )
                    if (index != pages.lastIndex) Spacer(Modifier.width(5.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "${pagerState.currentPage + 1}/${pages.size}",
                    color = scheme.onSurfaceVariant,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

data class CinemaApiSourceOption(val key: String, val label: String)

/**
 * 清风影厅「接口」频道的片源选择条：列出从 暖纸 提取的内置 CMS 模板，
 * 支持"全部接口"聚合或单接口浏览。只展示名称，不暴露查询参数或请求头。
 */
@Composable
fun CinemaApiSourceRail(
    sources: List<CinemaApiSourceOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.linearGradient(listOf(scheme.primary, scheme.secondary))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.SettingsEthernet,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "内置视频接口",
                            color = scheme.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(shape = RoundedCornerShape(50), color = scheme.primary.copy(alpha = 0.14f)) {
                            Text(
                                "${sources.size} 个",
                                color = scheme.primary,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        if (loading) "正在请求接口片源…" else "内置 CMS 模板 · 点选切换",
                        color = scheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = scheme.primary,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CinemaFilterChip(
                    label = "全部接口",
                    selected = selectedKey.isBlank(),
                    onClick = { onSelect("") },
                )
                sources.forEach { source ->
                    CinemaFilterChip(
                        label = source.label,
                        selected = selectedKey == source.key,
                        onClick = { onSelect(source.key) },
                    )
                }
            }
            Text(
                "第三方接口不托管 · 片源由提供方返回，请确认来源授权",
                color = scheme.onSurfaceVariant.copy(alpha = 0.82f),
                fontSize = 9.5.sp,
                lineHeight = 13.sp,
            )
        }
    }
}

private fun cinemaWatchRelativeTime(timestamp: Long, nowMs: Long): String {
    if (timestamp <= 0L) return "刚刚"
    val diff = (nowMs - timestamp).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${(diff / 60_000L).coerceAtLeast(1)} 分钟前"
        diff < 86_400_000L -> "${(diff / 3_600_000L).coerceAtLeast(1)} 小时前"
        diff < 7 * 86_400_000L -> "${(diff / 86_400_000L).coerceAtLeast(1)} 天前"
        else -> "较早前"
    }
}

@Composable
private fun CinemaWatchKindPill(label: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.12f),
        modifier = modifier,
    ) {
        Text(
            label,
            color = tint,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/**
 * 观看记录管理面板：单条移除、清空全部、点行直接续播。
 * 独立 Composable，便于在 ModalBottomSheet 与预览截图中复用。
 */
@Composable
internal fun CinemaWatchManagerContent(
    records: List<CinemaWatchProgress>,
    onOpen: (CinemaWatchProgress) -> Unit,
    onRemove: (CinemaWatchProgress) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 6.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(19.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("观看记录", color = scheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (records.isEmpty()) "还没有观看记录" else "${records.size} 部 · 按最近观看排序 · 仅保存在本机",
                    color = scheme.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = scheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Close, contentDescription = "关闭观看记录", tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (records.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = scheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(26.dp))
                    Text("还没有观看记录", color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("播放过的接口剧集、公版影片会出现在这里", color = scheme.onSurfaceVariant, fontSize = 10.5.sp)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                records.forEach { record ->
                    val isCms = record.sourceKind == "cms"
                    val accent = if (isCms) scheme.primary else Color(0xFF12897A)
                    val progressText = when {
                        record.isCompleted -> "已看完"
                        record.episodeCount > 1 -> "看到 ${record.displayEpisodeLabel} · ${record.progressPercent}%"
                        record.progressPercent > 0 -> "已看 ${record.progressPercent}%"
                        else -> "尚未开始"
                    }
                    Surface(
                        onClick = { onOpen(record) },
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.62f)),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            if (isCms) listOf(Color(0xFF1F4FA8), Color(0xFF0C1B38))
                                            else listOf(Color(0xFF12897A), Color(0xFF0A2330))
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (isCms) Icons.Default.SettingsEthernet else Icons.Default.Movie,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        record.title,
                                        color = scheme.onSurface,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    CinemaWatchKindPill(if (isCms) "接口剧集" else "公版影片", accent)
                                }
                                Text(
                                    "${if (isCms) record.lineName.ifBlank { "接口线路" } else "公版片源"} · $progressText",
                                    color = scheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (record.durationMs > 0L) {
                                    LinearProgressIndicator(
                                        progress = { record.progressFraction },
                                        modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(50)),
                                        color = Color(0xFF6EA8FF),
                                        trackColor = scheme.outlineVariant.copy(alpha = 0.45f),
                                        gapSize = (-1).dp,
                                        drawStopIndicator = {},
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRemove(record) },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "移除《${record.title}》的观看记录",
                                    tint = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                    Text("清空全部", color = scheme.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.primary,
                ) {
                    Text(
                        "完成",
                        color = scheme.onPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

/** 最近观看的直播频道卡：显示频道、分组与相对时间，点按直接回到直播。 */
@Composable
internal fun CinemaLiveHistoryCard(
    history: CinemaLiveHistory,
    nowMs: Long,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onOpen,
        modifier = modifier.width(176.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF101B33),
        border = BorderStroke(1.dp, Color(0xFF6EA8FF).copy(alpha = 0.24f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(112.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF162C50), Color(0xFF0B1222)))),
        ) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 11.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CinemaOnAirPulse(color = Color(0xFFFF8A80))
                    Spacer(Modifier.width(4.dp))
                    Text("直播", color = Color(0xFFFF8A80), fontSize = 8.5.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                }
                Spacer(Modifier.weight(1f))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        history.name,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOf(
                            history.group.takeIf { it.isNotBlank() },
                            cinemaWatchRelativeTime(history.watchedAt, nowMs),
                        ).filterNotNull().joinToString(" · "),
                        color = Color.White.copy(alpha = 0.60f),
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF9CC4FF), modifier = Modifier.size(13.dp))
                    Text("继续观看", color = Color(0xFF9CC4FF), fontSize = 9.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            // 44dp 透明热区叠在卡片右上角，视觉圆点仍为 24dp，避免小按钮误触/难点。
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(44.dp)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.TopEnd,
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "移除 ${history.name} 直播记录",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CinemaWatchBadge(watch: CinemaWatchProgress, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xE60B1426),
        border = BorderStroke(1.dp, Color(0xFF6EA8FF).copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        ) {
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = null,
                tint = Color(0xFF6EA8FF),
                modifier = Modifier.size(10.dp),
            )
            Text(
                watch.badgeLabel,
                color = Color.White,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                letterSpacing = 0.1.sp,
            )
        }
    }
}

@Composable
private fun CinemaWatchProgressLine(watch: CinemaWatchProgress, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { watch.progressFraction },
        modifier = modifier.fillMaxWidth().height(2.5.dp),
        color = Color(0xFF6EA8FF),
        trackColor = Color.White.copy(alpha = 0.22f),
        gapSize = (-1).dp,
        drawStopIndicator = {},
    )
}

@Composable
fun CinemaFilmCard(
    film: CinemaFilm,
    favorite: Boolean,
    resolving: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    watch: CinemaWatchProgress? = null,
    modifier: Modifier = Modifier,
    onPlay: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.qfClickable(onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
        ) {
            CinemaPosterBox(film, Modifier.matchParentSize())
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.56f))
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = Color.Black.copy(alpha = 0.50f),
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
            ) {
                Text(
                    if (film.isCmsSource) "接口" else "公版",
                    color = Color.White,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            Surface(
                onClick = onFavorite,
                shape = CircleShape,
                color = if (favorite) scheme.primary else Color.Black.copy(alpha = 0.44f),
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (favorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (favorite) "移出片单" else "加入片单",
                        tint = if (favorite) scheme.onPrimary else Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            if (onPlay != null) {
                Surface(
                    onClick = onPlay,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "播放 ${film.title}",
                            tint = CinemaDeepInk,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
            if (watch != null) {
                CinemaWatchProgressLine(
                    watch = watch,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                CinemaWatchBadge(
                    watch = watch,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 6.dp),
                )
            }
            if (resolving) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.44f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CinemaPlayLoader(Modifier.size(58.dp))
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            film.title,
            color = scheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            listOf(
                film.year.takeIf { it.isNotBlank() },
                film.provider.takeIf { it.isNotBlank() } ?: if (film.isCmsSource) "在线接口" else "公版 / CC",
            ).filterNotNull().joinToString(" · "),
            color = scheme.onSurfaceVariant,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CinemaVideoCard(
    film: CinemaFilm,
    favorite: Boolean,
    resolving: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    watch: CinemaWatchProgress? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.aspectRatio(16f / 9f),
    ) {
        Box(Modifier.fillMaxSize()) {
            CinemaPosterBox(film, Modifier.matchParentSize())
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.10f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.82f),
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color.Black.copy(alpha = 0.46f),
                ) {
                    Text(
                        if (film.isCmsSource) "接口" else "公版",
                        color = Color.White,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
                if (watch != null) {
                    CinemaWatchBadge(watch = watch)
                }
            }
            Surface(
                onClick = onFavorite,
                shape = CircleShape,
                color = if (favorite) scheme.primary else Color.Black.copy(alpha = 0.42f),
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (favorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (favorite) "移出片单" else "加入片单",
                        tint = if (favorite) scheme.onPrimary else Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Surface(
                onClick = onPlay,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.72f)),
                modifier = Modifier.align(Alignment.Center).size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "播放 ${film.title}",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 9.dp, end = 9.dp, bottom = 7.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    film.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(
                        film.year.takeIf { it.isNotBlank() },
                        film.provider.takeIf { it.isNotBlank() } ?: if (film.isCmsSource) "在线接口" else "公版 / CC",
                    ).filterNotNull().joinToString(" · "),
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (watch != null) {
                CinemaWatchProgressLine(
                    watch = watch,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            if (resolving) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.46f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun CinemaFilmRail(
    films: List<CinemaFilm>,
    favoriteIds: Set<String>,
    resolvingId: String?,
    onFilmClick: (CinemaFilm) -> Unit,
    onPlay: (CinemaFilm) -> Unit,
    onFavorite: (CinemaFilm) -> Unit,
    watchByFilm: Map<String, CinemaWatchProgress> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        films.forEach { film ->
            CinemaVideoCard(
                film = film,
                favorite = film.identifier in favoriteIds,
                resolving = resolvingId == film.identifier,
                onClick = { onFilmClick(film) },
                onPlay = { onPlay(film) },
                onFavorite = { onFavorite(film) },
                watch = watchForFilm(film, watchByFilm),
                modifier = Modifier.width(224.dp),
            )
        }
    }
}

@Composable
fun CinemaSectionHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        listOf(scheme.primary, scheme.primary.copy(alpha = 0.42f))
                    )
                )
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = scheme.onBackground,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                color = scheme.onSurfaceVariant,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary)
            }
        }
    }
}

@Composable
fun CinemaNoticeBar(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) scheme.errorContainer.copy(alpha = 0.72f) else scheme.primary.copy(alpha = 0.12f),
        border = BorderStroke(
            1.dp,
            if (isError) scheme.error.copy(alpha = 0.30f) else scheme.primary.copy(alpha = 0.22f),
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                if (isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (isError) scheme.error else scheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text,
                color = if (isError) scheme.onErrorContainer else scheme.onSurface,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun CinemaErrorCard(
    message: String,
    onRetry: () -> Unit,
    retrying: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = scheme.errorContainer.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.24f)),
    ) {
        Row(
            Modifier.padding(start = 13.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = scheme.error,
                modifier = Modifier.size(18.dp),
            )
            Text(
                message,
                color = scheme.onErrorContainer,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry, enabled = !retrying) {
                Text(if (retrying) "重试中" else "重试", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun CinemaLoadMoreButton(
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !loading,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentPadding = PaddingValues(vertical = 10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
        } else {
            Icon(Icons.Default.ExpandMore, null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(5.dp))
        Text(
            if (loading) "正在加载…" else "加载更多影片",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun CinemaSkeletonGrid(
    count: Int = 6,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shimmer = rememberShimmer(shimmerBounds = ShimmerBounds.Window)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat((count + 1) / 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        QfShimmerPlaceholder(
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            shape = RoundedCornerShape(12.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.68f),
                            shimmer = shimmer,
                        )
                        QfShimmerPlaceholder(
                            modifier = Modifier.fillMaxWidth(0.78f).height(10.dp),
                            shape = RoundedCornerShape(50),
                            color = scheme.surfaceVariant.copy(alpha = 0.54f),
                            shimmer = shimmer,
                        )
                        QfShimmerPlaceholder(
                            modifier = Modifier.fillMaxWidth(0.44f).height(8.dp),
                            shape = RoundedCornerShape(50),
                            color = scheme.surfaceVariant.copy(alpha = 0.40f),
                            shimmer = shimmer,
                        )
                    }
                }
            }
        }
        Text(
            "正在加载片库…",
            color = scheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 影视统一加载标识：设备端播放自绘 Lottie（外扩光环 + 呼吸播放键），
 * 预览/关闭动效时用同构静态 Canvas，保证截图可复现且不依赖后台解析线程。
 */
@Composable
internal fun CinemaPlayLoader(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val still = LocalInspectionMode.current || !LocalMotionEnabled.current
    if (!still) {
        val context = LocalContext.current
        val composition by rememberLottieComposition(
            remember(context) { LottieCompositionSpec.RawRes(R.raw.cinema_play_pulse) }
        )
        if (composition != null) {
            LottieAnimation(
                composition = composition,
                iterations = LottieConstants.IterateForever,
                modifier = modifier,
            )
            return
        }
    }
    Canvas(modifier) {
        val s = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = scheme.primary.copy(alpha = 0.55f),
            radius = s * 0.44f,
            center = center,
            style = Stroke(width = (s * 0.045f).coerceAtLeast(2f)),
        )
        drawCircle(
            color = scheme.primary.copy(alpha = 0.22f),
            radius = s * 0.33f,
            center = center,
            style = Stroke(width = (s * 0.03f).coerceAtLeast(1.5f)),
        )
        drawCircle(
            color = Color(0xFF0B182E).copy(alpha = 0.92f),
            radius = s * 0.255f,
            center = center,
        )
        val triangle = Path().apply {
            moveTo(center.x - s * 0.065f, center.y - s * 0.105f)
            lineTo(center.x + s * 0.125f, center.y)
            lineTo(center.x - s * 0.065f, center.y + s * 0.105f)
            close()
        }
        drawPath(triangle, Color.White)
    }
}

@Composable
private fun CinemaEqualizerBars(color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.height(14.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(4) { index -> CinemaEqualizerBar(color, index) }
    }
}

@Composable
private fun CinemaEqualizerBar(color: Color, index: Int) {
    val still = LocalInspectionMode.current || !LocalMotionEnabled.current
    val staticScale = listOf(0.55f, 0.96f, 0.72f, 0.42f)[index % 4]
    val scale = if (still) {
        staticScale
    } else {
        val transition = rememberInfiniteTransition(label = "cinemaEq$index")
        val value by transition.animateFloat(
            initialValue = listOf(0.30f, 0.82f, 0.46f, 0.25f)[index % 4],
            targetValue = listOf(0.96f, 0.36f, 1f, 0.72f)[index % 4],
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 460 + index * 90),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cinemaEqBar$index",
        )
        value
    }
    Box(
        Modifier
            .width(3.dp)
            .height(14.dp)
            .graphicsLayer {
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .clip(RoundedCornerShape(50))
            .background(color)
    )
}

/** 详情页播放按钮外圈能量光环：设备端循环外扩淡出，预览态保留双层静态光环。 */
@Composable
private fun CinemaPlayHalo(modifier: Modifier = Modifier, color: Color = Color.White) {
    val still = LocalInspectionMode.current || !LocalMotionEnabled.current
    val progress = if (still) {
        0.35f
    } else {
        val transition = rememberInfiniteTransition(label = "cinemaPlayHalo")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900),
                repeatMode = RepeatMode.Restart,
            ),
            label = "cinemaPlayHaloProgress",
        )
        value
    }
    Canvas(modifier) {
        val s = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        if (still) {
            drawCircle(
                color = color.copy(alpha = 0.36f),
                radius = s * 0.32f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                color = color.copy(alpha = 0.16f),
                radius = s * 0.41f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        } else {
            drawCircle(
                color = color.copy(alpha = 0.46f * (1f - progress)),
                radius = s * (0.31f + 0.14f * progress),
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            drawCircle(
                color = color.copy(alpha = 0.26f),
                radius = s * 0.32f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

@Composable
fun CinemaHeroSkeleton(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shimmer = rememberShimmer(shimmerBounds = ShimmerBounds.Window)
    val motionEnabled = LocalMotionEnabled.current
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        scheme.surfaceVariant.copy(alpha = 0.78f),
                        scheme.surfaceVariant.copy(alpha = 0.46f),
                        scheme.surfaceVariant.copy(alpha = 0.70f),
                    )
                )
            )
            .then(if (motionEnabled) Modifier.shimmer(shimmer) else Modifier)
    ) {
        CinemaPlayLoader(
            Modifier
                .align(Alignment.Center)
                .size(66.dp)
        )
        Column(
            Modifier.align(Alignment.BottomStart).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.width(150.dp).height(19.dp).clip(RoundedCornerShape(6.dp)).background(scheme.background.copy(alpha = 0.42f)))
            Box(Modifier.width(104.dp).height(11.dp).clip(RoundedCornerShape(50)).background(scheme.background.copy(alpha = 0.34f)))
            Box(Modifier.width(96.dp).height(32.dp).clip(RoundedCornerShape(50)).background(scheme.primary.copy(alpha = 0.45f)))
        }
    }
}

@Composable
internal fun CinemaOnAirPulse(color: Color = Color.White) {
    val pulse = if (LocalInspectionMode.current || !LocalMotionEnabled.current) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "cinemaOnAirPulse")
        val value by transition.animateFloat(
            initialValue = 0.62f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cinemaOnAirAlpha",
        )
        value
    }
    Box(Modifier.size(13.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(11.dp)
                .graphicsLayer {
                    alpha = 0.30f * pulse
                    scaleX = pulse
                    scaleY = pulse
                }
                .clip(CircleShape)
                .background(color)
        )
        Box(
            Modifier
                .size(6.dp)
                .graphicsLayer { alpha = pulse }
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun CinemaLiveConsole(
    playlistCount: Int,
    channelCount: Int,
    importBusy: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onImportUrl: () -> Unit,
    onPaste: () -> Unit,
    onPickFile: () -> Unit,
    epgUrl: String,
    onEpgUrlChange: (String) -> Unit,
    epgLoading: Boolean,
    epgError: String?,
    epgChannelCount: Int,
    epgProgramCount: Int,
    onLoadEpg: () -> Unit,
    onClearEpg: () -> Unit,
    healthScanning: Boolean,
    healthProgress: Int,
    healthTotal: Int,
    scanTargetCount: Int,
    healthyCount: Int,
    recordedHealthCount: Int,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(scheme.primary, scheme.secondary)))
                    .padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.LiveTv,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CinemaOnAirPulse()
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "直播中心",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Text(
                            "$playlistCount 个片单 · $channelCount 个频道 · 只保存在本机",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.16f),
                    ) {
                        Text(
                            "M3U / 直链",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CinemaConsoleAction(
                        label = "链接导入",
                        icon = Icons.Default.Link,
                        primary = true,
                        enabled = !importBusy,
                        onClick = onImportUrl,
                        modifier = Modifier.weight(1f),
                    )
                    CinemaConsoleAction(
                        label = "粘贴链接",
                        icon = Icons.Default.ContentPaste,
                        primary = false,
                        enabled = !importBusy,
                        onClick = onPaste,
                        modifier = Modifier.weight(1f),
                    )
                    CinemaConsoleAction(
                        label = "本地文件",
                        icon = Icons.Default.FolderOpen,
                        primary = false,
                        enabled = !importBusy,
                        onClick = onPickFile,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (importBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                }
                Surface(
                    onClick = onToggleExpanded,
                    shape = RoundedCornerShape(13.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            "节目单与巡检",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (epgChannelCount > 0) "EPG $epgChannelCount 频道 · 可用 $healthyCount" else "EPG 未加载 · 可用 $healthyCount",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "收起直播工具" else "展开直播工具",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "EPG 节目单",
                                color = scheme.onSurface,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (epgChannelCount > 0) "已载入 $epgChannelCount 个频道 · $epgProgramCount 档节目"
                                else "XMLTV · 可选",
                                color = if (epgChannelCount > 0) scheme.primary else scheme.onSurfaceVariant,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                            )
                        }
                        Text(
                            "导入你有权访问的 XMLTV 地址；频道优先按 tvg-id 匹配，没有 tvg-id 时按频道名称匹配。",
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                        MochiTextField(
                            value = epgUrl,
                            onValueChange = onEpgUrlChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "https://example.com/epg.xml",
                            singleLine = true,
                            trailing = {
                                if (epgUrl.isNotBlank()) {
                                    IconButton(onClick = {
                                        onEpgUrlChange("")
                                        onClearEpg()
                                    }) {
                                        Icon(Icons.Default.Close, "清空 EPG 地址")
                                    }
                                }
                            },
                            clearButton = false,
                            shape = RoundedCornerShape(14.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onLoadEpg,
                                enabled = !epgLoading,
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                if (epgLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = scheme.onPrimary,
                                    )
                                } else {
                                    Icon(Icons.Default.Schedule, null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(if (epgLoading) "加载中…" else "加载节目单", fontSize = 12.sp)
                            }
                            if (epgChannelCount > 0 || epgError != null) {
                                OutlinedButton(
                                    onClick = onClearEpg,
                                    enabled = !epgLoading,
                                    shape = RoundedCornerShape(13.dp),
                                    modifier = Modifier.height(44.dp),
                                ) { Text("清除", fontSize = 12.sp) }
                            }
                        }
                        epgError?.let {
                            Text(it, color = scheme.error, fontSize = 11.sp)
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "频道巡检",
                                color = scheme.onSurface,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "已记录 $recordedHealthCount 条 · 可用 $healthyCount",
                                color = if (healthyCount > 0) scheme.primary else scheme.onSurfaceVariant,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                            )
                        }
                        Text(
                            "对当前筛选结果最多巡检 60 个频道，4 路并发，只探测响应头/首段字节，不启动播放。",
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                        Button(
                            onClick = onScan,
                            enabled = !healthScanning && scanTargetCount > 0,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        ) {
                            if (healthScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = scheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Default.NetworkCheck, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (healthScanning) "巡检中 $healthProgress/$healthTotal"
                                else "巡检当前 $scanTargetCount 个频道",
                                fontSize = 12.sp,
                            )
                        }
                        if (healthScanning) {
                            LinearProgressIndicator(
                                progress = { if (healthTotal > 0) healthProgress.toFloat() / healthTotal else 0f },
                                modifier = Modifier.fillMaxWidth(),
                                color = scheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaConsoleAction(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(13.dp),
        color = if (primary) Color.White else Color.White.copy(alpha = 0.16f),
        border = if (primary) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (primary) scheme.primary else Color.White,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                color = if (primary) scheme.primary else Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun CinemaPlaylistStrip(
    playlists: List<IptvPlaylist>,
    onDelete: (IptvPlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "我的片单",
                color = scheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${playlists.size}/5 · 点 × 可删除",
                color = scheme.onSurfaceVariant.copy(alpha = 0.82f),
                fontSize = 9.5.sp,
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            playlists.forEach { playlist ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Row(
                        Modifier.height(50.dp).padding(start = 11.dp, end = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.widthIn(max = 132.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                playlist.name,
                                color = scheme.onSurface,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${playlist.channels.size} 个频道" + if (playlist.sourceUrl.isNotBlank()) " · URL" else " · 本地",
                                color = scheme.onSurfaceVariant,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                            )
                        }
                        IconButton(
                            onClick = { onDelete(playlist) },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "删除片单 ${playlist.name}",
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CinemaCollectionTabs(
    selected: String,
    filmCount: Int,
    channelCount: Int,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(scheme.surfaceVariant.copy(alpha = 0.58f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("films" to "影片 $filmCount", "channels" to "频道 $channelCount").forEach { (key, label) ->
            val active = selected == key
            Surface(
                onClick = { onSelect(key) },
                shape = RoundedCornerShape(50),
                color = if (active) scheme.primary else Color.Transparent,
                modifier = Modifier.weight(1f).height(44.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        label,
                        color = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun formatCinemaEpgClock(ms: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

@Composable
fun CinemaChannelCard(
    channel: IptvChannel,
    index: Int,
    favorite: Boolean,
    probing: Boolean,
    health: IptvHealth?,
    nowProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    nowMs: Long,
    onProbe: () -> Unit,
    onFavorite: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 11.dp, end = 7.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "%02d".format(index + 1),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(scheme.primary.copy(alpha = 0.32f), scheme.secondary.copy(alpha = 0.18f))
                            )
                        )
                        .border(1.dp, scheme.primary.copy(alpha = 0.24f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        channel.name.trim().take(1).ifBlank { "TV" },
                        color = scheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                    )
                    if (!inspection && channel.logo.isNotBlank()) {
                        AsyncImage(
                            model = channel.logo,
                            contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        channel.name,
                        color = scheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        channel.group.ifBlank { "未分组" } +
                            if (channel.backupUrls.isNotEmpty()) " · ${channel.backupUrls.size + 1} 线路" else "",
                        color = scheme.onSurfaceVariant,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                CinemaHealthChip(
                    health = health,
                    probing = probing,
                    onProbe = onProbe,
                )
                if (nowProgram != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatCinemaEpgClock(nowProgram.startMs) + "–" + formatCinemaEpgClock(nowProgram.endMs),
                            color = scheme.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(5.dp))
                        CinemaEqualizerBars(color = scheme.primary)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            nowProgram.title,
                            color = scheme.onSurface,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val progress = if (nowProgram.endMs > nowProgram.startMs) {
                        ((nowMs - nowProgram.startMs).toFloat() / (nowProgram.endMs - nowProgram.startMs).toFloat())
                            .coerceIn(0f, 1f)
                    } else 0f
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(scheme.outlineVariant.copy(alpha = 0.55f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(scheme.primary)
                        )
                    }
                    if (nextProgram != null) {
                        Text(
                            "下一档 ${formatCinemaEpgClock(nextProgram.startMs)} ${nextProgram.title}",
                            color = scheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            "节目单已加载",
                            color = scheme.onSurfaceVariant.copy(alpha = 0.82f),
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                } else {
                    Text(
                        "暂无节目单 · 可在上方加载 EPG",
                        color = scheme.onSurfaceVariant.copy(alpha = 0.86f),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onFavorite, modifier = Modifier.size(44.dp)) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (favorite) "取消收藏频道" else "收藏频道",
                        tint = if (favorite) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Surface(
                    onClick = onOpen,
                    shape = CircleShape,
                    color = scheme.primary,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "播放 ${channel.name}",
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaHealthChip(
    health: IptvHealth?,
    probing: Boolean,
    onProbe: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dotColor = when {
        probing -> scheme.primary
        health == null -> scheme.outline
        health.ok -> CinemaOnline
        else -> scheme.error
    }
    val label = when {
        probing -> "正在检测线路…"
        health == null -> "未检测 · 点按测速"
        health.ok -> "线路可用 · ${health.latencyMs} ms"
        else -> "线路不可用 · 点按重测"
    }
    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(50))
            .background(scheme.surfaceVariant.copy(alpha = 0.48f))
            .qfClickable(onProbe)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (probing) {
            CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp, color = dotColor)
        } else {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        }
        Text(
            label,
            color = if (health?.ok == false && !probing) scheme.error else scheme.onSurfaceVariant,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private fun cmsEpisodeLabel(episode: CinemaCmsEpisode, position: Int, episodeCount: Int): String {
    val title = episode.title.trim()
    if (episodeCount <= 1) return "正片"
    if (title.isNotBlank() && title != "正片" && title.length <= 6) return title
    val number = episode.index.takeIf { it > 0 } ?: (position + 1)
    return "第${number}集"
}

@Composable
private fun CinemaCmsPicker(
    lines: List<CinemaCmsLine>,
    activeLineIndex: Int,
    activeEpisodeIndex: Int,
    episodesExpanded: Boolean,
    onSelectLine: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onExpandEpisodes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val activeLine = lines.getOrNull(activeLineIndex) ?: return
    val episodes = activeLine.episodes
    var descending by rememberSaveable(activeLineIndex) { mutableStateOf(false) }
    val orderedIndices = remember(episodes.size, descending) {
        if (descending) episodes.indices.reversed().toList() else episodes.indices.toList()
    }
    val visibleIndices = if (episodesExpanded) orderedIndices else orderedIndices.take(15)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "选集与线路",
                color = scheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (episodes.size > 1) {
                Surface(
                    onClick = { descending = !descending },
                    shape = RoundedCornerShape(50),
                    color = scheme.surfaceVariant.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Default.SwapVert, null, tint = scheme.primary, modifier = Modifier.size(12.dp))
                        Text(if (descending) "倒序" else "正序", color = scheme.primary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(
                if (episodes.size > 1) "共 ${episodes.size} 集" else "正片",
                color = scheme.onSurfaceVariant,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            lines.forEachIndexed { index, line ->
                val active = index == activeLineIndex
                val isDirect = line.episodes.firstOrNull()?.url?.let { isDirectCinemaStreamUrl(it) } == true
                Surface(
                    onClick = { onSelectLine(index) },
                    shape = RoundedCornerShape(50),
                    color = if (active) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, if (active) scheme.primary else scheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (active) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Text(
                            line.name.ifBlank { "线路 ${index + 1}" },
                            color = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 112.dp),
                        )
                        Text(
                            if (isDirect) "直链" else "需解析",
                            color = if (active) scheme.onPrimary.copy(alpha = 0.82f) else scheme.onSurfaceVariant.copy(alpha = 0.78f),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            visibleIndices.chunked(5).forEach { rowIndices ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowIndices.forEach { episodeIndex ->
                        val episode = episodes[episodeIndex]
                        val active = episodeIndex == activeEpisodeIndex
                        Surface(
                            onClick = { onSelectEpisode(episodeIndex) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) scheme.primary.copy(alpha = 0.15f) else scheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, if (active) scheme.primary else scheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    cmsEpisodeLabel(episode, episodeIndex, episodes.size),
                                    color = if (active) scheme.primary else scheme.onSurfaceVariant,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    repeat(5 - rowIndices.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (episodes.size > 15 && !episodesExpanded) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        onClick = onExpandEpisodes,
                        shape = RoundedCornerShape(50),
                        color = scheme.surfaceVariant.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.ExpandMore, null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                            Text("展开全部 ${episodes.size} 集", color = scheme.primary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CinemaFilmDetailContent(
    film: CinemaFilm,
    favorite: Boolean,
    resolving: Boolean,
    onPlay: (CinemaCmsEpisode?) -> Unit,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    relatedFilms: List<CinemaFilm> = emptyList(),
    relatedFavoriteIds: Set<String> = emptySet(),
    resolvingRelatedId: String? = null,
    onRelatedClick: (CinemaFilm) -> Unit = {},
    onRelatedPlay: (CinemaFilm) -> Unit = {},
    onRelatedFavorite: (CinemaFilm) -> Unit = {},
    watch: CinemaWatchProgress? = null,
    relatedWatchByFilm: Map<String, CinemaWatchProgress> = emptyMap(),
    detailLoading: Boolean = false,
    detailNote: String = "",
) {
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val displayLines = film.cmsDisplayLines
    val watchTarget = remember(film.id, watch?.updatedAt, watch?.episodeUrl) {
        resolveWatchTarget(film, watch)
    }
    var selectedLineIndex by rememberSaveable(film.id) { mutableIntStateOf(watchTarget?.lineIndex ?: 0) }
    var selectedEpisodeIndex by rememberSaveable(film.id) { mutableIntStateOf(watchTarget?.episodeIndex ?: 0) }
    var episodesExpanded by rememberSaveable(film.id) { mutableStateOf(false) }
    val activeLineIndex = if (displayLines.isEmpty()) 0 else selectedLineIndex.coerceIn(0, displayLines.lastIndex)
    val activeLine = displayLines.getOrNull(activeLineIndex)
    val activeEpisodes = activeLine?.episodes.orEmpty()
    val activeEpisodeIndex = if (activeEpisodes.isEmpty()) 0 else selectedEpisodeIndex.coerceIn(0, activeEpisodes.lastIndex)
    val selectedEpisode = activeEpisodes.getOrNull(activeEpisodeIndex)
    val selectedEpisodeLabel = selectedEpisode?.let { cmsEpisodeLabel(it, activeEpisodeIndex, activeEpisodes.size) }
    val showEpisodePicker = displayLines.isNotEmpty() && (displayLines.size > 1 || activeEpisodes.size > 1)
    val stageTag = if (film.isCmsSource) {
        if (film.cmsEpisodeCount > 1) "剧集 · 接口片源" else "正片 · 接口片源"
    } else {
        "正片 · 公版片源"
    }
    val selectedWatch = watch?.takeIf { saved ->
        if (film.isCmsSource) {
            selectedEpisode?.url == saved.episodeUrl && !saved.isCompleted && saved.positionMs > 0L
        } else {
            saved.sourceKind == film.sourceKind && !saved.isCompleted && saved.positionMs > 0L
        }
    }
    val playButtonLabel = when {
        resolving -> "取片源…"
        selectedWatch != null -> {
            val episodePart = selectedEpisodeLabel?.takeIf { it != "正片" }?.let { " $it" }.orEmpty()
            val percentPart = selectedWatch.progressPercent
                .takeIf { selectedWatch.durationMs > 0L }
                ?.let { " · ${it}%" }
                .orEmpty()
            "继续播放$episodePart$percentPart"
        }
        film.isCmsSource && activeEpisodes.size > 1 && selectedEpisodeLabel != null -> "播放 $selectedEpisodeLabel"
        else -> "立即播放"
    }
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            CinemaBackdropBox(film, Modifier.matchParentSize())
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.16f),
                                Color.Black.copy(alpha = 0.06f),
                                Color.Black.copy(alpha = 0.68f),
                            )
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.46f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
            ) {
                Text(
                    if (film.isCmsSource) {
                        val shortProvider = film.provider.substringBefore(" / ").substringBefore(" · ").trim().ifBlank { "视频接口" }
                        "$shortProvider · CMS"
                    } else {
                        "公版 / CC 授权"
                    },
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 220.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Box(
                modifier = Modifier.align(Alignment.Center).size(86.dp),
                contentAlignment = Alignment.Center,
            ) {
                CinemaPlayHalo(Modifier.matchParentSize(), color = Color.White)
                Surface(
                    onClick = { onPlay(selectedEpisode) },
                    enabled = !resolving,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.78f)),
                    modifier = Modifier.size(54.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (resolving) {
                            CinemaPlayLoader(Modifier.size(40.dp))
                        } else {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "播放 ${film.title}${selectedEpisodeLabel?.let { " $it" }.orEmpty()}",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                }
            }
            Text(
                stageTag,
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 10.dp),
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 13.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    film.title,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(
                        film.year.takeIf { it.isNotBlank() },
                        film.provider.takeIf { it.isNotBlank() },
                        if (film.isCmsSource) "在线接口" else "公版 / CC",
                    ).filterNotNull().joinToString(" · ").ifBlank { if (film.isCmsSource) "接口片源" else "公版片源" },
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val metaRows = buildList {
                if (film.score.isNotBlank()) add("评分" to film.score)
                if (film.category.isNotBlank()) add("类型" to film.category)
                if (film.area.isNotBlank()) add("地区" to film.area)
                if (film.director.isNotBlank()) add("导演" to film.director)
                if (film.actor.isNotBlank()) add("主演" to film.actor)
                val updateText = listOf(film.remarks, film.updatedAt).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                if (updateText.isNotBlank()) add("更新" to updateText)
            }
            if (detailLoading || detailNote.isNotBlank() || metaRows.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.surfaceVariant.copy(alpha = 0.34f),
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (detailLoading) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.8.dp, color = scheme.primary)
                                Text("正在从片源补全线路与影片信息…", color = scheme.onSurfaceVariant, fontSize = 11.sp)
                            }
                        }
                        metaRows.forEach { (label, value) ->
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    label,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    modifier = Modifier.width(34.dp),
                                )
                                if (label == "评分") {
                                    Icon(Icons.Default.Star, null, tint = Color(0xFFFFB300), modifier = Modifier.size(12.dp).padding(top = 1.dp))
                                }
                                Text(
                                    value,
                                    color = scheme.onSurface,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = if (label == "评分") FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (detailNote.isNotBlank()) {
                            Text(detailNote, color = scheme.primary, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val detailTags = if (film.isCmsSource) {
                    listOfNotNull(
                        (if (film.cmsEpisodeCount > 1) "剧集" else "正片") to Icons.Default.PlayArrow,
                        "CMS 接口" to Icons.Default.SettingsEthernet,
                        ("${film.cmsLineCount.coerceAtLeast(1)} 条线路" to Icons.Default.Info)
                            .takeIf { film.cmsLineCount > 1 },
                        ("${film.cmsEpisodeCount} 集" to Icons.AutoMirrored.Filled.PlaylistPlay)
                            .takeIf { film.cmsEpisodeCount > 1 },
                    )
                } else {
                    listOf(
                        "正片" to Icons.Default.PlayArrow,
                        "公版片源" to Icons.Default.CheckCircle,
                        "CC 授权" to Icons.Default.Info,
                        "在线播放" to Icons.Default.LiveTv,
                    )
                }
                detailTags.forEach { (tag, icon) ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = scheme.surfaceVariant.copy(alpha = 0.56f),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                tag,
                                color = scheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onPlay(selectedEpisode) },
                    enabled = !resolving,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    if (resolving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = scheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        playButtonLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = onFavorite,
                    shape = CircleShape,
                    color = if (favorite) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceVariant.copy(alpha = 0.56f),
                    border = BorderStroke(
                        1.dp,
                        if (favorite) scheme.primary.copy(alpha = 0.62f) else scheme.outlineVariant,
                    ),
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (favorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (favorite) "移出片单" else "加入片单",
                            tint = if (favorite) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (showEpisodePicker) {
                CinemaCmsPicker(
                    lines = displayLines,
                    activeLineIndex = activeLineIndex,
                    activeEpisodeIndex = activeEpisodeIndex,
                    episodesExpanded = episodesExpanded,
                    onSelectLine = { index ->
                        selectedLineIndex = index
                        selectedEpisodeIndex = 0
                        episodesExpanded = false
                    },
                    onSelectEpisode = { index -> selectedEpisodeIndex = index },
                    onExpandEpisodes = { episodesExpanded = true },
                )
            }
            if (film.isCmsSource && activeLine != null) {
                val selectedUrl = selectedEpisode?.url.orEmpty()
                val viaLabel = if (selectedUrl.isNotBlank() && isDirectCinemaStreamUrl(selectedUrl)) "直链" else "需解析"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceVariant.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "当前线路：${activeLine.name.ifBlank { "线路 ${activeLineIndex + 1}" }} · $viaLabel",
                                color = scheme.onSurface,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "线路 ${activeLineIndex + 1}/${displayLines.size} · ${if (viaLabel == "直链") "可直接播放" else "播放前会自动解析播放页并校验地址"}",
                                color = scheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            onClick = {
                                if (selectedUrl.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(selectedUrl))
                                    Toast.makeText(context, "已复制播放地址", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = selectedUrl.isNotBlank(),
                            shape = RoundedCornerShape(50),
                            color = scheme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.4f)),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.ContentCopy, null, tint = scheme.primary, modifier = Modifier.size(12.dp))
                                Text("复制地址", color = scheme.primary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            if (film.description.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "剧情简介",
                        color = scheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        film.description,
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
            if (relatedFilms.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (film.isCmsSource) "更多同类推荐" else "更多公版推荐",
                            color = scheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "同年代优先 · ${relatedFilms.size} 部",
                            color = scheme.onSurfaceVariant,
                            fontSize = 10.5.sp,
                        )
                    }
                    CinemaFilmRail(
                        films = relatedFilms,
                        favoriteIds = relatedFavoriteIds,
                        resolvingId = resolvingRelatedId,
                        onFilmClick = onRelatedClick,
                        onPlay = onRelatedPlay,
                        onFavorite = onRelatedFavorite,
                        watchByFilm = relatedWatchByFilm,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            if (film.isCmsSource) "来源说明" else "许可与来源",
                            color = scheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        if (film.isCmsSource) {
                            "来源：${film.provider.ifBlank { "内置视频接口" }}。片源由第三方 CMS 接口提供，本应用不托管视频内容；播放前请确认你有权访问该来源。"
                        } else {
                            "来源：${film.provider.ifBlank { "Internet Archive" }}。片库仅收录带公版 / CC 标注的条目，播放前请以来源页许可条款为准。"
                        },
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                    )
                    if (film.licenseUrl.isNotBlank()) {
                        Text(
                            "查看许可来源 ↗",
                            color = scheme.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .qfClickable { runCatching { uriHandler.openUri(film.licenseUrl) } }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                        )
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("返回片库", fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
        }
    }
}
