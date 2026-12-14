package com.toolbox.allinone.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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
import com.toolbox.allinone.core.androidUiProfile
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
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
    const val MOTION_SCALE = "theme_motion_scale"
    const val MOTION_ENABLED = "theme_motion_enabled"
    const val BACKGROUND_STYLE = "theme_background_style"
    const val BACKGROUND_URI = "theme_background_uri"
    const val BACKGROUND_ALPHA = "theme_background_alpha"
    const val FONT_SCALE = "theme_font_scale"
    const val HIGH_CONTRAST = "theme_high_contrast"
}

enum class ThemeColorSource { DYNAMIC, PRESET, CUSTOM }
enum class ThemeShape { STANDARD, ROUNDED, SQUARE }
enum class ThemeStyle { NATIVE, GOOGLE, GLASS, IOS, VOYAGE }
enum class NavigationStyle { NATIVE, GLASS, CAPSULE }

val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.NATIVE }
val LocalThemeDark = staticCompositionLocalOf { false }
val LocalMotionScale = staticCompositionLocalOf { 1f }
val LocalMotionEnabled = staticCompositionLocalOf { true }
/** Shared theme tokens keep every backdrop and glass component in sync with Theme Studio. */
val LocalThemeBackgroundUri = staticCompositionLocalOf { "" }
val LocalThemeBackgroundAlpha = staticCompositionLocalOf { 0.55f }
val LocalGlassStrength = staticCompositionLocalOf { 1f }

@Composable
fun isLiquidGlassTheme(): Boolean = LocalThemeStyle.current == ThemeStyle.GLASS

data class ThemePreset(val id: String, val name: String, val color: Color)

val ThemePresets = listOf(
    ThemePreset("cyan", "清风青", Color(0xFF00A6B7)),
    ThemePreset("blue", "天空蓝", Color(0xFF2868D8)),
    ThemePreset("green", "薄荷绿", Color(0xFF238A63)),
    ThemePreset("purple", "星紫", Color(0xFF7651C9)),
    ThemePreset("orange", "暖阳橙", Color(0xFFBF5B13)),
    ThemePreset("red", "朱砂红", Color(0xFFC13D4A)),
    ThemePreset("pink", "樱粉", Color(0xFFB64D85)),
    ThemePreset("slate", "极夜灰", Color(0xFF53616E))
)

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
    outline = if (glass) Color(0xFF929DA8) else Color(0xFF8B96A1),
    outlineVariant = if (glass) Color(0xFFB8C1CA) else Color(0xFFD5DCE4)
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
    outline = if (glass) Color(0xFF8A96A1) else Color(0xFF7C8894),
    outlineVariant = if (glass) Color(0xFF46505A) else Color(0xFF333C46)
)

// 固定经典 iOS 27 配色：不受清风主题色/动态取色影响。
private fun buildIosLightScheme(seed: Color) = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F0FF),
    onPrimaryContainer = Color(0xFF003A75),
    secondary = Color(0xFF34C759),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3F8E8),
    onSecondaryContainer = Color(0xFF0B3D1B),
    tertiary = Color(0xFFFF9500),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF0DC),
    onTertiaryContainer = Color(0xFF4A2A00),
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF6C6C70),
    surfaceDim = Color(0xFFE5E5EA),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF2F2F7),
    surfaceContainerHigh = Color(0xFFE5E5EA),
    surfaceContainerHighest = Color(0xFFD1D1D6),
    inverseSurface = Color(0xFF1C1C1E),
    inverseOnSurface = Color(0xFFF2F2F7),
    inversePrimary = Color(0xFF0A84FF),
    outline = Color(0xFFC6C6C8),
    outlineVariant = Color(0xFFD1D1D6),
    error = Color(0xFFFF3B30),
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E3),
    onErrorContainer = Color(0xFF410002),
    scrim = Color.Black,
    surfaceTint = Color.Transparent
)

// 固定经典 iOS 深色配色：grouped 背景纯黑，卡片 #1C1C1E，浮层 #2C2C2E / #3A3A3C。
private fun buildIosDarkScheme(seed: Color) = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2F55),
    onPrimaryContainer = Color(0xFFCFE5FF),
    secondary = Color(0xFF30D158),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF0F3D1C),
    onSecondaryContainer = Color(0xFFC8F7D2),
    tertiary = Color(0xFFFF9F0A),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF4A2A00),
    onTertiaryContainer = Color(0xFFFFE0B8),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    surfaceDim = Color(0xFF1C1C1E),
    surfaceBright = Color(0xFF3A3A3C),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF1C1C1E),
    surfaceContainer = Color(0xFF2C2C2E),
    surfaceContainerHigh = Color(0xFF3A3A3C),
    surfaceContainerHighest = Color(0xFF48484A),
    inverseSurface = Color(0xFFF2F2F7),
    inverseOnSurface = Color(0xFF1C1C1E),
    inversePrimary = Color(0xFF007AFF),
    outline = Color(0xFF545458),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF453A),
    onError = Color.White,
    errorContainer = Color(0xFF5A1A16),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color.Black,
    surfaceTint = Color.Transparent
)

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
    val source = prefs.getString(ThemeKeys.COLOR_SOURCE, "dynamic") ?: "dynamic"
    return when (source) {
        "custom" -> parseHexColor(prefs.getString(ThemeKeys.CUSTOM_HEX, "#00A6B7") ?: "#00A6B7")
            ?: ThemePresets.first().color
        "preset" -> {
            val id = prefs.getString(ThemeKeys.ACCENT, "cyan") ?: "cyan"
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
        ios && dark -> Color(0xFF000000)
        ios -> Color(0xFFF2F2F7)
        dark -> Color(0xFF0B0E12)
        else -> Color(0xFFF3F5F9)
    }
    Box(modifier.fillMaxSize().background(base)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (hazeState != null) {
                        Modifier.haze(state = hazeState, backgroundColor = base)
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
            if (bitmap == null && !google) {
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

@Composable
fun LiquidGlassBackdrop(dark: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val seed = MaterialTheme.colorScheme.primary
    val strength = LocalGlassStrength.current
    val profile = androidUiProfile()
    val config = rememberLiquidGlassConfig()
    val backgroundUri = LocalThemeBackgroundUri.current
    val backgroundAlpha = LocalThemeBackgroundAlpha.current
    var wallpaper by remember(backgroundUri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    androidx.compose.runtime.LaunchedEffect(backgroundUri) {
        wallpaper = loadWallpaperBitmap(context, backgroundUri)
    }

    val hazeState = LocalQfHazeState.current
    Box(modifier.fillMaxSize().background(if (dark) Color(0xFF090D12) else Color(0xFFEFF3F8))) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (hazeState != null) {
                        Modifier.haze(
                            state = hazeState,
                            backgroundColor = if (dark) Color(0xFF090D12) else Color(0xFFEFF3F8),
                        )
                    } else Modifier
                )
        ) {
            wallpaper?.let { bitmap ->
                androidx.compose.foundation.Image(
                    bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().then(if (profile.hasBlurRenderEffect) Modifier.blur(config.blurRadius * 1.5f) else Modifier),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    alpha = backgroundAlpha
                )
            }
            // Android 12+ can apply RenderEffect blur; Android 8.1–11 keeps a stable gradient fallback.
            Box(Modifier.matchParentSize().background(Brush.radialGradient(
                colors = listOf(seed.copy(alpha = if (dark) 0.34f * strength else 0.25f * strength), Color.Transparent),
                radius = 520f
            )))
            Box(Modifier.matchParentSize().background(Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = if (dark) 0.05f else 0.20f), Color.Transparent),
                radius = 420f
            )))
            Box(Modifier.matchParentSize().background(Brush.linearGradient(
                if (dark) listOf(Color(0xFF10151C).copy(alpha = 0.30f), Color(0xFF0B1016).copy(alpha = 0.38f))
                else listOf(Color(0xFFFFFFFF).copy(alpha = 0.05f), Color(0xFFEAF0F7).copy(alpha = 0.10f))
            )))
        }
        content()
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val config = rememberLiquidGlassConfig()
    val profile = androidUiProfile()

    // 使用 AndroidLiquidGlass 库的效果
    // 在支持的设备上实现真实的模糊、折射和高光效果
    // 在低版本设备上降级为半透明表面
    androidx.compose.material3.Surface(
        modifier = modifier
            .clip(shape),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isLiquidGlassTheme()) 0.7f else 1f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isLiquidGlassTheme()) 0.4f else 0.65f)
        ),
        tonalElevation = if (isLiquidGlassTheme()) 0.dp else 1.dp,
        shadowElevation = if (isLiquidGlassTheme()) config.shadowElevation else 2.dp,
        content = content
    )
}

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
            ThemeKeys.GLASS_STRENGTH, ThemeKeys.MOTION_SCALE, ThemeKeys.MOTION_ENABLED,
            ThemeKeys.BACKGROUND_STYLE, ThemeKeys.BACKGROUND_URI, ThemeKeys.BACKGROUND_ALPHA,
            ThemeKeys.FONT_SCALE, ThemeKeys.HIGH_CONTRAST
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
    val storedDarkMode = prefs.getString(ThemeKeys.MODE, "system") ?: "system"
    val resolvedDark = darkTheme ?: when (storedDarkMode) {
        "on" -> true
        "off" -> false
        else -> isSystemInDarkTheme()
    }
    val colorSource = when (prefs.getString(ThemeKeys.COLOR_SOURCE, "dynamic")) {
        "custom" -> ThemeColorSource.CUSTOM
        "preset" -> ThemeColorSource.PRESET
        else -> ThemeColorSource.DYNAMIC
    }
    val dynamicEnabled = dynamicColor ?: (colorSource == ThemeColorSource.DYNAMIC && prefs.getBoolean(ThemeKeys.DYNAMIC_COLOR, true))
    val amoled = prefs.getBoolean(ThemeKeys.AMOLED, false) && resolvedDark
    // Respect both the in-app motion switch and the system-wide animator scale setting.
    // Android 10+ exposes this API; if animations are disabled by the user, avoid creating
    // animated transitions even when the app preference remains enabled.
    val motionEnabled = prefs.getBoolean(ThemeKeys.MOTION_ENABLED, true) &&
        android.animation.ValueAnimator.areAnimatorsEnabled()
    val motionScale = if (motionEnabled) prefs.getFloat(ThemeKeys.MOTION_SCALE, 1f).coerceIn(0.7f, 1.35f) else 0f
    val style = styleOverride ?: when (prefs.getString(ThemeKeys.STYLE, "native")) {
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
    val highContrast = prefs.getBoolean(ThemeKeys.HIGH_CONTRAST, false)
    val fontScale = prefs.getFloat(ThemeKeys.FONT_SCALE, 1f).coerceIn(0.85f, 1.35f)

    // 动态取色只提供“种子色”，不直接整套接管 Material 色板。
    // 这样可以保留系统个性化，同时固定前景/背景对比度，解决深浅色模式下文字发灰、看不清的问题。
    val baseColorScheme = remember(style, resolvedDark, seed, amoled, systemDynamicScheme) {
        when {
            style == ThemeStyle.GOOGLE -> googleAmoled(
                systemDynamicScheme ?: if (resolvedDark) buildGoogleDarkScheme(amoled) else buildGoogleLightScheme(),
                amoled
            )
            style == ThemeStyle.VOYAGE -> if (resolvedDark) voyageDarkColorScheme() else voyageLightColorScheme()
            style == ThemeStyle.GLASS -> if (resolvedDark) buildDarkScheme(seed, amoled, true) else buildLightScheme(seed, false, true)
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

    val storedShape = prefs.getString(ThemeKeys.SHAPE, "standard") ?: "standard"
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
                ThemeStyle.IOS -> QfShapeScale(
                    extraSmall = 8.dp, small = 10.dp, medium = 14.dp, large = 18.dp, extraLarge = 22.dp
                )
                ThemeStyle.VOYAGE -> QfShapeScale(
                    extraSmall = 6.dp, small = 10.dp, medium = 14.dp, large = 18.dp, extraLarge = 24.dp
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

    val backgroundUri = prefs.getString(ThemeKeys.BACKGROUND_URI, "").orEmpty()
    val backgroundAlpha = prefs.getFloat(ThemeKeys.BACKGROUND_ALPHA, 0.55f).coerceIn(0.15f, 0.85f)
    val glassStrength = prefs.getFloat(ThemeKeys.GLASS_STRENGTH, 1f).coerceIn(0.6f, 1.4f)
    val appTypography = remember(style) {
        // Voyage 把展示层/标题层切到衬线；iOS/玻璃用更紧的字距和更轻的标题重量，
        // 让“换主题”不只是换颜色，而是换一套排版气质。
        val displayFamily = if (style == ThemeStyle.VOYAGE) FontFamily.Serif else FontFamily.SansSerif
        val headingTracking = when (style) {
            ThemeStyle.IOS -> (-0.35).sp
            ThemeStyle.GLASS -> (-0.15).sp
            ThemeStyle.VOYAGE -> 0.15.sp
            ThemeStyle.GOOGLE -> 0.sp
            ThemeStyle.NATIVE -> 0.sp
        }
        val headingWeight = when (style) {
            ThemeStyle.IOS -> FontWeight.SemiBold
            ThemeStyle.GLASS -> FontWeight.Medium
            ThemeStyle.VOYAGE -> FontWeight.SemiBold
            ThemeStyle.GOOGLE -> null
            ThemeStyle.NATIVE -> null
        }
        fun TextStyle.asHeading(): TextStyle = copy(
            fontFamily = displayFamily,
            letterSpacing = headingTracking,
            fontWeight = headingWeight ?: fontWeight
        )
        Typography().let { base ->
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
                bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.SansSerif),
                bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.SansSerif),
                bodySmall = base.bodySmall.copy(fontFamily = FontFamily.SansSerif),
                labelLarge = base.labelLarge.copy(fontFamily = FontFamily.SansSerif),
                labelMedium = base.labelMedium.copy(fontFamily = FontFamily.SansSerif),
                labelSmall = base.labelSmall.copy(fontFamily = FontFamily.SansSerif)
            )
        }
    }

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

    CompositionLocalProvider(
        LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * fontScale),
        LocalThemeStyle provides style,
        LocalThemeDark provides resolvedDark,
        LocalMotionScale provides motionScale,
        LocalMotionEnabled provides motionEnabled,
        LocalThemeBackgroundUri provides backgroundUri,
        LocalThemeBackgroundAlpha provides backgroundAlpha,
        LocalGlassStrength provides glassStrength,
        LocalQfHazeState provides globalHazeState,
        LocalQfPopupCorner provides popupCorner,
        LocalQfShapeScale provides shapeScale,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = appTypography,
            shapes = shape,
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
