# v2.3 源码包结构与交付说明

- 当前源码候选：**Round133（2026-12-03）**
- 应用版本：`versionName=2.3` / `versionCode=5`（Round 递增不改变 APK 版本）
- 工程根目录：解压后直接包含 `settings.gradle.kts`、`build.gradle.kts` 和 `gradlew`

## 目录结构

| 目录 | 内容与边界 |
|---|---|
| `app/` | 主 Android 应用、Compose 页面、服务、Room schema、Manifest、资源和本地依赖 |
| `feature-yunx/` | YunX Android Library；账号、解析、下载、预览和独立数据域 |
| `module-chart/` | 图表 Android Library |
| `integrations/localsend/` | LocalSend 上游协议/源码及许可证参考资料；当前不作为 Flutter/AAR 运行依赖 |
| `third_party/`、`licenses/` | 第三方源码、二进制来源说明和许可证材料 |
| `docs/` | 架构、AI 开发总文档、交接文档、设计、审计、兼容与发布文档 |
| `reports/` | 当前 Round 报告、静态验证和按主题归档的历史轮次记录 |
| `tools/` | 可重复运行的源码契约测试、回归脚本和离线质量门禁 |
| `tools/legacy/` | 仅供历史追溯的旧测试脚本快照，不是当前测试入口 |
| `gradle/` | Gradle Wrapper 配置与所需 Wrapper 文件 |

根目录包含 `README.md`、`CHANGELOG_v2.3.md`、`ARCHITECTURE.md`、`SECURITY.md`、`PRIVACY.md`、`LICENSE`、`THIRD_PARTY_NOTICES.md` 和 `PACKAGE_FILE_INDEX.sha256`。

## AI 接手必读

1. `README.md`：当前源码候选、近期变化和主要验证声明。
2. `docs/AI_DEVELOPMENT_MASTER_GUIDE.md`：全项目范围、配置基线、模块职责、数据/安全边界、未完成项和工作方法。
3. `docs/AI_HANDOFF_ROUND134.md`：本轮改动、逐项验证、明确未做项和下一步设备验收清单。
4. `BUILD.md`：JDK/SDK/Gradle 环境、构建、JVM 单测、Lint、Release 签名和常见错误。
5. `ARCHITECTURE.md`：当前架构事实及历史架构演进；优先采用文档顶部的当前状态校正。
6. `SECURITY.md`、`PRIVACY.md`、`THIRD_PARTY_NOTICES.md`：安全、隐私和许可证边界。

## 打开工程

1. 解压后以包含 `settings.gradle.kts` 的根目录导入 Android Studio。
2. 使用项目原有 Gradle Wrapper 和仓库配置；Round134 没有修改 Wrapper、镜像源、AGP、Kotlin 或依赖版本（仅移除机器特定的 AAPT2 覆盖）。
3. 按 `local.properties.example` 配置本机 Android SDK 路径。真实 `local.properties` 不应进入源码包。
4. Release 签名从本地文件或环境变量注入；不得提交 keystore、密码、Token 或真实账号凭证。
5. Android Gradle 编译、APK 打包、安装和真机验收由项目用户执行；AI 不得把静态测试结果表述为构建/设备通过。

## 源码包整理规则

- 保留工程源码、Gradle Wrapper、本地构建依赖、第三方上游资料/许可证、可重复测试工具和必要历史报告。
- 历史 Round 文档按主题放在 `reports/history/`；不再散落根目录。历史源文件原则上归档，不因“旧”而直接删除。
- `tools/legacy/round93_snapshot/` 是历史脚本快照；当前维护应优先使用 `tools/` 根部的现行脚本。
- 排除 `.gradle/`、`.idea/`、所有模块的 `build/`、`.git/`、`local.properties`、签名文件、Python 缓存、临时编译参数和运行日志。
- 根目录 `PACKAGE_FILE_INDEX.sha256` 覆盖包内除该索引本身外的每个文件；生成源码包后必须逐项校验。
- 外层交付使用 `.tar.gz`，并附独立 `.sha256` 校验文件；不要在包内写入它自己的归档哈希。

## 本地源码归档保留

本地交付目录最多保留最近 5 个 `清风工具箱_v2.3_Round*_src.tar.gz` 归档。新增源码包后按 Round 编号清理最旧本地归档；此规则只管理可访问的本地交付目录，不代表能够删除聊天附件或项目资料库历史文件。

## Round134 验收声明

Round134 已完成 AAPT2 路径可移植性修正、19 个 JVM 单元测试与 JUnit 依赖、GitHub Actions 工作流、`BUILD.md`、`.gitignore` 和 YunX schema 导出开关。首次真实编译进一步修复了 Kotlin 2.4 DSL、Manifest maxSdkVersion 合并冲突、Room 2.6.1 KSP 的 `unexpected jvm signature V`（升级 Room 2.8.5、App 转 KSP），以及 11 个从未编译过的源码错误。`:app:assembleDebug` 通过，产出 约 220 MB debug APK；`:app:testDebugUnitTest` 通过 19/19。源码静态门禁与索引校验结果见 `reports/ROUND134_VALIDATION_20261203.txt`。本轮已执行 `lintDebug`，结果 80 errors/950 warnings，未清零、未安装 APK、未做模拟器/真机/双设备/真实账号验证。源码包状态是 v2.3 Round134 可编译候选源码，等待设备功能验收。
