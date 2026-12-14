package com.toolbox.reader.core

import android.content.Context

/**
 * 内置目录规则的运行时入口。
 *
 * 规则随模块 assets 分发（`reader/txt_toc_rules.json`），由 APK 合并后从应用 Context 读取；
 * 解析结果缓存一次，避免每本书都做一遍 JSON + 正则编译。
 */
object ReaderCore {
    @Volatile
    private var cachedRules: List<TocRule>? = null

    fun tocRules(context: Context): List<TocRule> {
        cachedRules?.let { return it }
        synchronized(this) {
            cachedRules?.let { return it }
            val json = runCatching {
                context.applicationContext.assets.open(ASSET_PATH).bufferedReader().use { it.readText() }
            }.getOrNull()
            val rules = json?.let { LegadoTocRules.parse(it) }.orEmpty()
            cachedRules = rules
            return rules
        }
    }

    /** 供单元测试/调试注入规则。 */
    fun overrideRules(rules: List<TocRule>?) {
        cachedRules = rules
    }

    private const val ASSET_PATH = "reader/txt_toc_rules.json"
}
