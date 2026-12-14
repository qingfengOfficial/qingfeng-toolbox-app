package com.toolbox.allinone.widget

import android.content.Context
import android.widget.RemoteViews

object DotProgressBar {
    fun render(context: Context, views: RemoteViews, current: Int, max: Int = 10) {
        WidgetComponents.setDots(views, current, max, WidgetComponents.colors(context))
    }
}
