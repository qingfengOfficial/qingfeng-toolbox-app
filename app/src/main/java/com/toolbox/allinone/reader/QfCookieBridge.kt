package com.toolbox.allinone.reader

import java.util.concurrent.ConcurrentHashMap

/**
 * 书源 WebView 验证 Cookie 桥（内存态，按域名隔离）。
 *
 * 起点等站点用 JS 挑战型 WAF（x-waf + probe.js），纯 HTTP 无法通过；
 * 必须由真实 WebView 执行页面 JS 生成合法 cookie。
 * CookieBridgeActivity 加载验证页 → 用户点 √ → 把 CookieManager 的 cookie
 * 写入本桥；后续 java.ajax() 通过 AnalyzeUrl.setCookie 优先生成本桥的 cookie，
 * 使搜索请求带上验证通过后的 cookie，闭环成立。
 */
object QfCookieBridge {
    private val cookies = ConcurrentHashMap<String, String>()

    fun put(domain: String, cookie: String) {
        if (domain.isBlank() || cookie.isBlank()) return
        cookies[domain] = cookie
    }

    fun get(domain: String): String? = cookies[domain]

    fun remove(domain: String) {
        cookies.remove(domain)
    }

    fun clear() = cookies.clear()
}