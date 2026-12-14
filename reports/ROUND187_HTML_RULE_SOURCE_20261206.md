# Round187：HTML/CSS 规则源

- 日期：2026-12-06
- 版本：v2.9.5 / versionCode 58
- 模块：清风影厅 / 视频接口
- 前置：Round185 苹果CMS 剧集与聚合搜索；Round186 DLNA 投屏

## 1. 来源与取舍

Round185 的 opencode 只读审查把“HTML 规则源”列为 P0-2：Voyage 有 `HtmlSource`，清风此前只有 JSON 和苹果CMS。本轮补上静态 HTML/CSS 规则源，但不复制 Voyage 的 WebView 嗅探、JavaScript 执行、第三方站点规则或片源域名。

## 2. 本轮新增

### 2.1 数据模型与持久化

`VideoApiSource` 新增 6 个 HTML 字段：

- `htmlItemSelector`：列表条目选择器，必填。
- `htmlTitleSelector`：条目内标题选择器。
- `htmlLinkSelector`：条目内链接选择器；留空时使用条目本身。
- `htmlCoverSelector`：封面选择器；支持 `src`、`data-src`、`data-original`、`data-lazy-src`。
- `htmlDescriptionSelector`：简介选择器。
- `htmlEpisodeSelector`：单条目内选集链接选择器；留空按单条直链处理。

`VideoCenterStore` 的 `parseSources`、`saveSources`、`exportSources` 全部读写这些字段；导入导出 `.ovp` 时不会丢失规则。校验条件：

- 类型允许 `JSON`、`CMS`、`HTML`。
- HTML 必须有条目和标题选择器。
- 六个选择器各不超过 300 字符。
- endpoint 仍须 HTTPS，HTTP 仅限本机/私有局域网。

### 2.2 抓取与解析

新增 `fetchHtmlEntries`：

- 使用 Jsoup 1.18.3 抓取静态 HTML，`maxBodySize = 4 MiB`，12 秒超时。
- `followRedirects(false)`；3xx 明确报错，避免请求头被转发到其他主机。
- `{keyword}` / `{page}` 模板替换；没有模板时自动追加 `keywordParam` / `pageParam`。
- 条目最多 100 条；选集最多 500 条。
- 标题、链接、封面、简介均由 CSS 选择器读取；相对地址用 Jsoup `absUrl` 解析。
- 单条目内若选集选择器命中多个链接，生成一条 `VideoCmsLine("HTML")`，搜索卡片显示“N 线 · M 集”，可进入 Round185 的剧集详情与选集播放。
- 只接受 HTTP(S) 链接；`javascript:`、`data:`、本地文件会被跳过。

### 2.3 编辑器与规则测试

- 接口编辑器新增“HTML 规则”类型；切换到 HTML 后强制 GET，并显示 HTML 专用字段。
- 新增“测试关键词 + 测试规则”：
  - 先检查条目选择器和 endpoint。
  - 在 IO 线程请求并解析，显示条目数、首条标题和集数。
  - 失败显示请求/选择器错误，不写入接口。
- 首页接口卡、接口详情、接口管理卡均显示 HTML 类型与规则摘要。

## 3. 源码变更

- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterStore.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoApiHome.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- 修改 `app/build.gradle.kts`

## 4. 验证

- `:app:compileDebugKotlin`：通过（Round187 首次接入、规则测试接入、版本 bump 后各一次）。
- `:app:assembleDebug`：通过（BUILD SUCCESSFUL，4m 36s）。
- 产物：`app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`，172 MB。
- `aapt2 dump badging`：`com.toolbox.allinone`，versionCode 58，versionName 2.9.5，minSdk 29，targetSdk 35。
- 离线质量门禁：XML 157/157 解析通过，Kotlin 524 个文件扫描，101 个 Composable 目的地无重复路由，146 个资源引用无未解析项；`style/Theme.ToolboxApp` 多限定符重复为项目既有告警。
- 未做真实站点逐站验收；需要用户提供有权访问的静态 HTML 页面。动态渲染、登录墙、付费墙、强反爬页面不在支持范围。

## 5. 边界

- 不执行 JavaScript，不打开 WebView，不自动嗅探媒体地址。
- 不内置任何站点规则、第三方片源域名或选择器模板。
- 只解析单条目内选集；不自动进入详情页抓取嵌套选集，避免一次搜索产生大量请求。
- 分页依赖站点自身的页码参数；不是所有站点都使用 `page` 语义。
- 解析结果依赖站点 DOM 稳定性；改版后需要用户更新选择器。

## 6. 下一步

1. P1：离线下载队列 + 离线片库。
2. P1：IPTV EPG + 健康巡检 + 多线路。
3. P1：发现/榜单/想看。
4. P2：短剧竖屏连续播放。
