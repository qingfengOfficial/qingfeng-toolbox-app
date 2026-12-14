# Round126：YunX 工作台接入清风原生 Compose 页面

- 日期：2026-12-01
- 项目：清风工具箱 v2.3
- 基线：Round125 完整源码包
- 本轮范围：仅调整网盘解析工作台入口与宿主品牌呈现；保留 YunX 原解析、账号、下载、预览和设置业务实现。

## 1. 本轮问题

Round125 中的 `PanResolverScreen` 是一个清风入口介绍页，但用户进入解析、账号、下载或设置时，仍通过显式 Intent 启动 `com.yunx.app.MainActivity`。这会形成第二个 Activity 和一套 YunX 独立应用式页面外壳，也会重复出现 YunX 首次启动引导。该结构虽然复用了 YunX 业务底层，但没有真正把工作台收进清风工具箱的 Compose 页面和全局主题。

## 2. 实际修改

### 2.1 清风导航直接承载 YunX 工作台

重写 `app/src/main/java/com/toolbox/allinone/filetools/panresolver/PanResolverScreen.kt`：

- `pan_resolver` 路由直接调用 `com.yunx.app.ui.MainScreen()`。
- 通过 `embeddedInToolbox = true` 标明宿主嵌入模式。
- 返回动作使用清风 `NavController.popBackStack()`；不再构造 Intent，不再从中间入口打开第二个 Activity。
- 页面直接继承清风主 Activity 上层 `ToolboxTheme`，所以使用用户当前清风全局深浅色、主题色与原生/iOS/Liquid Glass 页面主题环境。
- 原 YunX 解析、账号、下载和设置四个工作区继续复用原模块代码，没有复制或另写解析/下载内核。

### 2.2 YunX MainScreen 支持宿主嵌入

修改 `feature-yunx/src/main/kotlin/com/yunx/app/ui/MainScreen.kt`：

- 增加可选参数 `embeddedInToolbox` 与 `onExitEmbedded`；默认值保持原行为，原独立 Activity 兼容路径不被破坏。
- 内嵌时显示清风品牌标题“清风网盘解析”，副标题展示当前工作区和“YunX 解析引擎”。
- 内嵌时显示返回清风工具箱的导航按钮。
- 内嵌时不再触发 YunX 独立应用的首次介绍/引导流程；YunX 独立 Activity 模式仍保留原首次引导行为。
- 解析/账号/下载/设置四个 Tab、内部 ViewModel、Room/设置仓库、登录流程和下载任务继续由 YunX 原实现维护。

### 2.3 外部兼容保持

- 保留 `com.yunx.app.MainActivity` 与上游 Activity-alias，供系统分享、可配置的外部网盘链接、磁力链接及下载通知等兼容路径使用。
- 保留 YunX 自己的 `yunx.db` 与 `yunx_settings` 数据域。
- 清风快传 LocalSend 与云枢目录共享没有合并或改动。

## 3. 数据安全与用户约束

以下文件/结构没有更改：

- `DownloadTaskEntity` 中的 `url`、`mergeAudioUrl`、`motionUrl` 等原始 URL 字段。
- 原有下载任务与下载记录；没有 Room migration。
- YunX Room 数据库仍为 version 24。
- 本轮没有对下载直链字段新增加密，也没有批量迁移旧下载记录。
- 音乐 QuickJS、阅读 Rhino、视频模块、LocalSend 和云枢传输业务代码不在本轮改动范围。
- 未修改 Gradle 镜像源。

## 4. 验证

| 检查 | 结果 |
|---|---:|
| Round126 原生 Compose 接入契约 | 15/15 |
| Round105/126 网盘入口和路由兼容回归 | 17/17 |
| Round106 YunX 集成与安全/Manifest 检查 | 42/42 |
| Round107 分享格式/提取码/深链 JVM smoke | 14 类有效与异常输入覆盖，PASS |
| YunX + app Android XML 文件解析 | 231/231 |
| 全工程静态质量门禁 | XML 151/151；Kotlin 463 文件；Composable 80；重复路由 0；资源引用错误 0；错误 0；警告 0 |

Round107 JVM smoke 运行结果覆盖 14 类规范分享格式、手动提取码、URL 提取码、误识别防护、异常百分号编码容错、链接后文案保留和深链编码。Round126 本轮不修改该解析规则，仅确认历史识别逻辑仍通过。

## 5. Android 编译与设备验收边界

实际尝试：

```text
./gradlew :app:compileDebugKotlin --offline --no-daemon
```

Wrapper 仍需要从项目现有配置下载 Gradle 9.0.0 分发包：

```text
https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip
```

执行环境在下载阶段返回 `java.net.UnknownHostException: mirrors.cloud.tencent.com`，Gradle 尚未启动，未进入 Android/Kotlin 编译阶段。根据用户要求没有更改镜像源；未生成 APK，也没有真机页面、平台账号登录或在线解析验收。

## 6. 结论

Round126 已完成 YunX 入口从“清风介绍/启动页 → 第二个 YunX Activity”到“清风 Compose 导航直接承载 YunX MainScreen”的源码改造。它使用清风当前全局主题、清风品牌标题与宿主导航返回，并跳过重复的 YunX 首次介绍引导。解析、账号、下载核心继续沿用上游 YunX，数据模型与历史下载 URL 保持不变。

本轮属于源码集成完成与静态回归通过，不等于 Android 编译、APK、真机 UI 或在线网盘服务已验收。Gopeed 原生 `.so` 仍未随原上游源码包提供，Gopeed 可选内核导入限制仍保持 Round106/107 所述状态。
