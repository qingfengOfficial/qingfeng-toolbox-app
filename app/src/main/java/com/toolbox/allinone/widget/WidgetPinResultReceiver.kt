package com.toolbox.allinone.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Applies the appearance chosen in Widget Center after the launcher confirms a pin request. */
class WidgetPinResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val received = intent ?: return
        if (received.action != ACTION_PINNED) return
        val widgetId = received.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val manager = AppWidgetManager.getInstance(context)
        val actualProvider = manager.getAppWidgetInfo(widgetId)?.provider ?: return
        val expectedProvider = received.getStringExtra(EXTRA_PROVIDER).orEmpty()
        if (actualProvider.packageName != context.packageName || actualProvider.className != expectedProvider) return
        if (!isSupportedProvider(expectedProvider)) return

        val style = WidgetConfigStore.normalizeStyle(received.getStringExtra(EXTRA_STYLE))
        val theme = WidgetConfigStore.normalizeTheme(received.getStringExtra(EXTRA_THEME))
        WidgetConfigStore.saveAppearance(context, widgetId, style, theme)
        WidgetRefresh.update(context, widgetId)
    }

    private fun isSupportedProvider(provider: String): Boolean = provider in setOf(
        OverviewWidgetReceiver::class.java.name,
        WeatherWidgetReceiver::class.java.name,
        ClockWidgetReceiver::class.java.name,
        MemoWidgetReceiver::class.java.name,
        StepWidgetReceiver::class.java.name,
        InfraredWidgetReceiver::class.java.name,
        ConvertWidgetReceiver::class.java.name,
        BatteryWidgetReceiver::class.java.name,
        ExerciseWidgetReceiver::class.java.name,
        TemperatureWidgetReceiver::class.java.name,
        CalculatorWidgetReceiver::class.java.name,
        HealthWidgetReceiver::class.java.name,
        ToolsWidgetReceiver::class.java.name,
        FileWidgetReceiver::class.java.name,
        DocumentWidgetReceiver::class.java.name,
        FileTransferWidgetReceiver::class.java.name,
        MusicWidgetReceiver::class.java.name
    )

    companion object {
        const val ACTION_PINNED = "com.toolbox.allinone.widget.PINNED"
        const val EXTRA_STYLE = "widget_pin_style"
        const val EXTRA_THEME = "widget_pin_theme"
        const val EXTRA_PROVIDER = "widget_pin_provider"
    }
}
