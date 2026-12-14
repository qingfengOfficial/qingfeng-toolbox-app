# Round103 — 局域网传输中心统一与 LocalSend 应用内互传

日期：2026-11-20  
基线：清风工具箱 v2.3 天气定位授权 Round4 源码包  
涉及范围：清风快传入口、旧云枢局域网共享入口、LocalSend 上游 Android/Flutter 集成边界。

## 1. 本轮目标

按用户要求将旧「云枢局域网共享」和「清风快传」收敛为一个本地应用传输体验：

- 发送方与接收方均通过应用内 UI 完成操作，不要求浏览器打开网页。
- 使用 LocalSend 上游负责设备发现、文件/目录选择、接收审批、队列、传输状态和协议实现；不再让新页面启动旧 Kotlin 网络传输引擎。
- 兼容旧 `cloud_lan_share` 路由，避免历史快捷入口失效。

## 2. 已修改内容

### 2.1 统一原生入口

- 新增/重构 `LocalTransferCenterScreen`，使用 Compose 原生卡片式布局，合并发送、接收、目录选择说明与模块状态。
- `file_share` 和 `cloud_lan_share` 两个路由均映射到该页面；旧 `cloud_lan_share` 只保留兼容入口。
- `FileToolsScreen` 与 `ToolsScreen` 不再把两套局域网功能作为两个独立工具展示，只保留「局域网传输中心」入口。
- 传输中心进入时停止旧 `CloudLanShareService`，清除 `qf_cloud_lan_share` 全部运行状态/token/URL/目录记录，并释放旧共享目录的持久化 SAF 读取授权，避免旧 URL 与目录授权继续保留。

### 2.2 LocalSend 上游调用

- 通过反射查找宿主桥接 Activity `com.toolbox.allinone.integrations.localsend.LocalSendFlutterActivity`，不在宿主 Kotlin 编译期硬依赖尚未生成的 Flutter embedding。
- 从 Android 系统文件选择器选中的一个或多个 URI，通过 `ACTION_SEND` / `ACTION_SEND_MULTIPLE`、`EXTRA_STREAM`、`ClipData` 与 `FLAG_GRANT_READ_URI_PERMISSION` 交给 LocalSend。宿主通过 MethodChannel 在冷启动和热启动时指定发送/接收 Tab。
- 文件夹选择留在 LocalSend 上游原生 SAF 文件夹选择流程内，不在 ToolboxApp 另写目录遍历/Socket/HTTP 传输协议。
- LocalSend Activity 缺失时显示明确集成阻塞说明，不再静默回退旧 `FileShareScreen` / `LanShareService`。

### 2.3 不提供网页分享入口

- LocalSend SendTab 中隐藏 `SendMode.link` 的菜单项。
- SendTab ViewModel 对旧设置中遗留的 `SendMode.link` 不再导航到 `WebSharePage`。
- ReceiveTab 的网页上传入口移除。
- LocalSend 上游网页分享实现文件为保持上游来源结构暂时保留，但从当前嵌入 UI 没有可见入口。

## 3. 架构边界

| 功能 | 当前归属 | 处理方式 |
|---|---|---|
| 设备发现与设备列表 | LocalSend 上游 | 复用上游 Flutter/Rust 实现 |
| 发送文件/文件夹 | LocalSend 上游 | 上游文件选择器/SAF + 传输队列 |
| 接收与审批 | LocalSend 上游 | 上游 ReceiveTab / server controller |
| 多文件发送 Intent | ToolboxApp 原生桥接 | 只传递 URI 与授权，不实现网络传输 |
| 旧云枢网页目录共享 | 旧实现 | 主导航退出；进入新中心时停止服务并撤销保存的分享地址/token |
| 旧 Kotlin 快传引擎 | 历史源文件 | 不再作为新中心 fallback；等 LocalSend AAR 和双设备互操作通过后再清理文件 |

## 4. 真实限制与未完成项

- 当前环境没有 `flutter`、`dart`、`rustc`、`cargo` 可执行文件；无法执行 `prepare_flutter_module.sh`、`flutter pub get`、`flutter build aar`。
- 因 AAR 未生成，宿主 `LocalSendFlutterActivity` 类尚不存在；本轮 Compose 页面会如实显示「LocalSend 上游模块待构建」，点击入口会显示构建说明。
- 未完成 Gradle 宿主编译、APK 构建、Android 真机运行、双设备 LocalSend ↔ LocalSend 互通、屏幕关闭接收和网络切换验证。
- 因此本轮完成的是入口统一、UI/Intent 接入代码与网页入口下线，不应宣称 LocalSend 已在当前 APK 中可运行。
- 旧 Kotlin `LanShareService`、`LanShareTlsIdentity`、`QfResumableTransferStore` 及历史 CloudLan 源文件暂留作审计/回滚，不再由新统一传输入口调用。待 LocalSend 真正完成构建和真机互操作后再删除，避免在 AAR 尚不可用时丢失回退材料。

## 5. 下一步构建和验收

1. 安装固定工具链 Flutter 3.41.9、Dart 3.11.x、Rust 1.97.1 及 Android SDK。
2. 执行 `integrations/localsend/prepare_flutter_module.sh`；进入 `integrations/localsend/upstream/app` 执行 `flutter pub get`、`flutter build aar`。
3. 执行 `integrations/localsend/finalize_host_integration.sh`，检查 LocalSend Activity、Service、权限、主题和 Maven 坐标。
4. 宿主执行 `:app:compileDebugKotlin` 与 `assembleDebug`。
5. 两台 Android 真机进行双向发送/接收、文件夹、多文件、APK、视频、大文件、审批拒绝、取消、断线恢复、屏幕关闭、Wi-Fi/热点/IPv6 环境验收。
6. 验收通过后删除已不再使用的旧 Kotlin 快传引擎和旧 CloudLan HTTP 浏览器服务代码。

## 6. 许可证

LocalSend 上游快照为 `1.18.2+64`，随包保留 Apache-2.0 `LICENSE`。对上游 UI 的本地修改限于移除嵌入版网页分享入口；上游版权声明与许可证文件保持不变。

## 7. 本轮验证结果

- `tools/test_round103_unified_localsend_transfer_center.py`：21/21。
- `tools/round95_cloud_lan_static_test.py`：30/30（已将旧的“分离入口”断言更新为统一中心断言）。
- `tools/test_round96_transfer_readiness.py`：9/9。
- LocalSend finalizer 幂等性测试：通过。
- 既有 Round88 发现兼容测试：14/14；Round90 mTLS 静态回归：32/32；Round91 旧链路专项：12/12；Round92 传输引擎专项：23/23。
- 天气 Round4 定向回归：13/13，确认本次传输修改没有覆盖上一轮天气授权修复。
- 离线质量门禁：151/151 XML、399 个 Kotlin 源码文件扫描、79 个导航声明无重复 route、158 个资源引用无缺失，0 errors / 0 warnings。
- 新 Compose 文件使用本机 kotlinc 做了无 Android/Compose classpath 的解析扫描，未出现 `expecting` / `unexpected tokens` 语法诊断；因缺少 Android/Compose 依赖，不能视为 Kotlin 类型编译通过。
- `prepare_flutter_module.sh` 明确因 Flutter 3.41.9 未安装而停止；Flutter、Dart、Rust、Cargo 均不存在。
- `./gradlew :app:compileDebugKotlin --no-daemon` 在下载 Gradle 8.11.1 时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 失败，Kotlin 编译任务没有启动。未更改 Gradle 镜像源。

上述静态测试不代表 APK 构建、LocalSend Activity 运行或双设备互传已通过。
