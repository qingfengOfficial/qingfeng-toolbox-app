# Round134 可构建基线与 JVM 测试起步（2026-12-03）

## 1. 基线与范围

- 源码基线：Round133（视频渐进式直链下载 + 全项目 AI 交接）。
- 应用版本：v2.3 / versionCode 5（本轮不提升）。
- 本轮范围：构建可移植性、JVM 单元测试、CI、构建文档、YunX schema 导出；以及首次真实编译暴露出的编译级修复。
- 不在本轮范围：新增或改变用户可见功能、Compose 页面、传输协议、Room Entity/DAO/迁移、YunX 下载 URL、旧下载任务、应用内公告。

## 2. 初始基建改动

| 文件 | 改动 | 原因 |
|---|---|---|
| `gradle.properties` | 移除 `android.aapt2FromMavenOverride=/opt/android-sdk/build-tools/35.0.0/aapt2` | 该路径只适用于某台 Linux 机器；Windows/macOS 或其他 SDK 布局会直接构建失败。AAPT2 应由 AGP 自动解析 |
| `app/build.gradle.kts` | 增加 `testImplementation("junit:junit:4.13.2")` | 建立本地 JVM 单元测试 |
| `app/src/test/java/com/toolbox/allinone/update/UpdaterVersionTest.kt` | 新增 3 个测试方法 | 版本比较是纯逻辑，之前完全没有行为测试 |
| `app/src/test/java/com/toolbox/allinone/reader/ReaderSourceResponseDecoderTest.kt` | 新增 10 个测试方法 | 书源响应解码涉及 BOM/GBK/gzip/deflate/上限，属于高风险纯逻辑 |
| `app/src/test/java/com/toolbox/allinone/media/MusicLogSanitizerTest.kt` | 新增 6 个测试方法 | 日志脱敏直接关系到 Token/Cookie 泄露，应有可执行断言 |
| `feature-yunx/src/main/kotlin/com/yunx/app/data/db/AppDatabase.kt` | `exportSchema = false` → `true` | 为 v24 迁移提供 schema 对比依据 |
| `feature-yunx/schemas/.gitkeep` | 新增目录占位 | 确保 schema 输出目录存在 |
| `.github/workflows/android-ci.yml` | 新增 CI 工作流 | 把“能否编译”变成可自动检查的门禁 |
| `BUILD.md` | 新增 | 固化 JDK/SDK/Gradle、构建、单测、Lint、签名和常见错误 |
| `.gitignore` | 新增 | 排除 `local.properties`、签名材料、`build/`、`.gradle/`、Python 缓存 |
| `README.md`、`CHANGELOG_v2.3.md`、`docs/*` | 增加 Round134 记录 | 保持项目文档与实际源码一致 |

## 3. 首次真实编译暴露的阻断项与修复

首次 `:app:assembleDebug` 依次暴露以下问题，全部已修复后构建通过：

| 文件/层 | 问题 | 修复 |
|---|---|---|
| `app/build.gradle.kts` | Kotlin 2.4 将 `kotlinOptions { jvmTarget = "17" }` 视为错误 | 改为 `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` |
| `app/src/main/AndroidManifest.xml` | App 的 `WRITE_EXTERNAL_STORAGE@maxSdkVersion=32` 与 `feature-yunx` 的 `29` 合并冲突 | 加 `xmlns:tools` 和 `tools:replace="android:maxSdkVersion"` |
| `feature-yunx` / Room | Room 2.6.1 的 KSP 处理器在 Kotlin 2.4 下处理 `suspend` + `Unit` 的 `@Query` 抛 `unexpected jvm signature V` | Room 升级 2.8.5；App 的 Room 注解处理由 KAPT 迁移到 KSP |
| `feature-yunx/.../DownloadLinkDialog.kt` | 文件中间重复 `package` 声明；私有 `formatSize` 与同包 `internal formatSize` 冲突 | 删除重复 package；私有函数改名 `formatLinkSize` |
| `app/.../reader/ReaderScreen.kt` | 局部函数 `turnReaderPage` 在声明前被 `handleReaderTap` 调用；`takeLast` 用在 `Set` | 将 `handleReaderTap` 移到 `turnReaderPage` 之后；`.entries.toList().takeLast(64)` |
| `app/.../filetools/LanShareService.kt` | 缺少 `setReceiveProgressHandler` 公开 setter（内部已有 `onReceiveProgress`） | 补 setter |
| `app/.../reader/ReaderBookSourceRepository.kt` | `ExploreEntry` 被当作 `JSONObject`；缺少 `MAX_SOURCE_REDIRECTS` / `MAX_REQUEST_BODY_BYTES` | 改用 `item.title` / `item.url`；补常量 5 次重定向、1 MiB 正文上限 |
| `app/.../reader/ReaderHubScreen.kt` | 缺少 `org.json.JSONObject` 导入 | 补导入 |
| `app/.../reader/ReaderLegadoBookSourceAdapter.kt` | 缺少 `io.legado.app.utils.fromJsonObject` 扩展导入 | 补导入 |
| `app/.../reader/ReaderLocalBookLoader.kt` | 缺少 `java.util.Locale`；`Map` 传给 `List<Pair>` 参数 | 补导入；参数类型改为 `Map<String,String>` |
| `app/.../reader/ReaderPaginatedSurface.kt` | `TextView.textIsSelectable` 属性不存在 | 改为 `setTextIsSelectable(true)` |
| `app/.../ui/screens/WeatherScreenV3.kt` | `Intent.apply { data = ... }` 被外层 `WeatherData.data` 遮蔽 | 改为 `this.data = ...` |
| `io/legado/.../AnalyzeByJSoup.kt` | 向非空 `Elements` 写 `null` 再 `removeAll(listOf(null))` | 改为按索引降序 `removeAt` |
| `app/.../filetools/LocalSendHostEntryScreen.kt` | 自动镜像 `ArrowBack` 扩展未导入 | 补 `automirrored.filled.ArrowBack` 导入 |
| `app/.../filetools/panresolver/PanResolverViewModel.kt` | 表达式体函数直接赋值，Kotlin 不允许 | 改为块体 |

这些修复以恢复原意图、让工程可编译为目标，没有新增或改变用户可见功能。Room 2.6.1 → 2.8.5 是唯一依赖版本变更，原因是 2.6.1 的 KSP 处理器无法处理 Kotlin 2.4 元数据/`Unit` 返回。

## 4. 新增测试覆盖什么

### 4.1 `UpdaterVersionTest`（3）

- `2.10 > 2.9`（按数值段而不是字符串比较）；
- `2.3.1 > 2.3`、`2.3 == 2.3.0`；
- `v2.4 > 2.3`（`v`/`V` 前缀）；
- 正式版高于同核心版本的预发布版：`2.3 > 2.3-beta.1`、`2.3-beta.2 > 2.3-beta.1`；
- 非法版本回退到文本比较。

### 4.2 `ReaderSourceResponseDecoderTest`（10）

- UTF-8 BOM 优先；
- `Content-Type` 的 charset 优先于 HTML meta；
- HTML meta charset 在无 HTTP 头时生效；
- 显式 preferred charset；
- gzip、zlib deflate、raw deflate；
- 压缩输入超过上限、解压后超过上限均抛出 `IllegalArgumentException`；
- 不支持的 `br` 编码被拒绝。

### 4.3 `MusicLogSanitizerTest`（6）

- URL 只保留 scheme/host/路径段数量和 query 参数名，丢弃参数值；
- `Authorization: Bearer ...` 整体脱敏；
- `token=...` 键值脱敏；
- `Cookie:` 整行脱敏；
- 换行/制表符不能伪造日志行；
- 独立 `Bearer` token 脱敏。

## 5. 实测结果

构建环境：隔离 Linux，JDK 17.0.21.1（Temurin）、Gradle 9.0.0、Android SDK Platform 36、Build-Tools 36.0.0（AGP 另自动安装 35.0.0）。

| 检查 | 结果 | 说明 |
|---|---|---|
| `:app:assembleDebug` | **通过** | 约 5 分 48 秒；83 个任务 |
| debug APK | **已产出** | 约 220 MB；`com.toolbox.allinone`；versionCode 5 / versionName 2.3 |
| `:app:testDebugUnitTest` | **通过** | 19 tests / 0 failures / 0 errors / 0 skipped |
| `feature-yunx` schema | **已生成** | `feature-yunx/schemas/com.yunx.app.data.db.AppDatabase/24.json` |
| `app` schema | 已存在/已生成 | `app/schemas/com.toolbox.allinone.data.db.AppDatabase/8.json` |
| `qf_quality_gate.py` | 通过 | XML 151/151、Kotlin 464、Compose 目的地 80、重复路由 0、资源引用 159/0、错误/警告 0 |
| `:app:lintDebug` | **未通过** | 80 errors/950 warnings；主要是 Compose locale、Media3 opt-in、MissingPermission/NewApi |
| 安装/真机/双设备/真实账号 | 未执行 | 需用户验收 |
| GitHub Actions | 未实际运行 | 工作流已写入，待推送后验证 |

**结论：工程已从“只能做静态文本检查”进入“可编译、可跑 JVM 单测”的状态。** 这不等于功能验收通过：Compose UI、Room 迁移、SAF、DownloadManager、LocalSend 双机、云枢 mTLS、真实书源/网盘账号仍需仪器测试或真机验证。

## 6. 风险与限制

1. **APK 体积 约 220 MB**：`ffmpeg-kit-full` + `isMinifyEnabled=false` + 无 ABI splits 的实际结果，正式包必须做 ABI/资源裁剪或按需分发。
2. **Room 2.8.5 升级**：编译与纯 JVM 测试通过，但主库 v8、YunX v24 的真实迁移尚未在设备上跑过；发布前必须做升级安装测试。
3. **KAPT → KSP**：主应用生成代码路径改变，行为理论上一致，但需要真机覆盖数据库、书源、下载等路径。
4. **编译修复涉及 11 个源码文件**：均为恢复原意图的编译修复，但仍应通过冒烟与重点回归确认没有行为偏差。
5. **CI 未实际运行**：`build-tools;36.0.0`、`setup-gradle` 安装 Gradle 9.0.0 在 GitHub Runner 上的可用性未验证。
6. **未覆盖**：Compose UI、Room 迁移、SAF、DownloadManager、LocalSend 双机、云枢 mTLS、真实书源/网盘账号仍需仪器测试或真机验证。

## 7. 下一步

1. 安装 debug APK，冷启动 + 10 条主路由冒烟。
2. 执行 `:app:lintDebug`，先清 Error。
3. 真机重点回归阅读、音乐、视频下载、文件/快传、网盘、天气/小组件。
4. 进入 Round135：补更多纯 JVM 测试（URL 策略、下载请求头、文件名、续传状态机、Room 迁移），并拆 `VideoCenterScreen` / `ReaderScreen` 等巨石文件。

## 8. 最终打包状态

已按最终工作树重建 1,822 项 `PACKAGE_FILE_INDEX.sha256` 并全部校验通过，Round134 源码包已重新生成。包内排除 `local.properties`、`build/`、`.gradle/`、`.idea/`、`.git/`、`.tmp/` 与签名材料，包含 `feature-yunx` 的 `24.json`、19 个 JVM 测试和全部编译修复。
