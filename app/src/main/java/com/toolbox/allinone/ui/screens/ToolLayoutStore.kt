package com.toolbox.allinone.ui.screens

import android.content.Context
import com.toolbox.allinone.core.storage.safeString
import org.json.JSONArray

/**
 * 工具布局（移植 参考实现 工具箱的工具管理思路）：
 * - 顺序：用户拖动后的顺序，新工具自动排在末尾；
 * - 隐藏：只影响首页 / 工具中心 / 索引，不影响全局搜索与快捷方式；
 * - 快捷入口：首页那 8 个格子由用户自己决定，存 route 列表。
 *
 * 全部塞在 toolbox_prefs 里，不引数据库：三个 key 都是 JSON 数组字符串。
 */
object ToolLayoutStore {

    private const val PREFS = "toolbox_prefs"
    private const val KEY_ORDER = "tool_layout_order"
    private const val KEY_HIDDEN = "tool_layout_hidden"
    private const val KEY_QUICK = "quick_tool_routes"

    const val QUICK_LIMIT = 8

    /** 首次启动时的八个默认快捷入口，和旧版首页保持一致。 */
    val DEFAULT_QUICK = listOf(
        "tool_calc", "file_tools", "tool_reader", "tool_music",
        "calendar", "tool_memo", "clock", "life_tools"
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun readArray(context: Context, key: String): List<String> {
        val raw = prefs(context).safeString(key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optString(index).takeIf { it.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeArray(context: Context, key: String, values: List<String>) {
        val array = JSONArray()
        values.distinct().forEach { array.put(it) }
        prefs(context).edit().putString(key, array.toString()).apply()
    }

    /** 全部候选工具（一级入口）的默认顺序。 */
    fun candidates(all: List<ToolItem> = toolItems): List<ToolItem> =
        all.filterNot { it.hiddenInGrid }

    /** 按用户顺序排好的全部候选工具，包含已隐藏的。 */
    fun ordered(context: Context, all: List<ToolItem> = toolItems): List<ToolItem> {
        val candidates = candidates(all)
        val byRoute = candidates.associateBy { it.route }
        val stored = readArray(context, KEY_ORDER)
        val result = ArrayList<ToolItem>(candidates.size)
        stored.forEach { route -> byRoute[route]?.let { result.add(it) } }
        candidates.forEach { tool -> if (result.none { it.route == tool.route }) result.add(tool) }
        return result
    }

    fun hiddenRoutes(context: Context): Set<String> = readArray(context, KEY_HIDDEN).toSet()

    /** 首页 / 工具中心真正铺出来的工具：有序、去隐藏。 */
    fun visible(context: Context, all: List<ToolItem> = toolItems): List<ToolItem> {
        val hidden = hiddenRoutes(context)
        return ordered(context, all).filterNot { it.route in hidden }
    }

    fun isHidden(context: Context, route: String): Boolean = route in hiddenRoutes(context)

    fun setHidden(context: Context, route: String, hidden: Boolean) {
        val next = hiddenRoutes(context).toMutableSet()
        if (hidden) next.add(route) else next.remove(route)
        writeArray(context, KEY_HIDDEN, next.toList())
    }

    /**
     * 在「已显示」列表里上移 / 下移一位。
     * 隐藏项统一排到末尾：这样下次恢复显示时不会插进用户刚排好的顺序中间。
     */
    fun move(context: Context, route: String, delta: Int, all: List<ToolItem> = toolItems): Boolean {
        val visible = visible(context, all)
        val index = visible.indexOfFirst { it.route == route }
        if (index < 0) return false
        return moveTo(context, route, index + delta, all)
    }

    /**
     * 把「已显示」里的某工具挪到目标下标（拖拽排序用）。
     * 隐藏项仍统一接在末尾；目标越界会被夹到首尾。
     */
    fun moveTo(context: Context, route: String, targetIndex: Int, all: List<ToolItem> = toolItems): Boolean {
        val visible = visible(context, all)
        val index = visible.indexOfFirst { it.route == route }
        if (index < 0) return false
        val target = targetIndex.coerceIn(0, visible.lastIndex)
        if (target == index) return false

        val reordered = visible.toMutableList().apply { add(target, removeAt(index)) }
        val hidden = ordered(context, all).filter { isHidden(context, it.route) }.map { it.route }
        writeArray(context, KEY_ORDER, reordered.map { it.route } + hidden)
        return true
    }

    fun resetLayout(context: Context) {
        prefs(context).edit().remove(KEY_ORDER).remove(KEY_HIDDEN).apply()
    }

    // ---- 快捷入口 ----

    /** 没存过返回默认 8 个；存过空数组则尊重「一个都不要」。 */
    fun quickRoutes(context: Context): List<String> {
        val raw = prefs(context).safeString(KEY_QUICK, null) ?: return DEFAULT_QUICK
        // 快捷入口的合法范围是全部 toolItems（含归并入口里的 hiddenInGrid 二级页）：
        // 默认快捷里的 clock / tool_reader 本身就在归并层内，不能按一级候选列表过滤掉。
        val known = toolItems.map { it.route }.toSet()
        return readArray(context, KEY_QUICK)
            .filter { it in known }
            .distinct()
            .take(QUICK_LIMIT)
    }

    fun quickTools(context: Context): List<ToolItem> {
        // 这里必须用全量 toolItems：归并入口把「时钟 / 小说阅读」等二级页设成 hiddenInGrid，
        // 但它们仍是真实页面，用户自己挑的快捷格子不能因为合并而从首页消失。
        // 同时「隐藏」只作用于首页 / 工具中心 / 索引网格，不影响用户已选中的快捷入口，
        // 否则快捷设置里显示 8/8、首页实际只画 7 个，切换开关后的计数也会对不上。
        val byRoute = toolItems.associateBy { it.route }
        return quickRoutes(context).mapNotNull { byRoute[it] }
    }

    fun setQuickRoutes(context: Context, routes: List<String>) {
        writeArray(context, KEY_QUICK, routes.distinct().take(QUICK_LIMIT))
    }

    /**
     * R63：在首页快捷入口里把某个工具前移/后移 [delta] 位（两位以内一次性交换），
     * 返回是否发生了顺序变化。尚未保存过时基于默认 8 项排列。
     */
    fun moveQuick(context: Context, route: String, delta: Int): Boolean {
        if (delta == 0) return false
        val current = quickRoutes(context).toMutableList()
        val index = current.indexOf(route)
        if (index < 0) return false
        val target = (index + delta).coerceIn(0, current.lastIndex)
        if (target == index) return false
        current.add(target, current.removeAt(index))
        setQuickRoutes(context, current)
        return true
    }

    fun toggleQuick(context: Context, route: String): Boolean {
        val current = quickRoutes(context).toMutableList()
        val removed = current.remove(route)
        if (!removed && current.size >= QUICK_LIMIT) return false
        if (!removed) current.add(route)
        setQuickRoutes(context, current)
        return true
    }

    fun resetQuick(context: Context) {
        writeArray(context, KEY_QUICK, DEFAULT_QUICK)
    }
}
