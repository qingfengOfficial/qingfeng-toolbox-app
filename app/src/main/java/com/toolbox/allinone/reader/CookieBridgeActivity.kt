package com.toolbox.allinone.reader

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 书源 Cookie 验证桥 Activity（与 Legado 书源注释「手动点击右上角 [√]」对齐）。
 *
 * 启动后加载验证页（如 https://www.qidian.com/all/），WebView 执行页面 JS 通过
 * 起点 WAF 挑战并写入 CookieManager；用户确认验证通过后点击右上角 [√]，
 * Activity 把当前域名的 cookie 写入 [QfCookieBridge]，供后续 java.ajax 使用。
 *
 * 同步等待通过静态 CountDownLatch 实现（单进程内可靠）：
 * awaitResult() 设置 latch → 启动 Activity → 用户点 √ → collectAndFinish()
 * countDown latch → awaitResult 返回。
 */
class CookieBridgeActivity : Activity() {

    private var webView: WebView? = null
    private var targetUrl: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetUrl = intent.getStringExtra(EXTRA_URL) ?: "https://www.qidian.com/"
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Cookie 验证"
        val autoConfirmMs = intent.getLongExtra(EXTRA_AUTO_CONFIRM_MS, 0L)
        buildUi(title)
        load(targetUrl)
        if (autoConfirmMs > 0) {
            // 自动确认模式：等待页面加载完成后自动收集 cookie 并关闭（无人值守）
            webView?.postDelayed({
                collectAndFinish()
            }, autoConfirmMs)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildUi(title: String) {
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
        }
        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    // 页面加载完成后即可收集 cookie（WAF 挑战通常在 onPageFinished 前已写入）
                }
            }
            webView = this
        }
        root.addView(wv)

        // 右上角 [√] 按钮
        val btn = TextView(this).apply {
            text = "√"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#FF2D55"))
            setPadding(24, 8, 24, 8)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = 80
                marginEnd = 24
            }
            setOnClickListener { collectAndFinish() }
        }
        root.addView(btn)

        val hint = TextView(this).apply {
            text = "$title ｜ 验证通过后点击右上角 [√]"
            textSize = 13f
            setTextColor(Color.parseColor("#555555"))
            setBackgroundColor(Color.parseColor("#66FFFFFF"))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP
                topMargin = 24
            }
        }
        root.addView(hint)

        setContentView(root)
    }

    private fun load(target: String) {
        // 清掉旧 cookie 保证重新挑战
        val cookieManager = CookieManager.getInstance()
        cookieManager.removeAllCookies(null)
        cookieManager.flush()
        webView?.loadUrl(target)
    }

    /** 收集当前域名 cookie → 写入 QfCookieBridge → countDown latch → 关闭 */
    private fun collectAndFinish() {
        val domain = runCatching {
            java.net.URI(targetUrl).host
        }.getOrDefault("").toString()
        val cookieManager = CookieManager.getInstance()
        val cookies = cookieManager.getCookie(targetUrl) ?: ""
        if (domain.isNotBlank() && cookies.isNotBlank()) {
            QfCookieBridge.put(domain, cookies)
            QfCookieBridge.put(domain.removePrefix("www."), cookies)
            ReaderLog.i("CookieBridge", "收集 cookie: $domain len=${cookies.length}")
            pendingDone = true
        } else {
            ReaderLog.w("CookieBridge", "未收集到 cookie: $domain")
            pendingDone = false
        }
        pendingLatch?.countDown()
        setResult(if (cookies.isNotBlank()) RESULT_OK else RESULT_NO_COOKIE)
        finish()
    }

    override fun onDestroy() {
        webView?.let {
            it.stopLoading()
            it.destroy()
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_URL = "extra_url"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_AUTO_CONFIRM_MS = "extra_auto_confirm_ms"
        const val RESULT_OK = Activity.RESULT_OK
        const val RESULT_NO_COOKIE = 2

        @Volatile
        private var pendingLatch: CountDownLatch? = null

        @Volatile
        private var pendingDone: Boolean = false

        /**
         * 同步启动验证桥并等待结果（供 JS 桥 startBrowserAwait 调用，可在非主线程调用）。
         * @return 是否成功获取到 cookie；超时或获取失败返回 false
         */
        fun awaitResult(context: Context, targetUrl: String, title: String, waitMs: Long = 90_000L): Boolean {
            pendingLatch = CountDownLatch(1)
            pendingDone = false
            val intent = Intent(context, CookieBridgeActivity::class.java).apply {
                putExtra(EXTRA_URL, targetUrl)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_AUTO_CONFIRM_MS, 0L) // 手动确认模式
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val latch = pendingLatch
            if (latch != null) {
                latch.await(waitMs, TimeUnit.MILLISECONDS)
            }
            return pendingDone
        }
    }
}