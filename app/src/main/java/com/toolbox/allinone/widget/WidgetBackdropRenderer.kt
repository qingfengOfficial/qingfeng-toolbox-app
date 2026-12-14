package com.toolbox.allinone.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import android.widget.RemoteViews
import com.toolbox.allinone.R
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * RemoteViews 只能承载固定控件，无法设置 RenderEffect、自定义阴影或实时壁纸模糊。
 * 对大尺寸 4×4 卡片，我们在 App 进程内用 Canvas 预渲染一张「磨砂玻璃」底图，
 * 再通过 setImageViewBitmap 交给桌面。文字仍由原生 TextView 叠加，保证清晰和可访问性。
 *
 * 只用于 >=220dp 的 unified large，避免小尺寸实例产生不必要的 Bitmap 内存。
 */
object WidgetBackdropRenderer {
    private const val MAX_EDGE_PX = 1280
    private val cache = LruCache<String, Bitmap>(4)
    private var noiseTile: Bitmap? = null

    fun apply(
        views: RemoteViews,
        context: Context,
        theme: String,
        accentColor: Int,
        widthDp: Int,
        heightDp: Int,
    ) {
        if (widthDp < 220 || heightDp < 220) return
        val bitmap = render(context, theme, accentColor, widthDp, heightDp)
        views.setImageViewBitmap(R.id.widget_backdrop, bitmap)
    }

    fun render(
        context: Context,
        theme: String,
        accentColor: Int,
        widthDp: Int,
        heightDp: Int,
    ): Bitmap {
        val dark = WidgetComponents.colors(context).surface == WidgetDesign.SURFACE_DARK
        val density = context.resources.displayMetrics.density
        val widthPx = (widthDp * density).roundToInt().coerceIn(1, MAX_EDGE_PX)
        val heightPx = (heightDp * density).roundToInt().coerceIn(1, MAX_EDGE_PX)
        val key = "$theme|$dark|${accentColor.toUInt()}|$widthPx|$heightPx"
        cache.get(key)?.let { return it }

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = dp(context, 22f)
        val inset = dp(context, 1.5f)
        val rect = RectF(inset, inset, widthPx - inset, heightPx - inset)

        val top = when {
            theme == "frosted" -> if (dark) 0xF22A2A2E.toInt() else 0xF2FFFFFF.toInt()
            theme == "aurora" -> if (dark) 0xFF1C2338.toInt() else 0xFFF2F5FF.toInt()
            theme == "crystal" -> if (dark) 0xFF20242B.toInt() else 0xFAFFFFFF.toInt()
            theme == "gradient" -> mix(if (dark) 0xFF20232B.toInt() else 0xFFFFFFFF.toInt(), accentColor, 0.14f)
            else -> if (dark) 0xFF28282C.toInt() else 0xFFFFFFFF.toInt()
        }
        val bottom = when {
            theme == "frosted" -> if (dark) 0xF21C1C1F.toInt() else 0xF2F0F1F5.toInt()
            theme == "aurora" -> if (dark) 0xFF111522.toInt() else 0xFFE8EDFF.toInt()
            theme == "crystal" -> if (dark) 0xFF15181E.toInt() else 0xF7F3F4F8.toInt()
            theme == "gradient" -> mix(if (dark) 0xFF16181D.toInt() else 0xFFF0F2F7.toInt(), accentColor, 0.08f)
            else -> if (dark) 0xFF141416.toInt() else 0xFFEEF0F5.toInt()
        }

        // 软阴影：系统 View 阴影在桌面不可控，直接在 Bitmap 内画出来。
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (dark) 46 else 30, 0, 0, 0)
            setShadowLayer(dp(context, 7f), 0f, dp(context, 2f), Color.argb(if (dark) 74 else 46, 0, 0, 0))
        }
        canvas.drawRoundRect(rect, radius, radius, shadow)

        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(top, mix(top, bottom, 0.55f), bottom),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, base)

        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        // 强调色柔光：模拟 iOS 玻璃卡片的色晕，不是壁纸实时模糊。
        val glowRadius = maxOf(widthPx, heightPx) * 0.72f
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                widthPx * 0.86f, heightPx * 0.06f, glowRadius,
                intArrayOf(Color.argb(if (dark) 42 else 30, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, glow)

        if (theme == "aurora") {
            val second = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    widthPx * 0.12f, heightPx * 0.92f, glowRadius * 0.8f,
                    intArrayOf(Color.argb(if (dark) 50 else 34, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)), Color.TRANSPARENT),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, second)
        }

        // 顶部高光，做出玻璃边缘被光扫过的层次。
        val highlightHeight = heightPx * (if (dark) 0.34f else 0.42f)
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, highlightHeight,
                intArrayOf(Color.argb(if (dark) 44 else 58, 255, 255, 255), Color.argb(if (dark) 12 else 20, 255, 255, 255), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + highlightHeight, highlight)

        // 1px 噪声，压住大色块的塑料感；平铺成本很低。
        val tile = noiseTile ?: buildNoiseTile().also { noiseTile = it }
        val noise = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            alpha = if (dark) 26 else 18
        }
        canvas.drawRect(rect, noise)
        canvas.restore()

        // 外描边 + 内高光，替代 View 的 foreground 描边。
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(context, 0.6f)
            color = if (dark) Color.argb(58, 255, 255, 255) else Color.argb(28, 0, 0, 0)
        }
        canvas.drawRoundRect(rect, radius, radius, border)
        val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(context, 0.5f)
            color = Color.argb(if (dark) 30 else 46, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(rect.left + dp(context, 1f), rect.top + dp(context, 1f), rect.right - dp(context, 1f), rect.bottom - dp(context, 1f)), radius - dp(context, 1f), radius - dp(context, 1f), inner)

        cache.put(key, bitmap)
        return bitmap
    }

    private fun buildNoiseTile(): Bitmap {
        val size = 72
        val random = Random(17)
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            val alpha = random.nextInt(0, 18)
            val tone = if (random.nextBoolean()) 255 else 0
            pixels[i] = Color.argb(alpha, tone, tone, tone)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun dp(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    private fun mix(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) * (1f - t) + Color.red(b) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(a) * (1f - t) + Color.green(b) * t).roundToInt().coerceIn(0, 255)
        val bl = (Color.blue(a) * (1f - t) + Color.blue(b) * t).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, bl)
    }
}
