package com.toolbox.allinone.ui

import android.content.Context
import com.toolbox.allinone.domain.RecentOperationManager
import com.toolbox.allinone.ui.screens.toolItems

private const val PREFS = "toolbox_prefs"
private const val RECENT_KEY = "recent_tools"

/**
 * 旧入口别名 → 真实注册路由。
 *
 * 工具表里的「音乐播放器 / 小说阅读 / 视频播放器」用的是历史 route
 * （tool_music / tool_reader / tool_video），而 NavHost 只注册了新页面。
 * 首页和工具中心各自写过 when 分支兜底，工具索引与合集页没有，
 * 一旦从这些地方点到旧 route 就会抛 "destination not found"。
 * 统一收在这里，新页面只认这一份映射。
 */
fun resolveToolDestination(route: String): String = when (route) {
    "tool_music" -> QfRoutes.MUSIC_LIBRARY
    "tool_reader" -> QfRoutes.READER_HUB
    "tool_video" -> QfRoutes.VIDEO_CENTER
    else -> route
}

fun recordToolUsage(context: Context, route: String) {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val current = prefs.getStringSet(RECENT_KEY, emptySet())?.toMutableList() ?: mutableListOf()
    current.remove(route)
    current.add(0, route)
    prefs.edit().putStringSet(RECENT_KEY, current.take(8).toSet()).apply()
    // Keep a deterministic order alongside SharedPreferences' unordered StringSet.
    prefs.edit().putString("recent_tools_order", current.take(8).joinToString("|")).apply()
    val tool = toolItems.firstOrNull { it.route == route }
    RecentOperationManager.record(
        context = context,
        toolName = tool?.name ?: route,
        action = "打开工具",
        detail = tool?.description ?: "进入工具工作区",
        route = route
    )
}

fun recentToolRoutes(context: Context): List<String> {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    return prefs.getString("recent_tools_order", "")
        ?.split('|')
        ?.filter { it.isNotBlank() }
        ?.distinct()
        ?.take(8)
        ?: emptyList()
}
