# R128：源码适配 Markdown 富文本子模块（mochi-markdown）

日期：2026-12-27
任务卡：`.tasks/r128-mochi-markdown-source/`

## 一、背景与结论

- 用户追问「只有 7 个可以用吗」后确认「继续进行适配」。实查 Maven Central：核心库与 6 个子模块最新发布均为 `0.7.0`；`mochi-markdown` 与 `mochi-lint` 未单独发布（`maven-central` 元数据 404；`mochi-lint` 已打进核心 AAR 的 `lint.jar`）。
- 本轮把未发布的 `mochi-markdown` 以**上游源码原样引入**的方式补齐，并在「设计组件图册」新增可交互 Markdown 富文本演示。至此官方仓库可用于 Android Compose 的组件子模块全部接入（7 个官方 Maven 模块 + 1 个源码模块）。

## 二、改动内容

### 1. 源码引入（10 个文件，逐字节与上游一致）

- 上游：`/home/user/refs/mochi-compose`（commit `7f70c868`，Apache-2.0），`mochi-markdown/src/commonMain/kotlin/ui/feice/mochi/markdown/`。
- 目标：`src/app/src/main/java/ui/feice/mochi/markdown/`，保持原包名 `ui.feice.mochi.markdown` 与 Apache-2.0 SPDX 文件头。
- 文件：`MochiMarkdown.kt`、`MochiMarkdownDefaults.kt`、`MochiMarkdownDocument.kt`、`MarkdownBlockReader.kt`、`MarkdownEscapes.kt`、`MarkdownGeometry.kt`、`MarkdownInlineReader.kt`、`MarkdownRowLayout.kt`、`MarkdownTable.kt`、`MarkdownText.kt`。
- 合计 1,691 行 / 70,924 字节；`cmp` 逐文件比对 10/10 与上游相同，未改写上游逻辑。
- 兼容性预检：`mochi-markdown` 只依赖 `MochiCheckbox`、`mochiScrollFadeMask`、`mochiFocusRing`、`MochiRoundedRectangle`、`MochiTheme` 等核心 API，均存在于官方 `mochi-compose-android:0.7.0` 源码包。

### 2. 解析器依赖

- `src/app/build.gradle.kts` 新增 `implementation("org.jetbrains:markdown:0.7.18")`（Apache-2.0，版本与上游 `gradle/libs.versions.toml` 一致）。
- 未写入 `io.github.feice11:mochi-markdown` 的 Maven 依赖（未发布），审计脚本继续断言禁止。
- 新增 `src/licenses/jetbrains-markdown-Apache-2.0.txt`（从 `JetBrains/markdown` 仓库 LICENSE 下载，11,325 字节）。

### 3. 图册页演示

- `src/app/src/main/java/com/toolbox/allinone/ui/screens/MochiGalleryScreen.kt`
  - 新增 `GalleryMarkdown(toast)` 区块，放在外观卡片之后、组件目录之前。
  - 调用真实 `MochiMarkdown(text = GalleryMarkdownSample, onLinkClick = ...)`，演示：一级/二级标题、加粗/斜体/删除线/行内代码、无序与有序列表、任务清单、引用块、Kotlin 代码块、表格与链接。
  - 链接点击被拦截为 `toast.show("已拦截链接", url)` 并返回 `true`，不拉起浏览器。
  - 页面概览更新为「接入模块：7 官方 + 1 源码」；介绍与目录脚注同步说明 Markdown 子模块为源码引入。

### 4. 审计、声明与变更记录

- `src/tools/audit_mochi_integration.py` 升级为 R127/R128 审计：仍断言 7 个官方依赖；新增断言 10 个 Markdown 源文件、Apache-2.0 文件头、原包名、`org.jetbrains:markdown:0.7.18` 依赖、禁止 markdown Maven 依赖、图册 `MochiMarkdown(` 与演示内容、三个许可文件、第三方声明 R128 章节、版本号。
- `src/THIRD_PARTY_NOTICES.md` 追加「四十三、R128 Markdown 富文本子模块源码引入（mochi-markdown）」。
- `src/CHANGELOG_v2.6.md` 追加「五十六」节。
- 经验：更新 `/home/user/.doubao/agent_mode/workspace/experience/qf-mochi-library-integration.md`。

## 三、验证

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 静态审计 4 项 | 全部通过 | `.tasks/r128-mochi-markdown-source/verify.log`（`audit_theme_language.py`、`audit_ios_controls.py`、`audit_home_ios.py`、`audit_mochi_integration.py`） |
| 联网依赖解析 | BUILD SUCCESSFUL in 3m 7s | `build_r128_ksp.log`（`:app:kspDebugKotlin`，下载 `markdown-jvm-0.7.18.jar` 及元数据） |
| 离线 Kotlin 编译 | BUILD SUCCESSFUL in 3m 47s | `build_r128_compile.log`（`:app:compileDebugKotlin --offline --max-workers=1 --no-daemon --no-parallel`，`-Xmx2400m`） |
| 编译告警 | 仅 1 条既有告警 | `MochiGalleryScreen.kt` 的 `Icons.Filled.ArrowBack` 弃用提示（R127 已存在，未在 R128 引入新告警） |
| 版本号 | 未改 | `versionCode = 26`、`versionName = "2.6"` |

## 四、边界与未做

- 未打包 APK；未真机/模拟器运行；未跑 screenshotTest 渲染图册。
- 未把现有业务页面改用 Markdown 渲染或组件库；本轮只补模块与图册演示。
- 上游 main 分支比 `0.7.0` 新的核心库组件（如 `MochiLoadingButton`、`MochiStat`、`MochiButtonDefaults.destructiveColors()`）仍不在发布包里，本轮未复制核心库源码，仍待上游发版或后续单独适配。
- `mochi-markdown` 的 `androidUnitTest`/`commonTest` 与截图未复制，仅复制 `commonMain` 10 个源文件。