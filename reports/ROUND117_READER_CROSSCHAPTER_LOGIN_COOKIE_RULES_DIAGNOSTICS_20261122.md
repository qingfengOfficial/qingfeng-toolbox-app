# Round117 — 跨章节阅读选区、批注、书源登录与请求诊断

日期：2026-11-22  
基线：Round116 完整源码包  
应用版本：2.3 / versionCode 5

## 实际修改

### 1. 跨章节双端点选择
- 新增 `ReaderTextAnchor(chapterIndex, charOffset)` 与 `ReaderCrossChapterSelection`；端点保留 Legado 兼容的 UTF-16 offset，并可按章节投影局部范围。
- 阅读视口长按创建双端点，拖动至相邻在线章节边界时可延伸；固定分页、纵向滚动、Curl 和普通分页 surface 共用跨章选区状态。
- 为跨章节选中文本加入有界文本缓存与拼接：最多 64 章、最多 20,000 字符；超过工作集/字符上限时不返回无界内容。
- 跨章批注保存起止章节与 offset，能在覆盖章节内加载和绘制；Round116 单章批注 JSON 保留兼容读取。新导出附带书籍标识，导入时拒绝不同书籍数据；同 ID 冲突按更新时间合并，时间相同时删除墓碑优先。

### 2. 系统选择与批注同步边界
- 阅读工具栏提供原生 Android `TextView` selectable 文本选择面板，面板中的系统选择手柄可用。
- Canvas measured glyph 本身的实时拖拽手柄仍是阅读器绘制层，不是 Android 原生 `SelectionActionMode` 直接附着在 Canvas glyph 上。
- 批注可以 JSON 导出/导入并合并，适用于用户在设备间手动传递；没有云端账户、后台同步或实时冲突订阅，因此不称为云端自动同步。

### 3. 持久化 Cookie 与动态请求
- 新增按书源 ID 隔离的 `ReaderPersistentCookieStore`，AES-GCM 加密 Cookie jar，使用 Android Keystore 密钥并将 sourceId 作为 GCM AAD。
- Cookie 匹配处理 domain、host-only、path、Secure、HttpOnly、Max-Age 和 Expires；最多保留 300 条 Cookie。重定向逐跳接收 Set-Cookie；书源常规 HTTP 与阅读 Rhino `java.ajax` 共用同一 CookieStore。
- 对 Expires-only Set-Cookie 增加显式日期解析并转换剩余 Max-Age；若存在 Max-Age 则按标准优先使用 Max-Age。新增纯 Kotlin 日期解析测试。
- Rhino AJAX 支持 GET/POST、自定义请求头、正文、字符集、受限重定向；请求体/响应体限额，禁止不安全请求头，跨主机不转发显式 Cookie/Authorization。读书 Rhino 与音乐 QuickJS 仍为独立引擎。

### 4. 登录型书源
- 新增常见 Legado `loginUi` JSON 表单解析，支持 text/password/select/toggle/button。
- 接入 `loginUrl`、`loginJs`、`loginCheckJs` 与登录按钮动作；URL 模板支持 `{{字段名}}` 替换，复杂 POST、动态参数和多请求流程可通过 Rhino loginJs / `java.ajax` 实现。
- 只有用户主动勾选“在本机记住登录信息”才会把表单字段写入独立 Android Keystore AES-GCM 加密凭据存储；可按书源清除保存凭据。Cookie jar 与登录凭据分别存储。
- 在来源请求前检查 `loginCheckJs`；若判定会话无效且存在用户选择保存的凭据，则尝试自动登录刷新。没有 `loginCheckJs` 的站点只能在 Cookie 已过期/缺失时尝试重新登录，无法可靠识别服务器提前撤销的仍未过期会话。

### 5. 可视化规则与在线诊断
- 书源编辑器增加基本信息、搜索、详情、目录、正文、发现、登录七组常用规则字段；未识别字段保留，高级 JSON 模式仍可编辑完整结构，bookSourceUrl 不在可视字段中更改。
- 在线诊断为用户主动触发的网络操作：以“测试”为搜索词，继续请求首条书目的目录与首章正文，并分别记录阶段结果/错误；导入书源时不自动访问网络。

## 文件范围

- 新增：`ReaderCrossChapterSelection.kt`、`ReaderPersistentCookieStore.kt`、`ReaderCookieExpiry.kt`、`ReaderSourceLogin.kt`、`ReaderVisualRuleEditor.kt`。
- 修改集中在阅读器：`ReaderScreen.kt`、`ReaderPaginatedSurface.kt`、`ReaderIosCurlPaginatedSurface.kt`、`ReaderAnnotationStore.kt`、`ReaderBookSourceRepository.kt`、`ReaderRhinoEngine.kt`、`ReaderHubScreen.kt`、`AppVersion.kt`。
- 更新 Round117 公告、变更记录、发布说明和回归测试。
- 与 Round116 压缩包逐文件内容比对：17 个已有文件有变更；0 个文件从基线消失；未发现音乐/视频路径或 Music/Video 命名文件被修改。Gradle Wrapper 配置未变。
- 未变更下载 URL schema；未新增下载直链加密；未迁移旧下载任务；YunX、LocalSend、云枢及音乐/视频 UI 未改。

## 验证

| 测试组 | 结果 |
|---|---:|
| Round109 Legado 书源契约 | 14/14 |
| Round109 iOS Curl 集成 | 17/17 |
| Round110 Curl 手势 | 16/16 |
| Round111 阅读绘制 | 33/33 |
| Round112 HTML 分页 | 39/39 |
| Round113 HTML/EPUB 合约 | 29/29 |
| Round113 EPUB 2/3 结构夹具 | 12/12 |
| Round114 SAF/纵向阅读 | 24/24 |
| Round115 连续选区 | 20/20 |
| Round116 批注/AJAX/Cookie | 23/23 |
| Round117 本轮完整性契约 | 38/38 |
| Rhino 生命周期/引擎隔离 | 10/10 |
| 跨章节 UTF-16 模型 JVM smoke | 14/14 |
| Cookie Expires JVM smoke | 6/6 |

以上共 283 项主契约/JVM 检查，另有 EPUB 2/3 结构夹具 12 项；详见 `ROUND117_REGRESSION_TESTS_20261122.txt`。

离线质量门禁：XML 151/151；Kotlin 458 个文件；Composable destination 80 个、重复路由 0；资源引用 158 个、未解析 0；错误 0、警告 0。该门禁为源码静态扫描，不代表 Kotlin Android 插件完成编译。

## 未能完成的真实验收与明确限制

- `./gradlew :app:compileDebugKotlin --stacktrace` 已实际执行；Wrapper 下载既有 `gradle-9.0.0-all.zip` 时 `mirrors.cloud.tencent.com` DNS `UnknownHostException`，Gradle 未启动。镜像地址未修改；没有 Android 全工程编译结果、APK 或真机测试。
- 本轮未对任意真实书源站点执行在线登录/搜索诊断。应用内在线诊断功能已接入，但必须由用户点按后访问目标书源；没有网络连通性和真实账号结果可作保证。
- 登录 UI 覆盖常见 Legado JSON 表单，不等于任意站点适配。图形验证码、短信/邮件验证码、第三方 OAuth、私有签名/多步风控仍需书源专用脚本。
- 自动刷新依赖站点提供有效 `loginCheckJs`；若服务器撤销仍未过期的 Cookie 且无状态检查规则，客户端无法仅凭 Cookie expiry 推断其已失效。
- 系统原生选择手柄在独立 TextView 选择面板中可用，Canvas 文字行内手柄仍非系统原生；跨章节选区缓存与批注锚点限制为最多 64 章。
- 批注同步当前是 JSON 文件/文本导出与导入合并，不是网络实时同步。
- 可视化编辑器覆盖常用规则字段；未知/复杂规则可在高级 JSON 编辑，不提供脚本 IDE、断点调试或浏览器级预览。

因此 Round117 是实际完成这些源码接线和可离线验证部分的完整源码候选，不应描述成 Android 已编译、真机验收或任意站点均可用的正式发行版。
