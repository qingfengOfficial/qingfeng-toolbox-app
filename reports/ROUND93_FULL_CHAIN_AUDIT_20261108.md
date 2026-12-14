# Round93 全链路复审与缺陷修复报告

日期：2026-11-08  
基线：`清风工具箱_v2.2_Round93_断点续传V1_与LocalSend兼容完善_20261108.src.tar.gz`  
修订范围：局域网传输模块；不触碰音乐/阅读/视频独立 UI 与主题架构；不修改 Gradle 镜像源。

## 1. 链路核对结论

源码中已形成以下闭环调用路径：

1. 发送端先建立已固定远端证书指纹的 HTTPS/mTLS 连接，读取 `/api/qf/v1/capabilities`。
2. 只有对端明确声明 `qfResumableUploadV1=true` 时，发送端才调用清风扩展 `/api/qf/v1/resume/prepare`。
3. 接收端核对真实 mTLS 客户端证书指纹和 socket 来源 IP；首次接收按设置要求进入用户审批。
4. 发送端按不超过 4 MiB 分块上传；接收端只接受精确的下一偏移，写入后 `fd.sync()`，再持久化 checkpoint 元数据并返回 ACK。
5. ACK 丢失或连接异常后，发送端用稳定 clientTransferId 重新 prepare，以服务端偏移为准继续，不猜测最后一块是否成功。
6. 发送端核验本地完整内容摘要；接收端 commit 再检查准确文件大小和 SHA-256，随后无覆盖发布并返回幂等回执。
7. 不支持扩展的对端走既有 LocalSend 标准 prepare-upload/upload/cancel 路径；没有把 Range/offset 混入标准端点。

**结论：从源码结构看，发送端、接收端、协议协商、存储状态机及标准回退路径已经接通；这不是实际网络链路验收结论。**

## 2. 本轮发现并修复的缺陷

### QF93-A01：首次人工审批超时不一致（已修复）

接收端等待审批最多 30 秒，但发送端通用 JSON HTTP helper 的读取超时为 12 秒。慢审批会造成客户端提前断开，第二次请求可能撞上仍待处理的审批记录并收到 409。现在仅对 QF resume prepare 设置 40 秒读取超时，其他 API 默认值不变。

### QF93-A02：活动分块 Socket 注册与取消存在竞态（已修复）

原逻辑先从活动 Socket 注册表移除，再删除 checkpoint；并发请求可能在移除后、删除前注册新 Socket。现在新增 `activeResumeSocketLock`，分块 Socket 注册时在锁内重新验证授权；取消时持有同一锁关闭已注册 Socket 并完成 checkpoint 删除，避免晚到连接漏网。

### QF93-A03：提交完成后取消可能删除完成标记（已修复）

如果接收端刚完成文件发布而发送端恰好取消，旧逻辑会删除 checkpoint 元数据但保留已发布文件，造成任务记录和文件状态不一致。现在存储层对 `completed` entry 拒绝取消；服务端返回 409，并保留文件与幂等完成记录。

### QF93-A04：分块中途断开可能被误判为致命 400（已修复）

接收端遇到请求体 EOF/读取超时会先回滚本块到最后持久化偏移。原先通用异常映射可能返回 400，发送端会将其视为致命错误并删除 checkpoint。现在定义 `IncompleteChunkBodyException`，对请求体提前结束及 `SocketTimeoutException` 返回可重试 408，发送端重新 prepare 后以服务端偏移恢复。

### QF93-A05：发送端稳定 transfer ID 租约未刷新（已修复）

原先仅在创建 ID 时写入本地时间戳。长任务若持续有活动，但距离最初创建已超过 24 小时，发送端可能生成新 ID，无法复用仍有效的服务端 checkpoint。现在每次恢复/重试时刷新本地时间戳。


### QF93-A06：服务停止与晚到分块 Socket 注册竞争（已修复）

停止服务时，已有活动连接会关闭，但请求可能已经被 accept、尚未完成 HTTP 头解析，因此还未进入续传 Socket 注册表。现在增加服务停止标记，并让 host start/stop、分块注册、请求结束清理和 cancel 共用生命周期锁；停止期间拒绝新分块请求，关闭已登记 Socket，避免 map 清空后又出现晚到注册。

## 3. 本次修改文件

- `app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/QfResumableTransferStore.kt`
- `tools/test_round93_resumable_upload.py`
- `README.md`
- `SECURITY.md`
- `QF_断点续传V1_协议设计_20261108.md`
- `reports/ROUND93_UPDATE_NOTICE_20261108.md`

## 4. 回归和行为测试

| 专项 | 结果 |
|---|---:|
| Round87 文件传输 | 27/27 |
| Round88 发现 | 14/14 |
| Round89 TLS/IPv6 | 16/16 |
| Round90 mTLS | 32/32 |
| Round91 传输 UI | 12/12 |
| Round92 传输引擎 | 23/23 |
| Round93 断点续传静态断言 | 56/56 |
| **Round87–93 合计** | **180/180** |
| 全项目安全静态回归 | 17/17 |
| XML 解析 | 151/151 |
| Kotlin 静态扫描 | 391 个文件 |
| 资源引用扫描 | 157 项，无未解析引用 |
| 离线质量门禁 | 0 错误 / 0 警告 |

另外，当前修订版 `QfResumableTransferStore.kt` 使用本地 `kotlinc` 和 Android `Context` / `Environment` / `JSONObject` 接口桩编译成功，并运行 18 项隔离存储行为测试：

- 新会话、checkpoint 持久化和进程重建读取；
- IP、mTLS 证书、token 和偏移错误拒绝；
- 正常分块、最终 SHA-256 提交和重复提交；
- 提交后取消拒绝并保留完成标记；
- 分块请求体提前结束时回滚到已确认偏移，再次上传可成功；
- 零字节文件提交；
- 未完成任务的授权取消与 checkpoint 清理。

接口桩只用于存储类 JVM 行为验证，不替代 Android 文件系统、TLS Socket、HTTP 服务和设备运行时测试。

## 5. Android 构建尝试

执行：

```text
./gradlew :app:compileDebugKotlin --no-daemon --stacktrace
```

结果：Wrapper 尝试下载项目指定的 Gradle 8.11.1 时，`mirrors.cloud.tencent.com` DNS 解析失败，抛出 `java.net.UnknownHostException`。构建未进入 Gradle 配置和 Kotlin 工程编译阶段；环境未设置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`，没有发现本地 Android SDK `android.jar`。未构建 APK，未修改 wrapper 或仓库镜像配置。

## 6. 尚未验证 / 已知限制

- 两台 Android 设备端到端发现、TLS 握手、分块互传和实际文件落盘。
- Wi-Fi 断网、网络切换、IPv4/IPv6 scope 改变后恢复行为。
- 系统回收进程后恢复、低磁盘空间、温度/省电状态及多设备并发压力。
- 与官方 LocalSend Android/桌面客户端双向互通；标准路径静态保持不变不等于已验证所有版本兼容。
- checkpoint 绑定来源 IP，IP 改变时旧会话拒绝恢复，这是当前的安全取舍。
- 完成文件位于 app-scoped `Download/QingfengShare`，尚未迁移到公共 Downloads/MediaStore；需后续提供 SAF/MediaStore 导出体验。
- Round95 的传输中心完整 UI 重设计未完成。

## 7. 最终结论

修订后源码的断点续传调用链、存储状态机和关键异常边界已接通；本次最终复跑通过 180 项 Round87–93 相关静态回归、17 项安全静态回归、离线质量门禁及此前记录的 18 项存储层隔离行为测试。**当前不能称为“Android 真机链路完全打通”或“所有设备可保证正常使用”**，必须等完整 Gradle 编译、APK 安装和双设备网络验收后才能做正式稳定性承诺。
