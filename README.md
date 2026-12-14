# 清风工具箱 v2.8

清风工具箱是面向 Android 10（API 29）及以上设备的本地工具集合，采用 Kotlin、Jetpack Compose 与单 Activity 导航结构。当前工程包含音乐、阅读、视频、文件管理、转换、天气、闹钟、健康、小组件和局域网快传等相互独立的功能模块。

## 下载

发行包在 [Releases](https://github.com/qingfengOfficial/qingfeng-toolbox-app/releases/latest)：

| 文件 | 适用 | 大小 |
|---|---|---|
| `app-arm64-v8a-release.apk` | 绝大多数手机（ARM64） | 167 MB |
| `app-universal-release.apk` | 不确定架构时的兜底包 | 226 MB |
| `app-x86_64-release.apk` | 模拟器 / x86 设备 | 173 MB |

签名证书 SHA-256：`82:52:16:6E:66:3F:78:7F:09:AA:A6:1A:63:19:D1:9B:42:A5:33:F4:DD:84:1B:7E:96:D3:7D:C0:E1:A6:36:2D`。仓库里不含 keystore 与密码。

## 当前版本（v2.8 / versionCode 98）

- 本轮主线是**全屏看图器**：文件预览里的图片从一张静止缩略图升级为独立看图页——双指缩放、双击放大、拖动平移、边界回弹，单击隐藏工具栏；同目录图片可沿底部缩略条或两侧箭头翻页；支持旋转 90°、查看像素尺寸/比例/百万像素/长图与全景判定、存到相册（`Pictures/清风工具箱`，重名自动编号）。解码失败不再是空白，直接提示并给出系统打开入口。
- 文件浏览的图片条目改为真实缩略图；接入 Coil SVG 与系统 ImageDecoder，SVG、GIF/动态 WebP、HEIC/AVIF 按设备能力解码。
- 上两个版本（2.6–2.7）补的是**加密与阅读**：文本加解密（AES-256-GCM 等五种算法，PBKDF2 12 万次迭代，自描述密文信封）、摘要与编码、哈希类型识别、分块流式文件加解密（QFF1 容器）、本地 CBZ 漫画阅读。
- 全部功能在本机完成，不联网、不上传；不做云同步、WebDAV 或任何需要服务器的能力。
- 详细边界见 `reports/ROUND286_IMAGE_VIEWER_20261214.md`、`reports/ROUND285_CRYPTO_FILES_20261213.md`。
- 构建与签名见 `BUILD.md`；签名材料与密码不进版本库。

## 上一个版本（v2.3 / versionCode 93）

- 当前源码基线：Round228（2026-12-10；基于 Round227）。本轮把文件快传从 LocalSend 兼容实现替换为 **FastShare v1 直连协议**：UDP 39772 发现、TLS 1.2/1.3 证书指纹固定、TCP 39771 控制帧与 1 MiB 文件块、断点续传、逐文件 SHA-256、MediaStore 发布到 `Download/清风快传`。旧 `localsend-core` 模块、HTTP 53317 兼容通道、PIN 和严格兼容模式已移除；发送/接收/记录页保留，接收设置改为自动接收开关，设备详情展示直连 TLS 指纹。协议移植自 `XNova65/XNova-FastShare`（MIT），版权头与许可文本已保留。未完成双机真机互传和 Windows 端互通验收；详细边界见 `reports/ROUND228_FASTSHARE_DIRECT_TRANSFER_20261210.md`。
- 本次版本升级同步更新 Gradle 应用元数据、`AppVersion`、应用内公告、User-Agent 标识和发布文档。
- 详细变更见 `CHANGELOG_v2.3.md` 与 `docs/release/RELEASE_NOTES_v2.3.md`。
- 当前未完成双设备/真机功能验收；R228 已完成 `:app:compileDebugKotlin` 与 `:app:assembleDebug`。请勿将 debug APK 或源码包误认为已完成设备验收的正式发行 APK。

## Round134：可构建基线与 JVM 测试起步（2026-12-03）

- **构建可移植性**：移除 `gradle.properties` 中硬编码的 `android.aapt2FromMavenOverride=/opt/android-sdk/build-tools/35.0.0/aapt2`。该路径只适用于某台 Linux 机器，在 Windows/macOS 或其他 SDK 布局上会直接导致构建失败；AAPT2 改由 Android Gradle Plugin 自动解析。
- **JVM 单元测试**：新增 `app/src/test/java/com/toolbox/allinone/` 下三组测试——`UpdaterVersionTest`（语义化版本比较、预发布、非法版本回退）、`ReaderSourceResponseDecoderTest`（BOM、GBK、gzip、zlib/raw deflate、压缩与解压上限、未知编码）、`MusicLogSanitizerTest`（URL/Authorization/token/Cookie/换行注入脱敏）；`app/build.gradle.kts` 增加 JUnit 4.13.2 测试依赖。这些测试不依赖模拟器或真机。
- **CI**：新增 `.github/workflows/android-ci.yml`，使用 JDK 17、Android SDK 36 与 Gradle 9.0.0（通过 `gradle/actions/setup-gradle` 安装，避免依赖腾讯镜像 Wrapper），执行 `:app:assembleDebug` 与 `:app:testDebugUnitTest`，上传 debug APK 与测试报告。
- **工程文档**：新增 `BUILD.md`（环境、构建、单测、Lint、签名、常见错误）与 `.gitignore`（排除 `local.properties`、签名材料、`build/`、`.gradle/`、Python 缓存）。
- **YunX schema**：`feature-yunx` 的 `AppDatabase` 由 `exportSchema = false` 改为 `true`，schema 输出到 `feature-yunx/schemas/`，为后续迁移回归提供依据。
- **编译修复（本轮首次真实编译暴露）**：`kotlinOptions` 在 Kotlin 2.4 中已升级为错误，改用 `kotlin { compilerOptions }`；`WRITE_EXTERNAL_STORAGE@maxSdkVersion` 与 `feature-yunx` 清单冲突，App 清单加 `tools:replace`；Room 2.6.1 的 KSP 处理器在 Kotlin 2.4 下处理 `suspend` + `Unit` 的 `@Query` 时抛 `unexpected jvm signature V`，Room 升级到 2.8.5，App 的 Room 注解处理从 KAPT 迁移到 KSP；另修复 11 个此前从未编译过的源码错误（`ExploreEntry` 字段访问、Reader 局部函数前向引用、`takeLast` 用在 Set、缺失 `Locale`/`JSONObject`/`fromJsonObject` 导入、`TextView.setTextIsSelectable`、`Intent.data` 被外层同名字段遮蔽等）。
- **实测结果**：`:app:assembleDebug` 通过（5 分 48 秒），产出 约 220 MB debug APK（`com.toolbox.allinone`，versionCode 5 / versionName 2.3）；`:app:testDebugUnitTest` 通过，19/19，0 失败。约 220 MB 体积与 `ffmpeg-kit-full`、`isMinifyEnabled=false`、无 ABI splits 的既有判断一致，正式包体积仍需处理。
- **边界**：本轮不修改业务逻辑、UI、传输协议、Room Entity/DAO、YunX 下载 URL 或旧任务数据；不提升版本号；因无用户可见变化，未修改应用内公告。真机、双设备、真实账号未执行；`:app:lintDebug` 已执行但未通过（80 errors/950 warnings）。

## Round133：视频直链离线下载与 AI 开发交接（2026-12-03）

- 视频播放页的播放设置增加“下载到本机”，将符合规则的单文件渐进式视频直链交给 Android `DownloadManager`，保存到 `Movies/清风影厅/`。
- 仅支持 MP4/M4V/MKV/MOV/WebM/AVI/TS/3GP/MPEG/MPG；HLS/DASH manifest、本地媒体和未知扩展名拒绝。请求头和同源凭据范围经过限制；系统通知负责下载完成状态。
- 当前没有应用内下载任务列表、分片合并、HLS/DASH 离线、DRM 或转码。静态源码契约 16/16；播放器布局 12/12、视频 IO 13/13、导航 6/6、阅读/视频动效 12/12、Round66 UI 18/18、阅读/视频 UI 回归 11/11。
- 新增 `docs/AI_DEVELOPMENT_MASTER_GUIDE.md` 与 `docs/AI_HANDOFF_ROUND133.md`，整理历史记录、维护工具和源码目录；Android Gradle 编译、APK 和真机下载测试由用户本地执行，本轮未执行。

## Round132：天气数据源诊断与缓存状态优化（2026-12-02）

- 天气设置页可对当前编辑的 Provider 配置执行只读实时连通性测试，显示实际来源、耗时、HTTP 状态与备用源结果；测试不会保存配置或覆盖 API Key，错误摘要对密钥和完整 URL 脱敏。
- 天气主页基于本次真实请求结果显示数据来源，并区分主源回退、分项接口失败和数据源不支持。小时、逐日、AQI、官方天气预警及生活指数不会把请求失败伪装成“不支持”或正常空数据；成功获取空预警与预警接口不可用分开处理。
- 缓存同时保存诊断信息，兼容没有诊断字段的旧缓存；明确显示上次成功天气及缓存时间。没有接入 MET Norway，没有改变 Provider 凭据槽位和许可策略。
- 专项天气诊断 20/20，定位 13/13，播放/天气/闹钟 31/31，Round58 首页天气/小组件/文件 16/16，Round131 文件安全 13/13；静态门禁 XML 151/151、资源引用错误 0、重复路由 0。天气 Models/Service/Cache 使用 Kotlin 1.9 + 轻量 Android/JSON stub 独立编译通过；此项不代表 Android App/Compose 编译通过。用户负责 Android 编译，本轮未运行 Gradle 或 APK 构建。

## Round130：YunX 八平台转存目录选择清风化（2026-12-02）

- 夸克、迅雷、百度、139、UC、123、115、光鸭八个平台的转存步骤统一复用内嵌目标摘要：动态显示根目录到当前目录的完整路径，以及当前目录子文件夹数量。
- 转存目录行在清风内嵌模式下沿用解析结果页的文件类型徽标与轻量描边；目标路径卡片和数量标签支持简体中文、繁体中文、英语、法语与日语。
- 仅增加 Compose 展示参数和资源，不替换任何平台目录 ViewModel、目录 ID、面包屑/上级导航、重试或原有 `saveToCloud` 调用；独立 YunX 默认样式不变。
- Round130 专项源码契约 42/42；Android 全工程编译、APK、真机与真实平台转存验收未完成。

## Round129：YunX 解析结果与取链弹窗清风化（2026-12-02）

- 清风内嵌解析结果页新增平台来源与当前目录摘要；文件列表按文件夹、图片、视频、音频、文本、文档、压缩包和安装包标记类型，并为列表卡片增加轻量描边。
- 取链弹窗展示来源平台、普通直链/HLS 类型和已知文件大小；原始 `downloadUrl` 仍原样显示、复制，开始下载继续调用原有 `ResolveViewModel.startDownload`。
- 新展示仅在 `embeddedInToolbox=true` 时生效，独立 YunX 默认行为不变。未修改 `ShareFile`、`DownloadLink`、`DownloadTaskEntity`、下载 URL、旧下载记录、Room schema 或迁移；不新增 URL 字段加密。
- Round129 专项契约 14/14；历史回归与静态门禁结果见 `reports/ROUND129_YUNX_SHARE_DETAIL_20261202.md`。Android 全工程编译、APK、真机 UI 和真实网盘验收未完成。

## Round128：YunX 下载任务卡片与状态展示优化（2026-12-02）

- 清风内嵌下载任务卡片增加状态徽标，区分等待中、下载中、暂停、失败、完成和合并中；在有可计算进度时显示百分比，仍保留原有状态描述、实时速度/剩余时间与失败原因。
- 文件夹下载组、组内子任务行和独立任务卡片在内嵌模式下统一圆角与细描边，独立 YunX 模式保持原样。
- 仅修改 Compose 展示层。暂停、继续、重试、删除、批量操作、文件夹展开/收起、APK 安装、打开文件和调试入口未改；不修改下载 URL、DownloadTaskEntity、旧任务、Room schema 或迁移。
- Round128 专项 UI 契约与历史回归结果见 `reports/ROUND128_YUNX_DOWNLOAD_STATUS_CARDS_20261202.md`；Android 全工程编译、APK、真机 UI 和真实网盘下载验收未完成。

## Round127：YunX 三个核心工作区清风化（2026-12-01）

- 清风内嵌模式的解析输入页新增分享链接解析说明卡，帮助用户识别链接解析、提取码与后续文件操作流程；原有剪贴板检测、提取码自动识别、解析 ViewModel 和解析动作保持不变。
- 账号页新增“网盘账号中心”说明区，解释平台登录状态、账号切换与空间信息；原有平台登录、账号管理、多账号、排序、隐藏未登录、云盘浏览与下载回调保持不变。
- 下载页在空列表和任务列表状态均增加“下载任务”说明区；暂停、继续、重试、删除、批量操作、文件夹任务分组和调试入口保持不变。
- 新增展示仅由 `embeddedInToolbox` 控制，独立 YunX Activity 默认不展示新增说明区。没有改动解析器、账号凭证、下载任务数据模型、原始下载 URL、旧下载记录、Room schema 或迁移；不新增 URL 字段加密。
- Round127 UI 源码契约 10/10；完整 Android 编译、APK、真机 UI 和真实网盘平台验收未完成。
- 详见 `reports/ROUND127_YUNX_WORKSPACE_UI_20261201.md`。

## Round126：YunX 工作台接入清风原生 Compose 页面（2026-12-01）

- `pan_resolver` 现在直接在清风工具箱单 Activity + Compose Navigation 中渲染 YunX `MainScreen`，不再从中间入口启动第二个 `com.yunx.app.MainActivity`。内嵌入口使用清风全局 `ToolboxTheme`，顶栏显示“清风网盘解析”和当前工作区，提供返回清风工具箱的按钮。
- 内嵌时跳过 YunX 独立应用的首次启动介绍流程；保留原 YunX `MainActivity`、深链别名、外部链接和通知入口兼容。原解析、账号、下载、预览和设置代码继续由 `feature-yunx` 提供，没有复制出第二套业务实现。
- 未修改 YunX 下载 URL/音视频 URL 字段、Room schema/version 24、旧下载记录或迁移；不新增 URL 字段加密。清风快传、云枢、音乐与视频不在本轮改动范围。
- Round126 入口检查 17/17、Round106 集成与 XML 检查 42/42、Round107 分享识别 JVM smoke 通过；Gradle Wrapper 下载原有分发包时 DNS 失败，未进入 Android 编译，无 APK/真机 UI 验收。
- 详见 `reports/ROUND126_YUNX_QINGFENG_COMPOSE_EMBED_20261201.md`。

## Round125：云枢下载断点续传与 LocalSend 核心复核（2026-12-01）

- 云枢已知长度文件下载改为应用私有暂存：网络中断后再次下载同一设备、同一文件时，按已接收偏移发送 HTTP `Range`，严格校验 `206`、`Content-Range`、响应剩余长度与目录中的总长度；服务端忽略 Range 时会截断旧暂存并安全退回完整下载。
- 续传检查点按主机/端口、证书指纹、远端文件 ID、目录文件大小和修改时间隔离；保存服务端完整 SHA-256，不保存配对访问令牌。每次重试核对摘要一致性。完整暂存文件经长度与 SHA-256 校验后才复制到 SAF 目标，输出失败时保留已验证检查点供下次重新复制。
- 检查点最多 5 份，超过 7 天清理；未知长度文件仍使用完整下载，不支持断点续传。服务端当前每次下载/续传请求仍需完整读取共享文件计算 SHA-256，故大文件断点续传会增加重试启动等待和额外 I/O。
- LocalSend 复核：原生 Kotlin 实现覆盖 IPv4/IPv6 发现/注册、单/多文件与文件夹发送、多设备并发、接收审批、取消、进度、SHA-256、可信设备和历史；并有仅在对端声明能力且 mTLS 可信时启用的清风续传扩展。该扩展不属于 LocalSend v2.2 标准协议。聊天、网页分享、二维码网页和远程 APK 列表不属于本项目约定的文件互传核心；AAR 与 Boom 均不接入。
- Round125 续传 JVM smoke 13/13、源码契约 18/18；Round122 长度校验、Round124 SHA-256 与 Round123 LocalSend 核心契约继续通过。未完成 Android 全工程编译、双设备真机和官方 LocalSend 版本互通验收。
- 详见 `reports/ROUND125_CLOUD_LAN_RESUMABLE_DOWNLOAD_20261201.md` 与 `reports/ROUND125_VALIDATION_20261201.txt`。

## Round124：云枢下载 SHA-256 内容完整性校验（2026-12-01）

- 云枢服务端在响应下载头之前读取 SAF 文件并计算 SHA-256，通过 `X-Content-SHA256` 响应头提供完整文件摘要；未知长度文件同样计算摘要。
- 客户端对实际接收的数据流同步计算 SHA-256，并在输出流 flush、界面报告成功之前与服务端摘要进行常量时间比较。缺少摘要、摘要格式无效或内容不匹配均按下载失败处理，界面沿用 Round122 的 SAF 不完整文件清理流程。
- 这是内容级校验，不是断点续传。服务端需要在正式发送前额外顺序读取一次文件，超大文件会增加启动延迟和一次额外 I/O；当前仍未完成断点续传、IPv6 和真实双设备验收。
- SHA-256 JVM smoke 5/5；Round124 源码契约 7/7；Round122 长度 smoke 8/8 与云枢历史契约通过。尚未完成 Android 全工程编译或设备验收。
- 详见 `reports/ROUND124_CLOUD_LAN_SHA256_20261201.md`。

## Round123：清风快传切换为 LocalSend 核心协议原生实现（2026-11-30）

- 统一传输中心的「设备互传」入口不再启动不存在的 Flutter Activity，而是直接使用已有 Kotlin `LanShareService` 和原生 Compose `FileShareScreen`；云枢目录共享仍保留为独立模式。
- 保留 LocalSend v2.2 的多播发现、设备注册、文件/文件夹发送、接收审批、取消、进度与 SHA-256 校验核心流程。清风快传仅保留文件发送、接收审批、取消、进度、设备信任和传输记录；聊天、浏览器分享页面、远程 APK 列表/导出接口已从快传服务中移除。
- 删除 Flutter Add-to-app 构建脚本、AAR finalizer、MethodChannel Activity 桥接模板及其工具链构建说明；上游仅保留 `packages/core` 协议参考、Apache-2.0 许可证与来源说明，不包含上游完整 Flutter App、Dart/Rust FFI 桥接、CLI 或服务端程序，也不参与 Gradle 或 APK 构建。明确不加入 Boom。
- 已更新 `AppVersion`、应用内公告、README、变更日志与专项回归。静态协议兼容检查通过不代表已完成 LocalSend 官方应用双设备互通；仍需真机验证发现、单/多文件、文件夹、审批、取消、网络切换和大文件。
- 详见 `integrations/localsend/README.md`、`reports/ROUND123_LOCALSEND_NATIVE_CORE_20261130.md`。

## Round122：云枢下载完整性校验（2026-11-30）

- 云枢客户端校验目录记录的文件大小、HTTP Content-Length 与实际接收字节数；只接受完整 HTTP 200 下载响应，发现长度变化、响应异常或连接提前结束时按失败处理。
- 下载失败后尝试通过 SAF 删除本次创建的不完整文件；若 DocumentsProvider 不支持删除或清理失败，界面会提示目标文件可能保留不完整内容。
- Round122 源码契约 11/11、独立 Kotlin/JVM 长度判断 8/8；Round104 云枢 26/26、Round95 云枢 31/31、Round103 LocalSend 22/22。全项目质量门禁 XML 151/151、Kotlin 460 文件、重复路由 0、资源引用错误 0、警告 0。
- 本轮是传输长度校验，不是 SHA-256 内容校验；客户端断点续传、IPv6、真实双设备验收仍未完成。当时 LocalSend AAR 路线尚未构建；Round123 已取消 AAR/Flutter 接入路线。Gradle Wrapper 下载仍被原镜像 DNS 阻断，未修改镜像源。
- 详见 `reports/ROUND122_CLOUD_LAN_DOWNLOAD_INTEGRITY_20261130.md`。

## Round121：阅读器核心书源链路收尾（2026-11-30）

- 在线诊断统一走与用户打开书籍相同的 `loadBook()` 链路，单独报告书籍详情、目录和首章正文，详情报告包含书名、作者与封面解析状态。
- 章节正文请求在登录检查前先确认书源启用状态；已停用书源不再触发认证/Cookie 请求。
- 修正多书源聚合搜索的 15 秒超时提示，并区分“已有部分结果”“超时且无结果”“搜索结束但存在失败书源”，避免把超时错误显示成普通无匹配。
- Round121 专项契约 8/8；Round120 的 19 个阅读器回归入口重新执行均通过。静态回归不代表第三方书源在线验收。
- 仍未完成 Android 全工程编译、APK、真机和真实书源端到端验收；未修改 Gradle 镜像。详见 `reports/ROUND121_READER_CORE_CHAIN_HARDENING_20261130.md`。

## Round120：阅读器书源 HTTP 响应兼容（2026-11-29）

- 主书源 HTTP 与 Rhino `java.ajax` 使用统一有界响应解码，处理 BOM、HTTP charset、书源显式编码、HTML meta/XML 声明，以及 gzip/zlib deflate/raw deflate。
- 压缩输入与解压后均设置响应体上限；独立 Kotlin/JVM smoke 8/8。真实网站兼容性仍需逐个书源在线验证。
- Gradle Wrapper 下载原配置 Gradle 分发包时因域名 DNS 失败，未进入 Android 编译；无 APK、无真机验证。详见 `reports/ROUND120_READER_SOURCE_HTTP_COMPAT_20261129.md`。

## Round119：阅读器核心书籍详情与目录链路（2026-11-29）

- 搜索结果打开后统一获取书籍详情与目录；书籍详情解析名称、作者、简介、分类、字数、最新章节、更新时间、封面和目录地址；详情页与目录页相同时复用同一响应。
- 详情与目录共用 Legado AnalyzeRule 和 Reader Rhino 规则上下文；原有 `listChapters()` 入口保留为兼容委托。
- 专项契约 16/16。没有真实书源网站或真机端到端验收。详见 `reports/ROUND119_READER_CORE_BOOK_SOURCE_CHAIN_20261129.md`。

## Round118：关于、公告与启动更新检查（2026-11-22）

- 关于页把产品启动图标/产品信息放在“工具箱”栏，把已有作者头像和作者主页放在“作者”栏；补充功能、包名、最低 Android 版本、技术架构和仓库信息。
- 公告抽屉突出最新公告，历史公告可折叠，底部提供统一已读操作。
- 每次回到前台检查 GitHub latest Release；同一版本在当前进程内只弹一次，重新启动应用后仍会重新检查；只有远端版本高于本地才弹更新提示。手动检查区分网络错误和仓库版本滞后。当前公开仓库最新为 v2.2，低于本地 v2.3，需先发布更高版本 Release 才会弹窗。
- 应用版本仍为 v2.3 / versionCode 93。完整变更见 `CHANGELOG_v2.3.md` 与 `docs/release/RELEASE_NOTES_v2.3.md`。

## 项目边界

- 本仓库是清风工具箱独立代码库，不与旧版 ADB 工具箱合并。
- 音乐、阅读、视频保持各自独立的信息架构与主题；共享基础设计 token 不代表统一页面样式。
- Round106 起组合程序按根目录 GNU AGPL-3.0 许可分发（项目权利人已接受 YunX AGPL 要求）；原清风自定义限制性授权仅作为历史文件保存在 `licenses/Toolbox/`。
- 第三方组件不受自有源码协议覆盖，必须遵守各自上游许可证。详见 `THIRD_PARTY_NOTICES.md`；其中标记“待核验”的项目不得据此视为已取得再分发授权。

## 技术基线

- `minSdk = 29`，`targetSdk = 35`，`compileSdk = 36`
- Java/Kotlin JVM target 17
- Kotlin 2.4.21 + Kotlin Compose compiler plugin；Compose BOM 2026.06.01
- 主要结构：`AppContainer`、数据/领域/系统依赖容器、Room、SAF、WorkManager、Compose Navigation

## 构建

使用项目自带 Gradle Wrapper。签名配置从 `local.properties` 或环境变量读取；release 构建要求提供独立签名配置。不要将签名密码提交到版本库。

## 天气模块 Provider 续作（2026-11-20）

- 天气服务当前可选自动、和风天气、Open-Meteo、Visual Crossing、WeatherAPI.com 和自定义 HTTPS 服务；各服务只展示已实现的请求与解析能力。
- 和风、自定义、WeatherAPI.com Key 分开写入本机加密保管箱；后台刷新读取相同 Provider 配置。
- Visual Crossing 免 Key 入口按来源 IP 公平使用，不能视为无限量；WeatherAPI.com 免费层官方标注 100,000 次/月及 3 日预报；Open-Meteo 免费接口仅限非商业用途并要求数据署名。
- 定位授权与系统定位开关均使用显式弹窗；天气页面每次重新进入和从系统设置返回时都会重新检查，授权成功后自动定位并刷新；首次定位失败会在同一流程内重试，并回退到已选/缓存城市。
- 本轮仍未完成 MET Norway、OpenWeather、Meteosource、Tomorrow.io、NOAA/NWS 的完整接入。定位 Round4 静态回归 13/13 通过，但 Gradle 编译仍受镜像 DNS 失败影响，未完成真机授权与定位验收。详见 `reports/history/weather/WEATHER_API_ROUND3_20261120.md` 和 `reports/history/weather/WEATHER_LOCATION_ROUND4_20261120.md`。

## 最新音乐整改

- **Round84（2026-11-07）：** 音乐取链增加贯穿 API / Resolver / LX JS 动作 / HTTP / 回退链的 Trace ID，强化取消传播、异步槽清理、歌词/封面多源诊断和日志脱敏。回归与限制详见 `reports/history/ROUND84_MUSIC_PIPELINE_TRACE_REFACTOR_20261107.md`。
- **Round85（2026-11-07）：** 增加断网后经 Android `VALIDATED` 网络状态触发的安全续播、切歌/暂停时的恢复意图失效保护、LX 脚本能力矩阵、日志 Trace/关键词筛选与复制、轮转日志读取和音源失败原因统计。详见 `reports/history/ROUND85_MUSIC_RECOVERY_COMPAT_DIAGNOSTICS_20261107.md`。
- **Round86（2026-11-07）：** 新增统一 `MusicSourceScheduler`，合并歌曲级成功来源记忆、来源健康快照、临时熔断和网络并发预算；URL 探测增加 HTTP/网络失败分类；强制刷新与普通取链分离去重；播放器防止旧切源结果覆盖新歌曲，并保留切换期间最新进度与暂停状态。详见 `reports/history/ROUND86_MUSIC_SOURCE_SCHEDULER_REFACTOR_20261107.md`。

## 最新阅读器与云枢网盘接入

- **Round113（2026-11-21）：** 本地 HTML/XHTML 与 EPUB 2/3 按 OPF spine 读取章节、解析章节引用 CSS、提取包内图片并接入 Legado measured-page 分页；增加受限 HTTP/HTTPS 外链点击、相邻页选区扩展与批注编辑/JSON 导出。SAF 单文件相对资源、EPUB 内部 fragment 跳转、完整 CSS 布局和图文垂直滚动仍未完成。Android 全工程编译仍被原 Gradle 镜像 DNS 阻断。详见 `reports/ROUND113_READER_LOCAL_HTML_EPUB_20261121.md`。
- **Round112（2026-11-21）：** 远程书源 `@html` 正文保留安全 HTML，解析常见 CSS/行内样式、图片、列表、表格、Ruby、上/下标和硬换行，交给 Legado measured-page 分页；正文缓存签名升级以避开旧纯文本缓存。支持范围为常见 HTML/CSS 子集，不包括外部样式表、完整 CSS 盒模型。详见 `reports/ROUND112_READER_HTML_PAGINATION_20261121.md`。

- **Round94（2026-11-11）：** 阅读器增加按书保存的点击/横滑/纯滚动翻页模式，页锚点计算、进度恢复和书签定位增加边界保护；文件工具新增独立云枢 E32 网盘入口，支持 HTTPS 邮箱登录、云端目录管理、8 MiB 分片上传/断点续传、SHA-256 去重、E30 Range 下载队列和文件夹 ZIP 下载。云枢互联网文件传输与 LocalSend/mTLS 局域网快传保持分离。详见 `reports/ROUND94_READER_CLOUD_DRIVE_20261111.md`、`reports/ROUND94_UPDATE_NOTICE_20261111.md` 和 `docs/audits/ROUND94_CLOUD_DRIVE_E32_API_20261111.md`。
  - **Round95 变更说明：** 上述 E32 邮箱登录云盘仅为 Round94 历史版本；Round95 已将主导航云枢入口改为发起者 SAF 目录共享，旧 E32 客户端源码暂时保留但不再作为主入口。

## Round98：音乐 QuickJS 与阅读 Rhino 运行时彻底分离（2026-11-12）

- 音乐侧保持 `media/LxJsEngine` + `com.whl.quickjs` 音源执行链，未修改音乐取链业务代码。
- 阅读侧统一迁移到 Legado 已随包提供的 `RhinoScriptEngine`：搜索地址 `@js`、`AnalyzeRule` 普通脚本、嵌套 URL 规则和旧式 JS 选择器都注入阅读专属 `ReaderRhinoEngine`；纯表达式返回由直接 eval 保留。
- `ReaderBookSourceEnginePool` 按书源 ID 持有独立 Rhino 实例与 `java.put/get` 会话，同一书源操作串行，不同书源可受限并发；阅读网络桥不调用音乐网络/音源接口。
- `AnalyzeRule` 与 `AnalyzeUrl` 新增可注入的 `RuleScriptEvaluator`；自定义阅读书源链路必须显式注入，其他旧调用仍保留 Legado 默认脚本引擎兼容路径。
- 当前静态检查和 JVM Rhino smoke test 不代表 Android 编译或真机验收；Rhino 执行目前没有可证明的硬超时中断，导入书源仍应视为不可信。

## Round100：阅读书源请求选项与跨阶段会话修复（2026-11-12）

- 修正 Round99 的跨阶段会话不完整：Legado `AnalyzeRule` / `AnalyzeUrl` 的 `java.put/get` 通过 Reader 专属 evaluator 会话桥接，书源 Cookie/Cache 命名空间按 sourceId 隔离；会话增加单值和总条目上限。
- 阅读搜索地址补齐 GET/POST、body、charset、headers、常见直接请求头的安全解析，并拒绝危险/非法请求头。`webView=true` 当前只提示不支持完整浏览器环境。
- 对用户的 220 条书源 JSON 做了离线结构审计：220 项全部为 JSON 对象，98 条带请求选项对象，131 条含脚本标记（只扫描，不执行）。没有访问来源站点或执行书源脚本。
- 定向静态回归 100/100、Rhino JVM 冒烟 8/8；完整 Android 编译再次因 Wrapper 镜像 DNS 失败而未启动，没有 APK/真机验收。
- 已知限制：会话当前是书源级而非书目级；任意第三方 JS 仍没有可验证的硬超时中断。详见 `reports/history/root-legacy/Round100_Σ┐«σñìµèÑσæè.md`、`reports/history/root-legacy/Round100_µ¢┤µû░σà¼σæè.md` 和 `reports/history/root-legacy/Round100_220Σ╣ªµ║Éτª╗τ║┐τ╗ôµ₧äσ«íΦ«í.md`。

## Round101：阅读书目会话隔离与局域网续传强化（2026-11-13）

- 阅读模块继续独立使用 Rhino，音乐仍独立使用 QuickJS；没有把音乐取链迁移到阅读，也没有让阅读调用音乐接口。阅读 `java.put/get` 变量按“书源 + 规范化书籍 URL”建立书目会话，搜索结果先进入临时行会话，识别 bookUrl 后迁移到正式书目会话；Cookie/Cache 命名空间仍按书源隔离，最多缓存 8 个书目会话。搜索、发现页和目录的单条异常项目会单独跳过，协程取消正常向上传播。
- 局域网断点续传新增受控 IP 漫游：同一 mTLS 证书 + 原续传 token 证明身份后才允许更新会话来源 IP；文件规格仍需一致。修复旧 IP 分块请求在并发等待锁期间通过过期授权检查的竞态，chunk、commit、进度授权均在锁内核验当前 token/证书/IP。
- 文件工具页补回独立“云枢网盘”入口，与“云枢局域网共享”和“清风快传”并列，互联网云盘、局域网只读共享、LocalSend 设备传输仍然分层。
- 验证：19 组静态回归脚本合计 334/334；Round101 专项 25/25（已计入上述合计）；Reader Rhino 使用实际 Rhino JAR 完成 Kotlin 独立编译及 JVM 冒烟 14/14；质量门禁 151/151 XML、398 个 Kotlin 文件、0 错误/0 警告。Gradle Wrapper 因镜像 DNS 失败、在构建启动前退出；未生成 APK，未完成真机或双设备验收。
- 详见 `reports/history/root-legacy/Round101_Σ┐«σñìµèÑσæè.md`、`reports/history/root-legacy/Round101_µ¢┤µû░σà¼σæè.md`、`reports/history/root-legacy/Round101_Θ¬îΦ»üΦ«░σ╜ò.txt`。

## Round102：阅读字符集兼容与断点续传恢复加固（2026-11-13）

- 阅读 Rhino 规则前缀和闭合标签改为大小写不敏感，兼容 `@JS:` / `<JS>` 等书源变体；`java.ajax` 按 BOM、HTTP charset、HTML meta charset 解码，改善 GBK/GB18030 页面乱码，并保留 GET-only、目标地址校验和 4 MiB 响应限制。
- 阅读分页映射补强最终滚动锚点。ReaderHub 与 ReaderScreen 继续共享 AppContainer 中的 Reader Rhino 引擎池。
- 清风 mTLS 断点续传修复取消与 prepare 的 entry 注册表竞态；旧 token 对应 checkpoint 已失效时返回 410，发送端清除本地旧续传身份并以新 transfer ID 自动重启一次。接收端存储 I/O 失败返回可重试 5xx。
- 音乐取链没有修改：音乐继续 QuickJS，阅读继续 Rhino，业务规则、网络桥和会话各自独立。
- 验证：70/70 Python 回归脚本、Cloud LAN 专项 29/29、Round102 定向 15/15、Reader Rhino JVM 冒烟 18/18、Android XML 152/152。Android Gradle 编译仍因 Wrapper 镜像 DNS 失败而未启动；无 APK、无真机/双设备验收。
- 详见 `reports/history/root-legacy/Round102_Σ┐«σñìµèÑσæè.md`、`reports/history/root-legacy/Round102_µ¢┤µû░σà¼σæè.md`、`reports/history/root-legacy/Round102_Θ¬îΦ»üΦ«░σ╜ò.txt` 和 `reports/history/root-legacy/Round102_Gradleτ╝ûΦ»æτè╢µÇü.txt`。

## Round105：独立网盘解析入口（2026-11-20）

- 以 Round104 为唯一源码基线，新增独立 `pan_resolver` 页面、路由和文件工具/工具中心入口；原 `CLOUD_DRIVE = CLOUD_LAN_SHARE` 兼容别名未改动。
- 历史阶段：页面通过外部 YunX 深链交接链接；该方案已被 Round106 完整源码模块集成取代，不代表当前版本仍需单独安装 YunX。
- Round105 定向静态检查 16/16、纯 Kotlin JVM 链接识别/深链 smoke test 通过、Manifest XML 解析通过。完整 Android 编译因 Gradle Wrapper 所用镜像 `mirrors.cloud.tencent.com` DNS 失败而未能启动；未生成 APK、未进行设备验证。见 `reports/ROUND105_PAN_RESOLVER_YUNX_INTEGRATION_20261120.md`。


## Round106：YunX 完整功能模块接入（2026-11-20）

- 用户接受 YunX AGPL-3.0，基于其 1.3.1 源码将完整解析器作为 `feature-yunx` Android Library 接入同一 APK，不再依赖额外安装 YunX 应用。
- 保留 YunX 自己的解析/账号/下载/预览/设置页面与 `yunx.db` / `yunx_settings` 数据域。网盘解析和媒体解析使用 YunX 独立功能工作台；清风快传（LocalSend）与云枢局域网共享仍然是两个独立传输模式，不共享业务状态。
- 功能覆盖以上游源码实际实现为准：10 类网盘、7 类媒体平台、账号登录、多账号管理、目录解析、链接/口令识别、媒体与图集解析、在线预览、批量下载、断点续传、下载队列、收藏、临时转存清理、认证备份/恢复、代理和诊断设置。
- 移除依赖 `com.yunx.app` 独立 applicationId 的反篡改终止逻辑；应用初始化改为由 `ToolboxApp` 调用 `YunXRuntime`；修复外部链接 Activity-alias 与 host applicationId 不同造成的启停问题。
- 凭证存储升级为 Android Keystore AES-GCM，覆盖网盘/媒体 Cookie、JWT、GitHub Token 与持久化下载请求头；成功读到历史明文/v1 密文后迁移到 v2，不可解密时保留原值。Gopeed 原生 kernel `.so` 不在上游源码归档中；下载引擎页提供按设备 ABI 从上游发布资源/网盘来源下载并校验导入的流程，也可导入兼容 AAR。只有内核导入成功后才能选择 Gopeed。
- 内嵌 YunX 的独立 APK 更新器已关闭，避免误下载上游独立包覆盖/替换宿主；关于页、引导页显示 YunX 上游组件版本。Gopeed 预发布开关只作用于 Gopeed 内核 Release 通道。
- 对平台接口明确标记为成人/受限分级的媒体作品，在创建媒体下载直链前停止解析。
- 当前阶段为源码集成候选：Android Gradle 完整编译、APK 安装、Keystore 仪器测试、各网盘账号真实认证、媒体平台真实解析和下载续传真机测试尚未完成。请勿把源码接入等同于端到端验收。

## 已知限制

- 本源码审议/整改批次尚未完成 Android Gradle 编译、APK 构建和真机验收；静态检查不能代替这些验证。
- 阅读书源 JS 由用户导入，仍应视为不可信代码。阅读网络桥已增加目标地址/重定向/响应体限制，但 Rhino 同步脚本执行目前没有可证明的硬超时中断。
- 音乐 QuickJS wrapper/native 二进制及部分本地 JAR 的来源、许可证或再分发证明仍待核验。不得将当前工程描述为“第三方授权全部闭环”。
- 局域网快传分为 HTTP 兼容入口与证书指纹固定的 mTLS 设备传输入口；清风断点续传扩展仅在可信 HTTPS/mTLS 对端能力协商成功后启用。标准 LocalSend v2.2 端点保持不变，浏览器 HTTP 兼容入口不加密。详见 `SECURITY.md` 及 `docs/design/` 下的 QF Resume V1 协议设计和实现历史文档。

## 文档索引

- `docs/AI_DEVELOPMENT_MASTER_GUIDE.md`：全项目架构、边界、模块地图与开发规范
- `docs/AI_HANDOFF_ROUND133.md`：最新一轮 AI 接手文档
- `ARCHITECTURE.md`：模块边界与数据流
- `PRIVACY.md`：数据处理、联网与权限说明
- `SECURITY.md`：威胁模型、已知限制与修复边界
- `THIRD_PARTY_NOTICES.md`：第三方依赖与本地二进制台账
- `docs/COMPATIBILITY.md`：Android 版本与设备验证矩阵
- `docs/RELEASE_CHECKLIST.md`：发布前检查清单

- **Round87（2026-11-07）：** 播放队列新增清空并停止确认；文件快传新增 SAF 文件夹/目录结构、修改时间元数据、Wi-Fi Network 路由选择与热点复用、多设备发送、局域网文本消息、远端启动器应用列表及 APK 下载。速度和时间戳仍需真机验证；LAN 仍为 HTTP 明文。详见 `reports/history/ROUND87_MUSIC_QUEUE_LAN_TRANSFER_20261107.md`。
- **Round88（2026-11-07）：** 对照用户提供的 LocalSend 源码修正发现协议版本为 v2.2，扩展多 Wi-Fi / Ethernet 接口组播、接口动态刷新和发现服务重启保护；记录对端 HTTP / HTTPS 类型，并阻止未实现 mTLS 的 HTTPS 节点被明文降级。LocalSend 源码包许可证核对为 Apache-2.0。本轮未复制 LocalSend 应用源码；当前仍未实现 HTTPS/mTLS、IPv6 发现及真机网络验收。详见 `docs/audits/LAN_SHARE_LOCAL_SEND_V2_2_AUDIT_20261107.md`。


## 最新局域网快传整改

- **Round89–90（2026-11-07）：** 增加独立 mTLS 传输入口、客户端证书校验与证书指纹信任管理；HTTP 兼容监听与 mTLS 监听分离。
- **Round91–92（2026-11-08）：** 修复小文件二进制流预读、上传会话并发安全、活动 Socket 取消、传输 Trace ID 与源文件完整性核验。
- **Round93（2026-11-08）：** 新增清风可选断点续传 V1：HTTPS/mTLS 能力协商、4 MiB 有序分块、fsync 后 checkpoint、服务端权威偏移恢复、SHA-256 提交、无覆盖文件发布、token 请求头传递和过期清理。后续全链路复审又修复人工审批超时、Socket 注册/取消/服务停止竞态、提交后取消状态不一致、分块中途断开误判致命错误，以及稳定 transfer ID 租约未刷新的问题。LocalSend v2.2 标准上传端点保持不变。相关静态回归 180/180、存储层隔离行为测试 18/18；完整 Android 编译和双设备互传仍未验收。详见 `reports/ROUND93_FULL_CHAIN_AUDIT_20261108.md` 与 `reports/ROUND93_UPDATE_NOTICE_20261108.md`。

## Round95：云枢局域网共享与 LocalSend 上游嵌入准备（2026-11-12）

- 云枢主入口已改为“发起者共享手机目录”：SAF 选择共享根目录、二维码/临时访问码、同一局域网浏览、分类/搜索、图片/视频/PDF 预览、Range 下载；远端只读，不提供上传或删除接口。
- Round104 已将云枢目录共享恢复为原生应用间协议：私有 Wi-Fi/以太网 IPv4 监听、HTTPS/mTLS、SHA-256 证书固定与临时访问令牌；仅开放只读目录列表和下载 API，不返回网页页面。停止共享关闭 Socket 并撤销临时 token，保留 SAF 目录授权。
- Round94 E32 邮箱登录云端入口已从主导航下线；旧云端客户端源码保留用于历史迁移审计，未删除旧云端数据，也未宣称已自动迁移。
- 清风快传已纳入 LocalSend `1.18.2+64` 完整源码、Rust core、Android MethodChannel 桥接模板与 Flutter add-to-app 脚本。Round103 后不再静默回退旧 Kotlin 传输引擎；AAR 未构建时会显示不可用状态，双向 LocalSend 互操作尚未验收。
- 验证：云枢/集成静态断言 29/29，并通过 LocalSend finalizer 模拟 POM 合并/幂等性测试；AndroidManifest XML 解析通过；浏览器端 JavaScript `node --check` 通过；新增 Kotlin 文件解析扫描未发现语法诊断。`./gradlew :app:compileDebugKotlin` 未能启动，Gradle 8.11.1 Wrapper 下载因配置的 Tencent 镜像域名 DNS 失败而中止；未构建 APK、未进行真机/双设备测试。
- 详细记录：`reports/ROUND95_CLOUD_LAN_SHARE_LOCALSEND_INTEGRATION_20261112.md`、`reports/ROUND95_UPDATE_NOTICE_20261112.md`、`reports/ROUND95_VALIDATION_LOG_20261112.txt`。


## 局域网传输中心统一（Round103 历史版本，已由 Round104 扩展）

- `清风快传` 与历史 `云枢局域网共享` 入口现在统一打开原生「局域网传输中心」。旧 `cloud_lan_share` 路由仅作为兼容地址，指向同一页面。
- Round103 当时仅展示 LocalSend 主动设备互传；Round104 新增并恢复云枢目录共享模式，二者现共用一个入口但保持协议隔离。
- Round103 时旧云枢网页目录共享曾停止；Round104 已将其重构为原生应用间 HTTPS/mTLS 目录 API。LocalSend 的网页分享按钮仍从嵌入 UI 隐藏。
- 当前环境没有 Flutter/Dart/Rust 工具链，Flutter AAR 尚未构建。新 UI 会明确显示集成状态，不会悄悄回退到旧 Kotlin 传输代码。见 `integrations/localsend/README.md` 和 `reports/ROUND103_UNIFIED_LOCALSEND_TRANSFER_CENTER_20261120.md`。


## 局域网传输中心双模式与云枢原生客户端（Round104，2026-11-20）

- 同一个「局域网传输中心」提供「设备互传 · LocalSend」和「云枢目录共享」两种模式。前者负责主动发送/接收；后者负责本机目录常驻共享与另一台清风工具箱内的目录浏览/下载。
- 云枢服务改为 HTTPS/mTLS，只提供只读 JSON 目录 API 和文件下载，不再返回网页 HTML；配对包含临时访问码与主机证书 SHA-256 指纹。
- 停止共享撤销会话 token 并关闭服务，但保留用户选择的 SAF 目录授权。客户端内置二维码扫描和系统保存文件选择器，不跳转浏览器。
- 继续增加服务启动中/取消状态，降低重复启动风险；系统保存文件前清理远端建议文件名中的危险字符。云枢目前限 IPv4，客户端断点续传 UI 尚未实现。
- 验证：Round104 专项 26/26、云枢 31/31、统一入口 22/22、阅读/云端路由回归 32/32；Round101/102 与 LocalSend readiness 也通过。新增客户端 Kotlin 文件通过轻量接口桩编译；完整 Gradle 编译仍受既有镜像 DNS 阻断，未构建 APK，未完成真机/双设备验收。LocalSend Flutter AAR 仍未构建。详见 `reports/ROUND104_CLOUD_SHARE_NATIVE_CLIENT_20261120.md`。


## Round131：文件管理器目录统计与 ZIP 创建安全增强（2026-12-02）
- SAF 目录属性统计限制为最多 10,000 个条目、128 层深度和 2 GB 累计数据；遍历支持协程取消并检测重复目录引用。
- ZIP 创建限制为最多 10,000 个条目、128 层深度和 2 GB 实际读取数据；保留私有临时归档、完整成功后才写入 SAF 目标的流程。
- 属性统计超限或 Provider 读取失败时显示具体错误并恢复界面状态。没有运行 Gradle 编译或 APK 构建，按项目约定由用户本地编译。
