# Round123：清风快传切换为 LocalSend 核心协议原生实现

日期：2026-11-30
基线：清风工具箱 v2.3 Round122
范围：仅清风快传 / LocalSend 核心互传入口与集成策略；云枢目录共享保持独立。

## 1. 用户明确的约束

- 不接入 Flutter AAR。
- 不把 LocalSend 完整应用嵌入清风工具箱；只保留其核心设备发现和文件互传协议能力。
- 不加入 Boom。
- UI 使用清风工具箱自己的 Jetpack Compose 界面。
- 云枢目录共享保持独立，不与 LocalSend 传输协议混用。

## 2. 核查发现

Round122 中已经存在原生实现：`LanShareService.kt` 实现 LocalSend v2.2 的多播发现、注册、`prepare-upload`、`upload`、`prepare-download`、`download`、`cancel` 等路径，并具备文件哈希校验、会话审批、传输进度和取消处理；`FileShareScreen.kt` 已有 Compose 发送、接收、记录界面。

真正的问题在于 `LocalTransferCenterScreen`：它反射查找一个并不存在的 `LocalSendFlutterActivity`，并把可用性绑到 AAR；统一入口没有调用已有的原生实现，导致设备互传界面处于待构建状态。

## 3. 本轮实际修改

1. 重写 `LocalTransferCenterScreen`：设备互传模式直接嵌入 `FileShareScreen`；云枢模式仍嵌入 `CloudLanShareScreen`。切换模式时由 Compose 正常挂载/卸载各自页面，原有 `DisposableEffect` 负责停止 LocalSend 服务。
2. 为 `FileShareScreen` 增加 `embedded` 与 `modifier` 参数，在统一中心中隐藏重复 TopAppBar，保留独立页面用法。
3. 删除“LocalSend 上游迁移中 / Flutter AAR 尚未构建”的错误状态卡，替换为准确的原生协议与验收边界说明。
4. 清风快传页面移除非核心网页分享/二维码生成流程、聊天 tab 与消息发送状态、远程 APK 应用列表/导出 UI；服务端同时删除 `/` 浏览器分享页、`/api/qf/v1/message` 与 `/api/qf/v1/apps*` 路由，以及对应客户端方法、处理器和 APK 文件扫描逻辑。保留发送、接收审批、取消、进度、设备信任管理和历史记录。
5. 删除 `prepare_flutter_module.sh`、`finalize_host_integration.sh`、Flutter Host Activity / MethodChannel 模板、Manifest/Theme 模板及固定 Flutter/Rust 构建工具链记录。
6. 重写 `integrations/localsend/README.md`：明确上游源码快照只作协议参考，不参与 Gradle/APK 构建；明确不接入 Flutter、AAR 和 Boom。进一步裁剪上游快照，仅保留 `packages/core`、Apache-2.0 LICENSE、README 与 CHANGELOG；移除完整 Flutter 应用、Dart/Rust isolate/FFI 桥接、CLI、服务端程序及发布素材，避免把整套上游 App 塞进清风源码包。
7. 更新 `AppVersion.kt` 最新公告、README、CHANGELOG，并改写 Round95/96/103/104 过时测试契约。Round95–104 历史报告中的 AAR 说明保留为当时历史状态，不再作为当前执行路径。

## 4. 当前实现范围

| 能力 | 当前代码依据 | 状态 |
|---|---|---|
| LocalSend v2.2 发现与注册 | `LanShareService` | 已有原生实现，待设备互通验收 |
| 单文件/多文件发送 | `sendFiles` + `prepare-upload/upload` | 已有原生实现，待设备验收 |
| 文件夹内容发送 | SAF tree 扫描 + `SendFileSpec.relativePath` | 已有原生实现，待设备验收 |
| 接收请求审批/拒绝 | IncomingRequest UI + server session | 已有原生实现，待设备验收 |
| 进度、取消、历史 | Compose UI + service callbacks | 已有原生实现，待设备验收 |
| SHA-256 完整性 | 发送预检与接收校验 | 已有实现 |
| Flutter AAR | 无 | 不需要，路线已取消 |
| Boom | 无 | 明确不接入 |

## 5. 测试和验证

本轮新增测试：`tools/test_round123_localsend_native_core.py`。同步修订：`test_round95_localsend_finalizer.py`、`test_round96_transfer_readiness.py`、`test_round103_unified_localsend_transfer_center.py`、`test_round104_native_cloud_share.py`、`round95_cloud_lan_static_test.py`。

静态测试关注：主路由调用原生 Compose 页面、保留 v2.2 协议端点、Flutter 脚本/桥接删除、上游只保留协议 core 参考、无 Boom 依赖、云枢模式仍存在、原有 Apache-2.0 参考许可保留。专项回归结果：Round123 原生接入 21 项、Round96 8 项、Round103 14 项、Round104 26 项、云枢静态 28 项、Round92 传输引擎 23 项均通过；质量门禁 XML 151/151、Kotlin 460 文件扫描、错误 0、警告 0。

限制：本轮再次执行 `./gradlew :app:compileDebugKotlin --no-daemon`，Gradle Wrapper 在下载 `gradle-9.0.0-all.zip` 时因 `UnknownHostException: mirrors.cloud.tencent.com` 中止，尚未进入 Kotlin 编译阶段；未修改镜像源。当前也没有两台真实设备进行 LocalSend 官方客户端互通测试。本报告不声称 APK 编译、真机运行或跨版本 LocalSend 官方应用互通已经通过。

## 6. 后续验收

- 两台 Android 设备分别运行清风工具箱，检查发现与注册。
- 清风 ↔ 清风双向单文件、多文件和文件夹传输。
- 如目标包括官方 LocalSend：分别对 LocalSend 1.18.x Android 与清风工具箱做发送、接收、审批、取消互通矩阵。
- 对 HTTPS 证书指纹核验、HTTP 兼容降级阻断和清风 mTLS 扩展做分别验证。
- 验证 Wi-Fi/热点切换、IPv4/IPv6、前后台切换和大文件 SHA-256。

**结论：当前路线已改为 Kotlin 原生核心互传；不构建 AAR、不引入 Boom，也不把上游完整 Flutter App 放进源码包。LocalSend 双设备与官方客户端互通仍待真机验收。**
