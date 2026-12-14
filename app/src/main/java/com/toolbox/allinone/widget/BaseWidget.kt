package com.toolbox.allinone.widget

import android.content.Context
import android.widget.RemoteViews

/** 所有清风 RemoteViews 小组件的统一容器皮肤入口。 */
object BaseWidget {
    fun apply(context: Context, views: RemoteViews, theme: String = "ios") {
        WidgetComponents.applyTheme(context, views)
        val dark = WidgetComponents.colors(context).surface == WidgetDesign.SURFACE_DARK
        val background = when (theme) {
            "gradient" -> if (dark) com.toolbox.allinone.R.drawable.widget_bg_qf_surface_dark else com.toolbox.allinone.R.drawable.widget_bg_gradient_unified
            "frosted" -> com.toolbox.allinone.R.drawable.widget_bg_frosted
            "aurora" -> if (dark) com.toolbox.allinone.R.drawable.widget_bg_aurora_dark else com.toolbox.allinone.R.drawable.widget_bg_aurora
            "crystal" -> if (dark) com.toolbox.allinone.R.drawable.widget_bg_crystal_dark else com.toolbox.allinone.R.drawable.widget_bg_crystal
            "ios", "glass", "white" -> if (dark) com.toolbox.allinone.R.drawable.widget_bg_ios_dark else com.toolbox.allinone.R.drawable.widget_bg_ios_light
            else -> if (dark) com.toolbox.allinone.R.drawable.widget_bg_ios_dark else com.toolbox.allinone.R.drawable.widget_bg_ios_light
        }
        views.setInt(com.toolbox.allinone.R.id.widget_root, "setBackgroundResource", background)
    }
}
