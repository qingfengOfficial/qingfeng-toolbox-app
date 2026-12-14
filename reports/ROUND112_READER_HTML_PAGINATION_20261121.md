# Round112 — Legado 远程书源 HTML/CSS 到分页链路

日期：2026-11-21  
基线：Round111（`清风工具箱_v2.3_Round111_Legado阅读绘制第一轮_20261121_src.tar.gz`）  
范围：继续第一阶段阅读绘制体系，只推进远程书源 `@html` 正文到 measured-page 的数据链路；不改音乐、视频、YunX、LocalSend、云枢传输。

## 一、实现内容

### 1. 书源正文保留安全 HTML

修改 `ReaderBookSourceRepository.kt`：

- `readChapter` 的分页章节正文、`readBook` 的直出正文与目录逐章正文都改用 `cleanContentForReader`；纯文本仍走原 `cleanContent`。
- 以最终响应 URL 为 Jsoup base URI，将相对 `src` / `href` 转成绝对 HTTP(S) 地址；当 `img` 没有 `src` 时提升 `data-src`。
- 清除 script、noscript、iframe/frame、object/embed、form 控件、导航、SVG/Canvas/Math、video/audio/source/track 等不进入阅读页面的元素。
- 正文缓存签名增加 `:reader-html-v2`。这是渲染内容格式版本，不是 URL 加密，也不改变下载 URL 或旧下载任务数据结构；旧的纯文本正文缓存不会继续覆盖新的 HTML 内容链路。

### 2. HTML/CSS 到 measured blocks

新增 `ReaderHtmlPagination.kt`，在分页入口把常见 HTML 片段转换成已有 Legado `ReaderMeasuredBlock` / `ReaderMeasuredInlineItem`，最终由 `ReaderPaginator.paginateBlocks` 计算页面：

- 块级结构：段落、标题、引用、列表/有序序号（支持 `ol start` 与 `li value` 顺延）、嵌套列表段落（`li > p` 不拆分项目符号与正文）、定义列表、表格行/单元格（`td/th > p` 保持在同一单元格段落）、pre、figure、hr。
- 行内语义：粗体、斜体、删除线、下划线、mark、font、code/tt、sup/sub、Ruby 注音和锚点链接语义。
- 样式：内嵌 `<style>` 的基础 CSS 选择器、style 属性、颜色/背景色、字体族/字号/字重/斜体、装饰线、文本对齐和 line-height；CSS 选择器按匹配元素的 specificity 与声明顺序合并，行内 style 后覆盖。
- 图片：独立图片和行内图片都转换成 measured image blocks；宽度支持像素与百分比，未知尺寸使用有界占位高度。
- 图片加载源限制为 HTTP(S) 默认端口，拒绝用户信息、localhost、本机/私网/链路本地/保留地址；data image 限 2 MiB 并拒绝 SVG。DNS 过滤在图片测量时执行，但 Coil 会在后续请求中自行解析主机，因此它是降低误请求的客户端防护，不等于网络层隔离，也不能完全消除 DNS rebinding 风险。
- 普通纯文本不经过 HTML parser，继续调用旧分页函数。

### 3. 硬换行

- `<br>` 和 `<pre>` 文本换行保留为独立换行簇，不再错误地把每次换行作为新段落并增加段间距。
- `ReaderLayoutMath.clusterGlyphs` 特别保留 LF/CR 零宽簇；`ChineseLineBreaker` 将其作为强制视觉行边界，同时维持字符偏移。
- `ReaderScreen` 固定分页切换到 `ReaderLegadoPagination.paginateContent`；Curl 仍使用相同的 `ReaderPage` / `ReaderPaginatedSurface` 页面绘制管线。

## 二、明确支持边界

这不是浏览器引擎，也没有宣称完整复刻 Legado `ReaderCanvasSurface`。

- 暂不支持外部 CSS 文件下载、完整 CSS margin/padding/盒模型、flex/grid、复杂嵌套样式计算、CSS 背景 `url()` 和全套伪类/媒体查询。
- `a[href]` 的目标地址随 measured text 保留，但本轮还没有接入点击跳转动作。
- 当前图片支持 `<img>`，不支持完整 `srcset` / picture/media candidate 选择。
- 本地 HTML/EPUB 加载器仍有独立的 HTML-to-text 处理，本轮只完成远程书源 `@html` 正文链路。
- Round111 当前页长按选择/复制与本机批注仍保持不变；跨页连续选区、完整选择手柄、批注编辑/导出未完成。
- 本轮没有真实网站逐站验证；不同书源的选择器和动态请求行为仍需实际站点测试。

## 三、验证结果

| 检查 | 结果 | 验证性质 |
|---|---:|---|
| Round112 HTML 分页契约 | 39/39 | 源码静态断言 |
| HTML parser / Adapter Kotlin | 通过 | 最小 Android/Jsoup/Legado 接口桩语法编译，不是完整类型检查 |
| `clusterGlyphs` + `ChineseLineBreaker` | 3/3 | 使用实际 Kotlin 核心源码的 JVM 换行 smoke |
| Round111 阅读绘制回归 | 33/33 | 源码静态断言 |
| Round110 Curl 接线 | 16/16 | 源码静态断言 |
| Round109 书源重构 | 14/14 | 源码静态断言 |
| 阅读 Rhino / 音乐 QuickJS 边界 | 10/10 | 源码静态断言 |
| 离线质量门禁 | 151/151 XML；449 Kotlin；0 错误/警告 | 静态质量检查 |

未执行真实 Jsoup DOM 渲染测试、Android 全量类型编译、APK 构建、模拟器/真机图像与网络请求测试。

### Android Gradle 构建

实际执行：`./gradlew :app:compileDebugKotlin --no-daemon`。Wrapper 尝试下载项目原有 `gradle-9.0.0-all.zip` 时失败：`java.net.UnknownHostException: mirrors.cloud.tencent.com`。失败发生在 Gradle 启动前，不代表 Kotlin 编译阶段成功或失败。没有生成 APK。未修改 `gradle/wrapper/gradle-wrapper.properties` 的镜像 URL。

## 四、保持不变

- 阅读书源仍使用 Rhino；音乐音源取链仍使用 QuickJS，两条运行时不混合。
- 不改音乐/视频 UI 和业务链路；不改 YunX、LocalSend、云枢共享和传输。
- 不新增下载直链字段加密、不做旧下载任务加密迁移、不改变下载 URL 字段结构。
- 不升级 Gradle/AGP/Kotlin，不修改镜像源。
- 应用仍为 v2.3 / versionCode 5；本轮只是源码候选进展，不代表正式 APK 发布。

## 五、主要文件

新增：
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHtmlPagination.kt`
- `tools/test_round112_reader_html_pagination.py`
- `reports/ROUND112_READER_HTML_PAGINATION_20261121.md`

修改：
- `app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderLegadoPagination.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/layout/ChineseLineBreaker.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/layout/ReaderLayoutMath.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `CHANGELOG_v2.3.md`、`README.md`、`docs/release/RELEASE_NOTES_v2.3.md`
