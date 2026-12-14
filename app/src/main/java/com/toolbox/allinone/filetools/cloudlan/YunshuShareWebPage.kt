package com.toolbox.allinone.filetools.cloudlan

import android.content.Context
import org.json.JSONObject

/**
 * 云枢 YUNSHU 网盘页面的适配层。
 *
 * 原始页面是完整的「纸本档案」网盘前端（577 KB，单文件、无 CDN 依赖）。它自带的增强层会
 * 在 `window.YUNSHU_BOOT.publicMode` 为真时把后端地址设为 `location.origin`，然后请求
 * `/files`、`/files/<id>/content`；本适配层做三件事：
 *  1. 从 assets 读页面；读不到时回落到旧的 CloudLanWebPage；
 *  2. 注入 boot 脚本，把页面切到只读公开模式；
 *  3. 打一个 fetch 补丁，把地址栏里的访问码 `?t=` 自动附加到同源请求，页面本身不用改。
 */
internal object YunshuShareWebPage {
    private const val ASSET_PATH = "cloudshare/index.html"

    fun render(context: Context, token: String): String {
        val page = runCatching {
            context.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull().orEmpty()
        if (page.isBlank()) return CloudLanWebPage.render()
        return inject(page, token)
    }

    private fun inject(page: String, token: String): String {
        val boot = JSONObject()
            .put("publicMode", true)
            .put("readOnly", true)
            .put("version", 1)
            .put("name", "清风云枢 · 网盘分享")
            .put("publicName", "清风云枢 · 只读分享")
        // quote 不会转义 "</script>"，访问码里若出现该串会提前闭合脚本块。
        val tokenLiteral = JSONObject.quote(token).replace("<", "\\u003c")
        val script = """
<script>
window.YUNSHU_BOOT = $boot;
(function(){
  var t = $tokenLiteral;
  if (!t) { try { t = new URLSearchParams(location.search).get('t') || ''; } catch (e) {} }
  // 只读共享：隐藏页面上的上传 / 新建 / 删除 / 移动入口，避免用户点了才收到 405。
  function applyReadOnlyStyle(){
    try {
      if (!document.head) return false;
      if (document.getElementById('qfReadOnlyStyle')) return true;
      var style = document.createElement('style');
      style.id = 'qfReadOnlyStyle';
      style.textContent = '#uploadBtn,[data-act="upload"],[data-act="newfolder"],[data-act="import"],[data-act="move"],[data-act="delete"],[data-act="rename"],[data-act="cut"],[data-act="paste"],[data-act="restore"],[data-act="emptytrash"],[data-act="purge"],[data-act="share"],[data-view="share"],[data-view="recent"],[data-view="trash"],[data-view="star"],.nav-group[aria-label="标签"],.storage,.drop-mask,#dropMask{display:none!important}';
      document.head.appendChild(style);
      // 手机浏览器顶栏跟随纸本底色，避免默认白/黑条割裂页面。
      if (!document.querySelector('meta[name="theme-color"]')) {
        var theme = document.createElement('meta');
        theme.name = 'theme-color';
        theme.content = '#faf6ed';
        document.head.appendChild(theme);
      }
      return true;
    } catch (e) { return false; }
  }
  if (!applyReadOnlyStyle()) {
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', applyReadOnlyStyle);
    else applyReadOnlyStyle();
  }
  var qfCount = -1;
  function noticeText(){
    return qfCount >= 0 ? ('只读分享 · 共 ' + qfCount + ' 项 · 仅可浏览与下载') : '只读分享 · 仅可浏览与下载';
  }
  function fixNotice(){
    var n = document.querySelector('#publicNotice span');
    if (n && n.textContent !== noticeText()) n.textContent = noticeText();
  }
  var noticeTimer = setInterval(fixNotice, 600);
  if (typeof MutationObserver !== 'undefined') {
    try { new MutationObserver(fixNotice).observe(document.documentElement, { childList: true, subtree: true }); } catch (e) {}
  }
  setTimeout(function(){ clearInterval(noticeTimer); }, 30000);
  var raw = window.fetch;
  setTimeout(function(){
    try {
      raw.call(window, '/files?t=' + encodeURIComponent(t), { headers: { Authorization: 'Bearer ' + t } })
        .then(function(r){ return r.ok ? r.json() : null; })
        .then(function(list){ if (list && list.length != null) qfCount = list.length; fixNotice(); })
        .catch(function(){});
    } catch (e) {}
  }, 900);

  window.fetch = function(input, init){
    try {
      if (!t) return raw.call(this, input, init);
      var isReq = typeof Request !== 'undefined' && input instanceof Request;
      var url = isReq ? input.url : (typeof input === 'string' ? input : (input && input.url));
      if (!url) return raw.call(this, input, init);
      // 相对地址（/me、/files）也要补访问码；用 URL 解析后比 protocol+host，避免 host.evil 这种前缀伪装。
      var u = new URL(url, location.href);
      if (u.protocol !== location.protocol || u.host !== location.host) return raw.call(this, input, init);
      if (!u.searchParams.get('token') && !u.searchParams.get('t')) u.searchParams.set('t', t);
      if (isReq) {
        // 带 body 的 Request 重建会消费已读流（TypeError），这类请求不接管，交给页面原逻辑；
        // GET/HEAD 无 body，可以安全改写成带访问码的 URL。
        if (input.method === 'GET' || input.method === 'HEAD') {
          return raw.call(this, u.toString(), {
            method: input.method, headers: input.headers, credentials: input.credentials,
            cache: input.cache, redirect: input.redirect, referrer: input.referrer
          });
        }
        return raw.call(this, input, init);
      }
      return raw.call(this, u.toString(), Object.assign({}, init || {}));
    } catch (e) {}
    return raw.call(this, input, init);
  };
})();
</script>
"""
        // 必须紧跟 <head> 起始标签：页面里更早的脚本会读 window.YUNSHU_BOOT，
        // 插到 </head> 前就太晚了，publicMode 与 fetch 补丁都会失效。
        val headOpen = Regex("<head[^>]*>", RegexOption.IGNORE_CASE).find(page)
        return if (headOpen != null) {
            val insertAt = headOpen.range.last + 1
            page.substring(0, insertAt) + script + page.substring(insertAt)
        } else {
            script + page
        }
    }
}
