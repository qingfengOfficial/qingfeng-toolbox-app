# 清风工具箱 Round134 开发交接文档（交给下一位 AI）

- 交接日期：2026-12-03
- 当前源码版本：v2.3 / versionCode 5（未提升）
- 当前轮次：Round134 可构建基线与 JVM 测试起步
- 上一轮基线：Round133 视频渐进式直链下载与全项目 AI 交接
- 构建状态：隔离 Linux 环境已完成首次真实编译与 JVM 测试；真机/双设备/真实账号验收仍未执行。
- 分工：AI 负责源码、静态检查、隔离环境编译验证、JVM 测试、文档和源包；用户负责目标机安装、真机功能验收和最终发布签名。

## 1. 先读这些文件

1. `BUILD.md`（构建入口与首次构建记录）
2. `docs/AI_HANDOFF_ROUND134.md`（本文）
3. `docs/AI_DEVELOPMENT_MASTER_GUIDE.md`（全项目架构与长期约束）
4. `README.md`、`CHANGELOG_v2.3.md`
5. `reports/ROUND134_BUILD_BASELINE_20261203.md`
6. `reports/ROUND134_VALIDATION_20261203.txt`
7. `reports/ROUND133_VIDEO_OFFLINE_DOWNLOAD_20261203.md`（上一轮功能）
8. `ARCHITECTURE.md`、`SECURITY.md`、`THIRD_PARTY_NOTICES.md`

## 2. Round134 做了什么

### 2.1 构建可移植性

- 删除 `gradle.properties` 中的 `android.aapt2FromMavenOverride=/opt/android-sdk/build-tools/35.0.0/aapt2`。
- 原因：硬编码路径只适用于某台 Linux 机器，Windows/macOS 或其他 SDK 布局会直接失败。AAPT2 由 AGP 自动解析。
- 如果某台机器确实需要覆盖，写在 `~/.gradle/gradle.properties`，不要写进工程。

### 2.2 JVM 单元测试起步

新增 3 个测试类、19 个测试方法，已全部执行通过：

- `app/src/test/java/com/toolbox/allinone/update/UpdaterVersionTest.kt`（3）；
- `app/src/test/java/com/toolbox/allinone/reader/ReaderSourceResponseDecoderTest.kt`（10）；
- `app/src/test/java/com/toolbox/allinone/media/MusicLogSanitizerTest.kt`（6）。

实测结果：19 tests / 0 failures / 0 errors / 0 skipped。测试不依赖模拟器或真机。

### 2.3 CI

新增 `.github/workflows/android-ci.yml`：

- JDK 17；
- Android SDK 36；
- `gradle/actions/setup-gradle` 安装 Gradle 9.0.0（不依赖腾讯镜像 Wrapper）；
- `:app:assembleDebug` + `:app:testDebugUnitTest`；
- 上传 debug APK 与测试报告。

该工作流尚未在 GitHub Runner 上实际运行；本地隔离构建已按同样命令通过。

### 2.4 YunX schema

`feature-yunx` 的 `AppDatabase` 改为 `exportSchema = true`，输出目录 `feature-yunx/schemas/`。首次构建已生成 `feature-yunx/schemas/com.yunx.app.data.db.AppDatabase/24.json`。没有修改任何 Entity、DAO、迁移或下载任务数据。

### 2.5 首次真实编译修复（本轮核心增量）

首次 `:app:assembleDebug` 不是“配置一改就过”，而是暴露了多层问题：

| 层级 | 问题 | 修复 |
|---|---|---|
| Gradle DSL | Kotlin 2.4 将 `kotlinOptions { jvmTarget = "17" }` 视为错误 | 改为 `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` |
| Manifest | App 的 `WRITE_EXTERNAL_STORAGE@maxSdkVersion=32` 与 `feature-yunx` 的 `29` 合并冲突 | App 清单加 `xmlns:tools` 与 `tools:replace="android:maxSdkVersion"` |
| Room/KSP | Room 2.6.1 的 KSP 处理器在 Kotlin 2.4 下处理 `suspend` + `Unit` 的 `@Query` 抛 `unexpected jvm signature V` | Room 升级 2.8.5；App 的 Room 注解处理由 KAPT 迁移到 KSP |
| 源码 | `DownloadLinkDialog.kt` 重复 `package` 声明；局部 `formatSize` 与同包 `internal` 函数冲突 | 删除重复 package，私有函数改名 `formatLinkSize` |
| 源码 | `ReaderScreen.kt` 局部函数 `turnReaderPage` 在声明前被调用；`takeLast` 用在 `Set` | 调整局部函数顺序；`.entries.toList().takeLast(64)` |
| 源码 | `LanShareService` 缺少 `setReceiveProgressHandler` 公开 setter | 补 setter，复用已有 `onReceiveProgress` 回调 |
| 源码 | `ReaderBookSourceRepository` 把 `ExploreEntry` 当 `JSONObject`；缺少重定向/正文上限常量 | 改用 `item.title` / `item.url`；补 `MAX_SOURCE_REDIRECTS=5`、`MAX_REQUEST_BODY_BYTES=1MB` |
| 源码 | 缺失 `Locale`、`JSONObject`、`fromJsonObject` 导入 | 补齐导入 |
| 源码 | `ReaderLocalBookLoader` 将 `Map` 传给 `List<Pair>` 参数 | 参数类型改为 `Map<String,String>` |
| 源码 | `ReaderPaginatedSurface` 使用不存在的 `TextView.textIsSelectable` 属性 | 改为 `setTextIsSelectable(true)` |
| 源码 | `WeatherScreenV3` 的 `Intent.apply { data = ... }` 被外层 `WeatherData.data` 遮蔽 | 改为 `this.data = ...` |
| 源码 | `AnalyzeByJSoup` 向非空 `Elements` 写 `null` 再 `removeAll(listOf(null))` | 改为按索引降序 `removeAt` |

这些修复以“恢复原意图、让工程可编译”为目标，没有新增或改变用户可见功能。

### 2.6 文档与仓库卫生

- 新增 `BUILD.md`、`.gitignore`；
- `README.md`、`CHANGELOG_v2.3.md`、`docs/release/*` 增加 Round134 记录；
- 未修改应用内公告（本轮无用户可见功能变化）。

## 3. 实测结果

| 检查 | 结果 |
|---|---|
| `:app:assembleDebug` | 通过，约 5 分 48 秒 |
| debug APK | 213 MB，`com.toolbox.allinone`，versionCode 5 / versionName 2.3 |
| `:app:testDebugUnitTest` | 通过，19/19，0 失败 |
| `feature-yunx` schema | `24.json` 已生成 |
| `qf_quality_gate.py` | 通过：XML 151/151、Kotlin 464、目的地 80、重复 0、资源 159/0、错误/警告 0 |
| `:app:lintDebug` | 已执行，未通过 | 80 errors / 950 warnings，未清零 |
| 安装/真机/双设备/真实账号 | 未执行 |
| GitHub Actions | 未实际运行 |

构建组合：JDK 17.0.21.1、Gradle 9.0.0、Android SDK Platform 36、Build-Tools 36.0.0（AGP 另自动安装 35.0.0）。

## 4. 本轮没有做什么

- 没有新增或改变用户可见功能、Compose 页面、传输协议、YunX 下载 URL 或旧下载任务。
- 没有修改任何 Room Entity、DAO 或迁移；只升级 Room 运行时/编译器并切换注解处理器。
- 没有拆巨石文件（`VideoCenterScreen.kt`、`ReaderScreen.kt` 等留在 Round135）。
- 没有处理 QuickJS `.so` 的发布合规 blocker。
- 没有修改 Gradle 镜像、Gradle Wrapper、AGP、Kotlin、Compose 版本。
- 没有提升版本号，没有改应用内公告。
- 已执行 `:app:lintDebug`，80 errors/950 warnings，未清零；安装 APK、真机/双设备/真实账号验收未执行。

## 5. 下一步

1. 在目标机安装 `app/build/outputs/apk/debug/app-debug.apk`，先做冷启动与 10 条主路由冒烟。
2. 执行 `:app:lintDebug`，先清 Error；不要为了历史 warning 大面积改代码。
3. 真机重点回归：
   - 阅读：本地 TXT/EPUB、书源搜索/详情/目录/正文、跨章选择；
   - 音乐：QuickJS 取链、通知栏/锁屏；
   - 视频：播放、直链下载、HLS/DASH；
   - 文件/快传：SAF、LocalSend 双机、云枢 mTLS 断点续传；
   - 网盘：真实账号解析、转存、下载；
   - 天气/小组件：定位、刷新、RemoteViews。
4. 进入 Round135：补更多纯 JVM 测试并拆巨石文件。

## 6. Round135 建议范围

1. 补更多纯 JVM 测试：
   - `isHttpUrl` / 私网判断；
   - 视频下载请求头解析与文件名清洗（可先把 `VideoDownload.kt` 的纯逻辑抽到 `VideoDownloadPolicy`）；
   - `CloudLan` 续传状态机与 `QF Resume`；
   - YunX 分享链接解析（每平台 fixture）；
   - Room 迁移（主库 1→8、YunX 9→24）。
2. 拆 6 个巨石文件：
   - `VideoCenterScreen.kt`（3,953 行）；
   - `ReaderScreen.kt`（2,513 行）；
   - `MediaPlayerScreen.kt`（2,946 行）；
   - `feature-yunx/DownloadManager.kt`（2,754 行）；
   - `LanShareService.kt`（2,728 行）；
   - `ReaderBookSourceRepository.kt`（2,236 行）。
3. 目标：单测 ≥100、上述文件 <800 行、`lint` 0 error、行为不变。

## 7. 硬约束（继续遵守）

- 清风工具箱是独立工程，不与旧 ADB 工具箱合并。
- 不删除音乐、阅读、视频、Reader、YunX、文件、天气、小组件等既有模块来缩短工程。
- 不接入 Boom；不引入 LocalSend AAR、Flutter 或 Rust/Flutter App 运行时。
- 不改 YunX 原始 `downloadUrl` 字段，不加密该直链字段，不迁移旧下载记录。
- 音乐继续 QuickJS，阅读继续 Rhino，两个 JS 引擎不可合并。
- Reader 只按用户要求保持核心：书源搜索、详情、目录、章节正文及必要诊断。
- 不改 Gradle 镜像/Wrapper、AGP、Kotlin、Compose 版本；依赖升级必须单独说明原因并重新编译验证。
- AI 可在隔离环境做编译/JVM 测试验证，但不得把隔离构建写成真机验收；真机与发布签名由用户执行。
- 不提高版本号，除非用户明确要求发布。
- 不把静态检查、JVM 单测写成“Android 编译通过/真机通过”。
- 源码包排除 `local.properties`、签名材料、`.gradle/`、`.idea/`、`build/`、`.git/`、缓存和临时日志。
- 本地源码归档最多保留最新 5 份。
