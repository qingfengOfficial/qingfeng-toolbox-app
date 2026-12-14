package com.toolbox.allinone.widget

import android.content.Context
import android.widget.RemoteViews

object CircularProgressBar {
    fun render(context: Context, views: RemoteViews, progress: Float, activeColor: Int = WidgetDesign.ACCENT_LIGHT) {
        val palette = WidgetComponents.colors(context)
        WidgetComponents.setRing(views, progress, if (activeColor == WidgetDesign.ACCENT_LIGHT) palette.accent else activeColor, palette.dotInactive)
    }
}
