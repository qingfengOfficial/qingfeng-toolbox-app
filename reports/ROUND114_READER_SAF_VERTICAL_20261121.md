# Round114 — SAF 图片目录、EPUB 内部导航与纵向图文阅读

日期：2026-11-21  
基线：`清风工具箱_v2.3_Round113_Legado本地HTML_EPUB图文与交互_20261121_src.tar.gz`

## 本轮目标

继续 Round113 遗留项：为 SAF 打开的 HTML/XHTML 文件提供用户显式授权的相对图片目录；将 EPUB spine 内部章节和脚注链接路由到阅读器内偏移；让纵向阅读复用 Legado measured-page 的图文渲染层，而不是再次降级为纯文本。

## A. SAF 相对图片目录

新增文件：
- `app/src/main/java/com/toolbox/allinone/reader/ReaderSafAssetPath.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderSafAssetResolver.kt`

修改文件：
- `ReaderModels.kt`
- `ReaderDefaultPreferencesStore.kt`
- `ReaderPreferencesRepository.kt`
- `ReaderLocalBookLoader.kt`
- `ReaderScreen.kt`

实现范围：
- 对 HTML/XHTML 的每本书单独记录 `assetTreeUri`。
- 使用 `OpenDocumentTree` 请求用户明确选取图片目录，保存只读 persistable URI grant。
- Resolver 检查 source/tree 均为 content URI、authority 一致、tree URI 仍有持久化读取权限、source document ID 位于 tree document ID 下方。
- 相对图片路径通过独立纯 Kotlin normalizer 解析，拒绝绝对/网络 URI、驱动器冒号、NUL 和目录穿越越权。
- 逐级 `DocumentFile.findFile`，只读取 jpg/jpeg/png/gif/webp/bmp/avif；复制到 app-private cache 并校验目标仍在 cache root 下。
- 上限：最多 40 张、单张 6 MiB、总复制 24 MiB。缓存路径按 source URI + relative path 哈希。
- 重新选择、更换或取消图片目录关联时，释放旧的持久化读取权限，避免应用长期保留无用的目录授权。

边界：仅支持 source/tree 同一 DocumentsProvider 且 provider 的 document ID 层级符合 DocumentsContract 约定。遇到不兼容 provider、权限撤销或无相对图片时，跳过资源，不扩大到任意目录扫描；CSS `url()` 仍不解析。尚未执行真实设备/不同 provider 测试。

## B. EPUB 内部章节、脚注和回链

- Spine 内的相对 `a[href]` 重写成 `qfreader://anchor/<encoded-key>`，禁止将出版物内部文件路径交给外部浏览器。
- `ReaderEpubPathResolver` 增加 anchor key / URI encode / decode。
- EPUB loader 为 spine 章节起点以及元素 `id` / `a[name]` 构建 `internalLinkOffsets`，值为合并正文中的 UTF-16 offset。
- 阅读页统一分发内部 qfreader URI 到 `jumpToTextOffset`；外部 URI 仍交由 HTTP/HTTPS 白名单函数。
- fragment 解码时将字面 `+` 保护为 `%2B`，避免 URLDecoder 把加号错误转空格。

## C. 纵向图文模式与位置恢复

- 所有阅读模式均生成 Legado measured pages。
- `VERTICAL_SCROLL` 使用 `LazyColumn` + `ReaderPaginatedSurface`，复用图片、富文本、装饰、链接、选择和批注绘制路径。
- 点击链接时根据 `LazyListState.layoutInfo.visibleItemsInfo` 找到被点击页项，并将点击 y 坐标转换为页内坐标。
- 阅读进度、书签像素位置、进度滑块和位置恢复使用 LazyListState 的 firstVisibleItemIndex / firstVisibleItemScrollOffset。
- 新增按 measured element bounds 将当前页内实际滚动 Y 映射为字符偏移的逻辑，避免纵向页面只记录页首字符，改善书签和恢复精度。
- 纵向导航在测量页边界处理上一/下一章和本地分段文本；清空旧章节页快照，避免章节切换时旧页短暂残留。
- 修复可见页局部链接坐标、末页继续加载、章节边界处理和重复设置卡片。

注意：当前纵向模式按测量页整页排列，使用 LazyColumn 上下滚动，并非无限流式排版；跨页选区仍通过相邻页扩展控件，不是连续手指拖动自动跨页。

## D. 附带修正

- 发现 Round113 历史公告有多处未转义物理换行嵌入普通 Kotlin 字符串，已改为 `\n\n` 转义。使用轻量 `SharedPreferences` API stub 对完整 `AppVersion.kt` 执行 Kotlin 编译，语法检查通过。
- 更新 v2.3 发布说明，保留 Round112 的 HTML/CSS 子集和非完整浏览器排版范围。

## E. 测试与验证

### 独立 Kotlin/JVM

使用真实 `ReaderSafAssetPath.kt` 与 `ReaderEpubPathResolver.kt` 编译运行 `tools/Round114ReaderPathSmoke.kt`，覆盖：
- SAF tree descendant / outside-tree / root identity。
- 相对目录、保留加号、查询参数、URL 编码父目录、越权 traversal。
- HTTP/HTTPS、network-path、fragment-only source rejection。
- EPUB 相对章节路径及 `qfreader` 内部 fragment 往返编码。

结果：13/13 通过。`AppVersion.kt` 使用最小 SharedPreferences API stub 独立 Kotlin 编译通过。

### 回归脚本

- Round114 SAF / EPUB / vertical source contract：24/24。
- Round113 HTML/EPUB source contract：29/29；真实 EPUB 2/3 ZIP 语义夹具：12/12。
- Round112 HTML pagination：39/39。
- Round111 reader renderer：33/33。
- Round110 reader touch/Curl：16/16。
- Round109 book-source refactor：14/14。
- Reader Rhino / music QuickJS boundary：10/10。
- Offline quality gate：XML 151/151；Kotlin 452 files；80 navigation declarations、duplicate routes 0；158 resource refs、unresolved 0；errors 0 / warnings 0。

这些检查不等价于真实 Android SAF Provider、Coil 图片解码、Compose 滚动手势和物理设备测试。

### Android 构建

本轮最终重试 `./gradlew :app:compileDebugKotlin --no-daemon`。Gradle Wrapper 在下载既有 `gradle-9.0.0-all.zip` 时对 `mirrors.cloud.tencent.com` 抛出 DNS `UnknownHostException`，失败发生在 Gradle 启动之前。未完成 Android Kotlin 类型编译、APK 构建或真机验证。没有修改 Gradle 镜像 URL。

## F. 保持不变

- 阅读书源继续 Rhino；音乐取链继续 QuickJS，两者没有混用。
- 音乐、视频、YunX、LocalSend、云枢传输模块未修改。
- 未新增下载 URL 直链加密、未做旧下载任务加密迁移、未改变下载 URL 字段结构。
- Gradle 镜像源未修改。
- 版本仍为 v2.3 / versionCode 5，Round114 是源码增量，并非已通过设备验证的正式发布包。
