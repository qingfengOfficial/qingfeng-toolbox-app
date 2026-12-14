# Round161 对照 Voyage 1.0.17 阅读器加强（2.6.7 / vc35）

日期：2026-12-06
状态：源码修改完成，**未编译、未实机验证**
对照 APK：`voyage-release-1.0.17-alpha.01-arm64-v8a.apk`（149,965,103 字节，sha256 `b613a36e7a061969015f3e74e97379d2ae9bbda7a9ad5ad7b37cfed6944e5593`）
设计对照：`reports/reference/reader_round161_scope_mock.png`

## 一、这次从 Voyage 里看到了什么

用 jadx 1.5.1 对 `classes12.dex` 和 `classes.dex` 做了定向反编译，阅读器相关类没有混淆，能直接看到结构。

### 1. 阅读器状态管理：三张表 + 一个窗口

`NovelReaderViewModel` 的核心字段：

- `texts: HashMap<Int, O>`：章节正文缓存。
- `loadJobs: HashMap<Int, Job>`：正在加载的章节任务，防止同一章并发请求。
- `layoutJobs: HashMap<Int, Job>`：正在排版的章节任务，防止同一章重复分页。
- `prefetchJob` / `lastPrefetch`：预取任务和上次预取位置。
- `layoutDispatcher = Dispatchers.IO.limitedParallelism(2)`：排版最多两路并发。
- `typesetter`：独立的排版器。
- `imageSizes` / `imageFailures` / `cachedUrls`：图片尺寸、失败、URL 缓存。
- `saveJob` / `cloudJob`：阅读进度保存和云同步任务。

这套设计的重点不是“缓存”两个字，而是**章节正文与排版结果分开缓存、加载任务与排版任务分开去重**。同一章被目录、预取、当前阅读同时请求时，只会真正跑一次。

### 2. 底栏：悬浮圆角卡片 + 本章/全书口径

`ReaderChromeKt` 里的 `ReaderBottomPanel (ReaderChrome.kt:259)`：

- 不是贴底通栏，而是带外边距、圆角、描边的悬浮卡片。
- 卡片内部有 `ScopeToggle (ReaderChrome.kt:400)`：`本章` / `全书` 两个 chip。
- 状态文案：`第 X / Y 页`、`本章 N%`，边界时 `本章正在加载` / `已是第一页` / `已是最后一页`。
- 底部四个入口：目录、书签、朗读、排版。

### 3. 翻页动画

`NovelPageAnim` 明确五种：

- `CURL` 仿真
- `COVER` 覆盖
- `SLIDE` 平移
- `SCROLL` 滚动
- `NONE` 无动画

### 4. 目录与阅读辅助

- `ReaderCatalogSheetKt`：目录 sheet，带当前章、跳转。
- `ReaderReadAloudPanelKt`：朗读面板。
- `NovelReaderScreenKt`：分享段落、定时停止朗读、读完本章停止朗读、边界提示。
- `ReaderScrollKt` / `ReaderPagerKt` / `ReaderPagesKt`：滚动、翻页、页面绘制拆开，阅读模式切换不互相拖累。

## 二、我们原来的差距

对照我们上一版 `ReaderScreen.kt` / `ReaderHubScreen.kt`：

1. 底栏是贴底通栏，和正文之间只有一条 1dp 分割线，视觉上“压”在文章上。
2. 进度只有“本章”一个口径，没有“全书”切换；本地单文档甚至拿整篇文档进度冒充本章进度。
3. 下一章预取要读到 72% 才发起；用户点“下一章”时预取任务才刚开始，`openRemoteChapter` 还会 `join` 等它，等于没有提前。
4. 在线书源正文只有磁盘缓存，退出章节再进来仍要读盘/解压；没有进程内章节正文缓存，也没有加载任务/排版任务去重。
5. 上一轮已经修掉常驻底栏、点中间退目录、整屏 spinner，但底栏视觉和进度口径仍偏弱。

## 三、本轮实际改动

### `ReaderScreen.kt`

- 底栏改为悬浮纸卡：
  - `fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(22.dp)).background(chrome).border(1.dp, fg.copy(alpha = 0.08f), ...)`。
  - 去掉原来的 1dp 通栏分割线。
- 新增 `progressScope: ReaderProgressScope` 状态（`CHAPTER` / `BOOK`）。
- 底栏新增 `ReaderScopeChip`：`本章` / `全书` 两个小胶囊。
- 进度显示：
  - 本章：`第 X/Y 屏 · N%`；
  - 全书：`全书 N%`。
- 进度条拖动：
  - 本章口径：原分页/滚动逻辑不变；
  - 全书口径：在线书按 `(progress * 章节数)` 跳到目标章；如果目标就是当前章，直接在当前分页里定位到对应百分比；本地书按目录锚点定位到目标章内的对应偏移；无目录时按全文偏移跳转。
- 本地单文档新增真实本章进度：
  - `localChapterIndex` 取当前字符偏移落在哪个目录锚点；
  - `localChapterStart` / `localChapterEnd` 取相邻目录项；
  - `localChapterProgress = (offset - start) / (end - start)`；
  - 全书进度 = `(章节序号 + 本章进度) / 章节数`。
- 下一章预取提前：
  - 新增 `prefetchNextCustomChapter()`；
  - 进入章节 1.2 秒后触发，不再等 72%；
  - 仍然只在非计费网络执行，失败回退 `prefetchedChapterIndex = -1`；
  - 原来的 72% 逻辑保留作兜底。
- 底部卡片仍保留四个入口：目录、书签、朗读、排版。

### `ReaderHubScreen.kt` + 新增 `ReaderOnlineChapterTextCache.kt`

- 新增进程内正文缓存，`LruCache<String, String>(8)`，key 为 `sourceId|chapterUrl`。
- `openCustomChapter` 先查内存缓存，命中则跳过 `readChapter` 的磁盘读取。
- 下一章预取成功后写入内存缓存。
- 这对应 Voyage 的 `texts` 表；磁盘缓存仍由 `ReaderBookSourceRepository` 负责，两层不冲突。

### `ReaderModels.kt`

- 新增 `enum class ReaderProgressScope { CHAPTER, BOOK }`。

## 四、为什么没有全搬

- **章节下载管理器**：Voyage 有 `NovelDownloadWorker`、`NovelDownloadRepository`、`NovelDownloadScreen`、通知栏进度、断点续传。我们目前是在线章节按需缓存，没有整本下载队列。这块要动 WorkManager、通知、存储和任务表，单独一轮更稳。
- **云进度同步**：Voyage 有 `NovelProgressSync`、`NovelCloudBackupWorker`。我们只有本地阅读进度；云同步涉及账号和后端，不适合在阅读器 UI 这轮硬塞。
- **图片尺寸缓存**：Voyage 有 `imageSizes` / `imageFailures` / `cachedUrls`。我们的正文图片走 Coil，当前没有自己的尺寸表；要加需要改图片渲染层。
- **“仿真”翻页**：Voyage 的 `CURL` 是完整仿真书页卷曲；我们已有 `IOS_CURL`，但不是同一套实现。重写卷曲着色器和跟手物理，风险高于本轮收益。
- **五种动画**：我们已有 `TAP_ZONES / HORIZONTAL_SWIPE / IOS_CURL / COVER / SLIDE / VERTICAL_SCROLL`，本轮不重复造。

## 五、预期效果

- 阅读页底部不再像一条“系统栏”，而是浮在纸面上的工具卡；正文和控件之间不再硬切。
- 想确认“这一章读到哪”用本章；想确认“整本书读到哪”切全书，拖动可直接跨章。
- 下一章正文在进入本章 1.2 秒后就开始预取；正常阅读速度下，点“下一章”时缓存已就绪。
- 在线书退出章节再进入，命中 8 章内存缓存时不再读盘。
- 上一轮的分页缓存、保留旧页、章末按钮仍有效。

## 六、边界

- 未编译、未实机验证；以上是源码级改动，不宣称实测帧率或耗时。
- 全书进度拖动到“另一章”的在线章节时，仍跳到目标章开头；只有目标就是当前章时才按百分比落在当前页。跨章精确落点要再引入 `pendingChapterFraction` 和分页完成回调。
- 1.2 秒预取会增加一次后台请求；已用“非计费网络”限制，移动数据下不会预取。
- 内存正文缓存 8 章，长章节可能占用较多堆内存；如果实测 OOM，降到 4 章即可。

## 七、改动文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderModels.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderOnlineChapterTextCache.kt`（新增）
- `app/build.gradle.kts`（2.6.7 / vc35）
- `CHANGELOG_v2.3.md`

## 八、下一轮建议

1. 先在 ≥8 GB 机器编译，验证悬浮底栏、本章/全书切换、跨章拖动不崩。
2. 实测三件事：进入章节到可读的耗时、点下一章的耗时、全书拖动到第 50 章的耗时。
3. 如果在线书仍慢，下一步做“章节下载队列 + 目录缓存标记”，而不是继续加内存缓存。
4. 若要补 Voyage 的云进度，单独做账号/后端，不混在阅读器 UI 里。
