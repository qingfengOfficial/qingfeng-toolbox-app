# 清风断点续传 V1 — Round93 实现说明

状态：**源码已实现，仍待 Android 全量编译与双设备验证。**

## 兼容性边界

LocalSend v2.2 的 `/api/localsend/v2/prepare-upload`、`/api/localsend/v2/upload` 等标准端点未改变。只有在已固定 TLS 证书指纹的 HTTPS/mTLS 对端通过能力协商明确返回 `qfResumableUploadV1=true` 时，清风发送端才启用本扩展。能力缺失、HTTP 对端或能力请求失败时继续原标准传输；不会在扩展上传失败后把同一文件静默降级成另一种协议。

## 端点与消息

- `GET /api/qf/v1/capabilities`：必须完成 mTLS，返回扩展能力、4 MiB 最大块、SHA-256 和 8 GiB 单文件上限。
- `POST /api/qf/v1/resume/prepare`：提交稳定的客户端传输 ID、文件名、大小、SHA-256、MIME 和相对目录；新任务仍遵循接收审批。服务端返回不透明 `resumeId`、专用 token、权威 `committedOffset`、chunk size 和 Trace ID。
- `POST /api/qf/v1/resume/chunk?resumeId=...&offset=...`：原始二进制请求体，必须使用精确 `Content-Length`，每块 1–4 MiB。token 使用 `X-QF-Resume-Token` 请求头，不放入 URL；每次只接受精确的下一偏移。
- `POST /api/qf/v1/resume/commit?resumeId=...`：使用相同 token 请求头，核对最终长度与完整 SHA-256 后发布文件。重复提交可返回已提交回执。
- `POST /api/qf/v1/resume/cancel?resumeId=...`：使用 token 请求头撤销任务，关闭关联活动数据 Socket 并删除部分文件及元数据。

## 可靠性语义

1. 接收端将分块追加到 app-scoped `.part` 文件；数据 `fsync` 成功后才更新偏移并原子替换私有 checkpoint metadata。
2. 如果进程在数据写入和元数据确认之间崩溃，恢复时把 `.part` 截断到最后一个已持久化偏移；客户端重新 prepare，以服务端偏移为唯一事实来源。
3. 如果最终文件移动已发生、完成标记尚未写入，启动恢复会检查目标文件大小和 SHA-256，恢复为已完成状态。
4. 文件名冲突使用无 `REPLACE_EXISTING` 的同文件系统移动和有限重试，不覆盖用户已有文件。重复提交会再次核对已发布文件的 SHA-256。
5. 发送端在每次重连后重新 prepare；ACK 丢失时不猜测上一个块是否成功。客户端持久化稳定 transfer ID（私有 SharedPreferences，24 小时），接收端 checkpoint token 保存在 Android no-backup 内部私有目录。
6. 用户取消或不可恢复错误会尽力发送 cancel；服务停止会关闭活动分块 Socket，但保留已持久化 checkpoint 以支持进程重启后恢复。

## 身份与安全

- 每个会话绑定真实 TLS 握手提供的客户端证书 SHA-256 指纹和当前来源 IP，不能仅凭发现广播中的 fingerprint 建立信任。
- 所有扩展端点都要求 mTLS；每个分块、提交、取消都要求 `X-QF-Resume-Token`、证书指纹和当前绑定 IP 同时匹配。
- Round101 增加受控 IP 漫游：接收端只按“相同客户端证书 + 稳定 clientTransferId”查找旧任务；来源 IP 变化时，prepare 请求必须同时提交该任务上一轮签发的 token。服务端使用常量时间比较 token，验证通过后才在 entry 锁内更新绑定 IP 并持久化。没有旧 token、证书不匹配或文件元数据不同都会拒绝迁移。
- 迁移成功后，旧 IP 立即失去分块/提交/进度访问权；服务端在分块写入和 commit 持有 entry 锁期间再次校验 token、证书和当前 IP，防止“旧连接先通过授权、等待锁、迁移后继续写入”的竞态。
- 发送端把 transferId、续传 token 和 24 小时租约存放在应用私有 SharedPreferences；token 仅通过 HTTPS/mTLS 的 prepare JSON body 或 `X-QF-Resume-Token` header 传递，不写入 URL。
- 仅允许安全文件名与被规范化的相对路径；禁止路径穿越和访问 `.qf-resume` 保留目录。
- 限制：单文件 8 GiB、单块 4 MiB、全局预留 32 GiB、总活动会话 32、每个 mTLS 证书最多 4 个活动会话、完成标记最多 128 个、checkpoint TTL 24 小时。

## 存储位置

- 部分 payload：`getExternalFilesDir(DIRECTORY_DOWNLOADS)/QingfengShare/.qf-resume`；若 Android 没有提供 app-scoped 外部目录则回退到 app 内部 files 目录。
- 私有 checkpoint 元数据及 token：`noBackupFilesDir/qf_resume_v1`。
- 完成文件：app-scoped `Download/QingfengShare` 及用户选择的已净化相对目录。它不是公共 Downloads/MediaStore 共享目录；用户可通过系统文件选择器/应用内文件能力访问。

## 验证状态与未完成项

历史首轮实现报告记录为 Round93 新增 48 项静态源码断言、Round87–93 合计 172 项；该数字是后续全链路复审前的基线结果。复审修订后最终复跑为 Round93 56/56、Round87–93 合计 180/180，当前数字以 `reports/ROUND93_FULL_CHAIN_AUDIT_20261108.md` 和 `reports/ROUND93_VALIDATION_LOG_20261108.txt` 为准。这些静态检查验证源码接线与保护条件，不等价于 Android 全量编译或两台真机运行。

仍须完成：Gradle `compileDebugKotlin`、APK 构建；两台 Android 设备间的中断/重连/进程重启、mTLS 证书/IP 错配、磁盘空间不足和多文件压力测试；LocalSend v2.2 双向互通的字节级验证。Round101 已实现 token + 同一 mTLS 证书保护的 IP 迁移，但仍须在两台真机上验证 Wi-Fi 漫游、DHCP 地址变化和旧连接并发请求时序；静态回归不能代替真实网络验收。


## Round93 全链路复审补充（2026-11-08）

1. prepare 等待人工接收审批最长 30 秒，发送端该请求的 socket read timeout 使用 40 秒，其他 JSON 请求默认超时不变。
2. 活动 chunk Socket 注册与 cancel 共用 `activeResumeSocketLock`；注册前在锁内再次验证会话身份，取消时在同一锁内先关闭活动 socket，再删除未完成 checkpoint，避免 late registration。
3. `cancel()` 对已完成 entry 返回 false；HTTP cancel 对“已提交、无法再取消”返回 409，完成文件和幂等回执标记均保留。
4. chunk body 提前 EOF 或服务端读取超时会回滚当前 chunk 到此前 checkpoint，并返回 408；发送端将 408 作为可重试状态，重新 prepare 后从权威 offset 继续。
5. clientTransferId 本地租约在每次恢复时刷新，避免活跃的长时间任务被本地过期策略提前替换 ID。
6. 这些修复仍需真机验证，尤其是实际 Socket 关闭时序、系统进程回收、Wi-Fi 切换以及双向 LocalSend 兼容。

7. host stop/start、活动分块 Socket 注册、请求结束清理和 cancel 统一由生命周期锁保护；停止期间拒绝新分块请求并关闭已登记连接。


## Round101 受控 IP 漫游与授权竞态修复（2026-11-13）

1. 发送端续传身份改为基于已固定的 mTLS 证书指纹与文件身份，不再把动态 IP 纳入 clientTransferId 派生键；应用私有偏好中保存上一轮 token。
2. prepare 在同一证书和稳定 clientTransferId 下查询旧会话；IP 改变时必须提供上一轮 token，常量时间比较成功后才更新持久化 peerIp。文件名、大小、SHA-256、MIME 和相对路径仍必须完全一致。
3. 发现旧分块请求可能在锁外通过授权后等待 entry 锁；Round101 在 appendChunk/commit 的锁内再次核验，并将 isAuthorized/progress 与迁移写入串行化，迁移后旧 IP 不能提交迟到的写请求。
4. LocalSend v2.2 标准端点与 HTTP 兼容入口没有改动；只有原有可信 HTTPS/mTLS 能力协商流程会使用 QF 断点续传扩展。
5. 以上为代码级与静态回归结果。尚未完成 Wi-Fi 漫游、多 AP、旧连接竞态、设备进程被杀后的真机双向验证。
