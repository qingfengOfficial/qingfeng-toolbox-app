# 清风工具箱 v2.2 — Round92 传输引擎可靠性整改

日期：2026-11-08  
基线：Round91 局域网快传源码  
协议参考：LocalSend v2.2（Apache License 2.0）

## 本轮范围

本轮优先修复传输生命周期、并发状态、文件完整性和小文件上传问题；保留清风原有 Kotlin / Android / Jetpack Compose 架构、音乐/阅读/视频独立模块，以及 HTTP 浏览器兼容端口与 pinned mTLS 设备传输端口的隔离。没有修改 Gradle 镜像源。

## 修复与增强

### P0 — 修复小文件上传体被 HTTP 层提前消费

旧 `handleHttp()` 对所有请求按 `Content-Length` 预读 JSON body；当标准 `/api/localsend/v2/upload` 文件体不超过 4 MiB 时，文件数据会先被当作 JSON 读走，后续流式拷贝从剩余字节开始，造成小文件缺头、长度不符或接收卡住。

修复：`/api/localsend/v2/upload` 被明确识别为原始流式请求，不再进入 JSON body 预读分支。JSON 请求仍受 4 MiB 上限约束；文件流继续直接交给 `handleUpload()`。

### P1 — 并发上传会话与取消生命周期

- `UploadSession.files` 改为 `ConcurrentHashMap`，避免并发文件完成/取消时普通 `MutableMap` 竞争。
- 按发送方 IP 原子预留活动上传会话，消除“先检查、后插入”造成的并发 prepare-upload 双会话竞态。
- 维护 `sessionId -> fileId -> Socket` 活动数据连接表；收到 `/cancel` 时先标记会话取消、移除会话/预留，再关闭关联 Socket。
- 服务停止时关闭所有活动上传 Socket，避免残留阻塞连接。
- 接收循环增加取消检查；失败或校验不通过时删除未完成的 MediaStore/私有文件，不提交为可见文件。
- 一个文件上传失败后，发送端取消剩余接收会话，释放对端会话锁。

### P1 — 发送端取消和网络恢复

- 发送协程使用子协程看护 Socket；父任务取消时关闭对应 Socket，打断阻塞的网络读写，而不是只在下一次 1 MiB 读循环检查状态。
- 仅对“连接建立阶段”进行一次短延时重试。已经发送过 payload 后不自动重放，避免 ACK 丢失时重复生成文件。
- 批量传输出现失败时主动取消接收端 session。

### P1 — 双端文件完整性

- 发送前在单次流式扫描中同时计算真实字节数和 SHA-256；无法读取文件或已知大小不一致时，在发起远端会话前失败，不再静默将摘要降为 null。
- 上传时再次计算 SHA-256，并核对实际读取字节数与预检结果；文件在预检后发生变化时终止传输。
- 接收端继续检查声明大小与实际写入大小，并验证 SHA-256；校验失败会删除临时落盘内容，不将其标记为完成。
- 单文件仍限制 8 GiB；一次接收会话最多 128 个文件，已声明文件大小总和上限 32 GiB。

### P2 — Trace ID 与可诊断日志

- 每批发送生成 Trace ID，并通过清风扩展字段 `qfTraceId` 传递给清风接收端；LocalSend 标准字段与端点不变，未知扩展字段由兼容客户端忽略。
- 日志事件覆盖预检、prepare 响应、连接重试、发送 body 完成、接收预备、接收提交、取消和失败。
- 日志不记录 PIN、TLS 私钥、令牌、完整证书指纹或文件内容；文件用序号/短 ID 关联。
- `TransferResult` 增加可选 Trace ID，传输历史持久化该字段，并允许复制给问题排查人员。

### P2 — UI 与请求防护

- 接收中心显示实际接收字节、总字节、百分比和估算速度，不再只显示百分比。
- 发送历史展示 Trace ID，并提供复制入口。
- HTTP header 上限收紧为 32 KiB，并把 header 接收超时设为 15 秒；payload 仍保留较长读写超时，以适应慢速 Wi-Fi。
- PIN 失败改为 2 分钟窗口、5 次失败、30 秒冷却；避免达到失败阈值后永久拒绝该 IP 的正确 PIN。
- 按 IP 失败状态超过 1024 条时清理过期记录，限制状态 Map 的无限增长。

## LocalSend v2.2 兼容边界

本轮继续使用 LocalSend v2.2 的 `/register`、`prepare-upload`、`upload`、`prepare-download`、`download`、`cancel` 和既有 TLS/mTLS 身份模型。文件上传仍是标准 Content-Length / chunked 原始 body；本轮未修改标准端点为清风私有协议，也没有把 Flutter/Dart/Rust 应用层移植进 ToolboxApp。

**断点续传尚未实现。** LocalSend v2.2 标准 `/upload` 没有任意偏移续传语义；不能把连接重试称为断点续传。本轮只重试尚未发送 payload 的连接建立阶段。下一步应通过独立能力协商与私有 QF 分块端点实现持久化 checkpoint，再由双方都支持该扩展时启用；对 LocalSend 兼容客户端继续走标准 API。

## 验证结果

| 检查 | 结果 |
|---|---:|
| Round92 传输引擎专项 | 23/23 |
| Round91 传输生命周期与 UI | 12/12 |
| Round90 mTLS 与 LocalSend 接线 | 32/32 |
| Round89 TLS / IPv6 | 16/16 |
| Round88 多网卡发现 | 14/14 |
| Round87 文件传输 | 27/27 |
| 安全回归（全项目） | 17/17 |
| 离线质量门禁 | XML 151/151；Kotlin 源文件 390；错误 0；警告 0 |
| Kotlin parser 检查 | 未发现 `expecting` / `unexpected tokens` 等语法诊断；因 Android/Compose 依赖不可用，不能视为类型检查或编译通过 |

### 未完成的设备/构建验收

- `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace` 未进入 Gradle 编译阶段：Wrapper 下载项目原有 Gradle 8.11.1 时，`mirrors.cloud.tencent.com` DNS 解析失败（`UnknownHostException`）。
- 当前环境没有配置 Android SDK/`android.jar`，无法独立完成 Android 编译与 APK 构建。
- 未在两台真实 Android 设备间验证小文件、100 小文件、1 GiB/大文件、取消、失败恢复、mTLS 双向互传、热点切换、IPv6 link-local 和后台行为。
- 本轮传输速度为运行时估算值；没有设备基准测试数据。不能宣称真机吞吐量或稳定性验收通过。

## 主要改动文件

- `app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt`
- `tools/test_round92_transfer_engine.py`（新增）
- `tools/test_round90_mtls_transport.py`（更新结构断言以匹配新的 socket 包装路径）
