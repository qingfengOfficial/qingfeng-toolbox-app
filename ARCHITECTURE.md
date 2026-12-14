# 架构说明

## 应用结构

应用采用单 Activity + Compose Navigation。`ToolboxApp` 负责主题与导航宿主；`AppContainer` 以 application context 提供按需创建的依赖，避免启动时无条件初始化数据库、服务和文件能力。

## Round133/134 当前源码事实（优先于下方历史方案记录）

> 本文保留了多个 Round 的演进记录。Round95/104/106 的部分集成方案后来已被实际源码替代；接手开发时先按本节确认当前实现，不能照抄旧计划。
>
> Round134 是工程基建轮（AAPT2 可移植性、JVM 单测、CI、YunX schema 导出），不改变下列架构边界。

- **文件快传当前为 FastShare v1 直连实现。** `app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt` 是门面，`filetools/direct/` 负责 UDP 39772 发现、TLS 39771 直连、控制帧、1 MiB 文件块、断点续传、SHA-256 校验和 MediaStore 落盘。协议移植自 `XNova65/XNova-FastShare`（MIT），不再包含 LocalSend HTTP 53317、`:localsend-core`、PIN 或严格兼容模式。
- **传输入口采用双模式中心。** `MainScreen.kt` 中 `file_share` 与兼容路由 `cloud_lan_share` 均进入 `LocalTransferCenterScreen`；中心分别呈现「设备互传」与「云枢目录共享」。两个模式只共用入口，不共用协议、账号或任务状态。
- **云枢目录共享是独立原生服务。** `CloudLanShareService.kt` 使用 TLS 双向认证服务端，只允许 `GET`/`HEAD` 只读访问，使用临时 Bearer 会话并提供目录信息/列表/下载接口；下载支持 Range 和 SHA-256 元数据。它不同于 Round95 早期浏览器 HTTP 原型。
- **YunX 当前通过 Compose 内嵌。** `ToolboxApp.kt` 调用 `YunXRuntime.install(this)`；`PanResolverScreen.kt` 直接组合 `com.yunx.app.ui.MainScreen(embeddedInToolbox = true, ...)`，由清风导航栈返回，不再启动内部 YunX Activity。`feature-yunx` 保留独立业务、数据库和下载任务域。
- 旧的 `localsend-core/`、`integrations/localsend/`、`third_party/LocalSend-reference/` 已删除；新协议许可保存在 `app/src/main/assets/licenses/FASTSHARE_MIT.txt`，并在「开源与合规」页面展示。
- 音乐继续使用 QuickJS，阅读书源继续使用独立 Rhino；阅读器只按用户当前要求维护书源搜索、书籍信息、目录和章节正文核心链路。

下方 Round95、Round104、Round106 等章节用于追溯历史决策。凡与本节及当前源码冲突的 Activity、Flutter/AAR、浏览器 HTTP 等描述，均视为历史状态，不作为当前开发任务。

## Round228 直连快传（当前实现）

- **发现**：`DirectDiscovery` 监听/广播 UDP 39772；`advertise` 携带 protocolVersion、deviceId、displayName、address、sessionId、port、certificateFingerprint、platform。每次启动接收端生成新的 128 位 sessionId。
- **连接**：`LanShareTlsIdentity.createDirectClientSocket` 使用 TLS 1.2/1.3 并固定发现报文里的证书 SHA-256；`DirectServer` 用同一设备身份监听 39771，接收端可选要求客户端证书。
- **协议**：`hello → helloAck → offer → decision → resume → 每文件 fileStart → 1 MiB 分块 → 零长度结束 → fileComplete(SHA-256) → ack → complete`。控制帧为 4 字节大端长度 + UTF-8 JSON，文件块为 4 字节大端长度 + 字节，单帧/块上限 1 MiB。
- **落盘**：`DirectStore` 先写 `cacheDir/qf_direct/<session>/<fileId>.part`，按 resume 偏移追加；完整长度和 SHA-256 通过后，以 `IS_PENDING` 写入 `Download/清风快传`，再发布并删除 partial。同名文件自动加序号。
- **界面**：`FileShareScreen` 保留发送、接收、记录三页和设备收藏/详情；移除 PIN 输入、严格兼容开关和 LocalSend 文案，新增「接收设置」只控制自动接收。
- **许可**：协议与网络层保留 FastShare MIT 版权头；本项目仍为 AGPL-3.0，其他上游许可证不因本轮删除。
## 主要边界

- **Presentation**：Compose Screen、UI State、用户事件；不应在 Composable 中直接执行阻塞式文件/网络/数据库任务。
- **Domain**：Repository/UseCase，承载搜索、转换、播放队列、阅读章节等业务规则。
- **Data**：Room、Preferences、SAF/ContentResolver、HTTP 客户端和本地文件读写。
- **System**：Foreground Service、WorkManager、AlarmManager、BroadcastReceiver、AppWidget 与 CameraX 生命周期。

## 数据与生命周期原则

1. Room DAO 的 suspend API 只能从协程上下文调用。
2. SAF URI 必须在确认持久授权成功后保存；启动恢复时重新验证授权。
3. 服务状态必须以服务/持久状态为事实来源，页面重建不能把运行状态重置为默认值。
4. 长任务必须有明确取消语义、临时文件清理和可恢复状态；不能把“停止等待”描述为“底层任务已终止”。
5. 每个功能模块维护独立 UI 信息架构。音乐、阅读、视频不强制统一主题或导航。

## 依赖注入

`AppContainer` 是应用级组合根。新增系统服务时应避免在全局启动路径创建实例；优先由功能首次使用时懒加载，并确保 Service/Worker/Activity 使用 application context 或明确的生命周期 owner。


## 局域网传输扩展（Round93 历史，已被 Round228 取代）

- LocalSend v2.2 标准传输端点维持原语义；清风断点续传通过 `/api/qf/v1/capabilities` 单独协商，不改写标准 `/upload`。
- 续传仅运行于已固定对端证书指纹的 HTTPS/mTLS 连接；会话同时绑定真实客户端证书指纹和来源 IP。
- 部分 payload 位于 app-scoped `QingfengShare/.qf-resume`，token/checkpoint metadata 位于 Android `noBackupFilesDir/qf_resume_v1` 私有目录（不参与自动备份）；持久化偏移只在数据 fd sync 后确认。
- 取消会关闭对应活动 chunk socket；服务停止关闭 socket 但保留有效 checkpoint，允许客户端进程恢复后重新查询服务端偏移。
- 文件提交先校验完整 SHA-256，再执行同文件系统、不覆盖目标的移动；文件名冲突会重新分配，恢复流程能识别移动成功但完成标记尚未落盘的窗口。


## 云枢网盘与局域网快传边界（Round94）

- `filetools.cloud.CloudDriveRepository` 连接自托管云枢 E32 API，处理 HTTPS 会话 Cookie、云端元数据、分片上传和持久化 Range 下载；只使用账号个人空间。
- `filetools.cloud.CloudDriveScreen` 是文件工具中的独立云端页面；云端下载先暂存于应用私有目录，落盘分段后发送 E30 ACK，最终校验 SHA-256 并发布到 MediaStore Downloads。
- 云端登录 Cookie 使用 Android Keystore + AES-GCM 加密保存；邮箱密码不持久化。公开部署必须使用系统信任的 HTTPS 证书。
- `LanShare` 的当前实现是 FastShare v1 直连（Round228 起）；Round94 当时还是 LocalSend v2.2 + QF Resume。云盘接口始终独立，不把局域网设备信任转为云端登录凭据。

## 云枢局域网手机共享（Round95）

- `filetools.cloudlan.CloudLanShareScreen` 是云枢当前入口：发起者通过 SAF 选择一个共享根目录，页面显示局域网地址和带临时访问码的二维码。
- `filetools.cloudlan.CloudLanShareService` 绑定到 Wi-Fi/以太网私有 IPv4 地址，不绑定 `0.0.0.0`；以独立前台服务运行，通知栏可停止共享。
- 远端只提供 `GET` / `HEAD`：目录列表、图片/视频/PDF 预览、Range 下载；没有上传、覆盖、重命名或删除 API。
- 远端 document URI 只能从当前 SAF 树的子文档枚举结果登记到内存映射表，浏览器不能提交任意 `content://` URI。
- 访问令牌随机生成，仅在共享运行期间有效；停止服务会关闭监听 Socket 和全部活动客户端 Socket、释放 WakeLock 并清除令牌；服务代际号用于隔离重启前后的 accept loop。当前使用局域网 HTTP，令牌不是传输加密；只建议在可信 Wi-Fi 使用。
- Round94 E32 邮箱登录云盘页面已从主导航入口下线；旧 `CloudDriveRepository` / `CloudDriveScreen` 源码保留以便历史数据/服务迁移审计，不代表本轮仍提供公网云端账号空间。

## LocalSend 上游嵌入边界（Round95 历史方案，Round228 已彻底移除）

> 以下目录和运行路径均已删除，仅用于追溯当时的集成决策。当前文件快传入口是 `LanTransferCenterScreen`，协议是 `filetools/direct/` 的 FastShare v1。

- Round95 时 `integrations/localsend/upstream/` 曾保存 LocalSend 1.18.2+64 完整源码快照，包括 Flutter UI、`localsend_isolates`、Rust core、Android 原生桥和 Apache-2.0 LICENSE；Round228 已删除。
- `integrations/localsend/android-host-bridge-template/` 曾保留上游 Android MethodChannel 桥接模板；现已不存在。
- Round95 时 `file_share` 路由曾通过 `LocalSendHostEntryScreen` 检查嵌入 Activity 是否已构建；当前 `LocalSendHostEntryScreen` 已删除，`file_share` 直接进入 `LanTransferCenterScreen` 的 FastShare v1 设备互传。
- 当前不允许再引入 LocalSend HTTP 53317、`:localsend-core`、PIN 或 Flutter/Rust 传输依赖；文件互传只维护 FastShare v1 直连链路。

## 阅读器翻页动画（Round138 / Round139 / Round140）

Round140 把逐帧位移全部放进 `graphicsLayer {}` / `drawWithContent {}` 的 lambda，
拖动只失效图层不重组；新增 `canTurn` 边界判断与跨章提交；音量键经
`ReaderHardwareKeys` 由 Activity `onKeyDown` 路由到 `turnReaderPage`。

## 阅读器翻页动画（Round138 / Round139）

Round139 起覆盖与平移支持跟手拖拽：`ReaderPageTurnGeometry` 计算基准页/覆盖页位移与 22% 提交阈值，
`ReaderPageTurnSurface` 内 `detectHorizontalDragGestures` 驱动 `Animatable`，松手回弹或提交；
点击翻页保留 240ms 过渡。`dragEnabled` 与选区手势互斥。

## 阅读器翻页动画（Round138 初始版）

- 固定分页模式：点击、左右滑动、仿真（iOS curl 页栈）、覆盖、平移；纵向滚动保留 measured page。
- 覆盖/平移由 `ReaderPageTurnSurface` 实现：页码变化后 240ms 位移过渡，覆盖模式旧页在上并叠加 30dp 渐变阴影，平移模式两页同步横移。
- 排版仍由 `io.legado.app.feature.reader.core.layout.ReaderPaginator`（Legado measured-page 移植）产出页面；绘制宿主为 Compose Canvas。

## 接收模式与自检（Round136 / Round137 历史，已被 Round228 取代）

接收端有两种互斥模式，由 `qf_file_share` 的 `standard_receive` 偏好决定：

- 增强模式（默认）：`LanShareService` 自带 HTTP 53317 + HTTPS 服务端，提供 mTLS 指纹核对、断点续传、反向下载。
- 严格兼容模式：只启动 `:localsend-core` 的 `LocalSendServer`（HTTP 53317），关闭 TLS 与断点续传。启动后用 loopback 请求 `/info` 自检，失败即回退增强模式。

标准模式落盘：Android 10+ 写 `MediaStore.Downloads`（`Download/QingfengShare`，`IS_PENDING` 两阶段提交），低版本写应用外部下载目录；失败/取消通过 `onFileAborted` 删除残留。审批沿用 `IncomingRequest` 弹窗，纯 HTTP 不做收藏设备自动放行。

## 接收端与自检（Round136 历史）

- `:localsend-core` 的 `server/LocalSendServer` 是 LocalSend v2.2 接收端：自带最小 HTTP/1.1 解析（不引 NanoHTTPD），路由 info / register / prepare-upload / upload / cancel；PIN 判定复用 `PinAuthenticator`，逐 IP 失败计数。
- `IncomingTransferManager` 管会话与落盘：prepare 登记文件与一次性 token，upload 按 token 打开 `UploadTarget`，写完校验声明大小与可选 SHA-256；cancel 后写入抛错并回 400。
- 目前服务端只绑定 127.0.0.1 供 `LanShareSelfTest` 回环验收；53317 端口仍由 `LanShareService` 提供（含 TLS 与断点续传），两者不可同时监听。
- 阅读器 EPUB 走“完整渲染优先、`EpubBook` 回退”的双路径。

## 阅读器与文件传输底层（Round135：上游源码移植；快传部分已被 Round228 取代）

- `:reader-core`（`com.toolbox.reader.core`）是本地书解析底层，移植自 Legado 社区 fork `dlgt7/legado`（GPL-3.0，见 `reader-core/NOTICE/`）：
  - `TxtChapterDetector` 复刻 `io.legado.app.model.localBook.TextFile` 的“按规则打分选目录正则 → 全文扫描 → 章节区间 → 超长拆分”，字符区间语义与上游一致；
  - `reader/txt_toc_rules.json` 直接来自上游 `assets/defaultData/txtTocRule.json`，26 条内置规则（含启用开关）；
  - `EpubBook` / `EpubTocParser` 覆盖 OPF 元数据、NCX 与 EPUB3 nav 目录、锚点片段截取，替代原先只用正则扫 `<item>` 的写法；
  - `BookCharsetProbe` 以 BOM → 零字节特征 → 严格 UTF-8 → GB18030 的顺序判定编码，不再依赖 icu4j。
- Round135 时 `:localsend-core`（`com.toolbox.localsend.core`）曾是 LocalSend v2.2 协议底层，移植自 `mouse233/localsend-kotlin`（Apache-2.0）；Round228 已删除该模块与 `localsend-core/NOTICE/`。
  - `LocalSendProtocol` 常量、`model/*`（含可空 `DeviceInfoPayload` 的严格校验）、`LocalSendJson`、`PinAuthenticator`；
  - `LocalSendClient` 保留 prepare-upload → 401 取 PIN → 逐文件 upload（带 token）→ cancel 的完整状态机，`SendFile.openStream` 取代 Android `Uri`，OkHttp 可注入，可在 JVM 单测里跑真实 socket。
- 宿主接入：`ReaderLocalBookLoader` 用 `EpubTocParser` 取 EPUB 目录标题并写入 `LocalBookContent.chapterTitles`；`ReaderScreen` 的目录面板改为 `TxtChapterDetector`（本地 TXT）+ 目录标题锚点（EPUB），替换原先只认“第 X 章”的单条正则；Round135 时 `LanShareService` 的端口/组播/端点路径取自 `LocalSendProtocol`，Round228 后已改为 `DirectProtocol` 的 UDP 39772 / TCP 39771。
- 接收端仍由 `LanShareService`（NanoHTTPD 之外的裸 Socket 实现）承担；本轮未把 `/upload` 服务端换成 NanoHTTPD，也未把 UI 发送按钮切到 `LocalSendClient`，避免在无真机回归的前提下破坏现有 QF 断点续传链路。

## 互联网网盘解析边界（Round105 / Round106 历史接入记录）

- `filetools.panresolver.PanResolverScreen`、`PanResolverViewModel` 和 `PanShareDetector` 提供独立互联网网盘解析入口；路由为 `pan_resolver`，不复用 `CLOUD_DRIVE` / `CLOUD_LAN_SHARE`。
- Round105 外部 YunX 深链方式仅作为历史记录，已由 Round106 的 `:feature-yunx` 完整源码模块取代；当前通过显式内部 Activity 在同一 APK 内打开 YunX 工作台。
- 网盘账号、媒体账号、解析历史、收藏、下载任务、预览/播放器和相关设置由 YunX 自己的页面、Room `yunx.db`、`yunx_settings` 管理；清风快传与云枢局域网共享仍保持各自协议和业务状态。
- YunX 的 Android namespace 保留 `com.yunx.app`，但最终 applicationId 是 `com.toolbox.allinone`。YunX 初始化由 `ToolboxApp` 调用 `YunXRuntime.install()`；不得恢复假设 applicationId 为 `com.yunx.app` 的 anti-tamper/主动退出代码。
- 凭证 Cookie/token、登录授权字段、下载请求头、备用下载源和合轨请求头使用 Keystore AES-GCM；普通下载任务中的原始直链字段仍按上游 schema 保存，可能含时效签名参数，因此日志必须经 `LogRedactor` 脱敏，且不要导出原始数据库。
- 互联网网盘解析、媒体链接解析、LocalSend 主动设备互传、云枢局域网目录共享是不同业务域；可共享系统文件存储能力，但不得共享账号凭证、会话或传输任务状态。
- 本模块由上游 YunX 1.3.1 AGPL-3.0 源码修改而来；发布时须随包提供对应完整源码、修改说明与许可证。Gopeed bridge JAR 仅有 API classes，Gopeed native kernel 不在上游快照中，需用户导入兼容 AAR/native core 后才能启用该可选引擎。

## 音乐与阅读取链边界

音乐与阅读是两个独立业务域，禁止互相依赖对方的取链实现：

- **音乐取链**：仅由 `media/` 下的 `MusicApiClient`、`LxJsEngine`、`MusicPlaybackResolver` 等组件负责，输入是音乐平台/音乐源数据，输出是音频播放地址与音乐元数据。
- **阅读书源取链**：仅由 `reader/` 下的 `ReaderBookSourceRepository`、`ReaderBookSourceEngine`、`ReaderBookSourceEnginePool` 和 `ReaderRhinoEngine` 负责，遵循 Legado 书源 JSON 规则，独立处理搜索、书籍信息、目录、章节正文与书源脚本。
- 两条链路不共享解析器、规则模型、脚本上下文、请求状态、缓存或业务 API。音乐独占 `com.whl.quickjs` / `QuickJSContext` / 原生 wrapper，由 `LxJsEngine` 管理；阅读书源使用随 Legado 运行时提供的 `RhinoScriptEngine`，每个 `bookSourceId` 由 `ReaderBookSourceEnginePool` 创建独立 `ReaderRhinoEngine`、独立 RuleData/会话存储和请求桥接。阅读侧的 `AnalyzeRule` / `AnalyzeUrl` 通过 `RuleScriptEvaluator` 显式注入该实例，禁止回退到音乐 QuickJS 或跨书源全局 JS 会话。
- 包依赖方向固定：`reader/` 不得 import `media/`，`media/` 不得 import `reader/`。修改一侧取链时不得顺手改写另一侧。

### Round101 阅读会话与文件传输边界

- 阅读书目会话由书源引擎池中的 Reader Rhino 实例管理，变量作用域为 sourceId + canonical book URL；搜索行变量在提取 bookUrl 后迁移到书目会话。Cookie/Cache 保持 sourceId 级共享，音乐 JS/QuickJS 不参与阅读执行。
- Round101 时局域网标准 LocalSend v2.2 端点、QF mTLS 断点续传扩展、云枢局域网目录共享、云枢互联网网盘被视为四个独立入口/协议层；Round228 后第一项已替换为 FastShare v1，云枢目录共享与互联网网盘仍独立。


## 局域网传输统一入口（Round104 历史方案记录，Round228 已改为 FastShare）

> 以下描述 Round104 当时的状态；当前同一中心仍由 `LanTransferCenterScreen` 承载，但设备互传已换成 FastShare v1，名称也不再是「设备互传 · LocalSend」。

- `file_share` 与兼容用的 `cloud_lan_share` 路由均映射到同一个 `LocalTransferCenterScreen`；中心内分为「设备互传」和「云枢目录共享」两个模式。Round104 时前者名为「设备互传 · LocalSend」。
- 设备互传当前只负责 FastShare v1 的发现、发送/接收、接收审批和传输队列；云枢目录共享独立提供本机作为只读目录主机、远端原生客户端目录浏览/下载。两者共用入口，不共用协议。
- 云枢目录服务通过 HTTPS/mTLS 工作；客户端固定主机 SHA-256 证书指纹并提供临时 Bearer Token。仅提供 `/api/info`、`/api/list`、`/download` JSON/文件接口，不提供 HTML 页面、上传、覆盖或删除接口。
- 停止云枢共享会关闭监听 Socket、清除 session token/端口/地址/指纹，但保留用户选择的 SAF tree URI 和持久读取授权；进入传输中心不再清理云枢状态。
- Round104 时宿主曾隐藏 LocalSend 上游网页链接分享与网页上传入口；Round228 后上游入口已整体删除，不再存在“隐藏/回退”路径。
- Round104 时 Flutter AAR 尚未构建；Round228 已取消该路线，不再有 LocalSend FlutterActivity 运行路径，也不再需要等待 Flutter/Rust 工具链。


## Round106 · YunX 完整解析功能区（Activity 打开方式已由 Round126 Compose 内嵌替代）

- `:feature-yunx` 是独立 Android Library，保留 `com.yunx.app` namespace、YunX MainScreen/账号/解析/下载/预览/设置的页面与仓储实现。
- 它由主应用 `ToolboxApp` 通过 `YunXRuntime.install()` 初始化，并由工具箱中的 `PanResolverScreen` 使用显式内部 Activity 打开；YunX 组件仍可通过自身 Activity-alias 接收系统分享和分享链接。
- YunX 保留 `yunx.db`、`yunx_settings`、下载任务、账号与媒体平台数据；不复用清风快传或云枢局域网共享的数据/协议/状态。
- 凭证与请求头使用 Android Keystore AES-256-GCM；凭证 AAD 按用途隔离。历史明文/v1 内容成功读取时升级为 v2；不可解密时原样保留。
- 模块与主程序处于同一个应用 UID/进程/安装包；Android 资源/依赖由 Gradle 合并。模块独立是业务边界，不代表独立安装包或独立进程。
