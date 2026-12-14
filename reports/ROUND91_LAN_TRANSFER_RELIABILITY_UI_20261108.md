# 清风工具箱 v2.2 — Round91 局域网快传可靠性与 UI 优化

日期：2026-11-08  
基线：用户本轮上传的 Round90 源码包  
协议参考：用户此前上传的 `localsend-main.zip`（LocalSend v2.2，Apache License 2.0）

## 1. 本轮结论

本轮围绕文件传输设计、生命周期 Bug、浏览器共享入口与发送 UI 做了定点整改。继续使用清风原有 Kotlin / Android / Jetpack Compose 架构；LocalSend 仅作为协议、传输行为和交互流程参考，不复制 Flutter/Dart/Rust 应用层，也不合并旧 ADB 工具箱。

## 2. 修复的问题

### P1 — 浏览器共享链接错误使用 mTLS 端口

此前 `primaryShareUrl()` 在 TLS 端口可用时生成 `https://<address>:<tlsPort>`。该端口要求客户端证书，普通浏览器没有 LocalSend mTLS 客户端证书，因而浏览器扫码访问会握手失败。

修复：浏览器共享 / 复制地址 / 二维码统一使用 HTTP 兼容监听的 `httpPort`；设备到设备的文件传输继续使用单独公告的 HTTPS/mTLS 端口，不做 TLS 失败后的明文降级。

### P1 — 设备发现列表异步覆盖

发现回调可能在页面重新组合后继续执行，原回调读取了扫描启动时捕获的 `peers` 列表快照，连续收到多台设备公告时可能只留下最后一台。

修复：回调改为通过稳定的 `peersState` 状态持有器读取最新列表并合并；同 fingerprint 仍合并多接口公告。

### P1 — 用户审批阶段缺少 LocalSend cancel 语义

LocalSend 在 `prepare-upload` 尚未完成、发送方尚未获得 sessionId 时，可以用不带 sessionId 的 `/cancel` 取消等待中的请求。原实现只处理已建立上传 session 的取消，等待审批的请求可能继续占用接收连接直到超时。

修复：增加待审批请求到来源 IP + mTLS 证书指纹的索引；处理无 sessionId 的取消时，只取消匹配同一来源身份的待审批请求。对同一来源身份的重复待审批请求返回 409，避免索引被覆盖；用户决策、超时与服务停止时清理索引。

### P2 — 多设备发送进度总量不准确

原 UI 的总文件字节数只计算一份文件，而发送进度可能覆盖多台目标设备，导致已发送字节数与总量不在同一口径。

修复：总量按目标设备数计算，并对 Long 乘法做溢出保护。

## 3. UI 优化

- 发送进度行展示总体百分比、累计发送字节、总字节和估算实时吞吐（B/s、KiB/s、MiB/s）。
- 展示最多 5 条逐文件进度条，文件名与百分比并列，避免只看到一个整体进度而无法判断卡在哪个文件。
- 移除重复的取消传输按钮，保留单一明确的取消入口。
- 设备发现列表使用稳定状态更新，降低快速发现设备时的 UI 丢项。

## 4. LocalSend 对照范围

继续沿用 Round88–90 已有的 LocalSend v2.2 对照：发现公告与 register、标准 PIN 查询参数、prepare-upload / upload / prepare-download / download / cancel、TLS 证书 SHA-256 fingerprint、mTLS 客户端证书和 HTTP/1.1 ALPN。

本轮重点补齐 LocalSend 取消流程在“等待接收方审批”阶段的行为；并修正浏览器共享与 mTLS 设备传输入口混用的问题。

许可证：上游 `localsend-main.zip` 的 LICENSE 是 Apache License 2.0，不是 GPL-3.0。清风保留上游许可证与来源说明；本轮没有复制上游应用源码文件。

## 5. 回归结果

| 检查 | 结果 |
|---|---:|
| Round91 传输生命周期 / UI 专项 | 12/12 |
| Round90 mTLS 传输专项 | 32/32 |
| Round88 多接口发现专项 | 14/14 |
| Round87 文件传输专项 | 27/27 |
| 全项目离线静态质量门禁 | 通过：151/151 XML；390 Kotlin 文件；0 错误、0 警告 |

以上均为源码静态断言与 XML 解析，不等同于 Kotlin/Android 编译、APK 构建或真机互操作。

## 6. 编译与设备验证限制

执行 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace` 未能进入 Gradle 编译阶段：Wrapper 尝试下载项目原有 Gradle 8.11.1 时，`mirrors.cloud.tencent.com` DNS 解析失败（`UnknownHostException`）。本轮没有更改 Gradle 镜像源，也没有改用其他镜像绕过项目设置。

尚未完成两台真实 Android 设备之间的 LocalSend ↔ 清风双向传输、热点/Wi-Fi 切换、IPv6 link-local scope、断线重试、长时间大文件吞吐与后台恢复测试。UI 吞吐数字是基于本次累计发送字节和耗时计算的估算值，不是硬件基准测试结果。

## 7. 主要修改文件

- `app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt`
- `tools/test_round91_lan_transfer_ui.py`（新增）
- `tools/test_round87_file_transfer.py`（更新断言以匹配当前 1 MiB 缓冲与组播 API）
- `tools/test_round88_lan_discovery.py`（更新断言以匹配当前组播 API）
- `tools/test_round90_mtls_transport.py`（更新缓存 TLS Context 的结构断言）

## 8. 下一轮建议

1. 加入可取消的分块读写与真实 socket close 传播，验证取消时发送端、接收端和 session 状态都能及时收敛。
2. 在真机上记录分文件速度、总速度、握手耗时、首包耗时、重试次数和失败阶段 Trace ID。
3. 加入传输完成后的 SHA-256 双端结果展示与文件大小校验报告，并做断点续传设计评估。
4. 继续打磨设备卡片、队列状态、失败重试入口和接收审批弹窗，保持音乐、阅读、视频各自独立 UI 体系不受影响。
