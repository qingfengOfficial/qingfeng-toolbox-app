package com.toolbox.allinone.filetools.cloudlan

import android.content.Context
import org.json.JSONObject

/**
 * 云枢 YUNSHU 网盘页面的适配层。
 *
 * 原始页面是完整的「纸本档案」网盘前端（当前约 1.59 MB，单文件、无 CDN 依赖，含 E20–E83 模块）。
 * 它自带的增强层会在 `window.YUNSHU_BOOT.publicMode` 为真时把后端地址设为 `location.origin`，
 * 然后请求 `/files`、`/files/<id>/content`、`/files/<id>/preview`、`/search` 等只读接口；本适配层：
 *  1. 从 assets 读页面；读不到时回落到旧的 CloudLanWebPage；
 *  2. 注入 boot 脚本，把页面切到只读公开模式，并隐藏新版里所有写入 / 标签 / 分享 / 版本入口；
 *  3. 打一个 fetch 补丁，把地址栏里的访问码 `?t=` 自动附加到同源请求，页面本身不用改；
 *  4. 用捕获阶段点击/键盘/拖放拦截兜底，保证只读分享不能触发新建、上传、改名、收藏等写操作。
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
  // 只读共享：隐藏页面上的上传 / 新建 / 删除 / 移动 / 收藏 / 分享 / 标签 / 版本入口，避免用户点了才收到 405。
  // 新版 E61/E62 的只读逻辑只认 viewer 角色，publicMode 下不会自动启用，所以这里同时补样式与事件兜底。
  var HIDE = '#newFolderBtn,#newDocBtn,#uploadBtn,#uploadFolderBtn,#e142FolderDlg,[data-e142-act],[data-act="upload"],[data-act="uploadfolder"],[data-act="newfolder"],[data-act="import"],[data-act="move"],[data-act="delete"],[data-act="rename"],[data-act="cut"],[data-act="copy"],[data-act="paste"],[data-act="restore"],[data-act="emptytrash"],[data-act="purge"],[data-act="share"],[data-act="star"],[data-qa="share"],[data-qa="star"],[data-qa="move"],[data-tagpick],[data-e62-dtag-add],[data-e62-dtag-remove],[data-e62-dtag-save],[data-e62-dup-clean],[data-e62-dup-trash],[data-e62-pick-action],[data-e62-tag-color],[data-e62-tag-del],[data-e62-tag-manage],[data-e62-tag-pick],[data-e62-ver-act],[data-e62-sheet-act],[data-e62-st-prune],[data-view="share"],[data-view="recent"],[data-view="trash"],[data-view="star"],#drawerEdit,#e64Editor,#drawerQA [data-qa="share"],#drawerQA [data-qa="star"],#drawerQA [data-qa="move"]';
  var READONLY_CSS = HIDE + ',.nav-group[aria-label="标签"],.storage,.drop-mask,#dropMask,.dropzone,#dropzone,#queue,#tabbar,#e62TagBar,#e62TagPicker,#e62TagManager,#e62SwipeSheet,#drawerTags,#drawerShare,#drawerEdit,#e64Editor,#e61DrawerTabs,#e61ReadOnly,.drawer-sec,#e61ShareSec,#e55SideCmd,#e55Cmdk,#e30DownloadToggle,#e30DownloadPanel,.tag-picker,#selectionBar [data-act="share"],#selectionBar [data-act="move"],#selectionBar [data-act="rename"],#selectionBar [data-act="star"],#selectionBar [data-act="delete"],#drawerPanel [data-p="shareSave"],#drawerPanel [data-p="rn-apply"],#drawerPanel [data-p="moveConfirm"],#ctx [data-act="upload"],#ctx [data-act="newfolder"],#ctx [data-act="paste"],#ctx [data-act="rename"],#ctx [data-act="move"],#ctx [data-act="star"],#ctx [data-act="share"],#ctx [data-act="delete"]{display:none!important}';
  function applyReadOnlyStyle(){
    try {
      if (!document.head) return false;
      if (document.getElementById('qfReadOnlyStyle')) return true;
      var style = document.createElement('style');
      style.id = 'qfReadOnlyStyle';
      style.textContent = READONLY_CSS;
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
  document.addEventListener('click', function(e){
    try {
      var hit = e.target && e.target.closest && e.target.closest(HIDE);
      if (!hit) return;
      e.preventDefault(); e.stopImmediatePropagation();
      try { if (typeof window.toast === 'function') window.toast('只读分享仅支持浏览与下载'); } catch (err) {}
    } catch (err) {}
  }, true);
  document.addEventListener('keydown', function(e){
    var t = e.target;
    if (t && t.matches && t.matches('input,textarea,select,[contenteditable]')) return;
    var k = String(e.key || '');
    if (k === 'Delete' || k === 'Backspace' || k === 'F2' || ((e.ctrlKey || e.metaKey) && (k.toLowerCase() === 'v' || k.toLowerCase() === 'x'))){
      e.preventDefault(); e.stopImmediatePropagation();
    }
  }, true);
  window.addEventListener('drop', function(e){ e.preventDefault(); e.stopImmediatePropagation(); }, true);
  window.addEventListener('paste', function(e){
    var t = e.target;
    if (t && t.matches && t.matches('input,textarea,select,[contenteditable]')) return;
    e.preventDefault(); e.stopImmediatePropagation();
  }, true);
  // 旧版 E9 自带的手机左滑删除 / 右滑收藏不识别只读模式；在捕获阶段拦住行上的触摸手势，普通点击不受影响。
  ['touchstart', 'touchmove', 'touchend', 'touchcancel'].forEach(function(type){
    document.addEventListener(type, function(e){
      var t = e.target;
      if (t && t.closest && t.closest('#list .row')) e.stopImmediatePropagation();
    }, { capture: true, passive: true });
  });
  var qfCount = -1;
  function noticeText(){
    return qfCount >= 0 ? ('只读分享 · 共 ' + qfCount + ' 项 · 仅可浏览与下载') : '只读分享 · 仅可浏览与下载';
  }
  function ensureReadOnlyClass(){
    try {
      if (document.body && !document.body.classList.contains('ys-readonly')) document.body.classList.add('ys-readonly');
    } catch (e) {}
  }
  function fixNotice(){
    ensureReadOnlyClass();
    var n = document.querySelector('#publicNotice span');
    if (n && n.textContent !== noticeText()) n.textContent = noticeText();
  }
  var noticeTimer = setInterval(fixNotice, 600);
  if (typeof MutationObserver !== 'undefined') {
    try { new MutationObserver(fixNotice).observe(document.documentElement, { childList: true, subtree: true }); } catch (e) {}
    try { new MutationObserver(ensureReadOnlyClass).observe(document.documentElement, { attributes: true, subtree: true, attributeFilter: ['class'] }); } catch (e) {}
  }
  setTimeout(function(){ clearInterval(noticeTimer); }, 30000);
  // 新版 E30 把下载按钮改走 POST /downloads 后台任务队列；只读分享没有队列，恢复为直接下载。
  function directDownloadUrl(id){
    return '/files/' + encodeURIComponent(id) + '/content?download=1&t=' + encodeURIComponent(t);
  }
  function qfDirectDownload(id){
    var item = null;
    try { item = byId(id); } catch (e) {}
    if (!item) return false;
    if (item.kind === 'folder') {
      try { if (typeof window.toast === 'function') window.toast('只读分享不支持文件夹打包下载，请进入文件夹逐个下载'); } catch (e) {}
      return true;
    }
    try {
      var a = document.createElement('a');
      a.href = directDownloadUrl(id);
      a.download = item.name || 'download';
      a.rel = 'noopener';
      document.body.appendChild(a);
      a.click();
      a.remove();
    } catch (e) {}
    return true;
  }
  function installDirectDownload(){
    try {
      window.e10Download = qfDirectDownload;
      window.e11Download = function(ids){
        var list = [];
        (ids || []).forEach(function(id){ try { var x = byId(id); if (x) list.push(x); } catch (e) {} });
        if (!list.length) return;
        var files = list.filter(function(x){ return x.kind !== 'folder'; });
        if (!files.length) {
          try { if (typeof window.toast === 'function') window.toast('只读分享不支持文件夹打包下载，请进入文件夹逐个下载'); } catch (e) {}
          return;
        }
        files.forEach(function(x, i){ setTimeout(function(){ qfDirectDownload(x.id); }, i * 350); });
        try { if (typeof window.toast === 'function') window.toast('开始下载 ' + files.length + ' 个文件'); } catch (e) {}
      };
    } catch (e) {}
  }
  installDirectDownload();
  window.addEventListener('load', function(){ setTimeout(installDirectDownload, 0); });
  setTimeout(installDirectDownload, 1200);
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
