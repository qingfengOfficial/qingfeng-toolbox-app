# Round104：双模式局域网传输中心与云枢原生客户端

日期：2026-11-20  
基线：`清风工具箱_v2.3_局域网传输中心统一_LocalSend_Round103_20261120_src.tar.gz`

## 本轮目标

在保留 LocalSend 主动设备互传的同时，恢复云枢“本机作为共享主机、另一台设备浏览目录并下载”的能力。两个模式共用同一个 Compose 传输中心入口，但不混用网络协议，也不把云枢目录共享包装成浏览器网页。

## 修改内容

### 1. 统一入口保留两个模式

- `LocalTransferCenterScreen` 增加「设备互传 · LocalSend」与「云枢目录共享」两个模式入口。
- `file_share` 与历史 `cloud_lan_share` 路由仍映射到同一个传输中心。
- 删除进入传输中心时停止云枢服务、清空云枢偏好、释放 SAF tree URI 授权的旧清理逻辑。
- LocalSend 上游仍只负责主动设备发现、发送/接收、审批、队列与重试/取消；不承担持续目录共享。

### 2. 云枢改为原生应用间目录协议

- 保留 SAF 共享目录选择和持久读取授权。
- 主机服务以 HTTPS `SSLServerSocket` 监听选择出的局域网 IPv4 地址。
- 使用 `LanShareTlsIdentity` 的 Android Keystore 设备身份，启用 mTLS；配对数据携带服务端 SHA-256 证书指纹，客户端按指纹固定服务器身份，并提交本机设备证书。
- 每次启动生成独立随机 Bearer Token；只接受 `Authorization: Bearer ...`，移除 query string token 认证。
- API 仅有 `/api/info`、`/api/list`、`/download`；根路径不再返回 HTML，网页访问返回 JSON 404。
- 只允许 GET/HEAD；无上传、覆盖和删除接口。目录项使用 SAF Document URI 映射的不可猜测 key，不接收文件系统路径。
- TLS KeyStore 预热放入 Service worker，避免在 Service 主线程同步生成 RSA 密钥。
- 停止服务时关闭 socket、释放 WakeLock、清空会话 token/端口/地址/证书指纹；保留已选择的 `tree_uri` 与 SAF 持久授权，支持重新启动。
- 增加 `starting` 状态回传，服务准备密钥与监听器时显示启动中，避免页面反复点击造成重复启动；失败/取消/停止时清除状态。
- 下载保存前过滤路径分隔符、控制字符和文件名特殊字符，避免远端文件名污染系统保存对话框的建议名称。

### 3. 原生客户端与 UI

- 云枢界面新增「本机共享 / 浏览共享」子页。
- 远端客户端可在应用内扫描配对二维码，解析 JSON 配对数据并固定证书指纹。
- 支持目录层级浏览、返回上级/刷新，以及通过 Android `CreateDocument` 系统保存对话框下载文件。
- 不使用 WebView，不生成可供浏览器打开的访问 URL，不将目录浏览或下载导向浏览器。

### 4. 文档同步

更新 `integrations/localsend/README.md`、`ARCHITECTURE.md`、`PRIVACY.md`、`README.md`、`CHANGELOG_v2.3.md` 和发布检查清单，修正 Round103 对“云枢共享已下线”的描述。

## 当前明确限制

- 云枢服务端目前只发现并绑定私有 IPv4 LAN 地址；本轮未实现云枢 IPv6 主机发现/监听。当前目录单次列出上限 2,000 项，活动 SAF 文档注册表上限 12,000 项。
- 客户端有目录浏览与下载；本轮没有做断点续传 UI/客户端 Range 恢复，也没有实现远端媒体预览或完整下载 SHA-256 校验。
- 当前原生浏览客户端是清风工具箱内置客户端；尚无桌面端配套目录浏览客户端，因此不能宣称任意电脑都能直接浏览该协议。LocalSend 设备互传继续由 LocalSend 上游处理。
- QR 扫描与相机权限流程复用了现有二维码扫描器，但未做真机扫码验收。
- LocalSend Flutter AAR 仍未构建；因此 LocalSend 上游 Activity 仍不能宣称可运行。
- Gradle 全工程编译未能启动，不能证明 Android/Compose 类型检查、APK 构建或运行时 TLS 成功。

## 验证结论

- Round104 专项检查：26/26 PASS；更新后的 Round95 云枢检查 31/31 PASS，Round103 统一入口检查 22/22 PASS，Round94 阅读/云端路由回归 32/32 PASS；Round101/102 阅读与传输回归分别 27/27、15/15 PASS，Round96 LocalSend readiness 9/9 PASS。
- AndroidManifest XML 解析：PASS。
- 新增 `CloudLanShareClient.kt` 使用轻量 Android/JSON/TLS 接口桩进行 Kotlin 编译：PASS（验证客户端 Kotlin 类型/语法，不代表 Android 真机网络行为）。
- 6 个变更 Kotlin 文件的独立 `kotlinc` 语法诊断扫描：未发现 `expecting`、unexpected tokens、unclosed 等语法诊断；由于执行环境没有 Android/AndroidX classpath，完整单文件编译仍出现大量预期的 unresolved reference，不能视为 Android 编译通过。
- `./gradlew :app:compileDebugKotlin --no-daemon`：BLOCKED。Wrapper 尝试下载既有 Gradle 8.11.1 时，`mirrors.cloud.tencent.com` DNS 返回 `UnknownHostException`。未修改 Gradle 镜像源。
- 未构建 APK；未进行真机测试、双设备 TLS 握手/配对、目录遍历、大文件下载、断网恢复或 LocalSend 双向互通验收。

本轮是源码实现与定向静态验证，不是发布级运行验收。
