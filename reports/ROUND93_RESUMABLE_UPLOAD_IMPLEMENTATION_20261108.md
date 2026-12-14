# 清风工具箱 v2.2 — Round93 断点续传 V1 实施报告

> **历史基线说明：** 本文记录 Round93 首轮实现时的 48/48、172/172 测试结果。随后全链路复审发现并修复多项超时、取消竞态、服务停止、提交状态和断块恢复边界。本文中的首轮统计不代表最终修订结果；最终结果请以 `ROUND93_FULL_CHAIN_AUDIT_20261108.md`、`ROUND93_VALIDATION_LOG_20261108.txt` 和 `ROUND93_UPDATE_NOTICE_20261108.md` 为准（Round93 56/56，Round87–93 合计 180/180）。

日期：2026-11-08  
基线：用户提供的 Round92 完整源码包  
范围：局域网文件传输引擎，不合并旧 ADB 工具箱，不改音乐/阅读/视频独立架构。

## 本轮实现

1. 新增 `QfResumableTransferStore`：私有 checkpoint 元数据、分块 payload、持久化偏移、恢复协调、过期清理和会话配额。
2. 新增 mTLS-only 能力协商端点 `/api/qf/v1/capabilities` 和独立 prepare/chunk/commit/cancel 端点。
3. 仅在 HTTPS 且已验证信任指纹的 mTLS 对端明确声明能力时使用 QF 扩展；LocalSend v2.2 原生 prepare-upload/upload 端点保持原语义。
4. 单块最大 4 MiB，单文件最大 8 GiB，全局预留 32 GiB，总活动会话 32、每个 IP+证书身份 4，完成标记最多 128 个，TTL 24 小时。
5. 服务端仅接受精确下一偏移；分块数据 `fd.sync()` 后才更新 metadata 偏移；进程重启时截断未被 checkpoint 确认的尾部。
6. 发送端保存稳定 transfer ID；重连/ACK 丢失时重新 prepare，并以接收端权威偏移为准继续，不猜测块是否已提交。
7. commit 校验长度与完整 SHA-256；已提交回执再次核验文件哈希；同名文件使用不带 `REPLACE_EXISTING` 的同文件系统移动和有限冲突重试，避免覆盖原文件。
8. token 只通过 `X-QF-Resume-Token` 请求头发送，不放 URL；每阶段绑定真实 mTLS 客户端证书指纹、来源 IP 与 token。
9. 用户取消、不可恢复错误和服务停止会关闭相关活动 chunk Socket；显式取消/不可恢复错误删除 checkpoint，服务正常停止则保留已确认 checkpoint 供进程恢复。
10. UI 增加说明：可信 mTLS 清风设备可协商分块续传；LocalSend 兼容设备维持标准传输。接收进度仍使用已有实时字节/速度显示。

## 文件与数据存放

- 部分 payload：`getExternalFilesDir(DIRECTORY_DOWNLOADS)/QingfengShare/.qf-resume`；不可用时回退到 app 内部 files 目录。
- checkpoint 元数据和续传 token：`noBackupFilesDir/qf_resume_v1`，不进入 Android 自动备份。
- 完成文件：app-scoped `Download/QingfengShare`，不是公共 Downloads/MediaStore 共享目录。

## 回归结果

| 检查 | 结果 |
|---|---:|
| Round87 文件传输 | 27/27 |
| Round88 多网卡发现 | 14/14 |
| Round89 TLS/IPv6 | 16/16 |
| Round90 mTLS | 32/32 |
| Round91 传输 UI | 12/12 |
| Round92 传输引擎 | 23/23 |
| Round93 断点续传静态断言 | 48/48 |
| Round87–93 总计 | 172/172 |
| 全项目安全静态回归 | 17/17 |
| XML 资源解析 | 151/151 |
| Kotlin 文件扫描 | 391 个 |
| 重复导航目的地 / 未解析资源 | 0 / 0 |
| 离线质量门禁错误 / 警告 | 0 / 0 |

`QfResumableTransferStore.kt` 使用隔离 Kotlin 编译器和 Android Context / Environment / JSON 接口桩单独编译成功。另运行 18 项存储层行为测试，覆盖 checkpoint 重启恢复、未确认尾部截断、错误 IP/证书/token 拒绝、逐块偏移、完整哈希、重复提交、损坏的同长度最终文件、零字节文件、文件名冲突、不覆盖既有文件、相同内容文件冲突、提交移动与完成标记之间的崩溃恢复，以及取消清理。该测试使用接口桩，不等同 Android SDK / 系统文件提供器真实运行。

## 阻断与明确未完成

- 执行 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace` 时，Gradle Wrapper 需要下载项目指定的 Gradle 8.11.1；当前环境 DNS 解析 `mirrors.cloud.tencent.com` 失败（`UnknownHostException`），没有进入工程编译阶段。`ANDROID_HOME` / `ANDROID_SDK_ROOT` 也未设置，未发现本机 `android.jar`。
- 未构建 APK，未安装到 Android 设备，未完成两台真机互传。
- 尚未实测真实 Wi-Fi 断网/切换、进程被系统回收、磁盘空间不足、温度/低电量下大文件、网络接口变化及 IPv6 scope 变化。
- 续传严格绑定来源 IP；设备网络地址变化后旧 checkpoint 不会跨 IP 自动迁移，需重新开始，以免放宽会话身份验证。
- UI 本轮只增加兼容提示并复用现有传输进度/历史组件，不是 Round95 所规划的整套传输中心视觉重设计；当前没有独立的后台常驻续传任务队列或手动暂停按钮。
- 未做公开 LocalSend 客户端双向实测。源码端保留原生标准端点，静态回归通过不等于跨版本真机互通证明。

## 文件/协议兼容与许可

本轮只实现独立 QF 扩展协议，没有将 LocalSend 应用源码复制进工程。LocalSend v2.2 原生上传端点和 HTTP 兼容路径没有增加 offset/range 语义。上游 LocalSend 源码包许可证仍按已有审计记录为 Apache-2.0；本轮不引入新的第三方依赖。
