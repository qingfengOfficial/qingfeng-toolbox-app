from pathlib import Path
import hashlib
import re

ROOT = Path(__file__).resolve().parents[1]
asset = ROOT / "app/src/main/assets/cloudshare/index.html"
html = asset.read_text(encoding="utf-8")
web = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloudlan/YunshuShareWebPage.kt").read_text(encoding="utf-8")
service = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareService.kt").read_text(encoding="utf-8")
version = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

size = asset.stat().st_size
sha = hashlib.sha256(asset.read_bytes()).hexdigest()
check("云枢分享页资产已同步为新版大文件", size > 1_500_000 and len(html.splitlines()) > 24000)
check("新版资产为单文件且包含 E20–E83 新版模块", html.count("<!doctype html") == 1 and "e83-ui-style" in html and "ys-i18n-engine" in html and "e82-style" in html)
check("新版资产无外链脚本或样式", not re.search(r'<(?:script|link|img)[^>]+(?:src|href)="https?://', html, re.I))
check("分享页资产不是 12-07 旧版且包含新版标签条/搜索", sha != "ddf0cf6eec23e8570fc053456929c77bd4a06a06d6ff8652d9697bb9b26ed4eb" and "e62TagBar" in html and "e61DrawerTabs" in html and "/search?q=" in html)

# 注入脚本：只读收敛与事件兜底
for token, label in [
    ("#newFolderBtn", "新建文件夹"), ("#newDocBtn", "新建在线文档"), ("#uploadFolderBtn", "上传文件夹"),
    ("[data-act=\"star\"]", "收藏/取消收藏"), ("[data-act=\"share\"]", "分享"), ("[data-act=\"delete\"]", "删除"),
    ("#e62TagBar", "标签条"), ("#e61DrawerTabs", "详情页签"), (".drawer-sec", "抽屉版本/标签/活动区"),
    ("#e55SideCmd", "调阅台侧栏入口"), ("#e55Cmdk", "调阅台弹层"), ("#e30DownloadToggle", "传输队列浮钮"),
    ("#e30DownloadPanel", "传输队列面板"), ("#e62SwipeSheet", "左滑快捷操作面板"), ("[data-view=\"trash\"]", "回收站视图"),
]:
    check("只读样式隐藏 " + label, token in web)
check("只读点击拦截使用捕获阶段并阻止默认行为", "document.addEventListener('click'" in web and "e.stopImmediatePropagation()" in web and "只读分享仅支持浏览与下载" in web)
check("只读拦截键盘删除/F2/粘贴与拖放", "k === 'Delete'" in web and "k === 'F2'" in web and "window.addEventListener('drop'" in web)
check("只读拦截手机行触摸手势（旧版左滑删除/右滑收藏）", "['touchstart', 'touchmove', 'touchend', 'touchcancel']" in web and "closest('#list .row')" in web)
check("只读样式包含抽屉隐藏与传输队列浮钮隐藏", "#e61DrawerTabs" in web and "#e30DownloadToggle" in web and "display:none!important" in web)
check("恢复直接下载，绕开新版 E30 的后台 /downloads 任务队列", "function qfDirectDownload" in web and "window.e10Download = qfDirectDownload" in web and "window.e11Download = function" in web and "/content?download=1&t=" in web and "只读分享不支持文件夹打包下载" in web)
check("访问码脚本字面量转义 < 避免提前闭合脚本", 'tokenLiteral = JSONObject.quote(token).replace("<", "\\\\u003c")' in web)

# 注入脚本可解析：替换 Kotlin 占位符后不含未展开的 $
m = re.search(r'val script = """(.*?)"""', web, re.S)
script = m.group(1).replace("$boot", "{}").replace("$tokenLiteral", '"t"') if m else ""
check("注入脚本提取完整且无未展开模板变量", bool(script) and "$" not in script and "</script>" in script)
check("注入脚本不依赖网络 CDN 或外部资源", "https://" not in script and "http://" not in script)

# 服务端只读协议适配
check("列表 shared 字段改为数组以匹配新版前端 includes", '.put("shared", JSONArray())' in service and '.put("shared", false)' not in service)
check("服务端提供按名称搜索 /search 分页结构", 'path == "/search"' in service and '"results"' in service and '"hasMore"' in service)
check("服务端提供空 /sw.js 避免注册 404 与控制台报错", 'path == "/sw.js"' in service and 'path == "/favicon.ico" || path == "/sw.js"' in service and "skipWaiting" in service)
check("服务端对标签/分享/公告/回收站/审批返回空结构", all(x in service for x in ['path == "/tags"', 'path == "/shares"', '"/auth/announcements"', '"/trash"', '"/approvals"']))
check("预览接口返回新版 JSON 而非原始文件流", 'segments[2] == "preview"' in service and "yunshuPreviewJson" in service and "previewKind" in service and '"contentUrl"' in service)
check("预览支持文本截断、媒体 contentUrl 与 other 回退", '"truncated"' in service and '"text"' in service and '"other"' in service and "64 * 1024" in service)
check("历史版本接口返回合法空结构，避免 E62 观察器反复重试", 'segments[2] == "versions"' in service and '.put("enabled", false)' in service and '.put("versions", JSONArray())' in service)
check("文件夹/压缩包读取接口返回可读 JSON 501", 'segments[2] == "zip"' in service and "只读分享暂不支持打包下载" in service)
check("content 支持 download=1 切换为附件下载", 'uri.getQueryParameter("download") == "1"' in service and '!download' in service)
check("只读路由仍保持 GET/HEAD 写方法 405", 'method != "GET" && method != "HEAD"' in service and 'Read-only server' in service)

# 公告
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增云枢只读分享公告并置顶", 'id = "v2_6_yunshu_share_2026_12_19"' in ann and ann.index("v2_6_yunshu_share_2026_12_19") < ann.index("v2_6_file_share_2026_12_19") and "云枢只读分享同步新版前端" in version)
check("公告说明只读限制与版本号不变", "只读分享仍不支持上传、修改、打包下载与离线队列" in version and "versionCode 26" in version)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | asset {size} bytes sha256 {sha[:16]}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)