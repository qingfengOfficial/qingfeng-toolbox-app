# Round106：YunX 完整功能源码集成报告

- 日期：2026-11-20
- 工具箱版本：清风工具箱 v2.3（applicationId `com.toolbox.allinone`）
- 基线：`清风工具箱_v2.3_双模式局域网传输中心_云枢原生共享_Round104_20261120_src.tar.gz`
- 上游解析项目：用户上传的 `YunX-master.zip`（源码版本 1.3.1 / versionCode 15，AGPL-3.0-or-later）
- 集成模块：`:feature-yunx`（Android Library，namespace `com.yunx.app`）

## 1. 本轮目标与结果

用户明确接受 YunX AGPL-3.0 并要求完整功能接入。本轮不再沿用 Round105 的外部应用深链方案，而是将 YunX 1.3.1 功能源码集成为同一 APK 内的独立 Activity/功能模块。YunX 使用自己的页面、Repository、Room 数据库 `yunx.db` 与 `yunx_settings`；不与清风快传 LocalSend 或云枢局域网目录共享混用业务状态。

## 2. 集成范围

按上传的 YunX 1.3.1 源码实际存在的解析器和页面，纳入：

- 多家网盘的分享链接识别、提取码、账号登录/多账号、分享目录浏览、文件直链解析与临时转存清理。
- 多个媒体来源的链接识别、媒体/图集解析、在线预览、批量操作与下载。
- 下载任务队列、暂停/继续/重试、并发分片、Range 与断点续传、备用源、文件名/目录设置和下载历史。
- 收藏、账号认证备份/恢复、代理配置、诊断日志、下载引擎配置和关于/引导/设置页面。
- 可选 Gopeed 引擎的内核发现、下载、校验、导入流程。用户上传的 YunX 源码归档只有 Java bridge JAR，不含 native `libgojni.so`；因此需要按设备 ABI 经下载引擎页获取兼容 AAR/内核并成功导入后才能启用 Gopeed。内置下载引擎保留为默认可用路径。

媒体来源解析按上游已有能力接入；对服务端明确标记为成人或受限分级、或未返回可确认公开分级字段的图像作品，解析器在生成媒体 URL/下载任务前停止。此过滤不等于对任意外部媒体内容作全面安全审查。

## 3. 宿主适配

- `settings.gradle.kts` 加入 `:feature-yunx`，`app` 通过 Gradle project dependency 引用。
- YunX 原 `MainActivity` 保留在 `com.yunx.app` namespace，但作为内部 Activity 使用；清风工具箱 `PanResolverScreen` 通过显式 Intent 在同一 APK 内打开。原有分享/链接 Activity-alias 保留并按宿主 applicationId 安装。
- `ToolboxApp.onCreate()` 调用 `YunXRuntime.install()`，装配设备标识、WebView 解析环境、网络代理恢复、下载清理、诊断日志、链接别名和可选引擎状态。
- 移除/绕过依赖 `applicationId == com.yunx.app` 的反篡改终止初始化路径；宿主仍使用 `com.toolbox.allinone`，没有更改工具箱 applicationId。
- YunX 上游独立 APK 更新器禁用，防止将 `com.yunx.app` 上游 APK 误当成清风工具箱更新包。上游组件版本在关于页/引导页显示为 1.3.1，随宿主整体发布。Gopeed 预发布开关保留为可选内核 Release 通道配置。
- Round104 双模式传输中心保持不动。旧 `CLOUD_DRIVE = CLOUD_LAN_SHARE` 兼容别名未修改；`PAN_RESOLVER = "pan_resolver"` 为独立路由。

## 4. 凭证安全加固

上游用户快照的部分日常 Cookie/JWT/请求头为明文保存。Round106 加入 Android Keystore AES-256-GCM：

- 账号/媒体平台敏感凭证、GitHub Token、下载请求头、合轨请求头和备用来源采用按用途区分的 AAD，并以 `yunx:v2` 格式保存。
- 成功解密旧明文/v1 记录后迁移为 v2；旧 v1 key 只读。
- Keystore 密钥失效或解密失败时不清空、不覆盖原记录，错误需由 UI 提示重新认证/恢复。
- 注意：下载任务主直链、音轨直链和动图资源直链仍保留上游 Room 字段格式，可能含短时签名参数；它们未全部改为密文。日志需继续使用脱敏器；不要向外发送原始 `yunx.db`。
- Android 应用私有数据迁移边界：原先单独安装的 YunX 与现在的清风工具箱属于不同应用沙箱，账号/设置/旧下载队列不会自动迁移。账号可通过上游加密备份/恢复流程人工迁移；下载队列与缓存不承诺迁移。

## 5. 许可与来源

- 根目录 `LICENSE` 使用 GNU AGPL-3.0；YunX 源码版权头保留，原许可证副本保存于 `licenses/YunX/LICENSE`。
- 原清风工具箱限制性授权文本作为历史文件保留在 `licenses/Toolbox/LIMITED_LICENSE_PRE_ROUND106.txt`。
- `COPYING.md`、`THIRD_PARTY_NOTICES.md`、`README.md` 与源码模块共同提供修改说明和上游来源。
- AGPL 不替代其他第三方依赖/本地二进制各自的许可证。既有音乐参考、QuickJS wrapper、本地 JAR 与其他依赖的再分发许可仍需在发布前独立闭环；不能据此宣称整个仓库第三方授权全部无争议。

## 6. 构建工具链

- Android Gradle Plugin：8.13.2
- Kotlin / Compose compiler plugin / kapt：2.4.21
- KSP：2.3.12
- compileSdk：36；host app minSdk：29；Java target：17
- Gradle Wrapper：9.0.0
- `gradle-wrapper.properties` 仍使用用户原有镜像地址 `https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip`，未改镜像。

工具链版本参照 Kotlin/KSP/AGP 官方兼容矩阵选择：Kotlin 2.4.21 的 KGP 支持范围涵盖 Gradle 9.0 和 AGP 8.13；KSP 2.3.12 支持 Kotlin 2.3.20–2.4.x、AGP 8.13+ 和 Gradle 8.13+。

## 7. 静态与 JVM 验证

- Round106 集成静态断言：41/41 PASS。
- 宿主 app + `feature-yunx` Android XML：231 个文件成功解析，0 错误。
- 网盘链接识别独立 JVM 测试：13 个域名用例、文本提取码、查询参数编码、未知域名和深链编码 PASS。
- Round104 云枢原生共享测试：26/26 PASS。
- Round103 LocalSend 传输中心路由/入口回归：22/22 PASS。
- Round105 网盘解析入口测试已升级为 Round106 内嵌架构断言：16/16 PASS。

以上均为静态检查/独立 JVM smoke，不等同于 Android APK 构建或真实在线平台验收。

## 8. Android 编译结果与未完成验收

实际执行：`./gradlew :app:compileDebugKotlin --stacktrace`

结果：Wrapper 尝试下载 `https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip` 时出现 `java.net.UnknownHostException: mirrors.cloud.tencent.com`，Gradle 尚未启动，未进入 Android/Kotlin 编译阶段。日志：`reports/ROUND106_GRADLE_COMPILE_20261120.log`。

因此本轮没有 APK、没有“编译通过”结论，也没有在 Android 设备上完成安装/登录/平台解析/下载续传/Keystore/Gopeed 真机验收。源代码已集成，但端到端可运行性仍需在具备 Gradle 下载和 Android SDK 的环境完成构建与设备验证。

## 9. 主要文件

- `feature-yunx/`：YunX 完整 Android library 模块、资源、Manifest、桥接 JAR。
- `app/src/main/java/com/toolbox/allinone/filetools/panresolver/`：独立入口、链接识别及内部 Activity 启动。
- `feature-yunx/src/main/kotlin/com/yunx/app/data/security/CredentialCipher.kt`：Keystore AES-GCM。
- `feature-yunx/src/main/kotlin/com/yunx/app/data/db/SecureAccountDaos.kt`：账号凭证加密适配。
- `feature-yunx/src/main/kotlin/com/yunx/app/YunXApp.kt`：`YunXRuntime` 初始化。
- `COPYING.md`、`LICENSE`、`licenses/YunX/LICENSE`、`THIRD_PARTY_NOTICES.md`：许可与归属。
- `reports/ROUND106_STATIC_CHECKS_20261120.txt`、`ROUND106_KOTLIN_SMOKE_20261120.txt`、`ROUND106_REGRESSION_TESTS_20261120.txt`、`ROUND106_GRADLE_COMPILE_20261120.log`：验证记录。
