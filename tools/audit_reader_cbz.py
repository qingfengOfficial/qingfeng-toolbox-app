#!/usr/bin/env python3
"""Round283 本地 CBZ 阅读静态审计：源码边界、分页接入、安全上限与入口。"""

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
    checks.append((name, ok, detail))


LOADER = "app/src/main/java/com/toolbox/allinone/reader/ReaderCbzLoader.kt"
ORDER = "app/src/main/java/com/toolbox/allinone/reader/ReaderCbzOrder.kt"
LOCAL = "app/src/main/java/com/toolbox/allinone/reader/ReaderLocalBookLoader.kt"
PAGINATION = "app/src/main/java/com/toolbox/allinone/reader/ReaderHtmlPagination.kt"
HUB = "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt"
GUARD = "app/src/main/java/com/toolbox/allinone/filetools/FileSecurityGuard.kt"
PREVIEW = "app/src/main/java/com/toolbox/allinone/filetools/FilePreviewScreen.kt"
TEST = "app/src/test/java/com/toolbox/allinone/reader/ReaderCbzOrderTest.kt"

loader = read(LOADER)
order = read(ORDER)
local = read(LOCAL)
pagination = read(PAGINATION)
hub = read(HUB)
guard = read(GUARD)
preview = read(PREVIEW)
test = read(TEST)

check("新增 ReaderCbzLoader", bool(loader))
check("新增 ReaderCbzOrder", bool(order))
check("使用 ZipInputStream", "ZipInputStream" in loader)
check("使用 BitmapFactory 读取图片尺寸", "BitmapFactory.Options" in loader and "inJustDecodeBounds" in loader)
check("只接受图片扩展名", "IMAGE_EXTENSIONS" in loader and '"jpg"' in loader and '"png"' in loader)
check("忽略 __MACOSX 与隐藏项", "__MACOSX" in loader and 'startsWith(".")' in loader)
check("阻止 ../ 路径", '"../"' in loader)
check("限制条目数 2000", "MAX_ENTRIES = 2_000" in loader)
check("限制页数 1200", "MAX_PAGES = 1_200" in loader)
check("限制单图 24MB", "MAX_IMAGE_BYTES = 24 * 1024 * 1024" in loader)
check("限制总解压 512MB", "MAX_TOTAL_BYTES = 512L * 1024 * 1024" in loader)
check("逐条有界读取", "readEntryBounded" in loader and "total > maxBytes" in loader)
check("缓存路径 canonical + 越界检查", "canonicalFile" in loader and "startsWith(cacheDir.path + File.separator)" in loader)
check("页面排序使用 ReaderCbzOrder", "ReaderCbzOrder.compare" in loader)
check("生成 data-qf-page-break", 'data-qf-page-break=\\"true\\"' in loader or 'data-qf-page-break="true"' in loader)
check("HTML 写入宽高", "page.width" in loader and "page.height" in loader and "width=" in loader and "height=" in loader)
check("文本用页面占位符", 'pages.joinToString("\\n") { "\\uFFFC" }' in loader)
check("缓存目录作为可信资源根", "trustedLocalAssetRoot = cacheDir.absolutePath" in loader)
check("CBZ 不做章节切分", "chapterTitles = emptyList()" in loader)
check("封面只读第一张图", "firstImageBytes" in loader)
check("封面缓存为 JPEG", "Bitmap.CompressFormat.JPEG" in loader)
check("封面缓存可复用", 'target.isFile && target.length() > 0L' in loader)
check("清理旧缓存", "prune(cacheDir, pages)" in loader and "file.name !in used" in loader)
check("损坏/加密包有明确错误", "CBZ 无法解压" in loader)
check("CBZ 代码不联网", not re.search(r"https?://|OkHttp|HttpURLConnection|URL\(", loader))
check("排序逻辑独立可测", "object ReaderCbzOrder" in order and "override fun compare" in order)
check("排序测试覆盖自然序", "pageNumbersSortNaturally" in test and "page-10" in test)
check("排序测试覆盖前导零", "leadingZerosAndCaseAreStable" in test)
check("排序测试覆盖多段数字", "multiNumberNamesCompareEachRun" in test)
check("ReaderLocalBookLoader 接入 CBZ", "ReaderCbzLoader.load(context, resolver, uri, name)" in local)
check("CBZ 分支在 EPUB 之前", local.find("ReaderCbzLoader.load") != -1 and local.find("ReaderCbzLoader.load") < local.find('descriptor.extension.equals("epub"'))
check("错误文案包含 CBZ", "TXT、EPUB、CBZ、HTML 或 Markdown" in local)
check("分页 Token 支持强制分页", "pageBreakBefore: Boolean = false" in pagination and "pageBreakAfter: Boolean = false" in pagination)
check("分页 Block 传递强制分页", "pageBreakBefore = image.pageBreakBefore" in pagination)
check("分页器接收 pageBreak 参数", "pageBreakBefore = block.pageBreakBefore" in pagination and "pageBreakAfter = block.pageBreakAfter" in pagination)
check("解析 data-qf-page-break", 'node.hasAttr("data-qf-page-break")' in pagination)
check("阅读中心导入 MIME 含 CBZ", hub.count("application/vnd.comicbook+zip") >= 2)
check("阅读中心导入提示含 CBZ", "TXT、EPUB、CBZ、HTML 与 Markdown" in hub and "选择 TXT / EPUB / CBZ / HTML / Markdown" in hub)
check("阅读中心生成 CBZ 封面", "ReaderCbzLoader.cover(context, context.contentResolver, uri)" in hub)
check("CBZ 作者标记为本地漫画", 'author = if (isCbz) "本地漫画" else "本地文件"' in hub)
check("文件安全校验 CBZ 头", 'file.extension.equals("cbz", true)' in guard and "不是有效 CBZ/ZIP" in guard)
check("文件预览给 CBZ 阅读器入口", 'file.extension.equals("cbz", true)' in preview and "进入阅读器" in preview)
check("未引入新的云端依赖", "sardine" not in read("app/build.gradle.kts").lower() and "webdav" not in read("app/build.gradle.kts").lower())

failed = [item for item in checks if not item[1]]
for name, ok, detail in checks:
    suffix = f"  [{detail}]" if detail and not ok else ""
    print(f"{'PASS' if ok else 'FAIL'}  {name}{suffix}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    print("\n失败项：")
    for name, _, _ in failed:
        print(f"- {name}")
    sys.exit(1)
