package com.toolbox.allinone.media

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.feel.BurstStar
import com.toolbox.allinone.feel.FeelPlayButton
import com.toolbox.allinone.feel.feelPress
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.QfSlider
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem

/**
 * 暖纸音乐统一视觉组件（v39）：
 * - 缺省封面艺术：无网络/无内嵌封面时也画出克制的编辑风唱片封面，而不是灰紫占位块；
 * - 柔光晕图标：沿用天气页已验收的“无边框主题色光晕 + 单色线性/实心图标”语言，用于我的/空态/统计；
 * - 迷你播放器、歌曲行、播放页封面舞台/玻璃控制岛/操作坞；
 * - 我的页头部/统计/分组列表与歌单卡片、空态，供真实页面与预览稿共用，保证截图与实装一致。
 */

private val voyageCoverPalettes = listOf(
    listOf(Color(0xFF7E3324), Color(0xFFC86C48), Color(0xFFF3D7B6)),
    listOf(Color(0xFF2F463F), Color(0xFF628A78), Color(0xFFEADFC8)),
    listOf(Color(0xFF3E3452), Color(0xFF88719C), Color(0xFFF0DCC8)),
    listOf(Color(0xFF34425C), Color(0xFF728CB0), Color(0xFFF1E1C9)),
    listOf(Color(0xFF654521), Color(0xFFBB8743), Color(0xFFF4E1BD)),
    listOf(Color(0xFF503A35), Color(0xFF9C7266), Color(0xFFEBDCCB)),
)

private fun coverPalette(seed: String): List<Color> {
    val hash = seed.hashCode()
    return voyageCoverPalettes[(hash and 0x7fffffff) % voyageCoverPalettes.size]
}

// ───────────────────────── 主题自适应令牌（v40 信息排版统一） ─────────────────────────
// 暖纸主题使用 暖纸纸面配色；原生/液态玻璃/iOS 继承各自 Material 配色与透明卡片约定，
// 只共享同一套信息排版，不把米纸/陶土红硬编码进其他主题。
@Composable
internal fun musicUiInk(dark: Boolean): Color =
    if (MusicThemeState.isVoyage()) MusicVoyage.ink(dark) else MaterialTheme.colorScheme.onSurface

@Composable
internal fun musicUiMuted(dark: Boolean): Color =
    if (MusicThemeState.isVoyage()) MusicVoyage.muted(dark) else MaterialTheme.colorScheme.onSurfaceVariant

@Composable
internal fun musicUiAccent(dark: Boolean): Color =
    if (MusicThemeState.isVoyage()) MusicVoyage.accent(dark) else MaterialTheme.colorScheme.primary

@Composable
internal fun musicUiOnAccent(): Color =
    if (MusicThemeState.isVoyage()) MusicVoyage.Cream else MaterialTheme.colorScheme.onPrimary

@Composable
internal fun musicUiCard(dark: Boolean, alpha: Float): Color =
    if (MusicThemeState.isVoyage()) MusicVoyage.card(dark).copy(alpha = alpha) else Color.Transparent

@Composable
internal fun musicUiLine(dark: Boolean): Color =
    if (MusicThemeState.isVoyage()) MusicVoyage.line(dark) else MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)

@Composable
internal fun musicUiDisplayFamily(): FontFamily =
    if (MusicThemeState.isVoyage()) MusicVoyage.DisplayFamily else FontFamily.Default


/** 缺省封面艺术：暖调渐变 + 日轮/年轮/折线，左上角衬线首字；同一种子稳定复用。 */
@Composable
fun MusicVoyageCoverArt(
    seed: String,
    title: String = "",
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
) {
    val palette = remember(seed) { coverPalette(seed) }
    val variant = remember(seed) { (seed.hashCode() ushr 3) and 3 }
    val initial = remember(title) { title.trim().take(1) }
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(palette[0], palette[1])))
    ) {
        val span = maxWidth.value
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dark = palette[0]
            val light = palette[2]
            // 日轮/月轮
            drawCircle(
                color = light.copy(alpha = 0.72f),
                radius = w * 0.30f,
                center = Offset(w * (0.72f + variant * 0.04f), h * 0.28f),
            )
            drawCircle(
                color = light.copy(alpha = 0.22f),
                radius = w * 0.44f,
                center = Offset(w * (0.72f + variant * 0.04f), h * 0.28f),
                style = Stroke(w * 0.012f),
            )
            // 年轮弧线：右下角同心弧
            val c = Offset(w * 0.18f, h * 1.04f)
            listOf(0.62f, 0.82f, 1.04f, 1.26f).forEach { f ->
                drawCircle(
                    color = dark.copy(alpha = 0.26f),
                    radius = w * f,
                    center = c,
                    style = Stroke(w * 0.014f),
                )
            }
            // 斜向纸带
            val band = Path().apply {
                moveTo(-w * 0.1f, h * 0.78f)
                lineTo(w * 1.1f, h * 0.42f + variant * h * 0.04f)
                lineTo(w * 1.1f, h * 0.48f + variant * h * 0.04f)
                lineTo(-w * 0.1f, h * 0.86f)
                close()
            }
            drawPath(band, color = light.copy(alpha = 0.16f))
            // 细格纸线
            listOf(0.30f, 0.62f).forEach { y ->
                drawLine(
                    color = light.copy(alpha = 0.14f),
                    start = Offset(0f, h * y),
                    end = Offset(w, h * y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
        if (initial.isNotBlank()) {
            Text(
                text = initial,
                color = Color(0xFFFFF4E2).copy(alpha = 0.94f),
                fontFamily = MusicVoyage.DisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (span * 0.34f).coerceIn(11f, 46f).sp,
                lineHeight = (span * 0.38f).coerceIn(12f, 50f).sp,
                modifier = Modifier.align(Alignment.TopStart).padding((span * 0.09f).coerceIn(4f, 14f).dp),
            )
        }
        // 底部小编号，给封面一点唱片内页感
        Text(
            text = "暖纸 · ${(seed.hashCode() and 0xff).toString(16).uppercase(Locale.ROOT).padStart(2, '0')}",
            color = Color(0xFFFFF4E2).copy(alpha = 0.62f),
            fontSize = (span * 0.055f).coerceIn(5.5f, 8.5f).sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomStart).padding((span * 0.09f).coerceIn(4f, 12f).dp),
        )
    }
}

/** 无边框柔光晕图标：与天气页 AccentHaloBadge 同一套语言，音乐页用于我的/空态/统计。 */
@Composable
fun MusicVoyageHaloIcon(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = size * 0.50f,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(
                Brush.radialGradient(
                    listOf(tint.copy(alpha = 0.24f), tint.copy(alpha = 0.09f), Color.Transparent)
                ),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** 编辑感分区标题：小号大写引题 + 衬线标题 + 说明 + 可选右侧动作。 */
@Composable
fun MusicVoyageSectionHeader(
    kicker: String,
    title: String,
    subtitle: String = "",
    trailing: String = "",
    onTrailing: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                kicker,
                color = musicUiAccent(dark),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                title,
                color = musicUiInk(dark),
                fontFamily = musicUiDisplayFamily(),
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Bold,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = musicUiMuted(dark), fontSize = 10.sp)
            }
        }
        if (trailing.isNotBlank()) {
            val clickModifier = if (onTrailing != null) {
                Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onTrailing() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            } else Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            Text(
                trailing,
                color = musicUiAccent(dark),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                modifier = clickModifier,
            )
        }
    }
}

// ───────────────────────── 歌曲行 ─────────────────────────

internal fun voyageDurationLabel(ms: Long): String {
    if (ms <= 0L) return ""
    val sec = ms / 1000
    return String.format(Locale.getDefault(), "%d:%02d", sec / 60, sec % 60)
}

@Composable
fun MusicVoyageTrackRow(
    song: OnlineSong,
    rank: Int? = null,
    sub: String? = null,
    onClick: () -> Unit,
    onDownload: () -> Unit = {},
    onFavorite: () -> Unit = {},
) {
    val context = LocalContext.current
    val dark = LocalThemeDark.current
    var favorite by remember(song.id) { mutableStateOf(MusicFavorites.isFavorite(context, song.id)) }
    var menuExpanded by remember(song.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = MusicVoyage.card(dark).copy(alpha = if (dark) 0.90f else 0.80f),
        border = BorderStroke(1.dp, MusicVoyage.line(dark)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (rank != null) {
                Text(
                    rank.toString().padStart(2, '0'),
                    modifier = Modifier.width(28.dp),
                    color = MusicVoyage.accent(dark),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    fontFamily = MusicVoyage.DisplayFamily,
                )
            }
            SongCoverImage(coverUrl = song.coverUrl, size = 46.dp, title = song.title, artist = song.artist)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        song.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        fontFamily = MusicVoyage.DisplayFamily,
                        color = MusicVoyage.ink(dark),
                    )
                    if (song.qualityTag.isNotBlank()) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            song.qualityTag,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MusicVoyage.accent(dark),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MusicVoyage.accent(dark).copy(alpha = 0.12f))
                                .padding(horizontal = 5.dp, vertical = 1.5.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        sub ?: listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "未知歌手" },
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 10.sp,
                        color = MusicVoyage.muted(dark),
                    )
                    if (song.durationMs > 0L) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            voyageDurationLabel(song.durationMs),
                            fontSize = 9.sp,
                            color = MusicVoyage.muted(dark).copy(alpha = 0.8f),
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.MoreVert,
                        "更多",
                        tint = MusicVoyage.muted(dark).copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                MusicDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    QfDropdownMenuItem(
                        text = { Text(if (favorite) "取消收藏" else "收藏") },
                        leadingIcon = { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null) },
                        onClick = { menuExpanded = false; favorite = MusicFavorites.toggle(context, song); onFavorite() },
                    )
                    QfDropdownMenuItem(
                        text = { Text("下载") },
                        leadingIcon = { Icon(Icons.Default.Download, null) },
                        onClick = { menuExpanded = false; onDownload() },
                    )
                }
            }
        }
    }
}

// ───────────────────────── 迷你播放条 ─────────────────────────

data class MusicVoyageMiniModel(
    val title: String,
    val artist: String = "",
    val album: String = "",
    val quality: String = "",
    val coverUrl: String = "",
    val isPlaying: Boolean = true,
    val progress: Float = 0f,
)

/** 暖纸纸面迷你播放条：点击卡面进播放器，右侧保留播放/切歌/关闭。 */
@Composable
fun MusicVoyageMiniPlayer(
    model: MusicVoyageMiniModel,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    onCollapse: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    val shape = RoundedCornerShape(20.dp)
    val ink = MusicVoyage.ink(dark)
    val muted = MusicVoyage.muted(dark)
    val accent = MusicVoyage.accent(dark)
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)
    val animatedProgress by animateFloatAsState(
        targetValue = model.progress.coerceIn(0f, 1f),
        animationSpec = if (motionEnabled) {
            tween((560 / motionScale).toInt().coerceAtLeast(180), easing = LinearEasing)
        } else {
            snap()
        },
        label = "voyageMiniProgress",
    )
    val openSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .shadow(
                elevation = 3.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.10f),
            )
            .clip(shape)
            .musicGlassSurface(shape)
            .background(MusicVoyage.panelBrush(dark), shape)
            .border(1.dp, MusicVoyage.line(dark), shape)
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 交互修复：只有封面/标题信息区响应“打开播放器”，控制按钮各自独立，避免整条卡面 clickable 抢事件。
                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = openSource,
                            indication = null,
                            onClickLabel = "打开播放器",
                            onClick = onOpen,
                        )
                        .semantics { contentDescription = "打开播放器：${model.title.ifBlank { "正在播放" }}" },
                ) {
                    SongCoverImage(
                        coverUrl = model.coverUrl,
                        size = 42.dp,
                        title = model.title,
                        artist = model.artist,
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = openSource,
                            indication = null,
                            onClickLabel = "打开播放器",
                            onClick = onOpen,
                        ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MiniEqualizerBars(
                            playing = model.isPlaying,
                            color = accent,
                            modifier = Modifier.width(12.dp).height(10.dp),
                            periodMillis = 1050,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (model.isPlaying) "NOW PLAYING" else "PAUSED",
                            color = if (model.isPlaying) accent else muted,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        )
                    }
                    AnimatedContent(
                        targetState = model.title.ifBlank { "正在播放" },
                        transitionSpec = {
                            if (!motionEnabled) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                fadeIn(tween((170 * motionScale).toInt().coerceAtLeast(80))) togetherWith
                                    fadeOut(tween((110 * motionScale).toInt().coerceAtLeast(60)))
                            }
                        },
                        label = "voyageMiniTitle",
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                    ) { title ->
                        Text(
                            title,
                            color = ink,
                            fontFamily = MusicVoyage.DisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        listOf(model.artist.ifBlank { "未知歌手" }, model.album.takeIf { it.isNotBlank() }, model.quality.takeIf { it.isNotBlank() })
                            .filterNotNull().joinToString(" · "),
                        color = muted,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(3.dp))
                val toggleSource = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .clickable(interactionSource = toggleSource, indication = null, onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = model.isPlaying,
                        transitionSpec = {
                            if (!motionEnabled) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                (fadeIn(tween(140)) + scaleIn(initialScale = 0.82f, animationSpec = tween(160))) togetherWith
                                    (fadeOut(tween(90)) + scaleOut(targetScale = 0.82f, animationSpec = tween(90)))
                            }
                        },
                        label = "voyageMiniPlayPause",
                    ) { playing ->
                        Icon(
                            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            if (playing) "暂停" else "播放",
                            tint = MusicVoyage.Cream,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.FastForward, "下一首", tint = ink.copy(alpha = 0.86f), modifier = Modifier.size(18.dp))
                }
                onCollapse?.let { collapse ->
                    IconButton(onClick = collapse, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.PictureInPictureAlt, "收回悬浮球", tint = accent.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, "关闭播放条", tint = muted.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                }
            }
            Canvas(Modifier.fillMaxWidth().height(2.5.dp).padding(horizontal = 12.dp)) {
                val r = size.height / 2f
                drawRoundRect(color = MusicVoyage.Cream.copy(alpha = 0.10f), cornerRadius = CornerRadius(r, r))
                val p = animatedProgress.coerceIn(0f, 1f)
                if (p > 0f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(MusicVoyage.amberOrClay(dark), accent)),
                        size = Size(size.width * p, size.height),
                        cornerRadius = CornerRadius(r, r),
                    )
                    if (p in 0.01f..0.995f) {
                        drawCircle(
                            color = accent.copy(alpha = 0.9f),
                            radius = size.height * 0.9f,
                            center = Offset(size.width * p, size.height / 2f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
        }
    }
}

private fun MusicVoyage.amberOrClay(dark: Boolean): Color =
    if (dark) MusicVoyage.Amber else Color(0xFFD58A5C)

// ───────────────────────── 播放页封面舞台 ─────────────────────────

/** 黑胶盘：唱片纹路 + 弧面反光 + 封面主色纸标，旋转角由播放页外部驱动。 */
@Composable
fun MusicVoyageVinylDisc(
    discSize: Dp,
    rotationZ: Float,
    coverColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(discSize)
            .graphicsLayer { this.rotationZ = rotationZ }
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFF3C3C42), Color(0xFF17171A), Color(0xFF08080A))))
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = size.minDimension / 2f
            listOf(0.94f, 0.86f, 0.78f, 0.70f, 0.62f, 0.54f, 0.46f).forEach { ratio ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = r * ratio,
                    center = c,
                    style = Stroke(1.dp.toPx()),
                )
            }
            drawArc(
                color = Color.White.copy(alpha = 0.09f),
                startAngle = 215f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.84f, c.y - r * 0.84f),
                size = Size(r * 1.68f, r * 1.68f),
                style = Stroke(7.dp.toPx()),
            )
            drawArc(
                color = Color.White.copy(alpha = 0.06f),
                startAngle = 220f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.72f, c.y - r * 0.72f),
                size = Size(r * 1.44f, r * 1.44f),
                style = Stroke(3.dp.toPx()),
            )
            drawCircle(brush = Brush.linearGradient(listOf(coverColors.first, coverColors.second)), radius = r * 0.31f, center = c)
            drawCircle(color = Color.White.copy(alpha = 0.50f), radius = r * 0.31f, center = c, style = Stroke(2.dp.toPx()))
            drawCircle(color = Color(0xFF0B0B0D), radius = r * 0.035f, center = c)
        }
    }
}

/** 封套外壳：渐变底 + 陶土主色投影 + 高光边；内容与手势 Modifier 由播放页传入。 */
@Composable
fun MusicVoyageAlbumSleeve(
    coverSize: Dp,
    sleeveScale: Float,
    coverColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(coverSize)
            .graphicsLayer { scaleX = sleeveScale; scaleY = sleeveScale }
            .shadow(
                elevation = 26.dp,
                shape = RoundedCornerShape(34.dp),
                clip = false,
                ambientColor = coverColors.first.copy(alpha = 0.45f),
                spotColor = coverColors.first.copy(alpha = 0.55f),
            )
            .clip(RoundedCornerShape(34.dp))
            .background(Brush.linearGradient(listOf(coverColors.second, coverColors.first, coverColors.second)))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(34.dp)),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

// ───────────────────────── 播放页控制岛与操作坞 ─────────────────────────

internal fun voyageClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60)
}

/**
 * 暖纸 播放控制岛（玻璃纸面）：
 * 进度 + 时间 + 心率式播放模式/上一首/主播放/下一首/收藏。
 * modeIndex：0 顺序、1 单曲、2 随机（与播放页 PlayMode 序号一致）。
 */
@Composable
fun MusicVoyageControlDeck(
    progress: () -> Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    modeIndex: Int,
    favorite: Boolean,
    onProgressChange: (Float) -> Unit,
    onModeClick: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    val ink = MusicVoyage.Cream
    val muted = MusicVoyage.CreamMuted
    val accent = MusicVoyage.ClayLight
    val onAccent = Color(0xFF21100B)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(MusicVoyage.Cream.copy(alpha = 0.11f), MusicVoyage.Cream.copy(alpha = 0.045f))
                )
            )
            .border(1.dp, MusicVoyage.Cream.copy(alpha = 0.14f), shape)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SIDE A · 正在旋转",
                    color = MusicVoyage.Cream.copy(alpha = 0.48f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${voyageClock(positionMs)} / ${voyageClock(durationMs)}",
                    color = MusicVoyage.Cream.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.height(4.dp))
            QfSlider(
                value = progress().coerceIn(0f, 1f),
                onValueChange = onProgressChange,
                modifier = Modifier.fillMaxWidth().height(30.dp),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = MusicVoyage.Cream.copy(alpha = 0.16f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
                useCallerColors = true,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val modeSource = remember { MutableInteractionSource() }
                val prevSource = remember { MutableInteractionSource() }
                val nextSource = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onModeClick,
                    interactionSource = modeSource,
                    modifier = Modifier.size(44.dp).feelPress(modeSource),
                ) {
                    val icon = when (modeIndex) {
                        1 -> Icons.Default.RepeatOne
                        2 -> Icons.Default.Shuffle
                        else -> Icons.Default.Repeat
                    }
                    val tint = if (modeIndex == 0) muted.copy(alpha = 0.80f) else accent
                    Icon(icon, "播放模式", tint = tint, modifier = Modifier.size(21.dp))
                }
                IconButton(
                    onClick = onPrevious,
                    interactionSource = prevSource,
                    modifier = Modifier.size(50.dp).feelPress(prevSource),
                ) {
                    Icon(Icons.Default.SkipPrevious, "上一首", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier.shadow(
                        elevation = 20.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = accent.copy(alpha = 0.50f),
                        spotColor = accent.copy(alpha = 0.60f),
                    )
                ) {
                    FeelPlayButton(
                        isPlaying = isPlaying,
                        onClick = onTogglePlay,
                        size = 66.dp,
                        background = accent,
                        tint = onAccent,
                        iconSize = 34.dp,
                    )
                }
                IconButton(
                    onClick = onNext,
                    interactionSource = nextSource,
                    modifier = Modifier.size(50.dp).feelPress(nextSource),
                ) {
                    Icon(Icons.Default.SkipNext, "下一首", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(34.dp))
                }
                BurstStar(
                    selected = favorite,
                    onToggle = onToggleFavorite,
                    tint = accent,
                    iconSize = 23.dp,
                    boxSize = 42.dp,
                    iconSelected = Icons.Default.Favorite,
                    iconUnselected = Icons.Default.FavoriteBorder,
                    idleTint = muted.copy(alpha = 0.84f),
                )
            }
        }
    }
}

data class MusicVoyageAction(
    val key: String,
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val onClick: () -> Unit = {},
)

/** 播放页底部四宫格操作坞：歌词 / 定时 / 队列 / 更多。 */
@Composable
fun MusicVoyageActionDock(
    actions: List<MusicVoyageAction>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MusicVoyage.Cream.copy(alpha = 0.06f))
            .border(1.dp, MusicVoyage.Cream.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            val shape = RoundedCornerShape(24.dp)
            val tint = if (action.active) MusicVoyage.ClayLight else MusicVoyage.Cream.copy(alpha = 0.86f)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(
                        if (action.active) MusicVoyage.ClayLight.copy(alpha = 0.16f)
                        else androidx.compose.ui.graphics.Color.Transparent
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = action.onClick,
                    )
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(action.icon, action.label, tint = tint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.height(3.dp))
                Text(action.label, color = tint, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

// ───────────────────────── 我的页 / 歌单 / 空态 ─────────────────────────

@Composable
fun MusicVoyageProfileHeader(
    nickname: String,
    signature: String,
    userId: String,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    val voyage = MusicThemeState.isVoyage()
    val accent = musicUiAccent(dark)
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .background(musicUiCard(dark, if (dark) 0.92f else 0.84f))
            .border(1.dp, musicUiLine(dark), shape)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width * 0.94f, size.height * 0.10f)
            listOf(0.52f, 0.78f, 1.04f).forEach { f ->
                drawCircle(
                    color = accent.copy(alpha = 0.10f),
                    radius = size.height * f,
                    center = c,
                    style = Stroke(1.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            val avatarBrush = if (voyage) {
                Brush.linearGradient(listOf(MusicVoyage.ClayDeep, MusicVoyage.Clay, Color(0xFFD98B62)))
            } else {
                Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                )
            }
            Box(
                Modifier
                    .size(62.dp)
                    .shadow(8.dp, CircleShape, ambientColor = accent.copy(alpha = 0.35f))
                    .clip(CircleShape)
                    .background(avatarBrush)
                    .border(1.dp, musicUiOnAccent().copy(alpha = 0.32f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    nickname.trim().take(1).ifBlank { "乐" },
                    color = musicUiOnAccent(),
                    fontFamily = musicUiDisplayFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "MUSIC ACCOUNT",
                    color = musicUiAccent(dark),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    nickname,
                    color = musicUiInk(dark),
                    fontFamily = musicUiDisplayFamily(),
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    signature,
                    color = musicUiMuted(dark),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "本机 ID · $userId",
                    color = musicUiMuted(dark).copy(alpha = 0.72f),
                    fontSize = 8.5.sp,
                    letterSpacing = 0.8.sp,
                )
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                onClick = onEdit,
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(1.dp, musicUiLine(dark)),
            ) {
                Text(
                    "编辑",
                    color = musicUiInk(dark),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

data class MusicVoyageStat(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun MusicVoyageStatStrip(
    stats: List<MusicVoyageStat>,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        stats.forEach { stat ->
            val shape = RoundedCornerShape(18.dp)
            val base = Modifier
                .weight(1f)
                .clip(shape)
                .background(musicUiCard(dark, if (dark) 0.88f else 0.76f))
                .border(1.dp, musicUiLine(dark), shape)
            val clickable = if (stat.onClick != null) {
                base.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = stat.onClick,
                )
            } else base
            Column(clickable.padding(horizontal = 11.dp, vertical = 10.dp)) {
                MusicVoyageHaloIcon(stat.icon, musicUiAccent(dark), size = 28.dp, iconSize = 15.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    stat.value,
                    color = musicUiInk(dark),
                    fontFamily = musicUiDisplayFamily(),
                    fontSize = 19.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stat.label, color = musicUiMuted(dark), fontSize = 9.5.sp)
            }
        }
    }
}

data class MusicVoyageEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun MusicVoyageEntryGroup(
    kicker: String,
    title: String,
    entries: List<MusicVoyageEntry>,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    Column(modifier.fillMaxWidth()) {
        MusicVoyageSectionHeader(kicker = kicker, title = title)
        val shape = RoundedCornerShape(22.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(shape)
                .background(musicUiCard(dark, if (dark) 0.88f else 0.76f))
                .border(1.dp, musicUiLine(dark), shape)
        ) {
            entries.forEachIndexed { index, entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = entry.onClick,
                        )
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MusicVoyageHaloIcon(entry.icon, accent, size = 34.dp, iconSize = 18.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            entry.title,
                            color = musicUiInk(dark),
                            fontFamily = musicUiDisplayFamily(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            entry.subtitle,
                            color = musicUiMuted(dark),
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        null,
                        tint = musicUiMuted(dark).copy(alpha = 0.62f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (index != entries.lastIndex) {
                    Box(
                        Modifier
                            .padding(start = 56.dp, end = 12.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(musicUiLine(dark).copy(alpha = 0.72f))
                    )
                }
            }
        }
    }
}

@Composable
fun MusicVoyagePlaylistCard(
    name: String,
    songCount: Int,
    index: Int,
    onClick: () -> Unit,
    onRename: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = "",
    coverUri: String = "",
) {
    val dark = LocalThemeDark.current
    val voyage = MusicThemeState.isVoyage()
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = musicUiCard(dark, if (dark) 0.90f else 0.80f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (voyage) {
                if (coverUri.isNotBlank()) {
                    SongCoverImage(
                        uri = Uri.parse(coverUri),
                        size = 56.dp,
                        title = name,
                        corner = 14.dp,
                    )
                } else {
                    MusicVoyageCoverArt(
                        seed = "playlist:$name",
                        title = name,
                        modifier = Modifier.size(56.dp),
                        corner = 14.dp,
                    )
                }
            } else {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.QueueMusic,
                        null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "PLAYLIST · ${(index + 1).toString().padStart(2, '0')}",
                    color = musicUiAccent(dark),
                    fontSize = 7.8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    name,
                    color = musicUiInk(dark),
                    fontFamily = musicUiDisplayFamily(),
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (description.isNotBlank()) "$songCount 首 · ${description.trim()}"
                    else "$songCount 首 · 本地唱片册",
                    color = musicUiMuted(dark),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRename, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.Edit, "重命名", tint = musicUiMuted(dark), modifier = Modifier.size(17.dp))
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = musicUiMuted(dark).copy(alpha = 0.66f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun MusicVoyageEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val dark = LocalThemeDark.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            MusicVoyageHaloIcon(icon, musicUiAccent(dark), size = 92.dp, iconSize = 36.dp)
            Box(
                Modifier
                    .size(54.dp)
                    .border(1.dp, musicUiAccent(dark).copy(alpha = 0.14f), CircleShape)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            color = musicUiInk(dark),
            fontFamily = musicUiDisplayFamily(),
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            subtitle,
            color = musicUiMuted(dark),
            fontSize = 11.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

/** 暖纸 主按钮：陶土红实心胶囊。 */
@Composable
fun MusicVoyagePrimaryButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onAccent = musicUiOnAccent()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (MusicThemeState.isVoyage()) MusicVoyage.Clay else MaterialTheme.colorScheme.primary,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = onAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, color = onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}