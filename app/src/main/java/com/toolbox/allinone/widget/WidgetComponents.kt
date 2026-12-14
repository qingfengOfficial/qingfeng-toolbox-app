package com.toolbox.allinone.widget

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import androidx.annotation.IdRes
import com.toolbox.allinone.R
import kotlin.math.roundToInt

/** 共享的小组件原子组件，供所有 RemoteViews 卡片复用。 */
object WidgetComponents {
    data class ThemeColors(
        val primary: Int,
        val secondary: Int,
        val accent: Int,
        val surface: Int,
        val border: Int,
        val dotInactive: Int
    )

    fun colors(context: Context): ThemeColors {
        val dark = isDark(context)
        return if (dark) {
            ThemeColors(
                primary = WidgetDesign.TEXT_PRIMARY_DARK,
                secondary = WidgetDesign.TEXT_SECONDARY_DARK,
                accent = WidgetDesign.ACCENT_DARK,
                surface = WidgetDesign.SURFACE_DARK,
                border = WidgetDesign.BORDER_DARK,
                dotInactive = WidgetDesign.DOT_INACTIVE_DARK
            )
        } else {
            ThemeColors(
                primary = WidgetDesign.TEXT_PRIMARY_LIGHT,
                secondary = WidgetDesign.TEXT_SECONDARY_LIGHT,
                accent = WidgetDesign.ACCENT_LIGHT,
                surface = WidgetDesign.SURFACE_LIGHT,
                border = WidgetDesign.BORDER_LIGHT,
                dotInactive = WidgetDesign.DOT_INACTIVE_LIGHT
            )
        }
    }

    fun applyTheme(context: Context, views: RemoteViews) {
        val palette = colors(context)
        views.setInt(R.id.widget_root, "setBackgroundResource", if (isDark(context)) R.drawable.widget_bg_qf_surface_dark else R.drawable.widget_bg_qf_surface)
        listOf(R.id.widget_title, R.id.widget_primary, R.id.widget_primary_side).forEach { views.setTextColor(it, palette.primary) }
        listOf(R.id.widget_secondary, R.id.widget_meta).forEach { views.setTextColor(it, palette.secondary) }
        views.setTextColor(R.id.widget_header_trailing, palette.accent)
        views.setTextColor(R.id.widget_footer, palette.accent)
        views.setInt(R.id.widget_icon, "setBackgroundResource", if (isDark(context)) R.drawable.widget_icon_surface_dark else R.drawable.widget_icon_surface)
        views.setInt(R.id.widget_icon, "setBackgroundColor", Color.TRANSPARENT)
        views.setInt(R.id.widget_footer, "setBackgroundColor", Color.TRANSPARENT)
        // iOS 组件没有左侧彩条与图标底板；保留 id 兼容旧渲染入口，但彻底隐藏。
        views.setViewVisibility(R.id.widget_accent_strip, View.GONE)
        views.setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP, 13f)
        views.setTextViewTextSize(R.id.widget_header_trailing, TypedValue.COMPLEX_UNIT_SP, 11f)
        views.setTextViewTextSize(R.id.widget_secondary, TypedValue.COMPLEX_UNIT_SP, 12f)
        views.setTextViewTextSize(R.id.widget_meta, TypedValue.COMPLEX_UNIT_SP, 11f)
        views.setTextViewTextSize(R.id.widget_footer, TypedValue.COMPLEX_UNIT_SP, 12f)
    }

    fun setPill(views: RemoteViews, @IdRes id: Int, text: String?, color: Int) {
        views.setTextViewText(id, text.orEmpty())
        views.setTextColor(id, color)
    }

    fun setDots(views: RemoteViews, active: Int, max: Int, palette: ThemeColors) {
        val clamped = active.coerceIn(0, max.coerceAtLeast(0))
        val activeText = "● ".repeat(clamped).trim()
        val inactiveText = "● ".repeat((max - clamped).coerceAtLeast(0)).trim()
        views.setTextViewText(R.id.widget_dot_active, activeText)
        views.setTextViewText(R.id.widget_dot_inactive, inactiveText)
        views.setTextColor(R.id.widget_dot_active, palette.accent)
        views.setTextColor(R.id.widget_dot_inactive, palette.dotInactive)
        views.setViewVisibility(R.id.widget_dot_container, if (max > 0) android.view.View.VISIBLE else android.view.View.GONE)
    }

    fun setRing(views: RemoteViews, progress: Float, activeColor: Int, inactiveColor: Int = WidgetDesign.DOT_INACTIVE_LIGHT) {
        views.setImageViewBitmap(R.id.widget_ring, createRingBitmap(180, progress, activeColor, inactiveColor))
        views.setViewVisibility(R.id.widget_ring, android.view.View.VISIBLE)
    }

    fun hideRing(views: RemoteViews) {
        views.setViewVisibility(R.id.widget_ring, android.view.View.GONE)
    }

    private fun createRingBitmap(sizePx: Int, progress: Float, activeColor: Int, inactiveColor: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = (sizePx * 0.13f).roundToInt().toFloat()
        val rect = RectF(stroke / 2f, stroke / 2f, sizePx - stroke / 2f, sizePx - stroke / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = inactiveColor
        }
        canvas.drawArc(rect, -90f, 360f, false, paint)
        paint.color = activeColor
        canvas.drawArc(rect, -90f, 360f * com.toolbox.allinone.ui.animation.safeProgress(progress), false, paint)
        return bitmap
    }

    private fun isDark(context: Context): Boolean {
        val uiModeManager = context.getSystemService(UiModeManager::class.java)
        val night = uiModeManager?.nightMode
        return when (night) {
            UiModeManager.MODE_NIGHT_YES -> true
            UiModeManager.MODE_NIGHT_NO -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }
}
