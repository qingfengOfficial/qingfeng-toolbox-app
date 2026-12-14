package com.toolbox.allinone.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 清风原生 RemoteViews 小组件基类。
 *
 * 设计原则：
 * - 小组件不再依赖 Glance/Compose 运行时。
 * - 业务数据仍由共享数据层提供；这里仅负责 AppWidget 生命周期 + RemoteViews 渲染。
 * - 每个实例按 AppWidgetId 读取独立配置。
 * - 数据读取允许 suspend，借助 goAsync 保证 Room 查询不阻塞主线程。
 */
abstract class QfAppWidgetProvider : AppWidgetProvider() {
    protected abstract suspend fun render(context: Context, appWidgetId: Int): android.widget.RemoteViews

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                appWidgetIds.forEach { appWidgetId ->
                    runCatching {
                        val rendered = render(context, appWidgetId)
                        val providerName = appWidgetManager.getAppWidgetInfo(appWidgetId)?.provider?.className
                        WidgetRenderEngine.applyInstanceRules(
                            context = context,
                            views = rendered,
                            appWidgetId = appWidgetId,
                            isOverview = providerName == OverviewWidgetReceiver::class.java.name,
                            isWeather = providerName == WeatherWidgetReceiver::class.java.name ||
                                providerName == TemperatureWidgetReceiver::class.java.name,
                            isMusic = providerName == MusicWidgetReceiver::class.java.name
                        )
                        appWidgetManager.updateAppWidget(appWidgetId, rendered)
                    }.onFailure { error ->
                        com.toolbox.allinone.core.AppLogger.e(context, "Widget", "render failed id=$appWidgetId", error)
                        runCatching {
                            appWidgetManager.updateAppWidget(appWidgetId, WidgetRenderEngine.unified(context, appWidgetId, "home").apply {
                                WidgetRenderEngine.theme(this, "ios", context)
                                WidgetRenderEngine.header(this, "清风工具箱", com.toolbox.allinone.R.drawable.ic_widget_overview)
                                WidgetRenderEngine.primary(this, "小组件", 24f)
                                WidgetRenderEngine.secondary(this, "数据加载失败，点击打开应用刷新")
                                WidgetRenderEngine.meta(this, "清风工具箱")
                                WidgetRenderEngine.footer(this, "打开应用 ›")
                            })
                        }
                    }
                }
            } finally {
                scope.cancel()
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetConfigStore.removeAll(context, appWidgetIds)
        super.onDeleted(context, appWidgetIds)
    }
}
