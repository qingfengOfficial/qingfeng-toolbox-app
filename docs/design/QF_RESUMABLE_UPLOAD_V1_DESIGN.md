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
- Round101 对同一 mTLS 证书允许凭上一次 prepare 返回的旧 token 进行受控 IP 迁移；token 必须常量时间匹配且文件元数据保持一致，随后在 entry 锁内更新来源 IP。分块、提交及授权状态查询在同一锁内检查，拒绝迁移后迟到的旧地址请求。
- token 不写在 URL 中，避免进入常见 URL 日志。
- 仅允许安全文件名与被规范化的相对路径；禁止路径穿越和访问 `.qf-resume` 保留目录。
- 限制：单文件 8 GiB、单块 4 MiB、全局预留 32 GiB、总活动会话 32、每个证书/IP 4、完成标记最多 128 个、checkpoint TTL 24 小时。

## 存储位置

- 部分 payload：`getExternalFilesDir(DIRECTORY_DOWNLOADS)/QingfengShare/.qf-resume`；若 Android 没有提供 app-scoped 外部目录则回退到 app 内部 files 目录。
- 私有 checkpoint 元数据及 token：`noBackupFilesDir/qf_resume_v1`。
- 完成文件：app-scoped `Download/QingfengShare` 及用户选择的已净化相对目录。它不是公共 Downloads/MediaStore 共享目录；用户可通过系统文件选择器/应用内文件能力访问。

## 验证状态与未完成项

Round93 新增 48 项静态源码断言；Round87–93 总计 172 项相关专项断言，安全门禁另行记录在 `reports/ROUND93_VALIDATION_LOG_20261108.txt`。这些检查验证源码接线与保护条件，不等价于 Android 全量编译或两台真机运行。

仍须完成：Gradle `compileDebugKotlin`、APK 构建；两台 Android 设备间的中断/重连/进程重启、mTLS 证书/IP 错配、真实 Wi-Fi 漫游、磁盘空间不足和多文件压力测试；LocalSend v2.2 双向互通的字节级验证。Round101 的代码和静态测试不等价于真实网络验收。


## Round101 实现补充

- mTLS 证书指纹和文件身份生成稳定 clientTransferId，不再将动态 IP 纳入其派生 key；旧 IP 迁移需要发送端保存的上一轮 token。token 过期不复用。
- 服务端 prepare 验证证书、clientTransferId、文件名/大小/SHA-256/MIME/相对目录和 TTL；IP 变化后只允许带旧 token 迁移。分块和提交在锁内再次校验，阻止旧连接在地址迁移后提交迟到数据。
- 完整源码回归详见 `reports/history/root-legacy/Round101_Σ┐«σñìµèÑσæè.md`。
