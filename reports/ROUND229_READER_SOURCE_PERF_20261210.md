# Round 229：阅读器卡顿、取链与聚合搜索修复

日期：2026-12-10  
范围：`app/src/main/java/com/toolbox/allinone/reader/`  
约束：本轮按要求**未执行 Gradle 编译**，只改源码。

## 1. 卡顿根因与处理

### 1.1 书源列表每次操作都全量解析

`ReaderBookSourceRepository.all()` 原来每次调用都会读取并解析全部书源（当前库 220 个），
每个书源还要走 `metadata()` + `runtimeConfig()` 的多次 JSON 序列化。`get(id)`、搜索、详情、
目录、正文都会调用它，等于每翻一章都重新解析 220 个书源。

处理：

- `all()` 增加进程内不可变快照 `cachedSources`，`persist()` 时失效。
- `ReaderLegadoBookSourceAdapter.metadata()` 增加现代字段快速路径，字段齐全时不再构造
  `BookSource`。
- `featureRules()` 改为直接扫描原始 JSON 字符串，不再生成运行时规则视图。
- 新增 `parseRawCached()` / `runtimeConfigCached()`（48 条 LRU），缓存
  「rawJson → BookSource / 规则视图」。

### 1.2 目录/搜索逐字段重建解析器

搜索每一行、目录每一章、发现每一本书，原来每个字段都 `new AnalyzeRule`，并且每次
`parseRaw()` 都会重新解析整份书源 JSON。上千章目录会反复解析整张目录页。

处理：

- 搜索行：一行一个 `AnalyzeRule`，标题/作者/地址/封面共用。
- 目录：整页一个 `AnalyzeRule`，逐章 `setContent(node)`，不再每章每字段重建。
- 发现分组：一行一个 `AnalyzeRule`。
- 正文：每页一个 `AnalyzeRule`，正文与下一页规则共用。

### 1.3 滚动时整页重组

`ReaderScreen` 原来每一帧滚动都写 `scrollPosition` 状态，并且顶部直接读取
`scrollState.value`、`firstVisibleItemScrollOffset` 计算进度，导致 3000 行阅读页
每像素重组一次。

处理：

- 像素位置改为「第几屏」状态 `scrollPageIndex`，只在跨屏时更新。
- 进度条按屏/页更新，不再逐像素读取滚动状态。
- 阅读进度落盘改为 `snapshotFlow` 信号 + `debounce(600)`，滚动停止后才计算字符位置。
- 书签保存仍使用实时 `scrollState.value`，保持兼容。

### 1.4 Rhino 与登录校验

- `ReaderRhinoEngine` 的 Rhino 上下文改为 `by lazy`：纯 CSS/JSON 书源不再为每个书源
  创建 Rhino 运行时。
- `ensureAuthentication()` 增加 5 分钟通过缓存，避免每章都执行 `loginCheckJs` 网络请求。
- 书源引擎池上限 8 → 14，配合聚合搜索 10 路并发。

## 2. 取链（目录/正文）修复

- `ruleToc.chapterName` 缺省 `text`，`chapterUrl` 缺省 `href`（Legado 默认值）。
- 章节节点自身没有 `href` 时，回退到节点内第一个 `a[href]`。
- 跳过同时包含多个链接、文本很长的目录容器节点，避免把整块目录当成一章。
- 正文规则结果为空或少于 120 字符时，启用通用正文启发式：
  常见正文容器选择器 + “文字最多、链接占比最低”的容器评分。
- 目录/详情页无章节时，也允许通用正文作为单章内容。
- `ruleContent.content` 为空不再直接报错，交给通用正文兜底。
- 详情页解析出的书名/作者/简介 HTML、目录 HTML 回填到 `ReaderSourceRuleData`
  （实现 `BaseBook`），使 `book.name` / `book.bookUrl` / `book.tocHtml` 等脚本可用。
- 正文解析注入 `chapter`（`BookChapter`），使 `chapter.title` / `chapter.url` 可用。

## 3. 聚合搜索

### 3.1 一个超时取消全部书源

原实现每个书源使用 `withTimeout(12s)`，但 `TimeoutCancellationException` 被
`catch (CancellationException) { throw }` 捕获后继续上抛，导致第一个慢书源超时就把整个
`coroutineScope` 取消，聚合搜索直接结束——表现为“搜不到”。

处理：

- 单源 `TimeoutCancellationException` 单独捕获，只跳过该书源。
- 只有真正的外部取消才继续上抛。

### 3.2 速度与展示

- 并发 3 → 10。
- 单源超时 12s → 8s；整体 30s → 24s。
- 聚合搜索只取每个书源第 1 页（单书源搜索仍可翻 3 页）。
- 结果按书源返回顺序**边搜边上屏**，不再等全部完成。
- 去重键：`customSourceId + bookUrl`。
- 新增进程内书源健康度 `ReaderSourceSearchHealth`：最近成功过的书源优先，连续失败/超时
  的排后；重启后重新学习。
- 新搜索发起后，旧搜索排队任务检测到 `requestId` 变化会主动退出，避免两批请求抢带宽。

### 3.3 搜索结果兜底

- 书名规则为空时，取节点内第一个 `<a>` 文本或首行文本。
- 书籍地址规则为空时，回退节点 `href` / 首个 `a[href]` / `url` / `bookUrl`。
- 过滤登录、注册、首页、上一页等噪声标题。

### 3.4 宽泛选择器与单篇书源

- 对 `bookList:"ul@li"` 这类会同时命中导航/分类/排行榜的规则，按父容器分组，
  优先选择“包含关键词的行最多”的那一组；分组不明显时保持原规则结果。
- 书籍/章节 URL 统一过滤 `category.php`、`tag.php`、`login`、`register`、`app=user`、
  `rank`、`bookcase` 等明显不是书页的地址。
- 搜索结果标题去掉“作者：/字数：”尾巴，并从行文本兜底提取“作者：xxx”。
- 目录节点如果书源显式写了 `chapterName` 却取不到标题，视为非章节节点跳过；
  避免 `chapterList:"div"` 把导航、相关推荐全变成章节。单篇书源因此会落到
  “正文”单章 + 通用正文解析，而不是生成一堆错误章节。
- 正文如果连续出现多个导航词（登录/注册/首页/分类/排行等），即使长度足够也重新跑
  通用正文解析，避免把整页导航塞进阅读页。

## 4. JS 规则兼容

- `page` 变量注入 JS 包装器；`{{page}}`、`{{page-1}}`、`{{page+1}}` 按实际页码替换。
- 搜索 URL 的 `{{page-1}}` / `{{page+1}}` 同样展开，兼容从 0 开始分页的站点。
- `source` 对象提供 `bookSourceUrl`、`getKey()`、`getVariable()`、`setVariable()`。
- `cookie` 对象提供 `getCookie()` / `setCookie()` / `removeCookie()`。
- 独立 JS 求值桥补 `java.encodeURI(value[, charset])`；`AnalyzeRule` 侧沿用
  `JsExtensions` 自带的同名方法。
- `AnalyzeRule` 的 `cookie` 绑定替换为 `ReaderRhinoCookieBridge`，直接读写该书源
  持久化 Cookie jar，而不是 Legado 全局 CookieStore。
- 搜索 URL 的结果优先级：脚本返回值 → `url` 变量 → `result` 变量。
- 目录/正文 JS 可读取 `book.name`、`book.author`、`book.bookUrl`、`book.infoHtml`、
  `book.tocHtml`、`chapter.title`、`chapter.url`。

## 5. 其他性能处理

- `ReaderPersistentCookieStore` 按书源缓存，引擎池 LRU 淘汰后重建不再重复解析 Cookie 存储。
- `ReaderRhinoEngine` 的 Rhino 上下文、`ReaderBookSourceAdapter` 的解析缓存、
  `ReaderBookSourceRepository.all()` 的书源快照均只初始化一次。
- 目录/搜索结果容器过滤先看文本长度再看链接数，避免对每个短节点做 `select("a")`。


## 6. 涉及文件

- `reader/ReaderBookSourceRepository.kt`
- `reader/ReaderLegadoBookSourceAdapter.kt`
- `reader/ReaderRhinoEngine.kt`
- `reader/ReaderHubScreen.kt`
- `reader/ReaderScreen.kt`

## 7. 未做

- 未执行 Gradle 编译、Lint、真机安装。
- 未对 220 个书源逐条做联网验收；站点可用性、Cloudflare/反爬仍取决于网络环境。
- 未改动 APK 版本号、签名与打包产物。
