# 清风工具箱 v2.2 — Round90 LocalSend v2 mTLS 传输接入

日期：2026-11-07  
基线：Round89 `QingFengToolbox_v2.2_Round89_src`  
参考源码：用户上传的 `localsend-main.zip`（上游 LICENSE 为 Apache-2.0）

## 本轮目标

在 Round89 的 IPv4/IPv6 多接口发现与 TLS 身份基础上，把 LocalSend v2 的设备身份和 mTLS 模型接入现有 Kotlin 服务。保留清风工具箱原有 Android / Kotlin / Jetpack Compose 工程，不引入 Flutter/Dart/Rust 应用层，不修改 Gradle 镜像，不合并旧 ADB 工具箱代码。

## 真实源码变更

### 1. LocalSend v2 设备身份

- 对 LocalSend 兼容节点，`fingerprint` 使用 Android Keystore 自签名 X.509 证书 DER 字节的 SHA-256（64 位十六进制）；原清风随机设备 ID 作为 `qfDeviceId` 扩展保留，旧清风收藏键继续使用旧 ID。
- 设备发现报文中的 HTTPS 端口和协议由真实 TLS listener 状态决定；只有 TLS listener 成功启动且证书指纹格式正确，才公告 `protocol=https`。
- 通过 TLS 发现握手取得远端真实证书指纹，并与 UDP 公告、注册响应里的 fingerprint 做一致性核对。发现握手只用于 `/register` 与读取身份，绝不复用来传文件。
- 扫描回退同样先尝试 LocalSend 默认 HTTPS 端口，再尝试 HTTP 注册桥接；扫描到的响应指纹会与 TLS 会话实际证书再做比较。

### 2. mTLS 服务端与客户端

- 服务启动时保留旧 HTTP 监听端口，并另行创建 HTTPS/mTLS listener（端口范围 `53328–53337`，以实际占用端口为准）；TLS 端口写入 LocalSend v2 发现公告。
- TLS server 设置 `needClientAuth=true`，要求对端提交客户端证书；接收端验证客户端证书有效期、自签名主体和自签名签名，符合 LocalSend 风格的设备证书模型。
- 客户端通过 Android Keystore 身份提交自己的 mTLS 证书；发送任何 HTTP 请求字节前，先用人工确认保存的 64 位 SHA-256 固定远端服务端证书。
- TLS 客户端与服务端均显式协商 ALPN `http/1.1`，对齐 LocalSend 上游客户端配置，避免意外协商 HTTP/2。
- 出站连接仍先使用匹配目标路由的 Android `Network.socketFactory` 建立底层连接，再包装为 pinned TLS socket，避免 TLS 连接绕开当前 Wi-Fi / 热点网络。

### 3. LocalSend v2 传输端点接入

- 设备间传输走同一 pinned/mTLS connector：`/api/localsend/v2/register`、`prepare-upload`、`upload`、`prepare-download`、`download`、`cancel`。
- `prepare-upload` 的 PIN 使用标准 `?pin=` 查询参数传递（同时保留清风 `X-QF-Pin` 扩展头）；文件字节上传不再残留裸 Socket。
- 按 LocalSend 客户端行为，mTLS 会话的后续 `/download` GET 和 `/cancel` 不强制重复带 PIN，而是校验 `prepare-download` / upload session 记录的同一客户端证书身份；HTTP 兼容请求仍需 PIN。
- 服务端 `/register` 校验 JSON 中声明的 fingerprint 必须等于 mTLS 握手实际客户端证书 SHA-256；`prepare-upload` 同样核对声明身份。
- 上传 session、反向下载 session、分块上传、下载和取消都绑定远端 IP + 实际 mTLS 证书指纹。相同 IP 的另一张证书不能接管已有会话。
- 收藏设备自动接收只在 mTLS 已证明发送方证书与其 fingerprint 一致时生效；纯 HTTP 请求不能伪造 JSON fingerprint 触发收藏自动接收。
- 清风自有文本消息、已安装应用列表和 APK 下载是 QF 扩展端点，不属于 LocalSend 标准 API；这些出站请求同样复用 pinned/mTLS connector。

### 4. 设备信任 UI

- 设备详情显示真实 TLS 证书 SHA-256，支持“我已核对指纹，信任设备”和“撤销信任”。信任状态变化会立即刷新详情弹窗。
- 接收中心展示并支持复制本机 TLS 证书指纹，供用户通过另一可信渠道逐字比对。
- 入站请求展示 mTLS 发送方证书指纹；未使用 mTLS 的 HTTP 请求会明确提示风险。
- UI 明确说明：本机主动向 HTTPS 设备发送前必须完成本机信任；反向入站请求显示证书并按当前接收设置处理。双方都要主动发送时，两边各自完成核对和信任。

## 与 LocalSend 上游的对照范围

已对照用户提供源码中的：

- `packages/core/src/http/client/mod.rs`：pinned TLS、客户端证书、ALPN `http/1.1`。
- `packages/core/src/http/client/v2.rs`：标准 `?pin=`、prepare-upload、upload、prepare-download、download、cancel 的请求行为。
- `packages/core/src/http/server/v2.rs`：注册 fingerprint 与 mTLS 客户端证书匹配、prepare-upload PIN 和会话身份语义。
- `packages/core/src/http/server/mod.rs`：HTTP/HTTPS 服务端协议分支。
- `packages/core/src/http/dto_v2.rs`：v2 DTO 字段。

本轮是基于上游协议和安全模型的 Kotlin 原生接线，不是把 LocalSend 整套应用源码或 Flutter/Rust 代码复制进 ToolboxApp，也不宣称实现 LocalSend 全部 UI 与所有版本能力。

## 安全边界与未完成事项

1. **HTTP 兼容监听仍然保留旧设备文件传输端点。** 浏览器共享和旧版 HTTP 设备传输仍可通过明文 HTTP 工作；其内容不加密，PIN 不是加密。UI 已明确警告。新发现的 HTTPS 对端不会在 pinned TLS 失败时回退到 HTTP。
2. **入站 mTLS 采用 LocalSend 风格的有效自签名证书验证，不要求证书事先存在于本机信任列表。** 出站主动连接必须经过本机显式 pin 信任；入站传输依靠 mTLS 证书身份、PIN 和接收审批。用户开启“自动接收”时按该设置处理。纯 HTTP 收藏设备不再凭可伪造 fingerprint 自动接收。
3. **发现阶段证书暂不固定。** 发现只验证有效自签名证书并取得真实指纹；用户必须通过另一可信渠道比对完整 64 位指纹后，才能在设备详情中保存信任。尚未完成双向 QR/短码证书交换流程。
4. mTLS 端点、Android Keystore 身份生成、TLS 握手、ALPN、IPv6 multicast 与不同厂商网络栈尚未在真实 Android 双设备上验证。
5. LocalSend v2 的文件发送/接收 API 已接入主要 v2 端点；QF 文本消息和 APK 分享是自有扩展，并非 LocalSend 协议功能。文件夹、文件元数据、速度和系统网络表现仍需要真机互操作测试。
6. 由于当前执行环境无法解析 Gradle 镜像域名且没有 Android SDK，本轮没有完成 Android 工程编译或 APK 构建。不得把静态断言或 TLS helper stub 编译视为完整 Android 编译成功。

## 回归与验证

| 检查项 | 结果 |
|---|---:|
| Round90 mTLS / LocalSend 传输接线 | 32/32 |
| Round89 TLS / IPv6 | 16/16 |
| Round88 多接口发现 | 14/14 |
| Round87 文件传输 | 27/27 |
| Round87 音乐队列 | 8/8 |
| Round85 网络恢复 / LX 兼容矩阵 | 18/18 |
| Round62 转换 / 安全（含 152 个 Android XML 解析） | 17/17 |
| Round54 公告 / Bug 审计 | 7/7 |
| **专项断言合计** | **139/139** |

`LanShareTlsIdentity.kt` 使用最小 Android Context / KeyPairGeneratorSpec stub 进行独立 Kotlin 编译，结果通过；这只验证该 helper 的 Kotlin/JVM 语法与相关 API 调用形态，不等于完整 Android 工程编译。对 `LanShareService.kt` 的本地 Kotlin 解析检查未发现 `expecting` / `unexpected tokens` 语法诊断，但完整编译依赖缺失。

执行 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`：Gradle Wrapper 在下载原有 Gradle 8.11.1 distribution 时因 `UnknownHostException: mirrors.cloud.tencent.com` 失败，项目 Kotlin 编译没有开始。`ANDROID_HOME`、`ANDROID_SDK_ROOT` 均未配置，无法构建 APK。Round89 基线与本轮 `gradle-wrapper.properties` SHA-256 相同，未更改用户指定镜像源。

未进行真实 Android 设备互操作、吞吐对比或 APK 验证；本报告的 139/139 是源码静态专项断言，不等同真机测试。

## 本轮改动文件

- `app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/LanShareTlsIdentity.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt`
- `tools/test_round90_mtls_transport.py`（新增）
- `tools/test_round89_tls_ipv6.py`
- `tools/test_round88_lan_discovery.py`
- `tools/test_round87_file_transfer.py`
- `tools/test_round62_converter_security.py`
- `docs/audits/ROUND90_MTLS_TRANSPORT_20261107.md`（本轮报告归档）
- `reports/ROUND90_MTLS_TRANSPORT_20261107.md`（项目报告副本）

## 下一阶段建议

1. 在两台真实 Android 设备上做 LocalSend ↔ 清风双向互传，验证 mTLS 双方证书、PIN、接收审批、取消、断线和并发分块。
2. 增加可信设备管理页与二维码/短码的指纹交换体验，减少手动复制 64 位指纹的操作成本，但保留独立信道核对。
3. 根据实机结果决定是否将旧 HTTP 设备传输改为默认关闭的兼容开关；在不破坏旧版本迁移的前提下，逐步收紧明文入口。
4. 真机验证 IPv6 link-local scope、IPv6 ULA、热点/Wi-Fi 切换以及多接口传输吞吐。
