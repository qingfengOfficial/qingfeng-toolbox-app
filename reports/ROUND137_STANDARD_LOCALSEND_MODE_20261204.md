# Round137：严格 LocalSend 兼容接收模式（可切换）

日期：2026-12-04　基线：Round136（versionCode 7 / versionName 2.3.2）　本轮产出：versionCode 8 / versionName 2.3.3

## 结论

| 项目 | 结果 |
| --- | --- |
| 接收模式 | 新增“严格 LocalSend 兼容模式”开关：开启后由移植的 `LocalSendServer` 独占 53317 端口 |
| 回退保护 | 绑定失败或 `/info` 自检失败自动回退增强模式，并在界面提示，不会出现“开关开了却收不到文件” |
| 默认行为 | 默认仍为增强模式（TLS + 断点续传），未改变现有设备互传路径 |
| 测试 | 40/40 通过（app 19、reader-core 6、localsend-core 15） |
| APK | 223,181,346 字节，`com.toolbox.allinone` 8 / 2.3.3 |

## 一、两种接收模式

**增强模式（默认）**：`LanShareService` 自带服务端，HTTP 53317 + HTTPS 独立端口，支持 mTLS 指纹核对、QF 断点续传、反向下载、SHA-256 校验。

**严格兼容模式（新增，手动开启）**：只启动 `:localsend-core` 的 `LocalSendServer`（HTTP 53317），关闭 TLS 与断点续传，用于和官方 LocalSend 客户端（Windows / Android / iOS）按标准 v2.2 互通。

切换入口：文件快传 → 接收 → “严格 LocalSend 兼容模式”开关。切换会重启接收服务，期间开关禁用，状态栏给出结果。

## 二、实现要点

- `LanShareService.startHost` 读 `standard_receive` 偏好；为真时走 `startStandardHost`，绑定 0.0.0.0:53317。
- 起服务后立刻用 loopback 请求 `/api/localsend/v2/info`：非 200 即停服并抛错，`startHost` 捕获后把偏好改回 false，继续启动增强服务。
- 接收落盘复用系统下载目录：Android 10+ 写 `MediaStore.Downloads` 的 `Download/QingfengShare`，低版本写应用外部下载目录；`IS_PENDING=1 → 0` 保证半截文件不被相册/文件管理器看到。
- 拒绝语义修正：用户拒绝返回 403（此前 204 会被发送端当成“无需传输”）；204 只用于请求里没有文件。
- 中断/校验失败通过 `onFileAborted` 删除未完成的 MediaStore 行或临时文件（Round136 模块新增回调）。
- 审批沿用现有弹窗与 30 秒超时；纯 HTTP 无法证明身份，因此不收“收藏设备自动放行”，只保留自动接收开关。
- 会话内落盘句柄用 `sessionId:fileId` 作键，避免两个发送端用相同 fileId 互相覆盖。

## 三、改动文件

- `localsend-core/.../server/LocalSendServer.kt`：绑定失败复位状态、拒绝回 403
- `localsend-core/.../server/IncomingTransferManager.kt`：新增 `onFileAborted` 回调
- `localsend-core/src/test/.../LocalSendServerTest.kt`：新增“拒绝返回 403”“中断触发清理”两用例（共 10）
- `app/.../filetools/LanShareService.kt`：标准模式启动/停止、落盘、审批、注册回调、loopback 自检
- `app/.../filetools/FileShareScreen.kt`：模式开关与重启逻辑
- 版本提升到 8 / 2.3.3

## 四、风险与未做

- 未与官方 LocalSend 客户端做双设备实测（无第二台设备）；协议层行为已由 10 个真实 socket 用例覆盖，但官方 App 的具体提示文案/超时未验证。
- 严格模式不支持 TLS 与断点续传，大文件弱网重传会整文件重来；界面已明示。
- 两种模式互斥，不能同时监听 53317；切换会断开正在进行的传输。
