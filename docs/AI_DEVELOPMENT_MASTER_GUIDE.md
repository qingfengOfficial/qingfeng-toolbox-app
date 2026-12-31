# 清风工具箱 v2.3 全项目开发总文档（AI 协作版）

- 文档日期：2026-12-03
- 当前源码候选：**Round134**
- 应用版本：`versionName=2.3` / `versionCode=5`
- 当前基线：Round133 源码包 + Round134 可构建基线与 JVM 测试起步
- 面向对象：接手本源码包的开发者、代码审查者和其他 AI 编程代理
- 文档性质：源码导航、架构约束、已完成功能、已知缺口、验证流程和交付规则；不是 APK/真机验收报告

> **第一原则：先读当前源码，再读本文。** 本文基于本包实际文件整理。旧轮次记录可能保留了当时已经被后续轮次替代的设计（尤其是 LocalSend Flutter/AAR 路线）。发生冲突时，以当前源码、当前构建配置和最新 Round 报告为准，并在改动中修正文档，不要照搬历史计划。

## 1. 项目定位与不可越过的产品边界

清风工具箱是独立 Android 工具集合代码库，采用 Kotlin、Jetpack Compose、单 Activity 和模块化功能页面。它**不是旧版 ADB 工具箱**，不得把两套工程合并。

本项目包含多个相互独立的领域：音乐、阅读、视频、网盘解析、局域网传输、文件管理、天气、小组件、闹钟、健康、转换、生活工具等。任何单一功能整改都不得为了简化而删除或替换其他功能。

### 1.1 用户已明确的长期约束

1. Android Gradle 编译、APK 打包、安装和真机验收由用户本人执行。AI 负责源码修改、静态检查、回归脚本、文档、源码索引和源码包；不要擅自启动 Gradle、生成 APK 或把静态检查称为完整构建通过。
2. 不修改 Gradle 镜像源、Gradle Wrapper、AGP、Kotlin 或依赖版本，除非用户明确授权。当前项目配置需要按实际文件读取，不能套用旧文档中的版本。
3. 不接入 Boom。LocalSend 不接 AAR、不接 Flutter，不要求用户编译上游 App；当前清风快传采用原生 Kotlin 核心。
4. 清风快传和云枢局域网共享是两个不同传输模式：前者负责主动设备互传，后者负责只读目录共享/浏览/下载。共享入口不等于共享协议、账号或任务状态。
5. YunX 是独立 `:feature-yunx` 业务模块，集成到清风宿主中。不得把 YunX 的介绍页/图标直接当作清风主界面；内嵌工作区沿用清风宿主体验，但业务逻辑继续由 YunX 模块管理。
6. **YunX 原始下载直链字段不加密改造，不迁移旧下载记录，不更改 `DownloadTaskEntity` 中原始 URL/任务结构。** 登录凭证等受保护数据沿用模块既有安全存储；不能把这条限制误解成所有账号凭证都不加密。
7. 音乐 QuickJS 与阅读 Rhino 必须保持独立：不共享 JS 引擎、脚本上下文、规则模型、Cookie 会话或解析入口。
8. 阅读器当前交付范围收敛为核心书源链路：书源搜索、书籍信息/详情、目录、章节正文和必要诊断。不要自行扩展成完整阅读器重构，不要以此为由调整音乐或视频。
9. 版本号暂时保持 v2.3 / versionCode 5。Round 增量不代表用户已发布新 APK。
10. 源码包本地归档超过 5 份时，只在本地交付目录中清理最旧归档、保留最新 5 份。不要声称可以删除聊天附件或用户资料库中的历史文件。

## 2. 当前工程与构建基线

| 项目 | 当前源码配置 |
|---|---|
| Gradle 根项目 | `ToolboxApp` |
| Android applicationId / namespace | `com.toolbox.allinone` |
| minSdk | 29（Android 10） |
| targetSdk | 35 |
| compileSdk | 36 |
| Java / Kotlin JVM target | 17 |
| Android Gradle Plugin | 8.13.2（`build.gradle.kts`） |
| Kotlin Android / Compose 插件 | 2.4.21（`build.gradle.kts`） |
| Gradle Wrapper 分发 | 9.0.0（`gradle/wrapper/gradle-wrapper.properties`） |
| Compose BOM | 2026.06.01（`app/build.gradle.kts`；2026.12.00 需 AGP 9.1 + compileSdk 37，当前工具链暂不兼容） |
| 应用版本 | 2.3 / 5 |
| Room 主应用数据库 | version 8，schema 导出到 `app/schemas/` |
| YunX 数据库 | 独立 `AppDatabase`，version 24 |

**重要版本文档校正：** 一些早期文档还写 Kotlin 2.1.0、Gradle 8.11.1 或更早的门禁计数；不要把历史构建记录视为当前构建配置。当前版本以 `build.gradle.kts`、`app/build.gradle.kts` 和 `gradle/wrapper/gradle-wrapper.properties` 为准。当前 Wrapper URL 使用腾讯镜像，未经用户明确要求不得变更。

### 2.1 Gradle 模块

`settings.gradle.kts` 当前仅 include：

- `:app`：主 Android 应用。
- `:module-chart`：图表 Android Library。
- `:feature-yunx`：YunX Android Library。

不要把目录 `integrations/localsend/` 误判为当前 Gradle 子模块；当前清风快传原生 Kotlin 实现存在于主应用源码。

### 2.2 打开工程与密钥

1. 解压源码包，以含 `settings.gradle.kts` 的目录作为 Android Studio 工程根目录。
2. 根据 `local.properties.example` 配置本机 Android SDK；不要把实际 `local.properties` 放入源码包。
3. Release 签名配置通过本地 `local.properties` 或环境变量提供。不得提交 keystore、密码、Token 或真实账号凭证。
4. 不要修改 `gradle-wrapper.properties` 的镜像 URL 来规避环境问题；编译由用户执行。

## 3. 架构总览

### 3.1 应用启动和依赖组装

- `app/src/main/java/com/toolbox/allinone/ToolboxApp.kt`：Application 初始化，包括 CrashReporter、通知渠道、小组件刷新、天气 Worker、音乐运行时及 YunX Runtime。
- `MainActivity.kt`：单 Activity 宿主。
- `ui/MainScreen.kt`、`ToolboxApp.kt` 与导航相关文件：Compose 页面宿主、主题和路由。
- `core/AppContainer.kt`：应用级依赖门面，只持有 `applicationContext`，按需懒加载其他容器。
- `core/DataContainer.kt`：Room、Repository 和持久化数据依赖。
- `core/DomainContainer.kt`：UseCase/Gateway/领域契约。
- `core/SystemContainer.kt`：Android 系统能力，如红外服务。
- `reader/ReaderRuntimeContainer.kt`：Reader 专属书源 Repository 与 Rhino 引擎池。

依赖方向应保持清晰：UI → Domain/Gateway → Repository/Data；系统服务应由 System/应用生命周期持有。避免在 Composable 中直接创建 Room、长生命周期 Service 或阻塞 I/O。

### 3.2 异步与生命周期约定

- Room suspend API、SAF 查询、文件读写、网络请求和大 JSON 读写必须从协程执行；耗时操作使用 `Dispatchers.IO`。
- Compose UI 只维护展示状态和用户事件；避免在主线程执行大文件遍历、Provider 查询、压缩、网络或数据库 I/O。
- 长任务必须明确取消、超时、失败、临时文件清理和恢复语义。取消协程不必然等于底层 Socket/系统任务已经停止，必须按实际实现判断。
- Activity/Screen 重建后，持久运行状态应从服务/数据库/WorkManager/系统任务真实读取，不能根据 Composable 是否存在推定任务停止。
- 需要持久授权的 SAF URI，只有在 `takePersistableUriPermission` 成功后才能保存；读取时仍需校验 Provider 是否撤销权限。

## 4. 目录结构和源码地图

| 路径 | 用途 |
|---|---|
| `app/` | 主 Android 应用源码、资源、Manifest、Room schema、本地 JAR 和 ProGuard 规则 |
| `module-chart/` | 图表模块 |
| `feature-yunx/` | YunX 解析、账号、下载、预览与设置模块 |
| `integrations/localsend/` | LocalSend 上游协议参考/来源资料；不是当前 Flutter/AAR 构建依赖 |
| `third_party/`、`licenses/` | 第三方源码、许可证和归属材料 |
| `docs/` | 架构、设计、审计、兼容性、发布和 AI 协作文档 |
| `reports/` | 当前 Round 报告、验证记录；`reports/history/` 按主题保存历史资料 |
| `tools/` | 当前离线测试、源码契约、质量门禁和维护脚本 |
| `tools/legacy/` | 历史测试快照；只用于追溯，不是当前测试入口 |
| `app/src/main/java/com/toolbox/allinone/core/` | 容器、应用版本、权限与崩溃处理等基础能力 |
| `app/src/main/java/com/toolbox/allinone/data/` | 数据库、DAO、Repository 与持久化实现 |
| `app/src/main/java/com/toolbox/allinone/domain/` | Gateway、UseCase、领域模型 |
| `app/src/main/java/com/toolbox/allinone/ui/` | 主页面、工具中心、导航与主题 |
| `app/src/main/java/com/toolbox/allinone/media/` | 音乐、视频与媒体运行时 |
| `app/src/main/java/com/toolbox/allinone/reader/` | 清风阅读器的宿主页面、书源仓储、运行时和适配层 |
| `app/src/main/java/io/legado/` | 阅读器所用 Legado 规则/数据/布局运行代码及相关移植实现 |
| `app/src/main/java/com/toolbox/allinone/filetools/` | 文件管理、预览、转换和传输 |
| `app/src/main/java/com/toolbox/allinone/weather/` | 天气 Provider、缓存、后台刷新和定位相关代码 |
| `app/src/main/java/com/toolbox/allinone/widget/` | RemoteViews 小组件及 Glance 试点 |

### 4.1 音乐

主要入口/实现位于 `app/src/main/java/com/toolbox/allinone/media/`：

- `MusicHomeScreen.kt`、`MusicSearchScreen.kt`、`MusicLibraryScreen.kt`、`PlaylistScreen.kt` 等负责各工作区 UI。
- `LxRuntime.kt` 管理音源运行时与按 sourceId 管理的 JS 引擎。
- `LxJsEngine.kt` 使用 `QuickJSContext`，属于音乐独占运行时。
- `LxMusicResolver.kt` 与音乐请求/播放相关类负责解析结果、歌词、封面和播放链路。
- `MusicPlaybackService.kt` 管理后台播放/媒体会话相关能力。

修改音乐必须先跟踪音乐自己的调用链；禁止将 Reader Rhino 代码移入音乐，反之亦然。

### 4.2 阅读器（当前范围：核心书源链路）

宿主层在 `app/src/main/java/com/toolbox/allinone/reader/`，Legado 规则/实体和底层实现位于 `app/src/main/java/io/legado/`。

主要入口：

- `ReaderHubScreen.kt`：书架/书源入口和搜索交互。
- `ReaderBookSourceRepository.kt`：书源持久化、搜索、详情、目录、章节内容等核心链路。
- `ReaderRuntimeContainer.kt`：应用级书源 Repository 与引擎池。
- `ReaderRhinoEngine.kt`：Reader Rhino JS runtime；每个书源引擎实例隔离。
- `ReaderSourceResponseDecoder.kt`：HTTP 响应字符集/压缩解码。
- `ReaderPersistentCookieStore.kt`、`ReaderSourceLogin.kt`：书源 Cookie 与登录流程。

核心主链应是：导入/启用书源 → 按来源搜索 → 获取书籍信息 → 获取目录 → 加载章节正文。搜索、详情、目录、正文必须复用正确的 sourceId、bookUrl 和该书源会话。已停用书源不应发起认证/正文请求。

Reader 使用随包 Rhino/Legado 规则体系；不要调用音乐 `LxRuntime`/QuickJS。用户当前不要求在本轮扩展阅读渲染、手势、主题或复杂同步系统；其他老功能不应被无关改动破坏。

**安全限制：** 用户导入书源 JS 应视为不可信代码。网络目标、重定向、响应体限制已在工程中存在，但不能因此声称 Rhino 同步 JS 执行具备可证明的强制硬超时终止。真实站点规则仍需实机在线验收。

### 4.3 视频

主要文件：

- `media/VideoCenterScreen.kt`：视频 UI、搜索、海报墙、播放页、队列交互、服务器/接口配置与播放器控制。
- `media/VideoCenterStore.kt`：JSON/SharedPreferences 持久化、迁移和播放进度。
- `media/VideoDownload.kt`：Round133 新增的系统直链离线下载适配层。
- `docs/video-client/ovp-v1.schema.json`：当前 OVP 配置载荷结构。
- `docs/audits/VIDEO_CLIENT_FEATURE_COMPLETION_20261011.md`：视频模块历史审计；Round133 当前状态补充优先于其中旧结论。

视频使用独立影院配色和 Media3。已实现的播放能力以 `VideoCenterScreen.kt` 当前源码为准，包括播放队列上一条/下一条、可选自动播放下一条、进度保存、字幕/音轨/画质/画面比例等控制。不要根据旧审计里“队列尚未实现”的文字误删已有能力。

Round133 下载能力仅支持**渐进式单文件 HTTP(S) 直链**，扩展名白名单为 MP4/M4V/MKV/MOV/WebM/AVI/TS/3GP/MPEG/MPG。HLS/DASH 清单、未知扩展名、本地媒体被拒绝；任务交给 Android `DownloadManager`，保存到公共 Movies 下的“清风影厅”目录。系统通知/下载管理器负责下载进度与完成状态，当前未增加应用内独立下载任务管理页面。请求头限长、限数量、限制非法换行和系统保留头；调用 `headersForVideo()` 并仅对与来源同源的请求附加来源凭证。

未完成项不能被此功能覆盖：HLS/DASH 离线分片下载与封装、DRM 离线、投屏/投送、WebDAV/iCloud 同步、Trakt、OVP Ed25519 签名校验、插件运行时/权限网关、电视 DPAD/遥控器焦点流、手势亮度音量与双击/长按控制、完善的 TMDB 元数据绑定和跨设备进度同步等。

### 4.4 YunX 网盘解析

- Gradle 模块：`:feature-yunx`。
- 上游基线：YunX 1.3.1，根项目许可证与第三方许可证必须按 `THIRD_PARTY_NOTICES.md`/模块许可证执行。
- 独立数据库 `feature-yunx/src/main/kotlin/com/yunx/app/data/db/AppDatabase.kt`，当前 schema version 24；账号、解析、下载任务和设置数据域不与清风快传共享。
- 清风入口：`filetools/panresolver/` 和宿主 Compose/Activity 集成；YunX 自己的工作区代码位于 `feature-yunx/src/main/kotlin/com/yunx/app/`。
- 平台解析/账号/下载/预览能力以 YunX 当前源码和报告为准；Round127–130主要在清风内嵌 Compose 展示层增加品牌化说明、任务卡片和转存目录摘要，没有替换原业务流程。
- `DownloadTaskEntity`、原始 `downloadUrl`、旧下载记录和 schema/migration 是兼容边界；不要擅自加密该直链字段或迁移已有任务。
- Gopeed 页面/桥接代码存在，但可选 native kernel 二进制未随当前上游源码完整提供。未导入可用的设备 ABI 内核前，不得把 Gopeed 引擎标记为可用/已验收。不要为此引入 LocalSend AAR 或 Boom。

### 4.5 局域网传输

传输中心入口在 `app/src/main/java/com/toolbox/allinone/filetools/`。

- `LanShareService.kt`、`FileShareScreen.kt`：清风快传的原生 Kotlin/Compose LocalSend v2.2 核心实现，覆盖设备发现/注册、文件/文件夹发送接收、接收审批、取消、进度、完整性校验、设备信任和历史。
- `CloudLanShareService.kt`、`CloudLanShareScreen.kt`：云枢目录共享服务/界面；用户选择 SAF 根目录，提供目录浏览与下载，保持只读的服务端边界。
- `LocalTransferCenterScreen` / `LocalSendHostEntryScreen` 等：统一入口/宿主导航。具体路由以当前主导航代码为准。
- QF Resume V1 是清风自有扩展，只在对端能力协商且 mTLS/证书信任条件满足时启用；它不是 LocalSend v2.2 标准协议。
- `integrations/localsend/upstream/packages/core` 仅作为协议参考及许可证/来源记录；当前工程不需要 Flutter AAR，不应重新添加 MethodChannel/Flutter add-to-app 构建链。

严禁混淆：LocalSend 文件互传、云枢局域网目录共享、互联网网盘解析和旧云端 E32 数据都属于独立业务/协议。可以共用系统文件选择器或底层通用工具，不得共用账号 token、设备信任或任务表。

### 4.6 文件管理/转换

主要位于 `filetools/`：

- `FileBrowserScreen.kt`：SAF 文件管理器。
- `FileViewerRoute.kt`、`UniversalFileViewerScreen.kt`、`FilePreviewScreen.kt`：文件查看/预览分发。
- `ConversionTaskScreen.kt`、`BatchTaskScreen.kt`、`BatchFileUseCase.kt`：转换/批处理任务。
- `cloud/`：历史 E32 网盘代码，保留便于迁移审计；是否暴露入口以当前导航为准。
- `cloudlan/`：云枢 LAN 共享，不等同于互联网网盘。
- `panresolver/`：互联网网盘解析入口，宿主集成 YunX。

Round131 已为 SAF 递归属性统计与 ZIP 创建增加条目数、深度、总字节预算、取消检查和重复目录引用检测。修改 ZIP/递归 I/O 时应保留私有临时归档、完整成功后再写入目标的提交边界，以及失败时清理策略。

### 4.7 天气

- `weather/WeatherService.kt`：Provider 请求、解析、回退与诊断。
- `weather/WeatherProviderSettings.kt`：Provider 配置与展示名称。
- `WeatherScreen`/相关状态和缓存类：页面、数据展示、缓存和定位流程。
- 当前源码已包含自动、和风天气、Open-Meteo、Visual Crossing、WeatherAPI.com 与自定义接口路径；每个 Provider 的字段支持程度以实现为准。
- Round132 新增只读连通性测试、实际来源/回退和分项降级诊断、缓存时间与来源说明。诊断请求不应覆盖未保存配置或泄露完整 URL/API Key。
- 不应仅因为旧路线规划而宣称 MET Norway/OpenWeather/Meteosource/Tomorrow.io/NOAA 已接入。

### 4.8 其他功能

- `clock/`、`automation/`、`health/`、`lifetools/`、`infrared/`、`statistics/`：闹钟/自动化、健康、生活工具、红外和统计。
- `widget/`：RemoteViews 小组件与单独 Glance 试点。Glance 试点不得无验证替换现有 RemoteViews providers。
- `security/`、`core/permission/`、`core/`：安全存储、权限、CrashReporter、AppVersion 等基础组件。
- `ui/theme/` 与 `ui/animation/`：应用全局基础主题/动画 token。音乐、阅读、视频仍保持各自专属 UI 风格；共享基础 token 不代表强制统一界面。

## 5. 数据、网络和安全约束

### 5.1 数据库与存储

- 主应用 Room：`data/db/AppDatabase.kt`，版本 8；必须同时维护 Entity、DAO、Migration 和 `app/schemas/` 导出 schema。
- YunX Room：独立版本 24；不要混入主应用 Room，也不能为了清理而丢弃旧下载记录。
- 部分功能仍使用 SharedPreferences/JSON 作为持久化方式，须检查序列化兼容与读改写竞态。
- SAF 数据 URI 不等同于普通文件路径；不要把 `content://` 转成 `/storage/...` 猜路径。
- 用户文件写入应采用临时文件/完整校验/原子发布或等价安全策略，避免失败时留下伪成功文件。

### 5.2 凭据和日志

- `SecureVaultStore` 为主应用安全存储入口，按当前实现使用 Android Keystore 保护敏感值。
- YunX 账号和平台凭据由其模块安全仓储负责；不可因为直链字段不加密要求而撤销凭证保护。
- URL 中可能有签名参数、Cookie、Token、用户 ID；不得把原始下载地址/Authorization/Cookie 写入常规日志、异常详情、公告或源码报告。
- 诊断日志应脱敏；测试使用假 Token/假域名/假账号。
- Release 签名密钥、真实配置和 `local.properties` 永不进入源码包。

### 5.3 网络输入

- 继续沿用现有 URL 安全校验：公网普通 HTTP 不放行，仅 HTTPS；HTTP 仅允许 loopback/私有局域网地址的既有策略。
- 限制请求头数量、名称、长度和换行；禁止覆盖 Host、Content-Length 等传输层保留头。
- 限制 JSON/HTML 响应体、压缩后的响应体和重定向数量；不能把一次静态测试等同于防止所有 DNS 重绑定/SSRF 的完备网络隔离。
- 处理跨域 CDN 时不得把原始源站凭据发送到其他 origin。视频 `headersForVideo()` 已按 scheme/host/effective port 限定来源请求头。

## 6. UI/交互规范

1. 音乐、阅读、视频保持各自的信息架构和主题；视频不是音乐播放器换皮，阅读不是统一媒体列表。
2. 不使用 Emoji 充当常规功能图标，优先使用项目现有 Material/Lucide 等图标系统。
3. 重要操作需有清晰状态：加载中、空状态、成功、错误、部分成功/备用源、权限未授予、授权已失效。
4. 窄屏和大字体时应允许滚动/换行，不得挤压按钮文字或遮挡系统栏。
5. 动效受用户全局动效设置约束；避免在非必要场景引入永久循环动画。
6. 颜色要保证浅色/深色模式下中文文字对比度；不要把所有模块改成同一种“玻璃卡片”风格。
7. 全屏功能页按现有导航策略处理系统栏/返回，不要擅自增加底部导航遮挡内容。

## 7. 当前源码变更（Round134 基建 + Round133 视频下载）

### 7.1 Round134 可构建基线与 JVM 测试起步

Round134 是工程基建轮，不包含用户可见功能变化：

- 移除 `gradle.properties` 中硬编码的 `android.aapt2FromMavenOverride=/opt/android-sdk/...`；AAPT2 由 AGP 自动解析，避免跨机器构建失败。
- 新增 `app/src/test/java/com/toolbox/allinone/` 三组 JVM 单元测试：版本比较、书源响应解码、日志脱敏；`app/build.gradle.kts` 增加 JUnit 4.13.2。
- 新增 `.github/workflows/android-ci.yml`、`BUILD.md`、`.gitignore`。
- YunX `AppDatabase` 开启 `exportSchema`，schema 输出到 `feature-yunx/schemas/`。
- 首次真实编译修复：Kotlin 2.4 DSL、Manifest `maxSdkVersion` 合并、Room 2.6.1 KSP 的 `unexpected jvm signature V`（Room 2.8.5 + App KSP）、11 个源码编译错误。
- 实测：`:app:assembleDebug` 通过（211 MB debug APK）；`:app:testDebugUnitTest` 19/19 通过；`:app:lintDebug`、安装、真机、双设备、真实账号未执行。详见 `reports/ROUND134_BUILD_BASELINE_20261203.md`。

### 7.2 Round133 视频直链下载

Round133 在视频播放器的播放设置横向操作区新增“下载到本机”。用户点击后，UI 通过 IO dispatcher 调用 `enqueueVideoDownload()`，交给 Android `DownloadManager` 执行。

安全和能力边界：

- 不允许本地媒体重复下载。
- 只允许经过 `isHttpUrl()` 校验的 HTTP/HTTPS URL；HTTP 的可访问范围仍服从现有本地网络安全规则。
- 只接受扩展名白名单中的渐进式单文件媒体；HLS/DASH manifest 和未知扩展名拒绝。
- Request headers JSON 最大 8 KiB、最多 32 个头；名称必须匹配 ASCII Header token 规则；值最多 4 KiB 且不能含 CR/LF/NUL；拒绝 Host/Content-Length/Connection/Transfer-Encoding/Range。
- 下载头来源仍由 `headersForVideo()` 决定；非同源资源不带原配置的凭证。
- 保存到 `Movies/清风影厅/`，文件名清理路径/控制字符并附加时间戳避免常见重名覆盖。
- 允许计量网络、禁止漫游；由 Android 系统通知显示完成状态。
- 当前没有 app 内下载进度列表、暂停/继续/删除页面，也没有 HLS/DASH 解析、分片、合并、DRM 或转码。

## 8. 验证工作流

### 8.1 AI 可执行的源码级验证

按需运行对应专项，不要只运行一条测试就宣称全项目通过。常用入口：

```bash
python3 tools/test_round133_video_offline_download.py
python3 tools/test_video_player_layout.py
python3 tools/test_round42_video_io.py
python3 tools/test_round51_video_navigation.py
python3 tools/test_reader_video_motion.py
python3 tools/test_round66_reader_video_widget_ui.py
python3 tools/qf_reader_video_ui_regression_check.py
python3 tools/qf_quality_gate.py
```

专项源码契约测试验证的是源码结构/关键约束存在，不等同于代码执行、网络站点、Android 类型检查或真实设备行为。

### 8.2 Android 构建与 JVM 测试

AI 可在隔离构建环境执行下列命令做编译验证；用户仍需在目标机复现并完成安装/真机验收：

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

`testDebugUnitTest` 执行 `app/src/test` 下的纯 JVM 测试；不需要模拟器。Lint 首次运行先处理 Error，不要为了清零历史 Warning 大面积改代码。

需要正式签名时另行验证 release keystore、密码、alias 和 APK 签名；不要把签名材料上传进源码包。

### 8.3 设备验收矩阵

至少覆盖 Android 10、13、14、15/16 代表设备；权限拒绝/设置后返回/系统进程回收/低存储空间/断网/流量网络/漫游开关/通知授权/SAF Provider 异常/文件名冲突/大文件/取消等场景。文件传输还需两台设备实测；Reader 需要真实书源站点；YunX 需要真实账号；视频下载需要有效的公开或用户自有直链。

## 9. 已知缺口与不能夸大的状态

以下是当前源码/报告可确认的限制，不可在 README 或交接中把它们改写成“已完成”：

- 本轮 AI 已在隔离环境执行 `:app:assembleDebug` 与 `:app:testDebugUnitTest`（均通过），但没有安装 APK、没有真机/双设备/真实账号验收；`lintDebug` 未执行。
- Reader 核心搜索/详情/目录/正文代码链已实现，但真实第三方书源、复杂验证码/签名与设备环境尚未完整端到端验收；Rhino JS 强制超时仍有已记录限制。
- LocalSend 原生 Kotlin 核心已经接管，不需要 AAR/Boom；官方 LocalSend 应用双向互通仍应在设备上按协议测试，不能仅靠静态源码契约声称完成。
- 云枢局域网共享和 LocalSend 是不同模式；云枢具体加密/监听行为依当前服务代码与报告，不能把浏览器 HTTP 旧方案的描述套到新实现。
- Gopeed native kernel `.so` 不在当前源码包完整内容中，导入有效内核前不可标记该可选引擎可用。
- 视频 Round133 只增加渐进式单文件下载，不表示完成 HLS/DASH 离线、投屏、DRM、WebDAV、Trakt、插件运行时、电视布局或跨设备同步。
- Weather Provider 能力应按每个 parser/request 实际支持字段判断；未接入 Provider 不能只添加显示名称就宣称完成。
- `docs/RELEASE_CHECKLIST.md` 中的第三方依赖、QuickJS native wrapper、上游移植、许可证/再分发证据仍有待人工核验项。不要声明供应链授权全部闭环。

## 10. 文档权威顺序和必读索引

建议接手时按此顺序阅读：

1. `README.md`：项目概览和当前版本候选状态。
2. 本文：全项目架构地图与长期约束。
3. `docs/AI_HANDOFF_ROUND133.md`：最新一轮改动、文件清单、验证和下一步操作。
4. `ARCHITECTURE.md`：架构边界；文件内历史设计章节需结合“Round123 后当前状态校正”阅读。
5. `SECURITY.md`、`PRIVACY.md`、`THIRD_PARTY_NOTICES.md`：安全、隐私和许可证。
6. `docs/COMPATIBILITY.md`、`docs/RELEASE_CHECKLIST.md`：兼容矩阵和发布门禁。
7. `CHANGELOG_v2.3.md`、`docs/release/RELEASE_NOTES_v2.3.md`：历史增量。
8. `reports/`：每个专项报告与验证文件；以最新 Round 为准，旧报告仅作历史依据。

## 11. 后续 AI 的执行规则

- 开始前先检查 `PACKAGE_FILE_INDEX.sha256`、当前版本元数据、目标功能对应文件和最新 Round 报告，确认没有更新源码包。
- 只在本轮明确目标内修改；先列出影响面，再改代码；不要顺手重写其他模块。
- 修改 Room 时同时核对实体、DAO、Migration、schema 和旧数据兼容；修改持久化 JSON 时确保读取旧格式。
- 每个 bug 修复都应补充可重复的专项测试；测试名、报告、README、CHANGELOG、AppVersion 公告和验证状态保持一致。
- 未执行的 Gradle/设备动作必须明确写“未验证”，不得使用“已编译/已发布/可正式上线”措辞。
- 新源码包生成后重建 SHA-256 索引，验证索引、tar 可读性、关键文件和排除清单，再按最多保留 5 份规则清理本地旧归档。
