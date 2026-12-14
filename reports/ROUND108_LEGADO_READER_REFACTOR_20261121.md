# Round108 — Legado MD3 阅读器分页核心迁移

日期：2026-11-21  
基线：清风工具箱 v2.3 Round107  
参考源码：用户上传的 `legado-with-MD3-main.zip`（GPL-3.0）

## 本轮目标

复用用户提供的 Legado MD3 阅读源码中可独立使用的分页、中文行断开与页面几何模型；保留清风工具箱现有书架、书源、在线搜索、章节目录、Rhino 书源执行、阅读进度、书签和 TTS 数据链路。阅读解析不接入音乐 QuickJS，也不接入 YunX。

## 已实施内容

### 1. 直接复用的上游核心

以下 9 个 Kotlin 文件从上传源码复制，Round108 工作树内文件与上传包中相同路径文件逐字节一致：

- `ReaderPaginator.kt`
- `ReaderTextShaper.kt`
- `ReaderLayoutMath.kt`
- `ChineseLineBreaker.kt`
- `ReaderPage.kt`
- `ReaderBookmarkBadge.kt`
- `ReaderEmphasisUnderlineRun.kt`
- `ReaderNineSliceLayout.kt`
- `ReaderCharacterStyle.kt`

另新增 `ReaderParagraphDecoration.kt`，只抽取分页所需的轻量段落装饰数据合同，不把 Legado 的完整业务/主题层依赖引入宿主。

### 2. 清风侧薄适配

新增 `ReaderLegadoPagination.kt`：

- 将现有本地/在线章节正文转换为 Legado 的 measured block 模型。
- 使用 Android `Paint.getTextWidths()` 测量字形，再交给上游 `clusterGlyphs()` 合并字形簇。
- 调用上游 `ReaderPaginator.paginateBlocks()` 计算页面和字符锚点。
- 使用实际阅读 viewport、字体、行距、首行缩进、对齐和边距。
- 保留 UTF-16 chapter character offset，供阅读进度、书签、搜索跳转和恢复位置使用。

新增 `ReaderPaginatedSurface.kt` 作为轻量 Compose 绘制宿主，绘制当前已接入的文本、分隔线和段落标记。

### 3. 阅读页面接入

修改 `ReaderScreen.kt` 与 `ReaderModels.kt`：

- `TAP_ZONES` 与 `HORIZONTAL_SWIPE` 使用真实固定分页结果，不再把整章正文当成滚动视图模拟翻页。
- `VERTICAL_SCROLL` 保留清风原连续滚动路径。
- 字体、字号、行距、边距、缩进、对齐或 viewport 尺寸变化时重新分页，并尝试按原字符锚点恢复。
- 保留既有的远程章节切换/预取、本地长文档继续读取、阅读进度保存、书签、搜索跳转和 TTS 数据入口。
- 分页异常时显示明确错误，并允许用户切换连续滚动，避免空白页卡死。

### 4. 许可与安全

- 原样保留上游 `LICENSE` 到 `licenses/Legado/LICENSE-GPL-3.0.txt`。
- 新增 `licenses/Legado/README.md`，记录上游来源、GPL-3.0、迁移/抽取范围与后续许可审查提醒。
- 没有复制上游 ZIP 中的 JKS、Google Services 配置或其他密钥材料。
- 未修改 YunX、网盘下载 URL 字段、数据库结构、音乐 QuickJS 或阅读 Rhino 书源执行链。
- 未修改 Gradle 镜像配置。

## 验证结果

### 已通过

- 9 个上游核心文件逐字节比对：9/9 IDENTICAL。
- GPL-3.0 LICENSE 逐字节比对：IDENTICAL。
- Kotlin/JVM 核心与适配器编译：通过。编译使用本轮 `validation/stubs` 中的最小 Android Paint/Typeface 与 Compose Stable 接口桩，仅用于独立算法验证，不作为 Android 工程编译结果。
- 适配器冒烟测试：

  `READER_ADAPTER_SMOKE_OK pages=7 glyphs=2040 lastOffset=2277 orphanClosers=0`

  用例覆盖中文段落、换行、emoji 家庭字形簇、字符位置单调性、文字内容完整性、页面边界与中文闭合标点不单独落在行首。
- 上游源包敏感文件检查：Round108 工具箱源码没有 JKS/Keystore、`google-services.json` 或 `local.properties`。

### 未通过 / 尚未验证

- Android `:app:compileDebugKotlin` 未能启动。Gradle Wrapper 在下载 `gradle-9.0.0-all.zip` 阶段失败：`java.net.UnknownHostException: mirrors.cloud.tencent.com`。没有进入 Android Kotlin/Compose 编译阶段。
- 当前环境没有可用 Android SDK `android.jar`，所以无法通过本机 Android 编译器验证 Compose UI、设备字体测量和 Canvas 绘制。
- 没有生成 APK，也没有真机验收。

## 明确未完成的上游能力

本轮是分页内核迁移的第一阶段，并非完整复刻 Legado MD3 阅读器。以下部分尚未接入：

- 上游完整 `ReaderCanvasSurface` 渲染层及其页面快照/生命周期依赖。
- iOS Curl 等完整仿真翻页动画和触摸拖拽折页。
- 富文本/HTML 内嵌图片、复杂行内样式及完整装饰系统。
- 上游文本选择、批注、逐字高亮、复杂强调/下划线等交互绘制。
- 全部字体、背景、主题和特效 UI 的逐项移植。

这些模块与 Legado 的主题、页面状态、图片加载及业务模型存在耦合；下一阶段应继续沿上游实现逐项适配，而不是另写一套替代实现。当前版本保留了清风现有阅读 UI，并使用上游分页器提供的页面几何。

## 文件清单

本轮新增/修改的产品文件与许可文件：

- `app/src/main/java/com/toolbox/allinone/reader/ReaderLegadoPagination.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderPaginatedSurface.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderModels.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/layout/ReaderPaginator.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/layout/ReaderTextShaper.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/layout/ReaderLayoutMath.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/layout/ChineseLineBreaker.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/layout/ReaderParagraphDecoration.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/model/ReaderPage.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/model/ReaderBookmarkBadge.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/model/ReaderEmphasisUnderlineRun.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/model/ReaderNineSliceLayout.kt`
- `app/src/main/java/io/legado/app/feature/reader/core/style/ReaderCharacterStyle.kt`
- `licenses/Legado/LICENSE-GPL-3.0.txt`
- `licenses/Legado/README.md`

## 下一阶段建议

优先继续移植上游 Curl 翻页与 `ReaderCanvasSurface` 中可解耦的绘制能力；再逐项接入图片、文字选择/批注和富文本装饰。每一项都要先核对上游依赖，尽量复用上游实现，不复制整套 Legado 书籍数据库和解析业务。完成后再跑 Android 全工程编译、分页性能测试和真机旋转/字体切换/章节切换/退出恢复测试。
