# Round142 报告：阅读器三处缺陷 + 云枢网页访问（v2.4.1 / versionCode 16）

## 一、小说搜索「只出一部分」

原实现有三重截断，任意一条都会让结果看起来“不全”：

1. **搜索地址分页被写死**：`{{page}}` 在构造请求时固定替换成 `1`，书源有多页也只取第一页。
2. **单页上限 24 条**：`MAX_SEARCH_RESULTS = 24`。
3. **聚合搜索预算过小**：`withTimeoutOrNull(15_000)` + 每源 7.5s + `Semaphore(2)`，30 个书源里排在后面的基本等不到。

处置：

- `prepareSearchRequest(config, query, page)` 接受页码，`{{page}}` 正确替换。
- `search()` 拆成「单页 `searchPage()` + 分页聚合」：书源 `searchUrl` 含 `{{page}}` 时最多翻 `MAX_SEARCH_PAGES = 3` 页，按书籍地址去重，遇到空页或无新增即停。
- 单页上限 60，聚合预算 30 秒、并发 3、书源上限 60；超时仍保留已完成结果并提示。

## 二、目录只有一节

根因是**缺少 Legado 默认值**：

- Legado 中 `ruleToc.chapterName` 缺省为 `text`，`chapterUrl` 缺省为 `href`；
- 本项目把两者当空字符串处理，于是 `urlRule.isBlank()` → `rawUrl = ""` → `continue`，所有章节被丢弃；
- 章节列表为空，落到兜底分支 `listOf(ReaderSourceChapter("正文", tocUrl))`，界面上就是“只有一节”。

处置：

- `chapterName` 缺省 `text`，`chapterUrl` 缺省 `href`（原文保留在 `chapterNameRule` / `urlRuleRaw`）。
- 章节去重从“仅按 url”改为“url + 标题”，避免同一 URL 多章被合并成一节。
- 新增通用目录兜底 `extractGenericToc()`：规则只解出 ≤1 节时，在目录页里找命中「第N章 / 第N回 / 序章 / 楔子 / 尾声 / 番外 / Chapter N / 纯数字编号」的链接，取这些链接最集中的父容器，少于 5 条不采信，防止把导航栏当目录。

## 三、打开阅读 404

三个真实成因分别处理：

1. **缺 Referer**：不少站点按来源判定，缺 Referer 直接 403/404。`readChapter` 现在在书源未声明 Referer 时，自动补书籍页地址。
2. **URL 未清洗**：目录里常见 `&amp;`、包裹引号、换行、协议相对地址 `//host/path`。`resolveUrl()` 统一规范化，避免把脏字符带进请求。
3. **错误不可读**：原来只有 `HTTP 404`。现在输出 `HTTP 404 host/path，该地址在站点上不存在，多半是目录/章节规则生成的链接有误`；403 指向 Referer/Cookie/登录，429 提示频率限制。

## 四、云枢网盘分享的网页

### 原有设计的问题

- 二维码里是 **JSON 配对串**（`CloudLanPairing.toJson()`），不是网址，任何相机/浏览器扫了都没有可打开的页面。
- 唯一的服务端口是 **TLS + 自签证书**，浏览器会直接拦证书；且 `/` 与 `/index.html` 的响应写死为 404（“不提供网页访问”）。
- 因此“扫码打开网页”在设计上就不可能成立。

### 现在的做法

- 新增**明文 HTTP 网页通道**：与 TLS 通道同目录、同访问码，独立随机端口，仅绑定局域网地址。
- 二维码/链接格式：`http://<IP>:<web端口>/s/<访问码>`，其中 `/s/<token>` 302 跳到 `/index.html?t=<token>`，短链更适合二维码。
- 新增 `CloudLanWebPage`：单文件 HTML，内联 CSS/JS，**零外部依赖**（无 CDN、无外链字体），断网局域网也能渲染。
  - 目录浏览 + 面包屑导航 + 文件大小/类型图标
  - 文件下载走 `/download?id=`，保留 Range 支持（大文件可断点）
  - 访问码失效时页面内直接补输，不必重新扫码
- 服务端接口：`/api/list`、`/api/info`、`/download`、`/favicon.ico`；访问码接受 `?t=`、`?token=`、`X-Share-Token`、`Bearer` 四种来源。
- “本机共享”页新增**网页访问**卡片：地址展示、一键复制、二维码展示。
- TLS 通道的 `/` 也改为返回同一页面（用户手动信任证书时可用），原生客户端 API 不变。

## 五、验证

- `:app:assembleDebug` 成功；单测 **61 个全通过**（新增 `CloudLanWebPageTest` 3 个：无外链、接口路由、访问码处理）。
- 版本 2.4.1 / versionCode 16。
- arm64 APK 176,067,034 字节，SHA-256 `106ecb10…7c2510ea`；universal 216,795,872 字节，SHA-256 `f865e912…9daca75`。

## 六、使用与排查

1. 打开「文件工具 → 云枢局域网共享 → 选择目录 → 启动」，在“网页访问”卡片点“显示二维码”。
2. 另一台手机/电脑扫码，或把地址粘到浏览器。**必须在同一 Wi-Fi**，且共享端不要息屏太久（服务持有唤醒锁，但部分 ROM 仍会杀后台）。
3. 页面打不开时的自查顺序：
   - 浏览器显示“访问码无效” → 共享重启过，重新扫码；
   - 一直转圈 → 检查两台设备是否同一网段（如一台在 5G、一台在 Wi-Fi）；
   - 页面能开但列不出目录 → SAF 授权已失效，重新选择共享目录。
4. 阅读器侧若仍报 404，把日志控制台「应用日志」里那行 `HTTP GET host/path → 404` 发我，可以直接定位到具体站点与规则。

## 七、产物

- arm64 / universal / x86_64 APK
- 源码包 + `PACKAGE_FILE_INDEX.sha256`