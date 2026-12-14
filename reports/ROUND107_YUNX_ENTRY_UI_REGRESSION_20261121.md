# Round107：YunX 网盘解析入口完善与回归报告

- 日期：2026-11-21
- 项目：清风工具箱 v2.3
- 基线：Round106 `清风工具箱_v2.3_YunX完整功能集成_Round106_20261120_src.tar.gz`
- 上游对照：用户提供的 `YunX-master.zip`（源码 1.3.1 / versionCode 15）
- 本轮目标：保持 YunX 原生完整功能与 UI，不重新实现解析内核；完善工具箱入口、链接识别、深链 Tab 跳转和回归检查。

## 1. 本轮改动

### 1.1 统一使用 YunX 原版解析规则

- `PanShareDetector` 不再复制网盘域名、路径和提取码正则。
- 平台识别直接调用 `com.yunx.app.data.network.ShareLinkParser.parse()`，并将上游 `SharePlatform` 映射到工具箱入口展示名。
- 无法由 YunX 网盘解析器识别的内容不会被入口强行归类；完整文本仍可交给 YunX 处理媒体链接、中文口令或其他解析路径。
- 有网盘识别结果时，传递 YunX 认可的原始 URL 与上游识别出的提取码；手动输入的提取码优先。
- 修复手动提取码覆盖失效：旧 URL 带 `pwd`/`password` 时，原 `DeepLinks` 会因为检测到旧码而忽略入口传来的新码。本轮对首条 URL 的口令查询项做定点替换；115 使用 `password`，其他已支持网盘使用 `pwd`，其他查询参数、URL fragment 与链接后文案保留。

### 1.2 快捷入口与原生 Tab 跳转

- 工具箱入口增加「解析、账号、下载、设置」四个快捷入口。
- `MainActivity` 扩展 `EXTRA_OPEN_TAB` 映射，支持 `resolve / account / download / settings`。
- 冷启动和已有 Activity 接收 `onNewIntent` 时均通过相同 Tab 映射处理；已有下载通知的 `download` 值保持兼容。
- 入口页面不再重复实现 YunX 的账号、解析或下载逻辑；点击快捷入口进入 YunX 原生页面。

### 1.3 数据与用户要求边界

- 未修改 YunX `DownloadTaskEntity` 的主 URL、DASH 音轨 URL、动态照片资源 URL 字段。
- 未增加 URL 字段加密，未新增 Room migration，数据库版本仍为 24。
- Round106 已有的账号凭证/下载请求头处理未在本轮改动；本轮没有扩大其加密范围。
- 清风快传和云枢局域网共享仍保持原有独立业务模块与路由，不接管 YunX 下载队列。

## 2. 上游源码对照

本轮直接对比用户上传的 YunX 1.3.1 `app/src/main` 与集成模块 `feature-yunx/src/main`：

| 内容 | YunX 上游 | Round107 集成模块 |
|---|---:|---:|
| 文件总数 | 406 | 392 |
| Kotlin 文件 | 290 | 290 |
| XML 文件 | 83 | 79 |
| 其他资源文件 | 33 | 23 |

290 个 Kotlin 主源码文件全部保留。与上游文件清单相比，集成模块未复制的项目包括 `LaunchGate.kt`（上游包名/反篡改启动探针，不适用于宿主 applicationId）、原版独立 APK 启动器图标资源，以及上游 `network_security_config.xml`。YunX 主工作台 `MainScreen`、解析页、账号页、下载页、设置页和预览页面均保留；上游单独 APK 更新逻辑按内嵌模式禁用。

**仍有一项需要继续处理的宿主差异：** 清风工具箱主 Manifest 为兼容既有本地 API/局域网功能，设置了 `usesCleartextTraffic=true`；上游 YunX 单独 APK 的 `network_security_config.xml` 则默认禁止明文 HTTP，仅为公告域名开放例外。本轮未把该应用级配置直接合并到宿主，避免影响工具箱其他模块，但这意味着 YunX 的独立 APK 网络策略尚未完全复刻。后续应做按 YunX 网络客户端/预览数据源的域名级限制与回归，不能误把整个宿主改成全局禁止明文。

## 3. 验证结果

- Round107 Kotlin JVM smoke：14 种有效分享格式、文本提取码、URL 提取码、无效分享 ID 误识别防护、深链编码、夸克/115 手动提取码覆盖旧 URL 口令、异常百分号编码容错，以及链接后文案保留均通过。
- Round107 静态检查：解析器单一来源、四个 Tab 跳转、媒体输入完整文本回退、没有新增 URL 字段加密或 24→25 数据迁移均通过。
- Round106 YunX 集成静态检查：41/41 PASS；231 个 Android XML 文件解析通过。
- Round87 文件传输回归：27/27 PASS。
- Round91 局域网传输 UI/状态回归：12/12 PASS。
- Round95 LocalSend finalizer：fixture 与幂等检查 PASS。
- Round96 LocalSend readiness：9/9 PASS。
- Round95 云枢局域网共享静态检查：31/31 PASS。

以上为 JVM smoke、静态源码断言和 XML 解析，不等于 Android APK 编译、在线平台调用或真机端到端验收。

## 4. Android 编译状态

实际尝试命令：

```text
./gradlew :app:compileDebugKotlin --no-daemon --stacktrace
```

结果：Gradle Wrapper 需要下载项目既有地址 `https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip`，当前执行环境 DNS 返回 `java.net.UnknownHostException: mirrors.cloud.tencent.com`。Gradle 尚未启动，未进入 Android/Kotlin 编译阶段。本轮未生成 APK，未进行真机安装或实际网盘账号登录、解析和下载续传验收。用户要求不修改 Gradle 镜像源，因此保留原配置。

## 5. Gopeed 和平台可用性说明

- 用户上传的 YunX 源码包只有 Gopeed Java bridge JAR，没有按设备 ABI 的 `libgojni.so` / 完整 native 内核。内置下载器为默认路径；Gopeed 需在 YunX 下载引擎页获取/导入兼容内核后才能启用。
- 各网盘接口受账号登录态、服务端接口变更、验证码、风控与网络状态影响；离线 JVM 检查不能替代在线真实账号验证。

## 6. 交付范围

- 源码：Round106 基线 + Round107 入口/导航修改与测试。
- 不包含 APK（构建环境未能启动 Gradle）。
- 没有声称 Android 编译成功，也没有声称所有在线平台已真机验收。
