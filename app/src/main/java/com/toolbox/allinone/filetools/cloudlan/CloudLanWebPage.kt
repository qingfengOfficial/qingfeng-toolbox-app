package com.toolbox.allinone.filetools.cloudlan

/**
 * 云枢局域网共享的浏览器页面。
 *
 * 设计约束：
 *  - 单文件、零外部依赖（不引 CDN），断网的局域网环境也能正常渲染；
 *  - 不用 ES Module / 箭头函数以外的现代语法，兼容 Android 7 起的老 WebView 与老手机浏览器；
 *  - 访问码从地址栏 `?t=` 读取，页面内可重新输入，避免复制链接丢参数后无法访问。
 */
internal object CloudLanWebPage {

    fun render(): String = PAGE

    private val PAGE: String = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="color-scheme" content="dark light">
<title>清风云枢 · 局域网共享</title>
<style>
:root{--bg:#0f1216;--card:#181d24;--line:#2a323d;--text:#e6edf3;--sub:#8b98a8;--accent:#00a5b1;--danger:#e5534b}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,"PingFang SC","Microsoft YaHei",sans-serif}
header{position:sticky;top:0;background:rgba(15,18,22,.92);backdrop-filter:blur(8px);border-bottom:1px solid var(--line);padding:14px 16px;z-index:2}
h1{margin:0;font-size:16px;font-weight:600;letter-spacing:.3px}
.sub{margin-top:4px;font-size:12px;color:var(--sub)}
.crumbs{display:flex;flex-wrap:wrap;gap:6px;margin:10px 16px 0;font-size:12px;color:var(--sub)}
.crumbs a{color:var(--accent);text-decoration:none}
main{padding:12px 12px 40px}
.item{display:flex;align-items:center;gap:12px;padding:12px;border:1px solid var(--line);border-radius:12px;background:var(--card);margin-bottom:8px;text-decoration:none;color:var(--text)}
.item:active{background:#1f262f}
.icon{width:34px;height:34px;border-radius:9px;display:flex;align-items:center;justify-content:center;font-size:16px;background:#202934;flex:0 0 auto}
.name{flex:1;min-width:0;font-size:14px;word-break:break-all}
.meta{font-size:11px;color:var(--sub);margin-top:2px}
.chev{color:var(--sub);font-size:13px}
.empty,.tip{text-align:center;color:var(--sub);font-size:13px;padding:40px 16px;line-height:1.7}
.err{color:var(--danger)}
input[type=text]{width:100%;padding:11px 12px;border-radius:10px;border:1px solid var(--line);background:#131820;color:var(--text);font-size:14px;margin:8px 0}
button{width:100%;padding:11px;border-radius:10px;border:0;background:var(--accent);color:#04181a;font-weight:600;font-size:14px}
.card{border:1px solid var(--line);background:var(--card);border-radius:14px;padding:16px;margin:0 16px}
footer{text-align:center;color:var(--sub);font-size:11px;padding:20px 16px 30px}
</style>
</head>
<body>
<header>
  <h1>清风云枢 · 局域网共享</h1>
  <div class="sub" id="sub">只读访问 · 同一 Wi-Fi 下可用</div>
</header>
<div class="crumbs" id="crumbs"></div>
<main id="list"><div class="tip">正在加载…</div></main>
<footer>由清风工具箱提供 · 局域网点对点传输，不经服务器</footer>
<script>
(function () {
  var qs = new URLSearchParams(location.search);
  var token = qs.get('t') || qs.get('token') || '';
  var stack = [];
  var rootKey = '';

  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c];
    });
  }
  function size(n) {
    if (n == null || n < 0) return '';
    var u = ['B','KB','MB','GB','TB'], i = 0, v = n;
    while (v >= 1024 && i < u.length - 1) { v = v / 1024; i++; }
    return (i === 0 ? v : v.toFixed(1)) + ' ' + u[i];
  }
  function icon(item) {
    if (item.directory) return '📁';
    var c = item.category || '';
    if (c === 'image') return '🖼';
    if (c === 'video') return '🎬';
    if (c === 'audio') return '🎵';
    if (c === 'app') return '📦';
    if (c === 'archive') return '🗜';
    if (c === 'document') return '📄';
    return '📄';
  }
  function withToken(url) {
    return url + (url.indexOf('?') < 0 ? '?' : '&') + 't=' + encodeURIComponent(token);
  }
  function renderCrumbs() {
    var box = document.getElementById('crumbs');
    var html = '<a href="#" data-i="-1">根目录</a>';
    for (var i = 0; i < stack.length; i++) {
      html += ' / <a href="#" data-i="' + i + '">' + esc(stack[i].name) + '</a>';
    }
    box.innerHTML = html;
    var links = box.querySelectorAll('a');
    for (var k = 0; k < links.length; k++) {
      links[k].onclick = function (e) {
        e.preventDefault();
        var idx = parseInt(this.getAttribute('data-i'), 10);
        stack = idx < 0 ? [] : stack.slice(0, idx + 1);
        load(stack.length ? stack[stack.length - 1].key : rootKey, false);
      };
    }
  }
  function needToken(message) {
    document.getElementById('list').innerHTML =
      '<div class="card"><div class="err" style="margin-bottom:8px">' + esc(message) + '</div>' +
      '<div class="meta">请输入共享主机上显示的访问码</div>' +
      '<input type="text" id="tk" placeholder="访问码" value="">' +
      '<button id="go">进入共享</button></div>';
    document.getElementById('go').onclick = function () {
      var v = document.getElementById('tk').value.trim();
      if (!v) return;
      token = v;
      try { history.replaceState(null, '', '?t=' + encodeURIComponent(v)); } catch (e) {}
      load(rootKey, false);
    };
  }
  function load(parentKey, push) {
    document.getElementById('list').innerHTML = '<div class="tip">正在加载…</div>';
    var url = '/api/list' + (parentKey ? withToken('?parent=' + encodeURIComponent(parentKey)) : withToken('?'));
    fetch(url, {cache: 'no-store'}).then(function (r) {
      if (r.status === 401) { needToken('访问码无效或已过期'); return null; }
      if (!r.ok) throw new Error('HTTP ' + r.status);
      return r.json();
    }).then(function (data) {
      if (!data) return;
      rootKey = rootKey || data.parent || '';
      var items = data.items || [];
      if (!items.length) {
        document.getElementById('list').innerHTML = '<div class="empty">这个目录是空的</div>';
        renderCrumbs();
        return;
      }
      items.sort(function (a, b) {
        if (a.directory !== b.directory) return a.directory ? -1 : 1;
        return String(a.name).localeCompare(String(b.name), 'zh-Hans-CN');
      });
      var html = '';
      for (var i = 0; i < items.length; i++) {
        var it = items[i];
        var href = it.directory
          ? 'javascript:void(0)'
          : withToken('/download?id=' + encodeURIComponent(it.id));
        html += '<a class="item" data-dir="' + (it.directory ? '1' : '0') + '" data-id="' + esc(it.id) + '" data-name="' + esc(it.name) + '" href="' + href + '">' +
          '<div class="icon">' + icon(it) + '</div>' +
          '<div class="name">' + esc(it.name) +
          '<div class="meta">' + (it.directory ? '文件夹' : size(it.size)) + '</div></div>' +
          '<div class="chev">' + (it.directory ? '›' : '↓') + '</div></a>';
      }
      document.getElementById('list').innerHTML = html;
      var nodes = document.querySelectorAll('.item');
      for (var j = 0; j < nodes.length; j++) {
        nodes[j].onclick = function (e) {
          if (this.getAttribute('data-dir') !== '1') return;
          e.preventDefault();
          stack.push({key: this.getAttribute('data-id'), name: this.getAttribute('data-name')});
          load(this.getAttribute('data-id'), true);
        };
      }
      renderCrumbs();
    }).catch(function (err) {
      document.getElementById('list').innerHTML = '<div class="empty err">加载失败：' + esc(err.message) + '<br>请确认手机与电脑在同一 Wi-Fi，且共享仍在运行。</div>';
    });
  }
  if (!token) { needToken('需要访问码'); } else { load('', false); }
})();
</script>
</body>
</html>
""".trimIndent()
}