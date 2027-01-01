package com.toolbox.allinone.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import com.toolbox.allinone.core.androidUiProfile
import com.toolbox.allinone.core.storage.safeBoolean
import com.toolbox.allinone.core.storage.safeFloat
import com.toolbox.allinone.core.storage.safeString
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PREFS = "toolbox_prefs"

// 全局 Material 3 Expressive 动效方案：与 theme-yunx 保持一致；关闭应用动效时退回标准弹簧。
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val QfExpressiveMotionScheme = MotionScheme.expressive()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val QfStandardMotionScheme = MotionScheme.standard()

object ThemeKeys {
    const val MODE = "dark_mode"
    const val COLOR_SOURCE = "theme_color_source"
    const val ACCENT = "theme_accent"
    const val CUSTOM_HEX = "theme_custom_hex"
    const val DYNAMIC_COLOR = "dynamic_color"
    const val AMOLED = "theme_amoled"
    const val SHAPE = "theme_shape"
    const val STYLE = "theme_style"
    const val NAV_STYLE = "nav_style"
    const val NAV_ITEMS = "bottom_nav_items"
    const val GLASS_STRENGTH = "theme_glass_strength"
    const val GLASS_SCHEME = "theme_glass_scheme"
    const val MOTION_SCALE = "theme_motion_scale"
    const val MOTION_ENABLED = "theme_motion_enabled"
    const val BACKGROUND_STYLE = "theme_background_style"
    const val BACKGROUND_URI = "theme_background_uri"
    const val BACKGROUND_ALPHA = "theme_background_alpha"
    const val FONT_SCALE = "theme_font_scale"
    const val FONT_FAMILY = "theme_font_family"
    const val HIGH_CONTRAST = "theme_high_contrast"
}

enum class ThemeColorSource { DYNAMIC, PRESET, CUSTOM }
enum class ThemeShape { STANDARD, ROUNDED, SQUARE }
enum class ThemeStyle { NATIVE, GOOGLE, GLASS, IOS, VOYAGE }
enum class NavigationStyle { NATIVE, GLASS, CAPSULE }

val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.NATIVE }
val LocalThemeDark = staticCompositionLocalOf { false }
/** 用户全局字体偏好；功能自有主题复用它，但字体族默认按功能自身风格取。 */
val LocalThemeFontFamilyChoice = staticCompositionLocalOf { "default" }
val LocalMotionScale = staticCompositionLocalOf { 1f }
val LocalMotionEnabled = staticCompositionLocalOf { true }
val LocalHapticEnabled = staticCompositionLocalOf { true }
/** Shared theme tokens keep every backdrop and glass component in sync with Theme Studio. */
val LocalThemeBackgroundUri = staticCompositionLocalOf { "" }
val LocalThemeBackgroundAlpha = staticCompositionLocalOf { 0.55f }
val LocalGlassStrength = staticCompositionLocalOf { 1f }
val LocalGlassScheme = staticCompositionLocalOf { QfGlassScheme.FROSTED }

@Composable
fun isLiquidGlassTheme(): Boolean = LocalThemeStyle.current == ThemeStyle.GLASS

enum class ThemePaletteGroup(val label: String) {
    STANDARD("标准配色"),
    SOFT("柔和取色"),
}

data class ThemePreset(
    val id: String,
    val name: String,
    val color: Color,
    val group: ThemePaletteGroup = ThemePaletteGroup.STANDARD,
)

/** 15 套命名标准色 + 3 套低饱和柔和取色；旧版 id 保留，历史偏好可直接命中。 */
val ThemePresets = listOf(
    ThemePreset("cyan", "清风青", Color(0xFF00A6B7)),
    ThemePreset("blue", "天空蓝", Color(0xFF2868D8)),
    ThemePreset("indigo", "靛青", Color(0xFF3F51B5)),
    ThemePreset("green", "薄荷绿", Color(0xFF238A63)),
    ThemePreset("leaf", "浅叶绿", Color(0xFF5E9E3F)),
    ThemePreset("teal", "青碧", Color(0xFF00897B)),
    ThemePreset("purple", "星紫", Color(0xFF7651C9)),
    ThemePreset("pink", "樱粉", Color(0xFFB64D85)),
    ThemePreset("rose", "珊瑚橙", Color(0xFFD9705B)),
    ThemePreset("orange", "暖阳橙", Color(0xFFBF5B13)),
    ThemePreset("amber", "琥珀黄", Color(0xFFD99A00)),
    ThemePreset("red", "朱砂红", Color(0xFFC13D4A)),
    ThemePreset("slate", "极夜灰", Color(0xFF53616E)),
    ThemePreset("graphite", "石墨灰", Color(0xFF3B4046)),
    ThemePreset("black", "墨黑", Color(0xFF101114)),
    ThemePreset("mist_blue", "雾海蓝", Color(0xFF5E8299), ThemePaletteGroup.SOFT),
    ThemePreset("warm_gray", "暖岩灰", Color(0xFF8A7F75), ThemePaletteGroup.SOFT),
    ThemePreset("lavender_gray", "烟紫灰", Color(0xFF7C7398), ThemePaletteGroup.SOFT),
)

fun themePresetsFor(group: ThemePaletteGroup): List<ThemePreset> = ThemePresets.filter { it.group == group }

fun colorToHex(color: Color): String {
    fun channel(v: Float) = (v.coerceIn(0f, 1f) * 255f).roundToInt()
    return "#%02X%02X%02X".format(channel(color.red), channel(color.green), channel(color.blue))
}

fun parseHexColor(value: String): Color? {
    val clean = value.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    return runCatching {
        val parsed = clean.toLong(16)
        if (clean.length == 6) {
            Color((parsed shr 16 and 0xFF).toInt(), (parsed shr 8 and 0xFF).toInt(), (parsed and 0xFF).toInt())
        } else {
            Color(
                (parsed shr 16 and 0xFF).toInt(),
                (parsed shr 8 and 0xFF).toInt(),
                (parsed and 0xFF).toInt(),
                ((parsed shr 24 and 0xFF).toInt())
            )
        }
    }.getOrNull()
}

/** 公开的混色工具：让页面能在不复制色板逻辑的前提下做品牌渐变。 */
fun qfMix(a: Color, b: Color, amount: Float): Color = blend(a, b, amount)

private fun blend(a: Color, b: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = 1f
    )
}

private fun buildLightScheme(seed: Color, amoled: Boolean, glass: Boolean) = lightColorScheme(
    primary = seed,
    onPrimary = Color.White,
    primaryContainer = blend(seed, Color.White, 0.80f),
    onPrimaryContainer = blend(seed, Color.Black, 0.66f),
    secondary = blend(seed, Color(0xFF6750A4), 0.42f),
    onSecondary = Color.White,
    secondaryContainer = blend(seed, Color.White, 0.83f),
    onSecondaryContainer = blend(seed, Color.Black, 0.72f),
    tertiary = blend(seed, Color(0xFF006C4C), 0.45f),
    onTertiary = Color.White,
    tertiaryContainer = blend(seed, Color.White, 0.80f),
    onTertiaryContainer = blend(seed, Color.Black, 0.72f),
    background = if (amoled) Color.Black else if (glass) Color(0xFFEFF3F8).copy(alpha = 0.94f) else Color(0xFFF3F5F9),
    onBackground = Color(0xFF11151A),
    surface = if (amoled) Color.Black else Color.White,
    onSurface = Color(0xFF11151A),
    surfaceVariant = if (glass) Color(0xFFE9EEF5) else Color(0xFFE8EDF3),
    onSurfaceVariant = Color(0xFF4B5560),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = if (glass) Color(0xFF929DA8) else Color(0xFF8B96A1),
    outlineVariant = if (glass) Color(0xFFB8C1CA) else Color(0xFFD5DCE4),
    surfaceTint = seed,
    surfaceBright = if (amoled) Color(0xFF1A1A1A) else Color.White,
    surfaceDim = Color(0xFFE1E5EB),
    surfaceContainerLowest = if (amoled) Color.Black else Color.White,
    surfaceContainerLow = if (amoled) Color.Black else Color(0xFFF8FAFC),
    surfaceContainer = if (amoled) Color.Black else Color(0xFFF4F6F9),
    surfaceContainerHigh = if (amoled) Color(0xFF121212) else Color(0xFFEEF1F5),
    surfaceContainerHighest = if (amoled) Color(0xFF1C1C1C) else Color(0xFFE7EBF0),
    inverseSurface = Color(0xFF20242A),
    inverseOnSurface = Color(0xFFF3F5F8),
    inversePrimary = blend(seed, Color.White, 0.35f),
    scrim = Color.Black
)

private fun buildDarkScheme(seed: Color, amoled: Boolean, glass: Boolean) = darkColorScheme(
    primary = blend(seed, Color.White, 0.28f),
    onPrimary = blend(seed, Color.Black, 0.76f),
    primaryContainer = blend(seed, Color.Black, 0.40f),
    onPrimaryContainer = Color(0xFFF7FBFF),
    secondary = blend(seed, Color.White, 0.36f),
    onSecondary = blend(seed, Color.Black, 0.78f),
    secondaryContainer = blend(seed, Color.Black, 0.42f),
    onSecondaryContainer = Color(0xFFF2F7FF),
    tertiary = blend(blend(seed, Color(0xFF6EE7B7), 0.35f), Color.White, 0.15f),
    onTertiary = Color(0xFF062E24),
    tertiaryContainer = blend(seed, Color.Black, 0.36f),
    onTertiaryContainer = Color(0xFFF0FFF8),
    background = if (amoled) Color.Black else if (glass) Color(0xFF090D12) else Color(0xFF0B0E12),
    onBackground = Color(0xFFF4F7FA),
    surface = if (amoled) Color.Black else if (glass) Color(0xFF20262E) else Color(0xFF15191E),
    onSurface = Color(0xFFF4F7FA),
    surfaceVariant = if (glass) Color(0xFF2C333C) else Color(0xFF222932),
    onSurfaceVariant = Color(0xFFAEB8C3),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = if (glass) Color(0xFF8A96A1) else Color(0xFF7C8894),
    outlineVariant = if (glass) Color(0xFF46505A) else Color(0xFF333C46),
    surfaceTint = blend(seed, Color.White, 0.28f),
    surfaceBright = if (glass) Color(0xFF313A44) else Color(0xFF2A3139),
    surfaceDim = if (amoled) Color.Black else Color(0xFF080B0E),
    surfaceContainerLowest = if (amoled) Color.Black else if (glass) Color(0xFF12171D) else Color(0xFF06080B),
    surfaceContainerLow = if (amoled) Color.Black else if (glass) Color(0xFF151A21) else Color(0xFF0E1216),
    surfaceContainer = if (amoled) Color(0xFF0A0A0A) else if (glass) Color(0xFF1A2027) else Color(0xFF111519),
    surfaceContainerHigh = if (amoled) Color(0xFF141414) else if (glass) Color(0xFF232A32) else Color(0xFF1A1F25),
    surfaceContainerHighest = if (amoled) Color(0xFF1C1C1C) else if (glass) Color(0xFF2C343D) else Color(0xFF222830),
    inverseSurface = Color(0xFFE8ECF0),
    inverseOnSurface = Color(0xFF1B2026),
    inversePrimary = blend(seed, Color.White, 0.28f),
    scrim = Color.Black
)

// iOS 主题色板与角色映射集中在 QfIos26.kt：语义系统色 + 分组列表角色；
// tint 跟随用户强调色（自动校正明度保证可读），不再固定系统蓝。
private fun buildIosLightScheme(seed: Color): ColorScheme = qfIosColorScheme(false, seed)

private fun buildIosDarkScheme(seed: Color): ColorScheme = qfIosColorScheme(true, seed)

// Google / Material 3 基线配色：26 个 color roles 的 tonal 关系，而不是只换一个主色。
private fun buildGoogleLightScheme() = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    inversePrimary = Color(0xFFD0BCFF),
    secondary = Color(0xFF625B71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    background = Color(0xFFFFFBFE),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFBFE),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    surfaceTint = Color(0xFF6750A4),
    surfaceDim = Color(0xFFDED8E1),
    surfaceBright = Color(0xFFFFFBFE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2FA),
    surfaceContainer = Color(0xFFF3EDF7),
    surfaceContainerHigh = Color(0xFFECE6F0),
    surfaceContainerHighest = Color(0xFFE6E0E9),
    inverseSurface = Color(0xFF313033),
    inverseOnSurface = Color(0xFFF4EFF4),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    scrim = Color.Black
)

private fun buildGoogleDarkScheme(amoled: Boolean) = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    inversePrimary = Color(0xFF6750A4),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = if (amoled) Color.Black else Color(0xFF1C1B1F),
    onBackground = Color(0xFFE6E1E5),
    surface = if (amoled) Color.Black else Color(0xFF1C1B1F),
    onSurface = Color(0xFFE6E1E5),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    surfaceTint = Color(0xFFD0BCFF),
    surfaceDim = Color(0xFF141218),
    surfaceBright = Color(0xFF3B383E),
    surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF0F0D13),
    surfaceContainerLow = if (amoled) Color(0xFF0F0D13) else Color(0xFF1D1B20),
    surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF2B2930),
    surfaceContainerHighest = Color(0xFF36343B),
    inverseSurface = Color(0xFFE6E1E5),
    inverseOnSurface = Color(0xFF313033),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
    scrim = Color.Black
)

/** 动态色 + AMOLED 时只压暗背景层，保留 surfaceContainer 的层级，避免整页变成纯黑。 */
private fun googleAmoled(scheme: ColorScheme, amoled: Boolean): ColorScheme =
    if (!amoled) scheme else scheme.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0F0D13)
    )

private fun resolveSeed(prefs: android.content.SharedPreferences): Color {
    val source = prefs.safeString(ThemeKeys.COLOR_SOURCE, "dynamic") ?: "dynamic"
    return when (source) {
        "custom" -> parseHexColor(prefs.safeString(ThemeKeys.CUSTOM_HEX, "#00A6B7") ?: "#00A6B7")
            ?: ThemePresets.first().color
        "preset" -> {
            val id = prefs.safeString(ThemeKeys.ACCENT, "cyan") ?: "cyan"
            ThemePresets.firstOrNull { it.id == id }?.color ?: ThemePresets.first().color
        }
        else -> ThemePresets.first().color
    }
}

fun themePrefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

private suspend fun loadWallpaperBitmap(context: Context, uriString: String, maxDimension: Int = 1600): android.graphics.Bitmap? =
    withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext null
        runCatching {
            val uri = android.net.Uri.parse(uriString)
            val resolver = context.contentResolver
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
                sample *= 2
            }
            val options = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = sample.coerceAtLeast(1)
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream, null, options)
            }
        }.getOrNull()
    }


@Composable
private fun WallpaperBackdrop(dark: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    // ThemeStudio 保存 SharedPreferences 后由 ToolboxTheme 更新 CompositionLocal；
    // 不使用无 key 的 remember，否则壁纸/透明度在当前进程中会一直停留在旧值。
    val uriString = LocalThemeBackgroundUri.current
    val alpha = LocalThemeBackgroundAlpha.current
    var bitmap by remember(uriString) { mutableStateOf<android.graphics.Bitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(uriString) {
        bitmap = loadWallpaperBitmap(context, uriString)
    }
    val hazeState = LocalQfHazeState.current
    val ios = LocalThemeStyle.current == ThemeStyle.IOS
    val google = LocalThemeStyle.current == ThemeStyle.GOOGLE
    val base = when {
        google -> MaterialTheme.colorScheme.background
        ios -> qfIosPalette(dark).groupedBackground
        dark -> Color(0xFF0B0E12)
        else -> Color(0xFFF3F5F9)
    }
    Box(modifier.fillMaxSize().background(base)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (hazeState != null) {
                        Modifier.hazeSource(state = hazeState, zIndex = 0f, key = "qf_wallpaper")
                    } else Modifier
                )
        ) {
            bitmap?.let { image ->
                androidx.compose.foundation.Image(
                    image.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    alpha = alpha
                )
            }
            if (bitmap == null && !google && !ios) {
                Box(
                    Modifier.matchParentSize().background(
                        if (ios) {
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.05f else 0.025f))
                            )
                        } else {
                            Brush.radialGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.09f else 0.055f),
                                    Color.Transparent
                                ),
                                radius = 900f
                            )
                        }
                    )
                )
            }
            Box(Modifier.matchParentSize().background(
                when {
                    google -> Color.Transparent
                    dark -> Color.Black.copy(alpha = if (bitmap == null) (if (ios) 0f else 0.22f) else 0.40f)
                    else -> Color.White.copy(alpha = if (bitmap == null) (if (ios) 0f else 0.12f) else 0.30f)
                }
            ))
        }
        content()
    }
}

/**
 * R125 液态玻璃主题背景：中性分组画布（浅 #F2F2F7 / 深 #000000），只保留用户自定义壁纸。
 * 旧版的两团径向品牌色斑 + 斜向色罩会让正文卡片发灰发脏，按参考规范移除；
 * 玻璃只出现在浮在内容上方的栏、弹窗、导航与迷你条。
 */
@Composable
fun LiquidGlassBackdrop(dark: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val profile = androidUiProfile()
    val scheme = LocalGlassScheme.current
    val schemeSpec = qfGlassSchemeSpec(scheme, dark)
    val config = rememberLiquidGlassConfig()
    val backgroundUri = LocalThemeBackgroundUri.current
    val backgroundAlpha = LocalThemeBackgroundAlpha.current
    var wallpaper by remember(backgroundUri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(backgroundUri) {
        wallpaper = loadWallpaperBitmap(context, backgroundUri)
    }

    val hazeState = LocalQfHazeState.current
    val baseColor = Color(if (dark) schemeSpec.canvasDark else schemeSpec.canvasLight)
    val blobs = (if (dark) schemeSpec.blobsDark else schemeSpec.blobsLight).map { Color(it) }
    val ambient = schemeSpec.ambientAlpha * (if (dark) 0.92f else 0.88f)
    Box(modifier.fillMaxSize().background(baseColor)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (hazeState != null) {
                        Modifier.hazeSource(
                            state = hazeState,
                            zIndex = 0f,
                            key = "qf_liquid_backdrop",
                        )
                    } else Modifier
                )
        ) {
            // 方案化环境光：每个玻璃方案都有自己的底色、三团氛围色与斜向柔光，
            // 让半透明卡片/栏/弹窗都有真实可模糊的层次，而不是纯色画布上的“没效果”。
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        val m = maxOf(w, h)
                        drawRect(baseColor)
                        fun blob(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
                            val center = Offset(cx * w, cy * h)
                            val r = radius * m
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                                    center = center,
                                    radius = r,
                                ),
                                radius = r,
                                center = center,
                            )
                        }
                        if (blobs.size >= 3) {
                            blob(blobs[0], 0.16f, 0.14f, 0.72f, ambient)
                            blob(blobs[1], 0.88f, 0.28f, 0.66f, ambient * 0.86f)
                            blob(blobs[2], 0.42f, 0.86f, 0.78f, ambient * 0.82f)
                        }
                        // 斜向水光带：清透/液态方案更明显，雾面/深雾更克制。
                        val sheen = when (scheme) {
                            QfGlassScheme.CLEAR -> 0.16f
                            QfGlassScheme.LIQUID -> 0.24f
                            QfGlassScheme.FROSTED -> 0.07f
                            QfGlassScheme.DEEP -> 0.04f
                        } * (if (dark) 0.55f else 1f)
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = sheen),
                                    Color.Transparent,
                                ),
                                start = Offset(0f, h * 0.08f),
                                end = Offset(w, h * 0.62f),
                            )
                        )
                    }
            )
            wallpaper?.let { bitmap ->
                androidx.compose.foundation.Image(
                    bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().then(if (profile.hasBlurRenderEffect) Modifier.blur(config.blurRadius * 1.5f) else Modifier),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    alpha = backgroundAlpha
                )
            }
        }
        content()
    }
}

/**
 * 浮层玻璃表面（兼容旧调用）：直接委托 QfHazeGlassSurface，享受方案化 Haze 模糊与高光。
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    QfHazeGlassSurface(modifier = modifier, shape = QfShapes26.card, content = content)
}

/**
 * R72：强调色 / 深浅模式切换时，用 280ms（随动效缩放）平滑过渡 Material 主色板，
 * 不再瞬间跳色。关闭应用动效或系统动画时直接返回目标色板，不创建动画。
 */
@Composable
private fun animateRoleColor(target: Color, spec: AnimationSpec<Color>, label: String): Color =
    animateColorAsState(targetValue = target, animationSpec = spec, label = label).value

@Composable
private fun animateQfColorScheme(target: ColorScheme, motionEnabled: Boolean, motionScale: Float): ColorScheme {
    if (!motionEnabled) return target
    val spec = tween<Color>(durationMillis = (280f * motionScale).toInt().coerceIn(120, 420))
    return target.copy(
        primary = animateRoleColor(target.primary, spec, "themePrimary"),
        onPrimary = animateRoleColor(target.onPrimary, spec, "themeOnPrimary"),
        primaryContainer = animateRoleColor(target.primaryContainer, spec, "themePrimaryContainer"),
        onPrimaryContainer = animateRoleColor(target.onPrimaryContainer, spec, "themeOnPrimaryContainer"),
        secondary = animateRoleColor(target.secondary, spec, "themeSecondary"),
        onSecondary = animateRoleColor(target.onSecondary, spec, "themeOnSecondary"),
        secondaryContainer = animateRoleColor(target.secondaryContainer, spec, "themeSecondaryContainer"),
        onSecondaryContainer = animateRoleColor(target.onSecondaryContainer, spec, "themeOnSecondaryContainer"),
        tertiary = animateRoleColor(target.tertiary, spec, "themeTertiary"),
        onTertiary = animateRoleColor(target.onTertiary, spec, "themeOnTertiary"),
        background = animateRoleColor(target.background, spec, "themeBackground"),
        onBackground = animateRoleColor(target.onBackground, spec, "themeOnBackground"),
        surface = animateRoleColor(target.surface, spec, "themeSurface"),
        onSurface = animateRoleColor(target.onSurface, spec, "themeOnSurface"),
        surfaceVariant = animateRoleColor(target.surfaceVariant, spec, "themeSurfaceVariant"),
        onSurfaceVariant = animateRoleColor(target.onSurfaceVariant, spec, "themeOnSurfaceVariant"),
        surfaceContainerLowest = animateRoleColor(target.surfaceContainerLowest, spec, "themeSurfaceContainerLowest"),
        surfaceContainerLow = animateRoleColor(target.surfaceContainerLow, spec, "themeSurfaceContainerLow"),
        surfaceContainer = animateRoleColor(target.surfaceContainer, spec, "themeSurfaceContainer"),
        surfaceContainerHigh = animateRoleColor(target.surfaceContainerHigh, spec, "themeSurfaceContainerHigh"),
        surfaceContainerHighest = animateRoleColor(target.surfaceContainerHighest, spec, "themeSurfaceContainerHighest"),
        surfaceBright = animateRoleColor(target.surfaceBright, spec, "themeSurfaceBright"),
        surfaceDim = animateRoleColor(target.surfaceDim, spec, "themeSurfaceDim"),
        inverseSurface = animateRoleColor(target.inverseSurface, spec, "themeInverseSurface"),
        inverseOnSurface = animateRoleColor(target.inverseOnSurface, spec, "themeInverseOnSurface"),
        inversePrimary = animateRoleColor(target.inversePrimary, spec, "themeInversePrimary"),
        tertiaryContainer = animateRoleColor(target.tertiaryContainer, spec, "themeTertiaryContainer"),
        onTertiaryContainer = animateRoleColor(target.onTertiaryContainer, spec, "themeOnTertiaryContainer"),
        outline = animateRoleColor(target.outline, spec, "themeOutline"),
        outlineVariant = animateRoleColor(target.outlineVariant, spec, "themeOutlineVariant"),
        error = animateRoleColor(target.error, spec, "themeError"),
        onError = animateRoleColor(target.onError, spec, "themeOnError"),
        errorContainer = animateRoleColor(target.errorContainer, spec, "themeErrorContainer"),
        onErrorContainer = animateRoleColor(target.onErrorContainer, spec, "themeOnErrorContainer"),
    )
}

/**
 * 按指定主题风格生成 Material 字阶。
 *
 * 功能自有主题（音乐 / 视频 / 阅读 / 影厅）必须传入自己的风格，
 * 否则会继承全局主题的衬线、字距与 iOS 字阶，导致功能内文字风格串味。
 */
fun qfThemeTypography(style: ThemeStyle, fontFamilyChoice: String = "default"): Typography {
        // 用户选择的字体优先于主题默认字体；暖纸主题仍以衬线为默认，iOS/玻璃用更紧字距和更轻标题重量。
        val chosenFamily = when (fontFamilyChoice) {
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            "sans" -> FontFamily.SansSerif
            else -> null
        }
        val displayFamily = chosenFamily ?: if (style == ThemeStyle.VOYAGE) FontFamily.Serif else FontFamily.SansSerif
        val bodyFamily = chosenFamily ?: FontFamily.SansSerif
        // 字距以 em 为基准按字号角色分级（Apple Design：大字号收紧、小字号放松；
        // 暖纸大标题保留印刷感微正字距；Google/Native 保留 Material 默认字距）。
        val headingTracking: Float = when (style) {
            ThemeStyle.IOS -> -0.022f
            ThemeStyle.GLASS -> -0.014f
            ThemeStyle.VOYAGE -> 0.012f
            ThemeStyle.GOOGLE -> 0f
            ThemeStyle.NATIVE -> 0f
        }
        val headingWeight = when (style) {
            // iOS 大标题/Nav 标题用 Bold；玻璃主题标题用 Medium，避免和 iOS 抢层级。
            ThemeStyle.IOS -> FontWeight.Bold
            ThemeStyle.GLASS -> FontWeight.Medium
            ThemeStyle.VOYAGE -> FontWeight.SemiBold
            ThemeStyle.GOOGLE -> null
            ThemeStyle.NATIVE -> null
        }
        // iOS 正文与说明字距收紧 0.2sp；标签用 Medium 字重（对齐 iOS 语义字阶）。
        val bodyTracking = if (style == ThemeStyle.IOS) (-0.2).sp else 0.sp
        val labelWeight = if (style == ThemeStyle.IOS) FontWeight.Medium else null
        fun TextStyle.asHeading(): TextStyle {
            val sizeSp = fontSize.value
            val roleRatio = when {
                sizeSp >= 32f -> 1f
                sizeSp >= 22f -> 0.76f
                sizeSp >= 16f -> 0.52f
                else -> if (headingTracking < 0f) 0.18f else 0.45f
            }
            val tracking = if (headingTracking == 0f) letterSpacing else (sizeSp * headingTracking * roleRatio).sp
            return copy(
                fontFamily = displayFamily,
                letterSpacing = tracking,
                fontWeight = headingWeight ?: fontWeight
            )
        }
        // iOS 采用 Apple 语义字阶（Large Title 到 Caption 1），正文 17sp、说明 13sp、最小标签 11sp；
        // 其它主题继续使用 Material 3 默认字阶，只叠加字距/字体族主题差异。
        val baseTypography = if (style == ThemeStyle.IOS) {
            Typography().let { base ->
                base.copy(
                    displayLarge = base.displayLarge.copy(fontSize = 40.sp, lineHeight = 46.sp),
                    displayMedium = base.displayMedium.copy(fontSize = 36.sp, lineHeight = 42.sp),
                    displaySmall = base.displaySmall.copy(fontSize = 34.sp, lineHeight = 40.sp),
                    headlineLarge = base.headlineLarge.copy(fontSize = 32.sp, lineHeight = 38.sp),
                    headlineMedium = base.headlineMedium.copy(fontSize = 28.sp, lineHeight = 34.sp),
                    headlineSmall = base.headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    titleLarge = base.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    titleMedium = base.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    titleSmall = base.titleSmall.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    bodyLarge = base.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp),
                    bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    bodySmall = base.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    labelLarge = base.labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    labelMedium = base.labelMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    labelSmall = base.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                )
            }
        } else {
            Typography()
        }
        return baseTypography.let { base ->
            base.copy(
                displayLarge = base.displayLarge.asHeading(),
                displayMedium = base.displayMedium.asHeading(),
                displaySmall = base.displaySmall.asHeading(),
                headlineLarge = base.headlineLarge.asHeading(),
                headlineMedium = base.headlineMedium.asHeading(),
                headlineSmall = base.headlineSmall.asHeading(),
                titleLarge = base.titleLarge.asHeading(),
                titleMedium = base.titleMedium.asHeading(),
                titleSmall = base.titleSmall.asHeading(),
                bodyLarge = base.bodyLarge.copy(fontFamily = bodyFamily, letterSpacing = bodyTracking),
                bodyMedium = base.bodyMedium.copy(fontFamily = bodyFamily, letterSpacing = bodyTracking),
                bodySmall = base.bodySmall.copy(fontFamily = bodyFamily, letterSpacing = bodyTracking),
                labelLarge = base.labelLarge.copy(fontFamily = bodyFamily, fontWeight = labelWeight),
                labelMedium = base.labelMedium.copy(fontFamily = bodyFamily, fontWeight = labelWeight),
                labelSmall = base.labelSmall.copy(fontFamily = bodyFamily, fontWeight = labelWeight)
            )
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolboxTheme(
    darkTheme: Boolean? = null,
    dynamicColor: Boolean? = null,
    styleOverride: ThemeStyle? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val baseDensity = LocalDensity.current
    val prefs = remember { themePrefs(context) }
    // Only global theme preferences invalidate the theme tree. The same preferences file
    // also stores unrelated app state; listening to every key caused unnecessary whole-app
    // recompositions during downloads, reader history updates, and other feature saves.
    val themePreferenceKeys = remember {
        setOf(
            ThemeKeys.MODE, ThemeKeys.COLOR_SOURCE, ThemeKeys.ACCENT, ThemeKeys.CUSTOM_HEX,
            ThemeKeys.DYNAMIC_COLOR, ThemeKeys.AMOLED, ThemeKeys.SHAPE, ThemeKeys.STYLE,
            ThemeKeys.GLASS_STRENGTH, ThemeKeys.GLASS_SCHEME, ThemeKeys.MOTION_SCALE, ThemeKeys.MOTION_ENABLED,
            ThemeKeys.BACKGROUND_STYLE, ThemeKeys.BACKGROUND_URI, ThemeKeys.BACKGROUND_ALPHA,
            ThemeKeys.FONT_SCALE, ThemeKeys.FONT_FAMILY, ThemeKeys.HIGH_CONTRAST,
            "haptic"
        )
    }
    var preferenceRevision by remember { mutableStateOf(0) }
    DisposableEffect(prefs, themePreferenceKeys) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in themePreferenceKeys) preferenceRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    // Reading the revision makes preference invalidation observable by Compose.
    preferenceRevision
    val storedDarkMode = prefs.safeString(ThemeKeys.MODE, "system") ?: "system"
    val resolvedDark = darkTheme ?: when (storedDarkMode) {
        "on" -> true
        "off" -> false
        else -> isSystemInDarkTheme()
    }
    val colorSource = when (prefs.safeString(ThemeKeys.COLOR_SOURCE, "dynamic")) {
        "custom" -> ThemeColorSource.CUSTOM
        "preset" -> ThemeColorSource.PRESET
        else -> ThemeColorSource.DYNAMIC
    }
    val dynamicEnabled = dynamicColor ?: (colorSource == ThemeColorSource.DYNAMIC && prefs.safeBoolean(ThemeKeys.DYNAMIC_COLOR, true))
    val amoled = prefs.safeBoolean(ThemeKeys.AMOLED, false) && resolvedDark
    // Respect both the in-app motion switch and the system-wide animator scale setting.
    // Android 10+ exposes this API; if animations are disabled by the user, avoid creating
    // animated transitions even when the app preference remains enabled.
    val motionEnabled = prefs.safeBoolean(ThemeKeys.MOTION_ENABLED, true) &&
        android.animation.ValueAnimator.areAnimatorsEnabled()
    val motionScale = if (motionEnabled) prefs.safeFloat(ThemeKeys.MOTION_SCALE, 1f).coerceIn(0.7f, 1.35f) else 0f
    val hapticEnabled = prefs.safeBoolean("haptic", true)
    val style = styleOverride ?: when (prefs.safeString(ThemeKeys.STYLE, "native")) {
        "glass" -> ThemeStyle.GLASS
        "ios" -> ThemeStyle.IOS
        "voyage" -> ThemeStyle.VOYAGE
        "google" -> ThemeStyle.GOOGLE
        else -> ThemeStyle.NATIVE
    }
    val systemDynamicScheme = remember(context, dynamicEnabled, resolvedDark) {
        if (dynamicEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (resolvedDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else null
    }
    val seed = systemDynamicScheme?.primary ?: resolveSeed(prefs)
    val highContrast = prefs.safeBoolean(ThemeKeys.HIGH_CONTRAST, false)
    val fontScale = prefs.safeFloat(ThemeKeys.FONT_SCALE, 1f).coerceIn(0.85f, 1.35f)
    val fontFamilyChoice = prefs.safeString(ThemeKeys.FONT_FAMILY, "default") ?: "default"

    // 动态取色只提供“种子色”，不直接整套接管 Material 色板。
    // 这样可以保留系统个性化，同时固定前景/背景对比度，解决深浅色模式下文字发灰、看不清的问题。
    val glassScheme = QfGlassScheme.fromId(prefs.safeString(ThemeKeys.GLASS_SCHEME, QfGlassScheme.DEFAULT_ID))
    val baseColorScheme = remember(style, resolvedDark, seed, amoled, systemDynamicScheme, glassScheme) {
        when {
            style == ThemeStyle.GOOGLE -> googleAmoled(
                systemDynamicScheme ?: if (resolvedDark) buildGoogleDarkScheme(amoled) else buildGoogleLightScheme(),
                amoled
            )
            style == ThemeStyle.VOYAGE -> if (resolvedDark) voyageDarkColorScheme() else voyageLightColorScheme()
            style == ThemeStyle.GLASS -> qfGlassColorScheme(seed, resolvedDark, amoled, glassScheme)
            style == ThemeStyle.IOS -> if (resolvedDark) buildIosDarkScheme(seed) else buildIosLightScheme(seed)
            resolvedDark -> buildDarkScheme(seed, amoled, false)
            else -> buildLightScheme(seed, false, false)
        }
    }
    val colorScheme = if (!highContrast) baseColorScheme else baseColorScheme.copy(
        onSurfaceVariant = baseColorScheme.onSurface,
        outline = baseColorScheme.onSurface.copy(alpha = 0.62f),
        outlineVariant = baseColorScheme.onSurface.copy(alpha = 0.32f),
    )

    val storedShape = prefs.safeString(ThemeKeys.SHAPE, "standard") ?: "standard"
    val shapeScale = remember(storedShape, style) {
        when (storedShape) {
            "rounded" -> QfShapeScale(
                extraSmall = 10.dp, small = 14.dp, medium = 20.dp, large = 28.dp, extraLarge = 34.dp
            )
            "square" -> QfShapeScale(
                extraSmall = 2.dp, small = 4.dp, medium = 7.dp, large = 10.dp, extraLarge = 14.dp
            )
            else -> when (style) {
                ThemeStyle.GLASS -> QfShapeScale(
                    extraSmall = 10.dp, small = 14.dp, medium = 20.dp, large = 26.dp, extraLarge = 32.dp
                )
                // iOS 26：分组列表 26dp / 卡片与弹窗 28dp / 面板 32dp 的连续圆角尺度。
                ThemeStyle.IOS -> QfShapeScale(
                    extraSmall = 8.dp, small = 12.dp, medium = 16.dp, large = 20.dp, extraLarge = 28.dp
                )
                // 暖纸：柔和纸卷圆角（按钮 14dp / 小卡 18dp / 卡片 24dp / 弹窗 28dp / 面板 34dp）。
                ThemeStyle.VOYAGE -> QfShapeScale(
                    extraSmall = 14.dp, small = 18.dp, medium = 24.dp, large = 28.dp, extraLarge = 34.dp
                )
                ThemeStyle.GOOGLE -> QfShapeScale(
                    extraSmall = 4.dp, small = 8.dp, medium = 12.dp, large = 16.dp, extraLarge = 28.dp
                )
                ThemeStyle.NATIVE -> QfShapeScale(
                    extraSmall = 8.dp, small = 12.dp, medium = 16.dp, large = 20.dp, extraLarge = 28.dp
                )
            }
        }
    }
    val shape = remember(shapeScale) {
        Shapes(
            extraSmall = RoundedCornerShape(shapeScale.extraSmall),
            small = RoundedCornerShape(shapeScale.small),
            medium = RoundedCornerShape(shapeScale.medium),
            large = RoundedCornerShape(shapeScale.large),
            extraLarge = RoundedCornerShape(shapeScale.extraLarge)
        )
    }

    // Popups follow the same corner scale as MaterialTheme.shapes.extraLarge, including
    // the user's rounded/square shape preference, so dialogs and sheets do not invent
    // a second radius scale.
    val popupCorner = shapeScale.extraLarge

    val backgroundUri = prefs.safeString(ThemeKeys.BACKGROUND_URI, "").orEmpty()
    val backgroundAlpha = prefs.safeFloat(ThemeKeys.BACKGROUND_ALPHA, 0.55f).coerceIn(0.15f, 0.85f)
    val glassStrength = prefs.safeFloat(ThemeKeys.GLASS_STRENGTH, 1f).coerceIn(0.6f, 1.4f)
    val appTypography = remember(style, fontFamilyChoice) { qfThemeTypography(style, fontFamilyChoice) }
    if (!view.isInEditMode) {
        val activity = context as? Activity
        SideEffect {
            activity?.window?.let { window ->
                val profile = androidUiProfile()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !resolvedDark
                controller.isAppearanceLightNavigationBars = !resolvedDark
                if (profile.supportsTransparentSystemBars) {
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        window.isNavigationBarContrastEnforced = false
                    }
                }
            }
        }
    }

    val globalHazeState = remember { HazeState() }
    val animatedColorScheme = animateQfColorScheme(colorScheme, motionEnabled, motionScale)

    CompositionLocalProvider(
        LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * fontScale),
        // 根容器直接铺背景而不是 Surface：这里补上根前景色，否则暗色主题下未显式指定颜色的 Text 会沿用默认黑字。
        LocalContentColor provides animatedColorScheme.onBackground,
        LocalThemeStyle provides style,
        LocalThemeDark provides resolvedDark,
        LocalThemeFontFamilyChoice provides fontFamilyChoice,
        LocalQfIosPalette provides qfIosPalette(resolvedDark, seed),
        LocalMotionScale provides motionScale,
        LocalMotionEnabled provides motionEnabled,
        LocalHapticEnabled provides hapticEnabled,
        LocalThemeBackgroundUri provides backgroundUri,
        LocalThemeBackgroundAlpha provides backgroundAlpha,
        LocalGlassStrength provides glassStrength,
        LocalGlassScheme provides glassScheme,
        LocalQfHazeState provides globalHazeState,
        LocalQfPopupCorner provides popupCorner,
        LocalQfShapeScale provides shapeScale,
    ) {
        // Material 3 Expressive：一次注入形状、字体与弹簧动效，按钮/卡片/弹层/菜单
        // 自动采用新的强调态与形变节奏；颜色仍由本应用的动态取色与主题体系决定。
        MaterialExpressiveTheme(
            colorScheme = animatedColorScheme,
            motionScheme = if (motionEnabled) QfExpressiveMotionScheme else QfStandardMotionScheme,
            shapes = shape,
            typography = appTypography,
            content = {
                when (style) {
                    ThemeStyle.GLASS -> LiquidGlassBackdrop(resolvedDark, Modifier.fillMaxSize()) { content() }
                    ThemeStyle.VOYAGE -> VoyageAppBackdrop(resolvedDark, Modifier.fillMaxSize()) { content() }
                    ThemeStyle.GOOGLE -> WallpaperBackdrop(resolvedDark, Modifier.fillMaxSize()) { content() }
                    else -> WallpaperBackdrop(resolvedDark, Modifier.fillMaxSize()) { content() }
                }
            }
        )
    }
}
