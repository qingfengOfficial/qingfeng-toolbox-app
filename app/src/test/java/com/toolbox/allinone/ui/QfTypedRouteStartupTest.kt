package com.toolbox.allinone.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R142 启动回归测试：在纯 JVM 单元测试里真实触发 QfTypedRoute 伴生对象与 all 列表初始化。
 *
 * R140 的 release 闪退是 QfTypedRoute.<clinit> 在静态初始化阶段急切构造 data object 引发的
 * ExceptionInInitializerError；这个测试能直接在构建机上复现同类初始化错误，而不需要真机。
 */
class QfTypedRouteStartupTest {

    @Test
    fun companionAndAllInitializeWithoutClassInitializerError() {
        assertEquals("home", QfTypedRoute.Home.route)
        val all = QfTypedRoute.all
        assertTrue("路由表数量异常：${all.size}", all.size >= 130)
        val duplicates = all.groupBy { it.route }.filterValues { it.size > 1 }
        assertTrue("存在重复路由：$duplicates", duplicates.isEmpty())
    }

    @Test
    fun widgetCenterIsReachableFromLegacyRoute() {
        assertTrue(QfTypedRoute.all.any { it === QfTypedRoute.WidgetCenter })
        assertEquals(QfTypedRoute.WidgetCenter, QfTypedRoute.fromLegacy("widget_center"))
        assertNotNull(QfTypedRoute.fromLegacy("widget_center"))
    }

    @Test
    fun legacyHealthAndDeviceMapToCanonicalToolRoutes() {
        assertEquals(QfTypedRoute.ToolHealth, QfTypedRoute.fromLegacy("tool_health"))
        assertEquals(QfTypedRoute.ToolHealth, QfTypedRoute.fromScreen(Screen.Health))
        assertEquals(QfTypedRoute.ToolDevice, QfTypedRoute.fromLegacy("tool_device"))
        assertEquals(QfTypedRoute.ToolDevice, QfTypedRoute.fromScreen(Screen.Device))
    }

    @Test
    fun toolHubStaticRoutesAndParameterizedRoutesResolve() {
        assertEquals(QfTypedRoute.ToolHubTime, QfTypedRoute.fromLegacy("tool_hub/time"))
        assertEquals(QfTypedRoute.ToolHub("custom_hub"), QfTypedRoute.fromLegacy("tool_hub/custom_hub"))
        assertEquals(QfTypedRoute.LifeTool("period"), QfTypedRoute.fromLegacy("life_tool/period"))
        assertEquals(QfTypedRoute.MusicAlbum("42"), QfTypedRoute.fromLegacy("music_album/42"))
    }
}