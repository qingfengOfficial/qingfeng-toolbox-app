#!/usr/bin/env python3
"""Round286 图片查看器静态审计：全屏页、缩放、翻页、存相册、错误态、缩略图、信息面板、路由、版本与离线约束。"""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
checks = []


def read(rel: str) -> str:
    path = ROOT / rel
    if not path.is_file():
        return ""
    return path.read_text(encoding="utf-8", errors="replace")


def check(name: str, ok: bool, detail: str = "") -> None:
    checks.append((name, bool(ok), detail))


VIEWER = "app/src/main/java/com/toolbox/allinone/imageviewer/ImageViewerScreen.kt"
META = "app/src/main/java/com/toolbox/allinone/imageviewer/ImageMeta.kt"
STORE = "app/src/main/java/com/toolbox/allinone/imageviewer/ImageGalleryStore.kt"
SAVE = "app/src/main/java/com/toolbox/allinone/imageviewer/ImageSaveSupport.kt"
LOADER = "app/src/main/java/com/toolbox/allinone/imageviewer/AppImageLoader.kt"
ROUTE = "app/src/main/java/com/toolbox/allinone/imageviewer/ImageViewerRoute.kt"
PREVIEW = "app/src/main/java/com/toolbox/allinone/filetools/FilePreviewScreen.kt"
BROWSER = "app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt"
MAIN = "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt"
TEST = "app/src/test/java/com/toolbox/allinone/imageviewer/ImageViewerLogicTest.kt"
GRADLE = "app/build.gradle.kts"
VERSION = "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"

viewer = read(VIEWER)
meta = read(META)
store = read(STORE)
save = read(SAVE)
loader = read(LOADER)
route = read(ROUTE)
preview = read(PREVIEW)
browser = read(BROWSER)
main = read(MAIN)
test = read(TEST)
gradle = read(GRADLE)
version = read(VERSION)

# ---- 文件存在 ----
for rel in (VIEWER, META, STORE, SAVE, LOADER, ROUTE):
    check(f"文件存在 {Path(rel).name}", (ROOT / rel).is_file())

# ---- 依赖 ----
check("已接入 zoomable", 'net.engawapg.lib:zoomable:1.6.1' in gradle)
check("已接入 coil-svg", 'io.coil-kt:coil-svg:2.7.0' in gradle)
check("未新增网络/云端依赖", not re.search(r'webdav|okhttp3:okhttp:[0-9]+\.[0-9]+\.[0-9]+"?\n', gradle))

# ---- 全屏页核心 ----
check("黑底全屏", 'background(Color.Black)' in viewer or 'Color.Black' in viewer)
check("缩放状态 rememberZoomState", 'rememberZoomState(' in viewer)
check("缩放修饰符 zoomable", '.zoomable(' in viewer and 'zoomState = zoomState' in viewer)
check("单击切换工具栏", 'onTap = { chromeVisible = !chromeVisible }' in viewer)
check("双击由 zoomable 默认处理", 'onDoubleTap' in viewer or 'zoomable' in viewer)
check("解码尺寸上限", '.size(3072, 3072)' in viewer)
check("透明图不再依赖浅色卡片", 'Color.Black.copy(alpha' in viewer)

# ---- 翻页 ----
check("同目录清单读取", 'ImageGalleryStore.snapshot()' in viewer)
check("拿不到清单退回单图", 'listOf(GalleryImage(' in viewer)
check("索引循环翻页", 'ImageMeta.nextIndex(' in viewer)
check("左右箭头", 'ChevronLeft' in viewer and 'ChevronRight' in viewer)
check("底部缩略条", 'LazyRow(' in viewer and 'itemsIndexed(gallery' in viewer)
check("切换时重置缩放", 'zoomState.reset()' in viewer)

# ---- 动作 ----
check("旋转 90 度", 'rotationZ' in viewer and '(rotation + 90) % 360' in viewer)
check("存相册入口", 'saveToGallery()' in viewer and 'ImageSaveSupport.saveToGallery' in viewer)
check("分享入口", 'Intent.ACTION_SEND' in viewer)
check("系统打开入口", 'Intent.ACTION_VIEW' in viewer)
check("图片工具箱联动", 'QfRoutes.IMAGE_TOOLBOX' in viewer)
check("信息面板", 'AlertDialog' in viewer and '"图片信息"' in viewer)
check("信息面板含尺寸", '"尺寸"' in viewer and 'aspectLabel' in viewer)
check("信息面板含形态", 'isLongImage' in viewer and 'isPanorama' in viewer)

# ---- 错误与加载 ----
check("加载态", 'CircularProgressIndicator' in viewer)
check("解码失败面板", 'DecodeErrorPanel' in viewer and '"无法解码这张图片"' in viewer)
check("失败给系统打开", 'onOpenExternal' in viewer)

# ---- 存相册实现 ----
check("MediaStore 写入", 'MediaStore.Downloads.EXTERNAL_CONTENT_URI' in save)
check("统一 photos 目录", 'Download/清风工具箱/photos' in save)
check("IS_PENDING 两步", 'IS_PENDING, 1' in save and 'IS_PENDING, 0' in save)
check("失败删除半成品", 'resolver.delete(target' in save)
check("重名最多四次尝试", 'MAX_ATTEMPTS = 4' in save)
check("存相册返回明确结果", 'ImageSaveResult.Success' in save and 'ImageSaveResult.Failure' in save)

# ---- ImageLoader ----
check("SVG 解码器", 'SvgDecoder.Factory()' in loader)
check("系统 ImageDecoder", 'ImageDecoderDecoder.Factory()' in loader)
check("单例复用", '@Volatile' in loader and 'synchronized(this)' in loader)

# ---- 纯逻辑 ----
for fn in ('aspectLabel', 'isLongImage', 'isPanorama', 'megapixels', 'sanitizeName', 'galleryFileName', 'nextIndex', 'mimeOf'):
    check(f"ImageMeta 含 {fn}", f'fun {fn}(' in meta)

# ---- 文件预览 ----
check("预览改为缩略入口", 'ImagePreviewCard(' in preview and '全屏查看' in preview)
check("预览点击进全屏", 'ImageViewerRoute.create(file.uri)' in preview)
check("预览错误态", 'parseError != null' in preview and '无法读取这张图片' in preview)
check("信息弹窗补像素尺寸", 'is ParseResult.Image' in preview and '${result.width} × ${result.height}' in preview)
check("旧的满高 ImageViewer 已移除", 'private fun ImageViewer(' not in preview)

# ---- 文件浏览 ----
check("浏览缩略图组件", 'private fun BrowserThumb(' in browser)
check("图片走 Coil 缩略", 'ImageMeta.isImageName(file.name)' in browser and 'SubcomposeAsyncImage(' in browser)
check("打开前登记同目录清单", 'ImageGalleryStore.set(' in browser and 'GalleryImage(it.uri' in browser)
check("非图片回落图标", 'iconForFile(file)' in browser)

# ---- 路由 ----
check("看图路由常量", 'const val pattern = "image_viewer/{payload}"' in route)
check("Base64 载荷", 'Base64.encodeToString' in route and 'Base64.URL_SAFE' in route)
check("MainScreen 注册", 'ImageViewerRoute.pattern' in main and 'ImageViewerScreen(navController, uri)' in main)

# ---- 版本 ----
check("versionCode 98", 'versionCode = 98' in gradle)
check("versionName 2.8", 'versionName = "2.8"' in gradle)
check("AppVersion 同步", 'const val NAME = "2.8"' in version and 'const val CODE = 98' in version)
check("2.8 公告已加", 'v2_8_image_viewer_2026_12_14' in version and '全屏看图器' in version)
check("2.7 公告保留", 'v2_7_crypto_local_2026_12_13' in version)

# ---- 单测 ----
check("单测文件存在", (ROOT / TEST).is_file())
check("单测覆盖比例", 'aspectLabel' in test)
check("单测覆盖长图", 'isLongImage' in test)
check("单测覆盖重名", 'galleryFileName' in test)
check("单测覆盖翻页", 'nextIndex' in test)
test_count = len(re.findall(r'@Test', test))
check("单测用例 >= 8", test_count >= 8, f"实际 {test_count}")

# ---- 离线约束 ----
check("看图页不联网", 'http://' not in viewer and 'https://' not in viewer)
check("存相册不申请权限", 'WRITE_EXTERNAL_STORAGE' not in save)
check("不写 /tmp", '/tmp/' not in viewer + save + loader)

passed = sum(1 for _, ok, _ in checks if ok)
failed = [(name, detail) for name, ok, detail in checks if not ok]
for name, ok, detail in checks:
    print(f"{'PASS' if ok else 'FAIL'}  {name}" + (f"  ({detail})" if detail and not ok else ""))
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if not failed else 1)
