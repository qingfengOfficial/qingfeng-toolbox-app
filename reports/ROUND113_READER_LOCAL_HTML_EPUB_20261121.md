# Round113 — 本地 HTML/EPUB 图文、链接与跨页选区接入

日期：2026-11-21  
基线：Round112（`清风工具箱_v2.3_Round112_Legado_HTML分页链路_20261121_src.tar.gz`）  
范围：继续 Legado 阅读器绘制/正文接入；不改音乐、视频、YunX、LocalSend、云枢传输。

## 一、本轮实现

### 1. 本地 HTML/XHTML

- `ReaderLocalBookLoader` 对 HTML/XHTML 保留原始标记为 `paginationContent`，不再只把提取纯文本作为最终分页输入。
- 纯文本滚动、搜索/TTS 锚点和分页元素偏移通过 `ReaderHtmlPagination.extractPlainText` 生成同一 UTF-16 文本/图片占位符流。
- `LocalBookContent` 增加 HTML 基准 URI；本地文件和远程章节 URL 传给 Jsoup，使相对图片/链接按来源解析。
- 对 `file://` HTML，只把源文件父目录设为可信图片根目录；解析器仍要求实际图片 canonical path 位于该目录之下。SAF `content://` 单文件没有被擅自扩大读取授权，因此相邻图片暂不自动访问。

### 2. EPUB 2 / EPUB 3

- 新增 `ReaderEpubPathResolver`：规范化 ZIP 条目路径，按 publication base directory 解析 OPF/XHTML/CSS/图片相对引用；拒绝绝对路径、盘符路径、NUL、协议 URL、编码后 NUL 和越出 publication 根目录的目录穿越。
- 读取 `META-INF/container.xml`、OPF manifest 和 spine；若存在 spine，仅按 spine 顺序加载正文 XHTML，不把 EPUB 3 `nav` 文档无差别拼入正文；无可用 spine 才回退到 manifest 中的 HTML 项。
- 限制 ZIP 条目数量、总展开大小及 XHTML/OPF、CSS、图片单项大小；图片文件采用内容哈希命名，写入应用私有缓存并经 canonical path 检查。
- 每章只合并实际通过 `<link rel="stylesheet">` 引用且存在于 OPF manifest 的本地 CSS，以及章节内联 style；不再把包内所有 CSS 规则盲目叠加到每一章。
- 解析章节图片引用并重写为受信任缓存目录中的 `file://` URL，由既有 Coil 图片宿主加载。
- 移除脚本、表单、嵌入文档、导航、SVG/Canvas、媒体等非阅读内容。

### 3. 链接、跨页选择、批注

- 文本和图片 link 属性保留在 measured page element；点击检测交给 ReaderScreen 父级手势路由，避免子层 Tap detector 吞掉父层点击翻页热区。
- 只把用户明确点击的 HTTP/HTTPS 地址交给系统 ACTION_VIEW；拒绝其他 scheme、user-info 和无效 host。
- `ReaderScreen` 将章节全文和共享 UTF-16 选区范围传给普通分页与 Curl 页面；工具栏可把选择范围扩展到相邻上一页/下一页，选中文本从全文 offset 重建。
- 批注增加编辑、删除和 JSON 分享导出。数据仍在应用私有 SharedPreferences，普通明文 JSON，不加密、不上传。
- Curl snapshot redraw key 包含共享选择范围，确保选区跨页扩展后页面缓存更新。

### 4. 书源 HTML head 样式

- `ReaderBookSourceRepository.cleanContentForReader` 现在保留文档 head 中的内联 `<style>`，在清理正文时把 CSS 作为 inert style text 传递给阅读解析器。
- 外部远程 CSS 文件不会被自动下载；只对本地 EPUB manifest 中实际引用的 CSS 做包内加载。

## 二、明确未完成范围

- SAF `content://` 单文件 HTML 没有树 URI 授权时，不会访问其相邻资源；需要后续支持用户授权的目录树，并严格限制在树根内。
- EPUB 内部 `#fragment` 脚注/章节跳转还没有连到目录定位；目前只打开明确点击的 HTTP/HTTPS 外链。
- EPUB CSS `@import`、`background-image: url()`、完整字体资源、SVG/Math/媒体覆盖、完整 EPUB 导航和复杂排版未实现。
- 跨页选择目前通过上一页/下一页控制扩展范围；没有系统选择手柄，也没有手指连续拖动跨页。
- 垂直滚动仍使用原纯文本布局；图片/富文本完整绘制当前以固定分页和 Curl measured-page 模式为准。
- 本轮未执行 Android 真机 SAF 授权、Coil file URI 加载、真实站点网络链接打开或视觉布局验收。

## 三、验证

| 检查 | 结果 | 类型 / 边界 |
|---|---:|---|
| Round113 HTML/EPUB/link/selection/annotation 源码契约 | 29/29 | Python 源码契约断言 |
| EPUB 2/3 真实 ZIP 语义夹具 | 12/12 | Python ZIP/XML 结构检查；非 Android 加载 |
| `ReaderEpubPathResolver` 独立编译与 smoke | 16/16 | 实际 Kotlin/JVM `kotlinc` 编译并执行 |
| Round112 HTML/CSS 分页 | 39/39 | 历史源码契约回归 |
| Round111 阅读绘制/批注 | 33/33 | 历史源码契约回归 |
| Round110 Curl 手势接线 | 16/16 | 历史源码契约回归 |
| Round109 书源重构 | 14/14 | 历史源码契约回归 |
| 阅读 Rhino / 音乐 QuickJS 隔离 | 10/10 | 源码边界回归 |
| 离线质量门禁 | XML 151/151；Kotlin 450；0 错误/0 警告 | 静态检查 |

两个 EPUB fixture `epub2.epub` / `epub3.epub` 与用户提供的 `legado-with-MD3-main.zip` 内对应资源逐字节一致。其 SHA-256 分别为：

- `epub2.epub`: `b679f24e05c529525dc502bf25c0ee605abee4fce61934dada36472772354829`
- `epub3.epub`: `32956b9a82e300ea446a02b5921e1088193c8907432f3ad444adf20775d8c257`

`./gradlew :app:compileDebugKotlin --no-daemon` 已实际重试；Wrapper 下载项目既有 `gradle-9.0.0-all.zip` 时遇到 `mirrors.cloud.tencent.com` DNS `UnknownHostException`，未进入 Gradle 启动，未开始 Android Kotlin 编译。没有 APK、模拟器或真机验收；未修改 Gradle 镜像地址。

## 四、改动文件

**修改 15 个文件：**

- `CHANGELOG_v2.3.md`
- `README.md`
- `THIRD_PARTY_NOTICES.md`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderAnnotationStore.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHtmlPagination.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderIosCurlPaginatedSurface.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderLegadoPagination.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderLocalBookLoader.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderPaginatedSurface.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `docs/release/RELEASE_NOTES_v2.3.md`
- `tools/test_round111_reader_renderer.py`
- `tools/test_round112_reader_html_pagination.py`

**新增 6 个文件：**

- `app/src/main/java/com/toolbox/allinone/reader/ReaderEpubPathResolver.kt`
- `app/src/test/resources/reader/semantic/README.md`
- `app/src/test/resources/reader/semantic/epub2.epub`
- `app/src/test/resources/reader/semantic/epub3.epub`
- `tools/Round113EpubPathSmoke.kt`
- `tools/test_round113_reader_local_html_epub.py`

本轮只更新 v2.3 公告、阅读器加载/分页/交互和测试；不改音乐、视频、YunX、LocalSend 或云枢。阅读书源继续 Rhino，音乐取链继续 QuickJS；不新增下载直链加密、不迁移旧下载任务、不修改下载 URL 字段结构。
