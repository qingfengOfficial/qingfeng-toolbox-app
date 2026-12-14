# 安全说明

## 威胁模型

本应用处理用户导入的书源/音源脚本、远程 API、用户选择的文件、局域网设备与第三方媒体服务器。远程脚本、压缩包、文档、媒体文件和局域网对端均按不可信输入处理。

## 已落实的防护（源码层面）

- 书源 `java.ajax` 仅允许 HTTP(S)，拒绝带 user-info 的 URL、本机/回环/链路本地/私有地址及非标准端口；每次重定向重新校验，最多 3 次；响应体上限 4 MiB，连接/读取超时 5 秒。
- 文件复制/移动、归档解压和部分 PDF/图片输出有数量、深度或大小预算；失败路径应清理部分输出并反馈实际结果。
- SAF 根目录仅在持久授权成功且目录可读时保存。
- 小组件配置校验当前 appWidgetId 对应的本应用 Provider。
- 精确闹钟授权变化后触发重排；Android 14+ 未获全屏通知意图时退化为普通高优先级通知。
- 局域网设备传输提供独立 HTTPS/mTLS 入口：服务端要求客户端证书，客户端验证用户已信任的证书指纹；清风断点续传只在该入口通过能力协商后启用。浏览器 HTTP 兼容端点仍然是明文。

## 尚未闭环

1. QuickJS 同步执行的超时只会让调用方停止等待；当前 wrapper 没有已验证的 interrupt API。超时任务仍可能占用 JS 线程，后续任务会被拒绝直至当前任务返回。
2. QuickJS wrapper/native `.so` 的原始来源、构建链、许可证和再分发授权待核验。
3. 第三方 JAR、Legado 移植源码和部分 Maven/JitPack 依赖的许可证/NOTICE 仍需逐项确认。
4. FFmpeg 取消与实时进度、PDF 解析早期预算、二维码逐帧内存优化仍需完成设备验证。
5. 局域网传输安全属性按入口区分：浏览器 HTTP 兼容入口不加密；设备间 HTTPS/mTLS 入口提供 TLS 链路加密、客户端证书认证和用户确认的证书指纹固定。清风断点续传扩展仅在该 mTLS 入口启用。不要把 PIN、token、来源 IP 绑定或 SHA-256 本身描述为加密。
6. Round101 续传 token 仍只通过 `X-QF-Resume-Token` 请求头或 HTTPS/mTLS prepare 请求体传输，不放在 URL；会话绑定真实 mTLS 客户端证书指纹、token 和当前来源 IP。IP 变化只有在同一证书并提供旧续传 token 后才允许迁移；迁移后 chunk/commit 在 entry 锁内重新校验当前 IP、证书和 token。此为受控会话迁移，不是关闭 IP 绑定。
7. checkpoint 元数据/token 放在 Android `noBackupFilesDir/qf_resume_v1` 私有目录（不参与自动备份），分块 payload 放在 app-scoped 文件目录；应用卸载或系统清理应用数据会删除这些数据。
8. 当前仍缺少双设备中断/重启/压力与磁盘故障实测，且尚未完成完整 Android Gradle 编译。源码静态断言不能替代运行时安全验收。

## 安全处理要求

- 不要把书源 JS 当作可信代码；不要在书源脚本中保存账号密码或长期令牌。
- 不要在公共 Wi-Fi 或不可信访客网络上进行敏感文件快传。
- 不要把 `MANAGE_EXTERNAL_STORAGE` 当作所有文件功能的默认前提；优先使用 SAF 能力。
- 报错和诊断日志必须脱敏，不输出 Cookie、Authorization、Token、密码或完整私密 URL。

- **Round87（2026-11-07）：** 局域网快传新增远端启动器可见应用列表与 APK 下载，仍受 PIN 保护；只枚举 Android 向本应用公开的启动器应用，不请求 `QUERY_ALL_PACKAGES`。HTTP 传输未加密，PIN 仅用于鉴权；请勿在公共/访客 Wi-Fi 上传输敏感文件。
- **Round88（2026-11-07）：** 对端发现报文中的 `protocol=https` 会被保留并显示；当前尚未实现证书指纹固定和双向 TLS，因此会拒绝向此类对端发送 HTTP 请求，禁止静默明文降级。本机 LAN 服务仍只提供 HTTP，PIN 仍不构成传输加密。LocalSend 参考源码包许可证为 Apache-2.0；本轮只参考协议和网络接口处理，没有复制其 Dart/Rust/Android app 源文件。


## Round93 断点续传边界

- mTLS 能力协商、证书 pin、真实客户端证书指纹与来源 IP 绑定是启用条件；HTTP 设备和浏览器兼容入口不会获得可恢复上传能力。
- 每块最大 4 MiB，只有在 payload `fsync` 并且私有 checkpoint metadata 更新成功后才对发送端确认偏移。
- 提交校验完整 SHA-256，文件名发布不允许 `REPLACE_EXISTING`；完成标记重复提交会再核验最终文件。
- token 不写入 URL。日志仅记录 Trace ID、阶段、偏移和脱敏的设备地址，不应记录 token、证书私钥或文件内容。


## Round93 全链路复审补充

- 首次 QF 续传 prepare 请求读取超时为 40 秒，高于接收端最长 30 秒人工审批等待；只对 prepare 调整，避免更改其他 API 的默认超时。
- 分块 Socket 注册、取消、服务停止和请求结束清理共享同一生命周期锁；注册时重新验证 token/IP/证书授权，停止期间拒绝新分块请求。取消会先关闭已有数据 Socket，再持锁删除未完成 checkpoint。
- 已提交会话不可取消，服务端返回 409 并保留完成标记与文件，避免接收文件变成无关联记录。
- 分块请求体提前结束或读取超时会回滚到最近一个 fsync checkpoint，并返回 HTTP 408 供客户端重新协商偏移；其他校验失败仍按对应错误处理。
- 发送端每次恢复都会刷新 clientTransferId 租约时间，并仅在租约仍有效时携带上一轮 token；服务端允许同一 mTLS 证书凭旧 token 受控迁移来源 IP，文件元数据仍须一致。过期租约会产生新 transferId，不复用旧 token。
- 以上是源码与 JVM 接口桩验证；Android 完整编译、TLS Socket 实际网络和两台设备互传尚未验收。


## Round101 阅读会话和局域网迁移补充

- 阅读 `java.put/get` 变量分为书源级回退状态与书目级状态；书目 key 基于书源 ID 和规范化 book URL。新搜索清理短暂搜索状态，但保留 CookieStore；Cookie/Cache 按书源命名空间共享。书目会话内变量有容量上限且最多保留 8 个活动/最近书目会话，LRU 淘汰可能让较旧书目重新运行初始化规则。
- 书源 JS 仍是不可信代码。Rhino 运行通过同步执行入口，目前没有经过验证的硬中断超时；复杂/恶意死循环规则仍可能占用执行线程。不能将 Reader Rhino 描述为已具备沙箱级资源隔离。
- mTLS IP 漫游只覆盖有旧 token 的已存在任务；设备证书更换、发送端 token 丢失、任务 TTL 过期或文件属性变化时，不会自动接管旧 checkpoint。必须重新发起新传输。
- 上述实现目前通过静态和 JVM 引擎测试，未完成真实 Wi-Fi 漫游/两设备分块写入竞态测试。

## 云枢网盘客户端（Round94）

- 云枢互联网传输只允许 HTTPS 根地址，OkHttp 使用系统默认信任链；不关闭证书校验、不回退到 HTTP。部署时应由 E32 反向代理提供有效 TLS 证书和精确 Origin。
- 客户端只持久化服务端会话 Cookie，并用 Android Keystore 派生的 AES-GCM 密钥加密；邮箱密码仅用于当次登录请求。
- 文件上传采用分片与 SHA-256；文件下载每段先写入私有暂存并同步落盘，随后才确认服务端 ACK。完成下载还会对照服务端 SHA-256。
- 云端文件删除是永久删除，且目录删除会递归删除内容；UI 必须在调用前明确告知并二次确认。
- 云盘 HTTPS 认证与 LAN mTLS 设备证书/指纹信任彼此独立。E32 注册、验证码及人机验证在网页端执行，客户端不伪造 CAPTCHA 响应。
- HTTPS 保护传输链路，不等同于文件端到端加密或服务端静态加密；云端文件 at-rest 安全依赖 E32 数据目录权限、主机磁盘和备份保护。当前 Android 客户端未引入客户端侧文件加密。

## 云枢局域网共享（Round95 历史设计，已由 Round104 替代）

- Round95 原始网页共享曾使用 HTTP 明文与带 token 的浏览器访问地址；该实现不再是当前云枢活动服务协议。旧代码只保留在历史 Kotlin 传输文件中供迁移审计，不应作为当前共享路径重新启用。
- 当前云枢目录共享以 Round104 原生应用协议为准：用户通过 SAF 明确选择共享目录，服务只枚举被授权目录树；远端 API 只允许 GET/HEAD，不提供上传、覆盖、重命名或删除。
- 当前监听器使用 HTTPS/mTLS，绑定选定的私有 IPv4 局域网地址，不绑定通配地址；客户端固定服务端 SHA-256 证书指纹并发送随机临时 Bearer Token。token 仅放在 Authorization 请求头，不放 URL。
- 二维码只包含原生客户端配对 JSON，不生成浏览器 URL；服务不返回 HTML 目录页面。停止共享关闭 Socket、清除 token/端口/地址/指纹，但保留 SAF tree URI 和持久读取授权。
- 当前仅支持 IPv4；每个目录最多返回 2,000 项，单会话最多登记 12,000 个文档；客户端断点续传、完整文件 SHA-256 下载校验与桌面原生目录浏览客户端尚未实现。服务端的 Range 响应能力不能视为端到端续传已实现。真机/双设备 mTLS 与文件下载尚待验收。

## LocalSend 上游嵌入（Round95–104 历史，Round228 已移除）

> 以下为 Round95–104 的历史边界；相关 Flutter/Rust 模块、`:localsend-core` 和 `file_share` 阻塞页均已在 Round228 删除，当前文件快传为 FastShare v1 直连。

- Round95–104 时 vendored LocalSend 上游 Flutter/Rust 模块尚未生成 AAR；当时 `file_share` 不再回退旧 Kotlin 传输引擎，而是显示明确的构建阻塞状态。
- Round95–104 时 LocalSend 上游协议、TLS、设备发现、审批和文件传输状态机由上游维护；当前不再引入该上游，也不在 Compose 宿主中复制第二套 LocalSend 状态机。
- Round104 发布前曾要求检查上游权限与 APK 分发渠道；Round228 后不再有 LocalSend AAR、宿主 Gradle 集成或双设备 LocalSend 互通验收项。

## Round103 局域网传输统一状态（历史记录，已由 Round104 修订）

- Round103 当时曾停止旧云枢网页共享、清理其会话状态与 SAF 授权；该清理行为在 Round104 已移除，不再作为当前行为。
- Round104 时中心同时提供 LocalSend 设备互传与云枢原生目录共享两个模式；Round228 后设备互传改为 FastShare v1，云枢目录共享仍独立维护协议、状态与生命周期。
