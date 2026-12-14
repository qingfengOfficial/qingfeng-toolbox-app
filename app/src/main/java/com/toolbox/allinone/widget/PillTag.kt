package com.toolbox.allinone.widget

import android.widget.RemoteViews
import androidx.annotation.IdRes

object PillTag {
    fun render(views: RemoteViews, @IdRes id: Int, text: String, color: Int) {
        WidgetComponents.setPill(views, id, text, color)
    }
}
